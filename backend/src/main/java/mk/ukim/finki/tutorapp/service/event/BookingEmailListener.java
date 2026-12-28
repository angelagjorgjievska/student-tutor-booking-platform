package mk.ukim.finki.tutorapp.service.event;

import lombok.extern.slf4j.Slf4j;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.repository.PaymentRepository;
import org.springframework.dao.DataAccessException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Currency;
import java.util.Locale;

@Slf4j
@Component
public class BookingEmailListener {

    private static final DateTimeFormatter DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.ENGLISH);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final PaymentRepository paymentRepository;
    private final String from;
    private final String testRecipient;

    public BookingEmailListener(
            ObjectProvider<JavaMailSender> mailSender,
            PaymentRepository paymentRepository,
            @Value("${app.contact.mail-from:}") String from,
            @Value("${app.booking.mail-test-to:}") String testRecipient
    ) {
        this.mailSender = mailSender;
        this.paymentRepository = paymentRepository;
        this.from = from;
        this.testRecipient = testRecipient;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void sendBookingConfirmation(BookingCreatedEvent event) {
        send("booking confirmation", "Your TutorFlow lesson has been booked.", event.details());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void sendBookingStatusUpdate(BookingStatusChangedEvent event) {
        send("booking status update",
                "The status of your TutorFlow booking has changed from " + statusLabel(event.previousStatus()) + ".",
                event.details());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void sendBookingRescheduled(BookingRescheduledEvent event) {
        send("lesson rescheduled",
                "Your TutorFlow lesson has been rescheduled. The previous start was "
                        + event.previousStartTime().format(DATE_TIME_FORMAT) + ".",
                event.details());
    }

    private void send(String subject, String introduction, BookingEmailDetails details) {
        JavaMailSender sender = mailSender.getIfAvailable();

        if (sender == null || from.isBlank() || testRecipient.isBlank()) {
            return;
        }

        SimpleMailMessage email = new SimpleMailMessage();
        email.setFrom(from);
        email.setTo(testRecipient);
        email.setSubject("[DEMO] TutorFlow " + subject);
        email.setText("""
                Hi %s,

                %s

                Booking status: %s
                Tutor: %s
                Subject: %s
                Lesson topic: %s
                Starts: %s
                Ends: %s
                %s

                TutorFlow
                """.formatted(
                details.studentName(),
                introduction,
                statusLabel(details.status()),
                details.tutorName(),
                details.subjectName(),
                details.topic() == null || details.topic().isBlank() ? "Not specified" : details.topic(),
                details.startTime().format(DATE_TIME_FORMAT),
                details.endTime().format(DATE_TIME_FORMAT),
                paymentLine(details.bookingId())
        ));

        try {
            sender.send(email);
        } catch (MailException exception) {
            log.warn("Email for booking {} could not be sent ({})",
                    details.bookingId(), exception.getClass().getSimpleName());
        }
    }

    private static String statusLabel(BookingStatus status) {
        String label = status.name().replace('_', ' ').toLowerCase(Locale.ENGLISH);
        return Character.toUpperCase(label.charAt(0)) + label.substring(1);
    }

    private String paymentLine(Long bookingId) {
        try {
            var payment = paymentRepository.findByBooking_Id(bookingId).orElse(null);
            if (payment == null) {
                return "Payment: Not recorded";
            }

            NumberFormat currency = NumberFormat.getCurrencyInstance(Locale.US);
            currency.setCurrency(Currency.getInstance(payment.getCurrency()));

            return switch (payment.getStatus()) {
                case PAID -> "Paid: " + currency.format(payment.getAmount());
                case REFUNDED -> "Refunded: " + currency.format(payment.getAmount());
                case FAILED -> "Payment: Failed";
            };
        } catch (DataAccessException | IllegalArgumentException exception) {
            log.warn("Payment details for booking {} could not be read ({})",
                    bookingId, exception.getClass().getSimpleName());
            return "Payment: Details unavailable";
        }
    }
}
