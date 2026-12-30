package com.rra.evidence.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.rra.evidence.model.SupportingFile;
import com.rra.evidence.client.NotificationClient;
import com.rra.evidence.repository.SupportingFileRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional
public class SupportingFileService {

    private static final long MAX_FILE_SIZE = 50L * 1024 * 1024;

    private final SupportingFileRepository repository;
    private final FileSecurityScanService fileSecurityScanService;
    private final NotificationClient notificationClient;
    private final Path storagePath;

    public SupportingFileService(SupportingFileRepository repository,
                                  FileSecurityScanService fileSecurityScanService,
                                  NotificationClient notificationClient,
                                  @Value("${evidence.supporting-files.path:./uploads/supporting-files}") String storagePath)
            throws IOException {
        this.repository = repository;
        this.fileSecurityScanService = fileSecurityScanService;
        this.notificationClient = notificationClient;
        this.storagePath = Path.of(storagePath).toAbsolutePath().normalize();
        Files.createDirectories(this.storagePath);
    }

    public Map<String, Object> upload(Long recommendationId, MultipartFile[] files, String uploadedBy,
                                      String authToken)
            throws IOException {
        List<Map<String, Object>> uploaded = new ArrayList<>();
        List<Map<String, Object>> rejected = new ArrayList<>();
        for (MultipartFile file : files == null ? new MultipartFile[0] : files) {
            if (file == null || file.isEmpty() || file.getSize() > MAX_FILE_SIZE) {
                rejected.add(Map.of("fileName", file == null ? "" : file.getOriginalFilename(), "reason", "invalid or larger than 50 MB"));
                continue;
            }
            fileSecurityScanService.scan(file);
            String originalName = file.getOriginalFilename();
            if (originalName == null || originalName.isBlank()) {
                originalName = "attachment";
            }
            String storedName = UUID.randomUUID() + "_" + originalName.replaceAll("[^a-zA-Z0-9._-]", "_");
            Files.copy(file.getInputStream(), storagePath.resolve(storedName), StandardCopyOption.REPLACE_EXISTING);

            SupportingFile supportingFile = new SupportingFile();
            supportingFile.setRecommendationId(recommendationId);
            supportingFile.setFileName(originalName);
            supportingFile.setStoredName(storedName);
            supportingFile.setContentType(file.getContentType());
            supportingFile.setFileSize(file.getSize());
            supportingFile.setUploadedBy(uploadedBy);
            supportingFile.setUploadedAt(LocalDateTime.now());
            SupportingFile saved = repository.save(supportingFile);
            uploaded.add(Map.of("id", saved.getId(), "fileName", saved.getFileName(), "fileSize", saved.getFileSize()));
        }
        // One notification per submission, not per file (dedupes N-file batches).
        // evidenceId is null on purpose: supporting-file ids live in a different
        // id space than evidence ids, so the bell routes on recommendationId.
        if (!uploaded.isEmpty()) {
            String summary = uploaded.size() == 1
                    ? String.valueOf(uploaded.get(0).get("fileName"))
                    : uploaded.size() + " files: " + uploaded.stream()
                            .map(m -> String.valueOf(m.get("fileName")))
                            .collect(java.util.stream.Collectors.joining(", "));
            notificationClient.notifyEvidenceUploaded(null, recommendationId, summary, uploadedBy, authToken);
        }
        return Map.of("uploaded", uploaded, "rejected", rejected);
    }

    @Transactional(readOnly = true)
    public List<SupportingFile> listByRecommendation(Long recommendationId) {
        return repository.findByRecommendationIdOrderByUploadedAtDesc(recommendationId);
    }

    @Transactional(readOnly = true)
    public SupportingFile findById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Supporting file not found: " + id));
    }

    public Path getStoredFilePath(String storedName) {
        return storagePath.resolve(storedName).normalize();
    }
}
