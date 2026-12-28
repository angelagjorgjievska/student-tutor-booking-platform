package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.model.Booking;
import mk.ukim.finki.tutorapp.model.Review;
import mk.ukim.finki.tutorapp.model.Subject;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.ReviewResponse;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.exceptions.ResourceNotFoundException;
import mk.ukim.finki.tutorapp.repository.BookingRepository;
import mk.ukim.finki.tutorapp.repository.ReviewRepository;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class ReviewServiceImplTest {

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private TutorProfileRepository tutorProfileRepository;

    private ReviewServiceImpl reviewService;

    @BeforeEach
    void setUp() {
        reviewService = new ReviewServiceImpl(
                reviewRepository,
                bookingRepository,
                tutorProfileRepository
        );
    }

    @Test
    void getTutorReviewsIncludesStudentAndBookedSubjectAlongsideExistingFields() {
        Review review = review(9L, 2L, "Ana", "Stojanova", "Mathematics");
        when(reviewRepository.findAllByTutor_IdAndBooking_Status(2L, BookingStatus.COMPLETED)).thenReturn(List.of(review));

        List<ReviewResponse> responses = reviewService.getTutorReviews(2L);

        assertThat(responses).hasSize(1);
        ReviewResponse response = responses.getFirst();
        assertThat(response.getId()).isEqualTo(review.getId());
        assertThat(response.getBookingId()).isEqualTo(review.getBooking().getId());
        assertThat(response.getTutorId()).isEqualTo(2L);
        assertThat(response.getStudentId()).isEqualTo(review.getStudent().getId());
        assertThat(response.getStudentName()).isEqualTo("Ana");
        assertThat(response.getStudentSurname()).isEqualTo("Stojanova");
        assertThat(response.getSubjectName()).isEqualTo("Mathematics");
        assertThat(response.getRating()).isEqualTo(4);
        assertThat(response.getComment()).isEqualTo("Clear explanations");
        assertThat(response.getCreatedAt()).isEqualTo(review.getCreatedAt());
        verify(reviewRepository).findAllByTutor_IdAndBooking_Status(2L, BookingStatus.COMPLETED);
    }

    @Test
    void getTutorReviewsMapsEachStudentAndEachBookedSubjectSeparately() {
        Review mathematicsReview = review(9L, 2L, "Ana", "Stojanova", "Mathematics");
        Review physicsReview = review(10L, 2L, "Petar", "Nikolov", "Physics");
        when(reviewRepository.findAllByTutor_IdAndBooking_Status(2L, BookingStatus.COMPLETED))
                .thenReturn(List.of(mathematicsReview, physicsReview));

        List<ReviewResponse> responses = reviewService.getTutorReviews(2L);

        assertThat(responses).hasSize(2);
        assertThat(responses).extracting(ReviewResponse::getStudentName)
                .containsExactly("Ana", "Petar");
        assertThat(responses).extracting(ReviewResponse::getStudentSurname)
                .containsExactly("Stojanova", "Nikolov");
        assertThat(responses).extracting(ReviewResponse::getSubjectName)
                .containsExactly("Mathematics", "Physics");
    }

    @Test
    void getTutorReviewsReturnsEmptyListWhenTutorHasNoReviews() {
        when(reviewRepository.findAllByTutor_IdAndBooking_Status(2L, BookingStatus.COMPLETED)).thenReturn(List.of());

        assertThat(reviewService.getTutorReviews(2L)).isEmpty();
        verify(reviewRepository).findAllByTutor_IdAndBooking_Status(2L, BookingStatus.COMPLETED);
    }

    @Test
    void refreshTutorRatingResetsAverageWhenNoCompletedLessonReviewsRemain() {
        TutorProfile tutor = new TutorProfile();
        tutor.setId(2L);
        tutor.setAverageRating(5.0);
        when(reviewRepository.averageRatingForTutor(2L)).thenReturn(null);

        reviewService.refreshTutorRating(tutor);

        assertThat(tutor.getAverageRating()).isZero();
        verify(tutorProfileRepository).save(tutor);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"STUDENT", "TUTOR"})
    void bookingReviewUsesTheAuthenticatedParticipantsUserId(Role role) {
        Review review = review(9L, 2L, "Ana", "Stojanova", "Mathematics");
        User caller = User.builder().id(role == Role.STUDENT ? 19L : 200L).role(role).build();
        if (role == Role.STUDENT) {
            when(reviewRepository.findByBooking_IdAndStudent_Id(29L, 19L))
                    .thenReturn(Optional.of(review));
        } else {
            when(reviewRepository.findByBooking_IdAndTutor_User_Id(29L, 200L))
                    .thenReturn(Optional.of(review));
        }

        ReviewResponse response = reviewService.getBookingReview(caller, 29L);

        assertThat(response.getId()).isEqualTo(9L);
        assertThat(response.getBookingId()).isEqualTo(29L);
        assertThat(response.getTutorId()).isEqualTo(2L);
        assertThat(response.getStudentId()).isEqualTo(19L);
        assertThat(response.getRating()).isEqualTo(4);
        assertThat(response.getComment()).isEqualTo("Clear explanations");
        assertThat(response.getSubjectName()).isEqualTo("Mathematics");
        assertThat(response.getCreatedAt()).isEqualTo(review.getCreatedAt());
        verifyNoInteractions(bookingRepository, tutorProfileRepository);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"STUDENT", "TUTOR"})
    void bookingReviewUnavailableToCallerReturnsNotFound(Role role) {
        User caller = User.builder().id(999L).role(role).build();
        if (role == Role.STUDENT) {
            when(reviewRepository.findByBooking_IdAndStudent_Id(29L, 999L)).thenReturn(Optional.empty());
        } else {
            when(reviewRepository.findByBooking_IdAndTutor_User_Id(29L, 999L)).thenReturn(Optional.empty());
        }

        assertThatThrownBy(() -> reviewService.getBookingReview(caller, 29L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Review not found");
        verifyNoInteractions(bookingRepository, tutorProfileRepository);
    }

    @Test
    void adminCannotUseParticipantBookingReviewLookup() {
        User admin = User.builder().id(99L).role(Role.ADMIN).build();

        assertThatThrownBy(() -> reviewService.getBookingReview(admin, 29L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Only booking participants can access this review");
        verifyNoInteractions(reviewRepository, bookingRepository, tutorProfileRepository);
    }

    private Review review(Long id, Long tutorId, String name, String surname, String subjectName) {
        User student = User.builder()
                .id(id + 10)
                .name(name)
                .surname(surname)
                .build();

        Subject subject = new Subject();
        subject.setName(subjectName);

        TutorProfile tutor = new TutorProfile();
        tutor.setId(tutorId);

        Booking booking = Booking.builder()
                .id(id + 20)
                .subject(subject)
                .build();

        Review review = new Review();
        review.setId(id);
        review.setBooking(booking);
        review.setTutor(tutor);
        review.setStudent(student);
        review.setRating(4);
        review.setComment("Clear explanations");
        review.setCreatedAt(LocalDateTime.of(2026, 10, 13, 10, 0));
        return review;
    }
}
