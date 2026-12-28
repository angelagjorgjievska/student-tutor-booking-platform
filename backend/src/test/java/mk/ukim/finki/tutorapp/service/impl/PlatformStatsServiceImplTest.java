package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.SubjectStatus;
import mk.ukim.finki.tutorapp.repository.BookingRepository;
import mk.ukim.finki.tutorapp.repository.ReviewRepository;
import mk.ukim.finki.tutorapp.repository.SubjectRepository;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import mk.ukim.finki.tutorapp.repository.UserRepository;
import mk.ukim.finki.tutorapp.repository.BookingIssueRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlatformStatsServiceImplTest {

    @Mock
    private TutorProfileRepository tutorProfileRepository;

    @Mock
    private SubjectRepository subjectRepository;

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private ReviewRepository reviewRepository;
    @Mock private UserRepository userRepository;
    @Mock private BookingIssueRepository bookingIssueRepository;

    private PlatformStatsServiceImpl platformStatsService;

    @BeforeEach
    void setUp() {
        platformStatsService = new PlatformStatsServiceImpl(
                tutorProfileRepository,
                subjectRepository,
                bookingRepository,
                reviewRepository, userRepository, bookingIssueRepository
        );
    }

    @Test
    void getStatsReturnsHomepageStats() {
        when(tutorProfileRepository.count()).thenReturn(12L);
        when(subjectRepository.countByStatus(SubjectStatus.APPROVED)).thenReturn(8L);
        when(bookingRepository.countByStatus(BookingStatus.COMPLETED)).thenReturn(34L);
        when(reviewRepository.averageRating()).thenReturn(4.666);

        var response = platformStatsService.getStats();

        assertThat(response.getActiveTutors()).isEqualTo(12L);
        assertThat(response.getSubjects()).isEqualTo(8L);
        assertThat(response.getCompletedSessions()).isEqualTo(34L);
        assertThat(response.getAverageRating()).isEqualTo(4.7);
    }

    @Test
    void getStatsReturnsNullAverageRatingWhenThereAreNoReviews() {
        when(tutorProfileRepository.count()).thenReturn(0L);
        when(subjectRepository.countByStatus(SubjectStatus.APPROVED)).thenReturn(0L);
        when(bookingRepository.countByStatus(BookingStatus.COMPLETED)).thenReturn(0L);
        when(reviewRepository.averageRating()).thenReturn(null);

        var response = platformStatsService.getStats();

        assertThat(response.getAverageRating()).isNull();
    }
}
