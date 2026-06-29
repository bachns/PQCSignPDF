package org.vgca.qsignpdf.ui.viewer.service;

import javafx.beans.InvalidationListener;
import javafx.beans.property.FloatProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleFloatProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.concurrent.Service;
import javafx.concurrent.Task;
import javafx.embed.swing.SwingFXUtils;
import javafx.geometry.Rectangle2D;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import org.vgca.qsignpdf.ui.viewer.PDFView;
import org.vgca.qsignpdf.ui.viewer.model.SearchResult;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;

public class RenderService extends Service<Image> {

    private final PDFView pdfView;
    private final boolean thumbnailRenderer;
    private final Map<Integer, Image> imageCache;
    private final FloatProperty scale = new SimpleFloatProperty();
    // initialize with -1 to ensure property fires
    private final IntegerProperty page = new SimpleIntegerProperty(-1);

    public RenderService(PDFView pdfView, Executor executor, Map<Integer, Image> imageCache,
            boolean thumbnailRenderer) {
        this.pdfView = pdfView;
        this.thumbnailRenderer = thumbnailRenderer;
        this.imageCache = imageCache;

        setExecutor(executor);

        InvalidationListener restartListener = it -> restart();
        page.addListener(restartListener);
        scale.addListener(restartListener);
    }

    public float getScale() {
        return scale.get();
    }

    public FloatProperty scaleProperty() {
        return scale;
    }

    public int getPage() {
        return page.get();
    }

    public void setPage(int page) {
        this.page.set(page);
    }

    public IntegerProperty pageProperty() {
        return page;
    }

    @Override
    protected Task<Image> createTask() {
        return new RenderTask(pdfView, thumbnailRenderer, getPage(), getScale());
    }

    private class RenderTask extends Task<Image> {
        private final PDFView pdfView;
        private final int page;
        private final float scale;
        private final boolean thumbnail;

        public RenderTask(PDFView pdfView, boolean thumbnail, int page, float scale) {
            this.pdfView = pdfView;
            this.thumbnail = thumbnail;
            this.page = page;
            this.scale = scale;
        }

        @Override
        public boolean cancel(boolean mayInterruptIfRunning) {
            return super.cancel(false);
        }

        @Override
        protected Image call() {
            if (page >= 0 && page < pdfView.getDocument().getNumberOfPages() && !isCancelled()) {
                Image renderedImage = renderPDFPage(page, scale);
                if (pdfView.isCacheThumbnails() && thumbnail) {
                    imageCache.put(page, renderedImage);
                }
                return renderedImage;
            }

            return null;
        }

        private Image renderPDFPage(int pageNumber, float scale) {
            BufferedImage bufferedImage = pdfView.getDocument().renderPage(pageNumber, scale);

            // only highlight search results in the main view (for performance reasons)
            if (!thumbnail) {
                highlightSearchResults(pageNumber, scale, bufferedImage);
            }

            return SwingFXUtils.toFXImage(bufferedImage, null);
        }

        private void highlightSearchResults(int pageNumber, float scale, BufferedImage bufferedImage) {
            List<SearchResult> searchResults = pdfView.getSearchResults().stream()
                    .filter(result -> result.pageNumber() == pageNumber)
                    .toList();

            if (!searchResults.isEmpty()) {
                Graphics2D graphics = (Graphics2D) bufferedImage.getGraphics();
                graphics.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, .5f));

                Color searchResultColor = pdfView.getSearchResultColor();

                graphics.setStroke(new BasicStroke(8));
                graphics.setColor(new java.awt.Color((int) (255 * searchResultColor.getRed()),
                        (int) (255 * searchResultColor.getGreen()), (int) (255 * searchResultColor.getBlue())));

                searchResults.forEach(result -> {
                    Rectangle2D highlightMarker = result.getScaledMarker(scale);
                    graphics.fillRect(
                            (int) highlightMarker.getMinX(),
                            (int) highlightMarker.getMinY(),
                            (int) highlightMarker.getWidth(),
                            (int) highlightMarker.getHeight());
                });
            }
        }
    }
}
