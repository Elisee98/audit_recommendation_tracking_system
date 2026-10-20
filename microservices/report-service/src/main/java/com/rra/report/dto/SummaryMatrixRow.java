package com.rra.report.dto;

/** One matrix row: TNR (A), FI (B), PI (C), NI (D), N/A, Beyond, C+D, percentages. */
public class SummaryMatrixRow {

    private String label;
    private long tnr;
    private long fi;
    private long pi;
    private long ni;
    private long notApplicable;
    private long beyondControl;
    private long cPlusD;
    private double pctFi;
    private double pctPi;
    private double pctNi;
    private double pctCPlusD;

    public SummaryMatrixRow() {}

    public SummaryMatrixRow(String label) {
        this.label = label;
    }

    public static SummaryMatrixRow total(String label, java.util.List<SummaryMatrixRow> rows) {
        SummaryMatrixRow t = new SummaryMatrixRow(label);
        for (SummaryMatrixRow r : rows) {
            t.tnr += r.tnr;
            t.fi += r.fi;
            t.pi += r.pi;
            t.ni += r.ni;
            t.notApplicable += r.notApplicable;
            t.beyondControl += r.beyondControl;
        }
        t.finish();
        return t;
    }

    /** C+D = PI + NI; percentages use TNR denominator; zero denominator stays 0. */
    public void finish() {
        this.cPlusD = this.pi + this.ni;
        if (this.tnr <= 0) {
            this.pctFi = 0; this.pctPi = 0; this.pctNi = 0; this.pctCPlusD = 0;
            return;
        }
        this.pctFi = round1(this.fi * 100.0 / this.tnr);
        this.pctPi = round1(this.pi * 100.0 / this.tnr);
        this.pctNi = round1(this.ni * 100.0 / this.tnr);
        this.pctCPlusD = round1(this.cPlusD * 100.0 / this.tnr);
    }

    private static double round1(double v) { return Math.round(v * 10.0) / 10.0; }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public long getTnr() { return tnr; }
    public void setTnr(long tnr) { this.tnr = tnr; }
    public long getFi() { return fi; }
    public void setFi(long fi) { this.fi = fi; }
    public long getPi() { return pi; }
    public void setPi(long pi) { this.pi = pi; }
    public long getNi() { return ni; }
    public void setNi(long ni) { this.ni = ni; }
    public long getNotApplicable() { return notApplicable; }
    public void setNotApplicable(long v) { this.notApplicable = v; }
    public long getBeyondControl() { return beyondControl; }
    public void setBeyondControl(long v) { this.beyondControl = v; }
    public long getCPlusD() { return cPlusD; }
    public void setCPlusD(long v) { this.cPlusD = v; }
    public double getPctFi() { return pctFi; }
    public void setPctFi(double v) { this.pctFi = v; }
    public double getPctPi() { return pctPi; }
    public void setPctPi(double v) { this.pctPi = v; }
    public double getPctNi() { return pctNi; }
    public void setPctNi(double v) { this.pctNi = v; }
    public double getPctCPlusD() { return pctCPlusD; }
    public void setPctCPlusD(double v) { this.pctCPlusD = v; }
}
