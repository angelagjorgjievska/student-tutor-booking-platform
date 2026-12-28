package mk.ukim.finki.tutorapp.web.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import mk.ukim.finki.tutorapp.TutorappApplication;
import mk.ukim.finki.tutorapp.model.Subject;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.model.enumerations.SubjectStatus;
import mk.ukim.finki.tutorapp.repository.SubjectRepository;
import mk.ukim.finki.tutorapp.repository.UserRepository;
import mk.ukim.finki.tutorapp.security.JwtTokenProvider;
import mk.ukim.finki.tutorapp.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.CsvSource;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = TutorappApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SubjectRequestHistoryHttpTests {

    private static final String HISTORY_URL = "/api/subjects/my-requests";

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private UserRepository userRepository;
    @Autowired private SubjectRepository subjectRepository;
    @Autowired private JwtTokenProvider jwtTokenProvider;

    private final ObjectMapper mapper = new ObjectMapper();

    @BeforeEach
    void verifyTestDatabaseAndSyncSequences() {
        assertThat(jdbcTemplate.queryForObject("select current_database()", String.class))
                .isEqualTo("tutordb_test");
        for (String table : List.of("users", "subjects")) {
            jdbcTemplate.execute("""
                    select setval(pg_get_serial_sequence('%s', 'id'),
                        coalesce((select max(id) from %s), 0) + 1, false)
                    """.formatted(table, table));
        }
    }

    @Test
    void tutorWithoutProposalsGetsAnEmptyList() throws Exception {
        User tutor = user(Role.TUTOR);
        mockMvc.perform(get(HISTORY_URL).header(AUTHORIZATION, bearer(tutor)))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void tutorSeesOwnRequestsInDescendingIdOrderIncludingReviewedStatuses() throws Exception {
        User tutor = user(Role.TUTOR);
        User admin = user(Role.ADMIN);
        Subject pending = subject(tutor, SubjectStatus.PENDING);
        Subject approved = subject(tutor, SubjectStatus.APPROVED);
        Subject rejected = subject(tutor, SubjectStatus.REJECTED);
        rejected.setReviewedBy(admin);
        rejected.setReviewedAt(LocalDateTime.of(2026, 10, 29, 12, 0));
        rejected.setAdminMessage("Please use the existing subject.");
        subjectRepository.saveAndFlush(rejected);
        subject(user(Role.TUTOR), SubjectStatus.PENDING);
        subject(null, SubjectStatus.APPROVED);

        mockMvc.perform(get(HISTORY_URL).header(AUTHORIZATION, bearer(tutor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(rejected.getId()))
                .andExpect(jsonPath("$[0].name").value(rejected.getName()))
                .andExpect(jsonPath("$[0].status").value("REJECTED"))
                .andExpect(jsonPath("$[0].proposalReason").value("Useful for tutoring."))
                .andExpect(jsonPath("$[0].adminMessage").value("Please use the existing subject."))
                .andExpect(jsonPath("$[0].reviewedByUserId").value(admin.getId()))
                .andExpect(jsonPath("$[0].reviewedAt").isNotEmpty())
                .andExpect(jsonPath("$[0].proposedByUserId").value(tutor.getId()))
                .andExpect(jsonPath("$[1].id").value(approved.getId()))
                .andExpect(jsonPath("$[1].status").value("APPROVED"))
                .andExpect(jsonPath("$[2].id").value(pending.getId()))
                .andExpect(jsonPath("$[2].status").value("PENDING"));
    }

    @Test
    void requestQueryCannotSelectAnotherTutorsHistory() throws Exception {
        User first = user(Role.TUTOR);
        User second = user(Role.TUTOR);
        subject(first, SubjectStatus.PENDING);
        Subject secondRequest = subject(second, SubjectStatus.PENDING);

        mockMvc.perform(get(HISTORY_URL)
                        .param("userId", first.getId().toString())
                        .header(AUTHORIZATION, bearer(second)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(secondRequest.getId()))
                .andExpect(jsonPath("$[0].proposedByUserId").value(second.getId()));
    }

    @Test
    void newlySubmittedRequestAndLaterApprovalAppearOnSubsequentReads() throws Exception {
        User tutor = user(Role.TUTOR);
        User admin = user(Role.ADMIN);
        String name = "Request history " + UUID.randomUUID();
        String proposal = mockMvc.perform(post("/api/subjects/propose")
                        .header(AUTHORIZATION, bearer(tutor)).contentType(APPLICATION_JSON)
                        .content(mapper.writeValueAsString(java.util.Map.of("name", name))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = mapper.readTree(proposal).get("id").asLong();

        mockMvc.perform(get(HISTORY_URL).header(AUTHORIZATION, bearer(tutor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].status").value("PENDING"));

        mockMvc.perform(put("/api/subjects/{id}/approve", id)
                        .header(AUTHORIZATION, bearer(admin)).contentType(APPLICATION_JSON)
                        .content("{\"adminMessage\":\"Approved for tutors.\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get(HISTORY_URL).header(AUTHORIZATION, bearer(tutor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].status").value("APPROVED"))
                .andExpect(jsonPath("$[0].adminMessage").value("Approved for tutors."));
    }

    @Test
    void guestsCannotReadRequestHistory() throws Exception {
        mockMvc.perform(get(HISTORY_URL)).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"STUDENT", "ADMIN"})
    void otherRolesCannotReadTutorRequestHistory(Role role) throws Exception {
        mockMvc.perform(get(HISTORY_URL).header(AUTHORIZATION, bearer(user(role))))
                .andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @CsvSource({"approve,APPROVED", "reject,REJECTED"})
    void adminDecisionRemovesRequestFromPendingAndIsVisibleToProposer(
            String action, SubjectStatus expectedStatus) throws Exception {
        User tutor = user(Role.TUTOR);
        User admin = user(Role.ADMIN);
        Subject request = subject(tutor, SubjectStatus.PENDING);

        mockMvc.perform(put("/api/subjects/{id}/{action}", request.getId(), action)
                        .header(AUTHORIZATION, bearer(admin)).contentType(APPLICATION_JSON)
                        .content("{\"adminMessage\":\"  Reviewed explanation.  \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(expectedStatus.name()))
                .andExpect(jsonPath("$.reviewedByUserId").value(admin.getId()))
                .andExpect(jsonPath("$.reviewedAt").isNotEmpty())
                .andExpect(jsonPath("$.adminMessage").value("Reviewed explanation."));

        mockMvc.perform(get("/api/subjects/pending").header(AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == %d)]".formatted(request.getId())).isEmpty());

        mockMvc.perform(get(HISTORY_URL).header(AUTHORIZATION, bearer(tutor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value(expectedStatus.name()))
                .andExpect(jsonPath("$[0].adminMessage").value("Reviewed explanation."));

        var publicSubjects = mockMvc.perform(get("/api/subjects"))
                .andExpect(status().isOk());
        if (expectedStatus == SubjectStatus.APPROVED) {
            publicSubjects.andExpect(jsonPath("$[?(@.id == %d)]".formatted(request.getId())).isNotEmpty());
        } else {
            publicSubjects.andExpect(jsonPath("$[?(@.id == %d)]".formatted(request.getId())).isEmpty());
        }
    }

    @ParameterizedTest
    @CsvSource({"APPROVED,approve", "APPROVED,reject", "REJECTED,approve", "REJECTED,reject"})
    void processedRequestsCannotBeReviewedAgain(SubjectStatus originalStatus, String action) throws Exception {
        User originalAdmin = user(Role.ADMIN);
        User anotherAdmin = user(Role.ADMIN);
        Subject request = subject(user(Role.TUTOR), originalStatus);
        LocalDateTime originalTime = LocalDateTime.of(2026, 10, 20, 12, 0);
        request.setReviewedBy(originalAdmin);
        request.setReviewedAt(originalTime);
        request.setAdminMessage("Original decision.");
        subjectRepository.saveAndFlush(request);

        mockMvc.perform(put("/api/subjects/{id}/{action}", request.getId(), action)
                        .header(AUTHORIZATION, bearer(anotherAdmin)).contentType(APPLICATION_JSON)
                        .content("{\"adminMessage\":\"Overwritten decision.\"}"))
                .andExpect(status().isConflict());

        Subject saved = subjectRepository.findById(request.getId()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(originalStatus);
        assertThat(saved.getReviewedBy().getId()).isEqualTo(originalAdmin.getId());
        assertThat(saved.getReviewedAt()).isEqualTo(originalTime);
        assertThat(saved.getAdminMessage()).isEqualTo("Original decision.");
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"STUDENT", "TUTOR"})
    void nonAdminsCannotReadPendingListOrMakeDecisions(Role role) throws Exception {
        User caller = user(role);
        Subject request = subject(user(Role.TUTOR), SubjectStatus.PENDING);
        mockMvc.perform(get("/api/subjects/pending").header(AUTHORIZATION, bearer(caller)))
                .andExpect(status().isForbidden());
        for (String action : List.of("approve", "reject")) {
            mockMvc.perform(put("/api/subjects/{id}/{action}", request.getId(), action)
                            .header(AUTHORIZATION, bearer(caller)).contentType(APPLICATION_JSON)
                            .content("{\"adminMessage\":\"Unauthorized decision.\"}"))
                    .andExpect(status().isForbidden());
        }
        assertThat(subjectRepository.findById(request.getId()).orElseThrow().getStatus())
                .isEqualTo(SubjectStatus.PENDING);
    }

    private Subject subject(User proposer, SubjectStatus status) {
        Subject subject = new Subject();
        subject.setName("History test " + UUID.randomUUID());
        subject.setStatus(status);
        subject.setProposedBy(proposer);
        subject.setProposalReason("Useful for tutoring.");
        return subjectRepository.saveAndFlush(subject);
    }

    private User user(Role role) {
        String email = "subject-history-" + UUID.randomUUID() + "@example.com";
        return userRepository.saveAndFlush(User.builder().name("History").surname("Test")
                .username(email).email(email).password("encoded").role(role).build());
    }

    private String bearer(User user) {
        UserPrincipal principal = new UserPrincipal(user);
        var authentication = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        return "Bearer " + jwtTokenProvider.generateToken(authentication);
    }
}
