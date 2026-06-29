package org.vgca.qsignpdf.ui.viewer.model;

import java.util.List;

public interface SearchableDocument extends Document {
    List<SearchResult> getSearchResults(String searchText);
}
