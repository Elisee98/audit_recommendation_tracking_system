package com.rra.notification.service;

import java.util.concurrent.CompletableFuture;

import com.rra.notification.model.EmailDeliveryStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final boolean mailEnabled;
    private final String fromAddress;
    private final String skipDomains;

    public EmailService(JavaMailSender mailSender,
                        @Value("${mail.enabled:false}") boolean mailEnabled,
                        @Value("${mail.from-address:notifications@arts.gov.rw}") String fromAddress,
                        @Value("${mail.skip-domains:example.com,example.org,test,localhost,invalid,local}") String skipDomains) {
        this.mailSender = mailSender;
        this.mailEnabled = mailEnabled;
        this.fromAddress = fromAddress;
        this.skipDomains = skipDomains;
    }

    @Async
    public CompletableFuture<EmailDeliveryStatus> sendAsync(String to, String subject, String text) {
        if (!mailEnabled || !isDeliverable(to)) {
            log.info("[mail disabled] Would email {}: {} — {}", to, subject, text);
            return CompletableFuture.completedFuture(EmailDeliveryStatus.SKIPPED);
        }
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(fromAddress);
            msg.setTo(to);
            msg.setSubject(subject);
            msg.setText(text);
            mailSender.send(msg);
            log.info("Email sent to {}", to);
            return CompletableFuture.completedFuture(EmailDeliveryStatus.SENT);
        } catch (Exception e) {
            log.error("Failed to send email to {}: {}", to, e.getMessage());
            return CompletableFuture.completedFuture(EmailDeliveryStatus.FAILED);
        }
    }

    private boolean isDeliverable(String email) {
        if (email == null || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) return false;
        String domain = email.substring(email.indexOf('@') + 1).toLowerCase();
        for (String skipped : skipDomains.split(",")) {
            String value = skipped.trim().toLowerCase();
            if (!value.isEmpty() && (domain.equals(value) || domain.endsWith("." + value))) return false;
        }
        return true;
    }
}