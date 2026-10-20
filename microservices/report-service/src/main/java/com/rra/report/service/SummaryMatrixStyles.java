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

/** Workbook styles. Bg fills reuse statusTokens.js STATUS_PALETTE bg hex. */
final class SummaryMatrixStyles {

    private final CellStyle title;
    private final CellStyle section;
    private final CellStyle header;
    private final CellStyle label;
    private final CellStyle totalLabel;
    private final CellStyle number;
    private final CellStyle totalNumber;
    private final CellStyle pct;
    private final CellStyle totalPct;
    private final CellStyle fi;
    private final CellStyle pi;
    private final CellStyle ni;
    private final CellStyle na;
    private final CellStyle beyond;

    SummaryMatrixStyles(Workbook workbook) {
        this.title = title(workbook);
        this.section = fill(workbook, "#0a2e5c", true, 12);
        this.header = fill(workbook, "#e2e8f0", true, 10);
        this.label = bordered(workbook, false);
        this.totalLabel = fill(workbook, "#f1f5f9", true, 10);
        this.number = centered(workbook, false);
        this.totalNumber = centeredFill(workbook, "#f1f5f9", true);
        this.pct = pct(workbook, null, false);
        this.totalPct = pct(workbook, "#f1f5f9", true);
        this.fi = centeredFill(workbook, "#dcfce7", false);
        this.pi = centeredFill(workbook, "#fef3c7", false);
        this.ni = centeredFill(workbook, "#fee2e2", false);
        this.na = centeredFill(workbook, "#eff6fe", false);
        this.beyond = centeredFill(workbook, "#f1f5f9", false);
    }

    CellStyle title() { return title; }
    CellStyle section() { return section; }
    CellStyle header() { return header; }
    CellStyle label() { return label; }
    CellStyle totalLabel() { return totalLabel; }
    CellStyle number() { return number; }
    CellStyle totalNumber() { return totalNumber; }
    CellStyle pct() { return pct; }
    CellStyle totalPct() { return totalPct; }
    CellStyle fi() { return fi; }
    CellStyle pi() { return pi; }
    CellStyle ni() { return ni; }
    CellStyle na() { return na; }
    CellStyle beyond() { return beyond; }

    private static CellStyle title(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        font.setFontHeightInPoints((short) 14);
        style.setFont(font);
        style.setAlignment(HorizontalAlignment.CENTER);
        return style;
    }

    private static CellStyle bordered(Workbook workbook, boolean bold) {
        CellStyle style = workbook.createCellStyle();
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setWrapText(true);
        if (bold) {
            Font font = workbook.createFont();
            font.setBold(true);
            style.setFont(font);
        }
        return style;
    }

    private static CellStyle centered(Workbook workbook, boolean bold) {
        CellStyle style = bordered(workbook, bold);
        style.setAlignment(HorizontalAlignment.CENTER);
        return style;
    }

    private static CellStyle fill(Workbook workbook, String bgHex, boolean bold, int size) {
        XSSFCellStyle style = (XSSFCellStyle) workbook.createCellStyle();
        style.setFillForegroundColor(new XSSFColor(hex(bgHex), null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        Font font = workbook.createFont();
        font.setBold(bold);
        font.setFontHeightInPoints((short) size);
        // Data-only visibility fix: dark navy section bar must use white font (was black-on-dark = invisible).
        if ("#0a2e5c".equalsIgnoreCase(bgHex)) {
            font.setColor(IndexedColors.WHITE.getIndex());
        }
        style.setFont(font);
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setWrapText(true);
        return style;
    }

    private static CellStyle centeredFill(Workbook workbook, String bgHex, boolean bold) {
        CellStyle style = fill(workbook, bgHex, bold, 10);
        style.setAlignment(HorizontalAlignment.CENTER);
        return style;
    }

    private static CellStyle pct(Workbook workbook, String bgHex, boolean bold) {
        CellStyle style = bgHex == null ? centered(workbook, bold) : centeredFill(workbook, bgHex, bold);
        style.setDataFormat(workbook.createDataFormat().getFormat("0.0%"));
        return style;
    }

    private static byte[] hex(String hex) {
        String clean = hex.startsWith("#") ? hex.substring(1) : hex;
        return new byte[] {
                (byte) Integer.parseInt(clean.substring(0, 2), 16),
                (byte) Integer.parseInt(clean.substring(2, 4), 16),
                (byte) Integer.parseInt(clean.substring(4, 6), 16) };
    }
}
