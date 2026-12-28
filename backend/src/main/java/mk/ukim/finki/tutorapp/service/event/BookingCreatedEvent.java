package mk.ukim.finki.tutorapp.service.event;

public record BookingCreatedEvent(
        BookingEmailDetails details
) {
}
