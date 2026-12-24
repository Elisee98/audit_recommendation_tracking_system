package com.rra.report.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;

import com.rra.report.dto.AuditRecommendationProjection;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

@Component
public class ReportExporter {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final String[] HEADERS = {
            "S/N", "Audit Engagement Title", "Audit Findings", "Recommendation",
            "Management Comment", "Date of Reception", "Responsible Department",
            "Commissioner / Assistant Commissioner", "Officer Responsible",
            "Implementation Status", "Auditor Validation Comment", "Responsible Auditor", "Submission Date"
    };

    public byte[] toCsv(List<AuditRecommendationProjection> data) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (Writer writer = new OutputStreamWriter(out, StandardCharsets.UTF_8)) {
            writer.write('\uFEFF');
            writer.write(String.join(",", HEADERS));
            writer.write("\r\n");
            for (AuditRecommendationProjection r : data) {
                writer.write(csv(row(r)));
                writer.write("\r\n");
            }
            writer.flush();
        }
        return out.toByteArray();
    }

    public byte[] toXlsx(List<AuditRecommendationProjection> data) throws IOException {
        return toXlsx(data, "All departments");
    }

    public byte[] toXlsx(List<AuditRecommendationProjection> data, String departmentLabel) throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Recommendations");
            int[] widths = {10, 32, 48, 48, 38, 20, 28, 32, 28, 22, 42, 30, 20};
            Row titleRow = sheet.createRow(0);
            titleRow.setHeightInPoints(22);
            Cell titleCell = titleRow.createCell(0);
            titleCell.setCellValue("Rwanda Revenue Authority — ARTS Recommendations Report  |  Generated "
                    + java.time.LocalDate.now().format(DATE_FMT) + "  |  Department: "
                    + (departmentLabel == null || departmentLabel.isBlank() ? "All departments" : departmentLabel));
            titleCell.setCellStyle(ReportExportStyles.titleBand(workbook));
            sheet.addMergedRegion(new org.apache.poi.ss.util.CellRangeAddress(0, 0, 0, HEADERS.length - 1));
            Row headerRow = sheet.createRow(1);
            headerRow.setHeightInPoints(30);
            CellStyle headerStyle = ReportExportStyles.headerNavy(workbook);
            for (int i = 0; i < HEADERS.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(HEADERS[i]);
                cell.setCellStyle(headerStyle);
            }
            sheet.setAutoFilter(new org.apache.poi.ss.util.CellRangeAddress(1, 1, 0, HEADERS.length - 1));
            sheet.createFreezePane(0, 2);
            CellStyle wrap = ReportExportStyles.wrapTop(workbook, false);
            CellStyle wrapCenter = ReportExportStyles.wrapTop(workbook, true);
            CellStyle dateStyle = ReportExportStyles.dateCell(workbook);
            int rowIdx = 2;
            for (AuditRecommendationProjection r : data) {
                String[] values = displayRow(r);
                Row row = sheet.createRow(rowIdx++);
                int longest = Math.max(Math.max(values[1].length(), values[2].length()),
                        Math.max(values[3].length(), values[4].length()));
                row.setHeightInPoints(longest > 120 ? 60 : longest > 60 ? 45 : 30);
                for (int i = 0; i < values.length; i++) {
                    Cell cell = row.createCell(i);
                    if (i == 5 || i == 12) {
                        cell.setCellValue(values[i]);
                        cell.setCellStyle(dateStyle);
                    } else if (i == 9) {
                        cell.setCellValue(values[i]);
                        cell.setCellStyle(ReportExportStyles.statusCell(workbook, r.getImplementationStatus()));
                    } else {
                        cell.setCellValue(values[i]);
                        boolean center = i == 0 || i == 6 || i == 7 || i == 8 || i == 11;
                        cell.setCellStyle(center ? wrapCenter : wrap);
                    }
                }
            }
            if (data.isEmpty()) {
                Row empty = sheet.createRow(rowIdx++);
                Cell c = empty.createCell(0);
                c.setCellValue("No recommendations match the selected filters.");
                c.setCellStyle(wrap);
            }
            for (int i = 0; i < HEADERS.length; i++) {
                sheet.setColumnWidth(i, widths[i] * 256);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return out.toByteArray();
        }
    }

    private static final int ROWS_PER_PAGE = 22;

    private static final float[] COL_WIDTHS = {0.05f, 0.15f, 0.07f, 0.08f, 0.12f, 0.12f, 0.09f, 0.07f, 0.06f, 0.19f};

    public byte[] toPdf(List<AuditRecommendationProjection> data) throws IOException {
        try (PDDocument document = new PDDocument()) {
            float margin = 36;
            for (int pageIdx = 0; ; pageIdx++) {
                PDPage page = new PDPage(PDRectangle.A4);
                page.setRotation(90);
                document.addPage(page);
                // Landscape: swap width/height for layout math.
                float pageW = page.getMediaBox().getHeight();
                float pageH = page.getMediaBox().getWidth();
                float width = pageW - 2 * margin;
                try (PDPageContentStream cs = new PDPageContentStream(document, page)) {
                    // Rotate content so it reads landscape.
                    cs.transform(org.apache.pdfbox.util.Matrix.getRotateInstance(
                            Math.toRadians(90), 0, 0));
                    cs.transform(org.apache.pdfbox.util.Matrix.getTranslateInstance(0, -pageW));
                    float y = pageH - 50;
                    y = drawBrandedHeader(cs, margin, y, pageW);
                    y -= 6;
                    y = drawColumnHeaderBar(cs, margin, y, width);
                    y -= 4;
                    int start = pageIdx * ROWS_PER_PAGE;
                    int end = Math.min(start + ROWS_PER_PAGE, data.size());
                    boolean anyRow = false;
                    for (int i = start; i < end; i++) {
                        y = drawDataRowClear(cs, data.get(i), margin, y, width);
                        anyRow = true;
                    }
                    if (data.isEmpty()) {
                        cs.beginText();
                        cs.setFont(PDType1Font.HELVETICA_OBLIQUE, 10);
                        cs.setNonStrokingColor(0.29f, 0.33f, 0.41f);
                        cs.newLineAtOffset(margin, y);
                        cs.showText("No recommendations match the selected filters.");
                        cs.endText();
                        anyRow = true;
                    }
                    String pageInfo = "Page " + (pageIdx + 1) + "  |  " + data.size() + " record(s)";
                    cs.beginText();
                    cs.setFont(PDType1Font.HELVETICA, 8);
                    cs.setNonStrokingColor(0.29f, 0.33f, 0.41f);
                    cs.newLineAtOffset(pageW - margin - 150, 22);
                    cs.showText(pageInfo);
                    cs.endText();
                    if (end >= data.size() && (anyRow || data.isEmpty())) {
                        break;
                    }
                }
                if (data.isEmpty()) {
                    break;
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            return out.toByteArray();
        }
    }

    /** RRA / ARTS branded header with generation timestamp. */
    private float drawBrandedHeader(PDPageContentStream cs, float margin, float y, float pageW) throws IOException {
        ReportPdfCells.navy(cs);
        cs.beginText();
        cs.setFont(PDType1Font.HELVETICA_BOLD, 15);
        cs.newLineAtOffset(margin, y);
        cs.showText("Rwanda Revenue Authority");
        cs.endText();
        y -= 18;
        ReportPdfCells.black(cs);
        cs.beginText();
        cs.setFont(PDType1Font.HELVETICA_BOLD, 11);
        cs.newLineAtOffset(margin, y);
        cs.showText("ARTS - Recommendations Report");
        cs.endText();
        y -= 15;
        ReportPdfCells.gray(cs);
        cs.beginText();
        cs.setFont(PDType1Font.HELVETICA, 8.5f);
        cs.newLineAtOffset(margin, y);
        cs.showText("Generated " + java.time.LocalDateTime.now().format(DATETIME_FMT));
        cs.endText();
        y -= 12;
        cs.setStrokingColor(0.04f, 0.18f, 0.36f);
        cs.setLineWidth(1.5f);
        cs.moveTo(margin, y);
        cs.lineTo(margin + (pageW - 2 * margin), y);
        cs.stroke();
        return y;
    }

    private float drawColumnHeaderBar(PDPageContentStream cs, float x, float y, float width) throws IOException {
        float barH = 18;
        ReportPdfCells.navy(cs);
        cs.addRect(x, y - barH + 6, width, barH);
        cs.fill();
        String[] cols = {"S/N", "Audit Engagement Title", "Department", "Impl. Status", "Auditor Validation Comment",
                "Management Comment", "Submission Date", "Deadline", "Red Flag", "Responsible Auditors"};
        float[] xs = colX(x, width);
        for (int i = 0; i < cols.length; i++) {
            cs.beginText();
            cs.setFont(PDType1Font.HELVETICA_BOLD, 8.5f);
            cs.setNonStrokingColor(1, 1, 1);
            cs.newLineAtOffset(xs[i] + 4, y - 6);
            cs.showText(cols[i]);
            cs.endText();
        }
        return y - barH;
    }

    /** Report row with both audit comments and the latest workflow submission date. */
    private float drawDataRowClear(PDPageContentStream cs, AuditRecommendationProjection r,
                                   float x, float y, float width) throws IOException {
        float[] xs = colX(x, width);
        float rowH = 38;
        ReportPdfCells.textAt(cs, ascii(fit(safe(r.getRecommendationNumber()), 16)), xs[0] + 4, y - 8, 7f);
        String finding = ascii(safe(r.getFindingTitle()) + " - " + recommendation(r));
        String[] lines = ReportPdfCells.wrap2(finding, 55);
        ReportPdfCells.textAt(cs, lines[0], xs[1] + 4, y - 8, 8f);
        if (lines.length > 1) ReportPdfCells.textAt(cs, lines[1], xs[1] + 4, y - 19, 8f);
        String dept = ascii(fit(safe(r.getResponsibleDepartment()), 25));
        ReportPdfCells.textAt(cs, dept, xs[2] + 4, y - 8, 7f);
        float[] cw = colW(width);
        ReportPdfCells.pill(cs, xs[3] + 2, y - 21, cw[3] - 4, 13,
                ReportExportStyles.humanStatus(r.getImplementationStatus()),
                r.getImplementationStatus(), this::ascii);
        String auditorComment = ascii(safe(r.getImplementationStatusJustification()));
        ReportPdfCells.textAt(cs, auditorComment.substring(0, Math.min(38, auditorComment.length())), xs[4] + 4, y - 8, 6f);
        String managementComment = ascii(safe(r.getDepartmentResponseComment()));
        ReportPdfCells.textAt(cs, managementComment.substring(0, Math.min(38, managementComment.length())), xs[5] + 4, y - 8, 6f);
        ReportPdfCells.textAt(cs, ascii(datetime(r.getSubmittedAt())), xs[6] + 4, y - 12, 6f);
        ReportPdfCells.textAt(cs, ascii(date(r.getDeadline())), xs[7] + 4, y - 12, 7f);
        String flag = redFlag(r);
        ReportPdfCells.pill(cs, xs[8] + 2, y - 21, cw[8] - 4, 13, flag, ReportPdfCells.flagRole(flag), this::ascii);
        String auditors = ascii(r.getAssignedAuditorEmails()).replace(',', ' ');
        String[] auditorLines = ReportPdfCells.wrap2(auditors, 32);
        ReportPdfCells.textAt(cs, auditorLines[0], xs[9] + 4, y - 8, 6f);
        if (auditorLines.length > 1) ReportPdfCells.textAt(cs, auditorLines[1], xs[9] + 4, y - 19, 6f);
        cs.setStrokingColor(0.89f, 0.91f, 0.94f);
        cs.setLineWidth(0.5f);
        cs.moveTo(x, y - rowH);
        cs.lineTo(x + width, y - rowH);
        cs.stroke();
        return y - rowH - 2;
    }

    private float[] colW(float width) {
        float[] w = new float[COL_WIDTHS.length];
        for (int i = 0; i < COL_WIDTHS.length; i++) w[i] = width * COL_WIDTHS[i];
        return w;
    }

    private void drawColumnHeader(PDPageContentStream cs, float x, float y) throws IOException {
        String[] cols = {"S/N", "Audit Engagement Title", "Department", "Impl. Status",
                "Auditor Validation Comment", "Management Comment", "Submission Date", "Deadline", "Red Flag", "Responsible Auditors"};
        float[] xs = colX(x, 515);
        for (int i = 0; i < cols.length; i++) {
            cs.beginText();
            cs.setFont(PDType1Font.HELVETICA_BOLD, 8);
            cs.newLineAtOffset(xs[i], y);
            cs.showText(cols[i]);
            cs.endText();
        }
    }

    private void drawDataRow(PDPageContentStream cs, AuditRecommendationProjection r,
                             float x, float y, float width) throws IOException {
        float[] xs = colX(x, width);
        String finding = truncate(safe(r.getFindingTitle()) + " - " + recommendation(r), 110);
        String[] cells = {
                fit(safe(r.getRecommendationNumber()), 16),
                fit(finding, 110),
                fit(safe(r.getResponsibleDepartment()), 30),
                fit(safe(r.getImplementationStatus()), 20),
                fit(safe(r.getImplementationStatusJustification()), 42),
                fit(safe(r.getDepartmentResponseComment()), 42),
                fit(datetime(r.getSubmittedAt()), 18),
                fit(date(r.getDeadline()), 12),
                fit(redFlag(r), 22),
                fit(safe(r.getAssignedAuditorEmails()).replace(',', ' '), 40)
        };
        for (int i = 0; i < cells.length; i++) {
            cs.beginText();
            cs.setFont(PDType1Font.HELVETICA, 7.5f);
            cs.newLineAtOffset(xs[i], y);
            cs.showText(ascii(cells[i]));
            cs.endText();
        }
    }

    private float[] colX(float x, float width) {
        float[] xs = new float[COL_WIDTHS.length];
        float acc = x;
        for (int i = 0; i < COL_WIDTHS.length; i++) {
            xs[i] = acc;
            acc += width * COL_WIDTHS[i];
        }
        return xs;
    }

    /** Type1 fonts are WinAnsi — strip anything outside latin-1 and map control chars to spaces. */
    private String ascii(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\u2014' || c == '\u2013') sb.append('-');
            else if (c == '\u2026') sb.append("...");
            else if (c == '\n' || c == '\r' || c == '\t') sb.append(' ');
            else if (c < 32) continue; // U+0000..U+001F (incl. U+000A controlLF) not in Helvetica WinAnsi
            else if (c < 256) sb.append(c);
            else sb.append('?');
        }
        return sb.toString();
    }

    private String fit(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, Math.max(0, max - 3)) + "...";
    }

    private String[] displayRow(AuditRecommendationProjection r) {
        return new String[]{
                safe(r.getRecommendationNumber()),
                auditEngagementTitle(r),
                auditFinding(r),
                recommendation(r),
                flatten(r.getDepartmentResponseComment()),
                datetime(r.getDateOfReception()),
                safe(r.getResponsibleDepartment()),
                safe(r.getDepartmentHeadNames()),
                flatten(r.getResponsibleStaff()),
                ReportExportStyles.humanStatus(r.getImplementationStatus()),
                flatten(r.getImplementationStatusJustification()),
                safe(r.getAssignedAuditorNames()),
                datetime(r.getSubmittedAt())
        };
    }

    private String[] row(AuditRecommendationProjection r) {
        return new String[]{
                safe(r.getRecommendationNumber()),
                auditEngagementTitle(r),
                auditFinding(r),
                safe(recommendation(r)),
                flatten(r.getDepartmentResponseComment()),
                datetime(r.getDateOfReception()),
                safe(r.getResponsibleDepartment()),
                safe(r.getDepartmentHeadNames()),
                flatten(r.getResponsibleStaff()),
                safe(r.getImplementationStatus()),
                flatten(r.getImplementationStatusJustification()),
                safe(r.getAssignedAuditorNames()),
                datetime(r.getSubmittedAt())
        };
    }

    private String auditEngagementTitle(AuditRecommendationProjection r) {
        if (r.getAuditEngagementTitle() != null && !r.getAuditEngagementTitle().isBlank()) {
            return r.getAuditEngagementTitle();
        }
        return safe(r.getReportTitle());
    }

    /**
     * Same overdue/late rule as the frontend Reports table: past due and not
     * done → "Overdue (Nd)", done after due → "Late completion (Nd)",
     * done on time → "On time", otherwise "On track" (no due date → "").
     */
    private String redFlag(AuditRecommendationProjection r) {
        java.time.LocalDate due = r.getDeadline() != null ? r.getDeadline() : null;
        if (due == null) return "";
        java.time.LocalDate today = java.time.LocalDate.now();
        java.time.LocalDate actual = r.getActualImplementationDate();
        if (actual != null) {
            if (actual.isAfter(due)) {
                return "Late completion (" + java.time.temporal.ChronoUnit.DAYS.between(due, actual) + "d)";
            }
            return "On time";
        }
        if (due.isBefore(today)) {
            return "Overdue (" + java.time.temporal.ChronoUnit.DAYS.between(due, today) + "d)";
        }
        return "On track";
    }

    private String recommendation(AuditRecommendationProjection r) {
        String rec = r.getRecommendation();
        if (rec == null || rec.isBlank()) return "";
        return flatten(rec);
    }

    private String auditFinding(AuditRecommendationProjection r) {
        String title = flatten(r.getFindingTitle()).trim();
        String description = flatten(r.getDescription()).trim();
        if (title.isEmpty()) return description;
        if (description.isEmpty() || title.equals(description)) return title;
        return title + " - " + description;
    }

    private String flatten(String value) {
        return safe(value).replace('\n', ' ').replace('\r', ' ');
    }

    private String safe(String s) {
        return s == null ? "" : s;
    }

    private String date(java.time.LocalDate d) {
        return d == null ? "" : d.format(DATE_FMT);
    }

    private String datetime(java.time.LocalDateTime t) {
        return t == null ? "" : t.format(DATETIME_FMT);
    }

    private String truncate(String s, int max) {
        if (s == null || s.length() <= max) return s == null ? "" : s;
        return s.substring(0, max - 1) + "...";
    }

    private String csv(String[] values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) sb.append(",");
            sb.append('"').append(values[i].replace("\"", "\"\"")).append('"');
        }
        return sb.toString();
    }
}
