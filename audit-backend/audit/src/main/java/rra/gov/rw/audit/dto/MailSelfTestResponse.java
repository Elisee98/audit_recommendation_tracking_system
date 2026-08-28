package rra.gov.rw.audit.dto;

/** Stable API contract for the ADMIN mail connectivity probe. */
public record MailSelfTestResponse(
        String recipient,
        boolean sent,
        String status,
        String message) {
}
