package com.rra.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.concurrent.CompletableFuture;

import com.rra.notification.model.EmailDeliveryStatus;
import com.rra.notification.service.EmailService;
import org.junit.jupiter.api.Test;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

class EmailServiceTest {

    @Test
    void disabledMailIsSkipped() throws Exception {
        EmailService service = new EmailService(mock(JavaMailSender.class), false,
                "notifications@example.org", "example.org");

        CompletableFuture<EmailDeliveryStatus> result = service.sendAsync(
                "user@example.org", "Subject", "Message");

        assertEquals(EmailDeliveryStatus.SKIPPED, result.get());
    }

    @Test
    void successfulMailIsMarkedSent() throws Exception {
        JavaMailSender sender = mock(JavaMailSender.class);
        EmailService service = new EmailService(sender, true,
                "notifications@arts.gov.rw", "example.org");

        CompletableFuture<EmailDeliveryStatus> result = service.sendAsync(
                "user@arts.gov.rw", "Subject", "Message");

        assertEquals(EmailDeliveryStatus.SENT, result.get());
        verify(sender).send(org.mockito.ArgumentMatchers.any(SimpleMailMessage.class));
    }

    @Test
    void failedMailIsMarkedFailed() throws Exception {
        JavaMailSender sender = mock(JavaMailSender.class);
        doThrow(new RuntimeException("SMTP unavailable"))
                .when(sender).send(org.mockito.ArgumentMatchers.any(SimpleMailMessage.class));
        EmailService service = new EmailService(sender, true,
                "notifications@arts.gov.rw", "example.org");

        CompletableFuture<EmailDeliveryStatus> result = service.sendAsync(
                "user@arts.gov.rw", "Subject", "Message");

        assertEquals(EmailDeliveryStatus.FAILED, result.get());
    }
}
