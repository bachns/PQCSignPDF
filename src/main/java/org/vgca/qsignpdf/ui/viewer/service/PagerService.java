package org.vgca.qsignpdf.ui.viewer.service;

import javafx.application.Platform;
import javafx.beans.property.DoubleProperty;
import javafx.concurrent.Service;
import javafx.concurrent.Task;
import lombok.Setter;
import org.vgca.qsignpdf.ui.viewer.PDFView;

@Setter
public class PagerService extends Service<Void> {
    private final PDFView pdfView;
    private final DoubleProperty requestedVValue;
    private boolean up;

    public PagerService(PDFView pdfView, DoubleProperty requestedVValue) {
        this.pdfView = pdfView;
        this.requestedVValue = requestedVValue;
    }

    @Override
    protected Task<Void> createTask() {
        return new PagerTask(pdfView, up);
    }

    class PagerTask extends Task<Void> {
        private final PDFView pdfView;
        private final boolean up;

        public PagerTask(PDFView pdfView, boolean up) {
            this.pdfView = pdfView;
            this.up = up;
        }

        @Override
        protected Void call() throws Exception {
            Thread.sleep(100);
            Platform.runLater(() -> {
                if (up) {
                    pdfView.gotoPreviousPage();
                    requestedVValue.set(1);
                } else {
                    pdfView.gotoNextPage();
                    requestedVValue.set(0);
                }
            });

            return null;
        }
    }
}


