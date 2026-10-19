package com.rra.audit.logging;

import static org.assertj.core.api.Assertions.assertThat;

import com.rra.common.logging.ApiErrorResponse;
import com.rra.audit.exception.BusinessRuleException;
import com.rra.audit.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Locks the error-mapping contract: authorization failures must surface as 403,
 * missing resources as 404 and bad input as 400 — never a blanket 500.
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest request =
            new MockHttpServletRequest("GET", "/api/audit-recommendations/1");

    @Test
    void accessDeniedMapsTo403() {
        ResponseEntity<ApiErrorResponse> response = handler.handleAccessDenied(
                new AccessDeniedException("You do not have permission to view this recommendation"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getErrorCode()).isEqualTo("FORBIDDEN");
        assertThat(response.getBody().getMessage())
                .isEqualTo("You do not have permission to view this recommendation");
    }

    @Test
    void businessRulePermissionMessageMapsTo403() {
        ResponseEntity<ApiErrorResponse> response = handler.handleBusinessRule(
                new BusinessRuleException("You do not have permission to delete recommendations"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody().getErrorCode()).isEqualTo("FORBIDDEN");
    }

    @Test
    void businessRuleValidationMessageStillMapsTo400() {
        ResponseEntity<ApiErrorResponse> response = handler.handleBusinessRule(
                new BusinessRuleException("Responsible department must be specified"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().getErrorCode()).isEqualTo("BAD_REQUEST");
    }

    @Test
    void resourceNotFoundMapsTo404() {
        ResponseEntity<ApiErrorResponse> response = handler.handleResourceNotFound(
                new ResourceNotFoundException("Recommendation not found with id: 9"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().getErrorCode()).isEqualTo("NOT_FOUND");
    }

    @Test
    void unknownRouteMapsTo404() {
        ResponseEntity<ApiErrorResponse> response = handler.handleNoResource(
                new NoResourceFoundException(HttpMethod.GET, "/api/does-not-exist"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void plainPermissionMessageFallingThroughToGenericHandlerMapsTo403() {
        ResponseEntity<ApiErrorResponse> response = handler.handleException(
                new RuntimeException("You do not have permission to update workflow status"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void genuineServerFaultStays500() {
        ResponseEntity<ApiErrorResponse> response = handler.handleException(
                new RuntimeException("Unexpected null pointer while computing aggregates"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().getErrorCode()).isEqualTo("INTERNAL_ERROR");
    }
}