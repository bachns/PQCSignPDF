package org.vgca.qsignpdf.ui.viewer.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import lombok.Getter;

@Getter
public class PageSearchResult implements Comparable<PageSearchResult> {

    private final int pageNumber;
    private final String searchText;
    private final List<SearchResult> items = new ArrayList<>();

    public PageSearchResult(int pageNumber, String searchText) {
        if (pageNumber < 0) {
            throw new IllegalArgumentException("Page number must be non-negative");
        }
        this.pageNumber = pageNumber;
        this.searchText = Objects.requireNonNull(searchText, "Search text cannot be null");
    }

    public void addItem(SearchResult item) {
        if (item != null && item.pageNumber() == this.pageNumber) {
            items.add(item);
        }
    }

    @Override
    public int compareTo(PageSearchResult other) {
        return Integer.compare(this.pageNumber, other.pageNumber);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o == null || getClass() != o.getClass())
            return false;
        PageSearchResult that = (PageSearchResult) o;
        return pageNumber == that.pageNumber &&
                Objects.equals(searchText, that.searchText);
    }

    @Override
    public int hashCode() {
        return Objects.hash(pageNumber, searchText);
    }

    @Override
    public String toString() {
        return String.format("PageSearchResult{page=%d, text='%s', items=%d}",
                pageNumber, searchText, items.size());
    }
}