package rra.gov.rw.audit.service;

import rra.gov.rw.audit.dto.EvidenceRequest;
import rra.gov.rw.audit.dto.EvidenceResponse;
import rra.gov.rw.audit.dto.StandaloneDepartmentEvidenceForm;
import rra.gov.rw.audit.exception.BusinessRuleException;
import rra.gov.rw.audit.exception.ResourceNotFoundException;
import rra.gov.rw.audit.model.AuditRecommendation;
import rra.gov.rw.audit.model.Evidence;
import rra.gov.rw.audit.model.User;
import rra.gov.rw.audit.repository.AuditRecommendationRepository;
import rra.gov.rw.audit.repository.EvidenceRepository;
import rra.gov.rw.audit.repository.UserRepository;
import rra.gov.rw.audit.util.PermissionUtil;
import rra.gov.rw.audit.util.RecommendationWorkflowPolicy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class EvidenceService {
    private final EvidenceRepository evidenceRepository;
    private final AuditRecommendationRepository auditRecommendationRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    
    private static final String UPLOAD_DIR = "uploads/evidence/";
    
    @Transactional
    public EvidenceResponse uploadEvidence(Long recommendationId, MultipartFile file, EvidenceRequest request, String userEmail) {
        try {
            if (file == null || file.isEmpty()) {
                throw new BusinessRuleException("Evidence file is required");
            }

            // Validate recommendation exists
            AuditRecommendation recommendation = auditRecommendationRepository.findById(recommendationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Recommendation", recommendationId));
            
            // Get user - if not found, use a default
            User user = null;
            if (userEmail != null && !userEmail.trim().isEmpty()) {
                user = userRepository.findByEmail(userEmail).orElse(null);
            }

            // Departmental users must provide a detail description when attaching to an existing recommendation
            if (user != null && PermissionUtil.isDepartmentalUser(user)) {
                String desc = request != null ? request.getDescription() : null;
                if (desc == null || desc.trim().isEmpty()) {
                    throw new BusinessRuleException("Detail description for the evidence is required");
                }
                // Block evidence upload until the recommendation has been dispatched to the department
                if (recommendation.getDispatchedAt() == null) {
                    throw new BusinessRuleException("Evidence can only be submitted after the recommendation has been dispatched to your department.");
                }
                if (!RecommendationWorkflowPolicy.canDepartmentRespond(recommendation)) {
                    throw new BusinessRuleException("Evidence cannot be submitted while validation is in progress or after a terminal outcome.");
                }
            }

            // Allow upload even if user not found (for testing/admin)
            if (user != null && !PermissionUtil.canUploadEvidence(user, recommendation)) {
                throw new BusinessRuleException("You do not have permission to upload evidence for this recommendation");
            }
            
            // Create upload directory if it doesn't exist
            Path uploadPath = Paths.get(UPLOAD_DIR);
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }
            
            // Generate unique filename
            String originalFilename = file.getOriginalFilename();
            String fileExtension = "";
            if (originalFilename != null && originalFilename.contains(".")) {
                fileExtension = originalFilename.substring(originalFilename.lastIndexOf("."));
            }
            String uniqueFilename = UUID.randomUUID().toString() + fileExtension;
            Path filePath = uploadPath.resolve(uniqueFilename);
            
            // Save file
            Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);
            
            // Save evidence record
            Evidence evidence = new Evidence();
            evidence.setAuditRecommendationId(recommendationId);
            evidence.setSubmitterDepartment(recommendation.getResponsibleDepartment());
            evidence.setFileName(originalFilename != null ? originalFilename : "unknown");
            evidence.setFilePath(filePath.toString());
            evidence.setFileType(file.getContentType());
            evidence.setFileSize(file.getSize());
            evidence.setUploadedBy(userEmail != null ? userEmail : "system");
            evidence.setDescription(request != null ? request.getDescription() : null);
            evidence.setUploadedAt(LocalDateTime.now());
            
            evidence = evidenceRepository.save(evidence);

            if (user != null && PermissionUtil.isDepartmentalUser(user)) {
                // Auto-stamp the actual implementation date the first time a department submits evidence
                if (recommendation.getActualImplementationDate() == null) {
                    recommendation.setActualImplementationDate(LocalDate.now());
                    auditRecommendationRepository.save(recommendation);
                }
                notificationService.notifyAuditorsOfEvidenceUploaded(recommendation, userEmail);
            }
            
            log.info("Evidence uploaded successfully: id={}, file={}", evidence.getId(), evidence.getFileName());
            
            return mapToResponse(evidence);
        } catch (IOException e) {
            log.error("File upload failed: {}", e.getMessage(), e);
            throw new BusinessRuleException("Failed to upload file: " + e.getMessage(), e);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            log.error("Unexpected upload error: {}", e.getMessage(), e);
            throw new BusinessRuleException("Upload failed: " + e.getMessage(), e);
        }
    }

    /**
     * Department users upload files before any recommendation exists; auditors are notified.
     */
    @Transactional
    public EvidenceResponse uploadStandaloneDepartmentEvidence(
            MultipartFile file,
            StandaloneDepartmentEvidenceForm form,
            String userEmail) {
        if (form == null) {
            form = new StandaloneDepartmentEvidenceForm();
        }
        String implementationActivities = form.getImplementationActivities();
        String personCarriedOut = form.getPersonCarriedOut();
        String description = form.getDescription();
        String comment = form.getComment();
        try {
            User user = userRepository.findByEmail(userEmail)
                    .orElseThrow(() -> new ResourceNotFoundException("User", userEmail));
            if (!PermissionUtil.canUploadStandaloneDepartmentEvidence(user)) {
                throw new BusinessRuleException("You do not have permission to submit department evidence");
            }
            // Block standalone evidence until at least one recommendation has been dispatched to the department
            if (user.getDepartment() == null
                    || !auditRecommendationRepository.existsByResponsibleDepartmentAndDispatchedAtIsNotNull(user.getDepartment())) {
                throw new BusinessRuleException("Evidence can only be submitted after a recommendation has been dispatched to your department.");
            }
            if (implementationActivities == null || implementationActivities.trim().isEmpty()) {
                throw new BusinessRuleException("Implementation activities are required");
            }
            if (personCarriedOut == null || personCarriedOut.trim().isEmpty()) {
                throw new BusinessRuleException("Person who carried out the finding is required");
            }

            boolean hasFile = file != null && !file.isEmpty();
            String descTrim = description != null ? description.trim() : "";
            if (!hasFile && descTrim.isEmpty()) {
                throw new BusinessRuleException("Provide a detail description and/or an evidence file");
            }

            Evidence evidence = new Evidence();
            evidence.setAuditRecommendationId(null);
            evidence.setSubmitterDepartment(user.getDepartment());
            evidence.setUploadedBy(userEmail);
            evidence.setImplementationActivities(implementationActivities.trim());
            evidence.setPersonCarriedOut(personCarriedOut.trim());
            evidence.setDescription(descTrim.isEmpty() ? null : descTrim);
            evidence.setComment(comment != null && !comment.isBlank() ? comment.trim() : null);
            evidence.setUploadedAt(LocalDateTime.now());

            if (hasFile) {
                Path uploadPath = Paths.get(UPLOAD_DIR);
                if (!Files.exists(uploadPath)) {
                    Files.createDirectories(uploadPath);
                }
                String originalFilename = file.getOriginalFilename();
                String fileExtension = "";
                if (originalFilename != null && originalFilename.contains(".")) {
                    fileExtension = originalFilename.substring(originalFilename.lastIndexOf("."));
                }
                String uniqueFilename = UUID.randomUUID().toString() + fileExtension;
                Path filePath = uploadPath.resolve(uniqueFilename);
                Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);
                evidence.setFileName(originalFilename != null ? originalFilename : "unknown");
                evidence.setFilePath(filePath.toString());
                evidence.setFileType(file.getContentType());
                evidence.setFileSize(file.getSize());
            } else {
                evidence.setFileName(null);
                evidence.setFilePath(null);
                evidence.setFileType(null);
                evidence.setFileSize(null);
            }

            evidence = evidenceRepository.save(evidence);
            notificationService.notifyAuditorsOfStandaloneDepartmentEvidence(evidence, user.getDepartment(), userEmail, form.getTrack());
            return mapToResponse(evidence);
        } catch (IOException e) {
            throw new BusinessRuleException("Failed to upload file: " + e.getMessage(), e);
        }
    }

    /**
     * Department users update their own standalone submission.
     * Pending (unlinked): full update — same validation as upload; optional new file replaces the old one.
     * Linked to a recommendation: only description and comment may be changed (audit record is fixed).
     */
    @Transactional
    public EvidenceResponse updateStandaloneDepartmentEvidence(
            Long evidenceId,
            MultipartFile file,
            StandaloneDepartmentEvidenceForm form,
            String userEmail) {
        if (form == null) {
            form = new StandaloneDepartmentEvidenceForm();
        }
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", userEmail));
        if (!PermissionUtil.canUploadStandaloneDepartmentEvidence(user)) {
            throw new BusinessRuleException("You do not have permission to update department evidence");
        }
        Evidence evidence = evidenceRepository.findById(evidenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence", evidenceId));
        if (user.getDepartment() == null || !Objects.equals(user.getDepartment(), evidence.getSubmitterDepartment())) {
            throw new BusinessRuleException("You can only update evidence submitted by your department");
        }

        boolean linked = evidence.getAuditRecommendationId() != null;
        if (linked) {
            String desc = form.getDescription() != null ? form.getDescription().trim() : "";
            evidence.setDescription(desc.isEmpty() ? null : desc);
            String c = form.getComment();
            evidence.setComment(c != null && !c.isBlank() ? c.trim() : null);
            evidence = evidenceRepository.save(evidence);
            return mapToResponse(evidence);
        }

        String implementationActivities = form.getImplementationActivities();
        String personCarriedOut = form.getPersonCarriedOut();
        String description = form.getDescription();
        String comment = form.getComment();
        if (implementationActivities == null || implementationActivities.trim().isEmpty()) {
            throw new BusinessRuleException("Implementation activities are required");
        }
        if (personCarriedOut == null || personCarriedOut.trim().isEmpty()) {
            throw new BusinessRuleException("Person who carried out the finding is required");
        }
        boolean hasFile = file != null && !file.isEmpty();
        String descTrim = description != null ? description.trim() : "";
        if (!hasFile && descTrim.isEmpty() && (evidence.getFilePath() == null || evidence.getFilePath().isBlank())) {
            throw new BusinessRuleException("Provide a detail description and/or an evidence file");
        }

        evidence.setImplementationActivities(implementationActivities.trim());
        evidence.setPersonCarriedOut(personCarriedOut.trim());
        evidence.setDescription(descTrim.isEmpty() ? null : descTrim);
        evidence.setComment(comment != null && !comment.isBlank() ? comment.trim() : null);

        try {
            if (hasFile) {
                deleteEvidenceFileFromDisk(evidence);
                Path uploadPath = Paths.get(UPLOAD_DIR);
                if (!Files.exists(uploadPath)) {
                    Files.createDirectories(uploadPath);
                }
                String originalFilename = file.getOriginalFilename();
                String fileExtension = "";
                if (originalFilename != null && originalFilename.contains(".")) {
                    fileExtension = originalFilename.substring(originalFilename.lastIndexOf("."));
                }
                String uniqueFilename = UUID.randomUUID().toString() + fileExtension;
                Path filePath = uploadPath.resolve(uniqueFilename);
                Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);
                evidence.setFileName(originalFilename != null ? originalFilename : "unknown");
                evidence.setFilePath(filePath.toString());
                evidence.setFileType(file.getContentType());
                evidence.setFileSize(file.getSize());
            }

            evidence = evidenceRepository.save(evidence);
            return mapToResponse(evidence);
        } catch (IOException e) {
            throw new BusinessRuleException("Failed to update evidence file: " + e.getMessage(), e);
        }
    }

    private void deleteEvidenceFileFromDisk(Evidence evidence) {
        if (evidence.getFilePath() != null && !evidence.getFilePath().isBlank()) {
            try {
                Files.deleteIfExists(Paths.get(evidence.getFilePath()));
            } catch (IOException ignored) {
                // continue; new file will overwrite logical record
            }
        }
    }

    @Transactional(readOnly = true)
    public List<EvidenceResponse> listStandaloneForDepartmentUser(String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", userEmail));
        if (!PermissionUtil.canUploadStandaloneDepartmentEvidence(user)) {
            throw new BusinessRuleException("You do not have permission to view these submissions");
        }
        return evidenceRepository
                .findBySubmitterDepartmentAndAuditRecommendationIdIsNullOrderByUploadedAtDesc(user.getDepartment())
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /** All evidence submitted by the user's department (pending and already linked to a recommendation). */
    @Transactional(readOnly = true)
    public List<EvidenceResponse> listAllStandaloneSubmissionsForDepartmentUser(String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", userEmail));
        if (!PermissionUtil.canUploadStandaloneDepartmentEvidence(user)) {
            throw new BusinessRuleException("You do not have permission to view these submissions");
        }
        if (user.getDepartment() == null || user.getDepartment().isBlank()) {
            return List.of();
        }
        return evidenceRepository.findBySubmitterDepartmentOrderByUploadedAtDesc(user.getDepartment())
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Load one standalone submission by id — department users (own dept) or Internal Audit roles.
     */
    @Transactional(readOnly = true)
    public EvidenceResponse getStandaloneEvidenceById(Long evidenceId, String userEmail) {
        Evidence evidence = evidenceRepository.findById(evidenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence", evidenceId));
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", userEmail));
        if (PermissionUtil.canUploadOrEditRecommendations(user)) {
            return mapToResponse(evidence);
        }
        if (PermissionUtil.canUploadStandaloneDepartmentEvidence(user)
                && user.getDepartment() != null
                && user.getDepartment().equals(evidence.getSubmitterDepartment())) {
            return mapToResponse(evidence);
        }
        throw new BusinessRuleException("You do not have permission to view this evidence");
    }

    /**
     * Auditors: all unlinked evidence, optionally filtered by department name.
     */
    @Transactional(readOnly = true)
    public List<EvidenceResponse> listStandalonePendingForAuditors(String userEmail, String departmentFilter) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", userEmail));
        if (!PermissionUtil.canUploadOrEditRecommendations(user)) {
            throw new BusinessRuleException("You do not have permission to view pending evidence");
        }
        List<Evidence> list;
        if (departmentFilter != null && !departmentFilter.trim().isEmpty()) {
            list = evidenceRepository.findBySubmitterDepartmentAndAuditRecommendationIdIsNullOrderByUploadedAtDesc(departmentFilter.trim());
        } else {
            list = evidenceRepository.findByAuditRecommendationIdIsNullOrderByUploadedAtDesc();
        }
        return list.stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    /**
     * Auditors / management: all department-submitted evidence, pending or already linked.
     * Optional department filter.
     */
    @Transactional(readOnly = true)
    public List<EvidenceResponse> listAllDepartmentEvidenceForAuditors(String userEmail, String departmentFilter) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", userEmail));
        if (!PermissionUtil.canUploadOrEditRecommendations(user)) {
            throw new BusinessRuleException("You do not have permission to view evidence");
        }
        List<Evidence> list;
        if (departmentFilter != null && !departmentFilter.trim().isEmpty()) {
            list = evidenceRepository.findBySubmitterDepartmentOrderByUploadedAtDesc(departmentFilter.trim());
        } else {
            list = evidenceRepository.findAllByOrderByUploadedAtDesc();
        }
        return list.stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    @Transactional
    public void linkEvidenceToRecommendation(Long recommendationId, List<Long> evidenceIds, String auditUserEmail) {
        if (evidenceIds == null || evidenceIds.isEmpty()) {
            return;
        }
        User auditor = userRepository.findByEmail(auditUserEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", auditUserEmail));
        if (!PermissionUtil.canUploadOrEditRecommendations(auditor)) {
            throw new BusinessRuleException("You do not have permission to link evidence");
        }
        AuditRecommendation recommendation = auditRecommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation", recommendationId));
        String dept = recommendation.getResponsibleDepartment();
        if (dept == null || dept.isBlank()) {
            throw new BusinessRuleException("Recommendation has no responsible department");
        }
        for (Long eid : evidenceIds) {
            if (eid == null) {
                continue;
            }
            Evidence e = evidenceRepository.findById(eid)
                    .orElseThrow(() -> new ResourceNotFoundException("Evidence", eid));
            if (e.getAuditRecommendationId() != null) {
                throw new BusinessRuleException("Evidence " + eid + " is already linked to a recommendation");
            }
            if (e.getSubmitterDepartment() == null || !Objects.equals(e.getSubmitterDepartment(), dept)) {
                throw new BusinessRuleException("Evidence " + eid + " does not belong to department " + dept);
            }
            e.setAuditRecommendationId(recommendationId);
            evidenceRepository.save(e);
        }
    }
    
    @Transactional(readOnly = true)
    public List<EvidenceResponse> getEvidenceByRecommendationId(Long recommendationId, String userEmail) {
        AuditRecommendation recommendation = auditRecommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation", recommendationId));
        
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", userEmail));
        
        if (!PermissionUtil.canViewRecommendation(user, recommendation)) {
            throw new BusinessRuleException("You do not have permission to view evidence for this recommendation");
        }
        
        return evidenceRepository.findByAuditRecommendationIdOrderByUploadedAtDesc(recommendationId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }
    
    @Transactional
    public void deleteEvidence(Long evidenceId, String userEmail) {
        Evidence evidence = evidenceRepository.findById(evidenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence", evidenceId));
        
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", userEmail));
        
        // Only allow deletion by uploader or admin roles
        if (!evidence.getUploadedBy().equals(userEmail) && 
            !PermissionUtil.canEditAnyRecommendation(user)) {
            throw new BusinessRuleException("You do not have permission to delete this evidence");
        }
        
        evidence.setIsDeleted(true);
        evidenceRepository.save(evidence);
    }
    
    public void validateUserCanViewEvidence(Long evidenceId, String userEmail) {
        Evidence evidence = evidenceRepository.findById(evidenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence", evidenceId));
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", userEmail));
        
        if (evidence.getAuditRecommendationId() != null) {
            AuditRecommendation recommendation = auditRecommendationRepository
                    .findById(evidence.getAuditRecommendationId())
                    .orElse(null);
            if (recommendation != null && !PermissionUtil.canViewRecommendation(user, recommendation)) {
                throw new BusinessRuleException("You do not have permission to view this evidence");
            }
        } else {
            boolean isAuditor = PermissionUtil.canUploadOrEditRecommendations(user);
            boolean isSameDepartment = user.getDepartment() != null
                    && evidence.getSubmitterDepartment() != null
                    && user.getDepartment().trim().equalsIgnoreCase(evidence.getSubmitterDepartment().trim());
            if (!isAuditor && !isSameDepartment) {
                throw new BusinessRuleException("You do not have permission to view this evidence");
            }
        }
    }

    public Resource loadEvidenceFile(Long evidenceId) {
        Evidence evidence = evidenceRepository.findById(evidenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence", evidenceId));
        if (evidence.getFilePath() == null || evidence.getFilePath().isBlank()) {
            throw new BusinessRuleException("This submission has no attached file (text-only evidence)");
        }
        Path filePath = Paths.get(evidence.getFilePath());
        Resource resource = new FileSystemResource(filePath);
        if (!resource.exists()) {
            throw new ResourceNotFoundException("File", evidence.getFileName());
        }
        return resource;
    }

    public String getEvidenceContentType(Long evidenceId) {
        Evidence evidence = evidenceRepository.findById(evidenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence", evidenceId));
        return evidence.getFileType() != null ? evidence.getFileType() : "application/octet-stream";
    }

    public String getEvidenceFileName(Long evidenceId) {
        Evidence evidence = evidenceRepository.findById(evidenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence", evidenceId));
        if (evidence.getFileName() != null && !evidence.getFileName().isBlank()) {
            return evidence.getFileName();
        }
        return "text-only-submission.txt";
    }

    private EvidenceResponse mapToResponse(Evidence evidence) {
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
                .uploadedByRole(resolveUploaderRole(evidence.getUploadedBy()))
                .description(evidence.getDescription())
                .uploadedAt(evidence.getUploadedAt())
                .build();
    }

    /** Resolve the uploader's role so the UI can separate auditee evidence from the auditor's appendix. */
    private String resolveUploaderRole(String uploadedBy) {
        if (uploadedBy == null || uploadedBy.isBlank()) {
            return null;
        }
        return userRepository.findByEmail(uploadedBy)
                .map(user -> user.getRole().name())
                .orElse(null);
    }
}

