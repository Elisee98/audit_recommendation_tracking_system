package rra.gov.rw.audit.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import rra.gov.rw.audit.model.User;
import rra.gov.rw.audit.repository.UserRepository;
import rra.gov.rw.audit.util.PermissionUtil;

/** Application service for the ADMIN-only outbound-mail connectivity probe. */
@Service
@RequiredArgsConstructor
@Slf4j
public class AdminMailDiagnosticsService {

    private static final String USER_NOT_FOUND_MESSAGE =
            "Authenticated user could not be resolved";
    private static final String FORBIDDEN_MESSAGE =
            "Only ADMIN can run the mail self-test";
    private static final String NO_EMAIL_MESSAGE =
            "Your account has no email address configured";
    private static final String DISABLED_MESSAGE =
            "Email delivery is currently disabled (MAIL_ENABLED=false). "
                    + "Enable it with valid SMTP settings, then retry.";
    private static final String SENT_MESSAGE =
            "Test email accepted by the mail server. Check your inbox (and spam folder).";
    private static final String FAILED_MESSAGE =
            "The mail server did not accept the test email. "
                    + "Verify MAIL_USERNAME, MAIL_PASSWORD and MAIL_FROM are valid and that "
                    + "the FROM address is an approved sender. See backend logs.";

    private final UserRepository userRepository;
    private final EmailService emailService;

    public MailSelfTestResult runSelfTest(String authenticatedEmail) {
        User admin = userRepository.findByEmailIgnoreCase(authenticatedEmail).orElse(null);
        if (admin == null || Boolean.TRUE.equals(admin.getIsDeleted())) {
            return MailSelfTestResult.error(Outcome.USER_NOT_FOUND, USER_NOT_FOUND_MESSAGE);
        }
        if (!PermissionUtil.isAdmin(admin)) {
            return MailSelfTestResult.error(Outcome.FORBIDDEN, FORBIDDEN_MESSAGE);
        }

        String recipient = admin.getEmail();
        if (recipient == null || recipient.isBlank()) {
            return MailSelfTestResult.error(Outcome.NO_EMAIL, NO_EMAIL_MESSAGE);
        }

        if (!emailService.isMailEnabled()) {
            log.info("Mail self-test requested by {} but delivery is disabled", authenticatedEmail);
            return MailSelfTestResult.delivery(
                    Outcome.DISABLED, recipient, false, "DISABLED", DISABLED_MESSAGE);
        }

        boolean sent = emailService.sendTestEmail(recipient);
        return sent
                ? MailSelfTestResult.delivery(Outcome.SENT, recipient, true, "SENT", SENT_MESSAGE)
                : MailSelfTestResult.delivery(Outcome.FAILED, recipient, false, "FAILED", FAILED_MESSAGE);
    }

    public enum Outcome {
        USER_NOT_FOUND,
        FORBIDDEN,
        NO_EMAIL,
        DISABLED,
        SENT,
        FAILED
    }

    public record MailSelfTestResult(
            Outcome outcome,
            String recipient,
            boolean sent,
            String status,
            String message) {

        private static MailSelfTestResult error(Outcome outcome, String message) {
            return new MailSelfTestResult(outcome, null, false, null, message);
        }

        private static MailSelfTestResult delivery(
                Outcome outcome, String recipient, boolean sent, String status, String message) {
            return new MailSelfTestResult(outcome, recipient, sent, status, message);
        }
    }
}
