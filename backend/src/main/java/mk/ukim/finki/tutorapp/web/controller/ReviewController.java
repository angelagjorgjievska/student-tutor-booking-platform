package mk.ukim.finki.tutorapp.web.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.ReviewReplyRequest;
import mk.ukim.finki.tutorapp.model.dto.ReviewRequest;
import mk.ukim.finki.tutorapp.model.dto.ReviewResponse;
import mk.ukim.finki.tutorapp.service.ReviewService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/reviews")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    @PostMapping
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<ReviewResponse> createReview(@AuthenticationPrincipal(expression = "user") User user,
                                                       @Valid @RequestBody ReviewRequest request) {
        return ResponseEntity.status(201).body(reviewService.createReview(user, request));
    }

    @GetMapping("/tutor/{tutorId}")
    public List<ReviewResponse> getTutorReviews(@PathVariable Long tutorId) {
        return reviewService.getTutorReviews(tutorId);
    }

    @GetMapping("/booking/{bookingId}")
    @PreAuthorize("hasAnyRole('STUDENT', 'TUTOR')")
    public ReviewResponse getBookingReview(@AuthenticationPrincipal(expression = "user") User user,
                                           @PathVariable Long bookingId) {
        return reviewService.getBookingReview(user, bookingId);
    }

    @PutMapping("/{reviewId}/reply")
    @PreAuthorize("hasRole('TUTOR')")
    public ReviewResponse saveTutorReply(@AuthenticationPrincipal(expression = "user") User user,
                                         @PathVariable Long reviewId,
                                         @Valid @RequestBody ReviewReplyRequest request) {
        return reviewService.saveTutorReply(user, reviewId, request);
    }

    @DeleteMapping("/{reviewId}/reply")
    @PreAuthorize("hasRole('TUTOR')")
    public ResponseEntity<Void> deleteTutorReply(@AuthenticationPrincipal(expression = "user") User user,
                                                 @PathVariable Long reviewId) {
        reviewService.deleteTutorReply(user, reviewId);

        return ResponseEntity.noContent().build();
    }
}
