package mk.ukim.finki.tutorapp.service;

import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.dto.ReviewReplyRequest;
import mk.ukim.finki.tutorapp.model.dto.ReviewRequest;
import mk.ukim.finki.tutorapp.model.dto.ReviewResponse;

import java.util.List;

public interface ReviewService {
    ReviewResponse createReview(User user, ReviewRequest request);

    List<ReviewResponse> getTutorReviews(Long tutorId);

    ReviewResponse getBookingReview(User user, Long bookingId);

    ReviewResponse saveTutorReply(User user, Long reviewId, ReviewReplyRequest request);

    void deleteTutorReply(User user, Long reviewId);

    void refreshTutorRating(TutorProfile tutor);
}
