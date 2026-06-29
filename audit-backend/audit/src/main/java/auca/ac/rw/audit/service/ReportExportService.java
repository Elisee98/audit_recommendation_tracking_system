package auca.ac.rw.audit.service;

import auca.ac.rw.audit.dto.AuditRecommendationResponse;
import com.itextpdf.text.BaseColor;
import com.itextpdf.text.Document;
import com.itextpdf.text.DocumentException;
import com.itextpdf.text.Element;
import com.itextpdf.text.Font;
import com.itextpdf.text.FontFactory;
import com.itextpdf.text.Image;
import com.itextpdf.text.PageSize;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.Phrase;
import com.itextpdf.text.pdf.PdfContentByte;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfPageEventHelper;
import com.itextpdf.text.pdf.PdfWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.ClientAnchor;
import org.apache.poi.ss.usermodel.Drawing;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Picture;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;
import com.itextpdf.text.pdf.BaseFont;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReportExportService {
    private final AuditRecommendationService auditRecommendationService;

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter D_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter REF_FMT = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final String LOGO_RESOURCE = "static/rra-logo.jpeg";
    private static final String REPORT_TITLE = "Audit Recommendation Tracking System (ARTS)";
    private static final String ORG_NAME = "Rwanda Revenue Authority";
    private static final String DEPT_NAME = "Internal Audit and Integrity Department";
    /** RRA brand blue — lighter palette for banners and accents */
    private static final byte[] BRAND_BLUE_RGB = new byte[]{(byte) 66, (byte) 165, (byte) 245};   // #42A5F5
    private static final byte[] BRAND_DARK_RGB = new byte[]{(byte) 25, (byte) 118, (byte) 210}; // #1976D2
    private static final byte[] BRAND_LIGHT_RGB = new byte[]{(byte) 232, (byte) 245, (byte) 255};
    private static final byte[] BRAND_WHITE_RGB = new byte[]{(byte) 255, (byte) 255, (byte) 255};
    private static final byte[] STAT_GREEN_RGB = new byte[]{(byte) 46, (byte) 125, (byte) 50};
    private static final byte[] STAT_ORANGE_RGB = new byte[]{(byte) 245, (byte) 124, (byte) 0};
    private static final byte[] STAT_RED_RGB = new byte[]{(byte) 198, (byte) 40, (byte) 40};

    private record ExportSummary(long total, long overdue, long completed, long inProgress, long pending) {
        static ExportSummary from(List<AuditRecommendationResponse> list) {
            long overdue = list.stream().filter(ReportExportService::hasRedFlag).count();
            long completed = list.stream().filter(r -> isStatus(r, "FULLY_IMPLEMENTED")).count();
            long inProgress = list.stream().filter(r -> isStatus(r, "IN_PROGRESS")).count();
            long pending = list.stream().filter(r -> isStatus(r, "PENDING")).count();
            return new ExportSummary(list.size(), overdue, completed, inProgress, pending);
        }

        private static boolean isStatus(AuditRecommendationResponse r, String status) {
            return r.getImplementationStatus() != null && status.equalsIgnoreCase(r.getImplementationStatus());
        }
    }

    private static String reportReference() {
        return "ARTS-" + LocalDateTime.now().format(REF_FMT);
    }

    private static Map<String, Long> implementationBreakdown(List<AuditRecommendationResponse> list) {
        Map<String, Long> raw = list.stream()
                .collect(Collectors.groupingBy(
                        r -> r.getImplementationStatus() != null
                                ? formatEnum(r.getImplementationStatus())
                                : "Not set",
                        Collectors.counting()));
        return raw.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new));
    }

    private static Map<String, Long> departmentBreakdown(List<AuditRecommendationResponse> list, int limit) {
        Map<String, Long> raw = list.stream()
                .collect(Collectors.groupingBy(
                        r -> {
                            String d = r.getResponsibleDepartment();
                            return d != null && !d.isBlank() ? d : "Unassigned";
                        },
                        Collectors.counting()));
        return raw.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(limit)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new));
    }

    private static long countAuditScope(List<AuditRecommendationResponse> list, boolean internal) {
        return list.stream().filter(r -> internal ? isInternalAuditType(r) : isExternalAuditType(r)).count();
    }

    /**
     * Primary date used for overdue / late checks: current deadline, else initial deadline.
     */
    private static LocalDate effectiveDeadline(AuditRecommendationResponse rec) {
        if (rec.getDeadline() != null) {
            return rec.getDeadline();
        }
        return rec.getInitialDeadline();
    }

    /**
     * Red flag for auditors and directors: not implemented by deadline, or implemented after deadline.
     */
    private static boolean hasRedFlag(AuditRecommendationResponse rec) {
        return !redFlagLabel(rec).isEmpty();
    }

    /**
     * Human-readable flag: empty if on time / not yet due; otherwise OVERDUE or LATE COMPLETION with day count.
     */
    private static String redFlagLabel(AuditRecommendationResponse rec) {
        LocalDate due = effectiveDeadline(rec);
        if (due == null) {
            return "";
        }
        LocalDate actual = rec.getActualImplementationDate();
        LocalDate today = LocalDate.now();
        if (actual == null) {
            if (due.isBefore(today)) {
                long days = ChronoUnit.DAYS.between(due, today);
                return "OVERDUE (" + days + " days)";
            }
            return "";
        }
        if (actual.isAfter(due)) {
            long days = ChronoUnit.DAYS.between(due, actual);
            return "LATE COMPLETION (" + days + " days)";
        }
        return "";
    }

    private static String truncate(String s, int max) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        String t = s.replace('\n', ' ').trim();
        return t.length() <= max ? t : t.substring(0, max) + "…";
    }

    /**
     * Export recommendations to Excel format
     *
     * @param auditScope ALL | INTERNAL | EXTERNAL (IA + QMS_IA vs EA + QMS_EA)
     * @param sortBy     CREATED | UPLOADED | SUBMITTED (also the date field used for {@code dateFrom}/{@code dateTo})
     * @param sortDir    ASC | DESC
     * @param dateFrom   inclusive start (calendar day), or null for no lower bound
     * @param dateTo     inclusive end (calendar day), or null for no upper bound
     */
    public byte[] exportToExcel(
            String department,
            String userEmail,
            String auditScope,
            String sortBy,
            String sortDir,
            LocalDate dateFrom,
            LocalDate dateTo)
            throws IOException {
        List<AuditRecommendationResponse> recommendations =
                buildExportList(department, userEmail, auditScope, sortBy, sortDir, dateFrom, dateTo);

        ExportSummary summary = ExportSummary.from(recommendations);
        String deptLabel = department != null && !department.isEmpty() ? department : "All departments";
        String reportRef = reportReference();

        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            wb.getProperties().getCoreProperties().setTitle(REPORT_TITLE);
            wb.getProperties().getCoreProperties().setCreator(ORG_NAME);
            wb.getProperties().getCoreProperties().setDescription(
                    "Confidential management report — " + DEPT_NAME);

            XSSFSheet sheet = wb.createSheet("ARTS Report");

            // ── Simple styles ──
            XSSFFont boldFont = wb.createFont(); boldFont.setBold(true);
            XSSFCellStyle plain = wb.createCellStyle();
            XSSFCellStyle bold  = wb.createCellStyle(); bold.setFont(boldFont);

            XSSFFont titleFont = wb.createFont(); titleFont.setBold(true); titleFont.setFontHeightInPoints((short) 13);
            XSSFCellStyle titleSt = wb.createCellStyle(); titleSt.setFont(titleFont);

            XSSFFont secFont = wb.createFont(); secFont.setBold(true); secFont.setFontHeightInPoints((short) 11);
            XSSFCellStyle secSt = wb.createCellStyle(); secSt.setFont(secFont);
            secSt.setFillForegroundColor(new XSSFColor(new byte[]{(byte) 220, (byte) 220, (byte) 220}, null));
            secSt.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            XSSFFont hdrFont = wb.createFont(); hdrFont.setBold(true);
            hdrFont.setColor(new XSSFColor(new byte[]{(byte) 255, (byte) 255, (byte) 255}, null));
            XSSFCellStyle hdrSt = wb.createCellStyle(); hdrSt.setFont(hdrFont);
            hdrSt.setFillForegroundColor(new XSSFColor(new byte[]{(byte) 255, (byte) 192, (byte) 0}, null));
            hdrSt.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            hdrSt.setBorderTop(BorderStyle.THIN);    hdrSt.setBorderBottom(BorderStyle.THIN);
            hdrSt.setBorderLeft(BorderStyle.THIN);   hdrSt.setBorderRight(BorderStyle.THIN);
            hdrSt.setWrapText(true); hdrSt.setVerticalAlignment(VerticalAlignment.CENTER);

            XSSFCellStyle dataSt = wb.createCellStyle();
            dataSt.setWrapText(true); dataSt.setVerticalAlignment(VerticalAlignment.TOP);
            dataSt.setBorderTop(BorderStyle.THIN);   dataSt.setBorderBottom(BorderStyle.THIN);
            dataSt.setBorderLeft(BorderStyle.THIN);  dataSt.setBorderRight(BorderStyle.THIN);

            XSSFCellStyle altSt = wb.createCellStyle();
            altSt.setWrapText(true); altSt.setVerticalAlignment(VerticalAlignment.TOP);
            altSt.setBorderTop(BorderStyle.THIN);    altSt.setBorderBottom(BorderStyle.THIN);
            altSt.setBorderLeft(BorderStyle.THIN);   altSt.setBorderRight(BorderStyle.THIN);
            altSt.setFillForegroundColor(new XSSFColor(new byte[]{(byte) 247, (byte) 249, (byte) 252}, null));
            altSt.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            XSSFFont redFont = wb.createFont();
            redFont.setColor(new XSSFColor(new byte[]{(byte) 153, (byte) 0, (byte) 0}, null));
            XSSFCellStyle redSt = wb.createCellStyle();
            redSt.setWrapText(true); redSt.setVerticalAlignment(VerticalAlignment.TOP);
            redSt.setBorderTop(BorderStyle.THIN);    redSt.setBorderBottom(BorderStyle.THIN);
            redSt.setBorderLeft(BorderStyle.THIN);   redSt.setBorderRight(BorderStyle.THIN);
            redSt.setFillForegroundColor(new XSSFColor(new byte[]{(byte) 255, (byte) 235, (byte) 238}, null));
            redSt.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            redSt.setFont(redFont);

            XSSFCellStyle greenSt = wb.createCellStyle();
            greenSt.setWrapText(true); greenSt.setVerticalAlignment(VerticalAlignment.TOP);
            greenSt.setBorderTop(BorderStyle.THIN);  greenSt.setBorderBottom(BorderStyle.THIN);
            greenSt.setBorderLeft(BorderStyle.THIN); greenSt.setBorderRight(BorderStyle.THIN);
            greenSt.setFillForegroundColor(new XSSFColor(new byte[]{(byte) 220, (byte) 252, (byte) 231}, null));
            greenSt.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            XSSFCellStyle yellowSt = wb.createCellStyle();
            yellowSt.setWrapText(true); yellowSt.setVerticalAlignment(VerticalAlignment.TOP);
            yellowSt.setBorderTop(BorderStyle.THIN); yellowSt.setBorderBottom(BorderStyle.THIN);
            yellowSt.setBorderLeft(BorderStyle.THIN);yellowSt.setBorderRight(BorderStyle.THIN);
            yellowSt.setFillForegroundColor(new XSSFColor(new byte[]{(byte) 254, (byte) 243, (byte) 199}, null));
            yellowSt.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            XSSFFont kpiFont = wb.createFont(); kpiFont.setBold(true); kpiFont.setFontHeightInPoints((short) 16);
            XSSFCellStyle kpiSt = wb.createCellStyle(); kpiSt.setFont(kpiFont);

            int rowIdx  = 0;
            int colCount = 24;

            // ── Logo (anchored at rows 0-3, cols 0-1) ──
            embedExcelLogo(wb, sheet);

            // ── Header block (cols 2+ to leave space for logo) ──
            Row hr0 = sheet.createRow(rowIdx++); hr0.setHeightInPoints(26);
            setCell(hr0, 2, ORG_NAME, titleSt);

            Row hr1 = sheet.createRow(rowIdx++); hr1.setHeightInPoints(18);
            setCell(hr1, 2, REPORT_TITLE + "  |  " + DEPT_NAME, bold);

            Row hr2 = sheet.createRow(rowIdx++); hr2.setHeightInPoints(16);
            setCell(hr2, 2, "Ref: " + reportRef + "  |  Generated: " + LocalDateTime.now().format(DT_FMT), plain);

            Row hr3 = sheet.createRow(rowIdx++); hr3.setHeightInPoints(16);
            setCell(hr3, 2, "Department: " + deptLabel
                    + "  |  Scope: " + formatScopeLabel(auditScope)
                    + "  |  Period: " + formatDateRangeLabel(sortBy, dateFrom, dateTo), plain);

            sheet.createRow(rowIdx++);  // blank

            // ── Executive summary ──
            Row esHdr = sheet.createRow(rowIdx++); esHdr.setHeightInPoints(22);
            setCell(esHdr, 0, "EXECUTIVE SUMMARY", secSt);

            String[] kpiLbls = {"Total", "Completed", "In progress", "Overdue / late", "Pending"};
            long[]   kpiVals = {summary.total(), summary.completed(), summary.inProgress(),
                                summary.overdue(), summary.pending()};
            Row kpiL = sheet.createRow(rowIdx++); kpiL.setHeightInPoints(16);
            Row kpiV = sheet.createRow(rowIdx++); kpiV.setHeightInPoints(30);
            for (int k = 0; k < kpiLbls.length; k++) {
                setCell(kpiL, k, kpiLbls[k], bold);
                setCell(kpiV, k, kpiVals[k], kpiSt);
            }

            sheet.createRow(rowIdx++);  // blank

            // ── Breakdown tables (side by side) ──
            // cols 0-2 = implementation status  |  col 3 = gap  |  cols 4-6 = departments
            Map<String, Long> implData = implementationBreakdown(recommendations);
            Map<String, Long> deptData = departmentBreakdown(recommendations, 8);
            long bTotal = summary.total();

            Row bHdrRow = sheet.createRow(rowIdx++); bHdrRow.setHeightInPoints(20);
            setCell(bHdrRow, 0, "Implementation Status", hdrSt);
            setCell(bHdrRow, 1, "Count",                 hdrSt);
            setCell(bHdrRow, 2, "%",                     hdrSt);
            setCell(bHdrRow, 4, "Department",            hdrSt);
            setCell(bHdrRow, 5, "Count",                 hdrSt);
            setCell(bHdrRow, 6, "%",                     hdrSt);

            List<Map.Entry<String, Long>> implList = new ArrayList<>(implData.entrySet());
            List<Map.Entry<String, Long>> deptList = new ArrayList<>(deptData.entrySet());
            int bMax = Math.max(Math.max(implList.size(), deptList.size()), 1);
            boolean bAlt = false;
            for (int i = 0; i < bMax; i++) {
                Row br = sheet.createRow(rowIdx++); br.setHeightInPoints(18);
                XSSFCellStyle bSt = bAlt ? altSt : dataSt;
                bAlt = !bAlt;
                if (i < implList.size()) {
                    Map.Entry<String, Long> en = implList.get(i);
                    long pct = bTotal > 0 ? Math.round(100.0 * en.getValue() / bTotal) : 0;
                    setCell(br, 0, en.getKey(),   bSt);
                    setCell(br, 1, en.getValue(), bSt);
                    setCell(br, 2, pct + "%",     bSt);
                }
                if (i < deptList.size()) {
                    Map.Entry<String, Long> en = deptList.get(i);
                    long pct = bTotal > 0 ? Math.round(100.0 * en.getValue() / bTotal) : 0;
                    setCell(br, 4, en.getKey(),   bSt);
                    setCell(br, 5, en.getValue(), bSt);
                    setCell(br, 6, pct + "%",     bSt);
                }
            }

            sheet.createRow(rowIdx++);  // blank
            sheet.createRow(rowIdx++);  // blank

            // ── Recommendation register ──
            Row regTitle = sheet.createRow(rowIdx++); regTitle.setHeightInPoints(22);
            setCell(regTitle, 0, "RECOMMENDATION REGISTER  (" + recommendations.size() + " records)", secSt);
            sheet.addMergedRegion(new CellRangeAddress(
                    regTitle.getRowNum(), regTitle.getRowNum(), 0, colCount - 1));

            String[] headers = {
                    "#", "Finding ID", "Audit team", "Report title", "Audit engagement",
                    "Finding title", "Finding description", "Recommendation", "Corrective actions",
                    "Department", "Focal person", "Audit type", "Implementation status",
                    "Validation status", "Workflow stage", "Director comment",
                    "Dispatched to dept", "Dept response date", "Initial deadline",
                    "Current deadline", "Actual impl. date", "Validated date", "Risk flag", "Created"
            };

            int headerRowIdx = rowIdx;
            Row headerRow = sheet.createRow(rowIdx++); headerRow.setHeightInPoints(36);
            for (int i = 0; i < headers.length; i++) setCell(headerRow, i, headers[i], hdrSt);

            int rowNum = 1;
            boolean alternate = false;
            for (AuditRecommendationResponse rec : recommendations) {
                Row row = sheet.createRow(rowIdx++); row.setHeightInPoints(22);
                boolean red = hasRedFlag(rec);
                String valStatus = nullToEmpty(rec.getValidationStatus());
                XSSFCellStyle rs;
                if (red) rs = redSt;
                else if (valStatus.contains("FULLY_IMPLEMENTED")) rs = greenSt;
                else if (valStatus.contains("PARTIALLY_IMPLEMENTED")) rs = yellowSt;
                else rs = alternate ? altSt : dataSt;
                alternate = !alternate;

                int c = 0;
                setCell(row, c++, (long) rowNum++,                                                      rs);
                setCell(row, c++, nullToEmpty(rec.getRecommendationNumber()),                            rs);
                setCell(row, c++, nullToEmpty(rec.getAuditTeam()),                                       rs);
                setCell(row, c++, nullToEmpty(rec.getReportTitle()),                                     rs);
                setCell(row, c++, nullToEmpty(rec.getAuditEngagementTitle()),                            rs);
                setCell(row, c++, nullToEmpty(rec.getFindingTitle()),                                    rs);
                setCell(row, c++, truncate(nullToEmpty(rec.getDescription()), 2000),                     rs);
                setCell(row, c++, truncate(nullToEmpty(rec.getRecommendation()), 2000),                  rs);
                setCell(row, c++, truncate(nullToEmpty(rec.getCorrectiveActions()), 2000),               rs);
                setCell(row, c++, nullToEmpty(rec.getResponsibleDepartment()),                           rs);
                setCell(row, c++, nullToEmpty(rec.getAssignedFocalPerson()),                             rs);
                setCell(row, c++, internalExternalLabel(rec.getRecommendationType()),                    rs);
                setCell(row, c++, formatEnum(rec.getImplementationStatus()),                             rs);
                setCell(row, c++, formatEnum(rec.getValidationStatus()),                                 rs);
                setCell(row, c++, formatEnum(rec.getWorkflowStatus()),                                   rs);
                setCell(row, c++, truncate(nullToEmpty(rec.getDirectorComment()), 1000),                 rs);
                setCell(row, c++, formatSubmittedAt(rec.getDispatchedAt()),                              rs);
                setCell(row, c++, formatSubmittedAt(rec.getSubmittedAt()),                               rs);
                setCell(row, c++, formatDate(rec.getInitialDeadline()),                                  rs);
                setCell(row, c++, formatDate(rec.getDeadline()),                                         rs);
                setCell(row, c++, formatDate(rec.getActualImplementationDate()),                         rs);
                setCell(row, c++, formatSubmittedAt(rec.getValidatedAt()),                               rs);
                setCell(row, c++, redFlagLabel(rec).isEmpty() ? "On track" : redFlagLabel(rec),          rs);
                setCell(row, c,   rec.getCreatedAt() != null ? rec.getCreatedAt().format(D_FMT) : "",    rs);
            }

            // ── Post-processing ──
            if (rowIdx - 1 > headerRowIdx) {
                sheet.setAutoFilter(new CellRangeAddress(headerRowIdx, rowIdx - 1, 0, colCount - 1));
            }
            sheet.createFreezePane(0, headerRowIdx + 1);
            sheet.setRepeatingRows(CellRangeAddress.valueOf((headerRowIdx + 1) + ":" + (headerRowIdx + 1)));

            sheet.setColumnWidth(0, 1500);
            int[] widths = {0, 3500, 4500, 5000, 6000, 5000, 8000, 8000, 6000, 4500, 4000,
                            3500, 4500, 4000, 4500, 6000, 4000, 4000, 3800, 3800, 3800, 3800, 3800, 3500};
            for (int i = 1; i < widths.length; i++) sheet.setColumnWidth(i, widths[i]);

            var printSetup = sheet.getPrintSetup();
            printSetup.setLandscape(true);
            printSetup.setFitWidth((short) 1);
            printSetup.setFitHeight((short) 0);
            sheet.setFitToPage(true);

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            wb.write(outputStream);
            return outputStream.toByteArray();
        }
    }

    private static void setCell(Row row, int col, String val, CellStyle style) {
        Cell c = row.createCell(col);
        c.setCellValue(val != null ? val : "");
        if (style != null) c.setCellStyle(style);
    }

    private static void setCell(Row row, int col, long val, CellStyle style) {
        Cell c = row.createCell(col);
        c.setCellValue(val);
        if (style != null) c.setCellStyle(style);
    }

    private static String nullToEmpty(String s) {
        return s != null ? s : "";
    }

    private static String formatEnum(String s) {
        return s != null ? s.replace("_", " ") : "";
    }

    private static String formatDate(LocalDate d) {
        return d != null ? d.toString() : "";
    }

    private static String formatSubmittedAt(LocalDateTime t) {
        if (t == null) {
            return "";
        }
        return t.format(DT_FMT);
    }

    /**
     * Export recommendations to PDF format using iText (landscape).
     */
    public byte[] exportToPDF(
            String department,
            String userEmail,
            String auditScope,
            String sortBy,
            String sortDir,
            LocalDate dateFrom,
            LocalDate dateTo)
            throws IOException {
        List<AuditRecommendationResponse> recommendations =
                buildExportList(department, userEmail, auditScope, sortBy, sortDir, dateFrom, dateTo);

        ExportSummary summary = ExportSummary.from(recommendations);
        String deptLabel = department != null && !department.isEmpty() ? department : "All departments";
        String reportRef = reportReference();

        try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4.rotate(), 28, 28, 55, 45);
            PdfWriter writer = PdfWriter.getInstance(document, outputStream);
            writer.setPageEvent(new RraPdfFooter());

            document.open();

            addPdfPremiumHeader(document, deptLabel, auditScope, sortBy, sortDir, dateFrom, dateTo, reportRef);
            addPdfKpiDashboard(document, summary);
            addPdfAnalyticsSection(document, recommendations, summary);

            Font sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11,
                    new BaseColor(BRAND_DARK_RGB[0] & 0xFF, BRAND_DARK_RGB[1] & 0xFF, BRAND_DARK_RGB[2] & 0xFF));
            Paragraph section = new Paragraph("Recommendation register", sectionFont);
            section.setSpacingBefore(4f);
            section.setSpacingAfter(8f);
            document.add(section);

            int numCols = 13;
            PdfPTable table = new PdfPTable(numCols);
            table.setWidthPercentage(100);
            table.setWidths(new float[]{0.4f, 0.9f, 1.1f, 1f, 1.3f, 1f, 0.6f, 0.8f, 0.8f, 0.8f, 0.7f, 0.7f, 1f});
            table.setSpacingAfter(12f);
            table.setHeaderRows(1);

            Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 7f, BaseColor.WHITE);
            BaseColor headerBg = rgb(BRAND_DARK_RGB);

            String[] headers = {
                    "#", "Finding ID", "Engagement", "Finding", "Recommendation",
                    "Department", "Type", "Status", "Dispatched", "Initial due", "Due", "Actual", "Risk"
            };
            for (String h : headers) {
                PdfPCell cell = new PdfPCell(new Phrase(h, headerFont));
                cell.setBackgroundColor(headerBg);
                cell.setPadding(5f);
                cell.setHorizontalAlignment(Element.ALIGN_CENTER);
                cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
                cell.setBorderColor(BaseColor.WHITE);
                table.addCell(cell);
            }

            Font dataFont = FontFactory.getFont(FontFactory.HELVETICA, 6.5f, BaseColor.BLACK);
            Font indexFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 6.5f, rgb(BRAND_DARK_RGB));
            Font redDataFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 6.5f, rgb(STAT_RED_RGB));
            BaseColor altGray = new BaseColor(248, 250, 252);
            BaseColor redRow = new BaseColor(255, 235, 238);
            boolean alternate = false;
            int rowNum = 1;

            for (AuditRecommendationResponse rec : recommendations) {
                boolean red = hasRedFlag(rec);
                BaseColor rowBg = red ? redRow : (alternate ? altGray : BaseColor.WHITE);
                alternate = !alternate;

                addPdfCell(table, String.valueOf(rowNum++), indexFont, rowBg, Element.ALIGN_CENTER);
                addPdfCell(table, nullToEmpty(rec.getRecommendationNumber()), dataFont, rowBg, Element.ALIGN_LEFT);
                addPdfCell(table, truncate(nullToEmpty(rec.getAuditEngagementTitle()), 140), dataFont, rowBg, Element.ALIGN_LEFT);
                addPdfCell(table, truncate(nullToEmpty(rec.getFindingTitle()), 140), dataFont, rowBg, Element.ALIGN_LEFT);
                addPdfCell(table, truncate(nullToEmpty(rec.getRecommendation()), 280), dataFont, rowBg, Element.ALIGN_LEFT);
                addPdfCell(table, truncate(nullToEmpty(rec.getResponsibleDepartment()), 100), dataFont, rowBg, Element.ALIGN_LEFT);
                addPdfCell(table, internalExternalLabel(rec.getRecommendationType()), dataFont, rowBg, Element.ALIGN_CENTER);
                addPdfCell(table, truncate(formatEnum(rec.getImplementationStatus()), 70), dataFont, rowBg, Element.ALIGN_LEFT);
                addPdfCell(table, truncate(formatSubmittedAt(rec.getDispatchedAt()), 36), dataFont, rowBg, Element.ALIGN_CENTER);
                addPdfCell(table, formatDate(rec.getInitialDeadline()), dataFont, rowBg, Element.ALIGN_CENTER);
                addPdfCell(table, formatDate(rec.getDeadline()), dataFont, rowBg, Element.ALIGN_CENTER);
                addPdfCell(table, formatDate(rec.getActualImplementationDate()), dataFont, rowBg, Element.ALIGN_CENTER);

                String flagText = redFlagLabel(rec);
                Font f = red && !flagText.isEmpty() ? redDataFont : dataFont;
                addPdfCell(table, flagText.isEmpty() ? "On track" : flagText, f, rowBg, Element.ALIGN_CENTER);
            }

            document.add(table);

            Font legendFont = FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 7.5f, BaseColor.DARK_GRAY);
            document.add(new Paragraph(
                    "CONFIDENTIAL — For official use within Rwanda Revenue Authority only. "
                            + "Report ref: " + reportRef + ". "
                            + "Risk flag highlights overdue items or late completion.",
                    legendFont));

            document.close();
            return outputStream.toByteArray();
        } catch (DocumentException e) {
            log.error("Error generating PDF: {}", e.getMessage(), e);
            throw new IOException("Failed to generate PDF: " + e.getMessage(), e);
        }
    }

    private static BaseColor rgb(byte[] rgb) {
        return new BaseColor(rgb[0] & 0xFF, rgb[1] & 0xFF, rgb[2] & 0xFF);
    }

    private static void addPdfCell(PdfPTable table, String text, Font font, BaseColor bg, int align) {
        PdfPCell cell = new PdfPCell(new Phrase(text != null ? text : "", font));
        cell.setPadding(4f);
        cell.setBackgroundColor(bg);
        cell.setBorderColor(new BaseColor(218, 220, 224));
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setHorizontalAlignment(align);
        table.addCell(cell);
    }

    private byte[] loadLogoBytes() {
        try (InputStream is = new ClassPathResource(LOGO_RESOURCE).getInputStream()) {
            return is.readAllBytes();
        } catch (Exception e) {
            log.warn("RRA logo not found at {} — export will omit logo", LOGO_RESOURCE);
            return null;
        }
    }

    /** RRA logo files are WebP; convert to PNG for iText PDF and Apache POI. */
    private byte[] loadLogoPngBytes() {
        byte[] raw = loadLogoBytes();
        if (raw == null || raw.length == 0) {
            return null;
        }
        try (ByteArrayInputStream in = new ByteArrayInputStream(raw)) {
            BufferedImage image = ImageIO.read(in);
            if (image == null) {
                log.warn("Could not decode RRA logo image");
                return null;
            }
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(image, "png", png);
            return png.toByteArray();
        } catch (Exception e) {
            log.warn("Could not convert RRA logo to PNG: {}", e.getMessage());
            return null;
        }
    }

    private void addPdfPremiumHeader(Document document, String deptLabel, String auditScope,
            String sortBy, String sortDir, LocalDate dateFrom, LocalDate dateTo, String reportRef)
            throws DocumentException, IOException {
        byte[] logoBytes = loadLogoPngBytes();
        boolean hasLogo = logoBytes != null && logoBytes.length > 0;
        PdfPTable banner = new PdfPTable(hasLogo ? new float[]{1.1f, 4f} : new float[]{1f});
        banner.setWidthPercentage(100);
        banner.setSpacingAfter(10f);

        BaseColor bannerBg = rgb(BRAND_DARK_RGB);
        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 15, BaseColor.WHITE);
        Font subFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, new BaseColor(220, 230, 255));
        Font metaFont = FontFactory.getFont(FontFactory.HELVETICA, 8.5f, new BaseColor(200, 210, 240));

        if (hasLogo) {
            Image logo = Image.getInstance(logoBytes);
            logo.scaleToFit(72, 72);
            PdfPCell logoCell = new PdfPCell(logo, false);
            logoCell.setBackgroundColor(bannerBg);
            logoCell.setBorder(PdfPCell.NO_BORDER);
            logoCell.setPadding(10f);
            logoCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            banner.addCell(logoCell);
        }

        Paragraph block = new Paragraph();
        block.add(new Phrase(ORG_NAME + "\n", titleFont));
        block.add(new Phrase(REPORT_TITLE + "\n", subFont));
        block.add(new Phrase(DEPT_NAME + "\n\n", subFont));
        block.add(new Phrase("Department: " + deptLabel + "\n", metaFont));
        block.add(new Phrase("Scope: " + formatScopeLabel(auditScope) + "  |  Sort: "
                + formatSortByLabel(sortBy) + " (" + (sortDir != null && sortDir.equalsIgnoreCase("ASC") ? "oldest first" : "newest first") + ")\n", metaFont));
        block.add(new Phrase("Period: " + formatDateRangeLabel(sortBy, dateFrom, dateTo) + "  |  Ref: "
                + reportRef + "  |  Generated: " + LocalDateTime.now().format(DT_FMT), metaFont));

        PdfPCell textCell = new PdfPCell(block);
        textCell.setBackgroundColor(bannerBg);
        textCell.setBorder(PdfPCell.NO_BORDER);
        textCell.setPadding(12f);
        textCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        banner.addCell(textCell);
        document.add(banner);
    }

    private void addPdfKpiDashboard(Document document, ExportSummary summary) throws DocumentException {
        PdfPTable kpi = new PdfPTable(5);
        kpi.setWidthPercentage(100);
        kpi.setWidths(new float[]{1f, 1f, 1f, 1f, 1f});
        kpi.setSpacingAfter(10f);

        addPdfKpiCard(kpi, "Total", String.valueOf(summary.total()), BRAND_DARK_RGB);
        addPdfKpiCard(kpi, "Overdue / late", String.valueOf(summary.overdue()), STAT_RED_RGB);
        addPdfKpiCard(kpi, "Completed", String.valueOf(summary.completed()), STAT_GREEN_RGB);
        addPdfKpiCard(kpi, "In progress", String.valueOf(summary.inProgress()), STAT_ORANGE_RGB);
        addPdfKpiCard(kpi, "Pending", String.valueOf(summary.pending()), new byte[]{(byte) 117, (byte) 117, (byte) 117});
        document.add(kpi);
    }

    private void addPdfAnalyticsSection(Document document, List<AuditRecommendationResponse> recommendations,
                                        ExportSummary summary) throws DocumentException {
        Font sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9,
                new BaseColor(BRAND_DARK_RGB[0] & 0xFF, BRAND_DARK_RGB[1] & 0xFF, BRAND_DARK_RGB[2] & 0xFF));
        Paragraph title = new Paragraph("Executive analytics", sectionFont);
        title.setSpacingBefore(2f);
        title.setSpacingAfter(6f);
        document.add(title);

        PdfPTable row = new PdfPTable(2);
        row.setWidthPercentage(100);
        row.setWidths(new float[]{1f, 1f});
        row.setSpacingAfter(12f);

        row.addCell(buildPdfBreakdownTable("Implementation status", implementationBreakdown(recommendations)));
        row.addCell(buildPdfBreakdownTable("Top departments", departmentBreakdown(recommendations, 8)));
        document.add(row);

        Font scopeFont = FontFactory.getFont(FontFactory.HELVETICA, 8, BaseColor.DARK_GRAY);
        Paragraph scopeP = new Paragraph(
                "Internal audits: " + countAuditScope(recommendations, true)
                        + "  |  External audits: " + countAuditScope(recommendations, false)
                        + "  |  Completion rate: "
                        + (summary.total() > 0 ? Math.round(100.0 * summary.completed() / summary.total()) : 0) + "%",
                scopeFont);
        scopeP.setSpacingAfter(10f);
        document.add(scopeP);
    }

    private PdfPCell buildPdfBreakdownTable(String title, Map<String, Long> data) throws DocumentException {
        PdfPTable inner = new PdfPTable(2);
        inner.setWidthPercentage(100);
        Font headFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 7.5f, BaseColor.WHITE);
        Font dataFont = FontFactory.getFont(FontFactory.HELVETICA, 7f, BaseColor.BLACK);

        PdfPCell titleCell = new PdfPCell(new Phrase(title, headFont));
        titleCell.setColspan(2);
        titleCell.setBackgroundColor(rgb(BRAND_BLUE_RGB));
        titleCell.setPadding(5f);
        titleCell.setHorizontalAlignment(Element.ALIGN_CENTER);
        inner.addCell(titleCell);

        PdfPCell h1 = new PdfPCell(new Phrase("Category", headFont));
        h1.setBackgroundColor(rgb(BRAND_DARK_RGB));
        h1.setPadding(4f);
        inner.addCell(h1);
        PdfPCell h2 = new PdfPCell(new Phrase("Count", headFont));
        h2.setBackgroundColor(rgb(BRAND_DARK_RGB));
        h2.setPadding(4f);
        h2.setHorizontalAlignment(Element.ALIGN_CENTER);
        inner.addCell(h2);

        boolean alt = false;
        for (Map.Entry<String, Long> e : data.entrySet()) {
            BaseColor bg = alt ? new BaseColor(248, 250, 252) : BaseColor.WHITE;
            alt = !alt;
            PdfPCell c1 = new PdfPCell(new Phrase(truncate(e.getKey(), 80), dataFont));
            c1.setBackgroundColor(bg);
            c1.setPadding(3f);
            inner.addCell(c1);
            PdfPCell c2 = new PdfPCell(new Phrase(String.valueOf(e.getValue()), dataFont));
            c2.setBackgroundColor(bg);
            c2.setPadding(3f);
            c2.setHorizontalAlignment(Element.ALIGN_CENTER);
            inner.addCell(c2);
        }
        if (data.isEmpty()) {
            PdfPCell empty = new PdfPCell(new Phrase("No data", dataFont));
            empty.setColspan(2);
            empty.setPadding(6f);
            inner.addCell(empty);
        }

        PdfPCell wrapper = new PdfPCell(inner);
        wrapper.setBorderColor(rgb(BRAND_BLUE_RGB));
        wrapper.setBorderWidth(1f);
        wrapper.setPadding(4f);
        return wrapper;
    }

    private void addPdfKpiCard(PdfPTable table, String label, String value, byte[] accentRgb) throws DocumentException {
        Font labelFont = FontFactory.getFont(FontFactory.HELVETICA, 8, BaseColor.DARK_GRAY);
        Font valueFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, rgb(accentRgb));

        Paragraph p = new Paragraph();
        p.add(new Phrase(label + "\n", labelFont));
        p.add(new Phrase(value, valueFont));

        PdfPCell cell = new PdfPCell(p);
        cell.setBackgroundColor(rgb(BRAND_LIGHT_RGB));
        cell.setPadding(10f);
        cell.setBorderColor(rgb(BRAND_BLUE_RGB));
        cell.setBorderWidth(1.2f);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        table.addCell(cell);
    }

    private void writeExcelExecutiveSummarySheet(
            XSSFWorkbook workbook,
            List<AuditRecommendationResponse> recommendations,
            ExportSummary summary,
            String deptLabel,
            String auditScope,
            String sortBy,
            String sortDir,
            LocalDate dateFrom,
            LocalDate dateTo,
            String reportRef) {

        XSSFSheet sheet = workbook.createSheet("Executive Summary");
        sheet.setTabColor(new XSSFColor(STAT_GREEN_RGB, null));

        int colCount = 10;  // 5 KPIs × 2 cols each

        XSSFCellStyle bannerStyle   = createExcelBannerStyle(workbook);
        XSSFCellStyle bannerTitle   = createExcelBannerTitleStyle(workbook);
        XSSFCellStyle bannerSub     = createExcelBannerSubStyle(workbook);
        XSSFCellStyle metaStyle     = createExcelMetaStyle(workbook);
        XSSFCellStyle sectionStyle  = createExcelSectionStyle(workbook);
        XSSFCellStyle headStyle     = createExcelHeaderStyle(workbook);
        XSSFCellStyle dataStyle     = createExcelDataStyle(workbook);
        XSSFCellStyle altDataStyle  = createExcelAltDataStyle(workbook);
        XSSFCellStyle footerStyle   = createExcelFooterStyle(workbook);
        XSSFCellStyle kpiLabelStyle = createExcelKpiLabelStyle(workbook);

        // Color-coded KPI value styles
        XSSFCellStyle kpiBlue   = createExcelKpiValueColorStyle(workbook, BRAND_DARK_RGB);
        XSSFCellStyle kpiGreen  = createExcelKpiValueColorStyle(workbook, STAT_GREEN_RGB);
        XSSFCellStyle kpiOrange = createExcelKpiValueColorStyle(workbook, STAT_ORANGE_RGB);
        XSSFCellStyle kpiRed    = createExcelKpiValueColorStyle(workbook, STAT_RED_RGB);
        XSSFCellStyle kpiGray   = createExcelKpiValueColorStyle(workbook,
                new byte[]{(byte) 117, (byte) 117, (byte) 117});

        int rowIdx = 0;

        // ── Banner ──
        for (int r = 0; r < 3; r++) {
            Row br = sheet.createRow(rowIdx++);
            br.setHeightInPoints(r == 0 ? 44 : r == 1 ? 26 : 20);
            for (int c = 0; c < colCount; c++) br.createCell(c).setCellStyle(bannerStyle);
        }
        mergeAndSet(sheet, 0, 0, 0, colCount - 1, "Executive Summary  —  " + REPORT_TITLE, bannerTitle);
        mergeAndSet(sheet, 1, 0, 1, colCount - 1, ORG_NAME + "  |  " + DEPT_NAME, bannerSub);
        mergeAndSet(sheet, 2, 0, 2, colCount - 1,
                "Ref: " + reportRef + "  |  Generated: " + LocalDateTime.now().format(DT_FMT)
                        + "  |  Department: " + deptLabel, metaStyle);

        // ── Filter row ──
        Row filterRow = sheet.createRow(rowIdx++);
        filterRow.setHeightInPoints(18);
        mergeAndSet(sheet, filterRow.getRowNum(), 0, filterRow.getRowNum(), colCount - 1,
                "Scope: " + formatScopeLabel(auditScope)
                        + "  |  Period: " + formatDateRangeLabel(sortBy, dateFrom, dateTo), metaStyle);

        sheet.createRow(rowIdx++).setHeightInPoints(8);  // spacer

        // ── Color-coded KPI cards: Total | Completed | In progress | Overdue/late | Pending ──
        String[] kpiLabels = {"Total", "Completed", "In progress", "Overdue / late", "Pending"};
        String[] kpiValues = {
                String.valueOf(summary.total()),
                String.valueOf(summary.completed()),
                String.valueOf(summary.inProgress()),
                String.valueOf(summary.overdue()),
                String.valueOf(summary.pending())
        };
        XSSFCellStyle[] kpiValueStyles = {kpiBlue, kpiGreen, kpiOrange, kpiRed, kpiGray};

        Row kpiLabelRow = sheet.createRow(rowIdx++);
        kpiLabelRow.setHeightInPoints(16);
        Row kpiValueRow = sheet.createRow(rowIdx++);
        kpiValueRow.setHeightInPoints(36);
        for (int k = 0; k < kpiLabels.length; k++) {
            int s = (k * colCount) / kpiLabels.length;
            int e = ((k + 1) * colCount) / kpiLabels.length - 1;
            mergeAndSet(sheet, kpiLabelRow.getRowNum(), s, kpiLabelRow.getRowNum(), e, kpiLabels[k], kpiLabelStyle);
            mergeAndSet(sheet, kpiValueRow.getRowNum(), s, kpiValueRow.getRowNum(), e, kpiValues[k], kpiValueStyles[k]);
        }

        sheet.createRow(rowIdx++).setHeightInPoints(10);  // spacer

        // ── Side-by-side breakdown tables ──
        Map<String, Long> implData = implementationBreakdown(recommendations);
        Map<String, Long> deptData = departmentBreakdown(recommendations, 10);
        long total = summary.total();

        // Section headers
        Row secRow = sheet.createRow(rowIdx++);
        secRow.setHeightInPoints(22);
        mergeAndSet(sheet, secRow.getRowNum(), 0, secRow.getRowNum(), 4, "Implementation Status", sectionStyle);
        mergeAndSet(sheet, secRow.getRowNum(), 5, secRow.getRowNum(), 9, "Top Responsible Departments", sectionStyle);

        // Column headers
        Row hRow = sheet.createRow(rowIdx++);
        hRow.setHeightInPoints(24);
        mergeAndSet(sheet, hRow.getRowNum(), 0, hRow.getRowNum(), 3, "Status", headStyle);
        Cell hCntL = hRow.createCell(4); hCntL.setCellValue("Count (%)"); hCntL.setCellStyle(headStyle);
        mergeAndSet(sheet, hRow.getRowNum(), 5, hRow.getRowNum(), 8, "Department", headStyle);
        Cell hCntR = hRow.createCell(9); hCntR.setCellValue("Count (%)"); hCntR.setCellStyle(headStyle);

        // Data rows — both tables side by side
        List<Map.Entry<String, Long>> implList = new ArrayList<>(implData.entrySet());
        List<Map.Entry<String, Long>> deptList = new ArrayList<>(deptData.entrySet());
        int maxRows = Math.max(Math.max(implList.size(), deptList.size()), 1);

        for (int i = 0; i < maxRows; i++) {
            Row row = sheet.createRow(rowIdx++);
            row.setHeightInPoints(20);
            XSSFCellStyle s = (i % 2 == 0) ? dataStyle : altDataStyle;

            if (i < implList.size()) {
                Map.Entry<String, Long> en = implList.get(i);
                long pct = total > 0 ? Math.round(100.0 * en.getValue() / total) : 0;
                mergeAndSet(sheet, row.getRowNum(), 0, row.getRowNum(), 3, en.getKey(), s);
                Cell c4 = row.createCell(4);
                c4.setCellValue(en.getValue() + " (" + pct + "%)");
                c4.setCellStyle(s);
            } else {
                for (int c = 0; c <= 4; c++) row.createCell(c).setCellStyle(s);
            }

            if (i < deptList.size()) {
                Map.Entry<String, Long> en = deptList.get(i);
                long pct = total > 0 ? Math.round(100.0 * en.getValue() / total) : 0;
                mergeAndSet(sheet, row.getRowNum(), 5, row.getRowNum(), 8, en.getKey(), s);
                Cell c9 = row.createCell(9);
                c9.setCellValue(en.getValue() + " (" + pct + "%)");
                c9.setCellStyle(s);
            } else {
                for (int c = 5; c <= 9; c++) row.createCell(c).setCellStyle(s);
            }
        }

        sheet.createRow(rowIdx++).setHeightInPoints(8);  // spacer

        // ── Summary stats line ──
        long compRate    = total > 0 ? Math.round(100.0 * summary.completed() / total) : 0;
        long overdueRate = total > 0 ? Math.round(100.0 * summary.overdue()   / total) : 0;
        Row statsRow = sheet.createRow(rowIdx++);
        statsRow.setHeightInPoints(20);
        mergeAndSet(sheet, statsRow.getRowNum(), 0, statsRow.getRowNum(), colCount - 1,
                "Internal: " + countAuditScope(recommendations, true)
                        + "  |  External: " + countAuditScope(recommendations, false)
                        + "  |  Completion rate: " + compRate + "%"
                        + "  |  Overdue rate: " + overdueRate + "%",
                dataStyle);

        // ── Footer ──
        Row noteRow = sheet.createRow(rowIdx);
        mergeAndSet(sheet, noteRow.getRowNum(), 0, noteRow.getRowNum(), colCount - 1,
                "See \"Recommendation Register\" for full detail.  |  CONFIDENTIAL — RRA official use only.",
                footerStyle);

        // ── Column widths ──
        // Left: cols 0-3 = status name (wide), col 4 = count (narrower)
        for (int i = 0; i < 4; i++) sheet.setColumnWidth(i, 5500);
        sheet.setColumnWidth(4, 3000);
        // Right: cols 5-8 = dept name (wide), col 9 = count (narrower)
        for (int i = 5; i < 9; i++) sheet.setColumnWidth(i, 5000);
        sheet.setColumnWidth(9, 3000);
    }

    private static int writeExcelBreakdownBlock(
            XSSFSheet sheet, int rowIdx, int colCount, String title, Map<String, Long> data,
            XSSFCellStyle sectionStyle, XSSFCellStyle headStyle,
            XSSFCellStyle dataStyle, XSSFCellStyle altStyle) {
        Row sectionRow = sheet.createRow(rowIdx++);
        mergeAndSet(sheet, sectionRow.getRowNum(), 0, sectionRow.getRowNum(), colCount - 1, title, sectionStyle);

        Row head = sheet.createRow(rowIdx++);
        // Merge "Category" header across cols 0 to colCount-2 so it fills the label area
        mergeAndSet(sheet, head.getRowNum(), 0, head.getRowNum(), colCount - 2, "Category", headStyle);
        Cell h1 = head.createCell(colCount - 1);
        h1.setCellValue("Count");
        h1.setCellStyle(headStyle);

        boolean alt = false;
        for (Map.Entry<String, Long> e : data.entrySet()) {
            Row row = sheet.createRow(rowIdx++);
            row.setHeightInPoints(22);
            CellStyle style = alt ? altStyle : dataStyle;
            alt = !alt;
            // Merge category value across cols 0 to colCount-2 so long names are fully visible
            mergeAndSet(sheet, row.getRowNum(), 0, row.getRowNum(), colCount - 2, e.getKey(), style);
            Cell c1 = row.createCell(colCount - 1);
            c1.setCellValue(e.getValue());
            c1.setCellStyle(style);
        }
        if (data.isEmpty()) {
            Row empty = sheet.createRow(rowIdx++);
            mergeAndSet(sheet, empty.getRowNum(), 0, empty.getRowNum(), colCount - 1, "No records in this export", dataStyle);
        }
        sheet.createRow(rowIdx++).setHeightInPoints(4);
        return rowIdx;
    }

    private static CellStyle statusStyleFor(
            String status, Map<String, XSSFCellStyle> statusStyles, CellStyle fallback) {
        if (status == null) {
            return fallback;
        }
        XSSFCellStyle s = statusStyles.get(status.toUpperCase());
        return s != null ? s : fallback;
    }

    private static Map<String, XSSFCellStyle> createExcelStatusStyleMap(XSSFWorkbook workbook) {
        Map<String, XSSFCellStyle> map = new LinkedHashMap<>();
        map.put("FULLY_IMPLEMENTED", createExcelStatusBadgeStyle(workbook,
                new byte[]{(byte) 232, (byte) 245, (byte) 233}, STAT_GREEN_RGB));
        map.put("IN_PROGRESS", createExcelStatusBadgeStyle(workbook,
                new byte[]{(byte) 255, (byte) 243, (byte) 224}, STAT_ORANGE_RGB));
        map.put("PARTIALLY_IMPLEMENTED", createExcelStatusBadgeStyle(workbook,
                new byte[]{(byte) 255, (byte) 248, (byte) 225}, STAT_ORANGE_RGB));
        map.put("PENDING", createExcelStatusBadgeStyle(workbook,
                new byte[]{(byte) 245, (byte) 245, (byte) 245}, new byte[]{(byte) 97, (byte) 97, (byte) 97}));
        map.put("NOT_IMPLEMENTED", createExcelStatusBadgeStyle(workbook,
                new byte[]{(byte) 255, (byte) 235, (byte) 238}, STAT_RED_RGB));
        map.put("BEYOND_RRA_CONTROL", createExcelStatusBadgeStyle(workbook,
                new byte[]{(byte) 236, (byte) 239, (byte) 241}, new byte[]{(byte) 69, (byte) 90, (byte) 100}));
        map.put("NOT_APPLICABLE", createExcelStatusBadgeStyle(workbook,
                new byte[]{(byte) 236, (byte) 239, (byte) 241}, new byte[]{(byte) 69, (byte) 90, (byte) 100}));
        return map;
    }

    private static XSSFCellStyle createExcelStatusBadgeStyle(XSSFWorkbook workbook, byte[] lightBg, byte[] textRgb) {
        XSSFCellStyle style = createExcelDataStyle(workbook);
        style.setFillForegroundColor(new XSSFColor(lightBg, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        XSSFFont font = workbook.createFont();
        font.setBold(true);
        font.setColor(new XSSFColor(textRgb, null));
        style.setFont(font);
        return style;
    }

    private static XSSFCellStyle createExcelOnTrackStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = createExcelDataStyle(workbook);
        XSSFFont font = workbook.createFont();
        font.setBold(true);
        font.setColor(new XSSFColor(STAT_GREEN_RGB, null));
        style.setFont(font);
        return style;
    }

    private static XSSFCellStyle createExcelRiskAlertStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = createExcelRedFlagStyle(workbook);
        XSSFFont font = workbook.createFont();
        font.setBold(true);
        font.setColor(new XSSFColor(STAT_RED_RGB, null));
        style.setFont(font);
        return style;
    }

    private static XSSFCellStyle createExcelFooterStyle(XSSFWorkbook workbook) {
        XSSFFont font = workbook.createFont();
        font.setFontHeightInPoints((short) 8);
        font.setItalic(true);
        font.setColor(new XSSFColor(new byte[]{(byte) 120, (byte) 120, (byte) 120}, null));
        XSSFCellStyle style = workbook.createCellStyle();
        style.setFont(font);
        style.setFillForegroundColor(new XSSFColor(new byte[]{(byte) 245, (byte) 245, (byte) 245}, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        return style;
    }

    private void embedExcelLogo(XSSFWorkbook workbook, XSSFSheet sheet) {
        byte[] logoBytes = loadLogoPngBytes();
        if (logoBytes == null || logoBytes.length == 0) return;
        try {
            int picIdx = workbook.addPicture(logoBytes, Workbook.PICTURE_TYPE_PNG);
            Drawing<?> drawing = sheet.createDrawingPatriarch();
            // Anchor: cols 0-1, rows 0-3 — floats over the dark-blue banner background
            XSSFClientAnchor anchor = new XSSFClientAnchor(0, 0, 0, 0, 0, 0, 2, 4);
            anchor.setAnchorType(ClientAnchor.AnchorType.MOVE_AND_RESIZE);
            drawing.createPicture(anchor, picIdx);
        } catch (Exception e) {
            log.warn("Could not embed logo in Excel: {}", e.getMessage());
        }
    }

    private static void mergeAndSet(XSSFSheet sheet, int row, int colStart, int rowEnd, int colEnd,
                                    String value, CellStyle style) {
        Row r = sheet.getRow(row);
        if (r == null) {
            return;
        }
        Cell c = r.getCell(colStart);
        if (c == null) {
            c = r.createCell(colStart);
        }
        c.setCellValue(value);
        c.setCellStyle(style);
        if (row != rowEnd || colStart != colEnd) {
            sheet.addMergedRegion(new CellRangeAddress(row, rowEnd, colStart, colEnd));
        }
    }

    private static int writeExcelKpiRow(XSSFSheet sheet, int rowIdx, ExportSummary summary,
                                         XSSFCellStyle labelStyle, XSSFCellStyle valueStyle, int colCount,
                                         boolean fiveKpis) {
        String[][] kpis = fiveKpis
                ? new String[][]{
                {"Total", String.valueOf(summary.total())},
                {"Overdue / late", String.valueOf(summary.overdue())},
                {"Completed", String.valueOf(summary.completed())},
                {"In progress", String.valueOf(summary.inProgress())},
                {"Pending", String.valueOf(summary.pending())}
        }
                : new String[][]{
                {"Total recommendations", String.valueOf(summary.total())},
                {"Overdue / late", String.valueOf(summary.overdue())},
                {"Completed", String.valueOf(summary.completed())},
                {"In progress / pending", String.valueOf(summary.inProgress() + summary.pending())}
        };
        int kpiCount = kpis.length;
        Row labelRow = sheet.createRow(rowIdx++);
        labelRow.setHeightInPoints(16);
        Row valueRow = sheet.createRow(rowIdx++);
        valueRow.setHeightInPoints(28);
        for (int k = 0; k < kpiCount; k++) {
            int start = (k * colCount) / kpiCount;
            int end = ((k + 1) * colCount) / kpiCount - 1;
            mergeAndSet(sheet, labelRow.getRowNum(), start, labelRow.getRowNum(), end, kpis[k][0], labelStyle);
            mergeAndSet(sheet, valueRow.getRowNum(), start, valueRow.getRowNum(), end, kpis[k][1], valueStyle);
        }
        Row gap = sheet.createRow(rowIdx++);
        gap.setHeightInPoints(6);
        return rowIdx;
    }

    private static XSSFCellStyle createExcelBannerStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        style.setFillForegroundColor(new XSSFColor(BRAND_DARK_RGB, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return style;
    }

    private static XSSFCellStyle createExcelBannerTitleStyle(XSSFWorkbook workbook) {
        XSSFFont font = workbook.createFont();
        font.setBold(true);
        font.setFontHeightInPoints((short) 16);
        font.setColor(new XSSFColor(BRAND_WHITE_RGB, null));
        XSSFCellStyle style = workbook.createCellStyle();
        style.setFont(font);
        style.setFillForegroundColor(new XSSFColor(BRAND_DARK_RGB, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setWrapText(false);
        return style;
    }

    private static XSSFCellStyle createExcelBannerSubStyle(XSSFWorkbook workbook) {
        XSSFFont font = workbook.createFont();
        font.setFontHeightInPoints((short) 10);
        font.setColor(new XSSFColor(new byte[]{(byte) 220, (byte) 230, (byte) 255}, null));
        XSSFCellStyle style = workbook.createCellStyle();
        style.setFont(font);
        style.setFillForegroundColor(new XSSFColor(BRAND_DARK_RGB, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }

    private static XSSFCellStyle createExcelMetaStyle(XSSFWorkbook workbook) {
        XSSFFont font = workbook.createFont();
        font.setFontHeightInPoints((short) 9);
        font.setItalic(true);
        font.setColor(new XSSFColor(new byte[]{(byte) 240, (byte) 248, (byte) 255}, null));
        XSSFCellStyle style = workbook.createCellStyle();
        style.setFont(font);
        style.setFillForegroundColor(new XSSFColor(BRAND_DARK_RGB, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }

    private static XSSFCellStyle createExcelKpiLabelStyle(XSSFWorkbook workbook) {
        XSSFFont font = workbook.createFont();
        font.setFontHeightInPoints((short) 9);
        font.setColor(new XSSFColor(new byte[]{(byte) 90, (byte) 90, (byte) 90}, null));
        XSSFCellStyle style = workbook.createCellStyle();
        style.setFont(font);
        style.setFillForegroundColor(new XSSFColor(BRAND_LIGHT_RGB, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        return style;
    }

    private static XSSFCellStyle createExcelKpiValueStyle(XSSFWorkbook workbook) {
        XSSFFont font = workbook.createFont();
        font.setBold(true);
        font.setFontHeightInPoints((short) 16);
        font.setColor(new XSSFColor(BRAND_DARK_RGB, null));
        XSSFCellStyle style = workbook.createCellStyle();
        style.setFont(font);
        style.setFillForegroundColor(new XSSFColor(BRAND_LIGHT_RGB, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setBorderBottom(BorderStyle.MEDIUM);
        style.setBottomBorderColor(new XSSFColor(BRAND_BLUE_RGB, null));
        return style;
    }

    private static XSSFCellStyle createExcelKpiValueColorStyle(XSSFWorkbook workbook, byte[] colorRgb) {
        XSSFFont font = workbook.createFont();
        font.setBold(true);
        font.setFontHeightInPoints((short) 18);
        font.setColor(new XSSFColor(colorRgb, null));
        XSSFCellStyle style = workbook.createCellStyle();
        style.setFont(font);
        style.setFillForegroundColor(new XSSFColor(BRAND_LIGHT_RGB, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setBorderBottom(BorderStyle.MEDIUM);
        style.setBottomBorderColor(new XSSFColor(colorRgb, null));
        return style;
    }

    private static XSSFCellStyle createExcelSectionStyle(XSSFWorkbook workbook) {
        XSSFFont font = workbook.createFont();
        font.setBold(true);
        font.setFontHeightInPoints((short) 11);
        font.setColor(new XSSFColor(BRAND_DARK_RGB, null));
        XSSFCellStyle style = workbook.createCellStyle();
        style.setFont(font);
        style.setFillForegroundColor(new XSSFColor(new byte[]{(byte) 236, (byte) 239, (byte) 241}, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setIndention((short) 1);
        return style;
    }

    private static XSSFCellStyle createExcelIndexStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = createExcelDataStyle(workbook);
        XSSFFont font = workbook.createFont();
        font.setBold(true);
        font.setColor(new XSSFColor(BRAND_DARK_RGB, null));
        style.setFont(font);
        style.setAlignment(HorizontalAlignment.CENTER);
        return style;
    }

    private static XSSFCellStyle createExcelHeaderStyle(XSSFWorkbook workbook) {
        XSSFFont font = workbook.createFont();
        font.setBold(true);
        font.setFontHeightInPoints((short) 10);
        font.setColor(new XSSFColor(new byte[]{(byte) 255, (byte) 255, (byte) 255}, null));
        XSSFCellStyle style = workbook.createCellStyle();
        style.setFont(font);
        style.setFillForegroundColor(new XSSFColor(BRAND_DARK_RGB, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setWrapText(true);
        style.setBorderBottom(BorderStyle.MEDIUM);
        style.setBorderTop(BorderStyle.MEDIUM);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        return style;
    }

    private static XSSFCellStyle createExcelDataStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        style.setWrapText(true);
        style.setVerticalAlignment(VerticalAlignment.TOP);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        return style;
    }

    private static XSSFCellStyle createExcelAltDataStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = createExcelDataStyle(workbook);
        style.setFillForegroundColor(new XSSFColor(new byte[]{(byte) 248, (byte) 250, (byte) 252}, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return style;
    }

    private static XSSFCellStyle createExcelRedFlagStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = createExcelDataStyle(workbook);
        style.setFillForegroundColor(new XSSFColor(new byte[]{(byte) 255, (byte) 235, (byte) 238}, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        XSSFFont font = workbook.createFont();
        font.setColor(new XSSFColor(new byte[]{(byte) 198, (byte) 40, (byte) 40}, null));
        style.setFont(font);
        return style;
    }

    /** Page footer with RRA branding and page numbers. */
    private static class RraPdfFooter extends PdfPageEventHelper {
        private static final BaseFont FOOTER_BASE;

        static {
            BaseFont bf;
            try {
                bf = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, BaseFont.NOT_EMBEDDED);
            } catch (Exception e) {
                bf = null;
            }
            FOOTER_BASE = bf;
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            if (FOOTER_BASE == null) {
                return;
            }
            PdfContentByte cb = writer.getDirectContent();
            int page = writer.getPageNumber();
            String text = ORG_NAME + "  |  " + DEPT_NAME + "  |  " + REPORT_TITLE + "  |  Page " + page;
            float x = (document.left() + document.right()) / 2;
            float y = document.bottom() - 20;
            cb.beginText();
            cb.setFontAndSize(FOOTER_BASE, 8);
            cb.setColorFill(BaseColor.GRAY);
            cb.showTextAligned(Element.ALIGN_CENTER, text, x, y, 0);
            cb.endText();
            cb.setLineWidth(0.5f);
            cb.setColorStroke(new BaseColor(BRAND_BLUE_RGB[0] & 0xFF, BRAND_BLUE_RGB[1] & 0xFF, BRAND_BLUE_RGB[2] & 0xFF));
            cb.moveTo(document.left(), document.bottom() - 8);
            cb.lineTo(document.right(), document.bottom() - 8);
            cb.stroke();
        }
    }

    private List<AuditRecommendationResponse> getFilteredRecommendations(String department, String userEmail) {
        List<AuditRecommendationResponse> allRecommendations = auditRecommendationService.getAllRecommendations(userEmail);

        if (department != null && !department.isEmpty()) {
            return allRecommendations.stream()
                    .filter(rec -> rec.getResponsibleDepartment() != null
                            && rec.getResponsibleDepartment().equals(department))
                    .collect(Collectors.toList());
        }

        return allRecommendations;
    }

    private List<AuditRecommendationResponse> buildExportList(
            String department,
            String userEmail,
            String auditScope,
            String sortBy,
            String sortDir,
            LocalDate dateFrom,
            LocalDate dateTo) {
        LocalDate from = dateFrom;
        LocalDate to = dateTo;
        if (from != null && to != null && from.isAfter(to)) {
            LocalDate tmp = from;
            from = to;
            to = tmp;
        }
        List<AuditRecommendationResponse> list = new ArrayList<>(getFilteredRecommendations(department, userEmail));
        if (auditScope != null && !auditScope.isBlank() && !auditScope.equalsIgnoreCase("ALL")) {
            String scope = auditScope.trim();
            if (scope.equalsIgnoreCase("INTERNAL")) {
                // Legacy value: IA + QMS internal
                list = list.stream().filter(ReportExportService::isInternalAuditType).collect(Collectors.toList());
            } else if (scope.equalsIgnoreCase("EXTERNAL")) {
                // Legacy value: EA + QMS external
                list = list.stream().filter(ReportExportService::isExternalAuditType).collect(Collectors.toList());
            } else {
                // Exact recommendation type (IA / EA / QMS_IA / QMS_EA) — QMS kept separate.
                list = list.stream()
                        .filter(r -> scope.equalsIgnoreCase(r.getRecommendationType()))
                        .collect(Collectors.toList());
            }
        }
        if (from != null || to != null) {
            final LocalDate f = from;
            final LocalDate t = to;
            final String sb = sortBy != null ? sortBy : "CREATED";
            list = list.stream()
                    .filter(rec -> passesDateRange(rec, sb, f, t))
                    .collect(Collectors.toList());
        }
        Comparator<AuditRecommendationResponse> cmp = comparatorForSort(sortBy, sortDir);
        list.sort(cmp);
        return list;
    }

    /** Calendar date of the field used for sorting / period filter. */
    private static LocalDate sortFieldDate(AuditRecommendationResponse rec, String sortBy) {
        String sb = sortBy != null ? sortBy.toUpperCase() : "CREATED";
        switch (sb) {
            case "UPLOADED":
                return rec.getUploadedAt() != null ? rec.getUploadedAt().toLocalDate() : null;
            case "SUBMITTED":
                return rec.getSubmittedAt() != null ? rec.getSubmittedAt().toLocalDate() : null;
            case "CREATED":
            default:
                return rec.getCreatedAt() != null ? rec.getCreatedAt().toLocalDate() : null;
        }
    }

    private static boolean passesDateRange(AuditRecommendationResponse rec, String sortBy, LocalDate from, LocalDate to) {
        LocalDate d = sortFieldDate(rec, sortBy);
        if (d == null) {
            return false;
        }
        if (from != null && d.isBefore(from)) {
            return false;
        }
        if (to != null && d.isAfter(to)) {
            return false;
        }
        return true;
    }

    private static String formatDateRangeLabel(String sortBy, LocalDate from, LocalDate to) {
        if (from == null && to == null) {
            return "no date filter (all dates)";
        }
        String field = formatSortByLabel(sortBy);
        if (from != null && to != null) {
            return String.format("%s — %s (%s)", from.format(D_FMT), to.format(D_FMT), field);
        }
        if (from != null) {
            return String.format("from %s (%s)", from.format(D_FMT), field);
        }
        return String.format("until %s (%s)", to.format(D_FMT), field);
    }

    private static boolean isInternalAuditType(AuditRecommendationResponse r) {
        String t = r.getRecommendationType();
        return "IA".equals(t) || "QMS_IA".equals(t);
    }

    private static boolean isExternalAuditType(AuditRecommendationResponse r) {
        String t = r.getRecommendationType();
        return "EA".equals(t) || "QMS_EA".equals(t);
    }

    private static String internalExternalLabel(String recommendationType) {
        if (recommendationType == null) {
            return "";
        }
        switch (recommendationType) {
            case "IA": return "Internal Audit (IA)";
            case "EA": return "External Audit (EA)";
            case "QMS_IA": return "QMS Internal";
            case "QMS_EA": return "QMS External";
            default: return recommendationType;
        }
    }

    private static String formatScopeLabel(String auditScope) {
        if (auditScope == null || auditScope.isBlank() || "ALL".equalsIgnoreCase(auditScope)) {
            return "All audit types";
        }
        if ("INTERNAL".equalsIgnoreCase(auditScope)) {
            return "Internal audits only (IA / QMS-IA)";
        }
        if ("EXTERNAL".equalsIgnoreCase(auditScope)) {
            return "External audits only (EA / QMS-EA)";
        }
        switch (auditScope.toUpperCase()) {
            case "IA": return "Internal Audit (IA) only";
            case "EA": return "External Audit (EA) only";
            case "QMS_IA": return "QMS Internal only";
            case "QMS_EA": return "QMS External only";
            default: return auditScope;
        }
    }

    private static String formatSortByLabel(String sortBy) {
        if (sortBy == null || sortBy.isBlank()) {
            return "Created date";
        }
        switch (sortBy.toUpperCase()) {
            case "UPLOADED":
                return "Uploaded date";
            case "SUBMITTED":
                return "Submission to focal date";
            case "CREATED":
            default:
                return "Created date";
        }
    }

    private static Comparator<AuditRecommendationResponse> comparatorForSort(String sortBy, String sortDir) {
        boolean asc = sortDir != null && sortDir.equalsIgnoreCase("ASC");
        java.util.function.Function<AuditRecommendationResponse, LocalDateTime> keyFun = rec -> {
            String sb = sortBy != null ? sortBy.toUpperCase() : "CREATED";
            switch (sb) {
                case "UPLOADED":
                    return rec.getUploadedAt();
                case "SUBMITTED":
                    return rec.getSubmittedAt();
                case "CREATED":
                default:
                    return rec.getCreatedAt();
            }
        };
        Comparator<LocalDateTime> timeOrder = asc
                ? Comparator.nullsLast(Comparator.<LocalDateTime>naturalOrder())
                : Comparator.nullsLast(Comparator.<LocalDateTime>reverseOrder());
        Comparator<AuditRecommendationResponse> byTime = Comparator.comparing(keyFun, timeOrder);
        return byTime.thenComparing(r -> r.getId() != null ? r.getId() : 0L);
    }

    /** Backward-compatible overload (default: newest first by created date, all scopes). */
    public byte[] exportToExcel(String department, String userEmail) throws IOException {
        return exportToExcel(department, userEmail, "ALL", "CREATED", "DESC", null, null);
    }

    public byte[] exportToPDF(String department, String userEmail) throws IOException {
        return exportToPDF(department, userEmail, "ALL", "CREATED", "DESC", null, null);
    }

    /** Backward-compatible: no date range. */
    public byte[] exportToExcel(String department, String userEmail, String auditScope, String sortBy, String sortDir)
            throws IOException {
        return exportToExcel(department, userEmail, auditScope, sortBy, sortDir, null, null);
    }

    public byte[] exportToPDF(String department, String userEmail, String auditScope, String sortBy, String sortDir)
            throws IOException {
        return exportToPDF(department, userEmail, auditScope, sortBy, sortDir, null, null);
    }
}
