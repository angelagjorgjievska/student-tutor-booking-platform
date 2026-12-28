package mk.ukim.finki.tutorapp.service.impl;

import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.AvailabilitySlot;
import mk.ukim.finki.tutorapp.model.Booking;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.service.EmailNotificationService;
import mk.ukim.finki.tutorapp.service.event.BookingEmailDetails;
import mk.ukim.finki.tutorapp.service.event.BookingCreatedEvent;
import mk.ukim.finki.tutorapp.service.event.BookingRescheduledEvent;
import mk.ukim.finki.tutorapp.service.event.BookingStatusChangedEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class BookingEmailEventPublisher implements EmailNotificationService {

    private final ApplicationEventPublisher eventPublisher;

    @Override
    public void bookingCreated(Booking booking) {
        eventPublisher.publishEvent(new BookingCreatedEvent(emailDetails(booking)));
    }

    @Override
    public void bookingStatusChanged(Booking booking, BookingStatus previousStatus) {
        if (previousStatus != booking.getStatus()) {
            eventPublisher.publishEvent(new BookingStatusChangedEvent(emailDetails(booking), previousStatus));
        }
    }

    @Override
    public void bookingRescheduled(Booking booking, AvailabilitySlot previousSlot) {
        eventPublisher.publishEvent(new BookingRescheduledEvent(emailDetails(booking), previousSlot.getStartTime()));
    }

    private BookingEmailDetails emailDetails(Booking booking) {
        var tutor = booking.getTutor().getUser();
        var slot = booking.getSlot();

        return new BookingEmailDetails(
                booking.getId(),
                booking.getStudent().getName(),
                booking.getStatus(),
                tutor.getName() + " " + tutor.getSurname(),
                booking.getSubject().getName(),
                booking.getTopic(),
                slot.getStartTime(),
                slot.getEndTime()
        );
    }
}
