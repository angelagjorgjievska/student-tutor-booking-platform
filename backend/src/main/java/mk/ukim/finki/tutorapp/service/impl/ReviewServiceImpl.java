package mk.ukim.finki.tutorapp.service.impl;

import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.Booking;
import mk.ukim.finki.tutorapp.model.Review;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.ReviewReplyRequest;
import mk.ukim.finki.tutorapp.model.dto.ReviewRequest;
import mk.ukim.finki.tutorapp.model.dto.ReviewResponse;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.model.exceptions.BadRequestException;
import mk.ukim.finki.tutorapp.model.exceptions.ConflictException;
import mk.ukim.finki.tutorapp.model.exceptions.ResourceNotFoundException;
import mk.ukim.finki.tutorapp.repository.BookingRepository;
import mk.ukim.finki.tutorapp.repository.ReviewRepository;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import mk.ukim.finki.tutorapp.service.ReviewService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {

    private final ReviewRepository reviewRepository;
    private final BookingRepository bookingRepository;
    private final TutorProfileRepository tutorProfileRepository;

    @Override
    @Transactional
    public ReviewResponse createReview(User user, ReviewRequest request) {
        Booking booking = bookingRepository.findWithLockingById(request.getBookingId())
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

        if (!booking.getStudent().getId().equals(user.getId())) {
            throw new AccessDeniedException("Only the booking student can review this booking");
        }

        if (booking.getStatus() != BookingStatus.COMPLETED) {
            throw new BadRequestException("Only completed bookings can be reviewed");
        }

        if (reviewRepository.existsByBooking_Id(booking.getId())) {
            throw new ConflictException("Booking already reviewed");
        }

        Review review = new Review();
        review.setBooking(booking);
        review.setTutor(booking.getTutor());
        review.setStudent(user);
        review.setRating(request.getRating());
        review.setComment(trimToNull(request.getComment()));

        Review saved = reviewRepository.save(review);
        refreshTutorRating(booking.getTutor());

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReviewResponse> getTutorReviews(Long tutorId) {
        return reviewRepository.findAllByTutor_IdAndBooking_Status(tutorId, BookingStatus.COMPLETED)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ReviewResponse getBookingReview(User user, Long bookingId) {
        Optional<Review> review;

        if (user.getRole() == Role.STUDENT) {
            review = reviewRepository.findByBooking_IdAndStudent_Id(bookingId, user.getId());
        } else if (user.getRole() == Role.TUTOR) {
            review = reviewRepository.findByBooking_IdAndTutor_User_Id(bookingId, user.getId());
        } else {
            throw new AccessDeniedException("Only booking participants can access this review");
        }

        Review savedReview = review.orElseThrow(() -> new ResourceNotFoundException("Review not found"));

        return mapToResponse(savedReview);
    }

    @Override
    @Transactional
    public ReviewResponse saveTutorReply(User user, Long reviewId, ReviewReplyRequest request) {
        Review review = getReviewForTutor(user, reviewId);

        String reply = trimToNull(request.getReply());

        if (reply == null) {
            throw new BadRequestException("Please enter a reply");
        }

        if (reply.length() > 1000) {
            throw new BadRequestException("Reply must not exceed 1000 characters");
        }

        review.setTutorReply(reply);
        review.setTutorRepliedAt(LocalDateTime.now());

        return mapToResponse(reviewRepository.save(review));
    }

    @Override
    @Transactional
    public void deleteTutorReply(User user, Long reviewId) {
        Review review = getReviewForTutor(user, reviewId);

        review.setTutorReply(null);
        review.setTutorRepliedAt(null);

        reviewRepository.save(review);
    }

    private Review getReviewForTutor(User user, Long reviewId) {
        if (user == null || user.getRole() != Role.TUTOR) {
            throw new AccessDeniedException("Only tutors can reply to reviews");
        }

        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found"));

        Long tutorUserId = review.getTutor().getUser().getId();

        if (!tutorUserId.equals(user.getId())) {
            throw new AccessDeniedException("You can only reply to reviews for your own profile");
        }

        return review;
    }

    @Override
    @Transactional
    public void refreshTutorRating(TutorProfile tutor) {
        Double averageRating = reviewRepository.averageRatingForTutor(tutor.getId());
        tutor.setAverageRating(averageRating == null ? 0.0 : averageRating);
        tutorProfileRepository.save(tutor);
    }

    private ReviewResponse mapToResponse(Review review) {
        return ReviewResponse.builder()
                .id(review.getId())
                .bookingId(review.getBooking().getId())
                .tutorId(review.getTutor().getId())
                .studentId(review.getStudent().getId())
                .studentName(review.getStudent().getName())
                .studentSurname(review.getStudent().getSurname())
                .subjectName(review.getBooking().getSubject().getName())
                .rating(review.getRating())
                .comment(review.getComment())
                .createdAt(review.getCreatedAt())
                .tutorReply(review.getTutorReply())
                .tutorRepliedAt(review.getTutorRepliedAt())
                .build();
    }

    private String trimToNull(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return value.trim();
    }
}
