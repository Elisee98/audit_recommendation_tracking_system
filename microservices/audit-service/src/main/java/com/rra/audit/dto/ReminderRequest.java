package com.rra.audit.dto;

public class ReminderRequest {

    private String recipientEmail;
    private String message;

    public String getRecipientEmail() { return recipientEmail; }
    public void setRecipientEmail(String recipientEmail) { this.recipientEmail = recipientEmail; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}
