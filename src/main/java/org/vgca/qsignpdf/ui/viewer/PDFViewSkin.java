package org.vgca.qsignpdf.ui.viewer;

import javafx.beans.Observable;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Rectangle2D;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ListView;
import javafx.scene.control.SkinBase;
import javafx.scene.control.skin.VirtualFlow;
import javafx.scene.image.Image;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import lombok.extern.slf4j.Slf4j;
import org.vgca.qsignpdf.service.SignatureExtractor;
import org.vgca.qsignpdf.service.SignatureService;
import org.vgca.qsignpdf.model.SignatureInfo;
import org.vgca.qsignpdf.ui.common.SignaturePane;
import org.vgca.qsignpdf.ui.dialog.MessageDialog;
import org.vgca.qsignpdf.ui.viewer.model.Document;
import org.vgca.qsignpdf.ui.viewer.model.SearchResult;
import org.vgca.qsignpdf.ui.viewer.impl.PDFBoxDocument;
import org.vgca.qsignpdf.ui.viewer.model.PageSearchResult;
import org.vgca.qsignpdf.ui.viewer.component.*;
import org.vgca.qsignpdf.ui.viewer.service.SearchService;

import java.io.File;
import java.util.*;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

@Slf4j
public class PDFViewSkin extends SkinBase<PDFView> {

    private final Executor executor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, PDFView.class.getSimpleName() + " Thread");
        thread.setDaemon(true);
        return thread;
    });

    private final ObservableList<Integer> pdfFilePages = FXCollections.observableArrayList();
    private final ObservableList<PageSearchResult> pageSearchResults = FXCollections.observableArrayList();
    private final Map<Integer, Image> imageCache = new HashMap<>();

    // UI Components
    private final ListView<Integer> thumbnailListView = new ListView<>();
    private final ListView<PageSearchResult> searchResultListView = new ListView<>();
    private final SignaturePane signaturePane = new SignaturePane();
    private final SignatureService signatureService = new SignatureService();
    private SearchService searchService;

    public PDFViewSkin(PDFView view) {
        super(view);

        setupSearchResultsData(view);
        setupThumbnailList(view);
        setupSearchResultList(view);
        setupSignaturePanel(view);

        // --- Layout Composition ---

        // 1. Toolbar
        ViewerToolbar toolBar = new ViewerToolbar(getSkinnable());
        toolBar.visibleProperty().bind(view.showToolBarProperty());
        toolBar.managedProperty().bind(view.showToolBarProperty());

        // 2. Main Area (Search Bar and Scroll Pane)
        SearchNavigator searchNavigator = new SearchNavigator(getSkinnable(), pageSearchResults);
        MainAreaScrollPane mainAreaScrollPane = new MainAreaScrollPane(getSkinnable(), executor, imageCache);
        VBox.setVgrow(mainAreaScrollPane, Priority.ALWAYS);

        VBox mainArea = new VBox(searchNavigator, mainAreaScrollPane);
        mainArea.getStyleClass().add("main-area");
        mainArea.setFillWidth(true);

        // 3. Left Tray (Thumbnails / Search Results)
        StackPane leftTray = new StackPane(thumbnailListView, searchResultListView);
        leftTray.getStyleClass().add("tray");
        leftTray.visibleProperty().bind(view.showThumbnailsProperty());
        leftTray.managedProperty().bind(view.showThumbnailsProperty());

        // 4. Right Tray (Signatures)
        signaturePane.visibleProperty().bind(view.showSignaturePanelProperty());
        signaturePane.managedProperty().bind(view.showSignaturePanelProperty());

        // 5. Final Assembly
        BorderPane borderPane = new BorderPane();
        borderPane.getStyleClass().add("border-pane");
        borderPane.setTop(toolBar);
        borderPane.setLeft(leftTray);
        borderPane.setRight(signaturePane);
        borderPane.setCenter(mainArea);
        borderPane.setFocusTraversable(false);

        getChildren().add(borderPane);

        // Setup Signing Handler
        view.setOnSignatureAreaSelected(this::handleSignatureSelection);

        // Global Listeners
        view.documentProperty().addListener(it -> {
            updatePagesList();
            mainAreaScrollPane.setImage(null);
            imageCache.clear();
            view.setPage(-1);
            view.setPage(0);
        });

        view.searchTextProperty().addListener(it -> executeSearch());
        updatePagesList();
    }

    private void handleSignatureSelection(Rectangle2D rect, int pageNum) {
        PDFView view = getSkinnable();
        File sourceFile = view.getSourceFile();

        if (sourceFile == null) {
            MessageDialog.showError(view.getScene().getWindow(), "Lỗi ký số",
                    "Không thể ký số vì file nguồn không tồn tại.");
            return;
        }

        Alert confirm = MessageDialog.createAlertConfirmation(view.getScene().getWindow(),
                "Xác nhận ký số", "Bạn có muốn ký số vào vị trí đã chọn không?");

        confirm.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                performSigning(sourceFile, rect, pageNum);
            }
        });
    }

    private void performSigning(File inputFile, Rectangle2D rect, int pageNum) {
        String name = inputFile.getName();
        String baseName = name.substring(0, name.lastIndexOf('.'));
        File outputFile = new File(inputFile.getParent(), baseName + "_signed.pdf");

        int x = (int) rect.getMinX();
        int y = (int) rect.getMinY();
        int width = (int) rect.getWidth();
        int height = (int) rect.getHeight();
        var task = signatureService.createSignTask(inputFile, outputFile, pageNum - 1,
                x, y, width, height);

        task.setOnSucceeded(e -> {
            MessageDialog.showInfo(getSkinnable().getScene().getWindow(), "Ký số thành công",
                    "File đã ký số được lưu tại: " + outputFile.getName());
            getSkinnable().load(outputFile);
        });

        task.setOnFailed(e -> {
            Throwable ex = task.getException();
            MessageDialog.showError(getSkinnable().getScene().getWindow(), "Lỗi ký số", ex.getMessage());
            log.error(ex.getMessage());
        });

        new Thread(task).start();
    }

    private void setupSearchResultsData(PDFView view) {
        view.getSearchResults().addListener((Observable it) -> {
            ObservableList<SearchResult> searchResults = view.getSearchResults();
            Map<Integer, PageSearchResult> itemMap = new HashMap<>();

            searchResults.forEach(result -> {
                PageSearchResult pageSearchResult = itemMap.computeIfAbsent(result.pageNumber(),
                        key -> new PageSearchResult(result.pageNumber(), result.searchText()));
                pageSearchResult.getItems().add(result);
            });

            List<PageSearchResult> list = new ArrayList<>(itemMap.values());
            Collections.sort(list);
            pageSearchResults.setAll(list);
        });
    }

    private void setupSearchResultList(PDFView view) {
        searchResultListView.getStyleClass().add("search-result-list-view");
        searchResultListView.visibleProperty()
                .bind(Bindings.isNotEmpty(pageSearchResults).and(view.showSearchResultsProperty()));
        searchResultListView.managedProperty()
                .bind(Bindings.isNotEmpty(pageSearchResults).and(view.showSearchResultsProperty()));
        searchResultListView.setPlaceholder(null);
        searchResultListView.setCellFactory(listView -> new SearchResultListCell(getSkinnable(), executor, imageCache));
        searchResultListView.setItems(pageSearchResults);

        searchResultListView.getSelectionModel().selectedItemProperty().addListener(it -> {
            PageSearchResult result = searchResultListView.getSelectionModel().getSelectedItem();
            if (result != null) {
                view.setSelectedSearchResult(result.getItems().getFirst());
            }
        });

        // Sync selection from View -> List
        view.selectedSearchResultProperty().addListener(it -> {
            SearchResult result = view.getSelectedSearchResult();
            if (result != null) {
                pageSearchResults.stream()
                        .filter(r -> r.getPageNumber() == result.pageNumber()).findFirst()
                        .ifPresent(r -> {
                            searchResultListView.getSelectionModel().select(r);
                            ensureVisible(searchResultListView, r);
                        });
            }
        });
    }

    private void setupThumbnailList(PDFView view) {
        thumbnailListView.getStyleClass().add("thumbnail-list-view");
        thumbnailListView.setPlaceholder(null);
        thumbnailListView.setCellFactory(listView -> new PdfPageListCell(getSkinnable(), executor, imageCache));
        thumbnailListView.setItems(pdfFilePages);
        thumbnailListView.prefWidthProperty().bind(view.thumbnailSizeProperty().multiply(1.25));
        thumbnailListView.requestFocus();
        thumbnailListView.setFixedCellSize(-1);

        thumbnailListView.getSelectionModel().selectedItemProperty().addListener(it -> {
            Integer selectedItem = thumbnailListView.getSelectionModel().getSelectedItem();
            if (selectedItem != null) {
                view.setPage(selectedItem);
            }
        });

        // Sync Page -> Thumbnail selection
        view.pageProperty().addListener(it -> {
            thumbnailListView.getSelectionModel().select(view.getPage());
            ensureVisible(thumbnailListView, view.getPage());

            // Sync Page -> Search Result selection (if applicable)
            if (!pageSearchResults.isEmpty()) {
                pageSearchResults.stream()
                        .filter(result -> result.getPageNumber() == view.getPage())
                        .findFirst()
                        .ifPresent(result -> searchResultListView.getSelectionModel().select(result));
            }
        });

        pdfFilePages.addListener((Observable it) -> {
            if (!pdfFilePages.isEmpty())
                thumbnailListView.getSelectionModel().select(0);
        });
    }

    private void setupSignaturePanel(PDFView view) {
        view.documentProperty().addListener(it -> updateSignatureTree());

        view.selectedSignatureProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                view.setShowSignaturePanel(true);
                // Delay selection to allow UI to settle
                Platform.runLater(() -> {
                    signaturePane.applyCss();
                    signaturePane.layout();
                    signaturePane.selectSignature(newVal);
                });
            }
        });

        signaturePane.selectedSignatureProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                view.setSelectedSignature(newVal);
            }
        });
    }

    private void updateSignatureTree() {
        PDFView view = getSkinnable();
        if (view.getDocument() instanceof PDFBoxDocument doc) {
            List<SignatureInfo> signatures = SignatureExtractor.extract(doc.getContentBytes());
            view.getSignatures().setAll(signatures);
            signaturePane.setSignatures(signatures);
        } else {
            view.getSignatures().clear();
            signaturePane.setSignatures(null);
        }
    }

    private void executeSearch() {
        if (searchService == null) {
            searchService = new SearchService(getSkinnable());
            searchService.setOnSucceeded(evt -> {
                getSkinnable().getSearchResults().setAll(searchService.getValue());
                if (!searchService.getValue().isEmpty()) {
                    getSkinnable().setSelectedSearchResult(searchService.getValue().getFirst());
                } else {
                    getSkinnable().setSelectedSearchResult(null);
                }
            });
        }
        searchService.restart();
    }

    private void updatePagesList() {
        Document document = getSkinnable().getDocument();
        pdfFilePages.clear();
        if (document != null) {
            for (int i = 0; i < document.getNumberOfPages(); i++) {
                pdfFilePages.add(i);
            }
        }
    }

    private <T> void ensureVisible(ListView<T> listView, T item) {
        var virtualFlow = (VirtualFlow<?>) listView.lookup("VirtualFlow");
        if (virtualFlow != null) {
            var firstVisible = virtualFlow.getFirstVisibleCell();
            var lastVisible = virtualFlow.getLastVisibleCell();
            if (firstVisible != null && lastVisible != null) {
                int start = Math.max(0, firstVisible.getIndex() + 1);
                int end = Math.max(1, lastVisible.getIndex() - 1);
                int index = listView.getItems().indexOf(item);
                if (index < start || index > end) {
                    listView.scrollTo(item);
                }
            }
        }
    }
}