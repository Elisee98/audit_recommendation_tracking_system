package auca.ac.rw.audit.service;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Disabled("Integration test — requires a live PostgreSQL instance with seeded users. Run manually.")
class ReportExportServiceExcelTest {

    @Autowired
    private ReportExportService reportExportService;

    @Test
    void exportToExcel_producesBytes() throws Exception {
        byte[] excel = reportExportService.exportToExcel(
                null, "admin@rra.gov.rw", "ALL", "CREATED", "DESC", null, null);
        assertTrue(excel != null && excel.length > 1000, "Excel should not be empty");
    }
}
