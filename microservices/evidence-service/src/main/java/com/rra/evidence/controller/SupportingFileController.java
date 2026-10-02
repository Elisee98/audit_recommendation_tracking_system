package com.rra.evidence.controller;

import java.io.IOException;
import java.util.Map;

import com.rra.evidence.security.CurrentUser;
import com.rra.evidence.service.SupportingFileService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
}
