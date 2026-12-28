package mk.ukim.finki.tutorapp.web.controller;

import jakarta.persistence.EntityManager;
import mk.ukim.finki.tutorapp.TutorappApplication;
import mk.ukim.finki.tutorapp.model.AvailabilitySlot;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.repository.AvailabilitySlotRepository;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import mk.ukim.finki.tutorapp.repository.UserRepository;
import mk.ukim.finki.tutorapp.repository.TutorGoogleConnectionRepository;
import mk.ukim.finki.tutorapp.security.JwtTokenProvider;
import mk.ukim.finki.tutorapp.security.UserPrincipal;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = TutorappApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AvailabilitySlotWithdrawalHttpTests {
    @Autowired private TutorGoogleConnectionRepository googleConnectionRepository;

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private EntityManager entityManager;
    @Autowired private UserRepository userRepository;
    @Autowired private TutorProfileRepository tutorRepository;
    @Autowired private AvailabilitySlotRepository slotRepository;
    @Autowired private JwtTokenProvider jwtTokenProvider;

    private User owner;
    private TutorProfile tutor;
    private AvailabilitySlot slot;

    @BeforeEach
    void createFixturesOnlyInTestDatabase() {
        assertThat(jdbcTemplate.queryForObject("select current_database()", String.class))
                .isEqualTo("tutordb_test");
        for (String table : List.of("users", "tutor_profiles", "availability_slots")) {
            jdbcTemplate.execute("""
                    select setval(pg_get_serial_sequence('%s', 'id'),
                        coalesce((select max(id) from %s), 0) + 1, false)
                    """.formatted(table, table));
        }
        owner = user(Role.TUTOR);
        tutor = new TutorProfile();
        tutor.setUser(owner);
        tutor = tutorRepository.saveAndFlush(tutor);
        googleConnectionRepository.saveConnection(owner.getId(), "test-only-placeholder", "tutor@example.com");
        slot = slot(LocalDateTime.now().plusDays(2).withNano(0));
    }

    @Test
    void ownerWithdrawsSlotWithoutDeletingItAndPublicCalendarsKeepOtherSlots() throws Exception {
        AvailabilitySlot other = slot(slot.getStartTime().plusHours(2));

        withdraw(owner).andExpect(status().isNoContent()).andExpect(content().string(""));

        AvailabilitySlot saved = savedSlot();
        assertThat(saved.isWithdrawn()).isTrue();
        assertThat(saved.isBooked()).isFalse();
        assertThat(saved.getStartTime()).isEqualTo(slot.getStartTime());
        assertThat(saved.getHeldBy()).isNull();
        assertThat(saved.getHeldUntil()).isNull();

        mockMvc.perform(get("/api/slots/tutor/{id}", tutor.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(other.getId()));
        mockMvc.perform(get("/api/slots/tutor/{id}/calendar", tutor.getId())
                        .param("from", slot.getStartTime().toLocalDate().toString())
                        .param("to", slot.getStartTime().toLocalDate().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(other.getId()));
    }

    @Test
    void anotherTutorCannotWithdrawTheSlot() throws Exception {
        withdraw(user(Role.TUTOR)).andExpect(status().isForbidden());
        assertThat(savedSlot().isWithdrawn()).isFalse();
    }

    @Test
    void ownershipIsStillCheckedWhenTheSlotWasAlreadyWithdrawn() throws Exception {
        slot.setWithdrawn(true);
        slotRepository.saveAndFlush(slot);
        withdraw(user(Role.TUTOR)).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"STUDENT", "ADMIN"})
    void nonTutorRolesCannotWithdrawSlots(Role role) throws Exception {
        withdraw(user(role)).andExpect(status().isForbidden());
        assertThat(savedSlot().isWithdrawn()).isFalse();
    }

    @Test
    void guestCannotWithdrawSlots() throws Exception {
        mockMvc.perform(delete("/api/slots/{id}", slot.getId()))
                .andExpect(status().isUnauthorized());
        assertThat(savedSlot().isWithdrawn()).isFalse();
    }

    @Test
    void unknownSlotReturnsNotFound() throws Exception {
        mockMvc.perform(delete("/api/slots/{id}", Long.MAX_VALUE)
                        .header(AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNotFound());
    }

    @Test
    void bookedSlotCannotBeWithdrawn() throws Exception {
        slot.setBooked(true);
        slotRepository.saveAndFlush(slot);
        withdraw(owner).andExpect(status().isConflict());
        AvailabilitySlot saved = savedSlot();
        assertThat(saved.isWithdrawn()).isFalse();
        assertThat(saved.isBooked()).isTrue();
    }

    @Test
    void startedSlotCannotBeWithdrawn() throws Exception {
        slot.setStartTime(LocalDateTime.now().minusMinutes(5));
        slot.setEndTime(slot.getStartTime().plusHours(1));
        slotRepository.saveAndFlush(slot);
        withdraw(owner).andExpect(status().isBadRequest());
        assertThat(savedSlot().isWithdrawn()).isFalse();
    }

    @Test
    void activeStudentHoldPreventsWithdrawalAndIsPreserved() throws Exception {
        User student = user(Role.STUDENT);
        LocalDateTime heldUntil = LocalDateTime.now().plusMinutes(4).withNano(0);
        slot.setHeldBy(student);
        slot.setHeldUntil(heldUntil);
        slotRepository.saveAndFlush(slot);

        withdraw(owner).andExpect(status().isConflict());

        AvailabilitySlot saved = savedSlot();
        assertThat(saved.isWithdrawn()).isFalse();
        assertThat(saved.getHeldBy().getId()).isEqualTo(student.getId());
        assertThat(saved.getHeldUntil()).isEqualTo(heldUntil);
    }

    @Test
    void expiredHoldAllowsWithdrawalAndItsFieldsAreCleared() throws Exception {
        slot.setHeldBy(user(Role.STUDENT));
        slot.setHeldUntil(LocalDateTime.now().minusMinutes(1));
        slotRepository.saveAndFlush(slot);

        withdraw(owner).andExpect(status().isNoContent());

        AvailabilitySlot saved = savedSlot();
        assertThat(saved.isWithdrawn()).isTrue();
        assertThat(saved.getHeldBy()).isNull();
        assertThat(saved.getHeldUntil()).isNull();
    }

    @Test
    void ownerCanRepeatWithdrawalSafely() throws Exception {
        withdraw(owner).andExpect(status().isNoContent());
        withdraw(owner).andExpect(status().isNoContent());
        assertThat(savedSlot().isWithdrawn()).isTrue();
    }

    @Test
    void studentCannotHoldWithdrawnSlotUsingAnOldCalendar() throws Exception {
        withdraw(owner).andExpect(status().isNoContent());
        mockMvc.perform(post("/api/slots/{id}/hold", slot.getId())
                        .header(AUTHORIZATION, bearer(user(Role.STUDENT))))
                .andExpect(status().isConflict());
        assertThat(savedSlot().getHeldBy()).isNull();
    }

    @Test
    void withdrawnSlotDoesNotBlockCreatingTheSameTimeAgain() throws Exception {
        withdraw(owner).andExpect(status().isNoContent());

        mockMvc.perform(post("/api/slots").header(AUTHORIZATION, bearer(owner))
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"start":"%s","end":"%s"}
                                """.formatted(slot.getStartTime(), slot.getEndTime())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.booked").value(false));
        assertThat(savedSlot().isWithdrawn()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"availabilityDate", "availabilityDates"})
    void withdrawingLastSlotRemovesTutorFromAvailabilitySearchIncludingCounts(String filter) throws Exception {
        Long subjectId = jdbcTemplate.queryForObject(
                "insert into subjects (name, status) values (?, 'APPROVED') returning id",
                Long.class, "Withdrawal subject " + UUID.randomUUID());
        jdbcTemplate.update(
                "insert into tutor_subjects (tutor_profile_id, subject_id, price) values (?, ?, ?)",
                tutor.getId(), subjectId, 20);
        String date = slot.getStartTime().toLocalDate().toString();
        mockMvc.perform(get("/api/tutors").param("search", owner.getEmail())
                        .param(filter, date))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.totalElements").value(1));

        withdraw(owner).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tutors").param("search", owner.getEmail())
                        .param(filter, date))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    private org.springframework.test.web.servlet.ResultActions withdraw(User user) throws Exception {
        return mockMvc.perform(delete("/api/slots/{id}", slot.getId())
                .header(AUTHORIZATION, bearer(user)));
    }

    private AvailabilitySlot savedSlot() {
        entityManager.flush();
        entityManager.clear();
        return slotRepository.findById(slot.getId()).orElseThrow();
    }

    private AvailabilitySlot slot(LocalDateTime start) {
        AvailabilitySlot result = new AvailabilitySlot();
        result.setTutor(tutor);
        result.setStartTime(start);
        result.setEndTime(start.plusHours(1));
        return slotRepository.saveAndFlush(result);
    }

    private User user(Role role) {
        String email = "withdrawal-" + UUID.randomUUID() + "@example.com";
        return userRepository.saveAndFlush(User.builder().name("Withdrawal").surname("Test")
                .username(email).email(email).password("encoded").role(role).build());
    }

    private String bearer(User user) {
        UserPrincipal principal = new UserPrincipal(user);
        var authentication = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        return "Bearer " + jwtTokenProvider.generateToken(authentication);
    }
}
