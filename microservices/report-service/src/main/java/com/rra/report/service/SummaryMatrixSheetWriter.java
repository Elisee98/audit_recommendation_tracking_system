package com.rra.report.service;

import java.util.List;

import com.rra.report.dto.SummaryMatrixRow;
import com.rra.report.dto.SummaryMatrixSection;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;

/** Section + row writer for the Summary Matrix sheet. */
final class SummaryMatrixSheetWriter {

    private SummaryMatrixSheetWriter() {}

    static int writeSection(Sheet sheet, SummaryMatrixSection section, SummaryMatrixStyles s,
                            int rowIdx, String[] headers) {
        Row sectionRow = sheet.createRow(rowIdx++);
        Cell sectionCell = sectionRow.createCell(0);
        sectionCell.setCellValue(section.getTitle());
        sectionCell.setCellStyle(s.section());
        sheet.addMergedRegion(new CellRangeAddress(
                sectionRow.getRowNum(), sectionRow.getRowNum(), 0, headers.length - 1));
        Row headerRow = sheet.createRow(rowIdx++);
        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(s.header());
        }
        List<SummaryMatrixRow> rows = section.getRows();
        if (rows == null || rows.isEmpty()) {
            Row empty = sheet.createRow(rowIdx++);
            Cell cell = empty.createCell(0);
            cell.setCellValue("No records in this period (0%)");
            cell.setCellStyle(s.label());
        } else {
            for (SummaryMatrixRow r : rows) {
                writeDataRow(sheet.createRow(rowIdx++), r, s);
            }
        }
        if (section.getTotal() != null) {
            writeTotalRow(sheet.createRow(rowIdx++), section.getTotal(), s);
        }
        return rowIdx;
    }

    static void writeDataRow(Row row, SummaryMatrixRow r, SummaryMatrixStyles s) {
        SummaryMatrixCells.text(row, 0, r.getLabel(), s.label());
        SummaryMatrixCells.num(row, 1, r.getTnr(), s.number());
        SummaryMatrixCells.num(row, 2, r.getFi(), s.fi());
        SummaryMatrixCells.num(row, 3, r.getPi(), s.pi());
        SummaryMatrixCells.num(row, 4, r.getNi(), s.ni());
        SummaryMatrixCells.num(row, 5, r.getNotApplicable(), s.na());
        SummaryMatrixCells.num(row, 6, r.getBeyondControl(), s.beyond());
        SummaryMatrixCells.num(row, 7, r.getCPlusD(), s.number());
        SummaryMatrixCells.pct(row, 8, r.getPctFi(), s.pct());
        SummaryMatrixCells.pct(row, 9, r.getPctPi(), s.pct());
        SummaryMatrixCells.pct(row, 10, r.getPctNi(), s.pct());
        SummaryMatrixCells.pct(row, 11, r.getPctCPlusD(), s.pct());
    }

    static void writeTotalRow(Row row, SummaryMatrixRow r, SummaryMatrixStyles s) {
        SummaryMatrixCells.text(row, 0, r.getLabel(), s.totalLabel());
        SummaryMatrixCells.num(row, 1, r.getTnr(), s.totalNumber());
        SummaryMatrixCells.num(row, 2, r.getFi(), s.totalNumber());
        SummaryMatrixCells.num(row, 3, r.getPi(), s.totalNumber());
        SummaryMatrixCells.num(row, 4, r.getNi(), s.totalNumber());
        SummaryMatrixCells.num(row, 5, r.getNotApplicable(), s.totalNumber());
        SummaryMatrixCells.num(row, 6, r.getBeyondControl(), s.totalNumber());
        SummaryMatrixCells.num(row, 7, r.getCPlusD(), s.totalNumber());
        SummaryMatrixCells.pct(row, 8, r.getPctFi(), s.totalPct());
        SummaryMatrixCells.pct(row, 9, r.getPctPi(), s.totalPct());
        SummaryMatrixCells.pct(row, 10, r.getPctNi(), s.totalPct());
        SummaryMatrixCells.pct(row, 11, r.getPctCPlusD(), s.totalPct());
    }
}
