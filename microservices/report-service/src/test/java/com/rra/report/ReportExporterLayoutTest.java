package com.rra.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.rra.report.dto.AuditRecommendationProjection;
import com.rra.report.service.ReportExporter;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
        r.setAuditEngagementTitle("Finance Controls Audit");
        r.setFindingTitle("Weak access controls");
        r.setDescription("Shared accounts were not reviewed.");
        r.setRecommendation("Enforce MFA for all finance staff.");
        r.setAssignedAuditorEmails("auditor.one@example.com,auditor.two@example.com");
        r.setAssignedAuditorNames("Auditor One, Auditor Two");
        r.setResponsibleDepartment("Finance Department (FIND)");
        r.setDepartmentHeadNames("Commissioner One, Assistant Commissioner Two");
        r.setResponsibleStaff("Aline Mukamana");
        r.setDepartmentResponseComment("Supporting evidence was submitted.");
        r.setDateOfReception(LocalDateTime.of(2026, 11, 29, 10, 15));
        r.setDepartmentResponseSubmittedAt(LocalDateTime.of(2026, 11, 30, 14, 30));
        r.setSubmittedAt(LocalDateTime.of(2026, 12, 1, 9, 45));
        r.setImplementationStatus("IN_PROGRESS");
        r.setImplementationStatusJustification("Awaiting evidence for remaining control gaps.");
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
            assertEquals(13, header.getLastCellNum());
            assertEquals("S/N", header.getCell(0).getStringCellValue());
            assertEquals("Audit Engagement Title", header.getCell(1).getStringCellValue());
            assertEquals("Audit Findings", header.getCell(2).getStringCellValue());
            assertEquals("Recommendation", header.getCell(3).getStringCellValue());
            assertEquals("Management Comment", header.getCell(4).getStringCellValue());
            assertEquals("Date of Reception", header.getCell(5).getStringCellValue());
            assertEquals("Responsible Department", header.getCell(6).getStringCellValue());
            assertEquals("Commissioner / Assistant Commissioner", header.getCell(7).getStringCellValue());
            assertEquals("Officer Responsible", header.getCell(8).getStringCellValue());
            assertEquals("Implementation Status", header.getCell(9).getStringCellValue());
            assertEquals("Auditor Validation Comment", header.getCell(10).getStringCellValue());
            assertEquals("Responsible Auditor", header.getCell(11).getStringCellValue());
            assertEquals("Submission Date", header.getCell(12).getStringCellValue());
            Row row = sheet.getRow(2);
            assertEquals("RRA-2026-001", row.getCell(0).getStringCellValue());
            assertEquals("Finance Controls Audit", row.getCell(1).getStringCellValue());
            assertEquals("Weak access controls - Shared accounts were not reviewed.",
                    row.getCell(2).getStringCellValue());
            assertEquals("Enforce MFA for all finance staff.", row.getCell(3).getStringCellValue());
            assertEquals("Supporting evidence was submitted.", row.getCell(4).getStringCellValue());
            assertEquals("2026-11-29 10:15", row.getCell(5).getStringCellValue());
            assertEquals("Finance Department (FIND)", row.getCell(6).getStringCellValue());
            assertEquals("Commissioner One, Assistant Commissioner Two", row.getCell(7).getStringCellValue());
            assertEquals("Aline Mukamana", row.getCell(8).getStringCellValue());
            assertEquals("In progress", row.getCell(9).getStringCellValue());
            assertEquals("Awaiting evidence for remaining control gaps.", row.getCell(10).getStringCellValue());
            assertEquals("Auditor One, Auditor Two", row.getCell(11).getStringCellValue());
            assertEquals("2026-12-01 09:45", row.getCell(12).getStringCellValue());
            org.apache.poi.xssf.usermodel.XSSFCellStyle st =
                    (org.apache.poi.xssf.usermodel.XSSFCellStyle) row.getCell(9).getCellStyle();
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
            assertTrue(text.contains("S/N"));
            assertTrue(text.contains("Audit Engagement Title"));
            assertTrue(text.contains("Responsible Auditors"));
            assertTrue(text.contains("Weak access controls"));
            assertTrue(text.replaceAll("\\s+", " ").contains("Enforce MFA for all finance staff."));
            assertTrue(text.contains("auditor.one@example.com"));
            assertTrue(text.contains("Overdue"));
        }
    }

    @Test
    void csvUsesTheSameNewColumnNamesAndIncludesAssignedAuditors() throws Exception {
        String csv = new String(exporter.toCsv(List.of(sample())), java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(csv.contains("S/N,Audit Engagement Title,Audit Findings,Recommendation,Management Comment,Date of Reception,"
                + "Responsible Department,Commissioner / Assistant Commissioner,Officer Responsible,"
                + "Implementation Status,Auditor Validation Comment,Responsible Auditor,Submission Date"));
        assertTrue(csv.contains("\"Finance Controls Audit\""));
        assertTrue(csv.contains("\"Weak access controls - Shared accounts were not reviewed.\""));
        assertTrue(csv.contains("\"Auditor One, Auditor Two\""));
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
