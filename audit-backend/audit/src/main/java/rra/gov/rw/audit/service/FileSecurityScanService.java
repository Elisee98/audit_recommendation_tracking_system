package rra.gov.rw.audit.service;

import rra.gov.rw.audit.exception.BusinessRuleException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.util.Locale;

/**
 * Content-based malware scanner for uploaded supporting files.
 *
 * <p>The scan inspects the actual byte content of a file and NEVER restricts based on
 * file extension or declared MIME type — any document, image, archive or text format is
 * accepted as long as its content is not flagged as malicious. This keeps the system
 * permissive for the wide range of extensions used in an audit (pdf, docx, xlsx, csv,
 * jpg, png, zip, msg, txt, …) while still blocking obvious malware vectors:</p>
 *
 * <ul>
 *   <li>Empty files are rejected.</li>
 *   <li>File names containing a path or null bytes are rejected (path traversal).</li>
 *   <li>Executable program code (Windows PE, Linux ELF, macOS Mach-O) detected by its
 *       magic bytes is rejected regardless of the claimed extension (a "text" file whose
 *       content is an executable is blocked).</li>
 *   <li>The EICAR anti-malware test signature is rejected.</li>
 *   <li>Well-known script-smuggling / webshell payloads embedded in documents are rejected.</li>
 * </ul>
 *
 * <p>Only the first {@link #MAX_SCAN_BYTES} of a file are scanned so huge files do not
 * exhaust memory.</p>
 */
@Service
public class FileSecurityScanService {

    /** Scan the first 1 MiB of each file — sufficient for magic bytes and common payload signatures. */
    private static final int MAX_SCAN_BYTES = 1024 * 1024;

    /** Standard EICAR anti-malware test string. */
    private static final byte[] EICAR_SIGNATURE =
            "X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*"
                    .getBytes(StandardCharsets.US_ASCII);

    /**
     * Scans a file for malware. Throws a {@link BusinessRuleException} with a human-readable
     * message when the file must be rejected; otherwise returns normally.
     *
     * @param file the uploaded file to scan
     */
    public void scan(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessRuleException("A supporting file is required and cannot be empty");
        }
        String originalFilename = file.getOriginalFilename();
        validateFileName(originalFilename);

        byte[] head = readHead(file);

        if (isExecutableProgram(head)) {
            throw new BusinessRuleException(
                    "Blocked: \"" + originalFilename + "\" contains executable program code and is not allowed.");
        }
        if (containsBytes(head, EICAR_SIGNATURE)) {
            throw new BusinessRuleException(
                    "Blocked: \"" + originalFilename + "\" matched a known malware signature (EICAR test file).");
        }
        String payload = findDangerousPayload(head);
        if (payload != null) {
            throw new BusinessRuleException(
                    "Blocked: \"" + originalFilename + "\" contains a potential malware payload (" + payload + ").");
        }
    }

    private void validateFileName(String originalFilename) {
        if (originalFilename == null || originalFilename.trim().isEmpty()) {
            throw new BusinessRuleException("A supporting file must have a file name.");
        }
        if (originalFilename.indexOf('\u0000') >= 0) {
            throw new BusinessRuleException("File name contains invalid characters.");
        }
        String baseName = Paths.get(originalFilename).getFileName().toString();
        if (!baseName.equals(originalFilename)) {
            throw new BusinessRuleException("File name must not contain path information.");
        }
    }

    /** Reads up to MAX_SCAN_BYTES of the file content into memory for inspection. */
    private byte[] readHead(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int total = 0;
            int n;
            while (total < MAX_SCAN_BYTES
                    && (n = in.read(chunk, 0, Math.min(chunk.length, MAX_SCAN_BYTES - total))) != -1) {
                buffer.write(chunk, 0, n);
                total += n;
            }
            return buffer.toByteArray();
        } catch (IOException e) {
            throw new BusinessRuleException("Could not read the file for the security scan. Please try again.", e);
        }
    }

    /** Detects executable program formats by magic bytes: Windows PE (MZ), Linux ELF, macOS Mach-O. */
    private boolean isExecutableProgram(byte[] head) {
        if (head.length < 4) {
            return false;
        }
        if (head[0] == 0x4D && head[1] == 0x5A) {
            return true;
        }
        if (head[0] == 0x7F && head[1] == 'E' && head[2] == 'L' && head[3] == 'F') {
            return true;
        }
        int b0 = head[0] & 0xFF;
        int b1 = head[1] & 0xFF;
        int b2 = head[2] & 0xFF;
        int b3 = head[3] & 0xFF;
        return (b0 == 0xFE && b1 == 0xED && b2 == 0xFA && (b3 == 0xCE || b3 == 0xCF))
                || (b0 == 0xCE && b1 == 0xFA && b2 == 0xED && b3 == 0xFE)
                || (b0 == 0xCF && b1 == 0xFA && b2 == 0xED && b3 == 0xFE)
                || (b0 == 0xCA && b1 == 0xFE && b2 == 0xBA && b3 == 0xBE);
    }

    /** Detects common script-smuggling / webshell payloads embedded in passive documents. */
    private String findDangerousPayload(byte[] head) {
        String lower = new String(head, StandardCharsets.ISO_8859_1).toLowerCase(Locale.ROOT);
        String[] signatures = {
                "powershell -encodedcommand",
                "powershell -enc ",
                "powershell.exe downloadstring",
                "powershell downloadstring",
                "mshta javascript:",
                "certutil -urlcache",
                "wscript.shell",
                "rundll32 javascript",
                "javascript:document.write",
                "<script>eval(",
                "<?php eval(",
                "<?php system(",
                "<?php passthru(",
        };
        for (String signature : signatures) {
            if (lower.contains(signature)) {
                return signature.trim();
            }
        }
        return null;
    }

    private static boolean containsBytes(byte[] data, byte[] pattern) {
        if (pattern.length == 0 || data.length < pattern.length) {
            return false;
        }
        for (int i = 0; i <= data.length - pattern.length; i++) {
            boolean match = true;
            for (int j = 0; j < pattern.length; j++) {
                if (data[i + j] != pattern[j]) {
                    match = false;
                    break;
                }
            }
            if (match) {
                return true;
            }
        }
        return false;
    }
}
