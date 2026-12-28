package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.model.AvailabilitySlot;
import mk.ukim.finki.tutorapp.model.Booking;
import mk.ukim.finki.tutorapp.model.BookingHistory;
import mk.ukim.finki.tutorapp.model.BookingIssue;
import mk.ukim.finki.tutorapp.model.Subject;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.BookingIssueRequest;
import mk.ukim.finki.tutorapp.model.dto.BookingRequest;
import mk.ukim.finki.tutorapp.model.dto.BookingResponse;
import mk.ukim.finki.tutorapp.model.dto.CancelBookingRequest;
import mk.ukim.finki.tutorapp.model.dto.NotHeldBookingRequest;
import mk.ukim.finki.tutorapp.model.dto.PaymentResponse;
import mk.ukim.finki.tutorapp.model.dto.RescheduleBookingRequest;
import mk.ukim.finki.tutorapp.model.enumerations.BookingHistoryAction;
import mk.ukim.finki.tutorapp.model.enumerations.BookingIssueType;
import mk.ukim.finki.tutorapp.model.enumerations.BookingIssueStatus;
import mk.ukim.finki.tutorapp.model.enumerations.LessonNotHeldReason;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.model.exceptions.BadRequestException;
import mk.ukim.finki.tutorapp.model.exceptions.ConflictException;
import mk.ukim.finki.tutorapp.repository.AvailabilitySlotRepository;
import mk.ukim.finki.tutorapp.repository.BookingRepository;
import mk.ukim.finki.tutorapp.repository.ReviewRepository;
import mk.ukim.finki.tutorapp.repository.SubjectRepository;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import mk.ukim.finki.tutorapp.repository.TutorSubjectRepository;
import mk.ukim.finki.tutorapp.service.EmailNotificationService;
import mk.ukim.finki.tutorapp.service.MeetingLinkService;
import mk.ukim.finki.tutorapp.service.PaymentService;
import mk.ukim.finki.tutorapp.service.ReviewService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.InjectMocks;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import mk.ukim.finki.tutorapp.repository.BookingHistoryRepository;
import mk.ukim.finki.tutorapp.repository.BookingIssueRepository;
import mk.ukim.finki.tutorapp.repository.PaymentRepository;
import mk.ukim.finki.tutorapp.repository.TutorGoogleConnectionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Map;
import java.util.HashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServiceImplTest {

    private static final LocalDateTime CHECKOUT_NOW = LocalDateTime.of(2026, 10, 19, 12, 0);

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private AvailabilitySlotRepository slotRepository;

    @Mock
    private SubjectRepository subjectRepository;

    @Mock
    private TutorSubjectRepository tutorSubjectRepository;

    @Mock
    private TutorProfileRepository tutorProfileRepository;

    @Mock
    private MeetingLinkService meetingLinkService;

    @Mock
    private EmailNotificationService emailNotificationService;

    @Mock
    private BookingHistoryRepository bookingHistoryRepository;

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private PaymentService paymentService;

    @Mock
    private ReviewService reviewService;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private BookingIssueRepository bookingIssueRepository;

    @Mock
    private TutorGoogleConnectionRepository googleConnectionRepository;

    @InjectMocks
    private BookingServiceImpl bookingService;

    private final Map<String, BookingIssue> issues = new HashMap<>();

    @BeforeEach
    void setUpIssueStore() {
        issues.clear();
        lenient().when(bookingIssueRepository.findByBooking_IdAndSlot_Id(any(), any()))
                .thenAnswer(call -> Optional.ofNullable(issues.get(call.getArgument(0) + ":" + call.getArgument(1))));
        lenient().when(bookingIssueRepository.existsByBooking_IdAndSlot_Id(any(), any()))
                .thenAnswer(call -> issues.containsKey(call.getArgument(0) + ":" + call.getArgument(1)));
        lenient().when(bookingIssueRepository.save(any(BookingIssue.class))).thenAnswer(call -> {
            BookingIssue issue = call.getArgument(0);
            issue.setId(100L + issues.size());
            issues.put(issue.getBooking().getId() + ":" + issue.getSlot().getId(), issue);
            return issue;
        });
        lenient().when(googleConnectionRepository.hasConnectedAccount(any())).thenReturn(true);
        ReflectionTestUtils.setField(bookingService, "bookingIssueService", new BookingIssueServiceImpl(
                bookingRepository, bookingIssueRepository, bookingHistoryRepository, emailNotificationService, reviewService, paymentRepository));
    }

    private BookingIssue existingIssue(Booking booking, BookingIssueStatus status, BookingIssueType type, String description) {
        BookingIssue issue = BookingIssue.builder().id(100L + issues.size()).booking(booking)
                .slot(booking.getSlot()).reportedBy(booking.getStudent()).status(status)
                .issueType(type).description(description).build();
        issues.put(booking.getId() + ":" + booking.getSlot().getId(), issue);
        return issue;
    }

    @Test
    void calendarLoadsReviewsAndCurrentIssuesInBatches() {
        User student = user(10L, Role.STUDENT);
        TutorProfile tutor = tutorProfile(2L, user(20L, Role.TUTOR));
        Booking first = booking(5L, student, tutor);
        Booking second = booking(6L, student, tutor);
        BookingIssue issue = existingIssue(first, BookingIssueStatus.OPEN, BookingIssueType.OTHER, "Lesson issue");
        java.time.YearMonth month = java.time.YearMonth.of(2026, 10);
        when(bookingRepository.findStudentCalendar(student.getId(), month.atDay(1).atStartOfDay(),
                month.plusMonths(1).atDay(1).atStartOfDay())).thenReturn(java.util.List.of(first, second));
        when(reviewRepository.findReviewedBookingIds(java.util.List.of(5L, 6L))).thenReturn(java.util.Set.of(6L));
        when(bookingIssueRepository.findForCurrentSlots(java.util.List.of(5L, 6L)))
                .thenReturn(java.util.List.of(issue));

        var responses = bookingService.getStudentCalendar(student, month);

        assertThat(responses).hasSize(2);
        assertThat(responses.get(0).getIssueStatus()).isEqualTo(BookingIssueStatus.OPEN);
        assertThat(responses.get(0).isReviewed()).isFalse();
        assertThat(responses.get(1).getIssueStatus()).isNull();
        assertThat(responses.get(1).isReviewed()).isTrue();
        verify(bookingIssueRepository).findForCurrentSlots(java.util.List.of(5L, 6L));
        verify(bookingIssueRepository, never()).findByBooking_IdAndSlot_Id(any(), any());
    }

    @Test
    void emptyCalendarDoesNotQueryReviewsOrIssues() {
        User student = user(10L, Role.STUDENT);
        java.time.YearMonth month = java.time.YearMonth.of(2026, 10);
        when(bookingRepository.findStudentCalendar(student.getId(), month.atDay(1).atStartOfDay(),
                month.plusMonths(1).atDay(1).atStartOfDay())).thenReturn(java.util.List.of());

        assertThat(bookingService.getStudentCalendar(student, month)).isEmpty();
        verify(reviewRepository, never()).findReviewedBookingIds(any());
        verify(bookingIssueRepository, never()).findForCurrentSlots(any());
    }

    @Test
    void createBookingUsesAuthenticatedStudentAndBooksSlot() {
        User student = user(10L, Role.STUDENT);
        Subject subject = subject(3L, "Mathematics");
        AvailabilitySlot slot = futureSlot(7L, tutorProfile(2L, user(20L, Role.TUTOR)));
        slot.setHeldBy(student);
        slot.setHeldUntil(LocalDateTime.now().plusMinutes(5));
        BookingRequest request = bookingRequest(slot.getId(), subject.getId());

        when(slotRepository.findWithLockingById(slot.getId())).thenReturn(Optional.of(slot));
        when(subjectRepository.findById(subject.getId())).thenReturn(Optional.of(subject));
        when(tutorSubjectRepository.existsByTutorProfile_IdAndSubject_Id(2L, subject.getId())).thenReturn(true);
        when(meetingLinkService.createMeetingLink(any(Booking.class))).thenReturn(new MeetingLinkService.MeetingLink("https://meet.google.com/test-link", "tutor@example.com"));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> {
            Booking booking = invocation.getArgument(0);
            booking.setId(100L);
            return booking;
        });

        BookingResponse response = bookingService.createBooking(student, request);

        assertThat(response.getId()).isEqualTo(100L);
        assertThat(response.getStudentId()).isEqualTo(student.getId());
        assertThat(response.getTutorId()).isEqualTo(2L);
        assertThat(response.getSubjectName()).isEqualTo("Mathematics");
        assertThat(response.getMeetLink()).isEqualTo("https://meet.google.com/test-link");
        assertThat(response.getStatus()).isEqualTo(BookingStatus.BOOKED);
        assertThat(slot.isBooked()).isTrue();
        assertThat(slot.getHeldBy()).isNull();
        assertThat(slot.getHeldUntil()).isNull();
        verify(slotRepository).save(slot);
    }

    @Test
    void createBookingRequiresAnExistingHold() {
        User student = user(10L, Role.STUDENT);
        AvailabilitySlot slot = slotForCheckout();
        stubBookableSlot(slot);

        try (MockedStatic<LocalDateTime> time = mockStatic(LocalDateTime.class)) {
            time.when(LocalDateTime::now).thenReturn(CHECKOUT_NOW);

            assertThatThrownBy(() -> bookingService.createBooking(student, bookingRequest(slot.getId(), 3L)))
                    .isInstanceOf(ConflictException.class)
                    .hasMessage("Please review the booking before confirming payment");
        }

        assertThat(slot.getHeldBy()).isNull();
        assertThat(slot.getHeldUntil()).isNull();
        assertBookingWasNotCreated(slot);
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void createBookingRejectsHoldAtOrAfterItsExpiry(long expiryOffsetSeconds) {
        User student = user(10L, Role.STUDENT);
        AvailabilitySlot slot = slotForCheckout();
        LocalDateTime expiry = CHECKOUT_NOW.plusSeconds(expiryOffsetSeconds);
        slot.setHeldBy(student);
        slot.setHeldUntil(expiry);
        stubBookableSlot(slot);

        try (MockedStatic<LocalDateTime> time = mockStatic(LocalDateTime.class)) {
            time.when(LocalDateTime::now).thenReturn(CHECKOUT_NOW);

            assertThatThrownBy(() -> bookingService.createBooking(student, bookingRequest(slot.getId(), 3L)))
                    .isInstanceOf(ConflictException.class)
                    .hasMessage("Slot hold has expired. Please review the booking again");
        }

        assertThat(slot.getHeldBy()).isSameAs(student);
        assertThat(slot.getHeldUntil()).isEqualTo(expiry);
        assertBookingWasNotCreated(slot);
    }

    @Test
    void createBookingCannotConsumeAnotherStudentsHold() {
        User student = user(10L, Role.STUDENT);
        User holder = user(30L, Role.STUDENT);
        AvailabilitySlot slot = slotForCheckout();
        LocalDateTime expiry = CHECKOUT_NOW.plusMinutes(5);
        slot.setHeldBy(holder);
        slot.setHeldUntil(expiry);
        stubBookableSlot(slot);

        try (MockedStatic<LocalDateTime> time = mockStatic(LocalDateTime.class)) {
            time.when(LocalDateTime::now).thenReturn(CHECKOUT_NOW);

            assertThatThrownBy(() -> bookingService.createBooking(student, bookingRequest(slot.getId(), 3L)))
                    .isInstanceOf(ConflictException.class)
                    .hasMessage("Slot is temporarily held by another student");
        }

        assertThat(slot.getHeldBy()).isSameAs(holder);
        assertThat(slot.getHeldUntil()).isEqualTo(expiry);
        assertBookingWasNotCreated(slot);
    }

    @Test
    void studentCanBookWithOneSecondLeftAndHoldIsConsumed() {
        User student = user(10L, Role.STUDENT);
        AvailabilitySlot slot = slotForCheckout();
        slot.setHeldBy(user(10L, Role.STUDENT));
        slot.setHeldUntil(CHECKOUT_NOW.plusSeconds(1));
        stubBookableSlot(slot);
        when(meetingLinkService.createMeetingLink(any(Booking.class)))
                .thenReturn(new MeetingLinkService.MeetingLink("https://meet.google.com/test-link", "tutor@example.com"));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> invocation.getArgument(0));

        BookingResponse response;
        try (MockedStatic<LocalDateTime> time = mockStatic(LocalDateTime.class)) {
            time.when(LocalDateTime::now).thenReturn(CHECKOUT_NOW);
            response = bookingService.createBooking(student, bookingRequest(slot.getId(), 3L));
        }

        assertThat(response.getStudentId()).isEqualTo(student.getId());
        assertThat(response.getStatus()).isEqualTo(BookingStatus.BOOKED);
        assertThat(slot.isBooked()).isTrue();
        assertThat(slot.getHeldBy()).isNull();
        assertThat(slot.getHeldUntil()).isNull();
        verify(slotRepository).save(slot);
        verify(bookingRepository).save(any(Booking.class));
        verify(bookingHistoryRepository).save(any(BookingHistory.class));
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void createBookingRejectsSlotAtOrAfterItsStart(long secondsUntilStart) {
        User student = user(10L, Role.STUDENT);
        AvailabilitySlot slot = slotForCheckout();
        slot.setStartTime(CHECKOUT_NOW.plusSeconds(secondsUntilStart));
        slot.setEndTime(slot.getStartTime().plusHours(1));
        when(slotRepository.findWithLockingById(slot.getId())).thenReturn(Optional.of(slot));

        try (MockedStatic<LocalDateTime> time = mockStatic(LocalDateTime.class)) {
            time.when(LocalDateTime::now).thenReturn(CHECKOUT_NOW);

            assertThatThrownBy(() -> bookingService.createBooking(student, bookingRequest(slot.getId(), 3L)))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessage("Cannot book a slot that has already started");
        }

        assertBookingWasNotCreated(slot);
    }

    @ParameterizedTest
    @ValueSource(longs = {2700, 5400, 3601})
    void createBookingRejectsInvalidSlotDuration(long durationSeconds) {
        User student = user(10L, Role.STUDENT);
        User tutorUser = user(20L, Role.TUTOR);
        TutorProfile tutor = tutorProfile(2L, tutorUser);

        AvailabilitySlot slot = futureSlot(7L, tutor);

        slot.setEndTime(
                slot.getStartTime().plusSeconds(durationSeconds)
        );

        BookingRequest request = bookingRequest(slot.getId(), 3L);

        when(slotRepository.findWithLockingById(slot.getId()))
                .thenReturn(Optional.of(slot));

        assertThatThrownBy(() -> bookingService.createBooking(student, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Only 60-minute slots can be booked");

        assertThat(slot.isBooked()).isFalse();

        verify(bookingRepository, never()).save(any(Booking.class));
        verify(slotRepository, never()).save(any(AvailabilitySlot.class));
    }

    @Test
    void createBookingRejectsTutors() {
        User tutor = user(20L, Role.TUTOR);

        assertThatThrownBy(() -> bookingService.createBooking(tutor, bookingRequest(7L, 3L)))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Only students can create bookings");

        verify(slotRepository, never()).findWithLockingById(any());
    }

    @Test
    void createBookingRejectsSubjectTutorDoesNotTeach() {
        User student = user(10L, Role.STUDENT);
        Subject subject = subject(3L, "Physics");
        AvailabilitySlot slot = futureSlot(7L, tutorProfile(2L, user(20L, Role.TUTOR)));

        when(slotRepository.findWithLockingById(slot.getId())).thenReturn(Optional.of(slot));
        when(subjectRepository.findById(subject.getId())).thenReturn(Optional.of(subject));
        when(tutorSubjectRepository.existsByTutorProfile_IdAndSubject_Id(2L, subject.getId())).thenReturn(false);

        assertThatThrownBy(() -> bookingService.createBooking(student, bookingRequest(slot.getId(), subject.getId())))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Tutor does not teach the selected subject");

        assertThat(slot.isBooked()).isFalse();
        verify(bookingRepository, never()).save(any());
    }

    @ParameterizedTest
    @CsvSource({
            "STUDENT, 86400",
            "STUDENT, 7200",
            "STUDENT, 1",
            "TUTOR, 1"
    })
    void cancellationReopensStudentSlotButWithdrawsTutorSlot(Role role, long secondsUntilStart) {
        LocalDateTime now = LocalDateTime.of(2026, 10, 18, 10, 0);
        User student = user(10L, Role.STUDENT);
        User tutorUser = user(20L, Role.TUTOR);
        User participant = role == Role.STUDENT ? student : tutorUser;
        Booking booking = booking(5L, student, tutorProfile(2L, tutorUser));
        AvailabilitySlot slot = booking.getSlot();
        slot.setStartTime(now.plusSeconds(secondsUntilStart));
        slot.setEndTime(slot.getStartTime().plusHours(1));
        slot.setHeldBy(student);
        slot.setHeldUntil(now.minusMinutes(1));
        CancelBookingRequest request = new CancelBookingRequest();
        request.setReason("Schedule changed");

        when(bookingRepository.findWithLockingById(booking.getId()))
                .thenReturn(Optional.of(booking));
        when(slotRepository.findWithLockingById(slot.getId()))
                .thenReturn(Optional.of(slot));

        try (MockedStatic<LocalDateTime> time = mockStatic(LocalDateTime.class)) {
            time.when(LocalDateTime::now).thenReturn(now);

            bookingService.cancelBooking(participant, booking.getId(), request);
        }

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(booking.getCancelledBy()).isEqualTo(role);
        assertThat(booking.getCancellationReason()).isEqualTo("Schedule changed");
        assertThat(booking.getCancelledAt()).isEqualTo(now);
        assertThat(slot.isBooked()).isFalse();
        assertThat(slot.isWithdrawn()).isEqualTo(role == Role.TUTOR);
        assertThat(slot.getHeldBy()).isNull();
        assertThat(slot.getHeldUntil()).isNull();
        assertThat(booking.getSlot()).isSameAs(slot);

        ArgumentCaptor<BookingHistory> historyCaptor = ArgumentCaptor.forClass(BookingHistory.class);
        verify(bookingHistoryRepository).save(historyCaptor.capture());
        BookingHistory history = historyCaptor.getValue();
        assertThat(history.getBooking()).isSameAs(booking);
        assertThat(history.getChangedBy()).isSameAs(participant);
        assertThat(history.getAction()).isEqualTo(BookingHistoryAction.CANCELLED);
        assertThat(history.getPreviousStatus()).isEqualTo(BookingStatus.BOOKED);
        assertThat(history.getNewStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(history.getPreviousSlot()).isSameAs(slot);
        assertThat(history.getNewSlot()).isSameAs(slot);
        assertThat(history.getReason()).isEqualTo("Schedule changed");
        verify(slotRepository).save(slot);
        verify(bookingRepository).save(booking);
        verify(emailNotificationService).bookingStatusChanged(booking, BookingStatus.BOOKED);
    }

    @ParameterizedTest
    @CsvSource({
            "STUDENT, 0",
            "STUDENT, -1",
            "TUTOR, 0",
            "TUTOR, -1"
    })
    void cancellationAtOrAfterStartLeavesBookingAndSlotUnchanged(Role role, long secondsUntilStart) {
        LocalDateTime now = LocalDateTime.of(2026, 10, 18, 10, 0);
        User student = user(10L, Role.STUDENT);
        User tutorUser = user(20L, Role.TUTOR);
        User participant = role == Role.STUDENT ? student : tutorUser;
        Booking booking = booking(5L, student, tutorProfile(2L, tutorUser));
        booking.getSlot().setStartTime(now.plusSeconds(secondsUntilStart));
        booking.getSlot().setEndTime(booking.getSlot().getStartTime().plusHours(1));

        when(bookingRepository.findWithLockingById(booking.getId()))
                .thenReturn(Optional.of(booking));
        when(slotRepository.findWithLockingById(booking.getSlot().getId()))
                .thenReturn(Optional.of(booking.getSlot()));

        try (MockedStatic<LocalDateTime> time = mockStatic(LocalDateTime.class)) {
            time.when(LocalDateTime::now).thenReturn(now);

            assertThatThrownBy(() -> bookingService.cancelBooking(participant, booking.getId(), null))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessage("Bookings can only be cancelled before the session starts");
        }

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.BOOKED);
        assertThat(booking.getSlot().isBooked()).isTrue();
        assertThat(booking.getSlot().isWithdrawn()).isFalse();
        assertThat(booking.getCancelledBy()).isNull();
        assertThat(booking.getCancellationReason()).isNull();
        assertThat(booking.getCancelledAt()).isNull();
        verify(slotRepository, never()).save(any());
        verify(bookingRepository, never()).save(any());
        verify(bookingHistoryRepository, never()).save(any());
        verify(emailNotificationService, never()).bookingStatusChanged(any(), any());
    }

    @Test
    void cancelBookingRejectsUsersOutsideBooking() {
        User stranger = user(99L, Role.STUDENT);
        Booking booking = booking(5L, user(10L, Role.STUDENT), tutorProfile(2L, user(20L, Role.TUTOR)));

        when(bookingRepository.findWithLockingById(booking.getId()))
                .thenReturn(Optional.of(booking));
        assertThatThrownBy(() -> bookingService.cancelBooking(stranger, booking.getId(), null))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("You are not allowed to access this booking");

        verify(slotRepository, never()).save(any());
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void completeBookingRejectsBeforeSlotEnds() {
        User tutorUser = user(20L, Role.TUTOR);
        Booking booking = booking(5L, user(10L, Role.STUDENT), tutorProfile(2L, tutorUser));
        booking.getSlot().setEndTime(LocalDateTime.now().plusHours(1));

        when(bookingRepository.findWithLockingById(booking.getId())).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> bookingService.completeBooking(tutorUser, booking.getId()))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Cannot complete a booking before the slot ends");

        verify(bookingRepository, never()).save(any());
    }

    @Test
    void tutorCompletesBookingDirectlyAfterSlotEnds() {
        User tutorUser = user(20L, Role.TUTOR);
        Booking booking = booking(5L, user(10L, Role.STUDENT), tutorProfile(2L, tutorUser));
        booking.getSlot().setStartTime(LocalDateTime.now().minusHours(2));
        booking.getSlot().setEndTime(LocalDateTime.now().minusHours(1));

        when(bookingRepository.findWithLockingById(booking.getId())).thenReturn(Optional.of(booking));

        bookingService.completeBooking(tutorUser, booking.getId());

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.COMPLETED);
        verify(bookingRepository).save(booking);
    }

    @ParameterizedTest
    @EnumSource(LessonNotHeldReason.class)
    void tutorCanRecordEachNotHeldReasonAtSlotEnd(LessonNotHeldReason reason) {
        User tutorUser = user(20L, Role.TUTOR);
        Booking booking = booking(5L, user(10L, Role.STUDENT), tutorProfile(2L, tutorUser));
        booking.getSlot().setEndTime(CHECKOUT_NOW);
        booking.getSlot().setStartTime(CHECKOUT_NOW.minusHours(1));
        NotHeldBookingRequest request = notHeldRequest(reason, " Explanation ");
        when(bookingRepository.findWithLockingById(booking.getId())).thenReturn(Optional.of(booking));
        when(bookingRepository.save(booking)).thenReturn(booking);

        try (MockedStatic<LocalDateTime> time = mockStatic(LocalDateTime.class)) {
            time.when(LocalDateTime::now).thenReturn(CHECKOUT_NOW);
            BookingResponse response = bookingService.markBookingNotHeld(tutorUser, booking.getId(), request);

            assertThat(response.getStatus()).isEqualTo(BookingStatus.NOT_HELD);
            assertThat(response.getNotHeldReason()).isEqualTo(reason);
            assertThat(response.getNotHeldDescription()).isEqualTo("Explanation");
            assertThat(response.getIssueStatus()).isNull();
            assertThat(response.getIssueType()).isNull();
            assertThat(response.isAwaitingTutorUpdate()).isFalse();
        }

        ArgumentCaptor<BookingHistory> historyCaptor = ArgumentCaptor.forClass(BookingHistory.class);
        verify(bookingHistoryRepository).save(historyCaptor.capture());
        assertThat(historyCaptor.getValue().getAction()).isEqualTo(BookingHistoryAction.NOT_HELD);
        assertThat(historyCaptor.getValue().getPreviousStatus()).isEqualTo(BookingStatus.BOOKED);
        assertThat(historyCaptor.getValue().getNewStatus()).isEqualTo(BookingStatus.NOT_HELD);
        assertThat(historyCaptor.getValue().getChangedBy()).isSameAs(tutorUser);
        assertThat(booking.getSlot().isBooked()).isTrue();
        verify(slotRepository, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(BookingIssueStatus.class)
    void notHeldOutcomePreservesIndependentStudentIssue(BookingIssueStatus issueStatus) {
        User tutorUser = user(20L, Role.TUTOR);
        Booking booking = booking(5L, user(10L, Role.STUDENT), tutorProfile(2L, tutorUser));
        booking.setStatus(BookingStatus.BOOKED);
        booking.getSlot().setEndTime(LocalDateTime.now().minusMinutes(1));
        BookingIssue issue = existingIssue(booking, issueStatus, BookingIssueType.OTHER, "Student explanation");
        when(bookingRepository.findWithLockingById(booking.getId())).thenReturn(Optional.of(booking));
        when(bookingRepository.save(booking)).thenReturn(booking);

        BookingResponse response = bookingService.markBookingNotHeld(tutorUser, booking.getId(),
                notHeldRequest(LessonNotHeldReason.TUTOR_COULD_NOT_ATTEND, "Tutor explanation"));

        assertThat(response.getStatus()).isEqualTo(BookingStatus.NOT_HELD);
        assertThat(response.getNotHeldDescription()).isEqualTo("Tutor explanation");
        assertThat(response.getIssueStatus()).isEqualTo(issueStatus);
        assertThat(response.getIssueType()).isEqualTo(BookingIssueType.OTHER);
        assertThat(response.getIssueReportedBy()).isEqualTo(Role.STUDENT);
        assertThat(response.getIssueDescription()).isEqualTo("Student explanation");
    }

    @Test
    void tutorCannotRecordNotHeldBeforeSlotEnd() {
        User tutorUser = user(20L, Role.TUTOR);
        Booking booking = booking(5L, user(10L, Role.STUDENT), tutorProfile(2L, tutorUser));
        when(bookingRepository.findWithLockingById(booking.getId())).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> bookingService.markBookingNotHeld(tutorUser, booking.getId(),
                notHeldRequest(LessonNotHeldReason.OTHER, "Reason")))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Cannot record the lesson outcome before the slot ends");

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.BOOKED);
        verify(bookingRepository, never()).save(any());
        verify(bookingHistoryRepository, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = BookingStatus.class, names = {"COMPLETED", "NOT_HELD", "CANCELLED"})
    void inactiveOutcomeCannotBeOverwrittenWithNotHeld(BookingStatus status) {
        User tutorUser = user(20L, Role.TUTOR);
        Booking booking = booking(5L, user(10L, Role.STUDENT), tutorProfile(2L, tutorUser));
        booking.setStatus(status);
        booking.setNotHeldReason(LessonNotHeldReason.OTHER);
        booking.setNotHeldDescription("Original explanation");
        when(bookingRepository.findWithLockingById(booking.getId())).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> bookingService.markBookingNotHeld(tutorUser, booking.getId(),
                notHeldRequest(LessonNotHeldReason.TUTOR_COULD_NOT_ATTEND, "Replacement")))
                .isInstanceOf(ConflictException.class);

        assertThat(booking.getStatus()).isEqualTo(status);
        assertThat(booking.getNotHeldReason()).isEqualTo(LessonNotHeldReason.OTHER);
        assertThat(booking.getNotHeldDescription()).isEqualTo("Original explanation");
        verify(bookingRepository, never()).save(any());
    }

    @ParameterizedTest
    @CsvSource({"STUDENT, 10", "ADMIN, 99", "TUTOR, 99"})
    void onlyOwningTutorCanRecordNotHeld(Role role, long userId) {
        Booking booking = booking(5L, user(10L, Role.STUDENT), tutorProfile(2L, user(20L, Role.TUTOR)));
        when(bookingRepository.findWithLockingById(booking.getId())).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> bookingService.markBookingNotHeld(user(userId, role), booking.getId(),
                notHeldRequest(LessonNotHeldReason.OTHER, "Reason")))
                .isInstanceOf(AccessDeniedException.class);

        verify(bookingRepository, never()).save(any());
    }

    @Test
    void notHeldRequiresAReasonBeforeSaving() {
        User tutorUser = user(20L, Role.TUTOR);
        Booking booking = booking(5L, user(10L, Role.STUDENT), tutorProfile(2L, tutorUser));
        booking.getSlot().setEndTime(LocalDateTime.now().minusMinutes(1));
        when(bookingRepository.findWithLockingById(booking.getId())).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> bookingService.markBookingNotHeld(tutorUser, booking.getId(), notHeldRequest(null, "Reason")))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Choose why the lesson was not held");

        verify(bookingRepository, never()).save(any());
    }

    @Test
    void markingHeldDoesNotCloseAnOpenStudentIssue() {
        User tutorUser = user(20L, Role.TUTOR);
        Booking booking = booking(5L, user(10L, Role.STUDENT), tutorProfile(2L, tutorUser));
        booking.getSlot().setEndTime(LocalDateTime.now().minusMinutes(1));
        BookingIssue issue = existingIssue(booking, BookingIssueStatus.OPEN, BookingIssueType.OTHER, "Student complaint");
        when(bookingRepository.findWithLockingById(booking.getId())).thenReturn(Optional.of(booking));

        bookingService.completeBooking(tutorUser, booking.getId());

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.COMPLETED);
        assertThat(issue.getStatus()).isEqualTo(BookingIssueStatus.OPEN);
        assertThat(issue.getDescription()).isEqualTo("Student complaint");
    }

    @ParameterizedTest
    @EnumSource(value = BookingStatus.class, names = {"BOOKED", "COMPLETED", "NOT_HELD"})
    void studentCanReportProblemAfterLessonEndsIncludingCompletedLesson(BookingStatus status) {
        User student = user(10L, Role.STUDENT);
        Booking booking = booking(5L, student, tutorProfile(2L, user(20L, Role.TUTOR)));
        booking.setStatus(status);
        if (status == BookingStatus.NOT_HELD) {
            booking.setNotHeldReason(LessonNotHeldReason.STUDENT_DID_NOT_ATTEND);
            booking.setNotHeldDescription("Student did not join.");
        }
        booking.getSlot().setStartTime(LocalDateTime.now().minusHours(2));
        booking.getSlot().setEndTime(LocalDateTime.now().minusHours(1));

        when(bookingRepository.findWithLockingById(booking.getId())).thenReturn(Optional.of(booking));

        BookingResponse response = bookingService.reportIssue(
                student, booking.getId(),
                issueRequest(BookingIssueType.TUTOR_DID_NOT_ATTEND, "The tutor did not join.")
        );

        assertThat(response.getStatus()).isEqualTo(status);
        assertThat(response.getIssueStatus()).isEqualTo(BookingIssueStatus.OPEN);
        assertThat(response.getIssueReportedBy()).isEqualTo(Role.STUDENT);
        assertThat(response.getIssueType()).isEqualTo(BookingIssueType.TUTOR_DID_NOT_ATTEND);
        assertThat(response.getIssueDescription()).isEqualTo("The tutor did not join.");
        assertThat(response.getNotHeldReason()).isEqualTo(booking.getNotHeldReason());
        assertThat(response.getNotHeldDescription()).isEqualTo(booking.getNotHeldDescription());
        ArgumentCaptor<BookingHistory> historyCaptor = ArgumentCaptor.forClass(BookingHistory.class);
        verify(bookingHistoryRepository).save(historyCaptor.capture());
        assertThat(historyCaptor.getValue().getAction()).isEqualTo(BookingHistoryAction.ISSUE_REPORTED);
        assertThat(historyCaptor.getValue().getPreviousStatus()).isEqualTo(status);
        assertThat(historyCaptor.getValue().getNewStatus()).isEqualTo(status);
        verify(bookingIssueRepository).save(any(BookingIssue.class));
    }

    @Test
    void behaviourComplaintPreservesCompletedLesson() {
        User student = user(10L, Role.STUDENT);
        Booking booking = booking(5L, student, tutorProfile(2L, user(20L, Role.TUTOR)));
        booking.setStatus(BookingStatus.COMPLETED);
        booking.getSlot().setStartTime(LocalDateTime.now().minusHours(2));
        booking.getSlot().setEndTime(LocalDateTime.now().minusHours(1));
        when(bookingRepository.findWithLockingById(booking.getId())).thenReturn(Optional.of(booking));

        BookingResponse response = bookingService.reportIssue(
                student, booking.getId(),
                issueRequest(BookingIssueType.OTHER, "The tutor behaved inappropriately.")
        );

        assertThat(response.getStatus()).isEqualTo(BookingStatus.COMPLETED);
        assertThat(response.getIssueStatus()).isEqualTo(BookingIssueStatus.OPEN);
        assertThat(response.getIssueType()).isEqualTo(BookingIssueType.OTHER);
        assertThat(booking.getSlot().isBooked()).isTrue();
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"TUTOR", "ADMIN"})
    void onlyStudentsCanSubmitAStudentIssue(Role role) {
        assertThatThrownBy(() -> bookingService.reportIssue(
                user(20L, role), 5L, issueRequest(BookingIssueType.OTHER, "Problem")
        )).isInstanceOf(AccessDeniedException.class);

        verify(bookingRepository, never()).findWithLockingById(any());
        verify(bookingRepository, never()).save(any());
        verify(bookingHistoryRepository, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(BookingIssueStatus.class)
    void bookingWithAnExistingIssueCannotBeReportedAgain(BookingIssueStatus issueStatus) {
        User student = user(10L, Role.STUDENT);
        Booking booking = booking(5L, student, tutorProfile(2L, user(20L, Role.TUTOR)));
        booking.setStatus(BookingStatus.COMPLETED);
        BookingIssue issue = existingIssue(booking, issueStatus, BookingIssueType.OTHER, "Existing report");
        when(bookingRepository.findWithLockingById(booking.getId())).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> bookingService.reportIssue(
                student, booking.getId(), issueRequest(BookingIssueType.TUTOR_DID_NOT_ATTEND, "Problem")
        )).isInstanceOf(ConflictException.class);

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.COMPLETED);
        assertThat(issue.getStatus()).isEqualTo(issueStatus);
        verify(bookingRepository, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(longs = {1, -1})
    void cancellationIssuePreservesCancelledStatusAndCannotBeReportedTwice(long daysUntilStart) {
        User student = user(10L, Role.STUDENT);
        User tutorUser = user(20L, Role.TUTOR);
        User reporter = student;
        Booking booking = booking(5L, student, tutorProfile(2L, tutorUser));
        booking.setStatus(BookingStatus.CANCELLED);
        booking.setCancelledBy(Role.TUTOR);
        booking.setCancellationReason("Tutor unavailable");
        LocalDateTime cancelledAt = LocalDateTime.now().minusMinutes(5);
        booking.setCancelledAt(cancelledAt);
        booking.getSlot().setStartTime(LocalDateTime.now().plusDays(daysUntilStart));
        booking.getSlot().setEndTime(booking.getSlot().getStartTime().plusHours(1));
        when(bookingRepository.findWithLockingById(booking.getId())).thenReturn(Optional.of(booking));

        BookingResponse response = bookingService.reportIssue(
                reporter, booking.getId(), issueRequest(BookingIssueType.OTHER, "Problem with cancellation")
        );

        assertThat(response.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(response.getCancelledBy()).isEqualTo(Role.TUTOR);
        assertThat(response.getCancellationReason()).isEqualTo("Tutor unavailable");
        assertThat(response.getCancelledAt()).isEqualTo(cancelledAt);
        assertThat(response.getIssueReportedBy()).isEqualTo(Role.STUDENT);
        assertThat(response.getIssueStatus()).isEqualTo(BookingIssueStatus.OPEN);
        assertThat(response.getIssueDescription()).isEqualTo("Problem with cancellation");

        assertThatThrownBy(() -> bookingService.reportIssue(
                reporter, booking.getId(), issueRequest(BookingIssueType.OTHER, "Duplicate")
        )).isInstanceOf(ConflictException.class);
        verify(bookingIssueRepository).save(any(BookingIssue.class));
    }

    @ParameterizedTest
    @CsvSource({"BOOKED, 1440", "BOOKED, 30"})
    void studentCanReportProblemBeforeLessonEndsWithoutChangingOutcome(BookingStatus status, long minutesUntilEnd) {
        User student = user(10L, Role.STUDENT);
        Booking booking = booking(5L, student, tutorProfile(2L, user(20L, Role.TUTOR)));
        booking.setStatus(status);
        booking.getSlot().setEndTime(LocalDateTime.now().plusMinutes(minutesUntilEnd));
        booking.getSlot().setStartTime(booking.getSlot().getEndTime().minusHours(1));
        when(bookingRepository.findWithLockingById(booking.getId())).thenReturn(Optional.of(booking));

        BookingResponse response = bookingService.reportIssue(
                student, booking.getId(), issueRequest(BookingIssueType.OTHER, "  Problem with this lesson  ")
        );

        assertThat(response.getStatus()).isEqualTo(status);
        assertThat(response.getIssueStatus()).isEqualTo(BookingIssueStatus.OPEN);
        assertThat(response.getIssueDescription()).isEqualTo("Problem with this lesson");
        assertThat(response.getIssueReportedBy()).isEqualTo(Role.STUDENT);
        ArgumentCaptor<BookingHistory> historyCaptor = ArgumentCaptor.forClass(BookingHistory.class);
        verify(bookingHistoryRepository).save(historyCaptor.capture());
        assertThat(historyCaptor.getValue().getAction()).isEqualTo(BookingHistoryAction.ISSUE_REPORTED);
        assertThat(historyCaptor.getValue().getPreviousStatus()).isEqualTo(status);
        assertThat(historyCaptor.getValue().getNewStatus()).isEqualTo(status);
        verify(slotRepository, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = BookingStatus.class, names = {"COMPLETED", "CANCELLED", "NOT_HELD"})
    void tutorCannotCompleteAnInactiveBooking(BookingStatus status) {
        User tutorUser = user(20L, Role.TUTOR);
        Booking booking = booking(5L, user(10L, Role.STUDENT), tutorProfile(2L, tutorUser));
        booking.setStatus(status);
        when(bookingRepository.findWithLockingById(booking.getId())).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> bookingService.completeBooking(tutorUser, booking.getId()))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Only active bookings can be completed");

        assertThat(booking.getStatus()).isEqualTo(status);
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void studentCannotCompleteTheirOwnBooking() {
        User student = user(10L, Role.STUDENT);
        Booking booking = booking(5L, student, tutorProfile(2L, user(20L, Role.TUTOR)));
        when(bookingRepository.findWithLockingById(booking.getId())).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> bookingService.completeBooking(student, booking.getId()))
                .isInstanceOf(AccessDeniedException.class);

        verify(bookingRepository, never()).save(any());
    }

    @Test
    void otherStudentCannotReportProblemForCompletedBooking() {
        Booking booking = booking(5L, user(10L, Role.STUDENT), tutorProfile(2L, user(20L, Role.TUTOR)));
        booking.setStatus(BookingStatus.COMPLETED);
        when(bookingRepository.findWithLockingById(booking.getId())).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> bookingService.reportIssue(
                user(99L, Role.STUDENT), booking.getId(),
                issueRequest(BookingIssueType.TUTOR_DID_NOT_ATTEND, "Problem")
        )).isInstanceOf(AccessDeniedException.class);

        verify(bookingRepository, never()).save(any());
    }

    @ParameterizedTest
    @CsvSource({
            "BOOKED, -1, true", "BOOKED, 0, true", "BOOKED, 1, false",
            "COMPLETED, -1, false", "COMPLETED, 0, false", "COMPLETED, 1, false",
            "CANCELLED, -1, false", "CANCELLED, 0, false", "CANCELLED, 1, false",
            "NOT_HELD, -1, false", "NOT_HELD, 0, false", "NOT_HELD, 1, false",
    })
    void responseDerivesAwaitingTutorUpdateWithoutChangingStoredStatus(
            BookingStatus status, long secondsUntilEnd, boolean expected
    ) {
        User student = user(10L, Role.STUDENT);
        Booking booking = booking(5L, student, tutorProfile(2L, user(20L, Role.TUTOR)));
        booking.setStatus(status);
        booking.getSlot().setEndTime(CHECKOUT_NOW.plusSeconds(secondsUntilEnd));
        booking.getSlot().setStartTime(booking.getSlot().getEndTime().minusHours(1));
        when(bookingRepository.findById(booking.getId())).thenReturn(Optional.of(booking));

        try (MockedStatic<LocalDateTime> time = mockStatic(LocalDateTime.class)) {
            time.when(LocalDateTime::now).thenReturn(CHECKOUT_NOW);
            BookingResponse response = bookingService.getBookingById(student, booking.getId());

            assertThat(response.isAwaitingTutorUpdate()).isEqualTo(expected);
            assertThat(response.getStatus()).isEqualTo(status);
        }

        assertThat(booking.getStatus()).isEqualTo(status);
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void getBookingByIdAllowsStudentOwner() {
        User student = user(10L, Role.STUDENT);
        Booking booking = booking(5L, student, tutorProfile(2L, user(20L, Role.TUTOR)));

        when(bookingRepository.findById(booking.getId())).thenReturn(Optional.of(booking));

        BookingResponse response = bookingService.getBookingById(student, booking.getId());

        assertThat(response.getId()).isEqualTo(booking.getId());
        assertThat(response.getStudentId()).isEqualTo(student.getId());
        assertThat(response.getTutorId()).isEqualTo(booking.getTutor().getId());
    }

    @Test
    void getBookingByIdAllowsTutorOwner() {
        User tutorUser = user(20L, Role.TUTOR);
        Booking booking = booking(5L, user(10L, Role.STUDENT), tutorProfile(2L, tutorUser));

        when(bookingRepository.findById(booking.getId())).thenReturn(Optional.of(booking));

        BookingResponse response = bookingService.getBookingById(tutorUser, booking.getId());

        assertThat(response.getId()).isEqualTo(booking.getId());
        assertThat(response.getTutorId()).isEqualTo(booking.getTutor().getId());
    }

    @Test
    void getBookingByIdRejectsUsersOutsideBooking() {
        User stranger = user(99L, Role.STUDENT);
        Booking booking = booking(5L, user(10L, Role.STUDENT), tutorProfile(2L, user(20L, Role.TUTOR)));

        when(bookingRepository.findById(booking.getId())).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> bookingService.getBookingById(stranger, booking.getId()))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("You are not allowed to access this booking");
    }

    @ParameterizedTest
    @EnumSource(BookingIssueStatus.class)
    void reschedulingNotHeldLessonClearsOldOutcomeButPreservesStudentIssue(BookingIssueStatus issueStatus) {
        User student = user(10L, Role.STUDENT);
        TutorProfile tutor = tutorProfile(2L, user(20L, Role.TUTOR));
        Booking booking = booking(5L, student, tutor);
        AvailabilitySlot previousSlot = booking.getSlot();
        previousSlot.setStartTime(LocalDateTime.now().minusDays(1));
        previousSlot.setEndTime(previousSlot.getStartTime().plusHours(1));
        booking.setStatus(BookingStatus.NOT_HELD);
        booking.setNotHeldReason(LessonNotHeldReason.TUTOR_COULD_NOT_ATTEND);
        booking.setNotHeldDescription("Tutor was unable to attend the original lesson.");
        BookingIssue issue = existingIssue(booking, issueStatus, BookingIssueType.TUTOR_DID_NOT_ATTEND,
                "Student's account of the original lesson.");

        AvailabilitySlot newSlot = futureSlot(8L, tutor);
        newSlot.setHeldBy(student);
        newSlot.setHeldUntil(LocalDateTime.now().plusMinutes(5));
        RescheduleBookingRequest request = new RescheduleBookingRequest();
        request.setSlotId(newSlot.getId());
        when(bookingRepository.findWithLockingById(booking.getId())).thenReturn(Optional.of(booking));
        when(paymentService.getPaymentForBooking(student, booking.getId()))
                .thenReturn(PaymentResponse.builder().canReschedule(true).build());
        when(slotRepository.findWithLockingById(newSlot.getId())).thenReturn(Optional.of(newSlot));
        when(bookingRepository.save(booking)).thenReturn(booking);

        BookingResponse response = bookingService.rescheduleBooking(student, booking.getId(), request);

        assertThat(response.getStatus()).isEqualTo(BookingStatus.BOOKED);
        assertThat(response.getSlotId()).isEqualTo(newSlot.getId());
        assertThat(response.getNotHeldReason()).isNull();
        assertThat(response.getNotHeldDescription()).isNull();
        assertThat(response.isAwaitingTutorUpdate()).isFalse();
        assertThat(response.getIssueStatus()).isNull();
        assertThat(response.getIssueType()).isNull();
        assertThat(response.getIssueReportedBy()).isNull();
        assertThat(response.getIssueDescription()).isNull();
        assertThat(issue.getSlot()).isSameAs(previousSlot);
        assertThat(newSlot.isBooked()).isTrue();
        assertThat(newSlot.getHeldBy()).isNull();
        assertThat(newSlot.getHeldUntil()).isNull();
        assertThat(previousSlot.isBooked()).isTrue();
        verify(slotRepository).save(newSlot);
        verify(slotRepository, never()).save(previousSlot);
        ArgumentCaptor<BookingHistory> historyCaptor = ArgumentCaptor.forClass(BookingHistory.class);
        verify(bookingHistoryRepository).save(historyCaptor.capture());
        BookingHistory history = historyCaptor.getValue();
        assertThat(history.getAction()).isEqualTo(BookingHistoryAction.RESCHEDULED);
        assertThat(history.getPreviousStatus()).isEqualTo(BookingStatus.NOT_HELD);
        assertThat(history.getNewStatus()).isEqualTo(BookingStatus.BOOKED);
        assertThat(history.getPreviousSlot()).isSameAs(previousSlot);
        assertThat(history.getNewSlot()).isSameAs(newSlot);
        verify(paymentService, never()).createPaidDemoPayment(any(), any(), any());
    }

    private AvailabilitySlot slotForCheckout() {
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setId(7L);
        slot.setTutor(tutorProfile(2L, user(20L, Role.TUTOR)));
        slot.setStartTime(CHECKOUT_NOW.plusDays(1));
        slot.setEndTime(slot.getStartTime().plusHours(1));
        return slot;
    }

    private void stubBookableSlot(AvailabilitySlot slot) {
        when(slotRepository.findWithLockingById(slot.getId())).thenReturn(Optional.of(slot));
        when(subjectRepository.findById(3L)).thenReturn(Optional.of(subject(3L, "Mathematics")));
        when(tutorSubjectRepository.existsByTutorProfile_IdAndSubject_Id(slot.getTutor().getId(), 3L))
                .thenReturn(true);
    }

    private void assertBookingWasNotCreated(AvailabilitySlot slot) {
        assertThat(slot.isBooked()).isFalse();
        verify(slotRepository, never()).save(any());
        verify(bookingRepository, never()).save(any());
        verify(bookingHistoryRepository, never()).save(any());
        verify(meetingLinkService, never()).createMeetingLink(any());
        verify(emailNotificationService, never()).bookingCreated(any());
    }

    private BookingRequest bookingRequest(Long slotId, Long subjectId) {
        BookingRequest request = new BookingRequest();
        request.setSlotId(slotId);
        request.setSubjectId(subjectId);
        request.setTopic("Need help with exam prep");
        return request;
    }

    private NotHeldBookingRequest notHeldRequest(LessonNotHeldReason reason, String description) {
        NotHeldBookingRequest request = new NotHeldBookingRequest();
        request.setReason(reason);
        request.setDescription(description);
        return request;
    }

    private BookingIssueRequest issueRequest(BookingIssueType issueType, String description) {
        BookingIssueRequest request = new BookingIssueRequest();
        request.setIssueType(issueType);
        request.setDescription(description);
        return request;
    }

    private Booking booking(Long id, User student, TutorProfile tutor) {
        AvailabilitySlot slot = futureSlot(7L, tutor);
        slot.setBooked(true);

        Booking booking = Booking.builder()
                .id(id)
                .student(student)
                .tutor(tutor)
                .slot(slot)
                .subject(subject(3L, "Mathematics"))
                .status(BookingStatus.BOOKED)
                .build();

        return booking;
    }

    private AvailabilitySlot futureSlot(Long id, TutorProfile tutor) {
        LocalDateTime start = LocalDateTime.now().plusDays(1);

        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setId(id);
        slot.setTutor(tutor);
        slot.setStartTime(start);
        slot.setEndTime(start.plusMinutes(60));
        slot.setBooked(false);

        return slot;
    }

    private TutorProfile tutorProfile(Long id, User user) {
        TutorProfile tutor = new TutorProfile();
        tutor.setId(id);
        tutor.setUser(user);
        return tutor;
    }

    private Subject subject(Long id, String name) {
        Subject subject = new Subject();
        subject.setId(id);
        subject.setName(name);
        return subject;
    }

    private User user(Long id, Role role) {
        return User.builder()
                .id(id)
                .username("user" + id)
                .email("user" + id + "@example.com")
                .password("encoded")
                .role(role)
                .build();
    }
}
