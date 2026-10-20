package com.rra.report.controller;

import java.io.IOException;
import java.util.List;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import com.rra.report.dto.*;
import com.rra.common.security.CurrentUser;
import com.rra.common.security.JwtUtil;
import com.rra.report.security.ReportAccessPolicy;
import com.rra.report.service.ReportService;
import com.rra.report.service.SummaryMatrixExporter;
import com.rra.report.service.SummaryMatrixService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private static final Logger log = LoggerFactory.getLogger(ReportController.class);

    private final ReportService reportService;
    private final ReportAccessPolicy accessPolicy;
    private final JwtUtil jwtUtil;
    private final SummaryMatrixService summaryMatrixService;
    private final SummaryMatrixExporter summaryMatrixExporter;

    public ReportController(ReportService reportService, ReportAccessPolicy accessPolicy, JwtUtil jwtUtil,
                            SummaryMatrixService summaryMatrixService, SummaryMatrixExporter summaryMatrixExporter) {
        this.reportService = reportService;
        this.accessPolicy = accessPolicy;
        this.jwtUtil = jwtUtil;
        this.summaryMatrixService = summaryMatrixService;
        this.summaryMatrixExporter = summaryMatrixExporter;
    }

    @PostMapping("/generate")
    public ResponseEntity<ReportResponse> generate(
            @Valid @RequestBody ReportRequest request,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken,
            @RequestHeader(value = "X-User-Department", required = false) String userDepartment,
            HttpServletRequest servletRequest) throws IOException {
        return ResponseEntity.ok(reportService.generate(
                request, userEmail, authToken,
                resolveUserDepartment(userDepartment, authToken, servletRequest),
                accessPolicy.isDepartmentScoped()));
    }

    @GetMapping
    public ResponseEntity<List<ReportResponse>> list(@CurrentUser String userEmail) {
        return ResponseEntity.ok(reportService.listForCurrentUser(userEmail));
    }

    @GetMapping("/all")
    public ResponseEntity<List<ReportResponse>> listAll(@CurrentUser String userEmail) {
        accessPolicy.requirePrivilegedReportAccess();
        return ResponseEntity.ok(reportService.listAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ReportResponse> findById(@PathVariable Long id, @CurrentUser String userEmail) {
        ReportResponse report = reportService.findById(id);
        accessPolicy.requireSameUserOrPrivileged(report.getGeneratedBy(), userEmail);
        return ResponseEntity.ok(report);
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<byte[]> download(@PathVariable Long id, @CurrentUser String userEmail) {
        accessPolicy.requireSameUserOrPrivileged(reportService.findById(id).getGeneratedBy(), userEmail);
        return reportService.download(id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> softDelete(@PathVariable Long id, @CurrentUser String userEmail) {
        accessPolicy.requireSameUserOrPrivileged(reportService.findById(id).getGeneratedBy(), userEmail);
        reportService.softDelete(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * Dashboard KPIs.
     *
     * <p>The frontend calls {@code GET /api/dashboard/stats?department=X}; the
     * gateway rewrites {@code /api/dashboard/**} to this path, so the selected
     * department arrives here as {@code department}. Department-scoped users are
     * always pinned to their own department, matching the monolith
     * {@code DashboardService#getDashboardStats}.
     *
     * <p>Department resolution is trusted in this order: the verified JWT
     * {@code department} claim first, then the filter-injected
     * {@code X-User-Department} header (also JWT-derived). A raw client header
     * that disagrees with the JWT is ignored and logged, so a scoped caller
     * cannot widen their own scope.
     */
    @GetMapping("/stats")
    public ResponseEntity<StatsResponse> stats(
            @RequestParam(required = false) String department,
            @RequestHeader(value = "Authorization", required = false) String authToken,
            @RequestHeader(value = "X-User-Department", required = false) String userDepartment,
            HttpServletRequest request) {
        return ResponseEntity.ok(reportService.stats(
                authToken, resolveUserDepartment(userDepartment, authToken, request),
                accessPolicy.isDepartmentScoped(), department));
    }

    @GetMapping("/trend")
    public ResponseEntity<List<DashboardTrendPoint>> trend(
            @RequestHeader(value = "Authorization", required = false) String authToken,
            @RequestHeader(value = "X-User-Department", required = false) String userDepartment,
            HttpServletRequest request) {
        return ResponseEntity.ok(reportService.trend(
                authToken, resolveUserDepartment(userDepartment, authToken, request),
                accessPolicy.isDepartmentScoped()));
    }

    /**
     * Summary Matrix JSON preview for the selected reporting period.
     * Backend enforces Director IA / Unit Director / Team Leader QMS scoping.
     */
    @GetMapping("/summary-matrix")
    public ResponseEntity<SummaryMatrixResponse> summaryMatrix(
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken,
            @RequestHeader(value = "X-User-Department", required = false) String userDepartment,
            HttpServletRequest request) {
        return ResponseEntity.ok(summaryMatrixService.build(
                parseMatrixDate(dateFrom, "dateFrom"), parseMatrixDate(dateTo, "dateTo"),
                userEmail, authToken,
                resolveUserDepartment(userDepartment, authToken, request)));
    }

    /**
     * Summary Matrix .xlsx export for the selected reporting period.
     * Same period filter + role scope as the JSON preview; filename carries the period.
     */
    @GetMapping("/summary-matrix/export/xlsx")
    public ResponseEntity<byte[]> exportSummaryMatrix(
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken,
            @RequestHeader(value = "X-User-Department", required = false) String userDepartment,
            HttpServletRequest request) throws IOException {
        LocalDate from = parseMatrixDate(dateFrom, "dateFrom");
        LocalDate to = parseMatrixDate(dateTo, "dateTo");
        SummaryMatrixResponse matrix = summaryMatrixService.build(
                from, to, userEmail, authToken,
                resolveUserDepartment(userDepartment, authToken, request));
        byte[] content = summaryMatrixExporter.toXlsx(matrix);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", summaryMatrixFilename(from, to));
        headers.setContentLength(content.length);

        return ResponseEntity.ok().headers(headers).body(content);
    }

    /**
     * Lenient date parser: absent/blank means unbounded; otherwise strict ISO yyyy-MM-dd.
     * Blank strings (e.g. All periods sending dateFrom=) must not become HTTP 400 —
     * that was the "Malformed or invalid request [BAD_REQUEST]" users saw.
     */
    private static LocalDate parseMatrixDate(String value, String name) {
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDate.parse(value.trim());
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid reporting period: " + name + " must be yyyy-MM-dd");
        }
    }

    private static String summaryMatrixFilename(LocalDate from, LocalDate to) {
        String range = (from != null || to != null)
                ? "_" + (from != null ? from.toString() : "start") + "_to_" + (to != null ? to.toString() : "now")
                : "_all_periods";
        return "ARTS_Summary_Matrix" + range + ".xlsx";
    }

    @GetMapping("/export/excel")
    public ResponseEntity<byte[]> exportExcel(
            @RequestParam(required = false) String department,
            @RequestParam(required = false, defaultValue = "ALL") String auditScope,
            @RequestParam(required = false, defaultValue = "CREATED") String sortBy,
            @RequestParam(required = false, defaultValue = "DESC") String sortDir,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestHeader(value = "Authorization", required = false) String authToken,
            @RequestHeader(value = "X-User-Department", required = false) String userDepartment,
            HttpServletRequest request) throws IOException {
        byte[] content = reportService.exportExcel(department, auditScope, sortBy, sortDir,
                dateFrom, dateTo, resolveUserDepartment(userDepartment, authToken, request),
                accessPolicy.isDepartmentScoped(), authToken);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment",
                exportFilename("xlsx", department, auditScope, sortBy, dateFrom, dateTo));
        headers.setContentLength(content.length);

        return ResponseEntity.ok().headers(headers).body(content);
    }

    @GetMapping("/export/pdf")
    public ResponseEntity<byte[]> exportPdf(
            @RequestParam(required = false) String department,
            @RequestParam(required = false, defaultValue = "ALL") String auditScope,
            @RequestParam(required = false, defaultValue = "CREATED") String sortBy,
            @RequestParam(required = false, defaultValue = "DESC") String sortDir,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestHeader(value = "Authorization", required = false) String authToken,
            @RequestHeader(value = "X-User-Department", required = false) String userDepartment,
            HttpServletRequest request) throws IOException {
        byte[] content = reportService.exportPdf(department, auditScope, sortBy, sortDir,
                dateFrom, dateTo, resolveUserDepartment(userDepartment, authToken, request),
                accessPolicy.isDepartmentScoped(), authToken);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment",
                exportFilename("pdf", department, auditScope, sortBy, dateFrom, dateTo));
        headers.setContentLength(content.length);
        headers.setCacheControl("must-revalidate, post-check=0, pre-check=0");

        return ResponseEntity.ok().headers(headers).body(content);
    }

    /**
     * Monolith-compatible download name:
     * {@code RRA_ARTS_<department|all>_<scope>_<sortBy>_<yyyyMMdd_HHmmss><date-range>.<ext>}.
     * The frontend reads this from {@code Content-Disposition}, so it must match
     * {@code ReportExportController} exactly.
     */
    private static String exportFilename(String extension, String department, String auditScope,
                                         String sortBy, LocalDate dateFrom, LocalDate dateTo) {
        String departmentPart = department != null
                ? department.replaceAll("[^a-zA-Z0-9]", "_")
                : "all";
        String scopePart = auditScope != null ? auditScope.toLowerCase() : "all";
        String sortPart = sortBy != null ? sortBy.toLowerCase() : "created";
        return String.format("RRA_ARTS_%s_%s_%s_%s%s.%s",
                departmentPart,
                scopePart,
                sortPart,
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")),
                dateRangeFilenamePart(dateFrom, dateTo),
                extension);
    }

    private static String dateRangeFilenamePart(LocalDate from, LocalDate to) {
        if (from == null && to == null) {
            return "";
        }
        if (from != null && to != null) {
            return "_" + from + "_to_" + to;
        }
        if (from != null) {
            return "_from_" + from;
        }
        return "_until_" + to;
    }

    /**
     * Trusted department for a department-scoped caller.
     *
     * <p>Order: (1) the verified JWT {@code department} claim from
     * {@code Authorization: Bearer}; (2) the {@code X-User-Department} header,
     * which {@code JwtAuthFilter} already overrides with the JWT-derived value;
     * (3) the request-scoped wrapper value. A caller-supplied header that
     * disagrees with the JWT is ignored (JWT wins) and logged, so a scoped
     * caller can never widen their own scope by spoofing the header.
     *
     * <p>Returns {@code null} when neither source knows the department; the
     * service layer then treats the caller as unscoped-but-empty (no guessing).
     */
    private String resolveUserDepartment(String headerDepartment, String authToken,
                                         HttpServletRequest request) {
        String jwtDepartment = null;
        if (authToken != null && authToken.startsWith("Bearer ") && jwtUtil != null) {
            try {
                jwtDepartment = jwtUtil.extractDepartment(authToken.substring(7));
            } catch (Exception ignored) {
                jwtDepartment = null;
            }
        }
        String header = headerDepartment != null ? headerDepartment.trim() : null;
        if (jwtDepartment != null && !jwtDepartment.isBlank()) {
            String trusted = jwtDepartment.trim();
            if (header != null && !header.isBlank() && !header.equalsIgnoreCase(trusted)) {
                log.warn("Ignoring spoofed X-User-Department '{}' (JWT department '{}')",
                        header, trusted);
            }
            return trusted;
        }
        if (header != null && !header.isBlank()) {
            return header;
        }
        if (request != null) {
            String wrapped = request.getHeader("X-User-Department");
            if (wrapped != null && !wrapped.isBlank()) {
                return wrapped.trim();
            }
        }
        return null;
    }
}