package mk.ukim.finki.tutorapp.service.impl;

import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.AdminDashboardStatsResponse;
import mk.ukim.finki.tutorapp.model.dto.PlatformStatsResponse;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.SubjectStatus;
import mk.ukim.finki.tutorapp.repository.BookingRepository;
import mk.ukim.finki.tutorapp.repository.ReviewRepository;
import mk.ukim.finki.tutorapp.repository.SubjectRepository;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import mk.ukim.finki.tutorapp.service.PlatformStatsService;
import org.springframework.stereotype.Service;
import mk.ukim.finki.tutorapp.model.enumerations.BookingIssueStatus;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.repository.UserRepository;
import mk.ukim.finki.tutorapp.repository.BookingIssueRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PlatformStatsServiceImpl implements PlatformStatsService {

    private final TutorProfileRepository tutorProfileRepository;
    private final SubjectRepository subjectRepository;
    private final BookingRepository bookingRepository;
    private final ReviewRepository reviewRepository;
    private final UserRepository userRepository;
    private final BookingIssueRepository bookingIssueRepository;

    @Override
    public PlatformStatsResponse getStats() {
        return PlatformStatsResponse.builder()
                .activeTutors(tutorProfileRepository.count())
                .subjects(subjectRepository.countByStatus(SubjectStatus.APPROVED))
                .completedSessions(bookingRepository.countByStatus(BookingStatus.COMPLETED))
                .averageRating(roundToOneDecimal(reviewRepository.averageRating()))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public AdminDashboardStatsResponse getAdminStats(User user) {
        if (user == null || user.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Only administrators can access dashboard statistics");
        }

        return AdminDashboardStatsResponse.builder()
                .studentCount(userRepository.countByRole(Role.STUDENT))
                .tutorCount(userRepository.countByRole(Role.TUTOR))
                .pendingSubjectCount(
                        subjectRepository.countByStatus(SubjectStatus.PENDING)
                )
                .openIssueCount(
                        bookingIssueRepository.countByStatus(
                                BookingIssueStatus.OPEN
                        )
                )
                .build();
    }

    private Double roundToOneDecimal(Double value) {
        if (value == null) {
            return null;
        }
        return Math.round(value * 10.0) / 10.0;
    }
}
