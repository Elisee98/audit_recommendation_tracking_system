package auca.ac.rw.audit.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class ReportExportServicePdfTest {

    @Autowired
    private ReportExportService reportExportService;

    @Test
    void exportToPDF_producesBytes() throws Exception {
        byte[] pdf = reportExportService.exportToPDF(
                null, "admin@rra.gov.rw", "ALL", "CREATED", "DESC", null, null);
        assertTrue(pdf != null && pdf.length > 1000, "PDF should not be empty");
    }
}
