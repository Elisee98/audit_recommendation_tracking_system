package rra.gov.rw.audit.service;

import rra.gov.rw.audit.exception.BusinessRuleException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import jakarta.mail.internet.MimeMessage;

import java.util.concurrent.CompletableFuture;

@Service

@RequiredArgsConstructor
@Slf4j
public class EmailService {
    private final JavaMailSender mailSender;
    @org.springframework.beans.factory.annotation.Value("${app.mail.from}")
    private String fromAddress;
    @org.springframework.beans.factory.annotation.Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    // ── Shared HTML shell ──────────────────────────────────────────────────

    private String wrapHtml(String headerTitle, String bodyContent, String footerNote) {
        return "<!DOCTYPE html><html lang='en'><head><meta charset='UTF-8'>" +
               "<meta name='viewport' content='width=device-width,initial-scale=1'>" +
               "<title>" + headerTitle + "</title></head>" +
               "<body style='margin:0;padding:0;background:#f0f4f8;font-family:\"Segoe UI\",Roboto,Arial,sans-serif;'>" +
               "<table width='100%' cellpadding='0' cellspacing='0' style='background:#f0f4f8;padding:32px 16px;'>" +
               "<tr><td align='center'>" +
               "<table width='100%' style='max-width:560px;background:#ffffff;border-radius:12px;" +
               "overflow:hidden;box-shadow:0 4px 20px rgba(0,0,0,.10);'>" +

               // ── Header ──
               "<tr><td style='background:linear-gradient(135deg,#0a2e5c 0%,#1565c0 100%);" +
               "padding:28px 36px;'>" +
               "<p style='margin:0 0 6px;font-size:0.72rem;font-weight:600;letter-spacing:0.12em;" +
               "text-transform:uppercase;color:#90caf9;'>Rwanda Revenue Authority</p>" +
               "<h1 style='margin:0;font-size:1.15rem;font-weight:700;color:#ffffff;line-height:1.3;'>" +
               headerTitle + "</h1>" +
               "<p style='margin:5px 0 0;font-size:0.75rem;color:#90caf9;'>Audit Recommendation Tracking System (ARTS)</p>" +
               "</td></tr>" +

               // ── Body ──
               "<tr><td style='padding:32px 36px;'>" +
               bodyContent +
               "</td></tr>" +

               // ── Footer ──
               "<tr><td style='background:#f8fafc;border-top:1px solid #e2e8f0;padding:18px 36px;'>" +
               "<p style='margin:0;font-size:0.72rem;color:#94a3b8;line-height:1.6;'>" +
               (footerNote != null && !footerNote.isEmpty() ? footerNote + "<br><br>" : "") +
               "This is an automated message from the ARTS system. Do not reply to this email.<br>" +
               "Rwanda Revenue Authority — Internal Audit &amp; Integrity Department" +
               "</p></td></tr>" +

               "</table></td></tr></table></body></html>";
    }

    private String bodyText(String text) {
        return "<p style='margin:0 0 16px;font-size:0.9rem;color:#334155;line-height:1.65;'>" + text + "</p>";
    }

    private String bodyLabel(String label) {
        return "<p style='margin:0 0 4px;font-size:0.68rem;font-weight:700;text-transform:uppercase;" +
               "letter-spacing:0.07em;color:#94a3b8;'>" + label + "</p>";
    }

    private String bodyValue(String value) {
        return "<p style='margin:0 0 16px;font-size:0.88rem;color:#1e293b;font-weight:600;'>" + value + "</p>";
    }

    private String divider() {
        return "<hr style='border:none;border-top:1px solid #e2e8f0;margin:20px 0;'>";
    }

    private String callToAction(String label) {
        return "<div style='margin:24px 0 0;'>" +
               "<p style='margin:0 0 12px;font-size:0.85rem;color:#64748b;'>" +
               "Log in to the ARTS system to view full details and take action.</p>" +
               "<a href='#' style='display:inline-block;padding:11px 24px;background:#1565c0;color:#ffffff;" +
               "text-decoration:none;border-radius:8px;font-size:0.88rem;font-weight:700;'>" + label + "</a>" +
               "</div>";
    }

    // ── Public senders ─────────────────────────────────────────────────────

    /** Whether outbound SMTP delivery is currently switched on (app.mail.enabled). */
    public boolean isMailEnabled() {
        return mailEnabled;
    }

    /** Generic plain-body email — converts to styled HTML automatically. */
    @Async
    public void sendEmail(String to, String subject, String body) {
        String html = wrapHtml(
            subject,
            bodyText(body.replace("\n", "<br>")) + callToAction("Open ARTS"),
            null
        );
        boolean sent = sendRawHtml(to, subject, html);
        if (sent) {
            log.info("Email sent to: {}", to);
        }
    }

    /**
     * Structured notification email with recipient name + message.
     * Completes with the ACTUAL SMTP outcome so callers can record a truthful
     * {@code emailSent} flag; never throws — failures are logged server-side only
     * (no SMTP details are propagated to API responses).
     */
    @Async
    public CompletableFuture<Boolean> sendNotificationEmail(String recipientEmail, String recipientName, String title, String message) {
        try {
            String name = recipientName != null && !recipientName.isEmpty() ? recipientName : "User";
            String html = wrapHtml(
                title,
                bodyText("Dear <strong>" + name + "</strong>,") +
                bodyText(message) +
                divider() +
                callToAction("View in ARTS"),
                "You are receiving this because you have an active role in this audit recommendation."
            );
            boolean sent = sendRawHtml(recipientEmail, "ARTS: " + title, html);
            if (sent) {
                log.info("Notification email sent to: {}", recipientEmail);
            }
            return CompletableFuture.completedFuture(sent);
        } catch (Exception e) {
            logMailFailure("Notification email failed", recipientEmail, e);
            return CompletableFuture.completedFuture(false);
        }
    }

    /** Password-reset / temporary password email. Throws a SANITIZED exception on failure. */
    public void sendTempPasswordEmail(String to, String tempPassword) {
        String html = wrapHtml(
            "Temporary Password",
            bodyText("A temporary password has been generated for your account.") +
            "<div style='background:#f0f4ff;border:1px solid #c5d0e8;border-radius:8px;" +
            "padding:18px 24px;margin:0 0 20px;text-align:center;'>" +
            "<p style='margin:0 0 6px;font-size:0.72rem;font-weight:700;text-transform:uppercase;" +
            "letter-spacing:0.1em;color:#64748b;'>Your temporary password</p>" +
            "<p style='margin:0;font-size:1.6rem;font-weight:700;letter-spacing:4px;color:#1a3557;" +
            "font-family:monospace;'>" + tempPassword + "</p>" +
            "</div>" +
            bodyText("Please log in immediately and change your password from the <strong>Settings</strong> page."),
            "For security, this password should only be used once."
        );
        boolean sent;
        try {
            sent = sendRawHtml(to, "Temporary Password — RRA ARTS", html);
        } catch (Exception e) {
            logMailFailure("Temporary-password email failed", to, e);
            throw new BusinessRuleException("Unable to deliver the temporary password email. Please verify SMTP settings or contact an administrator.");
        }
        if (!sent) {
            throw new BusinessRuleException("Unable to deliver the temporary password email. Please verify SMTP settings or contact an administrator.");
        }
        log.info("Temp password email sent to: {}", to);
    }

    /**
     * OTP login verification email. SYNCHRONOUS on purpose: the caller must know
     * whether the code was actually dispatched before telling the user "check your
     * inbox" — otherwise OTP users would be silently locked out on SMTP failure.
     * Returns the real delivery result; failures are logged server-side only.
     */
    public boolean sendOtpEmail(String to, String otp) {
        try {
            String html = wrapHtml(
                "Login Verification Code",
                bodyText("Use the code below to complete your login. It expires in <strong>5 minutes</strong>.") +
                "<div style='background:#f0f4ff;border:1px solid #c5d0e8;border-radius:10px;" +
                "padding:22px 24px;text-align:center;margin:0 0 20px;'>" +
                "<p style='margin:0 0 8px;font-size:0.72rem;font-weight:700;text-transform:uppercase;" +
                "letter-spacing:0.12em;color:#64748b;'>Verification Code</p>" +
                "<p style='margin:0;font-size:2.4rem;font-weight:700;letter-spacing:12px;color:#0a2e5c;" +
                "font-family:monospace;'>" + otp + "</p>" +
                "</div>" +
                bodyText("<span style='color:#64748b;font-size:0.85rem;'>" +
                "If you did not attempt to log in, please ignore this email or contact your administrator.</span>"),
                null
            );
            boolean sent = sendRawHtml(to, "Your ARTS Login Verification Code", html);
            if (sent) {
                log.info("OTP email sent to: {}", to);
            }
            return sent;
        } catch (Exception e) {
            logMailFailure("OTP email failed", to, e);
            return false;
        }
    }

    /** ADMIN-only connectivity probe used by /api/admin/mail/test. Returns true iff accepted by the SMTP relay. */
    public boolean sendTestEmail(String to) {
        String html = wrapHtml(
            "SMTP Self-Test",
            bodyText("This is a configuration test triggered by an administrator from the ARTS system.") +
            bodyText("If you received this message, outbound email delivery is working correctly."),
            null
        );
        boolean sent = sendRawHtml(to, "ARTS Mail Self-Test", html);
        if (sent) {
            log.info("Mail self-test email sent to: {}", to);
        }
        return sent;
    }

    /** Meeting request email with structured details. */
    @Async
    public void sendMeetingRequestEmail(String to, String recipientName,
                                        String requester, String subject,
                                        String description, String meetingType,
                                        String proposedDateTime) {
        try {
            String name = recipientName != null && !recipientName.isEmpty() ? recipientName : to;
            String typeIcon = "VIRTUAL".equals(meetingType) ? "💻 Virtual" : "🏢 In-Person";
            String html = wrapHtml(
                "Meeting Request",
                bodyText("Dear <strong>" + name + "</strong>,") +
                bodyText("You have received a meeting request from <strong>" + requester + "</strong>.") +
                divider() +
                bodyLabel("Subject") + bodyValue(subject) +
                (description != null && !description.isEmpty() ? bodyLabel("Agenda / Description") + bodyValue(description) : "") +
                bodyLabel("Meeting Type") + bodyValue(typeIcon) +
                (proposedDateTime != null && !proposedDateTime.isEmpty() ? bodyLabel("Proposed Date &amp; Time") + bodyValue(proposedDateTime) : "") +
                divider() +
                callToAction("View in ARTS"),
                "Please log in to ARTS to accept, reject, or propose a new time for this meeting."
            );
            boolean sent = sendRawHtml(to, "Meeting Request: " + subject, html);
            if (sent) {
                log.info("Meeting request email sent to: {}", to);
            }
        } catch (Exception e) {
            logMailFailure("Meeting-request email failed", to, e);
        }
    }

    /** Notify the requester when the recipient changes a meeting's status. */
    @Async
    public void sendMeetingStatusUpdateEmail(String to, String requesterName,
                                             String recipientName, String meetingSubject,
                                             String newStatus, String proposedDateTime) {
        try {
            String label;
            String color;
            String message;
            switch (newStatus) {
                case "ACCEPTED":
                    label = "✅ Accepted";
                    color = "#16a34a";
                    message = "<strong>" + recipientName + "</strong> has <strong>accepted</strong> your meeting request.";
                    break;
                case "REJECTED":
                    label = "❌ Rejected";
                    color = "#dc2626";
                    message = "<strong>" + recipientName + "</strong> has <strong>declined</strong> your meeting request.";
                    break;
                case "RESCHEDULED":
                    label = "🔄 Rescheduled";
                    color = "#7c3aed";
                    message = "<strong>" + recipientName + "</strong> has proposed a new time for your meeting request.";
                    break;
                case "COMPLETED":
                    label = "✔ Completed";
                    color = "#0284c7";
                    message = "Your meeting with <strong>" + recipientName + "</strong> has been marked as completed.";
                    break;
                case "CANCELLED":
                    label = "🚫 Cancelled";
                    color = "#64748b";
                    message = "Your meeting request to <strong>" + recipientName + "</strong> has been cancelled.";
                    break;
                default:
                    label = newStatus;
                    color = "#64748b";
                    message = "The status of your meeting request has been updated to <strong>" + newStatus + "</strong> by <strong>" + recipientName + "</strong>.";
            }
            String statusBadge = "<span style=\"display:inline-block;padding:4px 14px;border-radius:20px;background:" + color + ";color:#fff;font-weight:700;font-size:13px;\">" + label + "</span>";
            String html = wrapHtml(
                "Meeting Request Update",
                bodyText("Dear <strong>" + (requesterName != null ? requesterName : to) + "</strong>,") +
                bodyText(message) +
                divider() +
                bodyLabel("Subject") + bodyValue(meetingSubject) +
                bodyLabel("Status") + "<div style=\"margin:4px 0 12px;\">" + statusBadge + "</div>" +
                (proposedDateTime != null && !proposedDateTime.isEmpty() ? bodyLabel("Proposed Date &amp; Time") + bodyValue(proposedDateTime) : "") +
                divider() +
                callToAction("View in ARTS"),
                "Log in to ARTS to see the full details of this meeting request."
            );
            boolean sent = sendRawHtml(to, "Meeting Update: " + meetingSubject + " — " + label, html);
            if (sent) {
                log.info("Meeting status update email sent to requester: {}", to);
            }
        } catch (Exception e) {
            logMailFailure("Meeting-status email failed", to, e);
        }
    }

    // ── Internal helper ────────────────────────────────────────────────────

    /**
     * Single SMTP gateway. Returns the REAL outcome:
     *   true  — relay accepted the message
     *   false — delivery disabled by config, or the send failed (reason logged
     *           server-side with exception class + message only; credentials and
     *           stack traces are never included in API responses).
     */
    private boolean sendRawHtml(String to, String subject, String html) {
        if (!mailEnabled) {
            log.info("Email delivery disabled (app.mail.enabled=false); skipped email to {}: {}", to, subject);
            return false;
        }
        if (fromAddress == null || fromAddress.isBlank()) {
            log.error("Cannot send email to {}: app.mail.from (MAIL_FROM) is not configured", to);
            return false;
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setFrom(fromAddress);
            helper.setText(html, true);
            mailSender.send(message);
            return true;
        } catch (Exception e) {
            logMailFailure("SMTP delivery failed", to, e);
            return false;
        }
    }

    /** SMTP exception messages can contain credentials or provider diagnostics. */
    private void logMailFailure(String operation, String recipient, Exception exception) {
        log.error("{} for {} ({})", operation, recipient, exception.getClass().getSimpleName());
    }
}
