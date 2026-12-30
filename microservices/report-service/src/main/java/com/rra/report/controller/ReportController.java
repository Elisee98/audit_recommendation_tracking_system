package com.rra.report.controller;

import java.io.IOException;
import java.util.List;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import com.rra.report.dto.*;
import com.rra.report.security.CurrentUser;
import com.rra.report.security.ReportAccessPolicy;
import com.rra.report.service.ReportService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;
    private final ReportAccessPolicy accessPolicy;

    public ReportController(ReportService reportService, ReportAccessPolicy accessPolicy) {
        this.reportService = reportService;
        this.accessPolicy = accessPolicy;
    }

    @PostMapping("/generate")
    public ResponseEntity<ReportResponse> generate(
            @Valid @RequestBody ReportRequest request,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken,
            @RequestHeader(value = "X-User-Department", required = false) String userDepartment) throws IOException {
        return ResponseEntity.ok(reportService.generate(
                request, userEmail, authToken, userDepartment, accessPolicy.isDepartmentScoped()));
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
     */
    @GetMapping("/stats")
    public ResponseEntity<StatsResponse> stats(
            @RequestParam(required = false) String department,
            @RequestHeader(value = "Authorization", required = false) String authToken,
            @RequestHeader(value = "X-User-Department", required = false) String userDepartment) {
        return ResponseEntity.ok(reportService.stats(
                authToken, userDepartment, accessPolicy.isDepartmentScoped(), department));
    }

    @GetMapping("/trend")
    public ResponseEntity<List<DashboardTrendPoint>> trend(
            @RequestHeader(value = "Authorization", required = false) String authToken,
            @RequestHeader(value = "X-User-Department", required = false) String userDepartment) {
        return ResponseEntity.ok(reportService.trend(
                authToken, userDepartment, accessPolicy.isDepartmentScoped()));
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
            @RequestHeader(value = "X-User-Department", required = false) String userDepartment) throws IOException {
        byte[] content = reportService.exportExcel(department, auditScope, sortBy, sortDir,
                dateFrom, dateTo, userDepartment, accessPolicy.isDepartmentScoped(), authToken);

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
            @RequestHeader(value = "X-User-Department", required = false) String userDepartment) throws IOException {
        byte[] content = reportService.exportPdf(department, auditScope, sortBy, sortDir,
                dateFrom, dateTo, userDepartment, accessPolicy.isDepartmentScoped(), authToken);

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
}