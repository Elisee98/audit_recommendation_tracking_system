package com.rra.evidence;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;

import com.rra.evidence.service.FileSecurityScanService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class FileSecurityScanServiceTest {

    private final FileSecurityScanService scanner = new FileSecurityScanService();

    @Test
    void rejectsEicarSignature() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "eicar.txt", "text/plain",
                "X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*"
                        .getBytes(StandardCharsets.US_ASCII));

        assertThrows(IllegalArgumentException.class, () -> scanner.scan(file));
    }

    @Test
    void acceptsOrdinaryTextFile() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "notes.txt", "text/plain", "audit notes".getBytes(StandardCharsets.UTF_8));

        assertDoesNotThrow(() -> scanner.scan(file));
    }
}