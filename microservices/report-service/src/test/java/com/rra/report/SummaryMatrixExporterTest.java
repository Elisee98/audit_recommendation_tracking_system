package com.rra.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import com.rra.report.dto.SummaryMatrixPeriod;
import com.rra.report.dto.SummaryMatrixResponse;
import com.rra.report.dto.SummaryMatrixRow;
import com.rra.report.dto.SummaryMatrixSection;
import com.rra.report.service.SummaryMatrixExporter;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.junit.jupiter.api.Test;

/** Workbook opens, headers/period present, numbers numeric, FI green fill reused. */
class SummaryMatrixExporterTest {

    private SummaryMatrixResponse sample() {
        SummaryMatrixResponse resp = new SummaryMatrixResponse();
        resp.setPeriod(new SummaryMatrixPeriod(
                java.time.LocalDate.of(2025, 7, 1), java.time.LocalDate.of(2026, 6, 30), "2025-07-01 to 2026-06-30"));
        resp.setScope("ORGANIZATION");
        SummaryMatrixSection section = new SummaryMatrixSection("INTERNAL", "Internal Audit Open Recommendations");
        SummaryMatrixRow row = new SummaryMatrixRow("Finance Department (FIND)");
        row.setTnr(4); row.setFi(1); row.setPi(1); row.setNi(1);
        row.setNotApplicable(1); row.setBeyondControl(0);
        row.finish();
        section.setRows(List.of(row));
        section.setTotal(SummaryMatrixRow.total("Total", List.of(row)));
        resp.setSections(List.of(section));
        return resp;
    }

    @Test
    void workbookHasHeadersNumbersAndStatusFill() throws Exception {
        byte[] bytes = new SummaryMatrixExporter().toXlsx(sample());
        try (Workbook workbook = WorkbookFactory.create(new java.io.ByteArrayInputStream(bytes))) {
            Sheet sheet = workbook.getSheet("Summary Matrix");
            boolean foundTitle = false;
            boolean foundHeader = false;
            for (Row row : sheet) {
                for (int i = 0; i < 12; i++) {
                    var cell = row.getCell(i);
                    if (cell == null) continue;
                    String text = cell.getCellType() == CellType.STRING ? cell.getStringCellValue() : "";
                    if (text.contains("2025-07-01 to 2026-06-30")) foundTitle = true;
                    if ("TNR (A)".equals(text)) foundHeader = true;
                }
            }
            assertTrue(foundTitle, "period must appear in the workbook title");
            assertTrue(foundHeader, "matrix headers must be present");

            // First data row: numeric TNR + FI green fill (#dcfce7) reused from statusTokens.
            Row dataRow = null;
            for (Row row : sheet) {
                var first = row.getCell(0);
                if (first != null && first.getCellType() == CellType.STRING
                        && "Finance Department (FIND)".equals(first.getStringCellValue())) {
                    dataRow = row;
                    break;
                }
            }
            assertTrue(dataRow != null, "data row must exist");
            assertEquals(CellType.NUMERIC, dataRow.getCell(1).getCellType());
            assertEquals(4.0, dataRow.getCell(1).getNumericCellValue());
            XSSFCellStyle fiStyle = (XSSFCellStyle) dataRow.getCell(2).getCellStyle();
            byte[] rgb = fiStyle.getFillForegroundColorColor().getRGB();
            assertEquals((byte) 0xDC, rgb[0]);
            assertEquals((byte) 0xFC, rgb[1]);
            assertEquals((byte) 0xE7, rgb[2]);
            // Percentages numeric fraction (25% -> 0.25), never #DIV/0!.
            assertEquals(CellType.NUMERIC, dataRow.getCell(8).getCellType());
            assertEquals(0.25, dataRow.getCell(8).getNumericCellValue(), 0.0001);
        }
    }

    @Test
    void scopeRendersRwandaRevenueAuthorityAndSectionTextIsVisible() throws Exception {
        byte[] bytes = new SummaryMatrixExporter().toXlsx(sample());
        try (Workbook workbook = WorkbookFactory.create(new java.io.ByteArrayInputStream(bytes))) {
            Sheet sheet = workbook.getSheet("Summary Matrix");
            Row scopeRow = sheet.getRow(1);
            assertEquals("Scope: Rwanda Revenue Authority", scopeRow.getCell(0).getStringCellValue());
            // Section bar keeps dark navy fill but font must be white (was black-on-dark = invisible).
            Row sectionRow = sheet.getRow(2);
            XSSFCellStyle sectionStyle = (XSSFCellStyle) sectionRow.getCell(0).getCellStyle();
            byte[] rgb = sectionStyle.getFillForegroundColorColor().getRGB();
            assertEquals((byte) 0x0A, rgb[0]);
            assertEquals((byte) 0x2E, rgb[1]);
            assertEquals((byte) 0x5C, rgb[2]);
            assertEquals(org.apache.poi.ss.usermodel.IndexedColors.WHITE.getIndex(),
                    sectionStyle.getFont().getColor());
        }
    }
}
