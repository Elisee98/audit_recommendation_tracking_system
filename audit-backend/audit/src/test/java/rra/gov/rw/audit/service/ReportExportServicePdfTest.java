package rra.gov.rw.audit.service;

import com.itextpdf.text.pdf.PdfReader;
import com.itextpdf.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static rra.gov.rw.audit.service.ReportExportTestFixtures.USER_EMAIL;
import static rra.gov.rw.audit.service.ReportExportTestFixtures.recommendations;

@ExtendWith(MockitoExtension.class)
class ReportExportServicePdfTest {

    @Mock
    private AuditRecommendationService auditRecommendationService;

    @InjectMocks
    private ReportExportService reportExportService;

    @Test
    void exportToPdfProducesCompleteReadableDocumentWithExpectedContent() throws Exception {
        when(auditRecommendationService.getAllRecommendations(USER_EMAIL))
                .thenReturn(recommendations());

        byte[] pdf = reportExportService.exportToPDF(
                null, USER_EMAIL, "ALL", "CREATED", "ASC", null, null);

        String signature = new String(pdf, 0, 5, StandardCharsets.US_ASCII);
        String completedDocument = new String(pdf, StandardCharsets.ISO_8859_1).trim();
        PdfReader reader = new PdfReader(pdf);
        try {
            StringBuilder extractedText = new StringBuilder();
            for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                extractedText.append(PdfTextExtractor.getTextFromPage(reader, page));
            }
            String normalizedText = extractedText.toString().replaceAll("\\s+", " ");

            assertAll(
                    () -> assertEquals("%PDF-", signature),
                    () -> assertTrue(reader.getNumberOfPages() >= 1),
                    () -> assertTrue(normalizedText.contains("Audit Recommendation Tracking System")),
                    () -> assertTrue(normalizedText.contains("Recommendation register")),
                    () -> assertTrue(normalizedText.contains("REC-001")),
                    () -> assertTrue(completedDocument.endsWith("%%EOF"))
            );
        } finally {
            reader.close();
        }

        verify(auditRecommendationService).getAllRecommendations(USER_EMAIL);
    }
}
