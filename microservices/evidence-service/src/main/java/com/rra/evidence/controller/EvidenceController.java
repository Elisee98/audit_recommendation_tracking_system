package com.rra.evidence.controller;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import com.rra.evidence.dto.EvidenceResponse;
import com.rra.evidence.dto.EvidenceLinkRequest;
import com.rra.common.security.CurrentUser;
import com.rra.evidence.security.EvidenceAccessPolicy;
import com.rra.evidence.service.EvidenceService;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/evidence")
public class EvidenceController {

    private final EvidenceService service;
    private final EvidenceAccessPolicy accessPolicy;

    public EvidenceController(EvidenceService service, EvidenceAccessPolicy accessPolicy) {
        this.service = service;
        this.accessPolicy = accessPolicy;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<EvidenceResponse> upload(
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "recommendationId", required = false) Long recommendationId,
            @RequestParam(value = "description", required = false) String description,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken,
            @RequestHeader(value = "X-User-Department", required = false) String userDepartment,
            @RequestHeader(value = "X-User-Role", required = false) String userRole) throws IOException {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.upload(file, recommendationId, description, userEmail, authToken, userDepartment, userRole));
    }

    @PostMapping(value = "/standalone", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<EvidenceResponse> uploadStandalone(
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "submitterDepartment", required = false) String department,
            @RequestParam(value = "comment", required = false) String comment,
            @RequestParam(value = "implementationActivities", required = false) String activities,
            @RequestParam(value = "personCarriedOut", required = false) String person,
            @RequestParam(value = "description", required = false) String description,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) throws IOException {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.uploadStandalone(file, department, comment, activities, person, description, userEmail, authToken));
    }

    /**
     * Department users: submit evidence before any recommendation exists.
     *
     * Contract parity with the monolith:
     * {@code POST /api/evidence/department/upload} binds the same multipart
     * fields, derives the submitting department from the authenticated user's
     * verified JWT claim (never from the request body), and uses {@code track}
     * (IA / QMS) to select the notified audit team.
     */
    @PostMapping(value = "/department/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<EvidenceResponse> uploadDepartmentEvidence(
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "implementationActivities", required = false) String activities,
            @RequestParam(value = "personCarriedOut", required = false) String person,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "comment", required = false) String comment,
            @RequestParam(value = "track", required = false) String track,
            @CurrentUser String userEmail,
            @RequestHeader(value = "X-User-Department", required = false) String userDepartment,
            @RequestHeader(value = "Authorization", required = false) String authToken) throws IOException {
        return ResponseEntity.ok(service.uploadDepartmentEvidence(file, activities, person,
                description, comment, track, userEmail, userDepartment, authToken));
    }

    @PutMapping(value = "/standalone/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<EvidenceResponse> updateStandalone(
            @PathVariable Long id,
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "implementationActivities", required = false) String activities,
            @RequestParam(value = "personCarriedOut", required = false) String person,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "comment", required = false) String comment,
            @CurrentUser String userEmail) throws IOException {
        return ResponseEntity.ok(service.updateStandalone(id, file, activities, person, description, comment, userEmail));
    }

    @GetMapping("/{recommendationId}")
    public ResponseEntity<List<EvidenceResponse>> findByRecommendation(@PathVariable Long recommendationId,
                                                                        @CurrentUser String userEmail) {
        return ResponseEntity.ok(service.findByRecommendation(recommendationId, userEmail));
    }

    @GetMapping("/id/{id}")
    public ResponseEntity<EvidenceResponse> findById(@PathVariable Long id,
                                                     @CurrentUser String userEmail,
                                                     @RequestHeader(value = "X-User-Department", required = false) String userDepartment) {
        EvidenceResponse evidence = service.findById(id);
        accessPolicy.requireCanView(userEmail, evidence.getUploadedBy(),
                userDepartment, evidence.getSubmitterDepartment());
        return ResponseEntity.ok(evidence);
    }

    @GetMapping("/recommendation/{recommendationId}")
    public ResponseEntity<List<EvidenceResponse>> findByRecommendationAlias(@PathVariable Long recommendationId,
                                                                             @CurrentUser String userEmail) {
        return ResponseEntity.ok(service.findByRecommendation(recommendationId, userEmail));
    }

    @GetMapping("/standalone")
    public ResponseEntity<List<EvidenceResponse>> findStandalone() {
        accessPolicy.requirePrivilegedEvidenceAccess();
        return ResponseEntity.ok(service.findStandalone());
    }

    /**
     * Department user's own pre-recommendation submissions — the monolith
     * contract path ({@code GET /api/evidence/standalone/my}).
     * {@code /my} is kept as a legacy alias.
     */
    @GetMapping({"/standalone/my", "/my"})
    public ResponseEntity<List<EvidenceResponse>> findMine(@CurrentUser String userEmail) {
        return ResponseEntity.ok(service.findStandaloneForUser(userEmail));
    }

    @GetMapping("/standalone/my-all")
    public ResponseEntity<List<EvidenceResponse>> findMyDepartmentEvidenceAll(@CurrentUser String userEmail) {
        return ResponseEntity.ok(service.findByUser(userEmail));
    }

    @GetMapping("/standalone/{id}")
    public ResponseEntity<EvidenceResponse> findStandaloneById(@PathVariable Long id, @CurrentUser String userEmail) {
        if (!service.canView(id, userEmail)) return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        return ResponseEntity.ok(service.findById(id));
    }

    @GetMapping("/standalone/pending")
    public ResponseEntity<List<EvidenceResponse>> findPendingStandalone(
            @RequestParam(value = "department", required = false) String department,
            @CurrentUser String userEmail) {
        accessPolicy.requireAuditTrack();
        return ResponseEntity.ok(department == null || department.isBlank()
                ? service.findPendingForAuditor()
                : service.findPendingForAuditor(department));
    }

    @GetMapping("/standalone/all")
    public ResponseEntity<List<EvidenceResponse>> findAllStandalone(
            @RequestParam(value = "department", required = false) String department,
            @CurrentUser String userEmail) {
        accessPolicy.requireAuditTrack();
        return ResponseEntity.ok(department == null || department.isBlank()
                ? service.findAllForAuditor()
                : service.findAllForAuditor(department));
    }

    @PostMapping(value = "/{recommendationId}/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
   public ResponseEntity<EvidenceResponse> uploadRecommendationEvidence(
   @PathVariable Long recommendationId,
   @RequestParam("file") MultipartFile file,
   @RequestParam(value = "description", required = false) String description,
   @CurrentUser String userEmail,
   @RequestHeader(value = "Authorization", required = false) String authToken,
   @RequestHeader(value = "X-User-Department", required = false) String userDepartment,
   @RequestHeader(value = "X-User-Role", required = false) String userRole) throws IOException {
   return upload(file, recommendationId, description, userEmail, authToken, userDepartment, userRole);
   }

   /**
    * Multi-file evidence upload for one recommendation. Lets the focal person
    * attach several files in a single submission. Each file is persisted via the
    * same scan/store/notify path as {@link #upload}; oversized/empty files are
    * reported under {@code rejected} instead of failing the whole request.
    * Returns {@code { uploaded: [...], rejected: [...] }}.
    */
   @PostMapping(value = "/{recommendationId}/upload-multiple", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
   public ResponseEntity<Map<String, Object>> uploadRecommendationEvidenceMultiple(
   @PathVariable Long recommendationId,
   @RequestParam("files") MultipartFile[] files,
   @RequestParam(value = "description", required = false) String description,
   @CurrentUser String userEmail,
   @RequestHeader(value = "Authorization", required = false) String authToken,
   @RequestHeader(value = "X-User-Department", required = false) String userDepartment,
   @RequestHeader(value = "X-User-Role", required = false) String userRole) throws IOException {
   return ResponseEntity.status(HttpStatus.CREATED)
   .body(service.uploadMultiple(files, recommendationId, description, userEmail, authToken, userDepartment, userRole));
   }

    @GetMapping
    public ResponseEntity<List<EvidenceResponse>> findAll() {
        accessPolicy.requirePrivilegedEvidenceAccess();
        return ResponseEntity.ok(service.findAll());
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<Resource> download(@PathVariable Long id,
                                             @CurrentUser String userEmail,
                                             @RequestHeader(value = "X-User-Department", required = false) String userDepartment) {
        EvidenceResponse ev = service.findById(id);
        accessPolicy.requireCanView(userEmail, ev.getUploadedBy(),
                userDepartment, ev.getSubmitterDepartment());
        if (ev.getFileName() == null) {
            return ResponseEntity.notFound().build();
        }
        Path filePath = service.getStoredFilePath(id);

        try {
            Resource resource = new UrlResource(filePath.toUri());
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(ev.getFileType() != null ? ev.getFileType() : "application/octet-stream"))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + ev.getFileName() + "\"")
                    .body(resource);
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> softDelete(@PathVariable Long id, @CurrentUser String userEmail) {
        service.delete(id, userEmail);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/recommendation/{recommendationId}/link")
    public ResponseEntity<Void> linkEvidence(
            @PathVariable Long recommendationId,
            @RequestBody EvidenceLinkRequest request,
            @CurrentUser String userEmail) {
        accessPolicy.requireAuditTrack();
        service.linkToRecommendation(recommendationId, request.evidenceIds(), userEmail);
        return ResponseEntity.noContent().build();
    }
}
