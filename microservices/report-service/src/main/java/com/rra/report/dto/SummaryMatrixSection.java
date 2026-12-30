package com.rra.report.dto;

import java.util.ArrayList;
import java.util.List;

/** One matrix section (OAG / Internal / QMS / Consolidated) with rows + total. */
public class SummaryMatrixSection {

    private String key;
    private String title;
 private List<SummaryMatrixRow> rows = new ArrayList<>();
    private SummaryMatrixRow total;

    public SummaryMatrixSection() {}

    public SummaryMatrixSection(String key, String title) {
        this.key = key;
        this.title = title;
    }

    public String getKey() { return key; }
    public void setKey(String key) { this.key = key; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public List<SummaryMatrixRow> getRows() { return rows; }
    public void setRows(List<SummaryMatrixRow> rows) { this.rows = rows; }
    public SummaryMatrixRow getTotal() { return total; }
    public void setTotal(SummaryMatrixRow total) { this.total = total; }
}
