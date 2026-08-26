package rra.gov.rw.audit.service;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static rra.gov.rw.audit.service.ReportExportTestFixtures.USER_EMAIL;
import static rra.gov.rw.audit.service.ReportExportTestFixtures.recommendations;

@ExtendWith(MockitoExtension.class)
class ReportExportServiceExcelTest {

    @Mock
    private AuditRecommendationService auditRecommendationService;

    @InjectMocks
    private ReportExportService reportExportService;

    @Test
    void exportToExcelProducesReadableWorkbookWithExpectedHeadersAndRows() throws Exception {
        when(auditRecommendationService.getAllRecommendations(USER_EMAIL))
                .thenReturn(recommendations());

        byte[] excel = reportExportService.exportToExcel(
                null, USER_EMAIL, "ALL", "CREATED", "ASC", null, null);

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(excel))) {
            assertEquals(1, workbook.getNumberOfSheets());
            XSSFSheet sheet = workbook.getSheet("ARTS Report");
            assertNotNull(sheet);

            Row header = sheet.getRow(5);
            String[] expectedHeaders = {
                    "#", "Ref No", "Finding Title", "Recommendation",
                    "Department", "Audit Type", "Implementation Status",
                    "Initial Deadline", "Current Deadline", "Actual Date",
                    "Risk Flag", "Created"
            };
            for (int column = 0; column < expectedHeaders.length; column++) {
                assertEquals(expectedHeaders[column], header.getCell(column).getStringCellValue());
            }

            assertEquals(7, sheet.getLastRowNum());
            assertEquals("REC-001", sheet.getRow(6).getCell(1).getStringCellValue());
            assertEquals("Access review overdue", sheet.getRow(6).getCell(2).getStringCellValue());
            assertEquals("REC-002", sheet.getRow(7).getCell(1).getStringCellValue());
            assertEquals("Reconcile privileged accounts", sheet.getRow(7).getCell(3).getStringCellValue());
        }

        verify(auditRecommendationService).getAllRecommendations(USER_EMAIL);
    }
}
