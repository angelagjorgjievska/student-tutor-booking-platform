package mk.ukim.finki.tutorapp.web.controller;

import mk.ukim.finki.tutorapp.TutorappApplication;
import mk.ukim.finki.tutorapp.model.AvailabilitySlot;
import mk.ukim.finki.tutorapp.model.Booking;
import mk.ukim.finki.tutorapp.model.Subject;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.repository.AvailabilitySlotRepository;
import mk.ukim.finki.tutorapp.repository.BookingRepository;
import mk.ukim.finki.tutorapp.repository.SubjectRepository;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import mk.ukim.finki.tutorapp.repository.UserRepository;
import mk.ukim.finki.tutorapp.security.JwtTokenProvider;
import mk.ukim.finki.tutorapp.security.UserPrincipal;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = TutorappApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class StudentSubjectsCountHttpTests {

    private static final String ENDPOINT = "/api/bookings/subjects/count";

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private UserRepository userRepository;
    @Autowired private TutorProfileRepository tutorRepository;
    @Autowired private SubjectRepository subjectRepository;
    @Autowired private AvailabilitySlotRepository slotRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    private User student;
    private TutorProfile tutor;
    private Subject subject;

    @BeforeEach
    void prepareOnlyTestDatabase() {
        assertThat(jdbcTemplate.queryForObject("select current_database()", String.class))
                .isEqualTo("tutordb_test");
        for (String table : List.of("users", "tutor_profiles", "subjects", "availability_slots", "bookings")) {
            jdbcTemplate.execute("""
                    select setval(pg_get_serial_sequence('%s', 'id'),
                        coalesce((select max(id) from %s), 0) + 1, false)
                    """.formatted(table, table));
        }
        student = user(Role.STUDENT);
        tutor = new TutorProfile();
        tutor.setUser(user(Role.TUTOR));
        tutor = tutorRepository.saveAndFlush(tutor);
        subject = subject();
    }

    @Test
    void anonymousRequestRequiresAuthentication() throws Exception {
        mockMvc.perform(get(ENDPOINT)).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"TUTOR", "ADMIN"})
    void otherRolesCannotAccessStudentSubjectCount(Role role) throws Exception {
        mockMvc.perform(get(ENDPOINT).header(AUTHORIZATION, token(user(role))))
                .andExpect(status().isForbidden());
    }

    @Test
    void studentWithoutBookingsReceivesZero() throws Exception {
        mockMvc.perform(get(ENDPOINT).header(AUTHORIZATION, token(student)))
                .andExpect(status().isOk())
                .andExpect(content().string("0"));
    }

    @Test
    void countsDistinctSubjectsAcrossAllBookingsBeyondFirstPage() throws Exception {
        LocalDateTime start = LocalDateTime.now().minusDays(2);
        for (int index = 0; index < 12; index++) {
            booking(student, subject, start.minusDays(index), BookingStatus.COMPLETED);
        }
        booking(student, subject, start, BookingStatus.CANCELLED);
        booking(student, subject(), LocalDateTime.now().plusDays(1), BookingStatus.BOOKED);
        booking(student, subject(), LocalDateTime.now().minusMinutes(30), BookingStatus.BOOKED);

        assertCount(3);
    }

    @Test
    void countsCompletedAndUnfinishedActiveLessonsButExcludesOtherStatusesAndExpiredSlots() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        booking(student, subject, now.minusDays(5), BookingStatus.COMPLETED);
        booking(student, subject(), now.plusDays(1), BookingStatus.BOOKED);
        booking(student, subject(), now.minusMinutes(30), BookingStatus.BOOKED);
        for (BookingStatus excluded : List.of(BookingStatus.CANCELLED, BookingStatus.NOT_HELD)) {
            booking(student, subject(), now.plusDays(2), excluded);
        }
        booking(student, subject(), now.minusHours(2), BookingStatus.BOOKED);
        booking(student, subject(), now.minusHours(2), BookingStatus.BOOKED);

        assertCount(3);
    }

    @Test
    void otherStudentsAndSpoofedQueryParametersCannotChangeWhoseSubjectsAreCounted() throws Exception {
        LocalDateTime start = LocalDateTime.now().minusDays(1);
        booking(student, subject, start, BookingStatus.COMPLETED);
        User otherStudent = user(Role.STUDENT);
        booking(otherStudent, subject(), start, BookingStatus.COMPLETED);
        booking(otherStudent, subject(), start, BookingStatus.COMPLETED);

        mockMvc.perform(get(ENDPOINT).header(AUTHORIZATION, token(student))
                        .param("studentId", otherStudent.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string("1"));
    }

    private void assertCount(int expected) throws Exception {
        mockMvc.perform(get(ENDPOINT).header(AUTHORIZATION, token(student)))
                .andExpect(status().isOk())
                .andExpect(content().string(Integer.toString(expected)));
    }

    private void booking(User owner, Subject bookingSubject, LocalDateTime start, BookingStatus status) {
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setTutor(tutor);
        slot.setStartTime(start);
        slot.setEndTime(start.plusHours(1));
        slot.setBooked(status != BookingStatus.CANCELLED);
        slot = slotRepository.saveAndFlush(slot);
        bookingRepository.saveAndFlush(Booking.builder()
                .student(owner).tutor(tutor).subject(bookingSubject).slot(slot)
                .status(status).topic("Student subject count test").build());
    }

    private Subject subject() {
        Subject value = new Subject();
        value.setName("Subject count " + UUID.randomUUID());
        return subjectRepository.saveAndFlush(value);
    }

    private User user(Role role) {
        String email = "subject-count-" + UUID.randomUUID() + "@example.com";
        return userRepository.saveAndFlush(User.builder().name("Subject").surname("Count test")
                .username(email).email(email).password("encoded-test-password").role(role).build());
    }

    private String token(User user) {
        UserPrincipal principal = new UserPrincipal(user);
        var authentication = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        return "Bearer " + jwtTokenProvider.generateToken(authentication);
    }
}
