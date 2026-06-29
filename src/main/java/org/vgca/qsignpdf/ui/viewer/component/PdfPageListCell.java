package org.vgca.qsignpdf.ui.viewer.component;

import javafx.beans.InvalidationListener;
import javafx.geometry.Pos;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.vgca.qsignpdf.ui.viewer.PDFView;
import org.vgca.qsignpdf.ui.viewer.service.RenderService;

import java.util.Map;
import java.util.concurrent.Executor;

public class PdfPageListCell extends ListCell<Integer> {

    private final PDFView pdfView;
    private final ImageView imageView = new ImageView();
    private final Label pageNumberLabel = new Label();
    private final RenderService renderService;

    public PdfPageListCell(PDFView pdfView, Executor executor, Map<Integer, Image> imageCache) {
        this.pdfView = pdfView;
        renderService = new RenderService(pdfView, executor, imageCache, true);
        StackPane stackPane = new StackPane(imageView);
        stackPane.getStyleClass().add("image-view-wrapper");
        stackPane.setMaxWidth(Region.USE_PREF_SIZE);
        stackPane.visibleProperty().bind(imageView.imageProperty().isNotNull());

        pageNumberLabel.getStyleClass().add("page-number-label");
        pageNumberLabel.visibleProperty().bind(imageView.imageProperty().isNotNull());

        VBox vBox = new VBox(5, stackPane, pageNumberLabel);
        vBox.setAlignment(Pos.CENTER);
        vBox.setFillWidth(true);
        vBox.visibleProperty().bind(emptyProperty().not());
        setGraphic(vBox);

        setContentDisplay(ContentDisplay.GRAPHIC_ONLY);

        imageView.setPreserveRatio(true);

        setAlignment(Pos.CENTER);
        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        setMinSize(0, 0);

        InvalidationListener invalidationListener = it -> {
            Image image = imageCache.get(getItem());
            if (pdfView.isCacheThumbnails() && image != null) {
                renderService.cancel();
                imageView.setImage(image);
            } else {
                renderService.setPage(getIndex());
            }
        };


        itemProperty().addListener(invalidationListener);

        renderService.scaleProperty().bind(pdfView.thumbnailPageScaleProperty());
        renderService.valueProperty().addListener(it -> imageView.setImage(renderService.getValue()));
    }

    @Override
    protected void updateItem(Integer pageNumber, boolean empty) {
        super.updateItem(pageNumber, empty);

        if (pageNumber != null && !empty) {
            if (pdfView.getDocument().isLandscape(pageNumber)) {
                imageView.fitWidthProperty().bind(pdfView.thumbnailSizeProperty());
                imageView.fitHeightProperty().unbind();
            } else {
                imageView.fitWidthProperty().unbind();
                imageView.fitHeightProperty().bind(pdfView.thumbnailSizeProperty());
            }

            pageNumberLabel.setText(Integer.toString(getIndex() + 1));
        }
    }
}
