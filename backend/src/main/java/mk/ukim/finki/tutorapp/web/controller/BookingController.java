package mk.ukim.finki.tutorapp.web.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.BookingIssueRequest;
import mk.ukim.finki.tutorapp.model.dto.BookingReliabilityResponse;
import mk.ukim.finki.tutorapp.model.dto.BookingCheckoutRequest;
import mk.ukim.finki.tutorapp.model.enumerations.BookingOutcomeFilter;
import mk.ukim.finki.tutorapp.model.enumerations.BookingSortOrder;
import mk.ukim.finki.tutorapp.service.BookingCheckoutService;
import mk.ukim.finki.tutorapp.model.dto.BookingResponse;
import mk.ukim.finki.tutorapp.model.dto.CancelBookingRequest;
import mk.ukim.finki.tutorapp.model.dto.PageResponse;
import mk.ukim.finki.tutorapp.model.enumerations.BookingFilter;
import mk.ukim.finki.tutorapp.service.BookingService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import mk.ukim.finki.tutorapp.model.dto.NotHeldBookingRequest;
import mk.ukim.finki.tutorapp.model.dto.RescheduleBookingRequest;

@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
public class BookingController {
    private final BookingService bookingService;
    private final BookingCheckoutService bookingCheckoutService;

    @PostMapping
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<BookingResponse> createBooking(
            @AuthenticationPrincipal(expression = "user") User user,
            @Valid @RequestBody BookingCheckoutRequest request
    ) {
        BookingResponse booking = bookingCheckoutService.checkout(
                user,
                request
        );

        return ResponseEntity.status(201).body(booking);
    }

    @PutMapping("/{id}/cancel")
    public ResponseEntity<Void> cancelBooking(@AuthenticationPrincipal(expression = "user") User user,
                                              @PathVariable Long id,
                                              @Valid @RequestBody(required = false) CancelBookingRequest request) {
        bookingService.cancelBooking(user, id, request);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/reschedule")
    @PreAuthorize("hasRole('STUDENT')")
    public BookingResponse rescheduleBooking(@AuthenticationPrincipal(expression = "user") User user,
                                             @PathVariable Long id,
                                             @Valid @RequestBody RescheduleBookingRequest request
    ) {
        return bookingService.rescheduleBooking(user, id, request);
    }

    @PutMapping("/{id}/complete")
    @PreAuthorize("hasRole('TUTOR')")
    public ResponseEntity<Void> completeBooking(@AuthenticationPrincipal(expression = "user") User user,
                                                @PathVariable Long id) {
        bookingService.completeBooking(user, id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/report-issue")
    @PreAuthorize("hasRole('STUDENT')")
    public BookingResponse reportIssue(@AuthenticationPrincipal(expression = "user") User user,
                                       @PathVariable Long id,
                                       @Valid @RequestBody BookingIssueRequest request) {
        return bookingService.reportIssue(user, id, request);
    }

    @GetMapping
    public PageResponse<BookingResponse> getMyBookingsPage(@AuthenticationPrincipal(expression = "user") User user,
                                                            @RequestParam(defaultValue = "0") int page,
                                                            @RequestParam(defaultValue = "10") int size,
                                                            @RequestParam(defaultValue = "ALL") BookingFilter filter,
                                                            @RequestParam(defaultValue = "ALL") BookingOutcomeFilter outcome,
                                                            @RequestParam(defaultValue = "false") boolean openIssues,
                                                            @RequestParam(required = false) BookingSortOrder sortOrder
    ) {
        return sortOrder == null
                ? bookingService.getMyBookingsPage(user, page, size, filter, outcome, openIssues)
                : bookingService.getMyBookingsPage(user, page, size, filter, outcome, openIssues, sortOrder);
    }

    @GetMapping("/calendar")
    @PreAuthorize("hasRole('STUDENT')")
    public java.util.List<BookingResponse> getStudentCalendar(
            @AuthenticationPrincipal(expression = "user") User user,
            @RequestParam @org.springframework.format.annotation.DateTimeFormat(pattern = "yyyy-MM")
            java.time.YearMonth month) {
        return bookingService.getStudentCalendar(user, month);
    }

    @GetMapping("/reliability")
    public BookingReliabilityResponse getMyReliability(@AuthenticationPrincipal(expression = "user") User user) {
        return bookingService.getMyReliability(user);
    }

    @GetMapping("/{id}")
    public BookingResponse getBookingById(@AuthenticationPrincipal(expression = "user") User user,
                                          @PathVariable Long id) {
        return bookingService.getBookingById(user, id);
    }

    @GetMapping("/subjects/count")
    @PreAuthorize("hasRole('STUDENT')")
    public long getStudentSubjectsCount(@AuthenticationPrincipal(expression = "user") User user) {
        return bookingService.getStudentSubjectsCount(user);
    }

    @PutMapping("/{id}/not-held")
    @PreAuthorize("hasRole('TUTOR')")
    public BookingResponse markBookingNotHeld(@AuthenticationPrincipal(expression = "user") User user,
                                              @PathVariable Long id,
                                              @Valid @RequestBody NotHeldBookingRequest request) {
        return bookingService.markBookingNotHeld(user, id, request);
    }
}
