package org.vgca.qsignpdf.ui.viewer.service;

import javafx.concurrent.Service;
import javafx.concurrent.Task;
import org.apache.commons.lang3.StringUtils;
import org.vgca.qsignpdf.ui.viewer.PDFView;
import org.vgca.qsignpdf.ui.viewer.model.Document;
import org.vgca.qsignpdf.ui.viewer.model.SearchableDocument;
import org.vgca.qsignpdf.ui.viewer.model.SearchResult;

import java.util.Collections;
import java.util.List;

public class SearchService extends Service<List<SearchResult>> {

    private final PDFView pdfView;

    public SearchService(PDFView pdfView) {
        this.pdfView = pdfView;
    }

    @Override
    protected Task<List<SearchResult>> createTask() {
        Document document = pdfView.getDocument();

        if (document instanceof SearchableDocument searchableDocument) {
            return new SearchTask(searchableDocument, pdfView.getSearchText());
        } else {
            throw new SearchException("Document is not searchable.");
        }
    }

    private static class SearchTask extends Task<List<SearchResult>> {

        private final SearchableDocument document;
        private final String searchText;

        public SearchTask(SearchableDocument document, String searchText) {
            this.document = document;
            this.searchText = searchText;
        }

        @Override
        protected List<SearchResult> call() throws Exception {
            if (StringUtils.isBlank(searchText)) {
                return Collections.emptyList();
            }

            Thread.sleep(300);

            if (isCancelled()) {
                return Collections.emptyList();
            }

            return document.getSearchResults(searchText);
        }
    }

    private static class SearchException extends RuntimeException {
        public SearchException(String message) {
            super(message);
        }
    }
}
