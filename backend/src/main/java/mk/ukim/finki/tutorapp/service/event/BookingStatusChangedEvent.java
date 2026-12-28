package mk.ukim.finki.tutorapp.service.event;

import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;

public record BookingStatusChangedEvent(
        BookingEmailDetails details,
        BookingStatus previousStatus
) {
}
