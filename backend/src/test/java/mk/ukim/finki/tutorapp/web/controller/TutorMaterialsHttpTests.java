package mk.ukim.finki.tutorapp.web.controller;

import mk.ukim.finki.tutorapp.TutorappApplication;
import mk.ukim.finki.tutorapp.model.*;
import mk.ukim.finki.tutorapp.model.enumerations.*;
import mk.ukim.finki.tutorapp.repository.*;
import mk.ukim.finki.tutorapp.security.JwtTokenProvider;
import mk.ukim.finki.tutorapp.security.UserPrincipal;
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
class TutorMaterialsHttpTests {
    @Autowired private MockMvc mvc;
    @Autowired private JwtTokenProvider jwt;
    @Autowired private UserRepository users;
    @Autowired private TutorProfileRepository tutors;
    @Autowired private SubjectRepository subjects;
    @Autowired private AvailabilitySlotRepository slots;
    @Autowired private BookingRepository bookings;
    @Autowired private LessonMaterialRepository materials;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void syncSequences() {
        for (String table : List.of("users", "tutor_profiles", "subjects", "availability_slots", "bookings", "lesson_materials")) {
            jdbc.execute("""
                    select setval(pg_get_serial_sequence('%s', 'id'),
                        coalesce((select max(id) from %s), 0) + 1, false)
                    """.formatted(table, table));
        }
    }

    @Test
    void groupsOwnMaterialsByLessonAndIncludesStudentAndSubjectInformation() throws Exception {
        TutorProfile owner = tutor();
        User firstStudent = user(Role.STUDENT, "Ana");
        User secondStudent = user(Role.STUDENT, "Petar");
        Booking older = booking(owner, firstStudent, -3);
        Booking newer = booking(owner, secondStudent, -1);
        LessonMaterial note = material(older, LessonMaterialType.TEXT);
        LessonMaterial file = material(older, LessonMaterialType.FILE);
        LessonMaterial link = material(newer, LessonMaterialType.LINK);
        TutorProfile otherTutor = tutor();
        material(booking(otherTutor, firstStudent, 1), LessonMaterialType.TEXT);

        mvc.perform(get("/api/tutor/materials").header(AUTHORIZATION, token(owner.getUser()))
                        .param("tutorId", otherTutor.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].bookingId").value(newer.getId()))
                .andExpect(jsonPath("$[0].studentId").value(secondStudent.getId()))
                .andExpect(jsonPath("$[0].studentName").value("Petar Test"))
                .andExpect(jsonPath("$[0].subjectId").value(newer.getSubject().getId()))
                .andExpect(jsonPath("$[0].subjectName").value(newer.getSubject().getName()))
                .andExpect(jsonPath("$[0].startTime").exists())
                .andExpect(jsonPath("$[0].endTime").exists())
                .andExpect(jsonPath("$[0].materials.length()").value(1))
                .andExpect(jsonPath("$[0].materials[0].id").value(link.getId()))
                .andExpect(jsonPath("$[0].materials[0].content").value("https://example.com/practice"))
                .andExpect(jsonPath("$[1].bookingId").value(older.getId()))
                .andExpect(jsonPath("$[1].studentName").value("Ana Test"))
                .andExpect(jsonPath("$[1].materials.length()").value(2))
                .andExpect(jsonPath("$[1].materials[0].id").value(file.getId()))
                .andExpect(jsonPath("$[1].materials[0].type").value("FILE"))
                .andExpect(jsonPath("$[1].materials[0].originalFileName").value("worksheet.pdf"))
                .andExpect(jsonPath("$[1].materials[0].fileUrl").value("/api/lesson-materials/" + file.getId() + "/file"))
                .andExpect(jsonPath("$[1].materials[1].id").value(note.getId()));
    }

    @Test
    void lessonsWithoutMaterialsAreNotIncluded() throws Exception {
        TutorProfile owner = tutor();
        booking(owner, user(Role.STUDENT, "Ana"), -1);
        mvc.perform(get("/api/tutor/materials").header(AUTHORIZATION, token(owner.getUser())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void tutorCannotSeeAnotherTutorsMaterialsEvenForTheSameStudent() throws Exception {
        TutorProfile owner = tutor();
        User student = user(Role.STUDENT, "Ana");
        booking(owner, student, -1);
        material(booking(tutor(), student, -2), LessonMaterialType.TEXT);
        mvc.perform(get("/api/tutor/materials").header(AUTHORIZATION, token(owner.getUser())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"STUDENT", "ADMIN"})
    void nonTutorRolesCannotUseTutorMaterialsEndpoint(Role role) throws Exception {
        mvc.perform(get("/api/tutor/materials").header(AUTHORIZATION, token(user(role, "Caller"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymousCannotUseTutorMaterialsEndpoint() throws Exception {
        mvc.perform(get("/api/tutor/materials")).andExpect(status().isUnauthorized());
    }

    private User user(Role role, String name) {
        String unique = "tutor-material-" + UUID.randomUUID() + "@example.com";
        return users.saveAndFlush(User.builder().name(name).surname("Test").username(unique)
                .email(unique).password("encoded").role(role).build());
    }

    private TutorProfile tutor() {
        TutorProfile profile = new TutorProfile();
        profile.setUser(user(Role.TUTOR, "Tutor"));
        return tutors.saveAndFlush(profile);
    }

    private Booking booking(TutorProfile teacher, User student, int dayOffset) {
        Subject subject = new Subject();
        subject.setName("Materials " + UUID.randomUUID());
        subject = subjects.saveAndFlush(subject);
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setTutor(teacher);
        slot.setStartTime(LocalDateTime.now().plusDays(dayOffset).withNano(0));
        slot.setEndTime(slot.getStartTime().plusHours(1));
        slot.setBooked(true);
        slot = slots.saveAndFlush(slot);
        return bookings.saveAndFlush(Booking.builder().tutor(teacher).student(student).subject(subject)
                .slot(slot).status(BookingStatus.COMPLETED).build());
    }

    private LessonMaterial material(Booking booking, LessonMaterialType type) {
        LessonMaterial material = new LessonMaterial();
        material.setBooking(booking);
        material.setTutor(booking.getTutor());
        material.setStudent(booking.getStudent());
        material.setType(type);
        material.setTitle("Practice " + type);
        material.setContent(type == LessonMaterialType.LINK ? "https://example.com/practice" : "Practice notes");
        if (type == LessonMaterialType.FILE) material.setOriginalFileName("worksheet.pdf");
        material = materials.saveAndFlush(material);
        if (type == LessonMaterialType.FILE) {
            material.setFileUrl("/api/lesson-materials/" + material.getId() + "/file");
            material = materials.saveAndFlush(material);
        }
        return material;
    }

    private String token(User user) {
        UserPrincipal principal = new UserPrincipal(user);
        return "Bearer " + jwt.generateToken(new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }
}
