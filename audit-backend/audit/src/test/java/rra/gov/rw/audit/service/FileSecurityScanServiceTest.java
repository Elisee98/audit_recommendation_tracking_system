package rra.gov.rw.audit.service;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileSecurityScanServiceTest {

    private final FileSecurityScanService scanner = new FileSecurityScanService();

    private static MockMultipartFile file(String name, byte[] content) {
        return new MockMultipartFile("files", name, "application/octet-stream", content);
    }

    @Test
    void acceptsBenignPdf() {
        byte[] content = "%PDF-1.7\n1 0 obj<<>>endobj\ntrailer\n%%EOF".getBytes(StandardCharsets.US_ASCII);
        assertDoesNotThrow(() -> scanner.scan(file("audit-report.pdf", content)));
    }

    @Test
    void acceptsAnyExtension() {
        byte[] content = "plain text content that is totally benign and safe".getBytes(StandardCharsets.US_ASCII);
        assertDoesNotThrow(() -> scanner.scan(file("data.xyz", content)));
        assertDoesNotThrow(() -> scanner.scan(file("notes.any", content)));
        assertDoesNotThrow(() -> scanner.scan(file("scanme", content)));
    }

    @Test
    void acceptsBenignZipWithoutMagicRestriction() {
        byte[] content = "PK\u0003\u0004 custom archive containing documents".getBytes(StandardCharsets.ISO_8859_1);
        assertDoesNotThrow(() -> scanner.scan(file("bundle.zip", content)));
    }

    @Test
    void rejectsEmptyFile() {
        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> scanner.scan(file("empty.txt", new byte[0])));
        assertTrue(ex.getMessage().toLowerCase().contains("empty"));
    }

    @Test
    void rejectsPathTraversalFileName() {
        byte[] content = "safe body".getBytes(StandardCharsets.US_ASCII);
        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> scanner.scan(file("../evil.txt", content)));
        assertTrue(ex.getMessage().toLowerCase().contains("path"));
    }

    @Test
    void rejectsWindowsExeDisguisedAsText() {
        byte[] content = new byte[128];
        content[0] = 0x4D;
        content[1] = 0x5A;
        content[2] = 0x00;
        content[3] = 0x00;
        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> scanner.scan(file("document.txt", content)));
        assertTrue(ex.getMessage().toLowerCase().contains("executable"));
    }

    @Test
    void rejectsLinuxElf() {
        byte[] content = new byte[128];
        content[0] = 0x7F;
        content[1] = 'E';
        content[2] = 'L';
        content[3] = 'F';
        assertThrows(RuntimeException.class, () -> scanner.scan(file("tool.bin", content)));
    }

    @Test
    void rejectsEicarSignature() {
        String eicar = "X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*";
        byte[] content = eicar.getBytes(StandardCharsets.US_ASCII);
        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> scanner.scan(file("test.txt", content)));
        assertTrue(ex.getMessage().toLowerCase().contains("malware"));
    }

    @Test
    void rejectsWebshellPayload() {
        byte[] content = "<?php system($_GET['cmd']); ?>".getBytes(StandardCharsets.US_ASCII);
        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> scanner.scan(file("report.php", content)));
        assertTrue(ex.getMessage().toLowerCase().contains("malware"));
    }

    @Test
    void rejectsEmbeddedPowershellEncodedCommand() {
        byte[] content = "document body\npowershell -EncodedCommand SQBFAFgA\nmore body".getBytes(StandardCharsets.US_ASCII);
        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> scanner.scan(file("notes.docx", content)));
        assertTrue(ex.getMessage().toLowerCase().contains("malware"));
    }
}
