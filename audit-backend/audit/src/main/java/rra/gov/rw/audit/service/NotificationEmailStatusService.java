package rra.gov.rw.audit.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import rra.gov.rw.audit.model.Notification;
import rra.gov.rw.audit.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records the ACTUAL SMTP outcome of a notification email on its Notification row.
 *
 * Runs in its own (REQUIRES_NEW) transaction because it is invoked from an async
 * {@code whenComplete} callback that may execute after the originating request's
 * transaction has already committed — or concurrently with it.
 *
 * The in-app bell notification itself is always persisted first by
 * {@link NotificationService}; this component only refines the {@code emailSent}
 * flag afterwards, so users never lose a notification due to an SMTP outage.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationEmailStatusService {

    private final NotificationRepository notificationRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markEmailResult(Long notificationId, boolean sent) {
        if (notificationId == null) {
            return;
        }
        try {
            notificationRepository.findById(notificationId).ifPresent(n -> {
                n.setEmailSent(sent);
                notificationRepository.save(n);
                if (!sent) {
                    log.warn("Recorded FAILED email delivery for notification id={} recipient={}",
                            n.getId(), n.getRecipientEmail());
                }
            });
        } catch (Exception e) {
            // Never let flag bookkeeping break the caller; the bell row still exists.
            log.error("Could not record email result for notification {}: {}", notificationId, e.getMessage());
        }
    }
}
