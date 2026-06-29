package org.vgca.qsignpdf.ui.viewer.component;

import javafx.geometry.Pos;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import org.vgca.qsignpdf.ui.viewer.PDFView;
import org.vgca.qsignpdf.ui.viewer.model.Document;
import org.vgca.qsignpdf.ui.viewer.model.SearchResult;
import org.vgca.qsignpdf.ui.viewer.model.PageSearchResult;
import org.vgca.qsignpdf.ui.viewer.service.RenderService;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;

public class SearchResultListCell extends ListCell<PageSearchResult> {

    private final Label pageLabel = new Label();
    private final Label matchesLabel = new Label();
    private final Label summaryLabel = new Label();
    private final ImageView imageView = new ImageView();
    private final RenderService renderService;
    private final PDFView pdfView;

    public SearchResultListCell(PDFView pdfView, Executor executor, Map<Integer, Image> imageCache) {
        this.pdfView = pdfView;
        renderService = new RenderService(pdfView, executor, imageCache, true);

        pageLabel.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(pageLabel, Priority.ALWAYS);

        HBox header = new HBox(pageLabel, matchesLabel);
        header.setFillHeight(true);
        header.setAlignment(Pos.TOP_LEFT);

        VBox.setVgrow(summaryLabel, Priority.ALWAYS);
        VBox box = new VBox(5, header, summaryLabel);
        box.setFillWidth(true);

        imageView.setPreserveRatio(true);

        StackPane stackPane = new StackPane(imageView);
        stackPane.getStyleClass().add("image-view-wrapper");
        stackPane.setMaxWidth(Region.USE_PREF_SIZE);
        stackPane.visibleProperty().bind(imageView.imageProperty().isNotNull());

        pageLabel.getStyleClass().add("page-label");
        matchesLabel.getStyleClass().add("matches-label");
        summaryLabel.getStyleClass().add("summary-label");
        summaryLabel.setWrapText(true);

        HBox.setHgrow(box, Priority.ALWAYS);
        HBox finalBox = new HBox(10, stackPane, box);
        finalBox.setFillHeight(false);
        finalBox.setAlignment(Pos.TOP_LEFT);

        finalBox.visibleProperty().bind(itemProperty().isNotNull());

        setGraphic(finalBox);
        setContentDisplay(ContentDisplay.GRAPHIC_ONLY);

        renderService.scaleProperty().bind(pdfView.thumbnailPageScaleProperty());
        renderService.valueProperty().addListener(it -> imageView.setImage(renderService.getValue()));

        itemProperty().addListener(it -> {
            PageSearchResult item = getItem();
            if (item != null) {
                Image image = imageCache.get(item.getPageNumber());
                if (pdfView.isCacheThumbnails() && image != null) {
                    renderService.cancel();
                    imageView.setImage(image);
                } else {
                    renderService.setPage(item.getPageNumber());
                }
            } else {
                imageView.setImage(null);
            }
        });

        setPrefWidth(0);
    }

    @Override
    protected void updateItem(PageSearchResult item, boolean empty) {
        super.updateItem(item, empty);

        if (item != null && !empty) {

            pageLabel.setText("Trang " + (item.getPageNumber() + 1));

            int matchCount = item.getItems().size();
            if (matchCount == 1) {
                matchesLabel.setText("1 kết quả");
            } else {
                matchesLabel.setText(matchCount + " kết quả");
            }

            String text = item.getItems().stream()
                    .map(SearchResult::textSnippet)
                    .filter(Objects::nonNull)
                    .collect(Collectors.joining("... "));

            summaryLabel.setText(text.substring(0, Math.min(120, text.length())));

            Document document = pdfView.getDocument();
            if (document.isLandscape(item.getPageNumber())) {
                imageView.fitWidthProperty().bind(pdfView.thumbnailSizeProperty().divide(3));
                imageView.fitHeightProperty().unbind();
            } else {
                imageView.fitWidthProperty().unbind();
                imageView.fitHeightProperty().bind(pdfView.thumbnailSizeProperty().divide(3));
            }
        }
    }
}
