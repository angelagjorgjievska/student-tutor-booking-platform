package mk.ukim.finki.tutorapp.web.controller;

import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.PageResponse;
import mk.ukim.finki.tutorapp.model.enumerations.BookingIssueStatus;
import mk.ukim.finki.tutorapp.service.BookingIssueService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;
import mk.ukim.finki.tutorapp.model.dto.ResolveBookingIssueRequest;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import mk.ukim.finki.tutorapp.model.dto.BookingIssueResponse;

@RestController
@RequestMapping("/api/admin/booking-issues")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminBookingIssueController {

    private final BookingIssueService bookingIssueService;

    @GetMapping
    public PageResponse<BookingIssueResponse> getReportedIssues(@AuthenticationPrincipal(expression = "user") User user,
                                                                @RequestParam(defaultValue = "OPEN")
                                                                BookingIssueStatus issueStatus,
                                                                @RequestParam(defaultValue = "0") int page,
                                                                @RequestParam(defaultValue = "10") int size
    ) {
        return bookingIssueService.getReportedIssues(user, issueStatus, page, size);
    }

    @GetMapping("/{bookingId}")
    public BookingIssueResponse getReportedIssue(@AuthenticationPrincipal(expression = "user") User user,
                                                 @PathVariable Long bookingId) {
        return bookingIssueService.getReportedIssue(user, bookingId);
    }

    @PutMapping("/{bookingId}/resolve")
    public BookingIssueResponse resolveReportedIssue(@AuthenticationPrincipal(expression = "user") User user,
                                                     @PathVariable Long bookingId,
                                                     @Valid @RequestBody ResolveBookingIssueRequest request) {
        return bookingIssueService.resolveReportedIssue(user, bookingId, request);
    }


}
