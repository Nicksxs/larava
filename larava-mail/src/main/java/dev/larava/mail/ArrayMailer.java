package dev.larava.mail;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * In-memory mailer for testing and assertions.
 */
public final class ArrayMailer implements Mailer {

    private final List<MailMessage> sent = new CopyOnWriteArrayList<>();

    @Override
    public void send(MailMessage message) {
        sent.add(message);
    }

    public List<MailMessage> sent() {
        return Collections.unmodifiableList(sent);
    }

    public boolean hasSentTo(String email) {
        return sent.stream().anyMatch(m -> m.to().contains(email));
    }

    public void clear() {
        sent.clear();
    }
}
