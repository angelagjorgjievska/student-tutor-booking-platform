package mk.ukim.finki.tutorapp.service.event;

import java.time.LocalDateTime;

public record BookingRescheduledEvent(
        BookingEmailDetails details,
        LocalDateTime previousStartTime
) {
}
