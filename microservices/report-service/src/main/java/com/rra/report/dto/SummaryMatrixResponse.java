package com.rra.report.dto;

import java.util.ArrayList;
import java.util.List;

/** JSON preview of the Summary Matrix for the selected reporting period. */
public class SummaryMatrixResponse {

    private SummaryMatrixPeriod period;
    private String scope;
    private List<SummaryMatrixSection> sections = new ArrayList<>();

    public SummaryMatrixResponse() {}

    public SummaryMatrixPeriod getPeriod() { return period; }
    public void setPeriod(SummaryMatrixPeriod period) { this.period = period; }
    public String getScope() { return scope; }
    public void setScope(String scope) { this.scope = scope; }
    public List<SummaryMatrixSection> getSections() { return sections; }
    public void setSections(List<SummaryMatrixSection> sections) { this.sections = sections; }
}
