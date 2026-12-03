package dev.larava.mail;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MailTest {

    @Test
    void arrayMailerRecordsSentMessages() {
        ArrayMailer mailer = new ArrayMailer();
        mailer.send(MailMessage.create()
                .from("noreply@larava.dev")
                .to("alice@larava.dev")
                .subject("Welcome to Larava")
                .text("Hello Alice!"));

        assertEquals(1, mailer.sent().size());
        assertTrue(mailer.hasSentTo("alice@larava.dev"));
        assertEquals("Welcome to Larava", mailer.sent().getFirst().subject());
    }
}
