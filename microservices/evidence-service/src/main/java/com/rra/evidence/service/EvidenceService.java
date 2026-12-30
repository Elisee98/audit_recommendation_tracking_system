package com.rra.evidence.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.rra.evidence.dto.EvidenceResponse;
import com.rra.evidence.model.Evidence;
import com.rra.evidence.client.NotificationClient;
import com.rra.evidence.repository.EvidenceRepository;
import com.rra.evidence.security.EvidenceAccessPolicy;
import com.rra.common.security.JwtUtil;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional
public class EvidenceService {

    private final EvidenceRepository repository;
    private final FileSecurityScanService fileSecurityScanService;
    private final NotificationClient notificationClient;
    private final EvidenceAccessPolicy accessPolicy;
    private final JwtUtil jwtUtil;
    private final Path storagePath;

    /** Max size for a single evidence file in a multi-file upload (25 MB). */
    private static final long MAX_UPLOAD_SIZE = 25L * 1024 * 1024;

    @Autowired
    public EvidenceService(EvidenceRepository repository,
                           FileSecurityScanService fileSecurityScanService,
                           NotificationClient notificationClient,
                           EvidenceAccessPolicy accessPolicy,
                           JwtUtil jwtUtil,
                           @Value("${evidence.storage.path:./uploads/evidence}") String storagePath) {
        this(repository, fileSecurityScanService, notificationClient, storagePath, accessPolicy, jwtUtil);
    }

    public EvidenceService(EvidenceRepository repository,
                           FileSecurityScanService fileSecurityScanService,
                           NotificationClient notificationClient,
                           String storagePath) {
        this(repository, fileSecurityScanService, notificationClient, storagePath, new EvidenceAccessPolicy(), null);
    }

    private EvidenceService(EvidenceRepository repository,
                            FileSecurityScanService fileSecurityScanService,
                            NotificationClient notificationClient,
                            String storagePath,
                            EvidenceAccessPolicy accessPolicy,
                            JwtUtil jwtUtil) {
        this.repository = repository;
        this.fileSecurityScanService = fileSecurityScanService;
        this.notificationClient = notificationClient;
        this.accessPolicy = accessPolicy;
        this.jwtUtil = jwtUtil;
        this.storagePath = Paths.get(storagePath).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.storagePath);
        } catch (IOException e) {
            throw new RuntimeException("Could not create upload directory", e);
        }
    }

    public EvidenceResponse upload(MultipartFile file, Long recommendationId,
                                   String description, String userEmail, String authToken) throws IOException {
        return upload(file, recommendationId, description, userEmail, authToken, null);
    }

    /**
     * Linked evidence upload. When the caller's department is known (JWT claim or
     * explicit header), only the responsible auditors for that department are
     * notified; otherwise the legacy all-audit-roles fan-out applies.
     */
   public EvidenceResponse upload(MultipartFile file, Long recommendationId,
   String description, String userEmail, String authToken,
   String userDepartment) throws IOException {
   return upload(file, recommendationId, description, userEmail, authToken, userDepartment, null);
   }

   /**
   * Linked evidence upload. When the caller's department is known (JWT claim or
   * explicit header), only the responsible auditors for that department are
   * notified; otherwise the legacy all-audit-roles fan-out applies.
   *
   * The uploader's department and role are persisted so the viewer can attribute
   * the file: department for scoping, role to separate the auditee's evidence
   * from the auditor's appendix.
   */
   public EvidenceResponse upload(MultipartFile file, Long recommendationId,
   String description, String userEmail, String authToken,
   String userDepartment, String userRole) throws IOException {
   EvidenceResponse response = persistEvidence(file, recommendationId, description,
           userEmail, userDepartment, userRole, authToken);
   notificationClient.notifyEvidenceUploaded(response.getId(), recommendationId, response.getFileName(),
           userEmail, authToken, response.getSubmitterDepartment(), null);
   return response;
   }

   /** Persist one evidence row without notifying — shared by single and batch uploads. */
   private EvidenceResponse persistEvidence(MultipartFile file, Long recommendationId,
                                            String description, String userEmail,
                                            String userDepartment, String userRole,
                                            String authToken) throws IOException {
       Evidence ev = new Evidence();
       ev.setAuditRecommendationId(recommendationId);
       ev.setUploadedBy(userEmail);
       ev.setDescription(description);
       String department = departmentOrJwtClaim(userDepartment, authToken);
       ev.setSubmitterDepartment(department);
       ev.setUploadedByRole(userRole != null && !userRole.isBlank() ? userRole.trim() : currentUploaderRole());

       if (file != null && !file.isEmpty()) {
           fileSecurityScanService.scan(file);
           storeFile(file, ev);
       }
       return toResponse(repository.save(ev));
   }

   /**
    * Multi-file evidence upload linked to one recommendation. Lets the focal
    * person attach several files in a single submission instead of one at a
    * time. Each valid file is persisted as its own {@link Evidence} row via the
    * same {@link #upload} path (scan, store, attribute, notify), so behaviour is
    * identical to uploading them one-by-one — only the round-trip is batched.
    *
    * <p>Empty/oversized files are skipped and reported in {@code rejected}
    * rather than failing the whole request, mirroring
    * {@link SupportingFileService#upload}. Returns
    * {@code { uploaded: [EvidenceResponse...], rejected: [{fileName, reason}] }}.
    */
   public Map<String, Object> uploadMultiple(MultipartFile[] files, Long recommendationId,
                                             String description, String userEmail, String authToken,
                                             String userDepartment, String userRole) throws IOException {
       List<EvidenceResponse> uploaded = new ArrayList<>();
       List<Map<String, Object>> rejected = new ArrayList<>();
       for (MultipartFile file : files == null ? new MultipartFile[0] : files) {
           String originalName = file == null ? "" : file.getOriginalFilename();
           if (file == null || file.isEmpty()) {
               rejected.add(Map.of("fileName", originalName, "reason", "empty file"));
               continue;
           }
           if (file.getSize() > MAX_UPLOAD_SIZE) {
               rejected.add(Map.of("fileName", originalName, "reason", "file is larger than 25 MB"));
               continue;
           }
           try {
               uploaded.add(persistEvidence(file, recommendationId, description,
                       userEmail, userDepartment, userRole, authToken));
           } catch (RuntimeException ex) {
               rejected.add(Map.of("fileName", originalName, "reason", ex.getMessage()));
           }
       }
       // One notification per submission instead of one per file (dedupes batches).
       // Multi-file uploads carry no single evidence id, so the bell routes on
       // recommendationId instead of opening an arbitrary evidence record.
       if (!uploaded.isEmpty()) {
           EvidenceResponse first = uploaded.get(0);
           String fileNames = uploaded.stream()
                   .map(EvidenceResponse::getFileName)
                   .filter(n -> n != null && !n.isBlank())
                   .collect(Collectors.joining(", "));
           notificationClient.notifyEvidenceUploaded(
                   uploaded.size() == 1 ? first.getId() : null,
                   recommendationId,
                   fileNames.isBlank() ? null : fileNames,
                   userEmail, authToken, first.getSubmitterDepartment(), null);
       }
       return Map.of("uploaded", uploaded, "rejected", rejected);
   }

    /** Backward-compatible overload: no track means every audit team is notified. */
    public EvidenceResponse uploadStandalone(MultipartFile file,
                                             String submitterDepartment,
                                             String comment,
                                             String implementationActivities,
                                             String personCarriedOut,
                                             String description,
                                             String userEmail, String authToken) throws IOException {
        return uploadStandalone(file, submitterDepartment, comment, implementationActivities,
                personCarriedOut, description, null, userEmail, authToken);
    }

    public EvidenceResponse uploadStandalone(MultipartFile file,
                                             String submitterDepartment,
                                             String comment,
                                             String implementationActivities,
                                             String personCarriedOut,
                                             String description,
                                             String track,
                                             String userEmail, String authToken) throws IOException {
        Evidence ev = new Evidence();
   ev.setUploadedBy(userEmail);
   ev.setSubmitterDepartment(submitterDepartment);
   ev.setUploadedByRole(currentUploaderRole());
   ev.setComment(comment);
        ev.setImplementationActivities(implementationActivities);
        ev.setPersonCarriedOut(personCarriedOut);
        ev.setDescription(description);

        if (file != null && !file.isEmpty()) {
            fileSecurityScanService.scan(file);
            storeFile(file, ev);
        }

        EvidenceResponse response = toResponse(repository.save(ev));
        notificationClient.notifyStandaloneEvidence(response.getId(), submitterDepartment, userEmail,
                response.getFileName(), track, authToken);
        return response;
    }

    /**
     * Department evidence submitted before any recommendation exists.
     *
     * <p>Contract parity with the monolith
     * {@code EvidenceService#uploadStandaloneDepartmentEvidence}: the submitting
     * department is taken from the authenticated user's verified JWT claim (never
     * from the request body), the submission is authorised, the mandatory fields
     * are enforced, and {@code track} (IA / QMS) selects the notified audit team.
     *
     * <p>Known gap (tracked in {@code MONOLITH_PARITY.md}): the monolith also
     * refuses the upload until a recommendation has been dispatched to the
     * caller's department. That predicate lives in the audit domain, so it needs
     * an audit-service lookup and is deferred to the cross-service phase.
     */
    public EvidenceResponse uploadDepartmentEvidence(MultipartFile file,
                                                     String implementationActivities,
                                                     String personCarriedOut,
                                                     String description,
                                                     String comment,
                                                     String track,
                                                     String userEmail,
                                                     String userDepartment,
                                                     String authToken) throws IOException {
        accessPolicy.requireDepartmentalEvidenceUpload();

        if (userDepartment == null || userDepartment.isBlank()) {
            throw new AccessDeniedException("Your account has no department; department evidence cannot be submitted");
        }
        if (implementationActivities == null || implementationActivities.isBlank()) {
            throw new IllegalArgumentException("Implementation activities are required");
        }
        if (personCarriedOut == null || personCarriedOut.isBlank()) {
            throw new IllegalArgumentException("Person who carried out the finding is required");
        }
        boolean hasFile = file != null && !file.isEmpty();
        String trimmedDescription = description == null ? "" : description.trim();
        if (!hasFile && trimmedDescription.isEmpty()) {
            throw new IllegalArgumentException("Provide a detail description and/or an evidence file");
        }

        return uploadStandalone(file, userDepartment.trim(), comment,
                implementationActivities.trim(), personCarriedOut.trim(),
                trimmedDescription.isEmpty() ? null : trimmedDescription,
                track, userEmail, authToken);
    }

    public List<EvidenceResponse> findByRecommendation(Long recommendationId) {
        return repository.findByAuditRecommendationId(recommendationId).stream()
                .map(this::toResponse).collect(Collectors.toList());
    }

    public List<EvidenceResponse> findByRecommendation(Long recommendationId, String userEmail) {
        return repository.findByAuditRecommendationId(recommendationId).stream()
                .filter(evidence -> accessPolicy.isPrivilegedEvidenceAccess()
                        || userEmail.equalsIgnoreCase(evidence.getUploadedBy()))
                .map(this::toResponse).collect(Collectors.toList());
    }

    public List<EvidenceResponse> findByUser(String email) {
        return repository.findByUploadedBy(email).stream()
                .map(this::toResponse).collect(Collectors.toList());
    }

    public List<EvidenceResponse> findStandaloneForUser(String email) {
        return repository.findByUploadedBy(email).stream()
                .filter(evidence -> evidence.getAuditRecommendationId() == null)
                .map(this::toResponse).collect(Collectors.toList());
    }

    public List<EvidenceResponse> findPendingForAuditor() {
        accessPolicy.requireAuditTrack();
        return repository.findByAuditRecommendationIdIsNull().stream()
                .map(this::toResponse).collect(Collectors.toList());
    }

    /**
     * Auditors: unlinked evidence, optionally filtered by submitting department.
     * Mirrors the monolith {@code listStandalonePendingForAuditors(email, department)}.
     */
    public List<EvidenceResponse> findPendingForAuditor(String departmentFilter) {
        if (departmentFilter == null || departmentFilter.isBlank()) {
            return findPendingForAuditor();
        }
        accessPolicy.requireAuditTrack();
        return repository.findByAuditRecommendationIdIsNull().stream()
                .filter(evidence -> matchesDepartment(evidence.getSubmitterDepartment(), departmentFilter))
                .map(this::toResponse).collect(Collectors.toList());
    }

    public List<EvidenceResponse> findAllForAuditor() {
        accessPolicy.requireAuditTrack();
        return findAll();
    }

    /**
     * Auditors / management: all department evidence, optionally filtered by
     * submitting department. Mirrors the monolith
     * {@code listAllDepartmentEvidenceForAuditors(email, department)}.
     */
    public List<EvidenceResponse> findAllForAuditor(String departmentFilter) {
        if (departmentFilter == null || departmentFilter.isBlank()) {
            return findAllForAuditor();
        }
        accessPolicy.requireAuditTrack();
        return repository.findAll().stream()
                .filter(evidence -> matchesDepartment(evidence.getSubmitterDepartment(), departmentFilter))
                .map(this::toResponse).collect(Collectors.toList());
    }

    private boolean matchesDepartment(String submitterDepartment, String departmentFilter) {
        return submitterDepartment != null
                && submitterDepartment.trim().equalsIgnoreCase(departmentFilter.trim());
    }

    public List<EvidenceResponse> findStandalone() {
        return repository.findByAuditRecommendationIdIsNull().stream()
                .map(this::toResponse).collect(Collectors.toList());
    }

    public List<EvidenceResponse> findAll() {
        return repository.findAll().stream()
                .map(this::toResponse).collect(Collectors.toList());
    }

    public EvidenceResponse findById(Long id) {
        Evidence ev = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Evidence not found: " + id));
        return toResponse(ev);
    }

    public Path getFilePath(String storedName) {
        return storagePath.resolve(storedName);
    }

    public Path getStoredFilePath(Long id) {
        Evidence evidence = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Evidence not found: " + id));
        if (evidence.getFilePath() == null || evidence.getFilePath().isBlank()) {
            throw new IllegalArgumentException("This evidence has no attached file");
        }
        return storagePath.resolve(evidence.getFilePath()).normalize();
    }

    public void delete(Long id, String userEmail) {
        Evidence ev = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Evidence not found: " + id));
        if (!userEmail.equalsIgnoreCase(ev.getUploadedBy()) && !accessPolicy.isPrivilegedEvidenceAccess()) {
            throw new AccessDeniedException("You do not have permission to delete this evidence");
        }
        deleteStoredFile(ev);
        ev.setIsDeleted(true);
        repository.save(ev);
    }

    public EvidenceResponse updateStandalone(Long id, MultipartFile file, String activities,
                                             String person, String description, String comment,
                                             String userEmail) throws IOException {
        Evidence evidence = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Evidence not found: " + id));
        if (!userEmail.equalsIgnoreCase(evidence.getUploadedBy())) {
            throw new AccessDeniedException("You can only update your own evidence");
        }
        if (evidence.getAuditRecommendationId() != null) {
            evidence.setDescription(description == null || description.isBlank() ? null : description.trim());
            evidence.setComment(comment == null || comment.isBlank() ? null : comment.trim());
        } else {
            if (activities == null || activities.isBlank() || person == null || person.isBlank()) {
                throw new IllegalArgumentException("Implementation activities and person are required");
            }
            if ((file == null || file.isEmpty()) && (description == null || description.isBlank())
                    && (evidence.getFilePath() == null || evidence.getFilePath().isBlank())) {
                throw new IllegalArgumentException("Provide a description and/or evidence file");
            }
            evidence.setImplementationActivities(activities.trim());
            evidence.setPersonCarriedOut(person.trim());
            evidence.setDescription(description == null || description.isBlank() ? null : description.trim());
            evidence.setComment(comment == null || comment.isBlank() ? null : comment.trim());
        }
        if (file != null && !file.isEmpty()) {
            fileSecurityScanService.scan(file);
            deleteStoredFile(evidence);
            storeFile(file, evidence);
        }
        return toResponse(repository.save(evidence));
    }

    public boolean canView(Long id, String userEmail) {
        return canView(id, userEmail, null);
    }

    public boolean canView(Long id, String userEmail, String userDepartment) {
        Evidence evidence = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Evidence not found: " + id));
        return accessPolicy.canView(userEmail, evidence.getUploadedBy(),
                userDepartment, evidence.getSubmitterDepartment());
    }

    public void linkToRecommendation(Long recommendationId, List<Long> evidenceIds, String userEmail) {
        accessPolicy.requireAuditTrack();
        if (evidenceIds == null) return;
        for (Long evidenceId : evidenceIds) {
            Evidence evidence = repository.findById(evidenceId)
                    .orElseThrow(() -> new RuntimeException("Evidence not found: " + evidenceId));
            if (evidence.getAuditRecommendationId() != null) {
                throw new IllegalArgumentException("Evidence is already linked to a recommendation: " + evidenceId);
            }
            evidence.setAuditRecommendationId(recommendationId);
            repository.save(evidence);
        }
    }

    private void storeFile(MultipartFile file, Evidence evidence) throws IOException {
        String originalName = file.getOriginalFilename();
        if (originalName == null || originalName.isBlank()) {
            originalName = "attachment";
        }
        String safeName = originalName.replaceAll("[^a-zA-Z0-9._-]", "_");
        String storedName = UUID.randomUUID() + "_" + safeName;
        file.transferTo(storagePath.resolve(storedName).toFile());
        evidence.setFileName(originalName);
        evidence.setFilePath(storedName);
        evidence.setFileType(file.getContentType());
        evidence.setFileSize(file.getSize());
    }

    private void deleteStoredFile(Evidence evidence) {
        if (evidence.getFilePath() != null && !evidence.getFilePath().isBlank()) {
            try { Files.deleteIfExists(storagePath.resolve(evidence.getFilePath()).normalize()); }
            catch (IOException ignored) { }
        }
    }

    private boolean hasAuditorAccess() {
        return accessPolicy.isPrivilegedEvidenceAccess();
    }

    /**
     * Prefer the explicit department header; otherwise decode the department claim
     * from the caller's JWT. Null means unknown — the notifier then uses the legacy
     * role fan-out instead of guessing.
     */
    /**
   * The uploader's role without the {@code ROLE_} prefix, read from the
   * authenticated principal. Used to label evidence as auditee submission vs
   * auditor appendix. Returns null when unauthenticated, and treats the filter's
   * {@code ROLE_USER} placeholder (no role claim) as unknown.
   */
   private String currentUploaderRole() {
   Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
   if (authentication == null) {
   return null;
   }
   for (GrantedAuthority authority : authentication.getAuthorities()) {
   String value = authority == null ? null : authority.getAuthority();
   if (value != null && value.startsWith("ROLE_") && !"ROLE_USER".equals(value)) {
   return value.substring("ROLE_".length());
   }
   }
   return null;
   }

   private String departmentOrJwtClaim(String userDepartment, String authToken) {        if (userDepartment != null && !userDepartment.isBlank()) return userDepartment.trim();
        if (jwtUtil == null || authToken == null || !authToken.startsWith("Bearer ")) return null;
        try {
            String department = jwtUtil.extractDepartment(authToken.substring(7));
            return department != null && !department.isBlank() ? department.trim() : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    private EvidenceResponse toResponse(Evidence ev) {
        EvidenceResponse res = new EvidenceResponse();
        res.setId(ev.getId());
        res.setAuditRecommendationId(ev.getAuditRecommendationId());
        res.setSubmitterDepartment(ev.getSubmitterDepartment());
        res.setComment(ev.getComment());
        res.setImplementationActivities(ev.getImplementationActivities());
        res.setPersonCarriedOut(ev.getPersonCarriedOut());
        res.setFileName(ev.getFileName());
        res.setFileType(ev.getFileType());
        res.setFileSize(ev.getFileSize());
        res.setUploadedBy(ev.getUploadedBy());
   res.setUploadedByRole(ev.getUploadedByRole());
        res.setDescription(ev.getDescription());
        res.setUploadedAt(ev.getUploadedAt() != null ? ev.getUploadedAt().toString() : null);
        res.setStandalone(ev.getAuditRecommendationId() == null);
        return res;
    }
}
