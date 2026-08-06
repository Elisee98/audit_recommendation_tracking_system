package auca.ac.rw.audit.controller;

import auca.ac.rw.audit.service.ReportExportService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import org.springframework.format.annotation.DateTimeFormat;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
@Slf4j
public class ReportExportController {
    private final ReportExportService reportExportService;

    @GetMapping("/export/excel")
    public ResponseEntity<byte[]> exportToExcel(
            @RequestParam(required = false) String department,
            @RequestParam(required = false, defaultValue = "ALL") String auditScope,
            @RequestParam(required = false, defaultValue = "CREATED") String sortBy,
            @RequestParam(required = false, defaultValue = "DESC") String sortDir,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            byte[] excelData = reportExportService.exportToExcel(
                    department, userEmail, auditScope, sortBy, sortDir, dateFrom, dateTo);

            String scopePart = auditScope != null ? auditScope.toLowerCase() : "all";
            String dr = dateRangeFilenamePart(dateFrom, dateTo);
            String filename = String.format("RRA_ARTS_%s_%s_%s_%s%s.xlsx",
                    department != null ? department.replaceAll("[^a-zA-Z0-9]", "_") : "all",
                    scopePart,
                    sortBy != null ? sortBy.toLowerCase() : "created",
                    LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")),
                    dr);
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
            headers.setContentDispositionFormData("attachment", filename);
            headers.setContentLength(excelData.length);
            
            return ResponseEntity.ok()
                    .headers(headers)
                    .body(excelData);
        } catch (Exception e) {
            log.error("Error exporting Excel: {}", e.getMessage(), e);
            String msg = e.getMessage() != null ? e.getMessage() : "Excel export failed";
            return ResponseEntity.status(500)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(("{\"message\":\"" + msg.replace("\"", "'") + "\"}").getBytes());
        }
    }

    @GetMapping("/export/pdf")
    public ResponseEntity<byte[]> exportToPDF(
            @RequestParam(required = false) String department,
            @RequestParam(required = false, defaultValue = "ALL") String auditScope,
            @RequestParam(required = false, defaultValue = "CREATED") String sortBy,
            @RequestParam(required = false, defaultValue = "DESC") String sortDir,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            byte[] pdfData = reportExportService.exportToPDF(
                    department, userEmail, auditScope, sortBy, sortDir, dateFrom, dateTo);

            String scopePart = auditScope != null ? auditScope.toLowerCase() : "all";
            String dr = dateRangeFilenamePart(dateFrom, dateTo);
            String filename = String.format("RRA_ARTS_%s_%s_%s_%s%s.pdf",
                    department != null ? department.replaceAll("[^a-zA-Z0-9]", "_") : "all",
                    scopePart,
                    sortBy != null ? sortBy.toLowerCase() : "created",
                    LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")),
                    dr);
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDispositionFormData("attachment", filename);
            headers.setContentLength(pdfData.length);
            headers.setCacheControl("must-revalidate, post-check=0, pre-check=0");
            
            return ResponseEntity.ok()
                    .headers(headers)
                    .body(pdfData);
        } catch (Exception e) {
            log.error("Error exporting PDF: {}", e.getMessage(), e);
            return ResponseEntity.status(500).build();
        }
    }

    @GetMapping("/export/progress-summary/excel")
    public ResponseEntity<byte[]> exportProgressSummaryToExcel(
            @RequestParam(required = false) String department,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            byte[] excelData = reportExportService.exportProgressSummaryToExcel(department, userEmail);

            String filename = String.format("RRA_ARTS_ProgressSummary_%s_%s.xlsx",
                    department != null ? department.replaceAll("[^a-zA-Z0-9]", "_") : "all",
                    LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")));

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
            headers.setContentDispositionFormData("attachment", filename);
            headers.setContentLength(excelData.length);

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(excelData);
        } catch (Exception e) {
            log.error("Error exporting progress summary Excel: {}", e.getMessage(), e);
            String msg = e.getMessage() != null ? e.getMessage() : "Progress summary export failed";
            return ResponseEntity.status(500)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(("{\"message\":\"" + msg.replace("\"", "'") + "\"}").getBytes());
        }
    }

    @GetMapping("/export/progress-summary/pdf")
    public ResponseEntity<byte[]> exportProgressSummaryToPDF(
            @RequestParam(required = false) String department,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            byte[] pdfData = reportExportService.exportProgressSummaryToPDF(department, userEmail);

            String filename = String.format("RRA_ARTS_ProgressSummary_%s_%s.pdf",
                    department != null ? department.replaceAll("[^a-zA-Z0-9]", "_") : "all",
                    LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")));

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDispositionFormData("attachment", filename);
            headers.setContentLength(pdfData.length);
            headers.setCacheControl("must-revalidate, post-check=0, pre-check=0");

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(pdfData);
        } catch (Exception e) {
            log.error("Error exporting progress summary PDF: {}", e.getMessage(), e);
            return ResponseEntity.status(500).build();
        }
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

