package mk.ukim.finki.tutorapp.web.controller;

import mk.ukim.finki.tutorapp.TutorappApplication;
import mk.ukim.finki.tutorapp.model.Subject;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.TutorSubject;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.model.enumerations.SubjectStatus;
import mk.ukim.finki.tutorapp.repository.SubjectRepository;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import mk.ukim.finki.tutorapp.repository.TutorSubjectRepository;
import mk.ukim.finki.tutorapp.repository.UserRepository;
import mk.ukim.finki.tutorapp.security.JwtTokenProvider;
import mk.ukim.finki.tutorapp.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = TutorappApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class TutorSubjectPriceHttpTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private UserRepository userRepository;
    @Autowired private TutorProfileRepository tutorRepository;
    @Autowired private SubjectRepository subjectRepository;
    @Autowired private TutorSubjectRepository tutorSubjectRepository;
    @Autowired private JwtTokenProvider jwtTokenProvider;

    @BeforeEach
    void verifyTestDatabaseAndSyncSequences() {
        assertThat(jdbcTemplate.queryForObject("select current_database()", String.class))
                .isEqualTo("tutordb_test");
        for (String table : List.of("users", "tutor_profiles", "subjects", "tutor_subjects")) {
            jdbcTemplate.execute("""
                    select setval(pg_get_serial_sequence('%s', 'id'),
                        coalesce((select max(id) from %s), 0) + 1, false)
                    """.formatted(table, table));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.01", "25.50", "99999999.99"})
    void tutorUpdatesOwnPriceWithoutChangingAnotherTutorsPrice(String price) throws Exception {
        TutorProfile owner = tutor();
        TutorProfile other = tutor();
        Subject subject = subject();
        TutorSubject ownSubject = assign(owner, subject, "20.00");
        TutorSubject otherSubject = assign(other, subject, "30.00");

        mockMvc.perform(put("/api/tutors/me/subjects/{id}/price", subject.getId())
                        .header(AUTHORIZATION, bearer(owner.getUser()))
                        .contentType(APPLICATION_JSON)
                        .content("{\"price\":" + price + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ownSubject.getId()))
                .andExpect(jsonPath("$.subjectId").value(subject.getId()))
                .andExpect(jsonPath("$.subjectName").value(subject.getName()))
                .andExpect(jsonPath("$.price").value(new BigDecimal(price).doubleValue()));

        tutorSubjectRepository.flush();
        assertThat(storedPrice(ownSubject)).isEqualByComparingTo(price);
        assertThat(storedPrice(otherSubject)).isEqualByComparingTo("30.00");

        mockMvc.perform(get("/api/tutors/me/subjects")
                        .header(AUTHORIZATION, bearer(owner.getUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].price").value(new BigDecimal(price).doubleValue()));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}", "{\"price\":null}", "{\"price\":0}", "{\"price\":-1}",
            "{\"price\":0.001}", "{\"price\":25.123}",
            "{\"price\":100000000}", "{\"price\":\"abc\"}"
    })
    void invalidPriceIsRejectedAndOriginalPriceIsPreserved(String body) throws Exception {
        TutorProfile owner = tutor();
        Subject subject = subject();
        TutorSubject ownSubject = assign(owner, subject, "20.00");

        mockMvc.perform(put("/api/tutors/me/subjects/{id}/price", subject.getId())
                        .header(AUTHORIZATION, bearer(owner.getUser()))
                        .contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());

        tutorSubjectRepository.flush();
        assertThat(storedPrice(ownSubject)).isEqualByComparingTo("20.00");
    }

    @Test
    void tutorCannotUpdateSubjectAssignedOnlyToAnotherTutor() throws Exception {
        TutorProfile owner = tutor();
        TutorProfile other = tutor();
        Subject subject = subject();
        TutorSubject otherSubject = assign(other, subject, "30.00");

        mockMvc.perform(put("/api/tutors/me/subjects/{id}/price", subject.getId())
                        .header(AUTHORIZATION, bearer(owner.getUser()))
                        .contentType(APPLICATION_JSON).content("{\"price\":25}"))
                .andExpect(status().isNotFound());

        assertThat(storedPrice(otherSubject)).isEqualByComparingTo("30.00");
    }

    @Test
    void tutorWithoutProfileGetsNotFound() throws Exception {
        User tutorUser = user(Role.TUTOR);
        Subject subject = subject();

        mockMvc.perform(put("/api/tutors/me/subjects/{id}/price", subject.getId())
                        .header(AUTHORIZATION, bearer(tutorUser))
                        .contentType(APPLICATION_JSON).content("{\"price\":25}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void unauthenticatedRequestIsRejected() throws Exception {
        mockMvc.perform(put("/api/tutors/me/subjects/1/price")
                        .contentType(APPLICATION_JSON).content("{\"price\":25}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void studentCannotUpdateTutorPrice() throws Exception {
        TutorProfile owner = tutor();
        Subject subject = subject();
        TutorSubject ownSubject = assign(owner, subject, "20.00");
        User student = user(Role.STUDENT);

        mockMvc.perform(put("/api/tutors/me/subjects/{id}/price", subject.getId())
                        .header(AUTHORIZATION, bearer(student))
                        .contentType(APPLICATION_JSON).content("{\"price\":25}"))
                .andExpect(status().isForbidden());

        assertThat(storedPrice(ownSubject)).isEqualByComparingTo("20.00");
    }

    private User user(Role role) {
        String email = "price-" + UUID.randomUUID() + "@example.com";
        return userRepository.saveAndFlush(User.builder()
                .name("Price").surname("Test").username(email).email(email)
                .password("encoded").role(role).build());
    }

    private TutorProfile tutor() {
        TutorProfile profile = new TutorProfile();
        profile.setUser(user(Role.TUTOR));
        profile.setAverageRating(0.0);
        profile.setTotalSessions(0);
        return tutorRepository.saveAndFlush(profile);
    }

    private Subject subject() {
        Subject subject = new Subject();
        subject.setName("Price test " + UUID.randomUUID());
        subject.setStatus(SubjectStatus.APPROVED);
        return subjectRepository.saveAndFlush(subject);
    }

    private TutorSubject assign(TutorProfile tutor, Subject subject, String price) {
        TutorSubject assignment = new TutorSubject();
        assignment.setTutorProfile(tutor);
        assignment.setSubject(subject);
        assignment.setPrice(new BigDecimal(price));
        return tutorSubjectRepository.saveAndFlush(assignment);
    }

    private BigDecimal storedPrice(TutorSubject assignment) {
        return jdbcTemplate.queryForObject("select price from tutor_subjects where id = ?",
                BigDecimal.class, assignment.getId());
    }

    private String bearer(User user) {
        UserPrincipal principal = new UserPrincipal(user);
        var authentication = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        return "Bearer " + jwtTokenProvider.generateToken(authentication);
    }
}
