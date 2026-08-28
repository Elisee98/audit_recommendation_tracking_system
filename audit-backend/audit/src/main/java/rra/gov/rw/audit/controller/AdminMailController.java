package rra.gov.rw.audit.controller;

import rra.gov.rw.audit.dto.ApiError;
import rra.gov.rw.audit.dto.MailSelfTestResponse;
import rra.gov.rw.audit.security.CurrentUser;
import rra.gov.rw.audit.service.AdminMailDiagnosticsService;
import rra.gov.rw.audit.service.AdminMailDiagnosticsService.MailSelfTestResult;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * ADMIN-only mail diagnostics.
 *
 * Security properties:
 *   - Requires a valid JWT (same filter chain as every other business endpoint).
 *   - Role is re-checked server-side against the database (never trusted from the client).
 *   - The probe is ALWAYS addressed to the logged-in ADMIN's own account email —
 *     the endpoint accepts no recipient input, so it cannot be abused as an open relay.
 *   - Responses contain only generic status text; SMTP host/credentials/exception
 *     details stay in server-side logs.
 */
@RestController
@RequestMapping("/api/admin/mail")
@RequiredArgsConstructor
public class AdminMailController {

    private final AdminMailDiagnosticsService mailDiagnosticsService;

    /** Send a configuration-test email to the logged-in ADMIN's own verified address. */
    @PostMapping("/test")
    public ResponseEntity<?> sendSelfTest(@CurrentUser String userEmail) {
        MailSelfTestResult result = mailDiagnosticsService.runSelfTest(userEmail);
        return switch (result.outcome()) {
            case USER_NOT_FOUND -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiError(result.message()));
            case FORBIDDEN -> ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new ApiError(result.message()));
            case NO_EMAIL -> ResponseEntity.badRequest()
                    .body(new ApiError(result.message()));
            case DISABLED, SENT, FAILED -> ResponseEntity.ok(new MailSelfTestResponse(
                    result.recipient(), result.sent(), result.status(), result.message()));
        };
    }
}
