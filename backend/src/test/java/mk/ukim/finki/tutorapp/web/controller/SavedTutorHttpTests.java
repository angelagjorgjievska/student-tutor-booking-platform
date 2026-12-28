package mk.ukim.finki.tutorapp.web.controller;

import mk.ukim.finki.tutorapp.TutorappApplication;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import mk.ukim.finki.tutorapp.repository.UserRepository;
import mk.ukim.finki.tutorapp.security.JwtTokenProvider;
import mk.ukim.finki.tutorapp.security.UserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = TutorappApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SavedTutorHttpTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private UserRepository userRepository;
    @Autowired private TutorProfileRepository tutorRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    private final List<Long> userIds = new ArrayList<>();
    private final List<Long> tutorIds = new ArrayList<>();

    // Real request transactions exercise the native INSERT and PostgreSQL uniqueness constraint.
    @BeforeEach
    void prepareTestDatabase() {
        assertThat(jdbcTemplate.queryForObject("select current_database()", String.class))
                .isEqualTo("tutordb_test");
        for (String table : List.of("users", "tutor_profiles", "saved_tutors")) {
            jdbcTemplate.execute("""
                    select setval(pg_get_serial_sequence('%s', 'id'),
                        coalesce((select max(id) from %s), 0) + 1, false)
                    """.formatted(table, table));
        }
    }

    @AfterEach
    void removeOnlyCreatedFixtures() {
        for (Long id : userIds) jdbcTemplate.update("delete from saved_tutors where student_id = ?", id);
        for (Long id : tutorIds) tutorRepository.deleteById(id);
        for (Long id : userIds) userRepository.deleteById(id);
    }

    @Test
    void newStudentHasAnEmptyListAndUnsavedStatus() throws Exception {
        User student = user(Role.STUDENT);
        TutorProfile tutor = tutor();

        perform(student, "LIST", tutor.getId()).andExpect(status().isOk())
                .andExpect(content().json("[]"));
        perform(student, "STATUS", tutor.getId()).andExpect(status().isOk())
                .andExpect(content().string("false"));
    }

    @Test
    void savingPersistsTheLinkAndReturnsExistingTutorCardFields() throws Exception {
        User student = user(Role.STUDENT);
        TutorProfile tutor = tutor();

        perform(student, "SAVE", tutor.getId()).andExpect(status().isNoContent())
                .andExpect(content().string(""));
        assertThat(savedCount(student, tutor)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "select created_at is not null from saved_tutors where student_id = ? and tutor_id = ?",
                Boolean.class, student.getId(), tutor.getId())).isTrue();
        perform(student, "STATUS", tutor.getId()).andExpect(status().isOk())
                .andExpect(content().string("true"));
        perform(student, "LIST", tutor.getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(tutor.getId()))
                .andExpect(jsonPath("$[0].userId").value(tutor.getUser().getId()))
                .andExpect(jsonPath("$[0].name").value("Saved"))
                .andExpect(jsonPath("$[0].headline").value("Saved tutor test profile"))
                .andExpect(jsonPath("$[0].profileImageUrl").value("https://example.com/avatar.jpg"))
                .andExpect(jsonPath("$[0].reviewCount").value(0))
                .andExpect(jsonPath("$[0].subjects").isArray())
                .andExpect(jsonPath("$[0].password").doesNotExist());
    }

    @Test
    void repeatedSaveKeepsOneRecordAndItsOriginalTimestamp() throws Exception {
        User student = user(Role.STUDENT);
        TutorProfile tutor = tutor();
        perform(student, "SAVE", tutor.getId()).andExpect(status().isNoContent());
        var original = jdbcTemplate.queryForMap(
                "select id, created_at from saved_tutors where student_id = ? and tutor_id = ?",
                student.getId(), tutor.getId());

        perform(student, "SAVE", tutor.getId()).andExpect(status().isNoContent());

        assertThat(savedCount(student, tutor)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForMap(
                "select id, created_at from saved_tutors where student_id = ? and tutor_id = ?",
                student.getId(), tutor.getId())).isEqualTo(original);
    }

    @Test
    void listsAndStatusesBelongToTheAuthenticatedStudent() throws Exception {
        User first = user(Role.STUDENT);
        User second = user(Role.STUDENT);
        TutorProfile firstTutor = tutor();
        TutorProfile secondTutor = tutor();
        perform(first, "SAVE", firstTutor.getId()).andExpect(status().isNoContent());
        perform(second, "STATUS", firstTutor.getId()).andExpect(status().isOk())
                .andExpect(content().string("false"));
        perform(second, "LIST", firstTutor.getId()).andExpect(status().isOk())
                .andExpect(content().json("[]"));
        perform(second, "SAVE", secondTutor.getId()).andExpect(status().isNoContent());

        perform(first, "LIST", firstTutor.getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(firstTutor.getId()));
        perform(second, "LIST", secondTutor.getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(secondTutor.getId()));
    }

    @Test
    void removingOneStudentsSavePreservesTheOtherStudentsSave() throws Exception {
        User first = user(Role.STUDENT);
        User second = user(Role.STUDENT);
        TutorProfile tutor = tutor();
        perform(first, "SAVE", tutor.getId()).andExpect(status().isNoContent());
        perform(second, "SAVE", tutor.getId()).andExpect(status().isNoContent());

        perform(first, "REMOVE", tutor.getId()).andExpect(status().isNoContent());

        assertThat(savedCount(first, tutor)).isZero();
        assertThat(savedCount(second, tutor)).isEqualTo(1);
        perform(first, "STATUS", tutor.getId()).andExpect(status().isOk())
                .andExpect(content().string("false"));
        perform(second, "STATUS", tutor.getId()).andExpect(status().isOk())
                .andExpect(content().string("true"));
    }

    @Test
    void removalIsRepeatableAndTutorCanBeSavedAgain() throws Exception {
        User student = user(Role.STUDENT);
        TutorProfile tutor = tutor();
        perform(student, "REMOVE", tutor.getId()).andExpect(status().isNoContent());
        perform(student, "SAVE", tutor.getId()).andExpect(status().isNoContent());
        perform(student, "REMOVE", tutor.getId()).andExpect(status().isNoContent());
        perform(student, "REMOVE", tutor.getId()).andExpect(status().isNoContent());
        assertThat(savedCount(student, tutor)).isZero();
        perform(student, "SAVE", tutor.getId()).andExpect(status().isNoContent());
        assertThat(savedCount(student, tutor)).isEqualTo(1);
    }

    @Test
    void savingMissingTutorReturnsNotFoundWithoutCreatingARecord() throws Exception {
        User student = user(Role.STUDENT);

        perform(student, "SAVE", Long.MAX_VALUE).andExpect(status().isNotFound());

        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from saved_tutors where student_id = ?", Long.class, student.getId()))
                .isZero();
    }

    @Test
    void listShowsMostRecentlySavedTutorFirst() throws Exception {
        User student = user(Role.STUDENT);
        TutorProfile older = tutor();
        TutorProfile newer = tutor();
        perform(student, "SAVE", older.getId()).andExpect(status().isNoContent());
        perform(student, "SAVE", newer.getId()).andExpect(status().isNoContent());
        jdbcTemplate.update("update saved_tutors set created_at = ? where student_id = ? and tutor_id = ?",
                LocalDateTime.now().minusDays(1), student.getId(), older.getId());

        perform(student, "LIST", newer.getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(newer.getId()))
                .andExpect(jsonPath("$[1].id").value(older.getId()));
    }

    @Test
    void concurrentSavesBothSucceedAndCreateExactlyOneRecord() throws Exception {
        User student = user(Role.STUDENT);
        TutorProfile tutor = tutor();
        String token = bearerToken(student);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Integer> save = () -> {
            ready.countDown();
            if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Start timeout");
            return mockMvc.perform(put("/api/saved-tutors/{id}", tutor.getId())
                            .header(AUTHORIZATION, token))
                    .andReturn().getResponse().getStatus();
        };

        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(save);
            var second = executor.submit(save);
            try {
                assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            } finally {
                start.countDown();
            }
            assertThat(first.get(20, TimeUnit.SECONDS)).isEqualTo(204);
            assertThat(second.get(20, TimeUnit.SECONDS)).isEqualTo(204);
        }
        assertThat(savedCount(student, tutor)).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"LIST", "STATUS", "SAVE", "REMOVE"})
    void allEndpointsRequireAuthentication(String operation) throws Exception {
        perform(null, operation, Long.MAX_VALUE).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @CsvSource({"TUTOR,LIST", "TUTOR,STATUS", "TUTOR,SAVE", "TUTOR,REMOVE",
            "ADMIN,LIST", "ADMIN,STATUS", "ADMIN,SAVE", "ADMIN,REMOVE"})
    void tutorAndAdminCannotUseStudentSavedTutors(Role role, String operation) throws Exception {
        perform(user(role), operation, Long.MAX_VALUE).andExpect(status().isForbidden());
    }

    private ResultActions perform(User user, String operation, Long tutorId) throws Exception {
        MockHttpServletRequestBuilder request = switch (operation) {
            case "LIST" -> get("/api/saved-tutors");
            case "STATUS" -> get("/api/saved-tutors/{id}/status", tutorId);
            case "SAVE" -> put("/api/saved-tutors/{id}", tutorId);
            case "REMOVE" -> delete("/api/saved-tutors/{id}", tutorId);
            default -> throw new IllegalArgumentException(operation);
        };
        if (user != null) request.header(AUTHORIZATION, bearerToken(user));
        return mockMvc.perform(request);
    }

    private long savedCount(User student, TutorProfile tutor) {
        return jdbcTemplate.queryForObject(
                "select count(*) from saved_tutors where student_id = ? and tutor_id = ?",
                Long.class, student.getId(), tutor.getId());
    }

    private TutorProfile tutor() {
        TutorProfile tutor = new TutorProfile();
        tutor.setUser(user(Role.TUTOR));
        tutor.setHeadline("Saved tutor test profile");
        tutor.setProfileImageUrl("https://example.com/avatar.jpg");
        tutor.setAverageRating(0.0);
        tutor.setTotalSessions(0);
        tutor = tutorRepository.saveAndFlush(tutor);
        tutorIds.add(tutor.getId());
        return tutor;
    }

    private User user(Role role) {
        String unique = "saved-test-" + UUID.randomUUID() + "@example.com";
        User user = userRepository.saveAndFlush(User.builder().name("Saved").surname("Test")
                .username(unique).email(unique).password("encoded").role(role).build());
        userIds.add(user.getId());
        return user;
    }

    private String bearerToken(User user) {
        UserPrincipal principal = new UserPrincipal(user);
        var authentication = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        return "Bearer " + jwtTokenProvider.generateToken(authentication);
    }
}
