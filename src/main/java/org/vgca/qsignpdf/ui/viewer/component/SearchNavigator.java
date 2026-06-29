package org.vgca.qsignpdf.ui.viewer.component;

import javafx.beans.binding.Bindings;
import javafx.collections.ObservableList;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.materialdesign2.MaterialDesignC;
import org.vgca.qsignpdf.ui.viewer.PDFView;
import org.vgca.qsignpdf.ui.viewer.model.PageSearchResult;

public class SearchNavigator extends HBox {

    private final PDFView view;
    private final ObservableList<PageSearchResult> pageSearchResults;

    public SearchNavigator(PDFView view, ObservableList<PageSearchResult> pageSearchResults) {
        this.view = view;
        this.pageSearchResults = pageSearchResults;

        initView();
    }

    private void initView() {
        getStyleClass().add("search-navigator");

        Label searchLabel = new Label();
        searchLabel.textProperty().bind(Bindings.createObjectBinding(
                () -> "Tìm thấy " + view.getSearchResults().size() + " kết quả trên " + pageSearchResults.size()
                        + " trang",
                view.getSearchResults(), pageSearchResults));
        searchLabel.getStyleClass().add("search-result-label");

        Button prevBtn = createNavButton(MaterialDesignC.CHEVRON_LEFT, "previous-search-result", "Kết quả trước",
                this::showPreviousSearchResult);
        Button nextBtn = createNavButton(MaterialDesignC.CHEVRON_RIGHT, "next-search-result", "Kết quả sau",
                this::showNextSearchResult);

        HBox buttonBox = new HBox(prevBtn, nextBtn);
        buttonBox.getStyleClass().add("button-box");

        Button doneButton = new Button("Xong");
        doneButton.setOnAction(evt -> view.setSearchText(null));
        doneButton.getStyleClass().add("search-bar-button");

        getChildren().addAll(searchLabel, buttonBox, doneButton);

        visibleProperty().bind(Bindings.isNotEmpty(view.getSearchResults()));
        managedProperty().bind(visibleProperty());
    }

    private Button createNavButton(org.kordamp.ikonli.Ikon icon, String styleClass, String tooltip, Runnable action) {
        Button btn = new Button();
        btn.getStyleClass().addAll("search-bar-button", styleClass);
        btn.setTooltip(new Tooltip(tooltip));
        btn.setGraphic(new FontIcon(icon));
        btn.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        btn.setOnAction(evt -> action.run());
        btn.setMaxHeight(Double.MAX_VALUE);
        return btn;
    }

    private void showNextSearchResult() {
        int index = view.getSearchResults().indexOf(view.getSelectedSearchResult());
        if (index < view.getSearchResults().size() - 1) {
            view.setSelectedSearchResult(view.getSearchResults().get(index + 1));
        } else {
            view.setSelectedSearchResult(view.getSearchResults().getFirst());
        }
    }

    private void showPreviousSearchResult() {
        int index = view.getSearchResults().indexOf(view.getSelectedSearchResult());
        if (index > 0) {
            view.setSelectedSearchResult(view.getSearchResults().get(index - 1));
        } else {
            view.setSelectedSearchResult(view.getSearchResults().getLast());
        }
    }
}