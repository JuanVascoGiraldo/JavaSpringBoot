package com.juanvasco.cleancash.integration.mail;

import java.util.List;

/** An HTML email with optional PDF attachments. */
public record MailMessage(String to, String subject, String htmlBody, List<Attachment> attachments) {

    public record Attachment(String fileName, byte[] content) {
    }

    public MailMessage {
        attachments = attachments == null ? List.of() : List.copyOf(attachments);
    }
}
