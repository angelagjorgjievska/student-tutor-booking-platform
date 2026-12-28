package mk.ukim.finki.tutorapp.web.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import mk.ukim.finki.tutorapp.TutorappApplication;
import mk.ukim.finki.tutorapp.model.AvailabilitySlot;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.repository.AvailabilitySlotRepository;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import mk.ukim.finki.tutorapp.repository.TutorGoogleConnectionRepository;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = TutorappApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AvailabilitySlotHoldHttpTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private AvailabilitySlotRepository slotRepository;

    @Autowired
    private TutorProfileRepository tutorRepository;

    @Autowired
    private UserRepository userRepository;

    @MockitoBean
    private TutorGoogleConnectionRepository googleConnectionRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final List<User> createdUsers = new ArrayList<>();
    private User student;
    private User otherStudent;
    private TutorProfile tutor;
    private AvailabilitySlot slot;

    @BeforeEach
    void createSlotAndParticipants() {
        syncSequence("users");
        syncSequence("tutor_profiles");
        syncSequence("availability_slots");

        User tutorUser = createUser(Role.TUTOR);
        student = createUser(Role.STUDENT);
        otherStudent = createUser(Role.STUDENT);

        tutor = new TutorProfile();
        tutor.setUser(tutorUser);
        tutor = tutorRepository.saveAndFlush(tutor);
        when(googleConnectionRepository.hasConnectedAccount(tutorUser.getId())).thenReturn(true);

        LocalDateTime start = LocalDateTime.now().plusDays(2).withNano(0);
        slot = new AvailabilitySlot();
        slot.setTutor(tutor);
        slot.setStartTime(start);
        slot.setEndTime(start.plusHours(1));
        slot = slotRepository.saveAndFlush(slot);
    }

    @AfterEach
    void removeTestFixtures() {
        if (slot != null && slot.getId() != null) {
            slotRepository.deleteById(slot.getId());
        }
        if (tutor != null && tutor.getId() != null) {
            tutorRepository.deleteById(tutor.getId());
        }
        userRepository.deleteAllById(createdUsers.stream().map(User::getId).toList());
    }

    @Test
    void authenticatedStudentGetsHoldExpiryAndOwnsTheHold() throws Exception {
        LocalDateTime before = LocalDateTime.now();

        String response = mockMvc.perform(post("/api/slots/{slotId}/hold", slot.getId())
                        .header(AUTHORIZATION, bearerToken(student)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slotId").value(slot.getId()))
                .andExpect(jsonPath("$.heldUntil").isString())
                .andReturn().getResponse().getContentAsString();

        LocalDateTime after = LocalDateTime.now();
        LocalDateTime heldUntil = responseExpiry(response);
        AvailabilitySlot saved = savedSlot();

        assertThat(heldUntil).isBetween(before.plusMinutes(5), after.plusMinutes(5));
        assertThat(saved.getHeldBy().getId()).isEqualTo(student.getId());
        assertThat(saved.getHeldUntil()).isCloseTo(heldUntil, within(1, ChronoUnit.MICROS));
        assertThat(saved.isBooked()).isFalse();
    }

    @Test
    void repeatedRequestByOwnerKeepsOriginalExpiry() throws Exception {
        LocalDateTime originalExpiry = LocalDateTime.now().plusMinutes(2).withNano(0);
        slot.setHeldBy(student);
        slot.setHeldUntil(originalExpiry);
        slotRepository.saveAndFlush(slot);

        String response = mockMvc.perform(post("/api/slots/{slotId}/hold", slot.getId())
                        .header(AUTHORIZATION, bearerToken(student)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(responseExpiry(response)).isEqualTo(originalExpiry);
        AvailabilitySlot saved = savedSlot();
        assertThat(saved.getHeldUntil()).isEqualTo(originalExpiry);
        assertThat(saved.getHeldBy().getId()).isEqualTo(student.getId());
        assertThat(saved.isBooked()).isFalse();
    }

    @Test
    void anotherStudentGetsConflictWithoutChangingTheHold() throws Exception {
        LocalDateTime originalExpiry = LocalDateTime.now().plusMinutes(2).withNano(0);
        slot.setHeldBy(student);
        slot.setHeldUntil(originalExpiry);
        slotRepository.saveAndFlush(slot);

        mockMvc.perform(post("/api/slots/{slotId}/hold", slot.getId())
                        .header(AUTHORIZATION, bearerToken(otherStudent)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Slot is temporarily held by another student"));

        AvailabilitySlot saved = savedSlot();
        assertThat(saved.getHeldBy().getId()).isEqualTo(student.getId());
        assertThat(saved.getHeldUntil()).isEqualTo(originalExpiry);
        assertThat(saved.isBooked()).isFalse();
    }

    @Test
    void holdRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/slots/{slotId}/hold", slot.getId()))
                .andExpect(status().isUnauthorized());

        assertSlotHasNoHold();
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"TUTOR", "ADMIN"})
    void nonStudentAccountsCannotHoldSlots(Role role) throws Exception {
        User nonStudent = role == Role.TUTOR ? tutor.getUser() : createUser(role);

        mockMvc.perform(post("/api/slots/{slotId}/hold", slot.getId())
                        .header(AUTHORIZATION, bearerToken(nonStudent)))
                .andExpect(status().isForbidden());

        assertSlotHasNoHold();
    }

    @Test
    void bookedSlotReturnsConflict() throws Exception {
        slot.setBooked(true);
        slotRepository.saveAndFlush(slot);

        mockMvc.perform(post("/api/slots/{slotId}/hold", slot.getId())
                        .header(AUTHORIZATION, bearerToken(student)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Slot already booked"));

        assertSlotHasNoHold();
        assertThat(savedSlot().isBooked()).isTrue();
    }

    @Test
    void startedSlotReturnsBadRequest() throws Exception {
        slot.setStartTime(LocalDateTime.now().minusMinutes(1).withNano(0));
        slot.setEndTime(slot.getStartTime().plusHours(1));
        slotRepository.saveAndFlush(slot);

        mockMvc.perform(post("/api/slots/{slotId}/hold", slot.getId())
                        .header(AUTHORIZATION, bearerToken(student)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Cannot hold a slot that has already started"));

        assertSlotHasNoHold();
    }

    @Test
    void missingSlotReturnsNotFound() throws Exception {
        mockMvc.perform(post("/api/slots/{slotId}/hold", Long.MAX_VALUE)
                        .header(AUTHORIZATION, bearerToken(student)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Slot not found"));

        assertSlotHasNoHold();
    }

    @Test
    void ownerCanReleaseRepeatedlyAndAnotherStudentCanImmediatelyHoldSlot() throws Exception {
        mockMvc.perform(post("/api/slots/{slotId}/hold", slot.getId())
                        .header(AUTHORIZATION, bearerToken(student)))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/slots/{slotId}/hold", slot.getId())
                        .header(AUTHORIZATION, bearerToken(student)))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        assertSlotHasNoHold();
        assertThat(savedSlot().isBooked()).isFalse();

        mockMvc.perform(delete("/api/slots/{slotId}/hold", slot.getId())
                        .header(AUTHORIZATION, bearerToken(student)))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/slots/{slotId}/hold", slot.getId())
                        .header(AUTHORIZATION, bearerToken(otherStudent)))
                .andExpect(status().isOk());

        assertThat(savedSlot().getHeldBy().getId()).isEqualTo(otherStudent.getId());
        assertThat(savedSlot().isBooked()).isFalse();
    }

    @Test
    void staleReleaseDoesNotRemoveHoldAcquiredByAnotherStudent() throws Exception {
        mockMvc.perform(post("/api/slots/{slotId}/hold", slot.getId())
                        .header(AUTHORIZATION, bearerToken(student)))
                .andExpect(status().isOk());

        AvailabilitySlot expired = savedSlot();
        expired.setHeldUntil(LocalDateTime.now().minusSeconds(1).withNano(0));
        slotRepository.saveAndFlush(expired);

        mockMvc.perform(post("/api/slots/{slotId}/hold", slot.getId())
                        .header(AUTHORIZATION, bearerToken(otherStudent)))
                .andExpect(status().isOk());
        LocalDateTime newExpiry = savedSlot().getHeldUntil();

        mockMvc.perform(delete("/api/slots/{slotId}/hold", slot.getId())
                        .header(AUTHORIZATION, bearerToken(student)))
                .andExpect(status().isNoContent());

        AvailabilitySlot saved = savedSlot();
        assertThat(saved.getHeldBy().getId()).isEqualTo(otherStudent.getId());
        assertThat(saved.getHeldUntil()).isEqualTo(newExpiry);
        assertThat(saved.isBooked()).isFalse();
    }

    @Test
    void releaseRequiresAuthenticationAndPreservesExistingHold() throws Exception {
        LocalDateTime expiry = LocalDateTime.now().plusMinutes(2).withNano(0);
        slot.setHeldBy(student);
        slot.setHeldUntil(expiry);
        slotRepository.saveAndFlush(slot);

        mockMvc.perform(delete("/api/slots/{slotId}/hold", slot.getId()))
                .andExpect(status().isUnauthorized());

        assertThat(savedSlot().getHeldBy().getId()).isEqualTo(student.getId());
        assertThat(savedSlot().getHeldUntil()).isEqualTo(expiry);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"TUTOR", "ADMIN"})
    void nonStudentCannotReleaseExistingHold(Role role) throws Exception {
        LocalDateTime expiry = LocalDateTime.now().plusMinutes(2).withNano(0);
        slot.setHeldBy(student);
        slot.setHeldUntil(expiry);
        slotRepository.saveAndFlush(slot);
        User requester = role == Role.TUTOR ? tutor.getUser() : createUser(role);

        mockMvc.perform(delete("/api/slots/{slotId}/hold", slot.getId())
                        .header(AUTHORIZATION, bearerToken(requester)))
                .andExpect(status().isForbidden());

        assertThat(savedSlot().getHeldBy().getId()).isEqualTo(student.getId());
        assertThat(savedSlot().getHeldUntil()).isEqualTo(expiry);
    }

    @Test
    void releaseOfMissingSlotReturnsNotFound() throws Exception {
        mockMvc.perform(delete("/api/slots/{slotId}/hold", Long.MAX_VALUE)
                        .header(AUTHORIZATION, bearerToken(student)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Slot not found"));

        assertSlotHasNoHold();
    }

    private LocalDateTime responseExpiry(String response) throws Exception {
        return LocalDateTime.parse(objectMapper.readTree(response).get("heldUntil").asText());
    }

    private AvailabilitySlot savedSlot() {
        return slotRepository.findById(slot.getId()).orElseThrow();
    }

    private void assertSlotHasNoHold() {
        AvailabilitySlot saved = savedSlot();
        assertThat(saved.getHeldBy()).isNull();
        assertThat(saved.getHeldUntil()).isNull();
    }

    private User createUser(Role role) {
        String key = "hold-http-" + UUID.randomUUID();
        User user = userRepository.saveAndFlush(User.builder()
                .username(key)
                .email(key + "@example.com")
                .password("encoded-test-password")
                .role(role)
                .build());
        createdUsers.add(user);
        return user;
    }

    private String bearerToken(User user) {
        UserPrincipal principal = new UserPrincipal(user);
        var authentication = new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities());
        return "Bearer " + jwtTokenProvider.generateToken(authentication);
    }

    private void syncSequence(String table) {
        jdbcTemplate.execute("select setval(pg_get_serial_sequence('" + table + "', 'id'), "
                + "coalesce((select max(id) from " + table + "), 1), "
                + "exists(select 1 from " + table + "))");
    }
}
