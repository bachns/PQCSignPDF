package org.vgca.qsignpdf.ui.viewer.model;

import java.awt.image.BufferedImage;
import java.awt.print.Pageable;

public interface Document {

    BufferedImage renderPage(int pageNumber, float scale);

    int getNumberOfPages();

    boolean isLandscape(int pageNumber);

    Pageable getPageable();

    void close();
}
