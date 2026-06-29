package org.vgca.qsignpdf.ui.viewer.model;

import javafx.geometry.Rectangle2D;

public record SearchResult(String searchText, String textSnippet, int pageNumber,
        Rectangle2D marker) implements Comparable<SearchResult> {

    public Rectangle2D getScaledMarker(double scale) {
        return new Rectangle2D(marker.getMinX() * scale, marker.getMinY() * scale, marker.getWidth() * scale,
                marker.getHeight() * scale);
    }

    @Override
    public int compareTo(SearchResult other) {
        int result = Integer.compare(pageNumber, other.pageNumber);
        if (result == 0) {
            result = Double.compare(marker().getMinY(), other.marker().getMinY());
        }
        return result;
    }

}
