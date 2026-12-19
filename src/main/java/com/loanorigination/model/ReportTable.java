package com.loanorigination.model;

import java.util.Collections;
import java.util.List;

/**
 * Simple tabular container for SQL report output in the console.
 */
public class ReportTable {
    private final String title;
    private final List<String> headers;
    private final List<List<String>> rows;

    public ReportTable(String title, List<String> headers, List<List<String>> rows) {
        this.title = title;
        this.headers = Collections.unmodifiableList(headers);
        this.rows = Collections.unmodifiableList(rows);
    }

    public String getTitle() {
        return title;
    }

    public List<String> getHeaders() {
        return headers;
    }

    public List<List<String>> getRows() {
        return rows;
    }
}
