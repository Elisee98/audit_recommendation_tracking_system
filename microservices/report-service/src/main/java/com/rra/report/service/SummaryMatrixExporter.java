package com.rra.report.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

import com.rra.report.dto.SummaryMatrixResponse;
import com.rra.report.dto.SummaryMatrixSection;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

/** .xlsx renderer. Status fills reuse statusTokens.js STATUS_PALETTE bg values. */
@Component
public class SummaryMatrixExporter {

    static final String[] HEADERS = {
            "Department / Unit", "TNR (A)", "FI (B)", "PI (C)", "NI (D)",
            "N/A", "Beyond Control", "C + D", "% FI", "% PI", "% NI", "% C+D" };

    public byte[] toXlsx(SummaryMatrixResponse matrix) throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            SummaryMatrixStyles s = new SummaryMatrixStyles(workbook);
            Sheet sheet = workbook.createSheet("Summary Matrix");
            int rowIdx = 0;
            rowIdx = writeTitle(sheet, matrix, s, rowIdx);
            for (SummaryMatrixSection section : matrix.getSections()) {
                rowIdx = SummaryMatrixSheetWriter.writeSection(sheet, section, s, rowIdx, HEADERS);
            }
            Row legend = sheet.createRow(rowIdx++);
            legend.createCell(0).setCellValue("Legend (ARTS status colors): FI green, PI amber, NI red, N/A blue, Beyond grey");
            sheet.addMergedRegion(new CellRangeAddress(
                    legend.getRowNum(), legend.getRowNum(), 0, HEADERS.length - 1));
            for (int i = 0; i < HEADERS.length; i++) {
                sheet.autoSizeColumn(i);
                int w = sheet.getColumnWidth(i);
                if (w < 2800) sheet.setColumnWidth(i, 2800);
                if (w > 14000) sheet.setColumnWidth(i, 14000);
            }
            sheet.createFreezePane(0, 3);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return out.toByteArray();
        }
    }

    private int writeTitle(Sheet sheet, SummaryMatrixResponse matrix, SummaryMatrixStyles s, int rowIdx) {
        Row titleRow = sheet.createRow(rowIdx++);
        Cell titleCell = titleRow.createCell(0);
        titleCell.setCellValue("ARTS — Excel Summary Matrix (" + matrix.getPeriod().getLabel() + ")");
        titleCell.setCellStyle(s.title());
        sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, HEADERS.length - 1));
        Row scopeRow = sheet.createRow(rowIdx++);
        scopeRow.createCell(0).setCellValue("Scope: " + displayScope(matrix.getScope()));
        sheet.addMergedRegion(new CellRangeAddress(1, 1, 0, HEADERS.length - 1));
        return rowIdx;
    }

    /** Data-only display mapping: internal ORGANIZATION code renders as Rwanda Revenue Authority. */
    static String displayScope(String scope) {
        if (scope == null) return "";
        if ("ORGANIZATION".equalsIgnoreCase(scope.trim())) return "Rwanda Revenue Authority";
        return scope;
    }
}
