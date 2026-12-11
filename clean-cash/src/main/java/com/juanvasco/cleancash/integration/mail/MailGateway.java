package com.juanvasco.cleancash.integration.mail;

/** Sends emails. SMTP in production; only logged in local development and tests. */
public interface MailGateway {

    void send(MailMessage message);
}
