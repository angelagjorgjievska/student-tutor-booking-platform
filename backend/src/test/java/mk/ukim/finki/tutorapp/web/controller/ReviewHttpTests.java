package mk.ukim.finki.tutorapp.web.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import mk.ukim.finki.tutorapp.TutorappApplication;
import mk.ukim.finki.tutorapp.model.AvailabilitySlot;
import mk.ukim.finki.tutorapp.model.Booking;
import mk.ukim.finki.tutorapp.model.BookingIssue;
import mk.ukim.finki.tutorapp.model.Review;
import mk.ukim.finki.tutorapp.model.Subject;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.ReviewRequest;
import mk.ukim.finki.tutorapp.model.dto.ResolveBookingIssueRequest;
import mk.ukim.finki.tutorapp.model.enumerations.BookingHistoryAction;
import mk.ukim.finki.tutorapp.model.enumerations.BookingIssueType;
import mk.ukim.finki.tutorapp.model.enumerations.LessonNotHeldReason;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.repository.AvailabilitySlotRepository;
import mk.ukim.finki.tutorapp.repository.BookingRepository;
import mk.ukim.finki.tutorapp.repository.BookingIssueRepository;
import mk.ukim.finki.tutorapp.repository.BookingHistoryRepository;
import mk.ukim.finki.tutorapp.repository.ReviewRepository;
import mk.ukim.finki.tutorapp.repository.SubjectRepository;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import mk.ukim.finki.tutorapp.repository.UserRepository;
import mk.ukim.finki.tutorapp.security.JwtTokenProvider;
import mk.ukim.finki.tutorapp.security.UserPrincipal;
import mk.ukim.finki.tutorapp.service.BookingIssueService;
import mk.ukim.finki.tutorapp.service.ReviewService;
import mk.ukim.finki.tutorapp.service.EmailNotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = TutorappApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ReviewHttpTests {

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
    private ReviewRepository reviewRepository;

    @Autowired private BookingIssueRepository issueRepository;
    @Autowired private BookingHistoryRepository historyRepository;
    @Autowired private BookingIssueService issueService;
    @Autowired private ReviewService reviewService;
    @MockitoBean private EmailNotificationService emailService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void syncDatabaseSequences() {
        for (String table : List.of("users", "tutor_profiles", "subjects", "availability_slots", "bookings", "reviews", "booking_issues", "booking_history")) {
            jdbcTemplate.execute("""
                    select setval(
                        pg_get_serial_sequence('%s', 'id'),
                        coalesce((select max(id) from %s), 0) + 1,
                        false
                    )
                    """.formatted(table, table));
        }
    }

    @Test
    void correctedNotHeldLessonKeepsReviewButRemovesItFromPublicRatings() throws Exception {
        Booking booking = booking(BookingStatus.COMPLETED);
        Review original = review(booking);
        AvailabilitySlot otherSlot = new AvailabilitySlot();
        otherSlot.setTutor(booking.getTutor());
        otherSlot.setStartTime(booking.getSlot().getStartTime().minusDays(1));
        otherSlot.setEndTime(otherSlot.getStartTime().plusHours(1));
        otherSlot.setBooked(true);
        otherSlot = slotRepository.save(otherSlot);
        Booking otherBooking = bookingRepository.save(Booking.builder()
                .student(booking.getStudent()).tutor(booking.getTutor()).subject(booking.getSubject())
                .slot(otherSlot).status(BookingStatus.COMPLETED).build());
        Review otherReview = review(otherBooking);
        otherReview.setRating(3);
        reviewRepository.save(otherReview);
        reviewService.refreshTutorRating(booking.getTutor());
        assertThat(booking.getTutor().getAverageRating()).isEqualTo(4.0);

        BookingIssue issue = issueRepository.save(BookingIssue.builder()
                .booking(booking).slot(booking.getSlot()).reportedBy(booking.getStudent())
                .issueType(BookingIssueType.OTHER).build());
        User admin = userRepository.save(user("Test", "Admin", Role.ADMIN));
        ResolveBookingIssueRequest request = new ResolveBookingIssueRequest();
        request.setResolution("The lesson did not take place");
        request.setCorrectedStatus(BookingStatus.NOT_HELD);
        request.setNotHeldReason(LessonNotHeldReason.TUTOR_COULD_NOT_ATTEND);
        issueService.resolveReportedIssue(admin, issue.getId(), request);

        assertThat(reviewRepository.findById(original.getId())).isPresent();
        assertThat(reviewRepository.averageRatingForTutor(booking.getTutor().getId())).isEqualTo(3.0);
        assertThat(booking.getTutor().getAverageRating()).isEqualTo(3.0);
        assertThat(historyRepository.findAllByBooking_IdOrderByCreatedAtAscIdAsc(booking.getId()))
                .extracting(history -> history.getAction()).contains(BookingHistoryAction.OUTCOME_CORRECTED);
        mockMvc.perform(get("/api/reviews/tutor/{tutorId}", booking.getTutor().getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(otherReview.getId()));
    }

    @Test
    void anonymousUserCanReadReviewsWithStudentNameAndBookedSubject() throws Exception {
        Booking booking = booking(BookingStatus.COMPLETED);
        Review review = review(booking);

        mockMvc.perform(get("/api/reviews/tutor/{tutorId}", booking.getTutor().getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(review.getId()))
                .andExpect(jsonPath("$[0].bookingId").value(booking.getId()))
                .andExpect(jsonPath("$[0].tutorId").value(booking.getTutor().getId()))
                .andExpect(jsonPath("$[0].studentId").value(booking.getStudent().getId()))
                .andExpect(jsonPath("$[0].studentName").value("Ana"))
                .andExpect(jsonPath("$[0].studentSurname").value("Stojanova"))
                .andExpect(jsonPath("$[0].subjectName").value(booking.getSubject().getName()))
                .andExpect(jsonPath("$[0].rating").value(5))
                .andExpect(jsonPath("$[0].comment").value("Clear explanations"))
                .andExpect(jsonPath("$[0].createdAt").exists());
    }

    @Test
    void tutorWithoutReviewsReturnsEmptyList() throws Exception {
        TutorProfile tutor = tutor();

        mockMvc.perform(get("/api/reviews/tutor/{tutorId}", tutor.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void tutorEndpointDoesNotIncludeOtherTutorsReviews() throws Exception {
        Booking firstBooking = booking(BookingStatus.COMPLETED);
        Review firstReview = review(firstBooking);
        review(booking(BookingStatus.COMPLETED));

        mockMvc.perform(get("/api/reviews/tutor/{tutorId}", firstBooking.getTutor().getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(firstReview.getId()));
    }

    @Test
    void anonymousUserCannotCreateReview() throws Exception {
        long reviewCount = reviewRepository.count();

        mockMvc.perform(post("/api/reviews")
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request(1L))))
                .andExpect(status().isUnauthorized());

        assertThat(reviewRepository.count()).isEqualTo(reviewCount);
    }

    @Test
    void tutorCannotCreateReview() throws Exception {
        TutorProfile tutor = tutor();
        long reviewCount = reviewRepository.count();

        mockMvc.perform(post("/api/reviews")
                        .header(AUTHORIZATION, bearerToken(tutor.getUser()))
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request(1L))))
                .andExpect(status().isForbidden());

        assertThat(reviewRepository.count()).isEqualTo(reviewCount);
    }

    @Test
    void bookingStudentCanCreateReviewWithStudentAndSubjectDetails() throws Exception {
        Booking booking = booking(BookingStatus.COMPLETED);

        mockMvc.perform(post("/api/reviews")
                        .header(AUTHORIZATION, bearerToken(booking.getStudent()))
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request(booking.getId()))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.studentName").value("Ana"))
                .andExpect(jsonPath("$.studentSurname").value("Stojanova"))
                .andExpect(jsonPath("$.subjectName").value(booking.getSubject().getName()))
                .andExpect(jsonPath("$.rating").value(5))
                .andExpect(jsonPath("$.comment").value("Helpful lesson"));

        assertThat(reviewRepository.countByTutor_Id(booking.getTutor().getId())).isEqualTo(1);
        assertThat(tutorProfileRepository.findById(booking.getTutor().getId()).orElseThrow().getAverageRating())
                .isEqualTo(5.0);
    }

    @Test
    void studentCannotReviewUncompletedBooking() throws Exception {
        Booking booking = booking(BookingStatus.BOOKED);

        mockMvc.perform(post("/api/reviews")
                        .header(AUTHORIZATION, bearerToken(booking.getStudent()))
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request(booking.getId()))))
                .andExpect(status().isBadRequest());

        assertThat(reviewRepository.existsByBooking_Id(booking.getId())).isFalse();
    }

    @Test
    void otherStudentCannotReviewBooking() throws Exception {
        Booking booking = booking(BookingStatus.COMPLETED);
        User otherStudent = userRepository.save(user("Other", "Student", Role.STUDENT));

        mockMvc.perform(post("/api/reviews")
                        .header(AUTHORIZATION, bearerToken(otherStudent))
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request(booking.getId()))))
                .andExpect(status().isForbidden());

        assertThat(reviewRepository.existsByBooking_Id(booking.getId())).isFalse();
    }

    @Test
    void duplicateReviewForBookingIsRejected() throws Exception {
        Booking booking = booking(BookingStatus.COMPLETED);
        review(booking);

        mockMvc.perform(post("/api/reviews")
                        .header(AUTHORIZATION, bearerToken(booking.getStudent()))
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request(booking.getId()))))
                .andExpect(status().isConflict());

        assertThat(reviewRepository.countByTutor_Id(booking.getTutor().getId())).isEqualTo(1);
    }

    @Test
    void bookingStudentCanReadTheirSavedReview() throws Exception {
        Booking booking = booking(BookingStatus.COMPLETED);
        Review review = review(booking);

        mockMvc.perform(get("/api/reviews/booking/{bookingId}", booking.getId())
                        .header(AUTHORIZATION, bearerToken(booking.getStudent())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(review.getId()))
                .andExpect(jsonPath("$.bookingId").value(booking.getId()))
                .andExpect(jsonPath("$.studentId").value(booking.getStudent().getId()))
                .andExpect(jsonPath("$.rating").value(5))
                .andExpect(jsonPath("$.comment").value("Clear explanations"))
                .andExpect(jsonPath("$.createdAt").exists());
    }

    @Test
    void otherStudentCannotReadReviewThroughBookingEndpoint() throws Exception {
        Booking booking = booking(BookingStatus.COMPLETED);
        review(booking);
        User otherStudent = userRepository.save(user("Other", "Student", Role.STUDENT));

        mockMvc.perform(get("/api/reviews/booking/{bookingId}", booking.getId())
                        .header(AUTHORIZATION, bearerToken(otherStudent)))
                .andExpect(status().isNotFound());
    }

    @Test
    void anonymousUserCannotReadReviewThroughBookingEndpoint() throws Exception {
        Booking booking = booking(BookingStatus.COMPLETED);
        review(booking);

        mockMvc.perform(get("/api/reviews/booking/{bookingId}", booking.getId()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void bookingTutorCanReadTheStudentsReview() throws Exception {
        Booking booking = booking(BookingStatus.COMPLETED);
        Review review = review(booking);

        mockMvc.perform(get("/api/reviews/booking/{bookingId}", booking.getId())
                        .header(AUTHORIZATION, bearerToken(booking.getTutor().getUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(review.getId()))
                .andExpect(jsonPath("$.bookingId").value(booking.getId()))
                .andExpect(jsonPath("$.tutorId").value(booking.getTutor().getId()))
                .andExpect(jsonPath("$.studentId").value(booking.getStudent().getId()))
                .andExpect(jsonPath("$.studentName").value("Ana"))
                .andExpect(jsonPath("$.subjectName").value(booking.getSubject().getName()))
                .andExpect(jsonPath("$.rating").value(5))
                .andExpect(jsonPath("$.comment").value("Clear explanations"))
                .andExpect(jsonPath("$.createdAt").exists());
    }

    @Test
    void otherTutorCannotReadReviewThroughBookingEndpoint() throws Exception {
        Booking booking = booking(BookingStatus.COMPLETED);
        review(booking);
        User otherTutor = tutor().getUser();

        mockMvc.perform(get("/api/reviews/booking/{bookingId}", booking.getId())
                        .header(AUTHORIZATION, bearerToken(otherTutor)))
                .andExpect(status().isNotFound());
    }

    @Test
    void bookingTutorWithoutStudentReviewReceivesNotFound() throws Exception {
        Booking booking = booking(BookingStatus.COMPLETED);

        mockMvc.perform(get("/api/reviews/booking/{bookingId}", booking.getId())
                        .header(AUTHORIZATION, bearerToken(booking.getTutor().getUser())))
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"STUDENT", "TUTOR"})
    void missingBookingReviewReturnsNotFoundForBothParticipantRoles(Role role) throws Exception {
        User caller = userRepository.save(user("Missing", "Review", role));

        mockMvc.perform(get("/api/reviews/booking/{bookingId}", Long.MAX_VALUE)
                        .header(AUTHORIZATION, bearerToken(caller)))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminCannotUseParticipantBookingReviewEndpoint() throws Exception {
        Booking booking = booking(BookingStatus.COMPLETED);
        review(booking);
        User admin = userRepository.save(user("Review", "Admin", Role.ADMIN));

        mockMvc.perform(get("/api/reviews/booking/{bookingId}", booking.getId())
                        .header(AUTHORIZATION, bearerToken(admin)))
                .andExpect(status().isForbidden());
    }

    @Test
    void bookingWithoutReviewReturnsNotFound() throws Exception {
        Booking booking = booking(BookingStatus.COMPLETED);

        mockMvc.perform(get("/api/reviews/booking/{bookingId}", booking.getId())
                        .header(AUTHORIZATION, bearerToken(booking.getStudent())))
                .andExpect(status().isNotFound());
    }

    @Test
    void bookingReviewFlagUpdatesAfterReviewIsSubmitted() throws Exception {
        Booking booking = booking(BookingStatus.COMPLETED);
        String token = bearerToken(booking.getStudent());

        mockMvc.perform(get("/api/bookings/{id}", booking.getId())
                        .header(AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewed").value(false));

        mockMvc.perform(get("/api/bookings")
                        .param("filter", "COMPLETED")
                        .header(AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].reviewed").value(false));

        mockMvc.perform(post("/api/reviews")
                        .header(AUTHORIZATION, token)
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request(booking.getId()))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/bookings/{id}", booking.getId())
                        .header(AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewed").value(true));

        mockMvc.perform(get("/api/bookings")
                        .param("filter", "COMPLETED")
                        .header(AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].reviewed").value(true));
    }

    @Test
    void bookingListDistinguishesReviewedAndUnreviewedSessions() throws Exception {
        Booking reviewedBooking = booking(BookingStatus.COMPLETED);
        review(reviewedBooking);

        Booking unreviewedBooking = booking(BookingStatus.COMPLETED);
        unreviewedBooking.setStudent(reviewedBooking.getStudent());
        bookingRepository.saveAndFlush(unreviewedBooking);

        mockMvc.perform(get("/api/bookings")
                        .param("filter", "COMPLETED")
                        .header(AUTHORIZATION, bearerToken(reviewedBooking.getStudent())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[?(@.id == " + reviewedBooking.getId() + ")].reviewed")
                        .value(contains(true)))
                .andExpect(jsonPath("$.content[?(@.id == " + unreviewedBooking.getId() + ")].reviewed")
                        .value(contains(false)));
    }

    @Test
    void studentWithoutBookingsCanLoadEmptyPage() throws Exception {
        User student = userRepository.save(user("New", "Student", Role.STUDENT));

        mockMvc.perform(get("/api/bookings")
                        .param("filter", "COMPLETED")
                        .header(AUTHORIZATION, bearerToken(student)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @ParameterizedTest
    @ValueSource(ints = {256, 1000})
    void reviewCommentCanExceedOldColumnLimitWithoutTruncation(int length) throws Exception {
        Booking booking = booking(BookingStatus.COMPLETED);
        ReviewRequest reviewRequest = request(booking.getId());
        String comment = "a".repeat(length);
        reviewRequest.setComment(comment);

        mockMvc.perform(post("/api/reviews")
                        .header(AUTHORIZATION, bearerToken(booking.getStudent()))
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reviewRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.comment").value(comment));

        assertThat(reviewRepository.findAllByTutor_Id(booking.getTutor().getId()))
                .singleElement()
                .extracting(Review::getComment)
                .isEqualTo(comment);
    }

    @Test
    void commentLongerThanOneThousandCharactersIsRejected() throws Exception {
        Booking booking = booking(BookingStatus.COMPLETED);
        ReviewRequest reviewRequest = request(booking.getId());
        reviewRequest.setComment("a".repeat(1001));

        mockMvc.perform(post("/api/reviews")
                        .header(AUTHORIZATION, bearerToken(booking.getStudent()))
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reviewRequest)))
                .andExpect(status().isBadRequest());

        assertThat(reviewRepository.existsByBooking_Id(booking.getId())).isFalse();
    }

    private TutorProfile tutor() {
        User user = userRepository.save(user("Review", "Tutor", Role.TUTOR));
        TutorProfile tutor = new TutorProfile();
        tutor.setUser(user);
        tutor.setBio("Review HTTP test tutor");
        return tutorProfileRepository.save(tutor);
    }

    private Booking booking(BookingStatus status) {
        TutorProfile tutor = tutor();
        User student = userRepository.save(user("Ana", "Stojanova", Role.STUDENT));

        Subject subject = new Subject();
        subject.setName("Review Subject " + UUID.randomUUID());
        subject = subjectRepository.save(subject);

        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setTutor(tutor);
        slot.setStartTime(LocalDateTime.now().minusDays(2).withNano(0));
        slot.setEndTime(slot.getStartTime().plusHours(1));
        slot.setBooked(true);
        slot = slotRepository.save(slot);

        return bookingRepository.save(Booking.builder()
                .student(student)
                .tutor(tutor)
                .slot(slot)
                .subject(subject)
                .status(status)
                .build());
    }

    private Review review(Booking booking) {
        Review review = new Review();
        review.setBooking(booking);
        review.setTutor(booking.getTutor());
        review.setStudent(booking.getStudent());
        review.setRating(5);
        review.setComment("Clear explanations");
        return reviewRepository.save(review);
    }

    private ReviewRequest request(Long bookingId) {
        ReviewRequest request = new ReviewRequest();
        request.setBookingId(bookingId);
        request.setRating(5);
        request.setComment("  Helpful lesson  ");
        return request;
    }

    private User user(String name, String surname, Role role) {
        String unique = "review-test-" + UUID.randomUUID() + "@example.com";
        return User.builder()
                .name(name)
                .surname(surname)
                .username(unique)
                .email(unique)
                .password("encoded")
                .role(role)
                .build();
    }

    private String bearerToken(User user) {
        UserPrincipal principal = new UserPrincipal(user);
        var authentication = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        return "Bearer " + jwtTokenProvider.generateToken(authentication);
    }
}
