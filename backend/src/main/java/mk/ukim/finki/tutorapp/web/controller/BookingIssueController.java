package mk.ukim.finki.tutorapp.web.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.BookingIssueResponse;
import mk.ukim.finki.tutorapp.model.dto.TutorIssueResponseRequest;
import mk.ukim.finki.tutorapp.service.BookingIssueService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/booking-issues")
@RequiredArgsConstructor
public class BookingIssueController {

    private final BookingIssueService bookingIssueService;

    @PutMapping("/{issueId}/tutor-response")
    @PreAuthorize("hasRole('TUTOR')")
    public BookingIssueResponse respondToIssue(@AuthenticationPrincipal(expression = "user") User user,
                                               @PathVariable Long issueId,
                                               @Valid @RequestBody TutorIssueResponseRequest request
    ) {
        return bookingIssueService.respondToIssue(user, issueId, request
        );
    }
}