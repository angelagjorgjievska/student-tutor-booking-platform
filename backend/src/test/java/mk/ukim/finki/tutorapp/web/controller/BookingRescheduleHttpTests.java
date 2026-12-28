package mk.ukim.finki.tutorapp.web.controller;

import mk.ukim.finki.tutorapp.TutorappApplication;
import mk.ukim.finki.tutorapp.model.*;
import mk.ukim.finki.tutorapp.model.enumerations.BookingHistoryAction;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.BookingIssueStatus;
import mk.ukim.finki.tutorapp.model.enumerations.BookingIssueType;
import mk.ukim.finki.tutorapp.model.enumerations.PaymentStatus;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.repository.*;
import mk.ukim.finki.tutorapp.security.JwtTokenProvider;
import mk.ukim.finki.tutorapp.security.UserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = TutorappApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BookingRescheduleHttpTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private UserRepository userRepository;
    @Autowired private TutorGoogleConnectionRepository googleConnectionRepository;
    @Autowired private TutorProfileRepository tutorRepository;
    @Autowired private SubjectRepository subjectRepository;
    @Autowired private TutorSubjectRepository tutorSubjectRepository;
    @Autowired private AvailabilitySlotRepository slotRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private BookingIssueRepository issueRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private JdbcTemplate jdbcTemplate;
    @MockitoSpyBean private BookingHistoryRepository historyRepository;

    private final List<Long> userIds = new ArrayList<>();
    private final List<Long> tutorIds = new ArrayList<>();
    private final List<Long> subjectIds = new ArrayList<>();
    private final List<Long> tutorSubjectIds = new ArrayList<>();
    private final List<Long> slotIds = new ArrayList<>();
    private final List<Long> bookingIds = new ArrayList<>();
    private final List<Long> paymentIds = new ArrayList<>();

    // Requests intentionally run without an enclosing test transaction.
    @BeforeEach
    void syncSequences() {
        for (String table : List.of("users", "tutor_profiles", "subjects", "tutor_subjects",
                "availability_slots", "bookings", "payments", "booking_history")) {
            jdbcTemplate.execute("""
                    select setval(pg_get_serial_sequence('%s', 'id'),
                        coalesce((select max(id) from %s), 0) + 1, false)
                    """.formatted(table, table));
        }
    }

    @AfterEach
    void removeOnlyCreatedFixtures() {
        reset(historyRepository);
        for (Long id : bookingIds) jdbcTemplate.update("delete from booking_history where booking_id = ?", id);
        for (Long id : bookingIds) jdbcTemplate.update("delete from booking_issues where booking_id = ?", id);
        for (Long id : paymentIds) paymentRepository.deleteById(id);
        for (Long id : bookingIds) bookingRepository.deleteById(id);
        for (Long id : slotIds) slotRepository.deleteById(id);
        for (Long id : tutorSubjectIds) tutorSubjectRepository.deleteById(id);
        for (Long id : subjectIds) subjectRepository.deleteById(id);
        for (Long id : tutorIds) tutorRepository.deleteById(id);
        for (Long id : userIds) userRepository.deleteById(id);
    }

    @Test
    void rescheduleKeepsBookingAndPaymentAndRecordsHistory() throws Exception {
        Fixture f = fixture();
        reschedule(f.student(), f.bookingId(), f.newSlotId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(f.bookingId()))
                .andExpect(jsonPath("$.studentId").value(f.student().getId()))
                .andExpect(jsonPath("$.tutorId").value(f.tutorId()))
                .andExpect(jsonPath("$.slotId").value(f.newSlotId()))
                .andExpect(jsonPath("$.status").value("BOOKED"))
                .andExpect(jsonPath("$.topic").value("Practice integration"))
                .andExpect(jsonPath("$.meetLink").value("https://example.com/demo-meeting"))
                .andExpect(jsonPath("$.reviewed").value(false));

        Booking saved = bookingRepository.findById(f.bookingId()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(BookingStatus.BOOKED);
        assertThat(saved.getSlot().getId()).isEqualTo(f.newSlotId());
        assertThat(saved.getSubject().getId()).isEqualTo(f.subjectId());
        assertThat(saved.getCancelledAt()).isNull();
        assertThat(saved.getCancelledBy()).isNull();
        assertThat(saved.getCancellationReason()).isNull();
        assertPayment(f, PaymentStatus.PAID);
        assertThat(paymentRepository.findByBooking_Id(f.bookingId()).orElseThrow().getId()).isEqualTo(f.paymentId());
        AvailabilitySlot newSlot = slotRepository.findById(f.newSlotId()).orElseThrow();
        assertThat(newSlot.isBooked()).isTrue();
        assertThat(newSlot.getHeldBy()).isNull();
        assertThat(newSlot.getHeldUntil()).isNull();
        assertThat(slotRepository.findById(f.oldSlotId()).orElseThrow().isBooked()).isFalse();

        List<BookingHistory> history = historyRepository.findAllByBooking_IdOrderByCreatedAtAscIdAsc(f.bookingId());
        assertThat(history).extracting(BookingHistory::getAction)
                .containsExactly(BookingHistoryAction.CANCELLED, BookingHistoryAction.RESCHEDULED);
        assertThat(history.get(0).getReason()).isEqualTo("Original cancellation reason");
        BookingHistory change = history.get(1);
        assertThat(change.getPreviousSlot().getId()).isEqualTo(f.oldSlotId());
        assertThat(change.getNewSlot().getId()).isEqualTo(f.newSlotId());
        assertThat(change.getPreviousStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(change.getNewStatus()).isEqualTo(BookingStatus.BOOKED);
        assertThat(change.getChangedBy().getId()).isEqualTo(f.student().getId());
        assertThat(change.getCreatedAt()).isNotNull();

        mockMvc.perform(get("/api/payments/booking/{id}", f.bookingId())
                        .header(AUTHORIZATION, bearerToken(f.student())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(f.paymentId()))
                .andExpect(jsonPath("$.amount").value(50.0))
                .andExpect(jsonPath("$.canRefund").value(false))
                .andExpect(jsonPath("$.canReschedule").value(true));
    }

    @Test
    void tutorNonattendanceCanBeRescheduledWithSamePaymentAndStudentIssuePreserved() throws Exception {
        Fixture f = fixture();
        jdbcTemplate.update("""
                update bookings set status = 'NOT_HELD',
                    not_held_reason = 'TUTOR_COULD_NOT_ATTEND',
                    not_held_description = 'Tutor could not attend the original lesson',
                    cancelled_at = null, cancelled_by = null, cancellation_reason = null
                where id = ?
                """, f.bookingId());
        Booking original = bookingRepository.findById(f.bookingId()).orElseThrow();
        BookingIssue originalIssue = issueRepository.saveAndFlush(BookingIssue.builder()
                .booking(original).slot(original.getSlot()).reportedBy(f.student())
                .status(BookingIssueStatus.OPEN).issueType(BookingIssueType.OTHER)
                .description("Student account of the original lesson").build());
        jdbcTemplate.update("update availability_slots set booked = true where id = ?", f.oldSlotId());

        reschedule(f.student(), f.bookingId(), f.newSlotId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(f.bookingId()))
                .andExpect(jsonPath("$.status").value("BOOKED"))
                .andExpect(jsonPath("$.slotId").value(f.newSlotId()))
                .andExpect(jsonPath("$.issueStatus").doesNotExist())
                .andExpect(jsonPath("$.awaitingTutorUpdate").value(false));

        Booking saved = bookingRepository.findById(f.bookingId()).orElseThrow();
        assertThat(saved.getNotHeldReason()).isNull();
        assertThat(saved.getNotHeldDescription()).isNull();
        BookingIssue preserved = issueRepository.findById(originalIssue.getId()).orElseThrow();
        assertThat(preserved.getStatus()).isEqualTo(BookingIssueStatus.OPEN);
        assertThat(preserved.getIssueType()).isEqualTo(BookingIssueType.OTHER);
        assertThat(preserved.getReportedBy().getId()).isEqualTo(f.student().getId());
        assertThat(preserved.getSlot().getId()).isEqualTo(f.oldSlotId());
        assertThat(preserved.getDescription()).isEqualTo("Student account of the original lesson");
        assertPayment(f, PaymentStatus.PAID);
        assertThat(paymentRepository.findByBooking_Id(f.bookingId()).orElseThrow().getId())
                .isEqualTo(f.paymentId());
        assertThat(slotRepository.findById(f.oldSlotId()).orElseThrow().isBooked()).isTrue();
        AvailabilitySlot newSlot = slotRepository.findById(f.newSlotId()).orElseThrow();
        assertThat(newSlot.isBooked()).isTrue();
        assertThat(newSlot.getHeldBy()).isNull();
        assertThat(newSlot.getHeldUntil()).isNull();
        List<BookingHistory> history = historyRepository.findAllByBooking_IdOrderByCreatedAtAscIdAsc(f.bookingId());
        BookingHistory change = history.get(history.size() - 1);
        assertThat(change.getAction()).isEqualTo(BookingHistoryAction.RESCHEDULED);
        assertThat(change.getPreviousStatus()).isEqualTo(BookingStatus.NOT_HELD);
        assertThat(change.getNewStatus()).isEqualTo(BookingStatus.BOOKED);
        assertThat(change.getPreviousSlot().getId()).isEqualTo(f.oldSlotId());
        assertThat(change.getNewSlot().getId()).isEqualTo(f.newSlotId());

        mockMvc.perform(get("/api/payments/booking/{id}", f.bookingId())
                        .header(AUTHORIZATION, bearerToken(f.student())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(f.paymentId()))
                .andExpect(jsonPath("$.canRefund").value(false))
                .andExpect(jsonPath("$.canReschedule").value(true));
    }

    @Test
    void oldSlotAlreadyRebookedByAnotherStudentStaysBooked() throws Exception {
        Fixture f = fixture();
        AvailabilitySlot oldSlot = slotRepository.findById(f.oldSlotId()).orElseThrow();
        oldSlot.setBooked(true);
        slotRepository.saveAndFlush(oldSlot);
        Booking replacement = bookingRepository.saveAndFlush(Booking.builder()
                .student(user(Role.STUDENT)).tutor(tutorRepository.findById(f.tutorId()).orElseThrow())
                .subject(subjectRepository.findById(f.subjectId()).orElseThrow()).slot(oldSlot)
                .status(BookingStatus.COMPLETED).build());
        bookingIds.add(replacement.getId());
        payment(replacement);

        reschedule(f.student(), f.bookingId(), f.newSlotId()).andExpect(status().isOk());
        assertThat(slotRepository.findById(f.oldSlotId()).orElseThrow().isBooked()).isTrue();
        Booking preserved = bookingRepository.findById(replacement.getId()).orElseThrow();
        assertThat(preserved.getSlot().getId()).isEqualTo(f.oldSlotId());
        assertThat(preserved.getStatus()).isEqualTo(BookingStatus.COMPLETED);
    }

    @Test
    void tutorCancellationAllowsReschedulingWithoutStudentSixHourRestriction() throws Exception {
        Fixture f = fixture();
        jdbcTemplate.update("update bookings set cancelled_by = 'TUTOR', cancelled_at = ? where id = ?",
                f.oldStart().minusMinutes(5), f.bookingId());
        reschedule(f.student(), f.bookingId(), f.newSlotId()).andExpect(status().isOk());
        assertPayment(f, PaymentStatus.PAID);
    }

    @ParameterizedTest
    @ValueSource(longs = {21600, 21599, 7200})
    void cancellationAtOrAfterSixHourDeadlineCannotReschedule(long secondsBeforeStart) throws Exception {
        Fixture f = fixture();
        jdbcTemplate.update("update bookings set cancelled_at = ? where id = ?",
                f.oldStart().minusSeconds(secondsBeforeStart), f.bookingId());
        reschedule(f.student(), f.bookingId(), f.newSlotId()).andExpect(status().isConflict());
        assertNoReschedule(f);
    }

    @ParameterizedTest
    @EnumSource(value = BookingStatus.class, mode = EnumSource.Mode.EXCLUDE, names = "CANCELLED")
    void onlyCancelledBookingsCanUseThisRescheduleFlow(BookingStatus bookingStatus) throws Exception {
        Fixture f = fixture();
        jdbcTemplate.update("update bookings set status = ? where id = ?", bookingStatus.name(), f.bookingId());
        reschedule(f.student(), f.bookingId(), f.newSlotId()).andExpect(status().isConflict());
        assertThat(bookingRepository.findById(f.bookingId()).orElseThrow().getStatus()).isEqualTo(bookingStatus);
        assertThat(slotRepository.findById(f.newSlotId()).orElseThrow().isBooked()).isFalse();
        assertPayment(f, PaymentStatus.PAID);
    }

    @ParameterizedTest
    @EnumSource(value = PaymentStatus.class, names = {"FAILED", "REFUNDED"})
    void paymentMustStillBePaid(PaymentStatus paymentStatus) throws Exception {
        Fixture f = fixture();
        jdbcTemplate.update("update payments set status = ? where id = ?", paymentStatus.name(), f.paymentId());
        reschedule(f.student(), f.bookingId(), f.newSlotId()).andExpect(status().isConflict());
        assertNoReschedule(f);
        assertPayment(f, paymentStatus);
    }

    @Test
    void missingPaymentReturnsNotFound() throws Exception {
        Fixture f = fixture();
        paymentRepository.deleteById(f.paymentId());
        paymentIds.remove(f.paymentId());
        reschedule(f.student(), f.bookingId(), f.newSlotId()).andExpect(status().isNotFound());
        assertNoReschedule(f);
    }

    @Test
    void missingBookingReturnsNotFound() throws Exception {
        reschedule(user(Role.STUDENT), Long.MAX_VALUE, Long.MAX_VALUE).andExpect(status().isNotFound());
    }

    @Test
    void missingNewSlotReturnsNotFound() throws Exception {
        Fixture f = fixture();
        reschedule(f.student(), f.bookingId(), Long.MAX_VALUE).andExpect(status().isNotFound());
        assertNoReschedule(f);
    }

    @Test
    void anotherStudentCannotRescheduleBooking() throws Exception {
        Fixture f = fixture();
        reschedule(user(Role.STUDENT), f.bookingId(), f.newSlotId()).andExpect(status().isForbidden());
        assertNoReschedule(f);
    }

    @Test
    void anonymousUserCannotReschedule() throws Exception {
        Fixture f = fixture();
        mockMvc.perform(put("/api/bookings/{id}/reschedule", f.bookingId())
                        .contentType(APPLICATION_JSON).content(body(f.newSlotId())))
                .andExpect(status().isUnauthorized());
        assertNoReschedule(f);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"TUTOR", "ADMIN"})
    void nonStudentRoleCannotReschedule(Role role) throws Exception {
        Fixture f = fixture();
        reschedule(role == Role.TUTOR ? f.tutorUser() : user(role), f.bookingId(), f.newSlotId())
                .andExpect(status().isForbidden());
        assertNoReschedule(f);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"slotId\":null}", "{\"slotId\":0}", "{\"slotId\":-1}"})
    void invalidSlotIdIsRejectedByRequestValidation(String body) throws Exception {
        Fixture f = fixture();
        mockMvc.perform(put("/api/bookings/{id}/reschedule", f.bookingId())
                        .header(AUTHORIZATION, bearerToken(f.student()))
                        .contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        assertNoReschedule(f);
    }

    @Test
    void sameSlotIsRejected() throws Exception {
        Fixture f = fixture();
        reschedule(f.student(), f.bookingId(), f.oldSlotId()).andExpect(status().isBadRequest());
        assertNoReschedule(f);
    }

    @Test
    void differentTutorsSlotIsRejected() throws Exception {
        Fixture f = fixture();
        TutorProfile otherTutor = tutor(user(Role.TUTOR));
        jdbcTemplate.update("update availability_slots set tutor_id = ? where id = ?", otherTutor.getId(), f.newSlotId());
        reschedule(f.student(), f.bookingId(), f.newSlotId()).andExpect(status().isBadRequest());
        assertNoReschedule(f);
    }

    @Test
    void bookedSlotIsRejected() throws Exception {
        Fixture f = fixture();
        jdbcTemplate.update("update availability_slots set booked = true where id = ?", f.newSlotId());
        reschedule(f.student(), f.bookingId(), f.newSlotId()).andExpect(status().isConflict());
        assertNoReschedule(f);
        assertThat(slotRepository.findById(f.newSlotId()).orElseThrow().isBooked()).isTrue();
    }

    @Test
    void startedSlotIsRejected() throws Exception {
        Fixture f = fixture();
        LocalDateTime past = LocalDateTime.now().minusMinutes(1);
        jdbcTemplate.update("update availability_slots set start_time = ?, end_time = ? where id = ?",
                past, past.plusHours(1), f.newSlotId());
        reschedule(f.student(), f.bookingId(), f.newSlotId()).andExpect(status().isBadRequest());
        assertNoReschedule(f);
    }

    @ParameterizedTest
    @ValueSource(ints = {30, 61, 120})
    void slotMustBeExactlySixtyMinutes(int minutes) throws Exception {
        Fixture f = fixture();
        AvailabilitySlot slot = slotRepository.findById(f.newSlotId()).orElseThrow();
        jdbcTemplate.update("update availability_slots set end_time = ? where id = ?",
                slot.getStartTime().plusMinutes(minutes), f.newSlotId());
        reschedule(f.student(), f.bookingId(), f.newSlotId()).andExpect(status().isBadRequest());
        assertNoReschedule(f);
    }

    @Test
    void missingHoldIsRejected() throws Exception {
        Fixture f = fixture();
        jdbcTemplate.update("update availability_slots set held_by_user_id = null, held_until = null where id = ?",
                f.newSlotId());
        reschedule(f.student(), f.bookingId(), f.newSlotId()).andExpect(status().isConflict());
        assertNoReschedule(f);
    }

    @ParameterizedTest
    @ValueSource(strings = {"held_by_user_id", "held_until"})
    void databasePreventsHalfPopulatedHold(String column) {
        Fixture f = fixture();
        assertThatThrownBy(() -> jdbcTemplate.update(
                "update availability_slots set %s = null where id = ?".formatted(column), f.newSlotId()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_slot_hold_fields");
        AvailabilitySlot slot = slotRepository.findById(f.newSlotId()).orElseThrow();
        assertThat(slot.getHeldBy().getId()).isEqualTo(f.student().getId());
        assertThat(slot.getHeldUntil()).isNotNull();
        assertNoReschedule(f);
    }

    @Test
    void expiredHoldIsRejected() throws Exception {
        Fixture f = fixture();
        jdbcTemplate.update("update availability_slots set held_until = ? where id = ?",
                LocalDateTime.now().minusSeconds(1), f.newSlotId());
        reschedule(f.student(), f.bookingId(), f.newSlotId()).andExpect(status().isConflict());
        assertNoReschedule(f);
    }

    @Test
    void anotherStudentsHoldIsRejected() throws Exception {
        Fixture f = fixture();
        User other = user(Role.STUDENT);
        jdbcTemplate.update("update availability_slots set held_by_user_id = ? where id = ?", other.getId(), f.newSlotId());
        reschedule(f.student(), f.bookingId(), f.newSlotId()).andExpect(status().isConflict());
        assertNoReschedule(f);
        assertThat(slotRepository.findById(f.newSlotId()).orElseThrow().getHeldBy().getId()).isEqualTo(other.getId());
    }

    @Test
    void repeatedRescheduleToTheCurrentSlotIsRejected() throws Exception {
        Fixture f = fixture();
        reschedule(f.student(), f.bookingId(), f.newSlotId()).andExpect(status().isOk());
        reschedule(f.student(), f.bookingId(), f.newSlotId()).andExpect(status().isBadRequest());
        assertPayment(f, PaymentStatus.PAID);
        assertThat(rescheduleHistoryCount(f)).isEqualTo(1);
    }

    @Test
    void refundedPaymentCannotBeUsedToReschedule() throws Exception {
        Fixture f = fixture();
        refund(f).andExpect(status().isOk());
        reschedule(f.student(), f.bookingId(), f.newSlotId()).andExpect(status().isConflict());
        assertNoReschedule(f);
        assertPayment(f, PaymentStatus.REFUNDED);
    }

    @Test
    void rescheduledActiveBookingCannotImmediatelyBeRefunded() throws Exception {
        Fixture f = fixture();
        reschedule(f.student(), f.bookingId(), f.newSlotId()).andExpect(status().isOk());
        refund(f).andExpect(status().isConflict());
        assertPayment(f, PaymentStatus.PAID);
    }

    @Test
    void concurrentRefundAndRescheduleAllowExactlyOneChoice() throws Exception {
        Fixture f = fixture();
        String token = bearerToken(f.student());
        runConcurrently(
                () -> mockMvc.perform(put("/api/bookings/{id}/reschedule", f.bookingId())
                                .header(AUTHORIZATION, token).contentType(APPLICATION_JSON).content(body(f.newSlotId())))
                        .andReturn().getResponse().getStatus(),
                () -> mockMvc.perform(post("/api/payments/booking/{id}/refund", f.bookingId())
                                .header(AUTHORIZATION, token))
                        .andReturn().getResponse().getStatus());

        Booking booking = bookingRepository.findById(f.bookingId()).orElseThrow();
        if (booking.getStatus() == BookingStatus.BOOKED) {
            assertPayment(f, PaymentStatus.PAID);
            assertThat(booking.getSlot().getId()).isEqualTo(f.newSlotId());
            assertThat(slotRepository.findById(f.newSlotId()).orElseThrow().isBooked()).isTrue();
            assertThat(rescheduleHistoryCount(f)).isEqualTo(1);
        } else {
            assertNoReschedule(f);
            assertPayment(f, PaymentStatus.REFUNDED);
            assertThat(slotRepository.findById(f.newSlotId()).orElseThrow().isBooked()).isFalse();
        }
    }

    @Test
    void concurrentRescheduleRequestsCreateOnlyOneHistoryEntry() throws Exception {
        Fixture f = fixture();
        String token = bearerToken(f.student());
        Callable<Integer> call = () -> mockMvc.perform(put("/api/bookings/{id}/reschedule", f.bookingId())
                        .header(AUTHORIZATION, token).contentType(APPLICATION_JSON).content(body(f.newSlotId())))
                .andReturn().getResponse().getStatus();
        runConcurrently(call, call);
        assertThat(rescheduleHistoryCount(f)).isEqualTo(1);
        assertPayment(f, PaymentStatus.PAID);
    }

    @Test
    void historyFailureRollsBackBookingSlotAndHoldChanges() throws Exception {
        Fixture f = fixture();
        AvailabilitySlot originalTarget = slotRepository.findById(f.newSlotId()).orElseThrow();
        doThrow(new IllegalStateException("Simulated reschedule history failure"))
                .when(historyRepository).save(any(BookingHistory.class));

        assertThatThrownBy(() -> reschedule(f.student(), f.bookingId(), f.newSlotId()))
                .hasRootCauseMessage("Simulated reschedule history failure");

        assertNoReschedule(f);
        assertPayment(f, PaymentStatus.PAID);
        AvailabilitySlot target = slotRepository.findById(f.newSlotId()).orElseThrow();
        assertThat(target.isBooked()).isFalse();
        assertThat(target.getHeldBy().getId()).isEqualTo(f.student().getId());
        assertThat(target.getHeldUntil()).isEqualTo(originalTarget.getHeldUntil());
        assertThat(bookingRepository.findById(f.bookingId()).orElseThrow().getCancellationReason())
                .isEqualTo("Original cancellation reason");
    }

    private void runConcurrently(Callable<Integer> firstCall, Callable<Integer> secondCall) throws Exception {
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(afterStart(firstCall, ready, start));
            var second = executor.submit(afterStart(secondCall, ready, start));
            try {
                assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            } finally {
                start.countDown();
            }
            List<Integer> statuses = List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
            assertThat(statuses.stream().filter(status -> status == 200).count()).isEqualTo(1);
            assertThat(statuses).allMatch(status -> status == 200 || status == 400 || status == 409);
        }
    }

    private Callable<Integer> afterStart(Callable<Integer> call, CountDownLatch ready, CountDownLatch start) {
        return () -> {
            ready.countDown();
            if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Start timeout");
            return call.call();
        };
    }

    private ResultActions reschedule(User user, Long id, Long slotId) throws Exception {
        return mockMvc.perform(put("/api/bookings/{id}/reschedule", id)
                .header(AUTHORIZATION, bearerToken(user)).contentType(APPLICATION_JSON).content(body(slotId)));
    }

    private ResultActions refund(Fixture f) throws Exception {
        return mockMvc.perform(post("/api/payments/booking/{id}/refund", f.bookingId())
                .header(AUTHORIZATION, bearerToken(f.student())));
    }

    private String body(Long slotId) { return "{\"slotId\":" + slotId + "}"; }

    private void assertNoReschedule(Fixture f) {
        Booking saved = bookingRepository.findById(f.bookingId()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(saved.getSlot().getId()).isEqualTo(f.oldSlotId());
        assertThat(saved.getCancelledAt()).isNotNull();
        assertThat(rescheduleHistoryCount(f)).isZero();
    }

    private int rescheduleHistoryCount(Fixture f) {
        return jdbcTemplate.queryForObject(
                "select count(*) from booking_history where booking_id = ? and action = 'RESCHEDULED'",
                Integer.class, f.bookingId());
    }

    private void assertPayment(Fixture f, PaymentStatus status) {
        Payment saved = paymentRepository.findById(f.paymentId()).orElseThrow();
        assertThat(saved.getBooking().getId()).isEqualTo(f.bookingId());
        assertThat(saved.getStatus()).isEqualTo(status);
        assertThat(saved.getAmount()).isEqualByComparingTo("50.00");
        assertThat(saved.getCurrency()).isEqualTo("USD");
        assertThat(saved.getProviderReference()).isEqualTo(f.reference());
    }

    private Fixture fixture() {
        User student = user(Role.STUDENT);
        User tutorUser = user(Role.TUTOR);
        TutorProfile tutor = tutor(tutorUser);
        Subject subject = new Subject();
        subject.setName("Reschedule subject " + UUID.randomUUID());
        subject = subjectRepository.saveAndFlush(subject);
        subjectIds.add(subject.getId());
        TutorSubject offer = new TutorSubject();
        offer.setTutorProfile(tutor);
        offer.setSubject(subject);
        offer.setPrice(new BigDecimal("75.00")); // Existing payment keeps its original 50 USD amount.
        offer = tutorSubjectRepository.saveAndFlush(offer);
        tutorSubjectIds.add(offer.getId());

        LocalDateTime oldStart = LocalDateTime.now().minusDays(2).withNano(0);
        AvailabilitySlot oldSlot = slot(tutor, oldStart, null);
        AvailabilitySlot newSlot = slot(tutor, LocalDateTime.now().plusDays(3).withNano(0), student);
        Booking booking = bookingRepository.saveAndFlush(Booking.builder()
                .student(student).tutor(tutor).subject(subject).slot(oldSlot)
                .topic("Practice integration").meetLink("https://example.com/demo-meeting")
                .status(BookingStatus.CANCELLED).cancelledBy(Role.STUDENT)
                .cancellationReason("Original cancellation reason").cancelledAt(oldStart.minusHours(7)).build());
        bookingIds.add(booking.getId());
        Payment payment = payment(booking);
        historyRepository.saveAndFlush(BookingHistory.builder()
                .booking(booking).changedBy(student).action(BookingHistoryAction.CANCELLED)
                .previousSlot(oldSlot).newSlot(oldSlot).previousStatus(BookingStatus.BOOKED)
                .newStatus(BookingStatus.CANCELLED).reason("Original cancellation reason").build());
        return new Fixture(student, tutorUser, tutor.getId(), subject.getId(), booking.getId(),
                oldSlot.getId(), newSlot.getId(), oldStart, payment.getId(), payment.getProviderReference());
    }

    private AvailabilitySlot slot(TutorProfile tutor, LocalDateTime start, User heldBy) {
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setTutor(tutor);
        slot.setStartTime(start);
        slot.setEndTime(start.plusHours(1));
        slot.setHeldBy(heldBy);
        slot.setHeldUntil(heldBy == null ? null : LocalDateTime.now().plusMinutes(4).withNano(0));
        slot = slotRepository.saveAndFlush(slot);
        slotIds.add(slot.getId());
        return slot;
    }

    private Payment payment(Booking booking) {
        Payment payment = new Payment();
        payment.setBooking(booking);
        payment.setAmount(new BigDecimal("50.00"));
        payment.setCurrency("USD");
        payment.setStatus(PaymentStatus.PAID);
        payment.setProviderReference("demo-reschedule-test-" + UUID.randomUUID());
        payment = paymentRepository.saveAndFlush(payment);
        paymentIds.add(payment.getId());
        return payment;
    }

    private TutorProfile tutor(User user) {
        TutorProfile tutor = new TutorProfile();
        tutor.setUser(user);
        tutor = tutorRepository.saveAndFlush(tutor);
        googleConnectionRepository.saveConnection(user.getId(), "test-only-placeholder", "tutor@example.com");
        tutorIds.add(tutor.getId());
        return tutor;
    }

    private User user(Role role) {
        String unique = "reschedule-test-" + UUID.randomUUID() + "@example.com";
        User user = userRepository.saveAndFlush(User.builder().name("Reschedule").surname("Test")
                .username(unique).email(unique).password("encoded").role(role).build());
        userIds.add(user.getId());
        return user;
    }

    private String bearerToken(User user) {
        UserPrincipal principal = new UserPrincipal(user);
        var authentication = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        return "Bearer " + jwtTokenProvider.generateToken(authentication);
    }

    private record Fixture(User student, User tutorUser, Long tutorId, Long subjectId, Long bookingId,
                           Long oldSlotId, Long newSlotId, LocalDateTime oldStart,
                           Long paymentId, String reference) {}
}
