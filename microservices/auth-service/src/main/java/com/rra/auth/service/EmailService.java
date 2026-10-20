package com.rra.auth.service;

import java.time.LocalDateTime;

import jakarta.mail.internet.MimeMessage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

/**
 * HTML email delivery with the ARTS branding shell. Mirrors the monolith
 * {@code EmailService}: when {@code app.mail.enabled=false} (local default)
 * delivery is skipped and login OTPs / temporary passwords surface through the
 * structured log instead of an SMTP relay.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;

    @Value("${app.mail.from:}")
    private String fromAddress;

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    /** Sends the login/verification OTP. Returns false (never throws) on any delivery problem. */
    public boolean sendOtpEmail(String to, String otp) {
        String subject = "Your ARTS Login Verification Code";
        String body = "<p>Use the code below to complete your login. It expires in <strong>5 minutes</strong>.</p>"
                + "<div style=\"margin:24px 0;padding:16px;background:#eef2ff;border:1px solid #c7d2fe;border-radius:8px;\">"
                + "<span style=\"font-size:28px;font-weight:700;letter-spacing:8px;color:#1d4ed8;\">" + otp + "</span></div>"
                + "<p>If you did not attempt to log in, please ignore this email or contact your administrator.</p>";
        String html = wrapHtml("Login Verification Code", body, null);
        boolean ok = sendRawHtml(to, subject, html);
        if (!ok) {
            log.warn("Could not deliver OTP email to {} (mailEnabled={})", to, mailEnabled);
        }
        return ok;
    }

    /** Sends a generated temporary password (e.g. admin reset / bootstrap). */
    public void sendTempPasswordEmail(String to, String tempPassword) {
        String subject = "Temporary Password — RRA ARTS";
        String body = "<p>A temporary password has been generated for your account.</p>"
                + "<div style=\"margin:24px 0;padding:16px;background:#fef3c7;border:1px solid #fde68a;border-radius:8px;\">"
                + "<span style=\"font-size:22px;font-weight:700;letter-spacing:4px;font-family:monospace;color:#92400e;\">"
                + tempPassword + "</span></div>"
                + "<p>Please log in immediately and change your password from the <strong>Settings</strong> page.</p>";
        String html = wrapHtml("Your Temporary Password", body,
                "For security, this password should only be used once.");
        boolean ok = sendRawHtml(to, subject, html);
        if (!ok) {
            throw new IllegalArgumentException(
                    "Unable to deliver the temporary password email. Please verify SMTP settings or contact an administrator.");
        }
    }

    private boolean sendRawHtml(String to, String subject, String html) {
        if (!mailEnabled) {
            log.info("Email delivery disabled (app.mail.enabled=false); skipped email to {}: {}", to, subject);
            return false;
        }
        if (fromAddress == null || fromAddress.isBlank()) {
            log.error("Cannot send email to {}: app.mail.from is not configured", to);
            return false;
        }
        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setFrom(fromAddress);
            helper.setText(html, true);
            mailSender.send(mimeMessage);
            log.info("Sent email to {}: {}", to, subject);
            return true;
        } catch (Exception e) {
            log.warn("Email delivery to {} failed: {}", to, e.getClass().getSimpleName());
            return false;
        }
    }

    private String wrapHtml(String headerTitle, String bodyContent, String footerNote) {
        String footer = footerNote == null || footerNote.isBlank()
                ? ""
                : "<p style=\"margin-top:8px;color:#6b7280;font-size:13px;\">" + footerNote + "</p>";
        return "<!DOCTYPE html><html><head><meta charset=\"utf-8\"></head><body style=\"margin:0;padding:0;background:#f3f4f6;font-family:Arial,Helvetica,sans-serif;\">"
                + "<div style=\"background:linear-gradient(135deg,#1e3a8a,#1d4ed8);padding:24px;color:#ffffff;\">"
                + "<div style=\"font-size:18px;font-weight:700;\">Rwanda Revenue Authority</div>"
                + "<div style=\"font-size:13px;opacity:0.85;\">Audit Recommendation Tracking System (ARTS)</div></div>"
                + "<div style=\"max-width:600px;margin:24px auto;background:#ffffff;border-radius:8px;padding:24px;box-shadow:0 1px 3px rgba(0,0,0,0.1);\">"
                + "<h2 style=\"color:#10235f;margin-top:0;\">" + headerTitle + "</h2>" + bodyContent + footer
                + "<p style=\"margin-top:28px;padding-top:16px;border-top:1px solid #e5e7eb;color:#6b7280;font-size:12px;\">"
                + "This is an automated message from the ARTS system. Do not reply to this email.</p></div></body></html>";
    }
}