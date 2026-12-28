package mk.ukim.finki.tutorapp.web.controller;

import mk.ukim.finki.tutorapp.TutorappApplication;
import mk.ukim.finki.tutorapp.model.AvailabilitySlot;
import mk.ukim.finki.tutorapp.model.Booking;
import mk.ukim.finki.tutorapp.model.Payment;
import mk.ukim.finki.tutorapp.model.Subject;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = TutorappApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StudentPaymentsHttpTests {

    private static final LocalDateTime CREATED = LocalDateTime.of(2026, 10, 1, 9, 0);

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private UserRepository userRepository;
    @Autowired private TutorProfileRepository tutorRepository;
    @Autowired private SubjectRepository subjectRepository;
    @Autowired private AvailabilitySlotRepository slotRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    private final List<Long> userIds = new ArrayList<>();
    private final List<Long> tutorIds = new ArrayList<>();
    private final List<Long> subjectIds = new ArrayList<>();
    private final List<Long> slotIds = new ArrayList<>();
    private final List<Long> bookingIds = new ArrayList<>();
    private final List<Long> paymentIds = new ArrayList<>();

    @BeforeEach
    void prepareOnlyTestDatabase() {
        assertThat(jdbcTemplate.queryForObject("select current_database()", String.class))
                .isEqualTo("tutordb_test");
        for (String table : List.of("users", "tutor_profiles", "subjects", "availability_slots",
                "bookings", "payments")) {
            jdbcTemplate.execute("""
                    select setval(pg_get_serial_sequence('%s', 'id'),
                        coalesce((select max(id) from %s), 0) + 1, false)
                    """.formatted(table, table));
        }
    }

    @AfterEach
    void removeOnlyCreatedFixtures() {
        for (Long id : paymentIds) paymentRepository.deleteById(id);
        for (Long id : bookingIds) bookingRepository.deleteById(id);
        for (Long id : slotIds) slotRepository.deleteById(id);
        for (Long id : subjectIds) subjectRepository.deleteById(id);
        for (Long id : tutorIds) tutorRepository.deleteById(id);
        for (Long id : userIds) userRepository.deleteById(id);
    }

    @Test
    void anonymousRequestRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/payments")).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"TUTOR", "ADMIN"})
    void otherRolesCannotReadStudentPaymentOverview(Role role) throws Exception {
        mockMvc.perform(get("/api/payments").header(AUTHORIZATION, token(user(role))))
                .andExpect(status().isForbidden());
    }

    @Test
    void studentWithNoPaymentsGetsEmptyListAndZeroTotalsDespiteOtherStudentsPayments() throws Exception {
        User student = user(Role.STUDENT);
        payment(user(Role.STUDENT), PaymentStatus.PAID, "75.00", CREATED, BookingStatus.COMPLETED);

        mockMvc.perform(get("/api/payments").header(AUTHORIZATION, token(student)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payments").isArray())
                .andExpect(jsonPath("$.payments.length()").value(0))
                .andExpect(jsonPath("$.totalSpent").value(0))
                .andExpect(jsonPath("$.totalRefunded").value(0))
                .andExpect(jsonPath("$.currency").value("USD"));
    }

    @Test
    void historyUsesPaymentDateOrderAndIncludesMetadataOnBothListAndSinglePaymentEndpoints() throws Exception {
        User student = user(Role.STUDENT);
        Fixture older = payment(student, PaymentStatus.PAID, "35.50", CREATED, BookingStatus.COMPLETED);
        Fixture newer = payment(student, PaymentStatus.PAID, "50.25", CREATED.plusDays(2), BookingStatus.BOOKED);
        // Session dates deliberately run in the opposite order to payment dates.
        jdbcTemplate.update("update availability_slots set start_time = ?, end_time = ? where id = ?",
                CREATED.plusDays(20), CREATED.plusDays(20).plusHours(1), older.booking().getSlot().getId());

        mockMvc.perform(get("/api/payments").header(AUTHORIZATION, token(student)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payments.length()").value(2))
                .andExpect(jsonPath("$.payments[0].id").value(newer.payment().getId()))
                .andExpect(jsonPath("$.payments[0].bookingId").value(newer.booking().getId()))
                .andExpect(jsonPath("$.payments[0].subjectName").value(newer.subject().getName()))
                .andExpect(jsonPath("$.payments[0].tutorName").value("Payments Tutor"))
                .andExpect(jsonPath("$.payments[0].createdAt").value("2026-10-03T09:00:00"))
                .andExpect(jsonPath("$.payments[0].amount").value(50.25))
                .andExpect(jsonPath("$.payments[0].currency").value("USD"))
                .andExpect(jsonPath("$.payments[0].status").value("PAID"))
                .andExpect(jsonPath("$.payments[0].canRefund").value(false))
                .andExpect(jsonPath("$.payments[0].canReschedule").value(false))
                .andExpect(jsonPath("$.payments[1].id").value(older.payment().getId()))
                .andExpect(jsonPath("$.totalSpent").value(85.75))
                .andExpect(jsonPath("$.totalRefunded").value(0));

        mockMvc.perform(get("/api/payments/booking/{id}", newer.booking().getId())
                        .header(AUTHORIZATION, token(student)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(newer.payment().getId()))
                .andExpect(jsonPath("$.subjectName").value(newer.subject().getName()))
                .andExpect(jsonPath("$.tutorName").value("Payments Tutor"))
                .andExpect(jsonPath("$.createdAt").value("2026-10-03T09:00:00"));
    }

    @Test
    void decimalTotalsSeparatePaidAndRefundedAndExcludeFailedPayments() throws Exception {
        User student = user(Role.STUDENT);
        payment(student, PaymentStatus.PAID, "0.10", CREATED, BookingStatus.COMPLETED);
        payment(student, PaymentStatus.PAID, "0.20", CREATED.plusHours(1), BookingStatus.COMPLETED);
        payment(student, PaymentStatus.PAID, "49.95", CREATED.plusHours(2), BookingStatus.BOOKED);
        payment(student, PaymentStatus.REFUNDED, "12.34", CREATED.plusHours(3), BookingStatus.CANCELLED);
        payment(student, PaymentStatus.REFUNDED, "0.06", CREATED.plusHours(4), BookingStatus.CANCELLED);
        payment(student, PaymentStatus.FAILED, "100.00", CREATED.plusHours(5), BookingStatus.CANCELLED);

        mockMvc.perform(get("/api/payments").header(AUTHORIZATION, token(student)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payments.length()").value(6))
                .andExpect(jsonPath("$.totalSpent").value(50.25))
                .andExpect(jsonPath("$.totalRefunded").value(12.40))
                .andExpect(jsonPath("$.payments[0].status").value("FAILED"));
    }

    @Test
    void suppliedStudentIdCannotExposeAnotherStudentsHistoryOrTotals() throws Exception {
        User student = user(Role.STUDENT);
        User otherStudent = user(Role.STUDENT);
        Fixture own = payment(student, PaymentStatus.PAID, "22.50", CREATED, BookingStatus.COMPLETED);
        payment(otherStudent, PaymentStatus.PAID, "999.99", CREATED.plusDays(1), BookingStatus.COMPLETED);
        payment(otherStudent, PaymentStatus.REFUNDED, "77.00", CREATED.plusDays(2), BookingStatus.CANCELLED);

        mockMvc.perform(get("/api/payments").param("studentId", otherStudent.getId().toString())
                        .header(AUTHORIZATION, token(student)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payments.length()").value(1))
                .andExpect(jsonPath("$.payments[0].id").value(own.payment().getId()))
                .andExpect(jsonPath("$.payments[0].subjectName").value(own.subject().getName()))
                .andExpect(jsonPath("$.totalSpent").value(22.50))
                .andExpect(jsonPath("$.totalRefunded").value(0));
    }

    @Test
    void paidCancelledBookingRemainsSpentUntilRefundIsActuallyRequested() throws Exception {
        User student = user(Role.STUDENT);
        payment(student, PaymentStatus.PAID, "50.00", CREATED, BookingStatus.CANCELLED);

        mockMvc.perform(get("/api/payments").header(AUTHORIZATION, token(student)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSpent").value(50.00))
                .andExpect(jsonPath("$.totalRefunded").value(0))
                .andExpect(jsonPath("$.payments[0].status").value("PAID"))
                .andExpect(jsonPath("$.payments[0].canRefund").value(true));
    }

    @Test
    void refundMovesAmountBetweenTotalsWithoutChangingPaymentIdOrOriginalPaymentDate() throws Exception {
        User student = user(Role.STUDENT);
        Fixture fixture = payment(student, PaymentStatus.PAID, "50.00", CREATED, BookingStatus.CANCELLED);
        String authorization = token(student);

        mockMvc.perform(post("/api/payments/booking/{id}/refund", fixture.booking().getId())
                        .header(AUTHORIZATION, authorization))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(fixture.payment().getId()))
                .andExpect(jsonPath("$.status").value("REFUNDED"))
                .andExpect(jsonPath("$.subjectName").value(fixture.subject().getName()))
                .andExpect(jsonPath("$.tutorName").value("Payments Tutor"))
                .andExpect(jsonPath("$.createdAt").value("2026-10-01T09:00:00"));

        mockMvc.perform(get("/api/payments").header(AUTHORIZATION, authorization))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payments.length()").value(1))
                .andExpect(jsonPath("$.payments[0].id").value(fixture.payment().getId()))
                .andExpect(jsonPath("$.payments[0].createdAt").value("2026-10-01T09:00:00"))
                .andExpect(jsonPath("$.totalSpent").value(0))
                .andExpect(jsonPath("$.totalRefunded").value(50.00));
    }

    private Fixture payment(User student, PaymentStatus paymentStatus, String amount,
                            LocalDateTime createdAt, BookingStatus bookingStatus) {
        TutorProfile tutor = new TutorProfile();
        tutor.setUser(user(Role.TUTOR));
        tutor = tutorRepository.saveAndFlush(tutor);
        tutorIds.add(tutor.getId());
        Subject subject = new Subject();
        subject.setName("Payments subject " + UUID.randomUUID());
        subject = subjectRepository.saveAndFlush(subject);
        subjectIds.add(subject.getId());
        LocalDateTime sessionStart = CREATED.plusDays(10);
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setTutor(tutor);
        slot.setStartTime(sessionStart);
        slot.setEndTime(sessionStart.plusHours(1));
        slot.setBooked(bookingStatus != BookingStatus.CANCELLED);
        slot = slotRepository.saveAndFlush(slot);
        slotIds.add(slot.getId());
        Booking booking = Booking.builder().student(student).tutor(tutor).subject(subject).slot(slot)
                .status(bookingStatus).topic("Payment history test lesson").build();
        if (bookingStatus == BookingStatus.CANCELLED) {
            booking.setCancelledBy(Role.TUTOR);
            booking.setCancelledAt(sessionStart.minusMinutes(5));
        }
        booking = bookingRepository.saveAndFlush(booking);
        bookingIds.add(booking.getId());
        Payment payment = new Payment();
        payment.setBooking(booking);
        payment.setAmount(new BigDecimal(amount));
        payment.setCurrency("USD");
        payment.setStatus(paymentStatus);
        payment.setProviderReference("demo-payments-test-" + UUID.randomUUID());
        payment = paymentRepository.saveAndFlush(payment);
        paymentIds.add(payment.getId());
        jdbcTemplate.update("update payments set created_at = ? where id = ?", createdAt, payment.getId());
        return new Fixture(payment, booking, subject);
    }

    private User user(Role role) {
        String unique = "payments-test-" + UUID.randomUUID() + "@example.com";
        User user = userRepository.saveAndFlush(User.builder().name("Payments")
                .surname(role == Role.TUTOR ? "Tutor" : "Student").username(unique).email(unique)
                .password("encoded-test-password").role(role).build());
        userIds.add(user.getId());
        return user;
    }

    private String token(User user) {
        UserPrincipal principal = new UserPrincipal(user);
        var authentication = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        return "Bearer " + jwtTokenProvider.generateToken(authentication);
    }

    private record Fixture(Payment payment, Booking booking, Subject subject) {}
}
