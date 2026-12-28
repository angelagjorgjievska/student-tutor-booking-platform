package mk.ukim.finki.tutorapp.service.event;

import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import java.time.LocalDateTime;

public record BookingEmailDetails(
        Long bookingId,
        String studentName,
        BookingStatus status,
        String tutorName,
        String subjectName,
        String topic,
        LocalDateTime startTime,
        LocalDateTime endTime
) {
}
