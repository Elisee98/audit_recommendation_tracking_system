package com.rra.evidence.controller;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.rra.common.security.CurrentUser;
import com.rra.evidence.service.SupportingFileService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/supporting-files")
public class SupportingFileController {

    private final SupportingFileService service;

    public SupportingFileController(SupportingFileService service) {
        this.service = service;
    }

    @PostMapping(value = "/recommendation/{recommendationId}/upload-multiple", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadMultiple(
            @PathVariable Long recommendationId,
            @RequestParam("files") MultipartFile[] files,
            @CurrentUser String userEmail,
            @org.springframework.web.bind.annotation.RequestHeader(value = "Authorization", required = false) String authToken) throws IOException {
        return ResponseEntity.ok(service.upload(recommendationId, files, userEmail, authToken));
    }

    /**
     * Read path for files uploaded at recommendation creation.
     * Recommendation review previously only read the evidence table, so these
     * rows were invisible ("No attachments uploaded"). No upload/dispatch flow changes.
     */
    @GetMapping("/recommendation/{recommendationId}")
    public ResponseEntity<List<Map<String, Object>>> listByRecommendation(
            @PathVariable Long recommendationId,
            @CurrentUser String userEmail) {
        List<Map<String, Object>> files = service.listByRecommendation(recommendationId).stream()
                .map(f -> Map.<String, Object>of(
                        "id", f.getId(),
                        "fileName", f.getFileName(),
                        "fileSize", f.getFileSize() == null ? 0L : f.getFileSize(),
                        "uploadedBy", f.getUploadedBy() == null ? "" : f.getUploadedBy(),
                        "uploadedAt", f.getUploadedAt() == null ? "" : f.getUploadedAt().toString(),
                        "source", "supporting-file"))
                .collect(Collectors.toList());
        return ResponseEntity.ok(files);
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<org.springframework.core.io.Resource> download(
            @PathVariable Long id,
            @CurrentUser String userEmail) throws IOException {
        com.rra.evidence.model.SupportingFile f = service.findById(id);
        java.nio.file.Path path = service.getStoredFilePath(f.getStoredName());
        org.springframework.core.io.Resource resource = new org.springframework.core.io.UrlResource(path.toUri());
        return ResponseEntity.ok()
                .contentType(org.springframework.http.MediaType.parseMediaType(
                        f.getContentType() != null ? f.getContentType() : "application/octet-stream"))
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"" + f.getFileName() + "\"")
                .body(resource);
    }
}
