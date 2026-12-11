package com.juanvasco.cleancash.integration.mail;

import com.juanvasco.cleancash.config.AppProperties;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;

import java.nio.charset.StandardCharsets;

/**
 * Chooses how emails are delivered: real SMTP when app.mail.enabled=true,
 * otherwise they are only logged (local development). E2E tests replace both with an in-memory outbox.
 */
@Configuration(proxyBeanMethods = false)
public class MailConfig {

    private static final Logger log = LoggerFactory.getLogger(MailConfig.class);

    /** Real delivery through SMTP (Gmail by default) when app.mail.enabled=true. */
    @Bean
    @ConditionalOnProperty(name = "app.mail.enabled", havingValue = "true")
    MailGateway smtpMailGateway(JavaMailSender sender, AppProperties properties) {
        return message -> {
            try {
                MimeMessage mime = sender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(mime, !message.attachments().isEmpty(),
                        StandardCharsets.UTF_8.name());
                helper.setFrom(properties.mail().from());
                helper.setTo(message.to());
                helper.setSubject(message.subject());
                helper.setText(message.htmlBody(), true);
                for (MailMessage.Attachment attachment : message.attachments()) {
                    helper.addAttachment(attachment.fileName(), new ByteArrayResource(attachment.content()),
                            "application/pdf");
                }
                sender.send(mime);
                log.info("Email '{}' sent", message.subject());
            } catch (MessagingException ex) {
                throw new MailSendException("Could not build the email", ex);
            }
        };
    }

    /** Local development and tests: the email is only logged, like the test mode of the Python version. */
    @Bean
    @ConditionalOnProperty(name = "app.mail.enabled", havingValue = "false", matchIfMissing = true)
    MailGateway loggingMailGateway() {
        return message -> log.info("Email delivery disabled. Would send '{}' with {} attachment(s)",
                message.subject(), message.attachments().size());
    }
}
