package com.rra.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.rra.report.client.AuditClient;
import com.rra.report.exception.AuditServiceUnavailableException;
import com.rra.report.service.ReportExporter;
import com.rra.report.service.ReportExportEnricher;
import com.rra.report.service.ReportService;
import java.lang.reflect.Field;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.ResourceAccessException;

class AuditClientUnavailableTest {

    private ReportService serviceWithFailingClient() throws Exception {
        AuditClient failing = mock(AuditClient.class);
        when(failing.fetchAll(anyString())).thenThrow(new AuditServiceUnavailableException("down"));
        when(failing.fetchByDepartment(any(), anyString())).thenThrow(new AuditServiceUnavailableException("down"));
        ReportService service = new ReportService(mock(com.rra.report.repository.ReportRepository.class),
                failing, mock(ReportExporter.class), mock(ReportExportEnricher.class));
        Field statsField = ReportService.class.getDeclaredField("auditClient");
        statsField.setAccessible(true);
        statsField.set(service, failing);
        return service;
    }

    @Test
    void statsSurfacesUnavailableInsteadOfEmpty() throws Exception {
        ReportService service = serviceWithFailingClient();
        AuditServiceUnavailableException ex = assertThrows(AuditServiceUnavailableException.class,
                () -> service.stats("token", null, false, null));
        assertEquals("down", ex.getMessage());
    }

    @Test
    void exportsSurfaceUnavailableInsteadOfEmpty() throws Exception {
        ReportService service = serviceWithFailingClient();
        assertThrows(AuditServiceUnavailableException.class,
                () -> service.exportExcel(null, "ALL", "CREATED", "DESC", null, null, null, false, "token"));
        assertThrows(AuditServiceUnavailableException.class,
                () -> service.exportPdf(null, "ALL", "CREATED", "DESC", null, null, null, false, "token"));
    }

    @Test
    void auditClientWrapsTransportFailure() {
        org.springframework.web.client.RestTemplate restTemplate = mock(org.springframework.web.client.RestTemplate.class);
        when(restTemplate.exchange(anyString(), any(org.springframework.http.HttpMethod.class),
                any(org.springframework.http.HttpEntity.class),
                any(org.springframework.core.ParameterizedTypeReference.class)))
                .thenThrow(new ResourceAccessException("connection refused"));
        AuditClient client = new AuditClient(restTemplate);
        assertThrows(AuditServiceUnavailableException.class, () -> client.fetchAll("Bearer abc"));
    }
}
