package rra.gov.rw.audit.controller;

import rra.gov.rw.audit.dto.BulkEvidenceUploadResponse;
import rra.gov.rw.audit.service.SupportingFileService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import rra.gov.rw.audit.security.CurrentUser;

import java.util.Map;

/**
 * REST endpoints for attaching MULTIPLE supporting files to a recommendation.
 * Kept in its own controller so no existing controller is modified.
 */
@RestController
@RequestMapping("/api/supporting-files")
@RequiredArgsConstructor
public class SupportingFileController {

    private final SupportingFileService supportingFileService;

    /**
     * Uploads several supporting files for one recommendation in a single multipart request.
     * Files arrive under the "files" request parameter (array of MultipartFile); an optional
     * shared "description" is accepted too. Every file is malware-scanned on the server and
     * no extension or MIME-type restriction is applied.
     */
    @PostMapping(value = "/recommendation/{recommendationId}/upload-multiple",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadMultiple(
            @PathVariable Long recommendationId,
            @RequestParam("files") MultipartFile[] files,
            @RequestParam(value = "description", required = false) String description,
            @CurrentUser String userEmail) {
        try {
            BulkEvidenceUploadResponse response =
                    supportingFileService.uploadMultiple(recommendationId, files, description, userEmail);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("message", e.getMessage() != null ? e.getMessage() : "Failed to upload supporting files"));
        }
    }
}
