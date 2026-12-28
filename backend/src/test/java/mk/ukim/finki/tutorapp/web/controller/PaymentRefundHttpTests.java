package mk.ukim.finki.tutorapp.web.controller;

import mk.ukim.finki.tutorapp.TutorappApplication;
import mk.ukim.finki.tutorapp.model.AvailabilitySlot;
import mk.ukim.finki.tutorapp.model.Booking;
import mk.ukim.finki.tutorapp.model.Payment;
import mk.ukim.finki.tutorapp.model.Subject;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.LessonNotHeldReason;
import mk.ukim.finki.tutorapp.model.enumerations.PaymentStatus;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.repository.AvailabilitySlotRepository;
import mk.ukim.finki.tutorapp.repository.BookingRepository;
import mk.ukim.finki.tutorapp.repository.PaymentRepository;
import mk.ukim.finki.tutorapp.repository.SubjectRepository;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import mk.ukim.finki.tutorapp.repository.UserRepository;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = TutorappApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PaymentRefundHttpTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private UserRepository userRepository;
    @Autowired private TutorProfileRepository tutorRepository;
    @Autowired private SubjectRepository subjectRepository;
    @Autowired private AvailabilitySlotRepository slotRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    private final List<Long> createdUserIds = new ArrayList<>();
    private Long tutorId;
    private Long subjectId;
    private Long slotId;
    private Long bookingId;
    private Long paymentId;

    // No test-level transaction: HTTP requests must use the service's own transaction.
    @BeforeEach
    void syncSequences() {
        for (String table : List.of("users", "tutor_profiles", "subjects",
                "availability_slots", "bookings", "payments")) {
            jdbcTemplate.execute("""
                    select setval(pg_get_serial_sequence('%s', 'id'),
                        coalesce((select max(id) from %s), 0) + 1, false)
                    """.formatted(table, table));
        }
    }

    @AfterEach
    void removeOnlyThisTestsFixtures() {
        if (paymentId != null) paymentRepository.deleteById(paymentId);
        if (bookingId != null) bookingRepository.deleteById(bookingId);
        if (slotId != null) slotRepository.deleteById(slotId);
        if (subjectId != null) subjectRepository.deleteById(subjectId);
        if (tutorId != null) tutorRepository.deleteById(tutorId);
        for (Long userId : createdUserIds) userRepository.deleteById(userId);
    }

    @Test
    void earlyCancellationCanBeRefundedEvenAfterOriginalLessonDate() throws Exception {
        Fixture fixture = fixture(Role.STUDENT, 21601, PaymentStatus.PAID);

        assertEligibility(fixture, true);
        refund(fixture.student(), bookingId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(paymentId))
                .andExpect(jsonPath("$.bookingId").value(bookingId))
                .andExpect(jsonPath("$.amount").value(50.0))
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.status").value("REFUNDED"))
                .andExpect(jsonPath("$.canRefund").value(false))
                .andExpect(jsonPath("$.canReschedule").value(false));

        assertPaymentStatus(PaymentStatus.REFUNDED);
        assertEligibility(fixture, false);
        assertThat(bookingRepository.findById(bookingId).orElseThrow().getStatus())
                .isEqualTo(BookingStatus.CANCELLED);
        Payment saved = paymentRepository.findById(paymentId).orElseThrow();
        assertThat(saved.getAmount()).isEqualByComparingTo("50.00");
        assertThat(saved.getProviderReference()).isEqualTo(fixture.providerReference());
        assertThat(slotRepository.findById(slotId).orElseThrow().isBooked()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(longs = {21600, 21599, 7200})
    void studentCancellationAtOrAfterSixHourDeadlineIsRejected(long secondsBeforeStart) throws Exception {
        Fixture fixture = fixture(Role.STUDENT, secondsBeforeStart, PaymentStatus.PAID);
        assertEligibility(fixture, false);
        refund(fixture.student(), bookingId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("This booking is not eligible for a refund"));
        assertPaymentStatus(PaymentStatus.PAID);
    }

    @Test
    void tutorCancellationFiveMinutesBeforeStartAllowsStudentRefund() throws Exception {
        Fixture fixture = fixture(Role.TUTOR, 300, PaymentStatus.PAID);
        assertEligibility(fixture, true);
        refund(fixture.student(), bookingId).andExpect(status().isOk());
        assertPaymentStatus(PaymentStatus.REFUNDED);
    }

    @ParameterizedTest
    @EnumSource(LessonNotHeldReason.class)
    void notHeldReasonControlsRefundAndRescheduleEligibility(LessonNotHeldReason reason) throws Exception {
        Fixture fixture = fixture(null, 25200, PaymentStatus.PAID);
        jdbcTemplate.update("""
                update bookings set status = 'NOT_HELD', not_held_reason = ?,
                    not_held_description = 'Original lesson was not held',
                    cancelled_at = null, cancelled_by = null where id = ?
                """, reason.name(), bookingId);
        jdbcTemplate.update("update availability_slots set booked = true where id = ?", slotId);

        boolean eligible = reason != LessonNotHeldReason.STUDENT_DID_NOT_ATTEND;
        assertEligibility(fixture, eligible);
        refund(fixture.student(), bookingId)
                .andExpect(eligible ? status().isOk() : status().isConflict());

        assertPaymentStatus(eligible ? PaymentStatus.REFUNDED : PaymentStatus.PAID);
        assertEligibility(fixture, false);
        Booking saved = bookingRepository.findById(bookingId).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(BookingStatus.NOT_HELD);
        assertThat(saved.getNotHeldReason()).isEqualTo(reason);
        assertThat(slotRepository.findById(slotId).orElseThrow().isBooked()).isTrue();
    }

    @Test
    void cancellationWithoutTimestampDoesNotAuthorizeRefund() throws Exception {
        Fixture fixture = fixture(Role.TUTOR, 300, PaymentStatus.PAID);
        jdbcTemplate.update("update bookings set cancelled_at = null where id = ?", bookingId);
        assertEligibility(fixture, false);
        refund(fixture.student(), bookingId).andExpect(status().isConflict());
        assertPaymentStatus(PaymentStatus.PAID);
    }

    @Test
    void cancellationWithoutKnownActorDoesNotAuthorizeRefund() throws Exception {
        Fixture fixture = fixture(null, 25200, PaymentStatus.PAID);
        assertEligibility(fixture, false);
        refund(fixture.student(), bookingId).andExpect(status().isConflict());
        assertPaymentStatus(PaymentStatus.PAID);
    }

    @ParameterizedTest
    @EnumSource(value = BookingStatus.class, mode = EnumSource.Mode.EXCLUDE, names = "CANCELLED")
    void nonCancelledBookingCannotBeRefunded(BookingStatus bookingStatus) throws Exception {
        Fixture fixture = fixture(Role.STUDENT, 25200, PaymentStatus.PAID);
        jdbcTemplate.update("update bookings set status = ? where id = ?", bookingStatus.name(), bookingId);
        assertEligibility(fixture, false);
        refund(fixture.student(), bookingId).andExpect(status().isConflict());
        assertPaymentStatus(PaymentStatus.PAID);
    }

    @Test
    void anotherStudentCannotRefundOwnersPayment() throws Exception {
        fixture(Role.STUDENT, 25200, PaymentStatus.PAID);
        refund(user(Role.STUDENT), bookingId).andExpect(status().isForbidden());
        assertPaymentStatus(PaymentStatus.PAID);
    }

    @Test
    void anotherStudentCannotReadPaymentOrEligibility() throws Exception {
        fixture(Role.STUDENT, 25200, PaymentStatus.PAID);
        mockMvc.perform(get("/api/payments/booking/{id}", bookingId)
                        .header(AUTHORIZATION, bearerToken(user(Role.STUDENT))))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymousUserCannotRefundPayment() throws Exception {
        fixture(Role.STUDENT, 25200, PaymentStatus.PAID);
        mockMvc.perform(post("/api/payments/booking/{id}/refund", bookingId))
                .andExpect(status().isUnauthorized());
        assertPaymentStatus(PaymentStatus.PAID);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"TUTOR", "ADMIN"})
    void nonStudentRoleCannotRefundPayment(Role role) throws Exception {
        Fixture fixture = fixture(Role.STUDENT, 25200, PaymentStatus.PAID);
        User caller = role == Role.TUTOR ? fixture.tutorUser() : user(role);
        refund(caller, bookingId).andExpect(status().isForbidden());
        assertPaymentStatus(PaymentStatus.PAID);
    }

    @ParameterizedTest
    @EnumSource(value = PaymentStatus.class, names = {"FAILED", "REFUNDED"})
    void onlyPaidPaymentCanBeRefunded(PaymentStatus paymentStatus) throws Exception {
        Fixture fixture = fixture(Role.STUDENT, 25200, paymentStatus);
        assertEligibility(fixture, false);
        refund(fixture.student(), bookingId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Only paid payments can be refunded"));
        assertPaymentStatus(paymentStatus);
    }

    @Test
    void repeatingSuccessfulRefundIsRejected() throws Exception {
        Fixture fixture = fixture(Role.STUDENT, 25200, PaymentStatus.PAID);
        refund(fixture.student(), bookingId).andExpect(status().isOk());
        refund(fixture.student(), bookingId).andExpect(status().isConflict());
        assertPaymentStatus(PaymentStatus.REFUNDED);
    }

    @Test
    void missingPaymentReturnsNotFound() throws Exception {
        Fixture fixture = fixture(Role.STUDENT, 25200, PaymentStatus.PAID);
        paymentRepository.deleteById(paymentId);
        paymentId = null;
        refund(fixture.student(), bookingId)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Payment not found"));
    }

    @Test
    void missingBookingReturnsNotFound() throws Exception {
        refund(user(Role.STUDENT), Long.MAX_VALUE)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Booking not found"));
    }

    @Test
    void concurrentRefundRequestsAllowExactlyOneSuccess() throws Exception {
        Fixture fixture = fixture(Role.STUDENT, 25200, PaymentStatus.PAID);
        String token = bearerToken(fixture.student());
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var request = (java.util.concurrent.Callable<Integer>) () -> {
                ready.countDown();
                if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Start timeout");
                return mockMvc.perform(post("/api/payments/booking/{id}/refund", fixture.bookingId())
                                .header(AUTHORIZATION, token))
                        .andReturn().getResponse().getStatus();
            };
            var first = executor.submit(request);
            var second = executor.submit(request);
            try {
                assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            } finally {
                start.countDown();
            }
            assertThat(List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(200, 409);
        }
        assertPaymentStatus(PaymentStatus.REFUNDED);
    }

    private void assertEligibility(Fixture fixture, boolean expected) throws Exception {
        mockMvc.perform(get("/api/payments/booking/{id}", fixture.bookingId())
                        .header(AUTHORIZATION, bearerToken(fixture.student())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canRefund").value(expected))
                .andExpect(jsonPath("$.canReschedule").value(expected));
    }

    private ResultActions refund(User caller, Long id) throws Exception {
        return mockMvc.perform(post("/api/payments/booking/{id}/refund", id)
                .header(AUTHORIZATION, bearerToken(caller)));
    }

    private void assertPaymentStatus(PaymentStatus expected) {
        assertThat(paymentRepository.findById(paymentId).orElseThrow().getStatus()).isEqualTo(expected);
    }

    private Fixture fixture(Role cancelledBy, long secondsBeforeStart, PaymentStatus paymentStatus) {
        User student = user(Role.STUDENT);
        User tutorUser = user(Role.TUTOR);
        TutorProfile tutor = new TutorProfile();
        tutor.setUser(tutorUser);
        tutor = tutorRepository.saveAndFlush(tutor);
        tutorId = tutor.getId();

        Subject subject = new Subject();
        subject.setName("Refund subject " + UUID.randomUUID());
        subject = subjectRepository.saveAndFlush(subject);
        subjectId = subject.getId();

        LocalDateTime startTime = LocalDateTime.now().minusDays(2).withNano(0);
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setTutor(tutor);
        slot.setStartTime(startTime);
        slot.setEndTime(startTime.plusHours(1));
        slot.setBooked(false);
        slot = slotRepository.saveAndFlush(slot);
        slotId = slot.getId();

        Booking booking = bookingRepository.saveAndFlush(Booking.builder()
                .student(student).tutor(tutor).subject(subject).slot(slot)
                .status(BookingStatus.CANCELLED).cancelledBy(cancelledBy)
                .cancelledAt(startTime.minusSeconds(secondsBeforeStart)).build());
        bookingId = booking.getId();

        String reference = "demo-refund-test-" + UUID.randomUUID();
        Payment payment = new Payment();
        payment.setBooking(booking);
        payment.setAmount(new BigDecimal("50.00"));
        payment.setCurrency("USD");
        payment.setStatus(paymentStatus);
        payment.setProviderReference(reference);
        payment = paymentRepository.saveAndFlush(payment);
        paymentId = payment.getId();
        return new Fixture(student, tutorUser, bookingId, reference);
    }

    private User user(Role role) {
        String unique = "refund-test-" + UUID.randomUUID() + "@example.com";
        User user = userRepository.saveAndFlush(User.builder()
                .name("Refund").surname("Test").username(unique).email(unique)
                .password("encoded").role(role).build());
        createdUserIds.add(user.getId());
        return user;
    }

    private String bearerToken(User user) {
        UserPrincipal principal = new UserPrincipal(user);
        var authentication = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        return "Bearer " + jwtTokenProvider.generateToken(authentication);
    }

    private record Fixture(User student, User tutorUser, Long bookingId, String providerReference) {}
}
