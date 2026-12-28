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

import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = TutorappApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class BookingUpcomingOrderHttpTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private UserRepository userRepository;
    @Autowired private TutorProfileRepository tutorRepository;
    @Autowired private SubjectRepository subjectRepository;
    @Autowired private AvailabilitySlotRepository slotRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    private User student;
    private User tutorUser;
    private TutorProfile tutor;
    private Subject subject;

    @BeforeEach
    void createParticipants() {
        for (String table : List.of(
                "users", "tutor_profiles", "subjects", "availability_slots", "bookings"
        )) {
            jdbcTemplate.execute("""
                    select setval(
                        pg_get_serial_sequence('%s', 'id'),
                        coalesce((select max(id) from %s), 0) + 1,
                        false
                    )
                    """.formatted(table, table));
        }

        student = createUser(Role.STUDENT);
        tutorUser = createUser(Role.TUTOR);

        tutor = new TutorProfile();
        tutor.setUser(tutorUser);
        tutor = tutorRepository.saveAndFlush(tutor);

        subject = new Subject();
        subject.setName("Booking order " + UUID.randomUUID());
        subject = subjectRepository.saveAndFlush(subject);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"STUDENT", "TUTOR"})
    void upcomingBookingsAreOrderedByStartTimeBeforePagination(Role role) throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(1).withNano(0);
        Booking nearest = createBooking(start);
        Booking farthest = createBooking(start.plusDays(2));
        Booking middle = createBooking(start.plusDays(1));

        assertPage(viewer(role), "UPCOMING", 0, nearest.getId(), 3);
        assertPage(viewer(role), "UPCOMING", 1, middle.getId(), 3);
        assertPage(viewer(role), "UPCOMING", 2, farthest.getId(), 3);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"STUDENT", "TUTOR"})
    void upcomingBookingsUseIdToBreakStartTimeTies(Role role) throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(1).withNano(0);
        Booking first = createBooking(start);
        Booking second = createBooking(start);

        assertPage(viewer(role), "UPCOMING", 0, first.getId(), 2);
        assertPage(viewer(role), "UPCOMING", 1, second.getId(), 2);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"STUDENT", "TUTOR"})
    void completedBookingsAreOrderedByEndTimeBeforePagination(Role role) throws Exception {
        LocalDateTime start = LocalDateTime.now().minusDays(4).withNano(0);
        Booking newest = createBooking(start.plusDays(2), BookingStatus.COMPLETED);
        Booking oldest = createBooking(start, BookingStatus.COMPLETED);
        Booking middle = createBooking(start.plusDays(1), BookingStatus.COMPLETED);
        createBooking(start.plusDays(3));

        assertPage(viewer(role), "COMPLETED", 0, newest.getId(), 3);
        assertPage(viewer(role), "COMPLETED", 1, middle.getId(), 3);
        assertPage(viewer(role), "COMPLETED", 2, oldest.getId(), 3);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"STUDENT", "TUTOR"})
    void completedBookingsUseNewestIdToBreakEndTimeTies(Role role) throws Exception {
        LocalDateTime start = LocalDateTime.now().minusDays(1).withNano(0);
        Booking first = createBooking(start, BookingStatus.COMPLETED);
        Booking second = createBooking(start, BookingStatus.COMPLETED);

        assertPage(viewer(role), "COMPLETED", 0, second.getId(), 2);
        assertPage(viewer(role), "COMPLETED", 1, first.getId(), 2);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"STUDENT", "TUTOR"})
    void allBookingsKeepNewestReservationFirst(Role role) throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(1).withNano(0);
        Booking first = createBooking(start);
        Booking second = createBooking(start.plusDays(2));
        Booking third = createBooking(start.plusDays(1));

        assertPage(viewer(role), "ALL", 0, third.getId(), 3);
        assertPage(viewer(role), "ALL", 1, second.getId(), 3);
        assertPage(viewer(role), "ALL", 2, first.getId(), 3);
    }

    private void assertPage(User user, String filter, int page, Long bookingId, int total)
            throws Exception {
        UserPrincipal principal = new UserPrincipal(user);
        var authentication = new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities()
        );
        String token = jwtTokenProvider.generateToken(authentication);

        mockMvc.perform(get("/api/bookings")
                        .header(AUTHORIZATION, "Bearer " + token)
                        .param("filter", filter)
                        .param("page", Integer.toString(page))
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(bookingId))
                .andExpect(jsonPath("$.page").value(page))
                .andExpect(jsonPath("$.totalElements").value(total))
                .andExpect(jsonPath("$.totalPages").value(total));
    }

    private User viewer(Role role) {
        return role == Role.STUDENT ? student : tutorUser;
    }

    private Booking createBooking(LocalDateTime start) {
        return createBooking(start, BookingStatus.BOOKED);
    }

    private Booking createBooking(LocalDateTime start, BookingStatus status) {
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setTutor(tutor);
        slot.setStartTime(start);
        slot.setEndTime(start.plusHours(1));
        slot.setBooked(true);
        slot = slotRepository.saveAndFlush(slot);

        return bookingRepository.saveAndFlush(Booking.builder()
                .student(student)
                .tutor(tutor)
                .subject(subject)
                .slot(slot)
                .status(status)
                .topic("Booking order test")
                .build());
    }

    private User createUser(Role role) {
        String email = "booking-order-" + UUID.randomUUID() + "@example.com";
        return userRepository.saveAndFlush(User.builder()
                .name("Booking")
                .surname("Order test")
                .username(email)
                .email(email)
                .password("encoded")
                .role(role)
                .build());
    }
}
