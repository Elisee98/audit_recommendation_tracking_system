package com.rra.report.service;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;

/** Shared CLEAR export styles. Colors reuse statusTokens.js STATUS_PALETTE. */
final class ReportExportStyles {

    private ReportExportStyles() {}

    static final byte[] NAVY = {(byte) 0x0A, (byte) 0x2E, (byte) 0x5C};

    static void thinBorders(CellStyle style) {
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
    }

    static CellStyle titleBand(Workbook workbook) {
        XSSFCellStyle style = (XSSFCellStyle) workbook.createCellStyle();
        style.setFillForegroundColor(new XSSFColor(NAVY, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        Font font = workbook.createFont();
        font.setBold(true);
        font.setFontHeightInPoints((short) 13);
        font.setColor(IndexedColors.WHITE.getIndex());
        style.setFont(font);
        return style;
    }

    static CellStyle headerNavy(Workbook workbook) {
        XSSFCellStyle style = (XSSFCellStyle) workbook.createCellStyle();
        style.setFillForegroundColor(new XSSFColor(NAVY, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setWrapText(true);
        thinBorders(style);
        Font font = workbook.createFont();
        font.setBold(true);
        font.setFontHeightInPoints((short) 10);
        font.setColor(IndexedColors.WHITE.getIndex());
        style.setFont(font);
        return style;
    }

    static CellStyle wrapTop(Workbook workbook, boolean centered) {
        CellStyle style = workbook.createCellStyle();
        style.setWrapText(true);
        style.setVerticalAlignment(VerticalAlignment.TOP);
        if (centered) style.setAlignment(HorizontalAlignment.CENTER);
        thinBorders(style);
        return style;
    }

    static CellStyle dateCell(Workbook workbook) {
        CellStyle style = wrapTop(workbook, true);
        style.setDataFormat(workbook.createDataFormat().getFormat("yyyy-mm-dd"));
        return style;
    }

    static CellStyle statusCell(Workbook workbook, String status) {
        String[] pal = palette(status);
        XSSFCellStyle style = (XSSFCellStyle) workbook.createCellStyle();
        style.setFillForegroundColor(new XSSFColor(hex(pal[0]), null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        Font font = workbook.createFont();
        font.setBold(true);
        font.setFontHeightInPoints((short) 9);
        style.setFont(font);
        ((org.apache.poi.xssf.usermodel.XSSFFont) font).setColor(new XSSFColor(hex(pal[1]), null));
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.TOP);
        style.setWrapText(true);
        thinBorders(style);
        return style;
    }

    static CellStyle flagCell(Workbook workbook, String flag) {
        String f = flag == null ? "" : flag;
        if (f.startsWith("Overdue") || f.startsWith("Late")) return statusCell(workbook, "NOT_IMPLEMENTED");
        if (f.startsWith("On track") || f.startsWith("On time")) return statusCell(workbook, "FULLY_IMPLEMENTED");
        return wrapTop(workbook, true);
    }

    /** {bg, ink} matching statusTokens.js STATUS_PALETTE. */
    static String[] palette(String status) {
        String s = status == null ? "" : status.toUpperCase();
        if (s.contains("FULLY")) return new String[]{"#dcfce7", "#166534"};
        if (s.contains("PARTIALLY") || s.contains("IN_PROGRESS") || s.contains("INPROGRESS"))
            return new String[]{"#fef3c7", "#92400e"};
        if (s.contains("NOT_IMPLEMENTED") || s.contains("NOTIMPLEMENTED")) return new String[]{"#fee2e2", "#991b1b"};
        if (s.contains("NOT_APPLICABLE") || s.contains("NOTAPPLICABLE")) return new String[]{"#eff6fe", "#0d3f7d"};
        return new String[]{"#f1f5f9", "#334155"};
    }

    static byte[] hex(String hex) {
        String clean = hex.startsWith("#") ? hex.substring(1) : hex;
        return new byte[]{
                (byte) Integer.parseInt(clean.substring(0, 2), 16),
                (byte) Integer.parseInt(clean.substring(2, 4), 16),
                (byte) Integer.parseInt(clean.substring(4, 6), 16)};
    }

    /** Human labels for export (NOT_IMPLEMENTED -> Not implemented). */
    static String humanStatus(String status) {
        if (status == null || status.isBlank()) return "";
        return switch (status.trim().toUpperCase()) {
            case "FULLY_IMPLEMENTED" -> "Fully implemented";
            case "PARTIALLY_IMPLEMENTED" -> "Partially implemented";
            case "IN_PROGRESS" -> "In progress";
            case "NOT_IMPLEMENTED" -> "Not implemented";
            case "NOT_APPLICABLE" -> "Not applicable";
            case "BEYOND_RRA_MANAGEMENT_CONTROL" -> "Beyond RRA control";
            case "PENDING" -> "Pending review";
            default -> {
                String w = status.replace('_', ' ').toLowerCase().trim();
                yield w.isEmpty() ? "" : Character.toUpperCase(w.charAt(0)) + w.substring(1);
            }
        };
    }
}
