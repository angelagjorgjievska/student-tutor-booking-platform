package mk.ukim.finki.tutorapp.web.controller;

import mk.ukim.finki.tutorapp.TutorappApplication;
import mk.ukim.finki.tutorapp.model.AvailabilitySlot;
import mk.ukim.finki.tutorapp.model.Booking;
import mk.ukim.finki.tutorapp.model.LessonMaterial;
import mk.ukim.finki.tutorapp.model.Subject;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.LessonMaterialType;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.repository.AvailabilitySlotRepository;
import mk.ukim.finki.tutorapp.repository.BookingRepository;
import mk.ukim.finki.tutorapp.repository.LessonMaterialRepository;
import mk.ukim.finki.tutorapp.repository.SubjectRepository;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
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
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = TutorappApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StudentMaterialsHttpTests {

    private static final LocalDateTime OLDER = LocalDateTime.of(2026, 10, 1, 14, 0);
    private static final LocalDateTime NEWER = OLDER.plusDays(2);

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private UserRepository userRepository;
    @Autowired private TutorProfileRepository tutorRepository;
    @Autowired private SubjectRepository subjectRepository;
    @Autowired private AvailabilitySlotRepository slotRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private LessonMaterialRepository materialRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    private final List<Long> userIds = new ArrayList<>();
    private final List<Long> tutorIds = new ArrayList<>();
    private final List<Long> subjectIds = new ArrayList<>();
    private final List<Long> slotIds = new ArrayList<>();
    private final List<Long> bookingIds = new ArrayList<>();

    @BeforeEach
    void prepareOnlyTestDatabase() {
        assertThat(jdbcTemplate.queryForObject("select current_database()", String.class))
                .isEqualTo("tutordb_test");
        for (String table : List.of("users", "tutor_profiles", "subjects", "availability_slots",
                "bookings", "lesson_materials")) {
            jdbcTemplate.execute("""
                    select setval(pg_get_serial_sequence('%s', 'id'),
                        coalesce((select max(id) from %s), 0) + 1, false)
                    """.formatted(table, table));
        }
    }

    @AfterEach
    void removeOnlyCreatedFixtures() {
        for (Long id : bookingIds) jdbcTemplate.update("delete from lesson_materials where booking_id = ?", id);
        for (Long id : bookingIds) bookingRepository.deleteById(id);
        for (Long id : slotIds) slotRepository.deleteById(id);
        for (Long id : subjectIds) subjectRepository.deleteById(id);
        for (Long id : tutorIds) tutorRepository.deleteById(id);
        for (Long id : userIds) userRepository.deleteById(id);
    }

    @Test
    void anonymousRequestRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/student/materials"))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"TUTOR", "ADMIN"})
    void nonStudentRolesCannotAccessStudentMaterials(Role role) throws Exception {
        mockMvc.perform(get("/api/student/materials")
                        .header(AUTHORIZATION, token(user(role))))
                .andExpect(status().isForbidden());
    }

    @Test
    void studentWithoutMaterialsGetsEmptyListEvenWhenOtherStudentsHaveMaterials() throws Exception {
        User student = user(Role.STUDENT);
        Booking otherBooking = booking(user(Role.STUDENT), tutor(), subject(), OLDER);
        material(otherBooking, LessonMaterialType.TEXT, "Private note", "Other student's note", NEWER);

        mockMvc.perform(get("/api/student/materials").header(AUTHORIZATION, token(student)))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void groupsMaterialsAndReturnsMetadataWithLessonsOrderedBySessionTime() throws Exception {
        User student = user(Role.STUDENT);
        TutorProfile tutor = tutor();
        Subject subject = subject();
        Booking newer = booking(student, tutor, subject, NEWER);
        Booking older = booking(student, tutor, subject, OLDER);
        booking(student, tutor, subject, OLDER.minusDays(1)); // No materials: no empty card.

        material(newer, LessonMaterialType.TEXT, "Review notes", "Worked examples", OLDER);
        material(newer, LessonMaterialType.LINK, "Practice link", "https://example.com/practice", OLDER.plusHours(1));
        LessonMaterial file = material(newer, LessonMaterialType.FILE, "Worksheet", null, OLDER.plusHours(2));
        // An older lesson gets a more recently added material, but stays below the newer lesson.
        material(older, LessonMaterialType.TEXT, "Older lesson note", "Older session", NEWER.plusDays(1));

        mockMvc.perform(get("/api/student/materials").header(AUTHORIZATION, token(student)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].bookingId").value(newer.getId()))
                .andExpect(jsonPath("$[0].subjectId").value(subject.getId()))
                .andExpect(jsonPath("$[0].subjectName").value(subject.getName()))
                .andExpect(jsonPath("$[0].tutorId").value(tutor.getId()))
                .andExpect(jsonPath("$[0].tutorName").value("Materials Tutor"))
                .andExpect(jsonPath("$[0].startTime").value("2026-10-03T14:00:00"))
                .andExpect(jsonPath("$[0].endTime").value("2026-10-03T15:00:00"))
                .andExpect(jsonPath("$[0].materials.length()").value(3))
                .andExpect(jsonPath("$[0].materials[0].id").value(file.getId()))
                .andExpect(jsonPath("$[0].materials[0].bookingId").value(newer.getId()))
                .andExpect(jsonPath("$[0].materials[0].studentId").value(student.getId()))
                .andExpect(jsonPath("$[0].materials[0].type").value("FILE"))
                .andExpect(jsonPath("$[0].materials[0].originalFileName").value("worksheet.pdf"))
                .andExpect(jsonPath("$[0].materials[0].fileUrl")
                        .value("/api/lesson-materials/" + file.getId() + "/file"))
                .andExpect(jsonPath("$[0].materials[0].storedFileName").doesNotExist())
                .andExpect(jsonPath("$[0].materials[1].type").value("LINK"))
                .andExpect(jsonPath("$[0].materials[1].content").value("https://example.com/practice"))
                .andExpect(jsonPath("$[0].materials[2].type").value("TEXT"))
                .andExpect(jsonPath("$[0].materials[2].content").value("Worked examples"))
                .andExpect(jsonPath("$[1].bookingId").value(older.getId()))
                .andExpect(jsonPath("$[1].materials.length()").value(1));
    }

    @Test
    void anotherStudentsTutorSubjectAndMaterialsAreExcludedEvenWithStudentIdQueryParameter() throws Exception {
        User student = user(Role.STUDENT);
        User otherStudent = user(Role.STUDENT);
        Booking own = booking(student, tutor(), subject(), OLDER);
        Booking other = booking(otherStudent, tutor(), subject(), NEWER);
        material(own, LessonMaterialType.TEXT, "My material", "My content", OLDER);
        material(other, LessonMaterialType.TEXT, "Private material", "Private content", NEWER);

        mockMvc.perform(get("/api/student/materials")
                        .param("studentId", otherStudent.getId().toString())
                        .header(AUTHORIZATION, token(student)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].bookingId").value(own.getId()))
                .andExpect(jsonPath("$[0].tutorId").value(own.getTutor().getId()))
                .andExpect(jsonPath("$[0].subjectId").value(own.getSubject().getId()))
                .andExpect(jsonPath("$[0].materials.length()").value(1))
                .andExpect(jsonPath("$[0].materials[0].title").value("My material"));
    }

    @Test
    void repeatedSessionsWithSameTutorAndSubjectRemainSeparateCards() throws Exception {
        User student = user(Role.STUDENT);
        TutorProfile tutor = tutor();
        Subject subject = subject();
        Booking first = booking(student, tutor, subject, OLDER);
        Booking second = booking(student, tutor, subject, NEWER);
        material(first, LessonMaterialType.TEXT, "First lesson", "First note", OLDER);
        material(second, LessonMaterialType.TEXT, "Second lesson", "Second note", NEWER);

        mockMvc.perform(get("/api/student/materials").header(AUTHORIZATION, token(student)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].bookingId").value(second.getId()))
                .andExpect(jsonPath("$[0].materials.length()").value(1))
                .andExpect(jsonPath("$[0].materials[0].title").value("Second lesson"))
                .andExpect(jsonPath("$[1].bookingId").value(first.getId()))
                .andExpect(jsonPath("$[1].materials.length()").value(1))
                .andExpect(jsonPath("$[1].materials[0].title").value("First lesson"));
    }

    private User user(Role role) {
        String unique = "student-materials-" + UUID.randomUUID();
        User user = userRepository.save(User.builder().name("Materials")
                .surname(role == Role.TUTOR ? "Tutor" : "Student")
                .username(unique).email(unique + "@example.com")
                .password("encoded-test-password").role(role).build());
        userIds.add(user.getId());
        return user;
    }

    private TutorProfile tutor() {
        TutorProfile tutor = new TutorProfile();
        tutor.setUser(user(Role.TUTOR));
        tutor.setBio("Student materials test tutor");
        tutor = tutorRepository.save(tutor);
        tutorIds.add(tutor.getId());
        return tutor;
    }

    private Subject subject() {
        Subject subject = new Subject();
        subject.setName("Materials subject " + UUID.randomUUID());
        subject = subjectRepository.save(subject);
        subjectIds.add(subject.getId());
        return subject;
    }

    private Booking booking(User student, TutorProfile tutor, Subject subject, LocalDateTime start) {
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setTutor(tutor);
        slot.setStartTime(start);
        slot.setEndTime(start.plusHours(1));
        slot.setBooked(true);
        slot = slotRepository.save(slot);
        slotIds.add(slot.getId());
        Booking booking = bookingRepository.save(Booking.builder().student(student).tutor(tutor)
                .slot(slot).subject(subject).topic("Materials test topic")
                .status(BookingStatus.COMPLETED).build());
        bookingIds.add(booking.getId());
        return booking;
    }

    private LessonMaterial material(Booking booking, LessonMaterialType type, String title,
                                    String content, LocalDateTime createdAt) {
        LessonMaterial material = new LessonMaterial();
        material.setBooking(booking);
        material.setStudent(booking.getStudent());
        material.setTutor(booking.getTutor());
        material.setType(type);
        material.setTitle(title);
        material.setContent(content);
        if (type == LessonMaterialType.FILE) material.setOriginalFileName("worksheet.pdf");
        material = materialRepository.save(material);
        jdbcTemplate.update("update lesson_materials set created_at = ?, file_url = ? where id = ?",
                createdAt, type == LessonMaterialType.FILE
                        ? "/api/lesson-materials/" + material.getId() + "/file" : null, material.getId());
        return material;
    }

    private String token(User user) {
        UserPrincipal principal = new UserPrincipal(user);
        var authentication = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        return "Bearer " + jwtTokenProvider.generateToken(authentication);
    }
}
