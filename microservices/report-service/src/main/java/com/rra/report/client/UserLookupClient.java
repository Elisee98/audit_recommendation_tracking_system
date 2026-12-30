package com.rra.report.client;

import java.util.List;
import java.util.Map;

import com.rra.report.exception.ReportExportDataUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/**
 * Read-only identity lookup against auth-service for the Summary Matrix.
 * JWT carries only role + department, so subUnit (unit scope) is resolved
 * here from the verified user record — never from URL/query/body input.
 */
@Component
public class UserLookupClient {

    private static final Logger log = LoggerFactory.getLogger(UserLookupClient.class);

    private final RestTemplate restTemplate;

    @Value("${report.auth-service.base-url:lb://auth-service}")
    private String authServiceBaseUrl;

    public UserLookupClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    /** Full auth-service user map, or null when unknown/unreachable (fail-closed). */
    public Map<String, Object> findByEmail(String email, String authToken) {
        try {
            ResponseEntity<Map> resp = restTemplate.exchange(
                    authServiceBaseUrl + "/api/users/service/email/{email}",
                    HttpMethod.GET,
                    new HttpEntity<>(headers(authToken)),
                    Map.class,
                    email);
            if (resp.getStatusCode().is2xxSuccessful()) return resp.getBody();
            return null;
        } catch (Exception e) {
            log.warn("User lookup failed for {}: {}", email, e.getMessage());
            return null;
        }
    }

    public Map<String, Object> findByEmailForExport(String email, String authToken) {
        try {
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                    authServiceBaseUrl + "/api/users/service/email/{email}",
                    HttpMethod.GET,
                    new HttpEntity<>(headers(authToken)),
                    new ParameterizedTypeReference<>() {},
                    email);
            return response.getBody();
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().value() == 404) {
                return null;
            }
            if (e.getStatusCode().value() == 403 || e.getStatusCode().value() == 401) {
                throw new AccessDeniedException(
                        "You are not authorized to resolve staff names for this export.", e);
            }
            throw new ReportExportDataUnavailableException(
                    "Staff names could not be loaded for the report export.", e);
        } catch (RestClientException e) {
            throw new ReportExportDataUnavailableException(
                    "The authentication service is unavailable while resolving staff names.", e);
        }
    }

    public List<Map<String, Object>> findUsersByRoleForExport(String role, String authToken) {
        try {
            ResponseEntity<List<Map<String, Object>>> response = restTemplate.exchange(
                    authServiceBaseUrl + "/api/users/service/role/{role}",
                    HttpMethod.GET,
                    new HttpEntity<>(headers(authToken)),
                    new ParameterizedTypeReference<>() {},
                    role);
            return response.getBody() == null ? List.of() : response.getBody();
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().value() == 403 || e.getStatusCode().value() == 401) {
                throw new AccessDeniedException(
                        "You are not authorized to resolve department leadership for this export.", e);
            }
            throw new ReportExportDataUnavailableException(
                    "Department leadership could not be loaded for the report export.", e);
        } catch (RestClientException e) {
            throw new ReportExportDataUnavailableException(
                    "The authentication service is unavailable while resolving department leadership.", e);
        }
    }

    private HttpHeaders headers(String authToken) {
        HttpHeaders headers = new HttpHeaders();
        if (authToken != null && !authToken.isBlank()) {
            headers.setBearerAuth(authToken.replace("Bearer ", ""));
        }
        return headers;
    }
}
