package com.rra.report.service;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;

/** Numeric cells stay numeric; percentages stored as fractions with % format. */
final class SummaryMatrixCells {

    private SummaryMatrixCells() {}

    static void text(Row row, int col, String value, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value == null ? "" : value);
        cell.setCellStyle(style);
    }

    static void num(Row row, int col, long value, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue((double) value);
        cell.setCellStyle(style);
    }

    static void pct(Row row, int col, double percent, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue(percent / 100.0);
        cell.setCellStyle(style);
    }
}
