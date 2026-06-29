package org.vgca.qsignpdf.ui.viewer.component;

import javafx.beans.binding.Bindings;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import org.controlsfx.control.textfield.CustomTextField;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.materialdesign2.MaterialDesignC;
import org.kordamp.ikonli.materialdesign2.MaterialDesignF;
import org.kordamp.ikonli.materialdesign2.MaterialDesignR;
import org.kordamp.ikonli.materialdesign2.MaterialDesignV;
import org.vgca.qsignpdf.ui.common.PageNumberTextField;
import org.vgca.qsignpdf.ui.viewer.PDFView;
import org.vgca.qsignpdf.ui.viewer.model.Document;
import org.vgca.qsignpdf.ui.viewer.model.SearchableDocument;

public class ViewerToolbar extends ToolBar {

    private final PDFView pdfView;
    private final PageNumberTextField pageField;
    private final Button totalPagesLabel;

    public ViewerToolbar(PDFView pdfView) {
        this.pdfView = pdfView;
        this.pageField = new PageNumberTextField();
        this.totalPagesLabel = new Button();

        buildUI();
        setupBindings();
    }

    private void buildUI() {
        // 1. View Controls
        ToggleButton showAll = createToggleButton(MaterialDesignF.FULLSCREEN, "Hiển thị toàn trang",
                pdfView.showAllProperty());
        ToggleButton showThumbnails = createToggleButton(MaterialDesignV.VIEW_LIST, "Hiển thị thumbnail",
                pdfView.showThumbnailsProperty());

        // 2. Zoom Controls
        Label zoomLabel = new Label("Thu phóng");
        zoomLabel.disableProperty().bind(pdfView.showAllProperty());

        Slider zoomSlider = new Slider();
        zoomSlider.setMin(1);
        zoomSlider.maxProperty().bind(pdfView.maxZoomFactorProperty());
        zoomSlider.valueProperty().bindBidirectional(pdfView.zoomFactorProperty());
        zoomSlider.disableProperty().bind(pdfView.showAllProperty());

        // 3. Page Navigation
        HBox pageControl = createPageControl();

        // 4. Rotation
        Button rotateLeft = createButton(MaterialDesignR.ROTATE_LEFT, "Xoay trái", e -> pdfView.rotateLeft());
        Button rotateRight = createButton(MaterialDesignR.ROTATE_RIGHT, "Xoay phải",
                e -> pdfView.rotateRight());

        // 5. Signature & Tools
        ToggleButton signaturePanelButton = createToggleButton(MaterialDesignC.CERTIFICATE_OUTLINE,
                "Bảng chữ ký số", pdfView.showSignaturePanelProperty());
        ToggleButton signingButton = createToggleButton(MaterialDesignF.FILE_CERTIFICATE_OUTLINE, "Ký số",
                pdfView.isSigningModeProperty());

        // 6. Search
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        CustomTextField searchField = createSearchField();

        getItems().addAll(
                showAll, showThumbnails, new Separator(Orientation.VERTICAL),
                zoomLabel, zoomSlider, new Separator(Orientation.VERTICAL),
                pageControl, new Separator(Orientation.VERTICAL),
                rotateLeft, rotateRight, new Separator(Orientation.VERTICAL),
                signaturePanelButton, signingButton,
                spacer, searchField);
    }

    private HBox createPageControl() {
        Button goLeft = createButton(MaterialDesignC.CHEVRON_LEFT, "Xem trang trước",
                e -> pdfView.gotoPreviousPage());
        goLeft.disableProperty().bind(Bindings.createBooleanBinding(
                () -> pdfView.getPage() <= 0,
                pdfView.pageProperty(), pdfView.documentProperty()));

        Button goRight = createButton(MaterialDesignC.CHEVRON_RIGHT, "Xem trang sau",
                e -> pdfView.gotoNextPage());
        goRight.disableProperty().bind(Bindings.createBooleanBinding(
                () -> pdfView.getDocument() == null || pdfView.getDocument().getNumberOfPages() <= pdfView.getPage() + 1,
                pdfView.pageProperty(), pdfView.documentProperty()));

        pageField.setTooltip(new Tooltip("Trang hiện tại"));
        pageField.getStyleClass().add("page-field");
        pageField.setMaxHeight(Double.MAX_VALUE);
        pageField.setAlignment(Pos.CENTER);
        pageField.valueProperty().addListener(it -> pdfView.setPage(pageField.getValue() - 1));

        totalPagesLabel.setTooltip(new Tooltip("Tổng số trang"));
        totalPagesLabel.getStyleClass().add("page-number-button");
        totalPagesLabel.setMaxHeight(Double.MAX_VALUE);
        totalPagesLabel.setAlignment(Pos.CENTER);
        totalPagesLabel.setOnAction(event -> pdfView.gotoLastPage());
        totalPagesLabel.setFocusTraversable(false);

        HBox box = new HBox(goLeft, pageField, totalPagesLabel, goRight);
        box.setFillHeight(true);
        box.disableProperty().bind(pdfView.documentProperty().isNull());
        box.getStyleClass().add("page-control");
        return box;
    }

    private CustomTextField createSearchField() {
        CustomTextField searchField = new CustomTextField();
        searchField.setText("Tìm kiếm");
        searchField.getStyleClass().add("search-field");

        FontIcon clearIcon = new FontIcon(MaterialDesignC.CLOSE_CIRCLE);
        clearIcon.visibleProperty().bind(pdfView.searchTextProperty().isNotEmpty());
        clearIcon.setOnMouseClicked(evt -> pdfView.setSearchText(null));
        Tooltip.install(clearIcon, new Tooltip("Xóa tìm kiếm"));

        searchField.setRight(clearIcon);
        searchField.setPromptText("Tìm kiếm");
        searchField.textProperty().bindBidirectional(pdfView.searchTextProperty());
        searchField.addEventHandler(KeyEvent.KEY_PRESSED, evt -> {
            if (evt.getCode() == KeyCode.ESCAPE)
                searchField.setText("");
        });

        searchField.visibleProperty().bind(Bindings.createBooleanBinding(
                () -> pdfView.getDocument() instanceof SearchableDocument, pdfView.documentProperty()));
        searchField.managedProperty().bind(searchField.visibleProperty());

        return searchField;
    }

    private void setupBindings() {
        // Update Page Field
        pdfView.pageProperty().addListener(it -> updatePageNumber());
        // Update Total Pages
        pdfView.documentProperty().addListener(it -> {
            updatePageNumber();
            updateTotalPages();
        });

        // Initial state
        updatePageNumber();
        updateTotalPages();
    }

    private void updatePageNumber() {
        if (pdfView.getDocument() != null) {
            pageField.setValue(pdfView.getPage() + 1);
        } else {
            pageField.setValue(1);
        }
    }

    private void updateTotalPages() {
        Document document = pdfView.getDocument();
        int total = (document != null) ? document.getNumberOfPages() : 0;
        totalPagesLabel.setText("/ " + total);
        pageField.setNumberOfPages(total);
    }

    // Helper methods for Clean UI creation
    private Button createButton(org.kordamp.ikonli.Ikon icon, String tooltip,
            javafx.event.EventHandler<javafx.event.ActionEvent> action) {
        Button btn = new Button();
        btn.setGraphic(new FontIcon(icon));
        btn.getStyleClass().add("tool-bar-button");
        btn.setTooltip(new Tooltip(tooltip));
        btn.setOnAction(action);
        return btn;
    }

    private ToggleButton createToggleButton(org.kordamp.ikonli.Ikon icon, String tooltip,
            javafx.beans.property.BooleanProperty property) {
        ToggleButton btn = new ToggleButton();
        btn.setGraphic(new FontIcon(icon));
        btn.getStyleClass().add("tool-bar-button");
        btn.setTooltip(new Tooltip(tooltip));
        btn.selectedProperty().bindBidirectional(property);
        return btn;
    }
}