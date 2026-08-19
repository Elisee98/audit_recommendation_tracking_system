package rra.gov.rw.audit.controller;

import rra.gov.rw.audit.dto.EvidenceRequest;
import rra.gov.rw.audit.dto.EvidenceResponse;
import rra.gov.rw.audit.security.CurrentUser;
import rra.gov.rw.audit.dto.StandaloneDepartmentEvidenceForm;
import rra.gov.rw.audit.service.EvidenceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/evidence")
@RequiredArgsConstructor
public class EvidenceController {
    private final EvidenceService evidenceService;

    /** Department users: submit evidence before any recommendation exists. */
    @PostMapping("/department/upload")
    public ResponseEntity<EvidenceResponse> uploadStandaloneDepartmentEvidence(
            @RequestParam(value = "file", required = false) MultipartFile file,
            @ModelAttribute StandaloneDepartmentEvidenceForm form,
            @CurrentUser String userEmail) {
        EvidenceResponse response = evidenceService.uploadStandaloneDepartmentEvidence(file, form, userEmail);
        return ResponseEntity.ok(response);
    }

    /** Department users: update their own submission (pending = full edit; linked = description/comment only). */
    @PutMapping(value = "/standalone/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<EvidenceResponse> updateStandaloneDepartmentEvidence(
            @PathVariable Long id,
            @RequestParam(value = "file", required = false) MultipartFile file,
            @ModelAttribute StandaloneDepartmentEvidenceForm form,
            @CurrentUser String userEmail) {
        EvidenceResponse response = evidenceService.updateStandaloneDepartmentEvidence(id, file, form, userEmail);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/standalone/my")
    public ResponseEntity<List<EvidenceResponse>> listMyStandaloneEvidence(
            @CurrentUser String userEmail) {
        return ResponseEntity.ok(evidenceService.listStandaloneForDepartmentUser(userEmail));
    }

    /** Department: all evidence they submitted (pending + linked to a recommendation). */
    @GetMapping("/standalone/my-all")
    public ResponseEntity<List<EvidenceResponse>> listAllMyDepartmentEvidence(
            @CurrentUser String userEmail) {
        return ResponseEntity.ok(evidenceService.listAllStandaloneSubmissionsForDepartmentUser(userEmail));
    }

    /** Single standalone row — department (own dept) or auditors/management. */
    @GetMapping("/standalone/{id}")
    public ResponseEntity<EvidenceResponse> getStandaloneEvidenceById(
            @PathVariable Long id,
            @CurrentUser String userEmail) {
        return ResponseEntity.ok(evidenceService.getStandaloneEvidenceById(id, userEmail));
    }

    /** Auditors: pending standalone evidence uploads (optional department filter). */
    @GetMapping("/standalone/pending")
    public ResponseEntity<List<EvidenceResponse>> listPendingStandaloneEvidence(
            @RequestParam(value = "department", required = false) String department,
            @CurrentUser String userEmail) {
        return ResponseEntity.ok(evidenceService.listStandalonePendingForAuditors(userEmail, department));
    }

    /** Auditors: all department evidence (pending + linked), optional department filter. */
    @GetMapping("/standalone/all")
    public ResponseEntity<List<EvidenceResponse>> listAllDepartmentEvidenceForAuditors(
            @RequestParam(value = "department", required = false) String department,
            @CurrentUser String userEmail) {
        return ResponseEntity.ok(evidenceService.listAllDepartmentEvidenceForAuditors(userEmail, department));
    }
    
    @PostMapping("/{recommendationId}/upload")
    public ResponseEntity<EvidenceResponse> uploadEvidence(
            @PathVariable Long recommendationId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "description", required = false) String description,
            @CurrentUser String userEmail) {

        log.debug("Evidence upload request: recId={}, fileName={}, fileSize={}, user={}",
                recommendationId,
                file != null ? file.getOriginalFilename() : "null",
                file != null ? file.getSize() : 0,
                userEmail);

        EvidenceRequest request = new EvidenceRequest();
        request.setAuditRecommendationId(recommendationId);
        request.setDescription(description);

        EvidenceResponse response = evidenceService.uploadEvidence(recommendationId, file, request, userEmail);
        log.info("Evidence uploaded: id={}, recId={}", response.getId(), recommendationId);
        return ResponseEntity.ok(response);
    }
    
    @GetMapping("/{recommendationId}")
    public ResponseEntity<List<EvidenceResponse>> getEvidenceByRecommendationId(
            @PathVariable Long recommendationId,
            @CurrentUser String userEmail) {
        List<EvidenceResponse> evidenceList = evidenceService.getEvidenceByRecommendationId(recommendationId, userEmail);
        return ResponseEntity.ok(evidenceList);
    }
    
    @GetMapping("/{evidenceId}/download")
    public ResponseEntity<Resource> downloadEvidence(
            @PathVariable Long evidenceId,
            @CurrentUser String userEmail) {
        evidenceService.validateUserCanViewEvidence(evidenceId, userEmail);
        Resource resource = evidenceService.loadEvidenceFile(evidenceId);
        String contentType = evidenceService.getEvidenceContentType(evidenceId);
        String fileName = evidenceService.getEvidenceFileName(evidenceId);

        // "inline" lets the browser open PDFs/images directly; other types will be downloaded
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + fileName + "\"")
                .header(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, HttpHeaders.CONTENT_DISPOSITION)
                .body(resource);
    }

    @DeleteMapping("/{evidenceId}")
    public ResponseEntity<Void> deleteEvidence(
            @PathVariable Long evidenceId,
            @CurrentUser String userEmail) {
        evidenceService.deleteEvidence(evidenceId, userEmail);
        return ResponseEntity.noContent().build();
    }
}

