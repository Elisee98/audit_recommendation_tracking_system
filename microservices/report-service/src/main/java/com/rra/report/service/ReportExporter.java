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
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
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
            "Number", "Engagement Title", "Finding Title", "Recommendation",
            "Department", "Implementation Status", "Workflow Status",
            "Deadline", "Uploaded By", "Uploaded At"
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
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Recommendations");

            CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);

            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < HEADERS.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(HEADERS[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowIdx = 1;
            for (AuditRecommendationProjection r : data) {
                String[] values = row(r);
                Row row = sheet.createRow(rowIdx++);
                for (int i = 0; i < values.length; i++) {
                    row.createCell(i).setCellValue(values[i]);
                }
            }

            for (int i = 0; i < HEADERS.length; i++) {
                sheet.autoSizeColumn(i);
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return out.toByteArray();
        }
    }

    public byte[] toPdf(List<AuditRecommendationProjection> data) throws IOException {
        try (PDDocument document = new PDDocument()) {
            float margin = 40;
            float rowHeight = 16;
            float titleHeight = 24;
            float lineHeight = 14;
            float width = 0;

            for (int pageIdx = 0; ; pageIdx++) {
                PDPage page = new PDPage(PDRectangle.A4);
                document.addPage(page);
                float maxX = page.getMediaBox().getWidth() - margin;
                width = maxX - margin;

                try (PDPageContentStream cs = new PDPageContentStream(document, page)) {
                    cs.beginText();
                    cs.setFont(PDType1Font.HELVETICA_BOLD, 16);
                    cs.newLineAtOffset(margin, page.getMediaBox().getHeight() - 50);
                    cs.showText("Audit Recommendations Report");
                    cs.endText();

                    float y = page.getMediaBox().getHeight() - 50 - titleHeight;
                    drawTableHeader(cs, y);
                    y -= rowHeight;

                    int start = pageIdx * 32;
                    int end = Math.min(start + 32, data.size());
                    boolean anyRow = false;
                    for (int i = start; i < end; i++) {
                        drawRow(cs, data.get(i), y);
                        y -= rowHeight;
                        anyRow = true;
                    }
                    String pageInfo = "Page " + (pageIdx + 1);
                    cs.beginText();
                    cs.setFont(PDType1Font.HELVETICA, 9);
                    cs.newLineAtOffset(page.getMediaBox().getWidth() - margin - 60, margin - 20);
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

    private void drawTableHeader(PDPageContentStream cs, float y) throws IOException {
        cs.beginText();
        cs.setFont(PDType1Font.HELVETICA_BOLD, 9);
        cs.newLineAtOffset(40, y);
        cs.showText("Generated " + java.time.LocalDateTime.now().format(DATETIME_FMT));
        cs.endText();
    }

    private void drawRow(PDPageContentStream cs, AuditRecommendationProjection r, float y) throws IOException {
        cs.beginText();
        cs.setFont(PDType1Font.HELVETICA, 8);
        cs.newLineAtOffset(40, y);
        String line = String.format("%s  |  %s  |  %s  |  %s  |  %s  |  %s  |  %s  |  %s",
                safe(r.getRecommendationNumber()),
                safe(r.getAuditEngagementTitle()),
                safe(r.getFindingTitle()),
                truncate(recommendation(r), 90),
                safe(r.getResponsibleDepartment()),
                safe(r.getImplementationStatus()),
                safe(r.getWorkflowStatus()),
                date(r.getDeadline()));
        cs.showText(line);
        cs.endText();
    }

    private String[] row(AuditRecommendationProjection r) {
        return new String[]{
                safe(r.getRecommendationNumber()),
                safe(r.getAuditEngagementTitle()),
                safe(r.getFindingTitle()),
                safe(recommendation(r)),
                safe(r.getResponsibleDepartment()),
                safe(r.getImplementationStatus()),
                safe(r.getWorkflowStatus()),
                date(r.getDeadline()),
                safe(r.getUploadedByEmail()),
                datetime(r.getUploadedAt() != null ? r.getUploadedAt() : r.getCreatedAt())
        };
    }

    private String recommendation(AuditRecommendationProjection r) {
        String rec = r.getRecommendation();
        if (rec == null || rec.isBlank()) return "";
        return rec.replace('\n', ' ').replace('\r', ' ');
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