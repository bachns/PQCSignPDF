package org.vgca.qsignpdf.ui.viewer.impl;

import javafx.geometry.Rectangle2D;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.Strings;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.printing.PDFPageable;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.rendering.RenderDestination;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.vgca.qsignpdf.ui.viewer.model.SearchableDocument;
import org.vgca.qsignpdf.ui.viewer.model.SearchResult;
import org.vgca.qsignpdf.ui.viewer.exception.DocumentProcessingException;

import java.awt.image.BufferedImage;
import java.awt.print.Pageable;
import java.io.*;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

@Slf4j
public class PDFBoxDocument implements SearchableDocument {

    private static final int MARKER_PADDING = 2;

    @Getter
    private final PDDocument document;

    @Getter
    private final byte[] contentBytes;

    private final int numberOfPages;
    private final BitSet landscapeCache;

    public PDFBoxDocument(InputStream pdfInputStream) {
        try {
            this.contentBytes = pdfInputStream.readAllBytes();
            this.document = loadDocument();
            this.numberOfPages = document.getNumberOfPages();
            this.landscapeCache = buildLandscapeCache();
            log.debug("Loaded PDF document with {} pages", numberOfPages);
        } catch (IOException e) {
            log.error("Failed to load PDF from InputStream", e);
            throw new DocumentProcessingException(e);
        }
    }

    public PDFBoxDocument(File file) {
        try (FileInputStream inputStream = new FileInputStream(file)) {
            this.contentBytes = inputStream.readAllBytes();
            this.document = loadDocument();
            this.numberOfPages = document.getNumberOfPages();
            this.landscapeCache = buildLandscapeCache();
            log.debug("Loaded PDF document from file: {}", file.getAbsolutePath());
        } catch (IOException e) {
            log.error("Failed to load PDF from file: {}", file, e);
            throw new DocumentProcessingException(e);
        }
    }

    private PDDocument loadDocument() {
        try {
            return Loader.loadPDF(contentBytes);
        } catch (IOException e) {
            log.error("Failed to parse PDF content", e);
            throw new DocumentProcessingException(e);
        }
    }

    private BitSet buildLandscapeCache() {
        BitSet cache = new BitSet(numberOfPages);
        for (int i = 0; i < numberOfPages; i++) {
            cache.set(i, isPageLandscape(i));
        }
        return cache;
    }

    private boolean isPageLandscape(int pageIndex) {
        PDPage page = document.getPage(pageIndex);
        PDRectangle cropBox = page.getCropBox();
        return cropBox.getHeight() < cropBox.getWidth();
    }

    @Override
    public int getNumberOfPages() {
        return numberOfPages;
    }

    @Override
    public boolean isLandscape(int pageNumber) {
        return landscapeCache.get(pageNumber);
    }

    @Override
    public Pageable getPageable() {
        return new PDFPageable(createFreshDocument());
    }

    @Override
    public BufferedImage renderPage(int pageNumber, float scale) {
        try {
            PDFRenderer renderer = new PDFRenderer(document);
            return renderer.renderImage(pageNumber, scale, ImageType.ARGB, RenderDestination.VIEW);
        } catch (IOException e) {
            log.error("Failed to render page {}", pageNumber, e);
            throw new DocumentProcessingException(e);
        }
    }

    @Override
    public List<SearchResult> getSearchResults(String searchText) {
        List<SearchResult> results = new ArrayList<>();
        PDFTextStripper stripper = createSearchTextStripper(searchText, results);

        try (PDDocument doc = createFreshDocument(); Writer writer = Writer.nullWriter()) {
            stripper.writeText(doc, writer);
            log.debug("Found {} search results for '{}'", results.size(), searchText);
        } catch (IOException e) {
            log.error("Failed to search text in PDF", e);
            throw new DocumentProcessingException(e);
        }

        return results;
    }

    private PDFTextStripper createSearchTextStripper(String searchText, List<SearchResult> results) {
        return new PDFTextStripper() {
            private int currentPage = -1;

            @Override
            protected void startPage(PDPage page) {
                currentPage++;
            }

            @Override
            protected void writeString(String text, List<TextPosition> textPositions) {
                if (Strings.CI.contains(text, searchText)) {
                    Rectangle2D marker = calculateMarkerBounds(searchText, text, textPositions);
                    SearchResult result = new SearchResult(
                            searchText, text, currentPage, marker);
                    results.add(result);
                }
            }
        };
    }

    private Rectangle2D calculateMarkerBounds(String searchText, String snippetText,
            List<TextPosition> textPositions) {
        int startIndex = calculateStartIndex(searchText, snippetText, textPositions);
        return calculateBoundingBox(textPositions, startIndex, searchText.length());
    }

    private int calculateStartIndex(String searchText, String snippetText,
            List<TextPosition> textPositions) {
        int snippetStartIndex = snippetText.toLowerCase().indexOf(searchText.toLowerCase());
        int adjustment = 0;

        for (int i = 0; i < snippetStartIndex && i < textPositions.size(); i++) {
            int charCount = textPositions.get(i).getUnicode().length();
            if (charCount > 1) {
                adjustment += (charCount - 1);
            }
        }

        return snippetStartIndex - adjustment;
    }

    private Rectangle2D calculateBoundingBox(List<TextPosition> textPositions,
            int startIndex, int length) {
        float minX = Float.MAX_VALUE;
        float maxX = Float.MIN_VALUE;
        float minY = Float.MAX_VALUE;
        float maxY = Float.MIN_VALUE;

        int endIndex = Math.min(startIndex + length, textPositions.size());
        for (int i = startIndex; i < endIndex; i++) {
            TextPosition pos = textPositions.get(i);
            minX = Math.min(minX, pos.getXDirAdj());
            maxX = Math.max(maxX, pos.getXDirAdj() + pos.getWidth());
            minY = Math.min(minY, pos.getYDirAdj() - pos.getHeight());
            maxY = Math.max(maxY, pos.getYDirAdj());
        }

        return new Rectangle2D(
                minX - MARKER_PADDING,
                minY - MARKER_PADDING,
                maxX - minX + 2 * MARKER_PADDING,
                maxY - minY + 2 * MARKER_PADDING);
    }

    private PDDocument createFreshDocument() {
        return loadDocument();
    }

    @Override
    public void close() {
        try {
            if (document != null) {
                document.close();
                log.debug("Closed PDF document");
            }
        } catch (IOException e) {
            log.error("Failed to close PDF document", e);
            throw new DocumentProcessingException(e);
        }
    }
}