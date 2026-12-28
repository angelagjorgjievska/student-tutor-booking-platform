package mk.ukim.finki.tutorapp.service.impl;

import lombok.extern.slf4j.Slf4j;
import mk.ukim.finki.tutorapp.model.dto.ContactMessageRequest;
import mk.ukim.finki.tutorapp.service.ContactService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Slf4j
@Service
public class ContactServiceImpl implements ContactService {

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String from;
    private final String to;

    public ContactServiceImpl(
            ObjectProvider<JavaMailSender> mailSender,
            @Value("${app.contact.mail-from:}") String from,
            @Value("${app.contact.mail-to:}") String to
    ) {
        this.mailSender = mailSender;
        this.from = from;
        this.to = to;
    }

    public void sendMessage(ContactMessageRequest request) {
        JavaMailSender sender = mailSender.getIfAvailable();

        if (sender == null || from.isBlank() || to.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Contact email is not configured."
            );
        }

        SimpleMailMessage email = buildEmail(request);

        try {
            sender.send(email);
        } catch (MailException exception) {
            log.warn("Contact email could not be sent ({})",
                    exception.getClass().getSimpleName());

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to send your message right now."
            );
        }
    }

    private SimpleMailMessage buildEmail(ContactMessageRequest request) {
        SimpleMailMessage email = new SimpleMailMessage();
        email.setFrom(from);
        email.setTo(to);
        email.setReplyTo(request.getEmail().trim());
        email.setSubject("TutorFlow contact message");
        email.setText("""
            Name: %s
            Email: %s
            Subject: %s

            %s
            """.formatted(
                request.getName().trim(),
                request.getEmail().trim(),
                request.getSubject().trim(),
                request.getMessage().trim()
        ));

        return email;
    }
}