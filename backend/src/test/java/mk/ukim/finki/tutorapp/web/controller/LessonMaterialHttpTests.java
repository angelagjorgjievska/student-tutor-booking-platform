package mk.ukim.finki.tutorapp.web.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import mk.ukim.finki.tutorapp.TutorappApplication;
import mk.ukim.finki.tutorapp.model.AvailabilitySlot;
import mk.ukim.finki.tutorapp.model.Booking;
import mk.ukim.finki.tutorapp.model.Subject;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.LessonMaterialRequest;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.LessonMaterialType;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockMultipartFile;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = TutorappApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "app.upload.materials-dir=target/test-uploads/materials")
class LessonMaterialHttpTests {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TutorProfileRepository tutorProfileRepository;

    @Autowired
    private SubjectRepository subjectRepository;

    @Autowired
    private AvailabilitySlotRepository slotRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void syncDatabaseSequences() {
        syncSequence("users", "id");
        syncSequence("tutor_profiles", "id");
        syncSequence("subjects", "id");
        syncSequence("availability_slots", "id");
        syncSequence("bookings", "id");
        syncSequence("lesson_materials", "id");
    }

    @Test
    void lessonMaterialsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/bookings/999999/materials"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tutorCanCreateAndStudentCanReadLessonMaterialForCompletedBooking() throws Exception {
        TestBooking testBooking = createCompletedBooking();
        LessonMaterialRequest request = materialRequest(LessonMaterialType.TEXT, "Homework", "Solve exercises 1-5", null);

        mockMvc.perform(post("/api/bookings/{bookingId}/materials", testBooking.booking().getId())
                        .header(AUTHORIZATION, bearerToken(testBooking.tutorUser()))
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookingId").value(testBooking.booking().getId()))
                .andExpect(jsonPath("$.tutorId").value(testBooking.tutor().getId()))
                .andExpect(jsonPath("$.studentId").value(testBooking.student().getId()))
                .andExpect(jsonPath("$.type").value("TEXT"))
                .andExpect(jsonPath("$.title").value("Homework"))
                .andExpect(jsonPath("$.content").value("Solve exercises 1-5"));

        mockMvc.perform(get("/api/bookings/{bookingId}/materials", testBooking.booking().getId())
                        .header(AUTHORIZATION, bearerToken(testBooking.student())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].bookingId").value(testBooking.booking().getId()))
                .andExpect(jsonPath("$[0].title").value("Homework"));
    }

    @Test
    void studentCannotCreateLessonMaterial() throws Exception {
        TestBooking testBooking = createCompletedBooking();
        LessonMaterialRequest request = materialRequest(LessonMaterialType.TEXT, "Homework", "Solve exercises 1-5", null);

        mockMvc.perform(post("/api/bookings/{bookingId}/materials", testBooking.booking().getId())
                        .header(AUTHORIZATION, bearerToken(testBooking.student()))
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void otherStudentCannotReadLessonMaterials() throws Exception {
        TestBooking testBooking = createCompletedBooking();
        User otherStudent = userRepository.save(user("other-student", Role.STUDENT));

        mockMvc.perform(get("/api/bookings/{bookingId}/materials", testBooking.booking().getId())
                        .header(AUTHORIZATION, bearerToken(otherStudent)))
                .andExpect(status().isForbidden());
    }

    @Test
    void textLessonMaterialRequiresContent() throws Exception {
        TestBooking testBooking = createCompletedBooking();
        LessonMaterialRequest request = materialRequest(LessonMaterialType.TEXT, "Homework", " ", null);

        mockMvc.perform(post("/api/bookings/{bookingId}/materials", testBooking.booking().getId())
                        .header(AUTHORIZATION, bearerToken(testBooking.tutorUser()))
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Text material requires content"));
    }

    @Test
    void tutorCanDeleteOwnLessonMaterial() throws Exception {
        TestBooking testBooking = createCompletedBooking();
        LessonMaterialRequest request = materialRequest(LessonMaterialType.LINK, "Slides", "https://example.com/slides", null);

        String response = mockMvc.perform(post("/api/bookings/{bookingId}/materials", testBooking.booking().getId())
                        .header(AUTHORIZATION, bearerToken(testBooking.tutorUser()))
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        Long materialId = objectMapper.readTree(response).get("id").asLong();

        mockMvc.perform(delete("/api/lesson-materials/{id}", materialId)
                        .header(AUTHORIZATION, bearerToken(testBooking.tutorUser())))
                .andExpect(status().isNoContent());
    }

    @Test
    void tutorCanUploadFileMaterialAndStudentCanDownloadIt() throws Exception {
        TestBooking testBooking = createCompletedBooking();
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "worksheet.pdf",
                "application/pdf",
                "PDF test content".getBytes()
        );

        String response = mockMvc.perform(multipart("/api/bookings/{bookingId}/materials/file", testBooking.booking().getId())
                        .file(file)
                        .param("title", "Worksheet")
                        .header(AUTHORIZATION, bearerToken(testBooking.tutorUser())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("FILE"))
                .andExpect(jsonPath("$.title").value("Worksheet"))
                .andExpect(jsonPath("$.originalFileName").value("worksheet.pdf"))
                .andExpect(jsonPath("$.fileUrl").exists())
                .andReturn()
                .getResponse()
                .getContentAsString();

        Long materialId = objectMapper.readTree(response).get("id").asLong();

        mockMvc.perform(get("/api/lesson-materials/{id}/file", materialId)
                        .header(AUTHORIZATION, bearerToken(testBooking.student())))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "inline; filename=\"worksheet.pdf\""))
                .andExpect(content().bytes("PDF test content".getBytes()));
    }

    @Test
    void uploadRejectsUnsupportedFileType() throws Exception {
        TestBooking testBooking = createCompletedBooking();
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "notes.exe",
                "application/octet-stream",
                "bad".getBytes()
        );

        mockMvc.perform(multipart("/api/bookings/{bookingId}/materials/file", testBooking.booking().getId())
                        .file(file)
                        .param("title", "Unsafe file")
                        .header(AUTHORIZATION, bearerToken(testBooking.tutorUser())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Only PDF, DOC, and DOCX files are allowed"));
    }

    private TestBooking createCompletedBooking() {
        User tutorUser = userRepository.save(user("tutor", Role.TUTOR));
        User student = userRepository.save(user("student", Role.STUDENT));

        TutorProfile tutor = new TutorProfile();
        tutor.setUser(tutorUser);
        tutor.setBio("Math tutor");
        tutor = tutorProfileRepository.save(tutor);

        Subject subject = new Subject();
        subject.setName("HTTP Test Subject " + UUID.randomUUID());
        subject = subjectRepository.save(subject);

        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setTutor(tutor);
        slot.setStartTime(LocalDateTime.now().minusDays(1).withNano(0));
        slot.setEndTime(LocalDateTime.now().minusDays(1).plusHours(1).withNano(0));
        slot.setBooked(true);
        slot = slotRepository.save(slot);

        Booking booking = Booking.builder()
                .student(student)
                .tutor(tutor)
                .slot(slot)
                .subject(subject)
                .topic("HTTP test topic")
                .status(BookingStatus.COMPLETED)
                .meetLink("https://meet.example/test")
                .build();
        booking = bookingRepository.save(booking);

        return new TestBooking(tutorUser, student, tutor, booking);
    }

    private LessonMaterialRequest materialRequest(LessonMaterialType type, String title, String content, String fileUrl) {
        LessonMaterialRequest request = new LessonMaterialRequest();
        request.setType(type);
        request.setTitle(title);
        request.setContent(content);
        request.setFileUrl(fileUrl);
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

    private record TestBooking(User tutorUser, User student, TutorProfile tutor, Booking booking) {
    }
}
