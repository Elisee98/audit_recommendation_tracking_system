package rra.gov.rw.audit.service;

import rra.gov.rw.audit.exception.BusinessRuleException;
import rra.gov.rw.audit.repository.OtpTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OtpServiceTest {

    @Mock
    private EmailService emailService;

    @Mock
    private OtpTokenRepository otpTokenRepository;

    private OtpService otpService;

    @BeforeEach
    void setUp() {
        otpService = new OtpService(emailService, otpTokenRepository);
    }

    @Test
    void sendLoginOtpPersistsTokenWhenEmailDelivered() {
        when(emailService.sendOtpEmail(eq("user@gmail.com"), anyString())).thenReturn(true);

        otpService.sendLoginOtp("USER@gmail.com");

        InOrder order = inOrder(otpTokenRepository);
        order.verify(otpTokenRepository).deleteByEmail("user@gmail.com"); // replace stale code
        order.verify(otpTokenRepository).save(any());
        verify(emailService).sendOtpEmail(eq("user@gmail.com"), anyString());
    }

    @Test
    void sendLoginOtpThrowsSanitizedErrorAndCleansUpWhenDeliveryFails() {
        when(emailService.sendOtpEmail(eq("user@gmail.com"), anyString())).thenReturn(false);

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> otpService.sendLoginOtp("user@gmail.com"));

        assertFalse(ex.getMessage().contains("Exception"));
        assertFalse(ex.getMessage().toLowerCase().contains("smtp"));
        // Token saved once for the new code, then removed again after failed delivery.
        verify(otpTokenRepository).save(any());
        verify(otpTokenRepository, times(2)).deleteByEmail("user@gmail.com");
    }
}
