package auca.ac.rw.audit.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import jakarta.mail.internet.MimeMessage;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailService {
    private final JavaMailSender mailSender;

    /** Sender address shown to recipients. With Brevo the SMTP login differs from the From address,
     *  so this is a dedicated property (app.mail.from = your verified Brevo sender). */
    @org.springframework.beans.factory.annotation.Value("${app.mail.from}")
    private String fromAddress;

    @Async
    public void sendEmail(String to, String subject, String body) {
        try {
            log.info("Attempting to send email to: {} with subject: {}", to, subject);
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            message.setFrom(fromAddress);

            mailSender.send(message);
            log.info("Email sent successfully to: {}", to);
        } catch (Exception e) {
            log.error("Failed to send email to: {}. Error: {}", to, e.getMessage(), e);
            // Don't throw — the in-app notification is still saved even if email fails.
        }
    }

    @Async
    public void sendNotificationEmail(String recipientEmail, String recipientName, String title, String message) {
        String subject = "ARTS Notification: " + title;
        String body = buildEmailBody(recipientName, title, message);
        sendEmail(recipientEmail, subject, body);
    }

    public void sendTempPasswordEmail(String to, String tempPassword) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true);

            helper.setTo(to);
            helper.setSubject("Temporary Password - RRA Audit System");
            helper.setFrom(fromAddress);

            String htmlContent = String.format(
                "<html><body>" +
                "<h2>Temporary Password</h2>" +
                "<p>Your temporary password is: <strong>%s</strong></p>" +
                "<p>Please log in and change your password immediately.</p>" +
                "<p>Best regards,<br>RRA Audit System</p>" +
                "</body></html>",
                tempPassword
            );

            helper.setText(htmlContent, true);
            mailSender.send(message);
            log.info("Temporary password email sent to: {}", to);

        } catch (Exception e) {
            log.error("Failed to send temporary password email to: {}", to, e);
            throw new RuntimeException("Failed to send temporary password email: " + e.getMessage());
        }
    }

    public void sendOtpEmail(String to, String otp) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true);
            helper.setTo(to);
            helper.setSubject("Your ARTS Login Verification Code");
            helper.setFrom(fromAddress);
            String html =
                "<html><body style='font-family:Arial,sans-serif;max-width:480px;margin:0 auto;'>" +
                "<div style='background:#1a3557;padding:24px 32px;border-radius:8px 8px 0 0;'>" +
                "<img src='cid:logo' alt='RRA' style='height:48px;' />" +
                "<h2 style='color:#fff;margin:12px 0 0;font-size:1.2rem;'>Login Verification</h2>" +
                "</div>" +
                "<div style='border:1px solid #dde3ef;border-top:none;padding:28px 32px;border-radius:0 0 8px 8px;'>" +
                "<p style='color:#333;margin:0 0 16px;'>Use the code below to complete your login. It expires in <strong>5 minutes</strong>.</p>" +
                "<div style='font-size:2.2rem;font-weight:700;letter-spacing:10px;color:#1a3557;" +
                "background:#f0f4ff;border:1px solid #c5d0e8;border-radius:8px;" +
                "padding:18px 24px;text-align:center;margin:0 0 20px;'>" + otp + "</div>" +
                "<p style='color:#888;font-size:0.85rem;margin:0;'>If you did not attempt to log in, please ignore this email or contact your administrator.</p>" +
                "</div>" +
                "<p style='color:#aaa;font-size:0.75rem;text-align:center;margin-top:16px;'>" +
                "Rwanda Revenue Authority — Internal Audit &amp; Integrity Department</p>" +
                "</body></html>";
            helper.setText(html, true);
            mailSender.send(message);
            log.info("OTP email sent to: {}", to);
        } catch (Exception e) {
            log.error("Failed to send OTP email to {}: {}", to, e.getMessage());
            throw new RuntimeException("Could not send OTP email. Please try again.");
        }
    }

    private String buildEmailBody(String recipientName, String title, String message) {
        StringBuilder body = new StringBuilder();
        body.append("Dear ").append(recipientName != null ? recipientName : "User").append(",\n\n");
        body.append(title).append("\n\n");
        body.append(message).append("\n\n");
        body.append("Please log into the Audit Recommendation Tracking System (ARTS) for more details.\n\n");
        body.append("Best regards,\n");
        body.append("ARTS System\n");
        body.append("Rwanda Revenue Authority");
        return body.toString();
    }
}
