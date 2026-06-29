package org.vgca.qsignpdf.ui.viewer;

import javafx.beans.property.*;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Rectangle2D;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;
import javafx.scene.paint.Color;
import org.vgca.qsignpdf.model.SignatureInfo;
import org.vgca.qsignpdf.ui.viewer.impl.PDFBoxDocument;
import org.vgca.qsignpdf.ui.viewer.model.Document;
import org.vgca.qsignpdf.ui.viewer.model.SearchResult;

import java.io.File;
import java.io.InputStream;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

public class PDFView extends Control {

    private final BooleanProperty showThumbnails = new SimpleBooleanProperty(this, "showThumbnails", true);
    private final BooleanProperty showToolBar = new SimpleBooleanProperty(this, "showToolBar", true);
    private final BooleanProperty showSignaturePanel = new SimpleBooleanProperty(this, "showSignaturePanel", false);
    private final BooleanProperty isSigningMode = new SimpleBooleanProperty(this, "isSigningMode", false);
    private final ObjectProperty<BiConsumer<Rectangle2D, Integer>> onSignatureAreaSelected = new SimpleObjectProperty<>();
    private final ObjectProperty<File> sourceFile = new SimpleObjectProperty<>();
    private final BooleanProperty showSearchResults = new SimpleBooleanProperty(this, "showSearchResults", true);
    private final BooleanProperty cacheThumbnails = new SimpleBooleanProperty(this, "cacheThumbnails", true);
    private final DoubleProperty maxZoomFactor = new SimpleDoubleProperty(this, "maxZoomFactor", 4);
    private final DoubleProperty zoomFactor = new SimpleDoubleProperty(this, "zoomFactor", 1);
    @SuppressWarnings("java:S110")
    private final DoubleProperty pageRotation = new SimpleDoubleProperty(this, "pageRotation", 0) {
        @Override
        public void set(double newValue) {
            super.set(newValue % 360d);
        }
    };
    private final IntegerProperty page = new SimpleIntegerProperty(this, "page");
    private final BooleanProperty showAll = new SimpleBooleanProperty(this, "showAll", false);
    private final FloatProperty thumbnailPageScale = new SimpleFloatProperty(this, "thumbnailScale", 1f);
    private final FloatProperty pageScale = new SimpleFloatProperty(this, "pageScale", 4f);
    private final DoubleProperty thumbnailSize = new SimpleDoubleProperty(this, "thumbnailSize", 200d);
    private final ObjectProperty<Document> document = new SimpleObjectProperty<>(this, "document");
    private final StringProperty searchText = new SimpleStringProperty(this, "searchText");
    private final ListProperty<SearchResult> searchResults = new SimpleListProperty<>(this, "searchResults",
            FXCollections.observableArrayList());
    private final ObjectProperty<SearchResult> selectedSearchResult = new SimpleObjectProperty<>(this,
            "selectedSearchResult");
    private final ObjectProperty<Color> searchResultColor = new SimpleObjectProperty<>(this, "searchResultColor",
            Color.RED);
    private final ListProperty<SignatureInfo> signatures = new SimpleListProperty<>(this, "signatures",
            FXCollections.observableArrayList());
    private final ObjectProperty<SignatureInfo> selectedSignature = new SimpleObjectProperty<>(this,
            "selectedSignature");

    public PDFView() {
        super();

        getStyleClass().add("pdf-view");
        setFocusTraversable(false);

        zoomFactorProperty().addListener(it -> {
            if (getZoomFactor() < 1) {
                throw new IllegalArgumentException("zoom factor can not be smaller than 1");
            } else if (getZoomFactor() > getMaxZoomFactor()) {
                throw new IllegalArgumentException("zoom factor can not be larger than max zoom factor, but "
                        + getZoomFactor() + " > " + getMaxZoomFactor());
            }
        });

        showAllProperty().addListener(it -> {
            if (isShowAll()) {
                setZoomFactor(1);
            }
        });

        selectedSearchResultProperty().addListener(it -> {
            SearchResult result = getSelectedSearchResult();
            if (result != null) {
                setPage(result.pageNumber());
            }
        });

        documentProperty().addListener((obs, oldDoc, newDoc) -> {
            if (oldDoc != null) {
                oldDoc.close();
            }

            setSearchText(null);
        });
    }

    @Override
    protected Skin<?> createDefaultSkin() {
        return new PDFViewSkin(this);
    }

    @Override
    public String getUserAgentStylesheet() {
        return Objects.requireNonNull(getClass().getResource("/ui/styles/pdfview.css")).toExternalForm();
    }

    public final boolean isShowThumbnails() {
        return showThumbnails.get();
    }

    public final void setShowThumbnails(boolean showThumbnails) {
        this.showThumbnails.set(showThumbnails);
    }

    public final BooleanProperty showThumbnailsProperty() {
        return showThumbnails;
    }

    public final boolean isShowToolBar() {
        return showToolBar.get();
    }

    public final void setShowToolBar(boolean showToolBar) {
        this.showToolBar.set(showToolBar);
    }

    public final BooleanProperty showToolBarProperty() {
        return showToolBar;
    }

    public final boolean isShowSignaturePanel() {
        return showSignaturePanel.get();
    }

    public final void setShowSignaturePanel(boolean showSignaturePanel) {
        this.showSignaturePanel.set(showSignaturePanel);
    }

    public final BooleanProperty showSignaturePanelProperty() {
        return showSignaturePanel;
    }

    public final boolean isSigningMode() {
        return isSigningMode.get();
    }

    public final void setSigningMode(boolean isSigningMode) {
        this.isSigningMode.set(isSigningMode);
    }

    public final BooleanProperty isSigningModeProperty() {
        return isSigningMode;
    }

    public final BiConsumer<Rectangle2D, Integer> getOnSignatureAreaSelected() {
        return onSignatureAreaSelected.get();
    }

    public final void setOnSignatureAreaSelected(BiConsumer<Rectangle2D, Integer> callback) {
        this.onSignatureAreaSelected.set(callback);
    }

    public File getSourceFile() {
        return sourceFile.get();
    }

    public final boolean isShowSearchResults() {
        return showSearchResults.get();
    }

    public final void setShowSearchResults(boolean showSearchResults) {
        this.showSearchResults.set(showSearchResults);
    }

    public final BooleanProperty showSearchResultsProperty() {
        return showSearchResults;
    }

    public final boolean isCacheThumbnails() {
        return cacheThumbnails.get();
    }

    public final void setCacheThumbnails(boolean cacheThumbnails) {
        this.cacheThumbnails.set(cacheThumbnails);
    }

    public final BooleanProperty cacheThumbnailsProperty() {
        return cacheThumbnails;
    }

    public final double getMaxZoomFactor() {
        return maxZoomFactor.get();
    }

    public final void setMaxZoomFactor(double maxZoomFactor) {
        this.maxZoomFactor.set(maxZoomFactor);
    }

    public final DoubleProperty maxZoomFactorProperty() {
        return maxZoomFactor;
    }

    public final double getZoomFactor() {
        return zoomFactor.get();
    }

    public final void setZoomFactor(double zoomFactor) {
        this.zoomFactor.set(zoomFactor);
    }

    public final DoubleProperty zoomFactorProperty() {
        return zoomFactor;
    }

    public final double getPageRotation() {
        return pageRotation.get();
    }

    public final void setPageRotation(double pageRotation) {
        this.pageRotation.set(pageRotation);
    }

    public final DoubleProperty pageRotationProperty() {
        return pageRotation;
    }

    public final void rotateLeft() {
        setPageRotation(getPageRotation() - 90);
    }

    public final void rotateRight() {
        setPageRotation(getPageRotation() + 90);
    }

    public final int getPage() {
        return page.get();
    }

    public final void setPage(int page) {
        this.page.set(page);
    }

    public final IntegerProperty pageProperty() {
        return page;
    }

    public final void gotoNextPage() {
        setPage(Math.min(getDocument().getNumberOfPages() - 1, getPage() + 1));
    }

    public final void gotoPreviousPage() {
        setPage(Math.max(0, getPage() - 1));
    }

    public final void gotoLastPage() {
        setPage(getDocument().getNumberOfPages() - 1);
    }

    public final boolean isShowAll() {
        return showAll.get();
    }

    public final void setShowAll(boolean showAll) {
        this.showAll.set(showAll);
    }

    public final BooleanProperty showAllProperty() {
        return showAll;
    }

    public final float getThumbnailPageScale() {
        return thumbnailPageScale.get();
    }

    public final void setThumbnailPageScale(float thumbnailPageScale) {
        this.thumbnailPageScale.set(thumbnailPageScale);
    }

    public final FloatProperty thumbnailPageScaleProperty() {
        return thumbnailPageScale;
    }

    public final float getPageScale() {
        return pageScale.get();
    }

    public final void setPageScale(float pageScale) {
        this.pageScale.set(pageScale);
    }

    public final FloatProperty pageScaleProperty() {
        return pageScale;
    }

    public final double getThumbnailSize() {
        return thumbnailSize.get();
    }

    public final void setThumbnailSize(double thumbnailSize) {
        this.thumbnailSize.set(thumbnailSize);
    }

    public final DoubleProperty thumbnailSizeProperty() {
        return thumbnailSize;
    }

    public final ObjectProperty<Document> documentProperty() {
        return document;
    }

    public final Document getDocument() {
        return document.get();
    }

    public final void setDocument(Document document) {
        this.document.set(document);
    }

    public final String getSearchText() {
        return searchText.get();
    }

    public final void setSearchText(String searchText) {
        this.searchText.set(searchText);
    }

    public final StringProperty searchTextProperty() {
        return searchText;
    }

    public final ListProperty<SearchResult> searchResultsProperty() {
        return searchResults;
    }

    public final ObservableList<SearchResult> getSearchResults() {
        return searchResults.get();
    }

    public final void setSearchResults(ObservableList<SearchResult> searchResults) {
        this.searchResults.set(searchResults);
    }

    public final ObjectProperty<SearchResult> selectedSearchResultProperty() {
        return selectedSearchResult;
    }

    public final SearchResult getSelectedSearchResult() {
        return selectedSearchResult.get();
    }

    public final void setSelectedSearchResult(SearchResult selectedSearchResult) {
        this.selectedSearchResult.set(selectedSearchResult);
    }

    public final ObjectProperty<Color> searchResultColorProperty() {
        return searchResultColor;
    }

    public final Color getSearchResultColor() {
        return searchResultColor.get();
    }

    public final void setSearchResultColor(Color searchResultColor) {
        this.searchResultColor.set(searchResultColor);
    }

    public final void load(File file) {
        Objects.requireNonNull(file, "file can not be null");
        this.sourceFile.set(file);
        load(() -> new PDFBoxDocument(file));
    }

    public final void load(InputStream stream) {
        Objects.requireNonNull(stream, "stream can not be null");
        load(() -> new PDFBoxDocument(stream));
    }

    public final void load(Supplier<Document> supplier) {
        unload();
        Objects.requireNonNull(supplier, "supplier can not be null");
        setDocument(supplier.get());
    }

    public final void unload() {
        setSearchText(null);
        setZoomFactor(1);
        setRotate(0);
        setDocument(null);
        getSignatures().clear();
        setSelectedSignature(null);
    }

    public final ObservableList<SignatureInfo> getSignatures() {
        return signatures.get();
    }

    public final void setSignatures(ObservableList<SignatureInfo> signatures) {
        this.signatures.set(signatures);
    }

    public final ListProperty<SignatureInfo> signaturesProperty() {
        return signatures;
    }

    public final SignatureInfo getSelectedSignature() {
        return selectedSignature.get();
    }

    public final void setSelectedSignature(SignatureInfo selectedSignature) {
        this.selectedSignature.set(selectedSignature);
    }

    public final ObjectProperty<SignatureInfo> selectedSignatureProperty() {
        return selectedSignature;
    }

}
