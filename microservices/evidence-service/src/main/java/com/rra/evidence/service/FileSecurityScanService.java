package com.rra.evidence.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class FileSecurityScanService {

    private static final int MAX_SCAN_BYTES = 1024 * 1024;
    private static final byte[] EICAR_SIGNATURE =
            "X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*"
                    .getBytes(StandardCharsets.US_ASCII);

    public void scan(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("A file is required and cannot be empty");
        }
        String name = file.getOriginalFilename();
        validateFileName(name);
        byte[] head = readHead(file);
        if (isExecutable(head)) {
            throw new IllegalArgumentException("Blocked: executable program content is not allowed");
        }
        if (containsBytes(head, EICAR_SIGNATURE)) {
            throw new IllegalArgumentException("Blocked: file matched the EICAR test signature");
        }
        String payload = findDangerousPayload(head);
        if (payload != null) {
            throw new IllegalArgumentException("Blocked: potential malware payload (" + payload + ")");
        }
    }

    private void validateFileName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("A file must have a file name");
        }
        if (name.indexOf('\u0000') >= 0 || !Paths.get(name).getFileName().toString().equals(name)) {
            throw new IllegalArgumentException("File name must not contain path information");
        }
    }

    private byte[] readHead(MultipartFile file) {
        try (InputStream input = file.getInputStream()) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int total = 0;
            int read;
            while (total < MAX_SCAN_BYTES
                    && (read = input.read(buffer, 0, Math.min(buffer.length, MAX_SCAN_BYTES - total))) != -1) {
                output.write(buffer, 0, read);
                total += read;
            }
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalArgumentException("Could not read file for security scan", exception);
        }
    }

    private boolean isExecutable(byte[] bytes) {
        if (bytes.length < 4) return false;
        if (bytes[0] == 'M' && bytes[1] == 'Z') return true;
        if (bytes[0] == 0x7F && bytes[1] == 'E' && bytes[2] == 'L' && bytes[3] == 'F') return true;
        return (bytes[0] & 0xFF) == 0xCA && (bytes[1] & 0xFF) == 0xFE
                && (bytes[2] & 0xFF) == 0xBA && (bytes[3] & 0xFF) == 0xBE;
    }

    private String findDangerousPayload(byte[] bytes) {
        String content = new String(bytes, StandardCharsets.ISO_8859_1).toLowerCase(Locale.ROOT);
        String[] signatures = {"powershell -encodedcommand", "powershell -enc ", "downloadstring",
                "wscript.shell", "rundll32 javascript", "<script>eval(", "<?php eval(", "<?php system("};
        for (String signature : signatures) {
            if (content.contains(signature)) return signature;
        }
        return null;
    }

    private boolean containsBytes(byte[] data, byte[] pattern) {
        for (int i = 0; i <= data.length - pattern.length; i++) {
            boolean match = true;
            for (int j = 0; j < pattern.length; j++) {
                if (data[i + j] != pattern[j]) { match = false; break; }
            }
            if (match) return true;
        }
        return false;
    }
}
