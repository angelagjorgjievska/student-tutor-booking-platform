package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.model.AvailabilitySlot;
import mk.ukim.finki.tutorapp.model.Subject;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.TutorSubject;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.TutorProfileRequest;
import mk.ukim.finki.tutorapp.model.dto.TutorProfileResponse;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.model.exceptions.BadRequestException;
import mk.ukim.finki.tutorapp.model.exceptions.ConflictException;
import mk.ukim.finki.tutorapp.model.exceptions.ResourceNotFoundException;
import mk.ukim.finki.tutorapp.repository.AvailabilitySlotRepository;
import mk.ukim.finki.tutorapp.repository.BookingRepository;
import mk.ukim.finki.tutorapp.repository.ReviewRepository;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import mk.ukim.finki.tutorapp.repository.TutorSubjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TutorServiceImplTest {

    @Mock
    private TutorProfileRepository tutorRepository;

    @Mock
    private TutorSubjectRepository tutorSubjectRepository;

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private AvailabilitySlotRepository availabilitySlotRepository;

    @Mock
    private BookingRepository bookingRepository;

    private TutorServiceImpl tutorService;

    @BeforeEach
    void setUp() {
        tutorService = new TutorServiceImpl(
                tutorRepository,
                tutorSubjectRepository,
                reviewRepository,
                availabilitySlotRepository,
                bookingRepository
        );
    }

    @Test
    void createTutorProfileInitializesDefaultsAndTrimsFields() {
        User tutorUser = user(20L);
        TutorProfileRequest request = profileRequest("  Math tutor  ", "  Algebra and calculus  ", "  https://img.test/a.png  ");

        when(tutorRepository.existsByUser_Id(tutorUser.getId())).thenReturn(false);
        when(tutorRepository.save(any(TutorProfile.class))).thenAnswer(invocation -> {
            TutorProfile profile = invocation.getArgument(0);
            profile.setId(2L);
            return profile;
        });
        when(tutorSubjectRepository.findAllByTutorProfile_Id(2L)).thenReturn(List.of());

        TutorProfileResponse response = tutorService.createTutorProfile(tutorUser, request);

        assertThat(response.getId()).isEqualTo(2L);
        assertThat(response.getUserId()).isEqualTo(tutorUser.getId());
        assertThat(response.getEmail()).isEqualTo(tutorUser.getEmail());
        assertThat(response.getHeadline()).isEqualTo("Math tutor");
        assertThat(response.getBio()).isEqualTo("Algebra and calculus");
        assertThat(response.getProfileImageUrl()).isEqualTo("https://img.test/a.png");
        assertThat(response.getAverageRating()).isEqualTo(0.0);
        assertThat(response.getReviewCount()).isZero();
        assertThat(response.getTotalSessions()).isZero();
    }

    @Test
    void createTutorProfileRejectsDuplicateProfile() {
        User tutorUser = user(20L);

        when(tutorRepository.existsByUser_Id(tutorUser.getId())).thenReturn(true);

        assertThatThrownBy(() -> tutorService.createTutorProfile(tutorUser, profileRequest("Tutor", "Bio", null)))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Tutor profile already exists for this user");

        verify(tutorRepository, never()).save(any());
    }

    @Test
    void getMyProfileIncludesSubjects() {
        User tutorUser = user(20L);
        TutorProfile profile = tutorProfile(2L, tutorUser);
        Subject subject = subject(5L, "Physics");
        TutorSubject tutorSubject = tutorSubject(9L, profile, subject, 800.0);

        when(tutorRepository.findByUser_Id(tutorUser.getId())).thenReturn(Optional.of(profile));
        when(tutorSubjectRepository.findAllByTutorProfile_Id(profile.getId())).thenReturn(List.of(tutorSubject));

        TutorProfileResponse response = tutorService.getMyProfile(tutorUser);

        assertThat(response.getId()).isEqualTo(profile.getId());
        assertThat(response.getSubjects()).hasSize(1);
        assertThat(response.getSubjects().get(0).getSubjectName()).isEqualTo("Physics");
        assertThat(response.getSubjects().get(0).getPrice()).isEqualByComparingTo(BigDecimal.valueOf(800.0));
    }

    @Test
    void updateTutorProfileRejectsMissingProfile() {
        User tutorUser = user(20L);

        when(tutorRepository.findByUser_Id(tutorUser.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> tutorService.updateTutorProfile(tutorUser, profileRequest("Tutor", "Bio", null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Tutor profile not found");

        verify(tutorRepository, never()).save(any());
    }

    @Test
    void getTutorsBySubjectReturnsOnlyTutorsTeachingSubject() {
        User tutorUser = user(20L);
        TutorProfile profile = tutorProfile(2L, tutorUser);
        Subject subject = subject(5L, "Mathematics");
        TutorSubject tutorSubject = tutorSubject(9L, profile, subject, 900.0);

        when(tutorSubjectRepository.findAllBySubject_Id(subject.getId())).thenReturn(List.of(tutorSubject));
        when(tutorSubjectRepository.findAllByTutorProfile_IdIn(List.of(profile.getId()))).thenReturn(List.of(tutorSubject));

        List<TutorProfileResponse> response = tutorService.getTutorsBySubject(subject.getId());

        assertThat(response).hasSize(1);
        assertThat(response.get(0).getId()).isEqualTo(profile.getId());
        assertThat(response.get(0).getSubjects()).hasSize(1);
        assertThat(response.get(0).getSubjects().get(0).getSubjectName()).isEqualTo("Mathematics");
    }

    @Test
    void getFeaturedTutorsReturnsTopRatedTutorsWithSubjects() {
        Subject mathematics = subject(5L, "Mathematics");
        TutorProfile tutor = tutorProfile(2L, user(20L, "Ana", "Petrova"));
        tutor.setAverageRating(4.9);
        tutor.setTotalSessions(30);
        when(bookingRepository.countCompletedBookingsByTutorIds(List.of(tutor.getId()), BookingStatus.COMPLETED))
                .thenReturn(List.<Object[]>of(new Object[]{tutor.getId(), 2L}));
        TutorSubject tutorSubject = tutorSubject(9L, tutor, mathematics, 900.0);

        when(tutorRepository.findFeaturedTutors(0.0, org.springframework.data.domain.PageRequest.of(0, 3)))
                .thenReturn(List.of(tutor));
        when(tutorSubjectRepository.findAllByTutorProfile_IdIn(List.of(tutor.getId()))).thenReturn(List.of(tutorSubject));
        when(reviewRepository.countReviewsByTutorIds(List.of(tutor.getId()))).thenReturn(List.<Object[]>of(new Object[]{tutor.getId(), 38L}));
        when(availabilitySlotRepository.findFutureAvailableSlotsForTutors(eq(List.of(tutor.getId())), any()))
                .thenReturn(List.of(availabilitySlot(4L, tutor, LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(1).plusHours(1))));

        List<TutorProfileResponse> response = tutorService.getFeaturedTutors();

        assertThat(response).hasSize(1);
        assertThat(response.get(0).getReviewCount()).isEqualTo(38L);
        assertThat(response.get(0).getNextAvailableSlot()).isNotNull();
        assertThat(response.get(0).getAverageRating()).isEqualTo(4.9);
        assertThat(response.get(0).getTotalSessions()).isEqualTo(2);
        assertThat(response.get(0).getSubjects()).hasSize(1);
        assertThat(response.get(0).getSubjects().get(0).getSubjectName()).isEqualTo("Mathematics");
    }

    @Test
    void profileSessionCountReflectsCurrentCompletedBookings() {
        User user = user(20L);
        TutorProfile tutor = tutorProfile(2L, user);
        tutor.setTotalSessions(99);
        when(tutorRepository.findByUser_Id(20L)).thenReturn(Optional.of(tutor));
        when(bookingRepository.countByTutor_IdAndStatus(2L, BookingStatus.COMPLETED))
                .thenReturn(2L, 1L);

        assertThat(tutorService.getMyProfile(user).getTotalSessions()).isEqualTo(2);
        assertThat(tutorService.getMyProfile(user).getTotalSessions()).isEqualTo(1);
    }

    @Test
    void getFeaturedTutorsReturnsEmptyListWhenThereAreNoRatedTutors() {
        when(tutorRepository.findFeaturedTutors(0.0, org.springframework.data.domain.PageRequest.of(0, 3)))
                .thenReturn(List.of());

        List<TutorProfileResponse> response = tutorService.getFeaturedTutors();

        assertThat(response).isEmpty();
        verify(tutorSubjectRepository, never()).findAllByTutorProfile_IdIn(any());
        verify(reviewRepository, never()).countReviewsByTutorIds(any());
        verify(availabilitySlotRepository, never()).findFutureAvailableSlotsForTutors(any(), any());
        verify(bookingRepository, never()).countBookingsByTutorIds(any(), any(), any());
    }

    @Test
    void featuredTutorsCalculateCancellationRatesInOneBatch() {
        TutorProfile first = tutorProfile(2L, user(20L));
        TutorProfile second = tutorProfile(3L, user(30L));
        TutorProfile withoutBookings = tutorProfile(4L, user(40L));
        List<Long> ids = List.of(2L, 3L, 4L);

        when(tutorRepository.findFeaturedTutors(0.0, PageRequest.of(0, 3)))
                .thenReturn(List.of(first, second, withoutBookings));
        when(bookingRepository.countBookingsByTutorIds(ids, BookingStatus.CANCELLED, Role.TUTOR))
                .thenReturn(List.of(new Object[]{2L, 8L, 2L}, new Object[]{3L, 5L, 0L}));

        List<TutorProfileResponse> responses = tutorService.getFeaturedTutors();

        assertThat(responses).extracting(TutorProfileResponse::getTutorCancellationRate)
                .containsExactly(25.0, 0.0, 0.0);
        verify(bookingRepository).countBookingsByTutorIds(ids, BookingStatus.CANCELLED, Role.TUTOR);
        verify(bookingRepository, never()).countByTutor_Id(any());
        verify(bookingRepository, never()).countByTutor_IdAndStatusAndCancelledBy(any(), any(), any());
    }

    @Test
    void profilesByIdsPreserveRequestedOrderAndUseBatchQueries() {
        TutorProfile first = tutorProfile(2L, user(20L));
        TutorProfile second = tutorProfile(3L, user(30L));
        List<Long> ids = List.of(3L, 2L);
        when(tutorRepository.findAllByIdIn(ids)).thenReturn(List.of(first, second));
        when(bookingRepository.countBookingsByTutorIds(ids, BookingStatus.CANCELLED, Role.TUTOR))
                .thenReturn(List.<Object[]>of(new Object[]{3L, 4L, 1L}));

        List<TutorProfileResponse> responses = tutorService.getTutorProfilesByIds(ids);

        assertThat(responses).extracting(TutorProfileResponse::getId).containsExactly(3L, 2L);
        assertThat(responses).extracting(TutorProfileResponse::getTutorCancellationRate)
                .containsExactly(25.0, 0.0);
        verify(tutorSubjectRepository).findAllByTutorProfile_IdIn(ids);
        verify(reviewRepository).countReviewsByTutorIds(ids);
        verify(bookingRepository).countBookingsByTutorIds(ids, BookingStatus.CANCELLED, Role.TUTOR);
        verify(tutorRepository, never()).findByUser_Id(any());
    }

    @Test
    void profilesByIdsWithNoIdsDoNotQueryRepositories() {
        assertThat(tutorService.getTutorProfilesByIds(List.of())).isEmpty();
        verify(tutorRepository, never()).findAllByIdIn(any());
        verify(bookingRepository, never()).countBookingsByTutorIds(any(), any(), any());
    }

    @Test
    void searchTutorsReturnsPagedResultsWithFiltersAndSubjects() {
        Subject mathematics = subject(5L, "Mathematics");
        TutorProfile tutor = tutorProfile(2L, user(20L, "Ana", "Petrova"));
        TutorSubject tutorSubject = tutorSubject(9L, tutor, mathematics, 900.0);
        LocalDate availabilityDate = LocalDate.of(2026, 6, 1);

        when(tutorRepository.searchTutors(
                eq(mathematics.getId()),
                eq("ana"),
                eq(BigDecimal.valueOf(500.0)),
                eq(BigDecimal.valueOf(1000.0)),
                eq(4.0),
                eq(true),
                eq(availabilityDate.atStartOfDay()),
                eq(availabilityDate.plusDays(1).atStartOfDay()),
                anyBoolean(),
                any(),
                any(),
                eq("topRated"),
                any(PageRequest.class)
        )).thenReturn(new PageImpl<>(List.of(tutor), PageRequest.of(0, 10), 1));
        when(tutorSubjectRepository.findAllByTutorProfile_IdIn(List.of(tutor.getId()))).thenReturn(List.of(tutorSubject));
        when(reviewRepository.countReviewsByTutorIds(List.of(tutor.getId()))).thenReturn(List.<Object[]>of(new Object[]{tutor.getId(), 12L}));
        when(availabilitySlotRepository.findFutureAvailableSlotsForTutors(eq(List.of(tutor.getId())), any()))
                .thenReturn(List.of(availabilitySlot(4L, tutor, availabilityDate.atTime(9, 0), availabilityDate.atTime(10, 0))));

        var response = tutorService.searchTutors(
                mathematics.getId(),
                " Ana ",
                BigDecimal.valueOf(500.0),
                BigDecimal.valueOf(1000.0),
                4.0,
                availabilityDate,
                null,
                null,
                null,
                0,
                10,
                "topRated"
        );

        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getSubjects()).hasSize(1);
        assertThat(response.getContent().get(0).getReviewCount()).isEqualTo(12L);
        assertThat(response.getContent().get(0).getNextAvailableSlot()).isEqualTo(availabilityDate.atTime(9, 0));
        assertThat(response.getContent().get(0).getSubjects().get(0).getPrice()).isEqualByComparingTo(BigDecimal.valueOf(900.0));
        assertThat(response.getTotalElements()).isEqualTo(1);
    }

    @Test
    void searchTutorsRejectsInvalidPriceRange() {
        assertThatThrownBy(() -> tutorService.searchTutors(null, null, BigDecimal.valueOf(1000.0), BigDecimal.valueOf(500.0), null, null, null, null, null, 0, 10, "topRated"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Minimum price cannot be greater than maximum price");

        verify(tutorRepository, never()).searchTutors(
                any(),
                any(),
                any(),
                any(),
                any(),
                anyBoolean(),
                any(),
                any(),
                anyBoolean(),
                any(),
                any(),
                any(),
                any()
        );
    }

    @Test
    void searchTutorsSupportsAvailabilityDateRangeAndPriceSort() {
        TutorProfile tutor = tutorProfile(2L, user(20L, "Ana", "Petrova"));
        LocalDate from = LocalDate.of(2026, 6, 1);
        LocalDate to = LocalDate.of(2026, 6, 7);

        when(tutorRepository.searchTutors(
                eq(null),
                eq(null),
                eq(null),
                eq(null),
                eq(null),
                eq(true),
                eq(from.atStartOfDay()),
                eq(to.plusDays(1).atStartOfDay()),
                eq(false),
                any(),
                any(LocalDateTime.class),
                eq("priceAsc"),
                any(PageRequest.class)
        )).thenReturn(new PageImpl<>(List.of(tutor), PageRequest.of(0, 10), 1));
        when(tutorSubjectRepository.findAllByTutorProfile_IdIn(List.of(tutor.getId()))).thenReturn(List.of());
        when(reviewRepository.countReviewsByTutorIds(List.of(tutor.getId()))).thenReturn(List.of());
        when(availabilitySlotRepository.findFutureAvailableSlotsForTutors(eq(List.of(tutor.getId())), any())).thenReturn(List.of());

        var response = tutorService.searchTutors(null, null, null, null, null, null, from, to, null, 0, 10, "priceAsc");

        assertThat(response.getContent()).hasSize(1);
    }

    private TutorProfileRequest profileRequest(String headline, String bio, String profileImageUrl) {
        TutorProfileRequest request = new TutorProfileRequest();
        request.setHeadline(headline);
        request.setBio(bio);
        request.setProfileImageUrl(profileImageUrl);
        return request;
    }

    private TutorSubject tutorSubject(Long id, TutorProfile tutorProfile, Subject subject, Double price) {
        TutorSubject tutorSubject = new TutorSubject();
        tutorSubject.setId(id);
        tutorSubject.setTutorProfile(tutorProfile);
        tutorSubject.setSubject(subject);
        tutorSubject.setPrice(BigDecimal.valueOf(price));
        return tutorSubject;
    }

    private AvailabilitySlot availabilitySlot(Long id, TutorProfile tutor, LocalDateTime start, LocalDateTime end) {
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setId(id);
        slot.setTutor(tutor);
        slot.setStartTime(start);
        slot.setEndTime(end);
        slot.setBooked(false);
        return slot;
    }

    private TutorProfile tutorProfile(Long id, User user) {
        TutorProfile tutor = new TutorProfile();
        tutor.setId(id);
        tutor.setUser(user);
        tutor.setHeadline("Math tutor");
        tutor.setBio("Bio");
        tutor.setProfileImageUrl("https://img.test/a.png");
        tutor.setAverageRating(0.0);
        tutor.setTotalSessions(0);
        return tutor;
    }

    private Subject subject(Long id, String name) {
        Subject subject = new Subject();
        subject.setId(id);
        subject.setName(name);
        return subject;
    }

    private User user(Long id) {
        return user(id, null, null);
    }

    private User user(Long id, String name, String surname) {
        return User.builder()
                .id(id)
                .name(name)
                .surname(surname)
                .username("tutor" + id)
                .email("tutor" + id + "@example.com")
                .password("encoded")
                .role(Role.TUTOR)
                .build();
    }
}
