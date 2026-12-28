package mk.ukim.finki.tutorapp.service;

import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.*;
import mk.ukim.finki.tutorapp.model.enumerations.BookingFilter;
import mk.ukim.finki.tutorapp.model.enumerations.BookingOutcomeFilter;
import mk.ukim.finki.tutorapp.model.enumerations.BookingSortOrder;

public interface BookingService {
    java.util.List<BookingResponse> getStudentCalendar(User user, java.time.YearMonth month);

    BookingResponse createBooking(User user, BookingRequest request);

    void cancelBooking(User user, Long bookingId, CancelBookingRequest request);

    void completeBooking(User user, Long bookingId);

    BookingResponse reportIssue(User user, Long bookingId, BookingIssueRequest request);

    BookingResponse getBookingById(User user, Long bookingId);

    BookingReliabilityResponse getMyReliability(User user);

    BookingResponse rescheduleBooking(User user, Long bookingId, RescheduleBookingRequest request);

    long getStudentSubjectsCount(User user);

    BookingResponse markBookingNotHeld(User user, Long bookingId,NotHeldBookingRequest request);

    PageResponse<BookingResponse> getMyBookingsPage(User user, int page, int size, BookingFilter filter, BookingOutcomeFilter outcome, boolean openIssues);

    PageResponse<BookingResponse> getMyBookingsPage(User user, int page, int size, BookingFilter filter, BookingOutcomeFilter outcome, boolean openIssues, BookingSortOrder sortOrder);
}
