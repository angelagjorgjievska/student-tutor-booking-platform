package mk.ukim.finki.tutorapp.web.controller;

import jakarta.persistence.EntityManager;
import mk.ukim.finki.tutorapp.TutorappApplication;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.repository.UserRepository;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = TutorappApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AccountSettingsHttpTests {
    private static final String CURRENT_PASSWORD = "CurrentPassword123";
    private static final String NEW_PASSWORD = " NewPassword456 ";

    @Autowired private MockMvc mvc;
    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder encoder;
    @Autowired private JwtTokenProvider jwt;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager em;

    @BeforeEach
    void prepareTestDatabaseSequence() {
        jdbc.execute("""
                select setval(pg_get_serial_sequence('users', 'id'),
                    coalesce((select max(id) from users), 0) + 1, false)
                """);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"STUDENT", "TUTOR"})
    void readsOwnAccountWithoutExposingPassword(Role role) throws Exception {
        User caller = user(role);
        mvc.perform(get("/api/users/me").header(AUTHORIZATION, token(caller)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(caller.getId()))
                .andExpect(jsonPath("$.email").value(caller.getEmail()))
                .andExpect(jsonPath("$.role").value(role.name()))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"STUDENT", "TUTOR"})
    void updatesOwnNameAndPreservesOtherAccountsAndProtectedFields(Role role) throws Exception {
        User caller = user(role);
        User other = user(Role.STUDENT);
        String callerEmail = caller.getEmail();
        String callerHash = caller.getPassword();

        mvc.perform(put("/api/users/me").header(AUTHORIZATION, token(caller))
                        .contentType(APPLICATION_JSON).content("""
                                {"name":"  Angela  ","surname":"  Test  ",
                                 "id":%d,"role":"ADMIN","email":"changed@example.com"}
                                """.formatted(other.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(caller.getId()))
                .andExpect(jsonPath("$.name").value("Angela"))
                .andExpect(jsonPath("$.surname").value("Test"))
                .andExpect(jsonPath("$.role").value(role.name()))
                .andExpect(jsonPath("$.email").value(callerEmail))
                .andExpect(jsonPath("$.password").doesNotExist());

        em.flush();
        em.clear();
        User saved = users.findById(caller.getId()).orElseThrow();
        assertThat(saved.getName()).isEqualTo("Angela");
        assertThat(saved.getUsername()).isEqualTo(callerEmail);
        assertThat(saved.getPassword()).isEqualTo(callerHash);
        assertThat(users.findById(other.getId()).orElseThrow().getName()).isEqualTo("Original");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void rejectsBlankNamesWithoutSaving(String name) throws Exception {
        User caller = user(Role.STUDENT);
        mvc.perform(put("/api/users/me").header(AUTHORIZATION, token(caller))
                        .contentType(APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"surname\":\"Test\"}"))
                .andExpect(status().isBadRequest());
        assertThat(users.findById(caller.getId()).orElseThrow().getName()).isEqualTo("Original");
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"STUDENT", "TUTOR"})
    void changesPasswordAndAuthenticatesOnlyWithExactNewPassword(Role role) throws Exception {
        User caller = user(role);
        User other = user(Role.STUDENT);
        String oldHash = caller.getPassword();
        String otherHash = other.getPassword();

        mvc.perform(put("/api/users/me/password").header(AUTHORIZATION, token(caller))
                        .contentType(APPLICATION_JSON)
                        .content(passwordBody(CURRENT_PASSWORD, NEW_PASSWORD, NEW_PASSWORD)))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        em.flush();
        em.clear();
        String savedHash = users.findById(caller.getId()).orElseThrow().getPassword();
        assertThat(savedHash).isNotEqualTo(oldHash).isNotEqualTo(NEW_PASSWORD);
        assertThat(encoder.matches(NEW_PASSWORD, savedHash)).isTrue();
        assertThat(encoder.matches(NEW_PASSWORD.trim(), savedHash)).isFalse();
        assertThat(users.findById(other.getId()).orElseThrow().getPassword()).isEqualTo(otherHash);

        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                        .content(loginBody(caller.getEmail(), CURRENT_PASSWORD)))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                        .content(loginBody(caller.getEmail(), NEW_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.password").doesNotExist());
    }

    @Test
    void rejectsIncorrectCurrentPasswordWithoutChangingHash() throws Exception {
        assertRejectedPassword("WrongPassword123", NEW_PASSWORD, NEW_PASSWORD);
    }

    @Test
    void rejectsMismatchedConfirmationWithoutChangingHash() throws Exception {
        assertRejectedPassword(CURRENT_PASSWORD, NEW_PASSWORD, "DifferentPassword789");
    }

    @Test
    void rejectsUnchangedPassword() throws Exception {
        assertRejectedPassword(CURRENT_PASSWORD, CURRENT_PASSWORD, CURRENT_PASSWORD);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "short", "   "})
    void rejectsInvalidNewPasswordAtRequestValidation(String password) throws Exception {
        assertRejectedPassword(CURRENT_PASSWORD, password, password);
    }

    @Test
    void rejectsMoreThan64Characters() throws Exception {
        String password = "a".repeat(65);
        assertRejectedPassword(CURRENT_PASSWORD, password, password);
    }

    @Test
    void rejectsMultibytePasswordExceedingBcryptByteLimit() throws Exception {
        String password = "ж".repeat(40);
        assertRejectedPassword(CURRENT_PASSWORD, password, password);
    }

    @Test
    void requiresAuthenticationForAllSettingsEndpoints() throws Exception {
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/users/me").contentType(APPLICATION_JSON)
                        .content("{\"name\":\"Ana\",\"surname\":\"Test\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/users/me/password").contentType(APPLICATION_JSON)
                        .content(passwordBody(CURRENT_PASSWORD, NEW_PASSWORD, NEW_PASSWORD)))
                .andExpect(status().isUnauthorized());
    }

    private void assertRejectedPassword(String current, String next, String repeated) throws Exception {
        User caller = user(Role.STUDENT);
        String originalHash = caller.getPassword();
        mvc.perform(put("/api/users/me/password").header(AUTHORIZATION, token(caller))
                        .contentType(APPLICATION_JSON).content(passwordBody(current, next, repeated)))
                .andExpect(status().isBadRequest());
        em.flush();
        em.clear();
        assertThat(users.findById(caller.getId()).orElseThrow().getPassword()).isEqualTo(originalHash);
    }

    private User user(Role role) {
        String email = "settings-" + UUID.randomUUID() + "@example.com";
        return users.saveAndFlush(User.builder().name("Original").surname("Student")
                .username(email).email(email).role(role).password(encoder.encode(CURRENT_PASSWORD)).build());
    }

    private String token(User user) {
        UserPrincipal principal = new UserPrincipal(user);
        return "Bearer " + jwt.generateToken(new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities()));
    }

    private String passwordBody(String current, String next, String repeated) {
        return """
                {"currentPassword":"%s","newPassword":"%s","repeatPassword":"%s"}
                """.formatted(current, next, repeated);
    }

    private String loginBody(String email, String password) {
        return """
                {"email":"%s","password":"%s"}
                """.formatted(email, password);
    }
}
