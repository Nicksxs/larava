package dev.larava.mail;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Fluent email message builder.
 */
public final class MailMessage {

    private String from;
    private final List<String> to = new ArrayList<>();
    private final List<String> cc = new ArrayList<>();
    private String subject;
    private String textBody;
    private String htmlBody;

    public static MailMessage create() {
        return new MailMessage();
    }

    public MailMessage from(String from) {
        this.from = from;
        return this;
    }

    public MailMessage to(String... addresses) {
        Collections.addAll(this.to, addresses);
        return this;
    }

    public MailMessage cc(String... addresses) {
        Collections.addAll(this.cc, addresses);
        return this;
    }

    public MailMessage subject(String subject) {
        this.subject = subject;
        return this;
    }

    public MailMessage text(String textBody) {
        this.textBody = textBody;
        return this;
    }

    public MailMessage html(String htmlBody) {
        this.htmlBody = htmlBody;
        return this;
    }

    public String from() { return from; }
    public List<String> to() { return Collections.unmodifiableList(to); }
    public List<String> cc() { return Collections.unmodifiableList(cc); }
    public String subject() { return subject; }
    public String textBody() { return textBody; }
    public String htmlBody() { return htmlBody; }
}
