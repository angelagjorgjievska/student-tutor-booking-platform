package mk.ukim.finki.tutorapp.service;

import mk.ukim.finki.tutorapp.model.Booking;
import mk.ukim.finki.tutorapp.model.BookingIssue;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.BookingIssueRequest;
import mk.ukim.finki.tutorapp.model.dto.BookingIssueResponse;
import mk.ukim.finki.tutorapp.model.dto.PageResponse;
import mk.ukim.finki.tutorapp.model.dto.ResolveBookingIssueRequest;
import mk.ukim.finki.tutorapp.model.enumerations.BookingIssueStatus;
import mk.ukim.finki.tutorapp.model.dto.TutorIssueResponseRequest;

import java.util.Optional;
import java.util.List;
import java.util.Map;

public interface BookingIssueService {

    BookingIssue createIssue(User user, Long bookingId, BookingIssueRequest request);

    Optional<BookingIssue> findForCurrentSlot(Booking booking);

    Map<Long, BookingIssue> findForCurrentSlots(List<Booking> bookings);

    PageResponse<BookingIssueResponse> getReportedIssues(User user, BookingIssueStatus issueStatus, int page, int size);

    BookingIssueResponse getReportedIssue(User user, Long issueId);

    BookingIssueResponse resolveReportedIssue(User user, Long issueId, ResolveBookingIssueRequest request);

    BookingIssueResponse respondToIssue(User user, Long issueId, TutorIssueResponseRequest request);
}