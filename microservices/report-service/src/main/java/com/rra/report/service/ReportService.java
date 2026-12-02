package com.rra.report.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.rra.report.client.AuditClient;
import com.rra.report.dto.AuditRecommendationProjection;
import com.rra.report.dto.ReportRequest;
import com.rra.report.dto.ReportResponse;
import com.rra.report.dto.StatsResponse;
import com.rra.report.dto.DashboardTrendPoint;
import com.rra.report.model.GeneratedReport;
import com.rra.report.repository.ReportRepository;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {

    private static final Logger log = LoggerFactory.getLogger(ReportService.class);

    private final ReportRepository reportRepository;
    private final AuditClient auditClient;
    private final ReportExporter exporter;
    private final ReportExportEnricher exportEnricher;

    @Value("${report.storage.path:./uploads/reports}")
    private String storagePath;

    public ReportService(ReportRepository reportRepository, AuditClient auditClient, ReportExporter exporter,
                         ReportExportEnricher exportEnricher) {
        this.reportRepository = reportRepository;
        this.auditClient = auditClient;
        this.exporter = exporter;
        this.exportEnricher = exportEnricher;
    }

    @PostConstruct
    public void init() {
        try {
            Files.createDirectories(Paths.get(storagePath).toAbsolutePath().normalize());
        } catch (IOException e) {
            log.error("Could not create report storage directory: {}", e.getMessage());
        }
    }

    @Transactional
    public ReportResponse generate(ReportRequest request, String userEmail, String authToken) throws IOException {
        return generate(request, userEmail, authToken, null, false);
    }

    @Transactional
    public ReportResponse generate(ReportRequest request, String userEmail, String authToken,
                                   String userDepartment, boolean departmentScoped) throws IOException {
        String format = request.getFormat().toUpperCase();
        String extension;
        switch (format) {
            case "CSV":
                extension = "csv";
                break;
            case "PDF":
                extension = "pdf";
                break;
            case "XLSX":
            default:
                format = "XLSX";
                extension = "xlsx";
                break;
        }

        List<AuditRecommendationProjection> data = scopeByDepartment(
                auditClient.fetchByDepartment(request.getFilterValue(), authToken),
                userDepartment, departmentScoped);

        if (!"PDF".equals(format)) {
            exportEnricher.enrich(data, authToken);
        }
        byte[] content = switch (format) {
            case "CSV" -> exporter.toCsv(data);
            case "PDF" -> exporter.toPdf(data);
            default -> exporter.toXlsx(data);
        };

        String fileName = request.getReportName().trim()
                .replaceAll("[^a-zA-Z0-9._\\- ]", "_")
                .replace(' ', '_') + "_" + LocalDate.now() + "." + extension;
        String storedName = System.currentTimeMillis() + "_" + fileName;

        Path dir = Paths.get(storagePath).toAbsolutePath().normalize();
        Files.createDirectories(dir);
        Files.write(dir.resolve(storedName), content);

        GeneratedReport saved = new GeneratedReport();
        saved.setReportName(request.getReportName().trim());
        saved.setReportType(request.getReportType().trim().toUpperCase());
        saved.setFormat(format);
        saved.setFilterValue(request.getFilterValue());
        saved.setGeneratedBy(userEmail);
        saved.setFileName(fileName);
        saved.setStoredName(storedName);
        saved.setFileSize((long) content.length);
        reportRepository.save(saved);

        return toResponse(saved);
    }

    public List<ReportResponse> listForCurrentUser(String userEmail) {
        return reportRepository.findByGeneratedByOrderByGeneratedAtDesc(userEmail)
                .stream().map(this::toResponse).toList();
    }

    public List<ReportResponse> listAll() {
        return reportRepository.findAll().stream()
                .sorted((a, b) -> b.getGeneratedAt().compareTo(a.getGeneratedAt()))
                .map(this::toResponse).toList();
    }

    public ReportResponse findById(Long id) {
        GeneratedReport report = reportRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Report not found: " + id));
        return toResponse(report);
    }

    public ResponseEntity<byte[]> download(Long id) {
        GeneratedReport report = reportRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Report not found: " + id));
        try {
            Path file = Paths.get(storagePath).toAbsolutePath().normalize().resolve(report.getStoredName());
            byte[] content = Files.readAllBytes(file);
            String mediaType = switch (report.getFormat()) {
                case "CSV" -> "text/csv";
                case "PDF" -> "application/pdf";
                default -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            };
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(mediaType))
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"" + report.getFileName() + "\"")
                    .body(content);
        } catch (IOException e) {
            throw new IllegalArgumentException("Report file not found: " + report.getFileName());
        }
    }

    @Transactional
    public void softDelete(Long id) {
        GeneratedReport report = reportRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Report not found: " + id));
        report.setIsDeleted(true);
        reportRepository.save(report);
    }

    public StatsResponse stats(String authToken) {
        return stats(authToken, null, false);
    }

    public StatsResponse stats(String authToken, String userDepartment, boolean departmentScoped) {
        return stats(authToken, userDepartment, departmentScoped, null);
        }

        /**
         * Dashboard KPIs, optionally filtered to one department. Mirrors the monolith
         * {@code DashboardService#getDashboardStats(department, userEmail)}: a
         * department-scoped user is always pinned to their own department, whatever
         * the request asked for; privileged roles honour the requested department.
         */
        public StatsResponse stats(String authToken, String userDepartment, boolean departmentScoped,
                                   String requestedDepartment) {
        String effectiveDepartment = departmentScoped && userDepartment != null && !userDepartment.isBlank()
                ? userDepartment
                : requestedDepartment;
        return buildStats(filterByDepartment(
                scopeByDepartment(auditClient.fetchAll(authToken), userDepartment, departmentScoped),
                effectiveDepartment));
        }

        private List<AuditRecommendationProjection> filterByDepartment(List<AuditRecommendationProjection> source,
                                                                       String department) {
        if (department == null || department.isBlank()) {
            return source;
        }
        String target = department.trim();
        return source.stream()
                .filter(r -> target.equalsIgnoreCase(orEmpty(r.getResponsibleDepartment()).trim()))
                .toList();
        }

        public List<DashboardTrendPoint> trend(String authToken) {
            return trend(authToken, null, false);
        }

        public List<DashboardTrendPoint> trend(String authToken, String userDepartment, boolean departmentScoped) {
        Map<YearMonth, List<AuditRecommendationProjection>> byMonth =
                scopeByDepartment(auditClient.fetchAll(authToken), userDepartment, departmentScoped).stream()
            .filter(item -> item.getCreatedAt() != null)
            .collect(java.util.stream.Collectors.groupingBy(
                item -> YearMonth.from(item.getCreatedAt()), java.util.TreeMap::new,
                java.util.stream.Collectors.toList()));
        LocalDate today = LocalDate.now();
        return byMonth.entrySet().stream().map(entry -> {
            List<AuditRecommendationProjection> records = entry.getValue();
            long completed = records.stream().filter(this::isFullyImplemented).count();
            long pending = records.stream().filter(r -> "PENDING".equalsIgnoreCase(r.getImplementationStatus())).count();
            long inProgress = records.stream().filter(this::isInProgress).count();
            long overdue = records.stream().filter(r -> r.getDeadline() != null
                && r.getDeadline().isBefore(today) && !isFullyImplemented(r)).count();
            double closureRate = records.isEmpty() ? 0.0 : Math.round(completed * 1000.0 / records.size()) / 10.0;
            return new DashboardTrendPoint(entry.getKey().toString(), records.size(), pending,
                inProgress, completed, overdue, closureRate);
        }).toList();
        }

        private StatsResponse buildStats(List<AuditRecommendationProjection> all) {
        StatsResponse stats = new StatsResponse();
        stats.setTotal(all.size());

        Map<String, Long> byDepartment = new LinkedHashMap<>();
        Map<String, Long> byWorkflow = new LinkedHashMap<>();
        LocalDate today = LocalDate.now();

        for (AuditRecommendationProjection r : all) {
            String dep = (r.getResponsibleDepartment() == null || r.getResponsibleDepartment().isBlank())
                    ? "Unassigned" : r.getResponsibleDepartment();
            byDepartment.merge(dep, 1L, Long::sum);

            String wf = (r.getWorkflowStatus() == null || r.getWorkflowStatus().isBlank())
                    ? "PENDING" : r.getWorkflowStatus();
            byWorkflow.merge(wf, 1L, Long::sum);

            if (isFullyImplemented(r)) {
                stats.setFullyImplemented(stats.getFullyImplemented() + 1);
                stats.setCompleted(stats.getCompleted() + 1);
            } else if (isNotImplemented(r)) {
                stats.setNotImplemented(stats.getNotImplemented() + 1);
                stats.setPending(stats.getPending() + 1);
            } else if (isInProgress(r)) {
                stats.setInProgress(stats.getInProgress() + 1);
                stats.setPending(stats.getPending() + 1);
            } else {
                stats.setOpen(stats.getOpen() + 1);
                stats.setPending(stats.getPending() + 1);
            }

            if (r.getDeadline() != null && r.getDeadline().isBefore(today) && !isFullyImplemented(r)) {
                stats.setOverdue(stats.getOverdue() + 1);
            }
            if (r.getUploadedAt() != null) stats.setUploaded(stats.getUploaded() + 1);
            if (isSubmitted(r)) stats.setSubmitted(stats.getSubmitted() + 1);
            if ("VALIDATED_BY_DIRECTOR".equals(r.getWorkflowStatus())) {
                stats.setValidated(stats.getValidated() + 1);
            }
        }

        stats.setByDepartment(byDepartment);
        stats.setByWorkflowStatus(byWorkflow);
        return stats;
    }

    public byte[] exportExcel(String department, String authToken) throws IOException {
        return exportExcel(department, null, null, null, null, null, null, false, authToken);
    }

    public byte[] exportPdf(String department, String authToken) throws IOException {
        return exportPdf(department, null, null, null, null, null, null, false, authToken);
    }

    public byte[] exportExcel(String department, String scope, String sortBy, String sortDir,
                              LocalDate dateFrom, LocalDate dateTo, String authToken) throws IOException {
        return exportExcel(department, scope, sortBy, sortDir, dateFrom, dateTo, null, false, authToken);
    }

    public byte[] exportPdf(String department, String scope, String sortBy, String sortDir,
                            LocalDate dateFrom, LocalDate dateTo, String authToken) throws IOException {
        return exportPdf(department, scope, sortBy, sortDir, dateFrom, dateTo, null, false, authToken);
    }

    public byte[] exportExcel(String department, String scope, String sortBy, String sortDir,
                              LocalDate dateFrom, LocalDate dateTo, String userDepartment,
                              boolean departmentScoped, String authToken) throws IOException {
        List<AuditRecommendationProjection> data = scopeByDepartment(
                auditClient.fetchByDepartment(department, authToken), userDepartment, departmentScoped);
        List<AuditRecommendationProjection> filtered =
                filterForExport(data, scope, sortBy, sortDir, dateFrom, dateTo);
        exportEnricher.enrich(filtered, authToken);
        return exporter.toXlsx(filtered,
                department == null || department.isBlank() ? "All departments" : department);
    }

    public byte[] exportPdf(String department, String scope, String sortBy, String sortDir,
                            LocalDate dateFrom, LocalDate dateTo, String userDepartment,
                            boolean departmentScoped, String authToken) throws IOException {
        List<AuditRecommendationProjection> data = scopeByDepartment(
                auditClient.fetchByDepartment(department, authToken), userDepartment, departmentScoped);
        return exporter.toPdf(filterForExport(data, scope, sortBy, sortDir, dateFrom, dateTo));
    }

    private List<AuditRecommendationProjection> scopeByDepartment(List<AuditRecommendationProjection> source,
                                                                  String userDepartment, boolean departmentScoped) {
        if (!departmentScoped) {
            return source;
        }
        if (userDepartment == null || userDepartment.isBlank()) return List.of();
        return source.stream()
                .filter(r -> userDepartment.trim()
                        .equalsIgnoreCase(orEmpty(r.getResponsibleDepartment()).trim()))
                .toList();
    }

    private List<AuditRecommendationProjection> filterForExport(List<AuditRecommendationProjection> source,
                                                                String scope, String sortBy, String sortDir,
                                                                LocalDate dateFrom, LocalDate dateTo) {
        return source.stream()
                .filter(r -> matchesScope(r, scope))
                .filter(r -> matchesDate(r, dateFrom, dateTo))
                .sorted(exportComparator(sortBy, sortDir))
                .toList();
    }

    private boolean matchesScope(AuditRecommendationProjection r, String scope) {
        if (scope == null || scope.isBlank() || "ALL".equalsIgnoreCase(scope)) return true;
        String type = r.getRecommendationType() == null ? "" : r.getRecommendationType().toUpperCase();
        return "INTERNAL".equalsIgnoreCase(scope) ? type.equals("IA") || type.equals("QMS_IA")
                : "EXTERNAL".equalsIgnoreCase(scope) ? type.equals("EA") || type.equals("QMS_EA")
                : type.equalsIgnoreCase(scope);
    }

    private boolean matchesDate(AuditRecommendationProjection r, LocalDate from, LocalDate to) {
        LocalDate date = r.getCreatedAt() != null ? r.getCreatedAt().toLocalDate()
                : r.getUploadedAt() != null ? r.getUploadedAt().toLocalDate() : null;
        if (from == null && to == null) return true;
        return date != null && (from == null || !date.isBefore(from)) && (to == null || !date.isAfter(to));
    }

    private Comparator<AuditRecommendationProjection> exportComparator(String sortBy, String sortDir) {
        Comparator<AuditRecommendationProjection> comparator = switch (sortBy == null ? "CREATED" : sortBy.toUpperCase()) {
            case "DEADLINE" -> Comparator.comparing(AuditRecommendationProjection::getDeadline,
                    Comparator.nullsLast(Comparator.naturalOrder()));
            case "DEPARTMENT" -> Comparator.comparing(r -> orEmpty(r.getResponsibleDepartment()), String.CASE_INSENSITIVE_ORDER);
            case "STATUS" -> Comparator.comparing(r -> orEmpty(r.getImplementationStatus()), String.CASE_INSENSITIVE_ORDER);
            default -> Comparator.comparing(r -> r.getCreatedAt() != null ? r.getCreatedAt() : LocalDateTime.MIN);
        };
        return "ASC".equalsIgnoreCase(sortDir) ? comparator : comparator.reversed();
    }

    private boolean isSubmitted(AuditRecommendationProjection r) {
        return r.getWorkflowStatus() != null && Set.of("SUBMITTED_FOR_VALIDATION", "RETURNED_BY_AUDITOR",
                "PROPOSED_TO_DIRECTOR", "RETURNED_TO_AUDITOR", "AUDITOR_VALIDATED", "VALIDATED_BY_DIRECTOR").contains(r.getWorkflowStatus());
    }

    private boolean isFullyImplemented(AuditRecommendationProjection r) {
        String v = orEmpty(r.getImplementationStatus()) + " " + orEmpty(r.getWorkflowStatus());
        return v.contains("FULLY_IMPLEMENTED") || v.contains("VALIDATED");
    }

    private boolean isNotImplemented(AuditRecommendationProjection r) {
        String v = orEmpty(r.getImplementationStatus()) + " " + orEmpty(r.getWorkflowStatus());
        return v.contains("NOT_IMPLEMENTED");
    }

    private boolean isInProgress(AuditRecommendationProjection r) {
        String v = orEmpty(r.getImplementationStatus()) + " " + orEmpty(r.getWorkflowStatus());
        return v.contains("IN_PROGRESS") || v.contains("PARTIALLY_IMPLEMENTED");
    }

    private String orEmpty(String v) {
        return v == null ? "" : v;
    }

    private ReportResponse toResponse(GeneratedReport r) {
        ReportResponse resp = new ReportResponse();
        resp.setId(r.getId());
        resp.setReportName(r.getReportName());
        resp.setReportType(r.getReportType());
        resp.setFormat(r.getFormat());
        resp.setFilterValue(r.getFilterValue());
        resp.setGeneratedBy(r.getGeneratedBy());
        resp.setFileName(r.getFileName());
        resp.setFileSize(r.getFileSize());
        resp.setGeneratedAt(r.getGeneratedAt() != null ? r.getGeneratedAt().toString() : null);
        return resp;
    }
}
