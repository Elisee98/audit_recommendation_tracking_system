package com.rra.report.service;

import java.io.IOException;

import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

/** Shared CLEAR PDF helpers: navy/ink colors, pills, two-line wrap. */
final class ReportPdfCells {

    private ReportPdfCells() {}

    static void navy(PDPageContentStream cs) throws IOException {
        cs.setNonStrokingColor(0.04f, 0.18f, 0.36f);
    }

    static void black(PDPageContentStream cs) throws IOException {
        cs.setNonStrokingColor(0, 0, 0);
    }

    static void gray(PDPageContentStream cs) throws IOException {
        cs.setNonStrokingColor(0.29f, 0.33f, 0.41f);
    }

    static void textAt(PDPageContentStream cs, String text, float tx, float ty, float size) throws IOException {
        cs.beginText();
        cs.setFont(PDType1Font.HELVETICA, size);
        cs.setNonStrokingColor(0.12f, 0.16f, 0.23f);
        cs.newLineAtOffset(tx, ty);
        cs.showText(text == null ? "" : text);
        cs.endText();
    }

    static void pill(PDPageContentStream cs, float px, float py, float pw, float ph,
                     String label, String status, java.util.function.Function<String, String> sanitize)
            throws IOException {
        float[] bg = bg(status);
        float[] ink = ink(status);
        cs.setNonStrokingColor(bg[0], bg[1], bg[2]);
        cs.addRect(px, py, pw, ph);
        cs.fill();
        cs.beginText();
        cs.setFont(PDType1Font.HELVETICA_BOLD, 7f);
        cs.setNonStrokingColor(ink[0], ink[1], ink[2]);
        cs.newLineAtOffset(px + 4, py + 4);
        String shortLabel = label == null ? "" : label;
        if (shortLabel.length() > 20) shortLabel = shortLabel.substring(0, 17) + "...";
        cs.showText(sanitize.apply(shortLabel));
        cs.endText();
    }

    static float[] bg(String status) {
        String s = status == null ? "" : status.toUpperCase();
        if (s.contains("FULLY")) return new float[]{0.86f, 0.99f, 0.91f};
        if (s.contains("PARTIALLY") || s.contains("IN_PROGRESS") || s.contains("INPROGRESS"))
            return new float[]{1.0f, 0.95f, 0.78f};
        if (s.contains("NOT_IMPLEMENTED") || s.contains("NOTIMPLEMENTED")) return new float[]{1.0f, 0.89f, 0.89f};
        if (s.contains("NOT_APPLICABLE") || s.contains("NOTAPPLICABLE")) return new float[]{0.94f, 0.96f, 1.0f};
        return new float[]{0.95f, 0.96f, 0.98f};
    }

    static float[] ink(String status) {
        String s = status == null ? "" : status.toUpperCase();
        if (s.contains("FULLY")) return new float[]{0.09f, 0.39f, 0.20f};
        if (s.contains("PARTIALLY") || s.contains("IN_PROGRESS") || s.contains("INPROGRESS"))
            return new float[]{0.57f, 0.25f, 0.05f};
        if (s.contains("NOT_IMPLEMENTED") || s.contains("NOTIMPLEMENTED")) return new float[]{0.60f, 0.11f, 0.11f};
        if (s.contains("NOT_APPLICABLE") || s.contains("NOTAPPLICABLE")) return new float[]{0.05f, 0.25f, 0.49f};
        return new float[]{0.20f, 0.25f, 0.33f};
    }

    static String flagRole(String flag) {
        String f = flag == null ? "" : flag;
        if (f.startsWith("Overdue") || f.startsWith("Late")) return "NOT_IMPLEMENTED";
        if (f.startsWith("On track") || f.startsWith("On time")) return "FULLY_IMPLEMENTED";
        return "PENDING";
    }

    static String[] wrap2(String text, int perLine) {
        if (text == null) return new String[]{""};
        String t = text.replaceAll("\\s+", " ").trim();
        if (t.length() <= perLine) return new String[]{t};
        int cut = t.lastIndexOf(' ', perLine);
        if (cut < 20) cut = perLine;
        String l1 = t.substring(0, Math.min(cut, t.length()));
        String rest = t.substring(Math.min(cut, t.length())).trim();
        String l2 = rest.length() > perLine ? rest.substring(0, perLine - 3) + "..." : rest;
        return new String[]{l1, l2};
    }
}
