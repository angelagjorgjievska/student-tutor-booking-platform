package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.repository.TutorGoogleConnectionRepository;
import mk.ukim.finki.tutorapp.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class GoogleMeetReconnectService {

    private static final Logger log =
            LoggerFactory.getLogger(GoogleMeetReconnectService.class);

    private final TutorGoogleConnectionRepository connectionRepository;
    private final UserRepository userRepository;
    private final ObjectProvider<JavaMailSender> mailSender;
    private final String from;
    private final String testRecipient;


    public GoogleMeetReconnectService(
            TutorGoogleConnectionRepository connectionRepository,
            UserRepository userRepository,
            ObjectProvider<JavaMailSender> mailSender,
            @Value("${app.contact.mail-from:}") String from,
            @Value("${app.booking.mail-test-to:}") String testRecipient
    ) {
        this.connectionRepository = connectionRepository;
        this.userRepository = userRepository;
        this.mailSender = mailSender;
        this.from = from;
        this.testRecipient = testRecipient;
    }

    public void requireReconnect(Long tutorUserId, String encryptedRefreshToken) {
        int updated = connectionRepository.markReconnectRequired(
                tutorUserId, encryptedRefreshToken
        );

        if (updated == 0) {
            return;
        }

        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null || from.isBlank()) {
            log.warn("Google Meet reconnect email is not configured.");
            return;
        }

        userRepository.findById(tutorUserId).ifPresent(tutor -> {
            SimpleMailMessage email = new SimpleMailMessage();
            email.setFrom(from);
            email.setTo(testRecipient.isBlank() ? tutor.getEmail() : testRecipient.trim());
            email.setSubject("TutorFlow: Reconnect your Google account");
            email.setText("""
                    Your Google Meet connection needs to be renewed.

                    Students can book new sessions again once you reconnect.
                    Open your Tutor Dashboard and select Reconnect Google account.

                    Existing bookings keep their Meet links.

                    TutorFlow
                    """);

            try {
                sender.send(email);
            } catch (MailException exception) {
                log.warn("Reconnect email could not be sent for tutor user {} ({})",
                        tutorUserId, exception.getClass().getSimpleName());
            }
        });
    }
}