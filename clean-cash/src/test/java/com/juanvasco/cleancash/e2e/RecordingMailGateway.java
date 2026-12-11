package com.juanvasco.cleancash.e2e;

import com.juanvasco.cleancash.integration.mail.MailGateway;
import com.juanvasco.cleancash.integration.mail.MailMessage;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/** Keeps the emails in memory instead of sending them, so tests can read codes and links. */
public class RecordingMailGateway implements MailGateway {

    private final List<MailMessage> outbox = new CopyOnWriteArrayList<>();

    @Override
    public void send(MailMessage message) {
        outbox.add(message);
    }

    public List<MailMessage> sentTo(String email) {
        return outbox.stream().filter(m -> m.to().equalsIgnoreCase(email)).toList();
    }

    public Optional<MailMessage> last(String email) {
        List<MailMessage> messages = sentTo(email);
        return messages.isEmpty() ? Optional.empty() : Optional.of(messages.get(messages.size() - 1));
    }

    public void clear() {
        outbox.clear();
    }
}
