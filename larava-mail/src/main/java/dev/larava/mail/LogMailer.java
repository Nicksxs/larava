package dev.larava.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Development mailer driver that logs outgoing emails via SLF4J.
 */
public final class LogMailer implements Mailer {

    private static final Logger log = LoggerFactory.getLogger(LogMailer.class);

    @Override
    public void send(MailMessage message) {
        log.info("[Larava Mail] From={} To={} Subject=\"{}\"", message.from(), message.to(), message.subject());
    }
}
