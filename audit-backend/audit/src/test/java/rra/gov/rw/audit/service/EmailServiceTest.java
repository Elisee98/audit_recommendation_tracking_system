package rra.gov.rw.audit.service;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import rra.gov.rw.audit.exception.BusinessRuleException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.test.util.ReflectionTestUtils;
import org.slf4j.LoggerFactory;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailServiceTest {

    @Mock
    private JavaMailSender mailSender;

    private EmailService emailService;

    @BeforeEach
    void setUp() {
        emailService = new EmailService(mailSender);
        ReflectionTestUtils.setField(emailService, "fromAddress", "noreply@arts.test");
        ReflectionTestUtils.setField(emailService, "mailEnabled", true);
    }

    private void stubSendSuccess() {
        when(mailSender.createMimeMessage())
                .thenReturn(new JavaMailSenderImpl().createMimeMessage());
        doNothing().when(mailSender).send(any(jakarta.mail.internet.MimeMessage.class));
    }

    private void stubSendFailure(RuntimeException cause) {
        when(mailSender.createMimeMessage())
                .thenReturn(new JavaMailSenderImpl().createMimeMessage());
        doThrow(cause).when(mailSender).send(any(jakarta.mail.internet.MimeMessage.class));
    }

    // ?????? Notification email: truthful CompletableFuture<Boolean> result ??????????????????

    @Test
    void notificationEmailReturnsTrueWhenRelayAccepts() {
        stubSendSuccess();
        CompletableFuture<Boolean> future =
                emailService.sendNotificationEmail("user@gmail.com", "Alice", "Title", "Body");
        assertEquals(Boolean.TRUE, future.join());
        verify(mailSender).send(any(jakarta.mail.internet.MimeMessage.class));
    }

    @Test
    void notificationEmailReturnsFalseAndDoesNotThrowWhenRelayRejects() {
        stubSendFailure(new MailSendException("550 Sender rejected"));
        CompletableFuture<Boolean> future =
                emailService.sendNotificationEmail("user@gmail.com", "Alice", "Title", "Body");
        assertEquals(Boolean.FALSE, future.join());
    }

    @Test
    void notificationEmailReturnsFalseWhenDeliveryDisabled() {
        ReflectionTestUtils.setField(emailService, "mailEnabled", false);
        CompletableFuture<Boolean> future =
                emailService.sendNotificationEmail("user@gmail.com", "Alice", "Title", "Body");
        assertEquals(Boolean.FALSE, future.join());
        verifyNoInteractions(mailSender);
    }

    @Test
    void notificationEmailReturnsFalseWhenFromAddressMissing() {
        ReflectionTestUtils.setField(emailService, "fromAddress", "");
        CompletableFuture<Boolean> future =
                emailService.sendNotificationEmail("user@gmail.com", "Alice", "Title", "Body");
        assertEquals(Boolean.FALSE, future.join());
        verify(mailSender, never()).send(any(jakarta.mail.internet.MimeMessage.class));
    }

    // ?????? OTP email: synchronous truthful result ??????????????????????????????????????????????????????????????????????????????????????????

    @Test
    void otpEmailReturnsTrueOnSuccess() {
        stubSendSuccess();
        assertTrue(emailService.sendOtpEmail("user@gmail.com", "123456"));
    }

    @Test
    void otpEmailReturnsFalseOnFailureWithoutThrowing() {
        stubSendFailure(new MailSendException("Connection refused"));
        assertFalse(emailService.sendOtpEmail("user@gmail.com", "123456"));
    }

    // ?????? Temp password: sanitized exception on failure ?????????????????????????????????????????????????????????????????????

    @Test
    void tempPasswordThrowsSanitizedBusinessRuleExceptionOnFailure() {
        stubSendFailure(new MailSendException("535 authentication failed for secret-key-xsmtpsib-abc"));

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> emailService.sendTempPasswordEmail("user@gmail.com", "temp123"));

        String message = ex.getMessage();
        assertFalse(message.contains("535"));
        assertFalse(message.contains("secret-key-xsmtpsib-abc"));
        assertTrue(message.toLowerCase().contains("unable to deliver"));
    }

    @Test
    void smtpFailureLogDoesNotContainProviderMessageOrCredential() {
        stubSendFailure(new MailSendException("535 authentication failed for secret-key-xsmtpsib-abc"));
        Logger logger = (Logger) LoggerFactory.getLogger(EmailService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            assertThrows(BusinessRuleException.class,
                    () -> emailService.sendTempPasswordEmail("user@gmail.com", "temp123"));
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }

        String logs = appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .reduce("", (left, right) -> left + "\n" + right);
        assertFalse(logs.contains("535"));
        assertFalse(logs.contains("secret-key-xsmtpsib-abc"));
        assertTrue(logs.contains("MailSendException"));
    }

    @Test
    void tempPasswordSendsOnSuccess() {
        stubSendSuccess();
        emailService.sendTempPasswordEmail("user@gmail.com", "temp123");
        verify(mailSender).send(any(jakarta.mail.internet.MimeMessage.class));
    }

    // ?????? Admin self-test probe ????????????????????????????????????????????????????????????????????????????????????????????????????????????????????????????????????????????????

    @Test
    void selfTestReturnsTrueWhenAccepted() {
        stubSendSuccess();
        assertTrue(emailService.sendTestEmail("admin@gmail.com"));
    }

    @Test
    void selfTestReturnsFalseWhenRejected() {
        stubSendFailure(new MailSendException("relay unavailable"));
        assertFalse(emailService.sendTestEmail("admin@gmail.com"));
    }

    @Test
    void isMailEnabledReflectsConfig() {
        assertTrue(emailService.isMailEnabled());
        ReflectionTestUtils.setField(emailService, "mailEnabled", false);
        assertFalse(emailService.isMailEnabled());
    }
}
