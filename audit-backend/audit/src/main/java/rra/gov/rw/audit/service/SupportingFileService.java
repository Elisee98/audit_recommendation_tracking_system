package rra.gov.rw.audit.service;

import rra.gov.rw.audit.dto.BulkEvidenceUploadResponse;
import rra.gov.rw.audit.dto.EvidenceResponse;
import rra.gov.rw.audit.exception.BusinessRuleException;
import rra.gov.rw.audit.exception.ResourceNotFoundException;
import rra.gov.rw.audit.model.AuditRecommendation;
import rra.gov.rw.audit.model.Evidence;
import rra.gov.rw.audit.model.User;
import rra.gov.rw.audit.repository.AuditRecommendationRepository;
import rra.gov.rw.audit.repository.EvidenceRepository;
import rra.gov.rw.audit.repository.UserRepository;
import rra.gov.rw.audit.util.PermissionUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Standalone service for uploading MULTIPLE supporting files against a recommendation
 * in a single multipart request. Intentionally isolated from {@link EvidenceService}:
 * it only reads existing entities/repositories and never modifies their behaviour.
 *
 * <p>Each file is passed through {@link FileSecurityScanService} (a content-based malware
 * scan with no extension or MIME-type restriction), stored under a unique name on disk and
 * recorded as its own {@link Evidence} row whose {@code audit_recommendation_id} links the
 * file metadata cleanly to the Finding/Recommendation. Files that fail the scan or cannot
 * be stored are reported individually via {@link BulkEvidenceUploadResponse}.</p>
 */
@Service
@RequiredArgsConstructor
public class SupportingFileService {

    private static final String UPLOAD_DIR = "uploads/evidence/";

    private final EvidenceRepository evidenceRepository;
    private final AuditRecommendationRepository auditRecommendationRepository;
    private final UserRepository userRepository;
    private final FileSecurityScanService fileSecurityScanService;

    @Transactional
    public BulkEvidenceUploadResponse uploadMultiple(
            Long recommendationId, MultipartFile[] files, String description, String userEmail) {
        if (files == null || files.length == 0) {
            throw new BusinessRuleException("At least one supporting file is required");
        }

        AuditRecommendation recommendation = auditRecommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found"));

        User user = null;
        if (userEmail != null && !userEmail.trim().isEmpty()) {
            user = userRepository.findByEmail(userEmail).orElse(null);
        }
        if (user != null && !PermissionUtil.canUploadEvidence(user, recommendation)) {
            throw new BusinessRuleException("You do not have permission to upload supporting files for this recommendation");
        }

        List<EvidenceResponse> uploaded = new ArrayList<>();
        List<String> rejected = new ArrayList<>();

        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) {
                rejected.add("(empty file) — a supporting file must not be empty.");
                continue;
            }
            try {
                fileSecurityScanService.scan(file);
                Evidence evidence = persistFile(recommendationId, file, description, userEmail);
                evidence = evidenceRepository.save(evidence);
                uploaded.add(toResponse(evidence));
            } catch (IOException ioEx) {
                rejected.add(file.getOriginalFilename() + " — could not be stored on the server. Please try again.");
            } catch (RuntimeException ex) {
                rejected.add(file.getOriginalFilename() + " — " + ex.getMessage());
            }
        }

        if (uploaded.isEmpty() && rejected.isEmpty()) {
            throw new BusinessRuleException("No files were uploaded.");
        }
        return new BulkEvidenceUploadResponse(uploaded, rejected);
    }

    /** Stores a single (already scanned) file on disk and builds its Evidence record. */
    private Evidence persistFile(Long recommendationId, MultipartFile file,
                                 String description, String userEmail) throws IOException {
        Path uploadPath = Paths.get(UPLOAD_DIR);
        if (!Files.exists(uploadPath)) {
            Files.createDirectories(uploadPath);
        }

        String originalFilename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "unknown";
        String safeExtension = sanitizeExtension(originalFilename);
        String uniqueFilename = UUID.randomUUID().toString() + safeExtension;
        Path filePath = uploadPath.resolve(uniqueFilename);
        Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

        Evidence evidence = new Evidence();
        evidence.setAuditRecommendationId(recommendationId);
        evidence.setSubmitterDepartment(null);
        evidence.setFileName(originalFilename);
        evidence.setFilePath(filePath.toString());
        evidence.setFileType(file.getContentType());
        evidence.setFileSize(file.getSize());
        evidence.setUploadedBy(userEmail != null ? userEmail : "system");
        evidence.setDescription(description != null && !description.trim().isEmpty() ? description.trim() : null);
        evidence.setUploadedAt(LocalDateTime.now());
        return evidence;
    }

    /** Keeps only safe alphanumeric characters from a file extension (blocks path tricks / special chars). */
    private String sanitizeExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        String cleaned = fileName.substring(dot + 1).replaceAll("[^a-zA-Z0-9]", "");
        return cleaned.length() > 0 ? "." + cleaned.toLowerCase().substring(0, Math.min(cleaned.length(), 16)) : "";
    }

    /** Mirrors the existing Evidence → EvidenceResponse mapping (EvidenceService keeps it private). */
    private EvidenceResponse toResponse(Evidence evidence) {
        Long rid = evidence.getAuditRecommendationId();
        String linkedNumber = null;
        if (rid != null) {
            linkedNumber = auditRecommendationRepository.findById(rid)
                    .map(AuditRecommendation::getRecommendationNumber)
                    .orElse(null);
        }
        return EvidenceResponse.builder()
                .id(evidence.getId())
                .auditRecommendationId(rid)
                .linkedRecommendationNumber(linkedNumber)
                .submitterDepartment(evidence.getSubmitterDepartment())
                .comment(evidence.getComment())
                .implementationActivities(evidence.getImplementationActivities())
                .personCarriedOut(evidence.getPersonCarriedOut())
                .standalone(rid == null)
                .fileName(evidence.getFileName())
                .filePath(evidence.getFilePath())
                .fileType(evidence.getFileType())
                .fileSize(evidence.getFileSize())
                .uploadedBy(evidence.getUploadedBy())
                .description(evidence.getDescription())
                .uploadedAt(evidence.getUploadedAt())
                .build();
    }
}
