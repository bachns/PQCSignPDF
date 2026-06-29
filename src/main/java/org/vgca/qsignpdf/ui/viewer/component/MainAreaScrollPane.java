package org.vgca.qsignpdf.ui.viewer.component;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.application.Platform;
import javafx.beans.Observable;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Bounds;
import javafx.geometry.Rectangle2D;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeType;
import javafx.util.Duration;

import org.vgca.qsignpdf.config.AppConfig;
import org.vgca.qsignpdf.config.ConfigService;
import org.vgca.qsignpdf.ui.dialog.MessageDialog;
import org.vgca.qsignpdf.ui.viewer.PDFView;

import org.vgca.qsignpdf.ui.viewer.service.PagerService;
import org.vgca.qsignpdf.ui.viewer.service.RenderService;
import org.vgca.qsignpdf.model.SignatureInfo;
import org.vgca.qsignpdf.ui.viewer.model.SearchResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executor;

public class MainAreaScrollPane extends ScrollPane {

    private final PDFView pdfView;
    private final StackPane wrapper;
    private final Pane pane;
    private final RenderService mainAreaRenderService;
    private final PagerService pagerService;
    private final Rectangle bouncer = new Rectangle();

    // Selection Rectangle (Rubber Band)
    private final Rectangle selectionRect = new Rectangle();
    private final List<Rectangle> signatureRects = new ArrayList<>();
    private final DoubleProperty requestedVValue = new SimpleDoubleProperty(-1);
    private final ObjectProperty<Image> image = new SimpleObjectProperty<>(this, "image");
    private double startX;
    private double startY;
    private ImageView imageView;
    private ParallelTransition parallel;

    public MainAreaScrollPane(PDFView pdfView, Executor executor, Map<Integer, Image> imageCache) {
        this.pdfView = pdfView;
        this.mainAreaRenderService = new RenderService(pdfView, executor, imageCache, false);
        this.pagerService = new PagerService(pdfView, requestedVValue);

        setupBouncer();

        this.wrapper = createWrapper();
        this.pane = createPane();

        setupGeneralSettings();
        setupNavigationEvents();

        setContent(pane);

        setupRenderService(executor);
        setupSelectionRect();
        setupEventHandlers();

        setupAdditionalBindings();
        setupViewportListener();

        updateScrollbarPolicies();
        layoutImage();
    }

    private void setupBouncer() {
        bouncer.getStyleClass().add("bouncer");
        bouncer.setManaged(false);
        bouncer.fillProperty().bind(pdfView.searchResultColorProperty());
        bouncer.visibleProperty().bind(pdfView.selectedSearchResultProperty().isNotNull());
    }

    private void setupSelectionRect() {
        selectionRect.setStroke(Color.BLUE);
        selectionRect.setStrokeType(StrokeType.OUTSIDE);
        selectionRect.setStrokeWidth(1);
        selectionRect.setVisible(false);
        selectionRect.setManaged(false); // Important so it doesn't affect layout
    }

    private void setupEventHandlers() {
        setupSelectionKeyHandlers();
        setupSelectionMouseHandlers();
    }

    private void setupSelectionKeyHandlers() {
        addEventHandler(KeyEvent.KEY_PRESSED, evt -> {
            if (Objects.requireNonNull(evt.getCode()) == KeyCode.ESCAPE && pdfView.isSigningMode()) {
                pdfView.setSigningMode(false);
                selectionRect.setVisible(false);
            }
        });
    }

    private void setupSelectionMouseHandlers() {
        wrapper.addEventHandler(MouseEvent.MOUSE_PRESSED, this::handleSelectionMousePressed);
        wrapper.addEventHandler(MouseEvent.MOUSE_DRAGGED, this::handleSelectionMouseDragged);
        wrapper.addEventHandler(MouseEvent.MOUSE_RELEASED, this::handleSelectionMouseReleased);
    }

    private void handleSelectionMousePressed(MouseEvent evt) {
        if (pdfView.isSigningMode()) {
            AppConfig config = ConfigService.getInstance().getAppConfig();
            if (config.getImagePath() == null || config.getImagePath().isEmpty()) {
                MessageDialog.showError(pdfView.getScene().getWindow(),
                        "Chưa chọn ảnh chữ ký",
                        "Vui lòng chọn ảnh chữ ký trong file cấu hình.");
                return;
            }

            startX = evt.getX();
            startY = evt.getY();
            selectionRect.setX(startX);
            selectionRect.setY(startY);
            selectionRect.setWidth(0);
            selectionRect.setHeight(0);
            selectionRect.setVisible(true);

            Image imageSignature = new Image("file:" + config.getImagePath());
            selectionRect.setFill(new ImagePattern(imageSignature));
            selectionRect.setOpacity(0.5);
            if (!wrapper.getChildren().contains(selectionRect)) {
                wrapper.getChildren().add(selectionRect);
            }
            evt.consume();
        }
    }

    private void handleSelectionMouseDragged(MouseEvent evt) {
        if (pdfView.isSigningMode() && selectionRect.isVisible()) {
            double currentX = evt.getX();
            double currentY = evt.getY();

            double x = Math.min(startX, currentX);
            double y = Math.min(startY, currentY);
            double width = Math.abs(currentX - startX);
            double height = Math.abs(currentY - startY);

            selectionRect.setX(x);
            selectionRect.setY(y);
            selectionRect.setWidth(width);
            selectionRect.setHeight(height);
            evt.consume();
        }
    }

    private void handleSelectionMouseReleased(MouseEvent evt) {
        if (pdfView.isSigningMode() && selectionRect.isVisible()) {
            finishSelection();
            evt.consume();
        }
    }

    private void finishSelection() {
        double viewX = selectionRect.getX();
        double viewY = selectionRect.getY();
        double viewW = selectionRect.getWidth();
        double viewH = selectionRect.getHeight();

        selectionRect.setVisible(false);
        wrapper.getChildren().remove(selectionRect);
        pdfView.setSigningMode(false); // Exit mode after selection

        if (viewW < 5 || viewH < 5)
            return; // Ignore unintentional clicks

        Image rawImage = imageView.getImage();
        if (rawImage == null)
            return;

        // 1. Calculate the Effective Scale (pixels per PDF point) displayed on screen.
        // RenderService Scale = RawImage Pixels / PDF Points
        float renderScale = mainAreaRenderService.getScale();

        // Fit Scale = Displayed Pixels / RawImage Pixels
        // Note: Using wrapper bounds as it matches the visual bounds of the image in
        // the StackPane
        double displayedWidth = wrapper.getWidth();
        double displayedHeight = wrapper.getHeight();

        double fitScaleX = displayedWidth / rawImage.getWidth();
        double fitScaleY = displayedHeight / rawImage.getHeight();

        double effectiveScaleX = fitScaleX * renderScale;
        double effectiveScaleY = fitScaleY * renderScale;

        // 2. Convert View coordinates to PDF Points
        // PDF coordinate system: origin at BOTTOM-LEFT, Y grows upward.
        // JavaFX coordinate system: origin at TOP-LEFT, Y grows downward.
        // We must flip the Y axis when converting.

        // PDF page height in points (PDF units, not pixels)
        float pdfPageHeight = (float) (rawImage.getHeight() / renderScale);

        float pdfX = (float) (viewX / effectiveScaleX);
        float pdfW = (float) (viewW / effectiveScaleX);
        float pdfH = (float) (viewH / effectiveScaleY);
        // Flip Y: PDF Y (bottom-left) = pageHeight - (viewY + viewHeight) / scale
        float pdfY = pdfPageHeight - (float) ((viewY + viewH) / effectiveScaleY);

        Rectangle2D pdfRect = new Rectangle2D(pdfX, pdfY, pdfW, pdfH);

        if (pdfView.getOnSignatureAreaSelected() != null) {
            pdfView.getOnSignatureAreaSelected().accept(pdfRect, pdfView.getPage() + 1); // PDF pages are 1-based
        }
    }

    private void updateSize() {
        // Do nothing
    }

    private void bounceSearchResult() {
        if (parallel != null) {
            parallel.stop();
        }

        SearchResult selectedSearchResult = pdfView.getSelectedSearchResult();

        if (selectedSearchResult == null) {
            return;
        }

        final int SCALE_FACTOR = 3;
        final int DURATION = 150;

        ScaleTransition scaleUp = new ScaleTransition();
        scaleUp.setDuration(Duration.millis(DURATION));
        scaleUp.setFromX(1);
        scaleUp.setFromY(1);
        scaleUp.setToX(SCALE_FACTOR);
        scaleUp.setToY(SCALE_FACTOR);
        scaleUp.setNode(bouncer);

        FadeTransition fadeIn = new FadeTransition();
        fadeIn.setDuration(Duration.millis(DURATION));
        fadeIn.setFromValue(0);
        fadeIn.setToValue(0.7);
        fadeIn.setNode(bouncer);

        parallel = new ParallelTransition(scaleUp, fadeIn);
        parallel.setOnFinished(evt -> {
            ScaleTransition scaleDown = new ScaleTransition();
            scaleDown.setDuration(Duration.millis(DURATION));
            scaleDown.setFromX(SCALE_FACTOR);
            scaleDown.setFromY(SCALE_FACTOR);
            scaleDown.setToX(1);
            scaleDown.setToY(1);
            scaleDown.setNode(bouncer);

            FadeTransition fadeOut = new FadeTransition();
            fadeOut.setDuration(Duration.millis(DURATION));
            fadeOut.setFromValue(0.7);
            fadeOut.setToValue(0);
            fadeOut.setNode(bouncer);

            ParallelTransition parallel2 = new ParallelTransition(scaleDown, fadeOut);
            parallel2.play();
        });

        parallel.play();
    }

    private Image getImage() {
        return image.get();
    }

    public void setImage(Image image) {
        this.image.set(image);
    }

    protected void layoutImage() {
        imageView = new ImageView();
        imageView.imageProperty().bind(image);
        imageView.setPreserveRatio(true);

        List<Node> children = new ArrayList<>();
        children.add(imageView);
        children.addAll(signatureRects);
        children.add(bouncer);

        wrapper.getChildren().setAll(children);

        requestLayout();

        if (pdfView.isShowAll()) {
            fitAll(imageView);
        } else {
            fitWidth(imageView);
        }
    }

    private void fitWidth(ImageView imageView) {
        if (isPortrait()) {
            imageView.fitWidthProperty().bind(pane.widthProperty().subtract(40));
            imageView.fitHeightProperty().unbind();
        } else {
            imageView.fitWidthProperty().bind(pane.heightProperty().subtract(40));
            imageView.fitHeightProperty().unbind();
        }
    }

    private void fitAll(ImageView imageView) {
        if (isPortrait()) {
            imageView.fitWidthProperty().bind(pane.widthProperty().subtract(40));
            imageView.fitHeightProperty().bind(pane.heightProperty().subtract(40));
        } else {
            imageView.fitWidthProperty().bind(pane.heightProperty().subtract(40));
            imageView.fitHeightProperty().bind(pane.widthProperty().subtract(40));
        }
    }

    private void updateScrollbarPolicies() {
        if (pdfView.isShowAll()) {
            setVbarPolicy(ScrollBarPolicy.NEVER);
            setHbarPolicy(ScrollBarPolicy.NEVER);
        } else {
            if (pdfView.getZoomFactor() > 1) {
                setVbarPolicy(ScrollBarPolicy.ALWAYS);
                setHbarPolicy(ScrollBarPolicy.ALWAYS);
            } else {
                if (isPortrait()) {
                    setVbarPolicy(ScrollBarPolicy.ALWAYS);
                    setHbarPolicy(ScrollBarPolicy.NEVER);
                } else {
                    setVbarPolicy(ScrollBarPolicy.NEVER);
                    setHbarPolicy(ScrollBarPolicy.ALWAYS);
                }
            }
        }
    }

    private boolean isPortrait() {
        return pdfView.getPageRotation() % 180 == 0;
    }

    private StackPane createWrapper() {
        StackPane sp = new StackPane() {
            @Override
            protected void layoutChildren() {
                super.layoutChildren();
                SearchResult result = pdfView.getSelectedSearchResult();
                if (result != null) {
                    Rectangle2D marker = result.getScaledMarker(pdfView.getPageScale() * pdfView.getZoomFactor());
                    // Check imageView validity
                    if (imageView != null && imageView.getImage() != null) {
                        double scale = getWidth() / imageView.getImage().getWidth();
                        bouncer.setLayoutX(marker.getMinX() * scale);
                        bouncer.setLayoutY(marker.getMinY() * scale);
                        bouncer.setWidth(marker.getWidth() * scale);
                        bouncer.setHeight(marker.getHeight() * scale);
                    }
                }
                updateSignatureLayout();
                Platform.runLater(() -> ensureVisible(bouncer));
            }

            private void updateSignatureLayout() {
                if (imageView == null || imageView.getImage() == null || signatureRects.isEmpty()) {
                    return;
                }

                Image rawImage = imageView.getImage();
                float renderScale = mainAreaRenderService.getScale();
                double displayedWidth = getWidth();
                // fitScale logic from finishSelection
                // effectiveScale = (displayedWidth / rawImagePixels) * renderScale
                // But wait, renderScale is scale used to generate image.
                // We want scale factor from PDF Points to View Pixels.
                // viewDim = pdfDim * (displayedWidth / rawImagePixels) * renderScale

                double scaleFactor = (displayedWidth / rawImage.getWidth()) * renderScale;

                for (Rectangle rect : signatureRects) {
                    if (rect.getUserData() instanceof SignatureInfo sig) {
                        float[] region = sig.getRegion();
                        if (region != null && region.length == 4) {
                            // region is x, y, w, h in PDF Space (Points)
                            // PDF coordinates usually have Y growing UP, but JavaFX Y grows DOWN.
                            // However, renderScale and normal render usually flips it or handles it?
                            // PDFBox renderImage renders top-down.
                            // Wait, PDF coordinates 0,0 is usually bottom-left.
                            // TextStripper and getRegion might return bottom-left? Not sure about PDFBox
                            // behavior for AcroForm.
                            // But renderImage generates a BufferedImage which is top-down.
                            // If region is standard PDF coords (bottom-left), we might need to flip Y.
                            // Let's assume region provided by PDFBox Widget is standard PDF (Bottom-Left).
                            // BUT, mainAreaRenderService renders the page content.
                            // Let's verify coordinate system in verification step.

                            // CORRECTING COORD SYSTEM ASSUMPTION:
                            // PDAnnotationWidget.getRectangle() returns PDRectangle.
                            // This is in PDF User Space.
                            // PDFRenderer renders to image. The transformation from User Space to Device
                            // Space (Image) handles the Y-flip.
                            // We need to map PDF User Space Rect to Image Rect.
                            // If we use simple scaling, we assume 0,0 is top-left in both, which is FALSE
                            // for PDF.
                            // PDF 0,0 is Bottom-Left. Image 0,0 is Top-Left.
                            // We need page Height in User Space to flip Y.
                            // height = region[3] is height.
                            // y = region[1] is bottom-y.

                            // Wait, Image pixels exactly match PDF page visually.
                            // If I have a point (x,y) in PDF (Bottom-Left), its Y in Image (Top-Left) is
                            // (PageHeight - y).
                            // We need the page height in PDF points.

                            // We don't have Page Height easily here.
                            // But wait, finishSelection logic:
                            // float pdfY = (float) (viewY / effectiveScaleY)
                            // It assumes direct scaling. This implies either:
                            // 1. finishSelection calculates PDF coordinates assuming Top-Left 0,0 (which
                            // might be wrong for PDF backend but consistent for UI).
                            // 2. OR renderScale handles Y-flip? No, scale is scalar.

                            // Let's stick to simple scaling first. If Y is wrong (inverted), we will see it
                            // in verification and fix it.
                            // PDFBox often returns coordinates that might need flipping depending on
                            // context.
                            // But here we are drawing ON TOP of the image.
                            // If the image is rendered top-down, and we draw top-down.
                            // If PDRectangle is bottom-up, we need to flip.

                            // For now, let's implement simple scaling.
                            // REASON: PDRectangle often is just a box. When rendered, it appears at some
                            // visual location.
                            // Implementation Step 1: Simple Scale. Step 2: Fix if inverted.

                            rect.setX(region[0] * scaleFactor);
                            // If we need to flip Y: rect.setY((PageHeight - (region[1] + region[3])) *
                            // scaleFactor)
                            // But I don't have PageHeight.
                            // Wait, PDRectangle from widget is [x, y, w, h].
                            // Let's try simple scaling.

                            // Actually, let's try to infer if we need flip.
                            // existing finishSelection converts View -> PDF by simple division.
                            // If that works for "Signing Mode" (where user draws a box and we send it to
                            // backend),
                            // then the backend expects coordinates in whatever system finishSelection
                            // produces.
                            // If finishSelection produces Top-Left coords, and backend expects Bottom-Left,
                            // then signature will be wrong place.
                            // BUT, the user prompt says: "Correcting Signature Rectangle Positions".
                            // Wait, that was a previous conversation.

                            // Let's look at `SignatureService.createSignTask`.
                            // It takes x,y,w,h.
                            // It uses `PDFSigner`.
                            // If `PDFSigner` expects PDF coordinates (Bottom-Left), and we send Top-Left...
                            // The previous tasks imply we might have issues.

                            // However, for THIS task (viewing existing signatures), we are taking
                            // coordinates FROM PDF (via SignatureExtractor/Widget).
                            // If Widget says X=100, Y=100 (Bottom-Left), and we draw at 100,100 (Top-Left),
                            // it will be at bottom of page visually vs top.
                            // Yes, we likely need to flip Y.
                            // To flip Y, we need Page Height.
                            // Page Height (PDF Points) ~ rawImage.getHeight() / renderScale.

                            double pdfPageHeight = rawImage.getHeight() / mainAreaRenderService.getScale();
                            // Flip logic: PDF Y (bottom) to JavaFX Y (top)
                            // JavaFX Y = (PageHeight - (PDF_Y + PDF_H)) * scale
                            // or JavaFX Y = (PageHeight - PDF_Top_Y) * scale
                            // PDF_Top_Y = PDF_Bottom_Y + PDF_H

                            double pdfBottomY = region[1];
                            double pdfH = region[3];
                            double pdfTopY = pdfBottomY + pdfH;

                            double viewY = (pdfPageHeight - pdfTopY) * scaleFactor;

                            rect.setY(viewY);
                            rect.setWidth(region[2] * scaleFactor);
                            rect.setHeight(region[3] * scaleFactor);

                            // NOTE: This assumes standard PDF coordinate system.
                        }
                    }
                }
            }

            private void ensureVisible(Node node) {
                Bounds viewport = getViewportBounds();

                double contentHeight = getContent().localToScene(getContent().getBoundsInLocal()).getHeight();
                double nodeMinY = node.localToScene(node.getBoundsInLocal()).getMinY();
                double nodeMaxY = node.localToScene(node.getBoundsInLocal()).getMaxY();

                double vValueCurrent = getVvalue();
                double vValueDelta = 0;

                if (nodeMaxY < Math.abs(viewport.getMinY())) {
                    vValueDelta = (nodeMinY - viewport.getHeight()) / contentHeight;
                } else if (nodeMinY > viewport.getHeight() + viewport.getMinY()) {
                    vValueDelta = (nodeMinY + viewport.getHeight()) / contentHeight;
                }

                setVvalue(vValueCurrent + vValueDelta);
            }
        };

        sp.getStyleClass().add("image-view-wrapper");
        sp.setMaxWidth(Region.USE_PREF_SIZE);
        sp.setMaxHeight(Region.USE_PREF_SIZE);

        return sp;
    }

    private Pane createPane() {
        Pane p = new Pane() {
            @Override
            protected void layoutChildren() {
                wrapper.resizeRelocate((getWidth() - wrapper.prefWidth(-1)) / 2,
                        (getHeight() - wrapper.prefHeight(-1)) / 2, wrapper.prefWidth(-1), wrapper.prefHeight(-1));
            }
        };
        Group group = new Group(wrapper);
        p.getChildren().addAll(group);
        return p;
    }

    private void setupGeneralSettings() {
        setFitToWidth(true);
        setFitToHeight(true);
        setPannable(true);
    }

    private void setupNavigationEvents() {
        setupKeyNavigation();
        setupScrollNavigation();
    }

    private void setupKeyNavigation() {
        addEventHandler(KeyEvent.KEY_PRESSED, evt -> {
            switch (evt.getCode()) {
                case UP, LEFT, PAGE_UP, HOME:
                    if (getVvalue() == 0 || pdfView.isShowAll() || evt.getCode() == KeyCode.LEFT) {
                        requestedVValue.set(1);
                        pdfView.gotoPreviousPage();
                    }
                    break;
                case DOWN, RIGHT, PAGE_DOWN, END:
                    if (getVvalue() == 1 || pdfView.isShowAll() || evt.getCode() == KeyCode.RIGHT) {
                        requestedVValue.set(0);
                        pdfView.gotoNextPage();
                    }
                    break;
                default:
                    break;
            }
        });
    }

    private void setupScrollNavigation() {
        addEventHandler(ScrollEvent.SCROLL, evt -> {
            if (evt.isInertia()) {
                return;
            }

            boolean success = false;

            if (evt.getDeltaY() > 0) {
                success = pdfView.getPage() > 0;
                pagerService.setUp(true);
            } else if (evt.getDeltaY() < 0) {
                success = pdfView.getPage() < pdfView.getDocument().getNumberOfPages() - 1;
                pagerService.setUp(false);
            }

            if (success && !pagerService.isRunning()) {
                pagerService.restart();
                evt.consume();
            }
        });
    }

    private void setupRenderService(Executor executor) {
        mainAreaRenderService.setExecutor(executor);
        mainAreaRenderService.scaleProperty().bind(pdfView.pageScaleProperty().multiply(pdfView.zoomFactorProperty()));
        mainAreaRenderService.pageProperty().bind(pdfView.pageProperty());

        mainAreaRenderService.setOnSucceeded(evt -> {
            double vValue = requestedVValue.get();
            if (vValue != -1) {
                setVvalue(vValue);
                requestedVValue.set(-1);
            }
        });

        mainAreaRenderService.valueProperty().addListener(it -> {
            Image img = mainAreaRenderService.getValue();
            if (img != null) {
                setImage(img);
            }
            wrapper.requestLayout(); // bouncer needs layout now
        });

        pdfView.getSearchResults().addListener((Observable it) -> mainAreaRenderService.restart());
    }

    private void setupAdditionalBindings() {
        pdfView.selectedSearchResultProperty().addListener(it -> bounceSearchResult());
        pdfView.selectedSearchResultProperty().addListener(it -> wrapper.requestLayout());
        pdfView.selectedSignatureProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                pdfView.setPage(newVal.getPageNumber());
            }
        });

        wrapper.rotateProperty().bind(pdfView.pageRotationProperty());

        pdfView.isSigningModeProperty().addListener((obs, oldVal, newVal) -> {
            if (Boolean.TRUE.equals(newVal)) {
                setPannable(false);
                pane.setCursor(Cursor.CROSSHAIR);
            } else {
                setPannable(true);
                pane.setCursor(Cursor.DEFAULT);
            }
        });

        pdfView.showAllProperty().addListener(it -> {
            updateScrollbarPolicies();
            layoutImage();
            requestLayout();
        });

        pdfView.pageRotationProperty().addListener(it -> {
            updateScrollbarPolicies();
            layoutImage();
        });

        pdfView.zoomFactorProperty().addListener(it -> {
            updateScrollbarPolicies();
            requestLayout();
        });

        pdfView.signaturesProperty().addListener((Observable it) -> recreateSignatureRects());
        pdfView.pageProperty().addListener(it -> recreateSignatureRects());
    }

    private void recreateSignatureRects() {
        wrapper.getChildren().removeAll(signatureRects);
        signatureRects.clear();

        if (pdfView.getSignatures() != null) {
            int currentPage = pdfView.getPage();
            for (SignatureInfo sig : pdfView.getSignatures()) {
                if (sig.getPageNumber() == currentPage && sig.getRegion() != null) {
                    Rectangle rect = new Rectangle();
                    rect.setUserData(sig);
                    rect.setManaged(false);
                    // Initial style
                    rect.setFill(Color.TRANSPARENT);

                    // Interactions
                    rect.setOnMouseEntered(e -> rect.setFill(Color.LIGHTBLUE.deriveColor(0, 1, 1, 0.5)));
                    rect.setOnMouseExited(e -> rect.setFill(Color.TRANSPARENT));
                    rect.setOnMouseClicked(e -> {
                        pdfView.setSelectedSignature(sig);
                        e.consume();
                    });

                    signatureRects.add(rect);
                }
            }
        }

        // Add new rects to wrapper, ensuring correct z-order (between image and
        // bouncer? or on top?)
        // layoutImage() resets everything. But if we update dynamically...
        // We should insert them.
        if (imageView != null) {
            List<Node> children = new ArrayList<>();
            children.add(imageView);
            children.addAll(signatureRects);
            children.add(bouncer);
            wrapper.getChildren().setAll(children);
        }

        wrapper.requestLayout();
    }

    private void setupViewportListener() {
        /*
         * THIS HAS TO BE AN INVALIDATION LISTENER AND NOT A CHANGE LISTENER, OTHERWISE
         * ZOOMING WILL NOT WORK.
         */
        viewportBoundsProperty().addListener(it -> updatePaneDimensions(getViewportBounds()));
    }

    private void updatePaneDimensions(Bounds bounds) {
        pane.setPrefWidth(Region.USE_COMPUTED_SIZE);
        pane.setMinWidth(Region.USE_COMPUTED_SIZE);
        pane.setPrefHeight(Region.USE_COMPUTED_SIZE);
        pane.setMinHeight(Region.USE_COMPUTED_SIZE);

        if (isPortrait()) {
            applyPortraitDimensions(bounds);
        } else {
            applyLandscapeDimensions(bounds);
        }
        updateSize();
    }

    private void applyPortraitDimensions(Bounds bounds) {
        final double prefWidth = bounds.getWidth() * pdfView.getZoomFactor() - 5;
        pane.setPrefWidth(prefWidth);
        pane.setMinWidth(prefWidth);

        if (pdfView.isShowAll()) {
            pane.setPrefHeight(bounds.getHeight() - 5);
        } else {
            Image img = getImage();
            if (img != null) {
                double scale = bounds.getWidth() / img.getWidth();
                double scaledImageHeight = img.getHeight() * scale;
                final double prefHeight = scaledImageHeight * pdfView.getZoomFactor();
                pane.setPrefHeight(prefHeight);
                pane.setMinHeight(prefHeight);
            }
        }
    }

    private void applyLandscapeDimensions(Bounds bounds) {
        final double prefHeight = bounds.getHeight() * pdfView.getZoomFactor() - 5;
        pane.setPrefHeight(prefHeight);
        pane.setMinHeight(prefHeight);

        if (pdfView.isShowAll()) {
            pane.setPrefWidth(bounds.getWidth() - 5);
        } else {
            Image img = getImage();
            if (img != null) {
                double scale = bounds.getHeight() / img.getWidth();
                double scaledImageHeight = img.getHeight() * scale;
                final double prefWidth = scaledImageHeight * pdfView.getZoomFactor();
                pane.setPrefWidth(prefWidth);
                pane.setMinWidth(prefWidth);
            }
        }
    }
}
