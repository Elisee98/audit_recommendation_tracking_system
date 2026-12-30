package com.rra.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.rra.report.dto.AuditRecommendationProjection;
import com.rra.report.service.ReportExporter;
import java.time.LocalDate;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;

class ReportExporterLayoutTest {

    private final ReportExporter exporter = new ReportExporter();

    private AuditRecommendationProjection sample() {
        AuditRecommendationProjection r = new AuditRecommendationProjection();
        r.setRecommendationNumber("RRA-2026-001");
        r.setFindingTitle("Weak access controls");
        r.setRecommendation("Enforce MFA for all finance staff.");
        r.setResponsibleDepartment("Finance Department (FIND)");
        r.setResponsibleDivision("Treasury");
        r.setResponsibleUnit("Revenue Accounting Unit");
        r.setImplementationStatus("IN_PROGRESS");
        r.setValidationStatus("PARTIALLY_IMPLEMENTED");
        r.setWorkflowStatus("SUBMITTED_FOR_VALIDATION");
        r.setDeadline(LocalDate.now().minusDays(3));
        return r;
    }

    @Test
    void xlsxAlignsWithReportsTableColumns() throws Exception {
        byte[] bytes = exporter.toXlsx(List.of(sample()));
        try (Workbook workbook = WorkbookFactory.create(new java.io.ByteArrayInputStream(bytes))) {
            Sheet sheet = workbook.getSheetAt(0);
            // CLEAR reorg: row 0 = branded title band, row 1 = navy header, row 2+ = data.
            Row title = sheet.getRow(0);
            assertTrue(title.getCell(0).getStringCellValue().contains("Rwanda Revenue Authority"));
            assertTrue(title.getCell(0).getStringCellValue().contains("ARTS Recommendations Report"));
            Row header = sheet.getRow(1);
            assertEquals(12, header.getLastCellNum());
            assertEquals("Division / Unit", header.getCell(4).getStringCellValue());
            assertEquals("Recommendation Type", header.getCell(5).getStringCellValue());
            assertEquals("Validation Status", header.getCell(7).getStringCellValue());
            assertEquals("Red Flag", header.getCell(10).getStringCellValue());
            Row row = sheet.getRow(2);
            assertTrue(row.getCell(10).getStringCellValue().startsWith("Overdue"));
            assertEquals("Treasury / Revenue Accounting Unit", row.getCell(4).getStringCellValue());
            // CLEAR: human status label + colored status fill.
            assertEquals("In progress", row.getCell(6).getStringCellValue());
            org.apache.poi.xssf.usermodel.XSSFCellStyle st =
                    (org.apache.poi.xssf.usermodel.XSSFCellStyle) row.getCell(6).getCellStyle();
            byte[] rgb = st.getFillForegroundColorColor().getRGB();
            assertEquals((byte) 0xFE, rgb[0]);
            assertEquals((byte) 0xF3, rgb[1]);
            assertEquals((byte) 0xC7, rgb[2]);
        }
    }

    @Test
    void pdfHasBrandedHeaderAndColumnLayout() throws Exception {
        byte[] bytes = exporter.toPdf(List.of(sample()));
        try (PDDocument document = PDDocument.load(bytes)) {
            String text = new PDFTextStripper().getText(document);
            assertTrue(text.contains("Rwanda Revenue Authority"));
            assertTrue(text.contains("ARTS - Recommendations Report"));
            assertTrue(text.contains("Finding / Recommendation"));
            assertTrue(text.contains("Overdue"));
        }
    }

    @Test
    void pdfEmptyDatasetShowsFriendlyMessage() throws Exception {
        byte[] bytes = exporter.toPdf(List.of());
        try (PDDocument document = PDDocument.load(bytes)) {
            String text = new PDFTextStripper().getText(document);
            assertTrue(text.contains("No recommendations match the selected filters."));
        }
    }
}
