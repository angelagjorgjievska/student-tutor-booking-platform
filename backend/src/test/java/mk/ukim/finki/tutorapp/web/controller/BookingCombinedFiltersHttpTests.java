package mk.ukim.finki.tutorapp.web.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mk.ukim.finki.tutorapp.TutorappApplication;
import mk.ukim.finki.tutorapp.model.*;
import mk.ukim.finki.tutorapp.model.enumerations.*;
import mk.ukim.finki.tutorapp.repository.*;
import mk.ukim.finki.tutorapp.security.JwtTokenProvider;
import mk.ukim.finki.tutorapp.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = TutorappApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class BookingCombinedFiltersHttpTests {
    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider jwt;
    @Autowired private UserRepository users;
    @Autowired private TutorProfileRepository tutors;
    @Autowired private SubjectRepository subjects;
    @Autowired private AvailabilitySlotRepository slots;
    @Autowired private BookingRepository bookings;
    @Autowired private ReviewRepository reviews;
    @Autowired private BookingIssueRepository issues;
    @Autowired private JdbcTemplate jdbc;

    private final ObjectMapper mapper = new ObjectMapper();
    private User student;
    private User tutorUser;
    private TutorProfile tutor;
    private Subject subject;
    private List<Long> pastIds;

    @BeforeEach
    void seedIsolatedFixtures() {
        for (String table : List.of("users", "tutor_profiles", "subjects", "availability_slots", "bookings", "reviews")) {
            jdbc.execute("""
                    select setval(pg_get_serial_sequence('%s', 'id'),
                        coalesce((select max(id) from %s), 0) + 1, false)
                    """.formatted(table, table));
        }
        student = user(Role.STUDENT);
        tutorUser = user(Role.TUTOR);
        tutor = new TutorProfile();
        tutor.setUser(tutorUser);
        tutor = tutors.saveAndFlush(tutor);
        subject = new Subject();
        subject.setName("Combined filter " + UUID.randomUUID());
        subject = subjects.saveAndFlush(subject);

        LocalDateTime now = LocalDateTime.now().withNano(0);
        booking(student, tutor, now.plusDays(2), BookingStatus.BOOKED, BookingIssueStatus.OPEN);
        booking(student, tutor, now.minusMinutes(30), BookingStatus.BOOKED, null);
        Booking awaitingBooked = booking(student, tutor, now.minusHours(3), BookingStatus.BOOKED, BookingIssueStatus.OPEN);
        Booking awaitingInProgress = booking(student, tutor, now.minusHours(5), BookingStatus.BOOKED, null);
        Booking completedOpen = booking(student, tutor, now.minusDays(1), BookingStatus.COMPLETED, BookingIssueStatus.OPEN);
        Booking completedResolved = booking(student, tutor, now.minusDays(2), BookingStatus.COMPLETED, BookingIssueStatus.RESOLVED);
        Booking notHeld = booking(student, tutor, now.minusDays(3), BookingStatus.NOT_HELD, BookingIssueStatus.OPEN);
        booking(student, tutor, now.minusDays(4), BookingStatus.CANCELLED, BookingIssueStatus.OPEN);
        booking(student, tutor, now.plusDays(3), BookingStatus.CANCELLED, null);
        pastIds = List.of(awaitingBooked.getId(), awaitingInProgress.getId(), completedOpen.getId(),
                completedResolved.getId(), notHeld.getId());

        Review review = new Review();
        review.setBooking(completedOpen);
        review.setTutor(tutor);
        review.setStudent(student);
        review.setRating(5);
        reviews.saveAndFlush(review);

        TutorProfile otherTutor = new TutorProfile();
        otherTutor.setUser(user(Role.TUTOR));
        otherTutor = tutors.saveAndFlush(otherTutor);
        booking(user(Role.STUDENT), otherTutor, now.minusDays(1), BookingStatus.COMPLETED, BookingIssueStatus.OPEN);
    }

    @ParameterizedTest
    @CsvSource({
            "ALL, ALL, false, 9", "ALL, ALL, true, 5",
            "UPCOMING, ALL, false, 2", "UPCOMING, ALL, true, 1",
            "PAST, ALL, false, 5", "PAST, ALL, true, 3",
            "PAST, COMPLETED, false, 2", "PAST, COMPLETED, true, 1",
            "PAST, NOT_HELD, false, 1", "PAST, NOT_HELD, true, 1",
            "PAST, AWAITING_UPDATE, false, 2", "PAST, AWAITING_UPDATE, true, 1",
            "COMPLETED, ALL, false, 2", "COMPLETED, ALL, true, 1",
            "CANCELLED, ALL, false, 2", "CANCELLED, ALL, true, 1"
    })
    void combinesMainOutcomeAndIssueFilters(String filter, String outcome, boolean openIssues, int expected) throws Exception {
        JsonNode result = read(tutorUser, filter, outcome, openIssues, 0, 100);
        assertThat(result.get("totalElements").asInt()).isEqualTo(expected);
        assertThat(result.get("content").size()).isEqualTo(expected);
        for (JsonNode row : result.get("content")) {
            assertThat(row.get("tutorId").asLong()).isEqualTo(tutor.getId());
            if (openIssues) assertThat(row.get("issueStatus").asText()).isEqualTo("OPEN");
            if (filter.equals("PAST")) assertThat(row.get("status").asText()).isNotEqualTo("CANCELLED");
            if (outcome.equals("AWAITING_UPDATE")) assertThat(row.get("awaitingTutorUpdate").asBoolean()).isTrue();
            if (outcome.equals("COMPLETED") || outcome.equals("NOT_HELD")) {
                assertThat(row.get("status").asText()).isEqualTo(outcome);
            }
        }
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"STUDENT", "TUTOR"})
    void filtersBeforePaginationAndKeepsStablePastOrder(Role role) throws Exception {
        User caller = role == Role.STUDENT ? student : tutorUser;
        List<Long> actual = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            JsonNode result = read(caller, "PAST", "ALL", false, page, 2);
            assertThat(result.get("totalElements").asInt()).isEqualTo(5);
            assertThat(result.get("totalPages").asInt()).isEqualTo(3);
            for (JsonNode row : result.get("content")) actual.add(row.get("id").asLong());
        }
        assertThat(actual).containsExactlyElementsOf(pastIds);
        JsonNode open = read(caller, "PAST", "ALL", true, 0, 1);
        assertThat(open.get("totalElements").asInt()).isEqualTo(3);
        assertThat(open.get("totalPages").asInt()).isEqualTo(3);
        assertThat(open.get("content").get(0).get("id").asLong()).isEqualTo(pastIds.getFirst());
    }

    @Test
    void reviewFlagIsPreservedBySpecificationQuery() throws Exception {
        JsonNode result = read(tutorUser, "PAST", "COMPLETED", false, 0, 10);
        assertThat(result.get("content").get(0).get("reviewed").asBoolean()).isTrue();
        assertThat(result.get("content").get(1).get("reviewed").asBoolean()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"ALL, NOT_HELD", "UPCOMING, COMPLETED", "CANCELLED, AWAITING_UPDATE", "COMPLETED, COMPLETED"})
    void rejectsOutcomeOutsidePast(String filter, String outcome) throws Exception {
        mockMvc.perform(get("/api/bookings").header(AUTHORIZATION, token(tutorUser))
                        .param("filter", filter).param("outcome", outcome))
                .andExpect(status().isBadRequest());
    }

    @Test
    void oldRequestsKeepTheirDefaultBehavior() throws Exception {
        mockMvc.perform(get("/api/bookings").header(AUTHORIZATION, token(student)))
                .andExpect(status().isOk());
        assertThat(read(student, "COMPLETED", "ALL", false, 0, 10).get("totalElements").asInt())
                .isEqualTo(2);
    }

    private JsonNode read(User caller, String filter, String outcome, boolean open, int page, int size) throws Exception {
        String body = mockMvc.perform(get("/api/bookings").header(AUTHORIZATION, token(caller))
                        .param("filter", filter).param("outcome", outcome).param("openIssues", String.valueOf(open))
                        .param("page", String.valueOf(page)).param("size", String.valueOf(size)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(body);
    }

    private Booking booking(User owner, TutorProfile teacher, LocalDateTime start, BookingStatus status, BookingIssueStatus issue) {
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setTutor(teacher);
        slot.setStartTime(start);
        slot.setEndTime(start.plusHours(1));
        slot.setBooked(status != BookingStatus.CANCELLED);
        slot = slots.saveAndFlush(slot);
        Booking booking = Booking.builder().student(owner).tutor(teacher).subject(subject).slot(slot)
                .status(status).build();
        if (status == BookingStatus.NOT_HELD) booking.setNotHeldReason(LessonNotHeldReason.TUTOR_COULD_NOT_ATTEND);
        booking = bookings.saveAndFlush(booking);
        if (issue != null) {
            issues.saveAndFlush(BookingIssue.builder().booking(booking).slot(slot).reportedBy(owner)
                    .status(issue).issueType(BookingIssueType.OTHER).description("Test report").build());
        }
        return booking;
    }

    private User user(Role role) {
        String unique = "booking-filter-" + UUID.randomUUID() + "@example.com";
        return users.saveAndFlush(User.builder().name("Filter").surname("Test").username(unique)
                .email(unique).password("encoded").role(role).build());
    }

    private String token(User user) {
        return "Bearer " + jwt.generateToken(new UsernamePasswordAuthenticationToken(
                new UserPrincipal(user), null, new UserPrincipal(user).getAuthorities()));
    }
}
