package rra.gov.rw.audit.service;

import rra.gov.rw.audit.model.AuditRecommendation;
import rra.gov.rw.audit.model.Notification;
import rra.gov.rw.audit.model.NotificationType;
import rra.gov.rw.audit.model.User;
import rra.gov.rw.audit.repository.NotificationRepository;
import rra.gov.rw.audit.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class NotificationServiceTest {

    @Mock private NotificationRepository notificationRepository;
    @Mock private EmailService emailService;
    @Mock private UserRepository userRepository;
    @Mock private NotificationEmailStatusService emailStatusService;

    private NotificationService service;

    private static final String DEV_SKIP = "rra.gov.rw,example.com,example.org,example.net,test,localhost,invalid,local";

    @BeforeEach
    void setUp() {
        service = new NotificationService(
                notificationRepository, emailService, userRepository, emailStatusService);
        ReflectionTestUtils.setField(service, "skipEmailDomainsCsv", DEV_SKIP);

        when(notificationRepository.save(any(Notification.class)))
                .thenAnswer(inv -> {
                    Notification n = inv.getArgument(0);
                    if (n.getId() == null) n.setId(42L); // mimic IDENTITY generation
                    return n;
                });
    }

    // ── isEmailDeliverable: domain policy ───────────────────────────────────

    private boolean deliverable(String email) throws Exception {
        var method = NotificationService.class.getDeclaredMethod("isEmailDeliverable", String.class);
        method.setAccessible(true);
        return (boolean) method.invoke(service, email);
    }

    @Test
    void realGmailAddressIsDeliverable() throws Exception {
        assertTrue(deliverable("staff.name@gmail.com"));
    }

    @Test
    void skippedDomainsAreNotDeliverable() throws Exception {
        assertFalse(deliverable("demo@example.com"));
        assertFalse(deliverable("someone@rra.gov.rw"));
        assertFalse(deliverable("user@test"));
        assertFalse(deliverable("x@sub.localhost"));
    }

    @Test
    void subdomainsOfSkippedDomainsAreAlsoBlocked() throws Exception {
        assertFalse(deliverable("a@mail.example.com"));
    }

    @Test
    void malformedAddressesAreNotDeliverable() throws Exception {
        assertFalse(deliverable(null));
        assertFalse(deliverable(""));
        assertFalse(deliverable("no-at-sign.com"));
        assertFalse(deliverable("two@@example.com"));
    }

    // ── Funnel via public API: bell always saved; flag reflects REAL result ─

    private AuditRecommendation recommendationUploadedBy(String uploaderEmail) {
        AuditRecommendation rec = new AuditRecommendation();
        rec.setId(42L);
        rec.setRecommendationNumber("AR-0001");
        User uploader = new User();
        uploader.setUserId("aud001");
        uploader.setEmail(uploaderEmail);
        rec.setUploadedBy(uploader);
        return rec;
    }

    private Notification captureSavedNotification() {
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, atLeastOnce()).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void bellNotificationPersistedEvenWhenEmailFails() {
        when(emailService.sendNotificationEmail(any(), any(), any(), any()))
                .thenReturn(CompletableFuture.completedFuture(false));

        service.notifyAuditorsOfEvidenceUploaded(recommendationUploadedBy("staff@gmail.com"), "focal@dept.gov.rw");

        Notification saved = captureSavedNotification();
        assertEquals("staff@gmail.com", saved.getRecipientEmail());
        assertEquals(NotificationType.RECOMMENDATION_UPDATED, saved.getNotificationType());
        assertFalse(saved.getIsRead());
        verify(emailStatusService).markEmailResult(42L, false);
    }

    @Test
    void emailSuccessIsRecordedTruthfully() {
        when(emailService.sendNotificationEmail(any(), any(), any(), any()))
                .thenReturn(CompletableFuture.completedFuture(true));

        service.notifyAuditorsOfEvidenceUploaded(recommendationUploadedBy("staff@gmail.com"), "focal@dept.gov.rw");

        verify(emailStatusService).markEmailResult(42L, true);
    }

    @Test
    void skippedDomainGetsBellOnlyAndNoEmailAttempt() {
        service.notifyAuditorsOfEvidenceUploaded(recommendationUploadedBy("auditor@rra.gov.rw"), "focal@dept.gov.rw");

        Notification saved = captureSavedNotification();
        assertEquals("auditor@rra.gov.rw", saved.getRecipientEmail());
        verify(emailService, never()).sendNotificationEmail(any(), any(), any(), any());
        verify(emailStatusService, never()).markEmailResult(any(), anyBoolean());
    }
}
