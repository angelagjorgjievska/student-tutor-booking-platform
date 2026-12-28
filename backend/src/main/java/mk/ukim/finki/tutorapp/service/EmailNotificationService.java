package mk.ukim.finki.tutorapp.service;

import mk.ukim.finki.tutorapp.model.Booking;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.AvailabilitySlot;

public interface EmailNotificationService {
    void bookingCreated(Booking booking);

    void bookingStatusChanged(Booking booking, BookingStatus previousStatus);

    void bookingRescheduled(Booking booking, AvailabilitySlot previousSlot);
}
