package mk.ukim.finki.tutorapp.web.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import mk.ukim.finki.tutorapp.TutorappApplication;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.SubjectRequest;
import mk.ukim.finki.tutorapp.model.dto.SubjectReviewRequest;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.repository.UserRepository;
import mk.ukim.finki.tutorapp.security.JwtTokenProvider;
import mk.ukim.finki.tutorapp.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = TutorappApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SubjectHttpTests {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void syncDatabaseSequences() {
        syncUserRoleConstraint();
        syncSequence("users", "id");
        syncSequence("subjects", "id");
    }

    @Test
    void tutorCanProposeSubjectWithReason() throws Exception {
        User tutor = userRepository.save(user("subject-tutor", Role.TUTOR));
        SubjectRequest request = subjectRequest("Algorithms " + UUID.randomUUID(), "Needed for CS students.");

        mockMvc.perform(post("/api/subjects/propose")
                        .header(AUTHORIZATION, bearerToken(tutor))
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value(request.getName()))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.proposedByUserId").value(tutor.getId()))
                .andExpect(jsonPath("$.proposedByEmail").value(tutor.getEmail()))
                .andExpect(jsonPath("$.proposalReason").value("Needed for CS students."));
    }

    @Test
    void adminCanSeePendingSubjectAndApproveIt() throws Exception {
        User tutor = userRepository.save(user("subject-tutor", Role.TUTOR));
        User admin = userRepository.save(user("subject-admin", Role.ADMIN));
        SubjectRequest request = subjectRequest("Data Structures " + UUID.randomUUID(), "Missing from university subjects.");

        String proposeResponse = mockMvc.perform(post("/api/subjects/propose")
                        .header(AUTHORIZATION, bearerToken(tutor))
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        Long subjectId = objectMapper.readTree(proposeResponse).get("id").asLong();

        mockMvc.perform(get("/api/subjects/pending")
                        .header(AUTHORIZATION, bearerToken(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == %d)].status".formatted(subjectId), hasItem("PENDING")))
                .andExpect(jsonPath("$[?(@.id == %d)].proposalReason".formatted(subjectId), hasItem("Missing from university subjects.")));

        SubjectReviewRequest reviewRequest = reviewRequest("Approved for tutors.");

        mockMvc.perform(put("/api/subjects/{id}/approve", subjectId)
                        .header(AUTHORIZATION, bearerToken(admin))
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reviewRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.reviewedByUserId").value(admin.getId()))
                .andExpect(jsonPath("$.reviewedByEmail").value(admin.getEmail()))
                .andExpect(jsonPath("$.adminMessage").value("Approved for tutors."));

        mockMvc.perform(get("/api/subjects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == %d)].name".formatted(subjectId), hasItem(request.getName())));
    }

    @Test
    void adminCanRejectSubjectWithReason() throws Exception {
        User tutor = userRepository.save(user("subject-tutor", Role.TUTOR));
        User admin = userRepository.save(user("subject-admin", Role.ADMIN));
        SubjectRequest request = subjectRequest("Duplicate Subject " + UUID.randomUUID(), "Please add this.");

        String proposeResponse = mockMvc.perform(post("/api/subjects/propose")
                        .header(AUTHORIZATION, bearerToken(tutor))
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        Long subjectId = objectMapper.readTree(proposeResponse).get("id").asLong();

        mockMvc.perform(put("/api/subjects/{id}/reject", subjectId)
                        .header(AUTHORIZATION, bearerToken(admin))
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reviewRequest("Already exists under another name."))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.reviewedByUserId").value(admin.getId()))
                .andExpect(jsonPath("$.adminMessage").value("Already exists under another name."));
    }

    @Test
    void studentCannotProposeSubject() throws Exception {
        User student = userRepository.save(user("subject-student", Role.STUDENT));
        SubjectRequest request = subjectRequest("Unauthorized Subject " + UUID.randomUUID(), "Student should not propose.");

        mockMvc.perform(post("/api/subjects/propose")
                        .header(AUTHORIZATION, bearerToken(student))
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void tutorCannotApproveSubject() throws Exception {
        User tutor = userRepository.save(user("subject-tutor", Role.TUTOR));
        SubjectRequest request = subjectRequest("Tutor Approval Test " + UUID.randomUUID(), "Should remain pending.");

        String proposeResponse = mockMvc.perform(post("/api/subjects/propose")
                        .header(AUTHORIZATION, bearerToken(tutor))
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        Long subjectId = objectMapper.readTree(proposeResponse).get("id").asLong();

        mockMvc.perform(put("/api/subjects/{id}/approve", subjectId)
                        .header(AUTHORIZATION, bearerToken(tutor))
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reviewRequest("Tutor cannot approve."))))
                .andExpect(status().isForbidden());
    }

    private SubjectRequest subjectRequest(String name, String proposalReason) {
        SubjectRequest request = new SubjectRequest();
        request.setName(name);
        request.setProposalReason(proposalReason);
        return request;
    }

    private SubjectReviewRequest reviewRequest(String adminMessage) {
        SubjectReviewRequest request = new SubjectReviewRequest();
        request.setAdminMessage(adminMessage);
        return request;
    }

    private String bearerToken(User user) {
        UserPrincipal principal = new UserPrincipal(user);
        var authentication = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        return "Bearer " + jwtTokenProvider.generateToken(authentication);
    }

    private User user(String prefix, Role role) {
        String unique = prefix + "-" + UUID.randomUUID();
        return User.builder()
                .name("HTTP")
                .surname("Test")
                .username(unique + "@example.com")
                .email(unique + "@example.com")
                .password("encoded")
                .role(role)
                .build();
    }

    private void syncSequence(String tableName, String columnName) {
        jdbcTemplate.execute("""
                select setval(
                    pg_get_serial_sequence('%s', '%s'),
                    coalesce((select max(%s) from %s), 0) + 1,
                    false
                )
                """.formatted(tableName, columnName, columnName, tableName));
    }

    private void syncUserRoleConstraint() {
        jdbcTemplate.execute("alter table users drop constraint if exists users_role_check");
        jdbcTemplate.execute("""
                alter table users
                add constraint users_role_check
                check (role in ('STUDENT', 'TUTOR', 'ADMIN'))
                """);
    }
}
