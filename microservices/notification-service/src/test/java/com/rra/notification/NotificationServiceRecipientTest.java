package com.rra.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.times;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.rra.notification.dto.NotificationRequest;
import com.rra.notification.model.EmailDeliveryStatus;
import com.rra.notification.model.Notification;
import com.rra.notification.repository.NotificationRepository;
import com.rra.notification.service.EmailService;
import com.rra.notification.service.NotificationEmailStatusService;
import com.rra.notification.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationServiceRecipientTest {

    @Mock
    private NotificationRepository repository;
    @Mock
    private EmailService emailService;
    @Mock
    private NotificationEmailStatusService emailStatusService;

    private NotificationService service;

    @BeforeEach
    void setUp() {
        service = new NotificationService(repository, emailService, emailStatusService);
    }

    @Test
    void createStoresCanonicalRecipientAddress() {
        NotificationRequest request = new NotificationRequest();
        request.setRecipientEmail("  User@RRA.GOV.RW  ");
        request.setSubject("Subject");
        request.setMessage("Message");
        when(repository.save(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(emailService.sendAsync(any(), any(), any()))
                .thenReturn(CompletableFuture.completedFuture(EmailDeliveryStatus.SKIPPED));

        var response = service.create(request);

        assertThat(response.getRecipientEmail()).isEqualTo("user@rra.gov.rw");
        verify(emailService).sendAsync("user@rra.gov.rw", "Subject", "Message");
    }

    @Test
    void recipientQueriesUseCaseInsensitiveRepositoryMethods() {
        String mixedCaseEmail = "User@RRA.GOV.RW";
        when(repository.findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc(mixedCaseEmail))
                .thenReturn(List.of());
        when(repository.findByRecipientEmailIgnoreCaseAndIsReadFalseOrderByCreatedAtDesc(mixedCaseEmail))
                .thenReturn(List.of());
        when(repository.countByRecipientEmailIgnoreCaseAndIsReadFalse(mixedCaseEmail)).thenReturn(0L);

        service.findByRecipient(mixedCaseEmail);
        service.findUnread(mixedCaseEmail);
        service.countUnread(mixedCaseEmail);
        service.markAllRead(mixedCaseEmail);

        verify(repository).findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc(mixedCaseEmail);
        verify(repository, times(2)).findByRecipientEmailIgnoreCaseAndIsReadFalseOrderByCreatedAtDesc(mixedCaseEmail);
        verify(repository).countByRecipientEmailIgnoreCaseAndIsReadFalse(mixedCaseEmail);
    }
}
