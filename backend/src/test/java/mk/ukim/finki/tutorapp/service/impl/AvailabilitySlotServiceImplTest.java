package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.model.AvailabilitySlot;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.SlotRequest;
import mk.ukim.finki.tutorapp.model.dto.SlotResponse;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.model.exceptions.BadRequestException;
import mk.ukim.finki.tutorapp.model.exceptions.ConflictException;
import mk.ukim.finki.tutorapp.model.exceptions.ResourceNotFoundException;
import mk.ukim.finki.tutorapp.repository.AvailabilitySlotRepository;
import mk.ukim.finki.tutorapp.repository.BookingRepository;
import mk.ukim.finki.tutorapp.repository.BookingHistoryRepository;
import mk.ukim.finki.tutorapp.repository.TutorGoogleConnectionRepository;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AvailabilitySlotServiceImplTest {

    private static final LocalDateTime HOLD_NOW = LocalDateTime.of(2026, 10, 19, 12, 0);

    @Mock
    private AvailabilitySlotRepository slotRepository;

    @Mock
    private TutorProfileRepository tutorRepository;

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private BookingHistoryRepository bookingHistoryRepository;

    @Mock
    private TutorGoogleConnectionRepository googleConnectionRepository;

    private AvailabilitySlotServiceImpl slotService;

    @BeforeEach
    void setUp() {
        slotService = new AvailabilitySlotServiceImpl(
                slotRepository, tutorRepository, bookingRepository,
                bookingHistoryRepository, googleConnectionRepository
        );
        lenient().when(googleConnectionRepository.hasConnectedAccount(20L)).thenReturn(true);
    }

    @Test
    void createSlotUsesAuthenticatedTutorProfile() {
        User tutorUser = user(20L);
        TutorProfile tutor = tutorProfile(2L, tutorUser);
        LocalDateTime start = LocalDateTime.now().plusDays(1);

        SlotRequest request = slotRequest(
                start,
                start.plusMinutes(60)
        );

        when(tutorRepository.findByUser_Id(tutorUser.getId())).thenReturn(Optional.of(tutor));
        when(slotRepository.existsByTutorIdAndStartTimeLessThanAndEndTimeGreaterThan(
                eq(tutor.getId()),
                eq(request.getEnd()),
                eq(request.getStart())
        )).thenReturn(false);
        when(slotRepository.save(any(AvailabilitySlot.class))).thenAnswer(invocation -> {
            AvailabilitySlot slot = invocation.getArgument(0);
            slot.setId(7L);
            return slot;
        });

        SlotResponse response = slotService.createSlot(tutorUser, request);

        assertThat(response.getId()).isEqualTo(7L);
        assertThat(response.getTutorId()).isEqualTo(tutor.getId());
        assertThat(response.getStart()).isEqualTo(request.getStart());
        assertThat(response.getEnd()).isEqualTo(request.getEnd());
        assertThat(response.isBooked()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(longs = {2700, 5400, 3601})
    void createSlotRejectsInvalidDuration(long durationSeconds) {
        User tutorUser = user(20L);

        LocalDateTime start = LocalDateTime.now().plusDays(1);

        SlotRequest request = slotRequest(
                start,
                start.plusSeconds(durationSeconds)
        );

        assertThatThrownBy(() -> slotService.createSlot(tutorUser, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Slot must last exactly 60 minutes");

        verify(slotRepository, never()).save(any(AvailabilitySlot.class));
    }

    @Test
    void createSlotRejectsInvalidTimeRange() {
        User tutorUser = user(20L);
        LocalDateTime start = LocalDateTime.now().plusDays(1);

        assertThatThrownBy(() -> slotService.createSlot(tutorUser, slotRequest(start, start)))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Slot end time must be after start time");

        verify(tutorRepository, never()).findByUser_Id(any());
        verify(slotRepository, never()).save(any());
    }

    @Test
    void createSlotRejectsOverlappingSlot() {
        User tutorUser = user(20L);
        TutorProfile tutor = tutorProfile(2L, tutorUser);
        LocalDateTime start = LocalDateTime.now().plusDays(1);
        AvailabilitySlot existing = availabilitySlot(5L, tutor, start.plusMinutes(30), start.plusHours(2));

        when(tutorRepository.findByUser_Id(tutorUser.getId())).thenReturn(Optional.of(tutor));
        when(slotRepository.existsByTutorIdAndStartTimeLessThanAndEndTimeGreaterThan(
                tutor.getId(),
                start.plusHours(1),
                start
        )).thenReturn(true);

        assertThatThrownBy(() -> slotService.createSlot(tutorUser, slotRequest(start, start.plusHours(1))))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Slot overlaps with an existing slot");

        verify(slotRepository, never()).save(any());
    }

    @Test
    void getAvailableSlotsReturnsOnlyFutureUnbookedSlots() {
        TutorProfile tutor = tutorProfile(2L, user(20L));
        LocalDateTime start = LocalDateTime.now().plusDays(1);

        AvailabilitySlot availableSlot = availabilitySlot(
                5L,
                tutor,
                start,
                start.plusHours(1)
        );

        when(tutorRepository.findById(tutor.getId())).thenReturn(Optional.of(tutor));

        when(slotRepository.findFutureAvailableSlotsForTutors(
                eq(List.of(tutor.getId())),
                any(LocalDateTime.class)
        )).thenReturn(List.of(availableSlot));

        List<SlotResponse> response =
                slotService.getAvailableSlots(tutor.getId());

        assertThat(response).hasSize(1);
        assertThat(response.get(0).getId())
                .isEqualTo(availableSlot.getId());
        assertThat(response.get(0).isBooked()).isFalse();
    }

    @Test
    void createSlotRequiresTutorProfile() {
        User tutorUser = user(20L);
        LocalDateTime start = LocalDateTime.now().plusDays(1);

        when(tutorRepository.findByUser_Id(tutorUser.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> slotService.createSlot(tutorUser, slotRequest(start, start.plusHours(1))))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Tutor profile not found");

        verify(slotRepository, never()).save(any());
    }

    @Test
    void getTutorCalendarSlotsReturnsBookedAndAvailableSlotsInDateRange() {
        TutorProfile tutor = tutorProfile(2L, user(20L));
        LocalDate from = LocalDate.of(2026, 6, 1);
        LocalDate to = LocalDate.of(2026, 6, 30);
        AvailabilitySlot availableSlot = availabilitySlot(5L, tutor, LocalDateTime.of(2026, 6, 27, 9, 0), LocalDateTime.of(2026, 6, 27, 10, 0));
        AvailabilitySlot bookedSlot = availabilitySlot(6L, tutor, LocalDateTime.of(2026, 6, 27, 10, 30), LocalDateTime.of(2026, 6, 27, 11, 30));
        bookedSlot.setBooked(true);

        when(tutorRepository.findById(tutor.getId())).thenReturn(Optional.of(tutor));
        when(slotRepository.findByTutorIdAndStartTimeGreaterThanEqualAndStartTimeLessThanOrderByStartTimeAsc(
                tutor.getId(),
                from.atStartOfDay(),
                to.plusDays(1).atStartOfDay()
        )).thenReturn(List.of(availableSlot, bookedSlot));

        List<SlotResponse> response = slotService.getTutorCalendarSlots(tutor.getId(), from, to);

        assertThat(response).hasSize(2);
        assertThat(response.get(0).isBooked()).isFalse();
        assertThat(response.get(1).isBooked()).isTrue();
    }

    @Test
    void getTutorCalendarSlotsRejectsInvalidDateRange() {
        assertThatThrownBy(() -> slotService.getTutorCalendarSlots(2L, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 6, 1)))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("From date cannot be after to date");

        verify(tutorRepository, never()).existsById(any());
        verify(slotRepository, never()).findByTutorIdAndStartTimeGreaterThanEqualAndStartTimeLessThanOrderByStartTimeAsc(any(), any(), any());
    }

    @Test
    void holdSlotReservesForFiveMinutesWithoutBookingTheSlot() {
        User student = student(10L);
        AvailabilitySlot slot = slotForHold();
        when(slotRepository.findWithLockingById(slot.getId())).thenReturn(Optional.of(slot));

        LocalDateTime heldUntil;
        try (MockedStatic<LocalDateTime> time = mockStatic(LocalDateTime.class)) {
            time.when(LocalDateTime::now).thenReturn(HOLD_NOW);
            heldUntil = slotService.holdSlot(student, slot.getId());
        }

        assertThat(heldUntil).isEqualTo(HOLD_NOW.plusMinutes(5));
        assertThat(slot.getHeldUntil()).isEqualTo(heldUntil);
        assertThat(slot.getHeldBy()).isSameAs(student);
        assertThat(slot.isBooked()).isFalse();
        verify(slotRepository).save(slot);
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 180, 300})
    void holdCannotExtendBeyondSessionStart(long secondsUntilStart) {
        AvailabilitySlot slot = slotForHold();
        slot.setStartTime(HOLD_NOW.plusSeconds(secondsUntilStart));
        slot.setEndTime(slot.getStartTime().plusHours(1));
        User student = student(10L);
        when(slotRepository.findWithLockingById(slot.getId())).thenReturn(Optional.of(slot));

        LocalDateTime heldUntil;
        try (MockedStatic<LocalDateTime> time = mockStatic(LocalDateTime.class)) {
            time.when(LocalDateTime::now).thenReturn(HOLD_NOW);
            heldUntil = slotService.holdSlot(student, slot.getId());
        }

        assertThat(heldUntil).isEqualTo(slot.getStartTime());
        assertThat(slot.getHeldUntil()).isEqualTo(heldUntil);
        assertThat(slot.getHeldBy()).isSameAs(student);
        assertThat(slot.isBooked()).isFalse();
    }

    @Test
    void repeatingHoldAsSameStudentDoesNotRestartFiveMinuteTimer() {
        AvailabilitySlot slot = slotForHold();
        User student = student(10L);
        User sameStudentInAnotherRequest = student(10L);
        LocalDateTime later = HOLD_NOW.plusMinutes(2);
        when(slotRepository.findWithLockingById(slot.getId())).thenReturn(Optional.of(slot));

        LocalDateTime firstExpiry;
        LocalDateTime repeatedExpiry;
        try (MockedStatic<LocalDateTime> time = mockStatic(LocalDateTime.class)) {
            time.when(LocalDateTime::now).thenReturn(HOLD_NOW);
            firstExpiry = slotService.holdSlot(student, slot.getId());

            time.when(LocalDateTime::now).thenReturn(later);
            repeatedExpiry = slotService.holdSlot(sameStudentInAnotherRequest, slot.getId());
        }

        assertThat(firstExpiry).isEqualTo(HOLD_NOW.plusMinutes(5));
        assertThat(repeatedExpiry).isEqualTo(firstExpiry);
        assertThat(slot.getHeldUntil()).isEqualTo(firstExpiry);
        assertThat(slot.getHeldBy().getId()).isEqualTo(student.getId());
        assertThat(slot.isBooked()).isFalse();
        verify(slotRepository).save(slot);
    }

    @Test
    void anotherStudentCannotReplaceAnActiveHold() {
        AvailabilitySlot slot = slotForHold();
        User originalHolder = student(30L);
        LocalDateTime originalExpiry = HOLD_NOW.plusMinutes(2);
        slot.setHeldBy(originalHolder);
        slot.setHeldUntil(originalExpiry);
        User otherStudent = student(10L);
        when(slotRepository.findWithLockingById(slot.getId())).thenReturn(Optional.of(slot));

        try (MockedStatic<LocalDateTime> time = mockStatic(LocalDateTime.class)) {
            time.when(LocalDateTime::now).thenReturn(HOLD_NOW);

            assertThatThrownBy(() -> slotService.holdSlot(otherStudent, slot.getId()))
                    .isInstanceOf(ConflictException.class)
                    .hasMessage("Slot is temporarily held by another student");
        }

        assertThat(slot.getHeldBy()).isSameAs(originalHolder);
        assertThat(slot.getHeldUntil()).isEqualTo(originalExpiry);
        assertThat(slot.isBooked()).isFalse();
        verify(slotRepository, never()).save(any());
    }

    @ParameterizedTest
    @CsvSource({"10, 0", "30, 0", "30, -1"})
    void expiredHoldCanBeAcquiredAgain(long originalStudentId, long expiryOffsetSeconds) {
        AvailabilitySlot slot = slotForHold();
        slot.setHeldBy(student(originalStudentId));
        slot.setHeldUntil(HOLD_NOW.plusSeconds(expiryOffsetSeconds));
        User student = student(10L);
        when(slotRepository.findWithLockingById(slot.getId())).thenReturn(Optional.of(slot));

        LocalDateTime heldUntil;
        try (MockedStatic<LocalDateTime> time = mockStatic(LocalDateTime.class)) {
            time.when(LocalDateTime::now).thenReturn(HOLD_NOW);
            heldUntil = slotService.holdSlot(student, slot.getId());
        }

        assertThat(heldUntil).isEqualTo(HOLD_NOW.plusMinutes(5));
        assertThat(slot.getHeldUntil()).isEqualTo(heldUntil);
        assertThat(slot.getHeldBy()).isSameAs(student);
        assertThat(slot.isBooked()).isFalse();
        verify(slotRepository).save(slot);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"TUTOR", "ADMIN"})
    void onlyStudentAccountsCanHoldSlots(Role role) {
        User user = user(20L);
        user.setRole(role);

        assertThatThrownBy(() -> slotService.holdSlot(user, 7L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Only students can hold slots");

        verify(slotRepository, never()).findWithLockingById(any());
        verify(slotRepository, never()).save(any());
    }

    @Test
    void holdSlotRejectsMissingSlot() {
        User student = student(10L);
        when(slotRepository.findWithLockingById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> slotService.holdSlot(student, 7L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Slot not found");

        verify(slotRepository, never()).save(any());
    }

    @Test
    void bookedSlotCannotBeHeld() {
        AvailabilitySlot slot = slotForHold();
        slot.setBooked(true);
        User student = student(10L);
        when(slotRepository.findWithLockingById(slot.getId())).thenReturn(Optional.of(slot));

        assertThatThrownBy(() -> slotService.holdSlot(student, slot.getId()))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Slot already booked");

        assertThat(slot.isBooked()).isTrue();
        assertThat(slot.getHeldBy()).isNull();
        assertThat(slot.getHeldUntil()).isNull();
        verify(slotRepository, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void slotCannotBeHeldAtOrAfterItsStart(long secondsUntilStart) {
        AvailabilitySlot slot = slotForHold();
        slot.setStartTime(HOLD_NOW.plusSeconds(secondsUntilStart));
        slot.setEndTime(slot.getStartTime().plusHours(1));
        User student = student(10L);
        when(slotRepository.findWithLockingById(slot.getId())).thenReturn(Optional.of(slot));

        try (MockedStatic<LocalDateTime> time = mockStatic(LocalDateTime.class)) {
            time.when(LocalDateTime::now).thenReturn(HOLD_NOW);

            assertThatThrownBy(() -> slotService.holdSlot(student, slot.getId()))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessage("Cannot hold a slot that has already started");
        }

        assertThat(slot.getHeldBy()).isNull();
        assertThat(slot.getHeldUntil()).isNull();
        verify(slotRepository, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(longs = {2700, 5400, 3601})
    void holdSlotRejectsDurationsOtherThanExactlySixtyMinutes(long durationSeconds) {
        AvailabilitySlot slot = slotForHold();
        slot.setEndTime(slot.getStartTime().plusSeconds(durationSeconds));
        User student = student(10L);
        when(slotRepository.findWithLockingById(slot.getId())).thenReturn(Optional.of(slot));

        try (MockedStatic<LocalDateTime> time = mockStatic(LocalDateTime.class)) {
            time.when(LocalDateTime::now).thenReturn(HOLD_NOW);

            assertThatThrownBy(() -> slotService.holdSlot(student, slot.getId()))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessage("Only 60-minute slots can be held");
        }

        assertThat(slot.getHeldBy()).isNull();
        assertThat(slot.getHeldUntil()).isNull();
        verify(slotRepository, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(longs = {300, 0, -1})
    void studentCanReleaseOwnActiveOrExpiredHold(long expiryOffsetSeconds) {
        AvailabilitySlot slot = slotForHold();
        slot.setHeldBy(student(10L));
        slot.setHeldUntil(LocalDateTime.now().plusSeconds(expiryOffsetSeconds));
        User requester = student(10L);
        when(slotRepository.findWithLockingById(slot.getId())).thenReturn(Optional.of(slot));

        slotService.releaseSlotHold(requester, slot.getId());

        assertThat(slot.getHeldBy()).isNull();
        assertThat(slot.getHeldUntil()).isNull();
        assertThat(slot.isBooked()).isFalse();
        verify(slotRepository).save(slot);
    }

    @Test
    void repeatingReleaseSucceedsWithoutSavingAgain() {
        AvailabilitySlot slot = slotForHold();
        User student = student(10L);
        slot.setHeldBy(student);
        slot.setHeldUntil(LocalDateTime.now().plusMinutes(5));
        when(slotRepository.findWithLockingById(slot.getId())).thenReturn(Optional.of(slot));

        slotService.releaseSlotHold(student, slot.getId());
        slotService.releaseSlotHold(student, slot.getId());

        assertThat(slot.getHeldBy()).isNull();
        assertThat(slot.getHeldUntil()).isNull();
        assertThat(slot.isBooked()).isFalse();
        verify(slotRepository).save(slot);
    }

    @Test
    void releaseDoesNotRemoveAnotherStudentsHold() {
        AvailabilitySlot slot = slotForHold();
        User holder = student(30L);
        LocalDateTime expiry = LocalDateTime.now().plusMinutes(5);
        slot.setHeldBy(holder);
        slot.setHeldUntil(expiry);
        when(slotRepository.findWithLockingById(slot.getId())).thenReturn(Optional.of(slot));

        slotService.releaseSlotHold(student(10L), slot.getId());

        assertThat(slot.getHeldBy()).isSameAs(holder);
        assertThat(slot.getHeldUntil()).isEqualTo(expiry);
        assertThat(slot.isBooked()).isFalse();
        verify(slotRepository, never()).save(any());
    }

    @Test
    void releaseDoesNotMakeAnAlreadyBookedSlotAvailable() {
        AvailabilitySlot slot = slotForHold();
        slot.setBooked(true);
        when(slotRepository.findWithLockingById(slot.getId())).thenReturn(Optional.of(slot));

        slotService.releaseSlotHold(student(10L), slot.getId());

        assertThat(slot.isBooked()).isTrue();
        assertThat(slot.getHeldBy()).isNull();
        assertThat(slot.getHeldUntil()).isNull();
        verify(slotRepository, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"TUTOR", "ADMIN"})
    void onlyStudentsCanReleaseSlotHolds(Role role) {
        User requester = user(20L);
        requester.setRole(role);

        assertThatThrownBy(() -> slotService.releaseSlotHold(requester, 7L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Only students can release slot holds");

        verify(slotRepository, never()).findWithLockingById(any());
        verify(slotRepository, never()).save(any());
    }

    @Test
    void releasingMissingSlotReturnsNotFound() {
        when(slotRepository.findWithLockingById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> slotService.releaseSlotHold(student(10L), 7L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Slot not found");

        verify(slotRepository, never()).save(any());
    }

    private AvailabilitySlot slotForHold() {
        return availabilitySlot(7L, tutorProfile(2L, user(20L)),
                HOLD_NOW.plusHours(2), HOLD_NOW.plusHours(3));
    }

    private User student(Long id) {
        return User.builder().id(id).role(Role.STUDENT).build();
    }

    private SlotRequest slotRequest(LocalDateTime start, LocalDateTime end) {
        SlotRequest request = new SlotRequest();
        request.setStart(start);
        request.setEnd(end);
        return request;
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
        return tutor;
    }

    private User user(Long id) {
        return User.builder()
                .id(id)
                .username("tutor" + id)
                .email("tutor" + id + "@example.com")
                .password("encoded")
                .role(Role.TUTOR)
                .build();
    }
}
