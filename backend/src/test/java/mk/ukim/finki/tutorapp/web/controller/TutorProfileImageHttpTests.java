package mk.ukim.finki.tutorapp.web.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import mk.ukim.finki.tutorapp.TutorappApplication;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import mk.ukim.finki.tutorapp.repository.UserRepository;
import mk.ukim.finki.tutorapp.security.JwtTokenProvider;
import mk.ukim.finki.tutorapp.security.UserPrincipal;
import mk.ukim.finki.tutorapp.service.TutorProfileImageService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = TutorappApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TutorProfileImageHttpTests {

    private static final String UPLOAD_URL = "/api/tutors/me/profile-image";
    private static final Path IMAGE_DIRECTORY = Path.of("target", "test-uploads",
            "profile-images-http-" + UUID.randomUUID()).toAbsolutePath();

    @DynamicPropertySource
    static void configureIsolatedImageDirectory(DynamicPropertyRegistry registry) {
        registry.add("app.upload.profile-images-dir", IMAGE_DIRECTORY::toString);
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private UserRepository userRepository;
    @Autowired private TutorProfileRepository tutorRepository;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private TutorProfileImageService imageService;
    @Autowired private PlatformTransactionManager transactionManager;

    private final ObjectMapper mapper = new ObjectMapper();
    private final List<Long> userIds = new ArrayList<>();
    private final List<Long> tutorIds = new ArrayList<>();

    @BeforeEach
    void verifyTestDatabaseAndSyncSequences() {
        assertThat(jdbcTemplate.queryForObject("select current_database()", String.class))
                .isEqualTo("tutordb_test");
        for (String table : List.of("users", "tutor_profiles")) {
            jdbcTemplate.execute("""
                    select setval(pg_get_serial_sequence('%s', 'id'),
                        coalesce((select max(id) from %s), 0) + 1, false)
                    """.formatted(table, table));
        }
    }

    @AfterEach
    void removeOnlyTestFixtures() throws Exception {
        for (Long id : tutorIds) tutorRepository.deleteById(id);
        for (Long id : userIds) userRepository.deleteById(id);
        if (Files.exists(IMAGE_DIRECTORY)) {
            try (var files = Files.list(IMAGE_DIRECTORY)) {
                for (Path file : files.toList()) Files.deleteIfExists(file);
            }
        }
    }

    @AfterAll
    static void removeEmptyTestDirectory() throws Exception {
        Files.deleteIfExists(IMAGE_DIRECTORY);
    }

    @ParameterizedTest
    @ValueSource(strings = {"jpg", "jpeg", "png"})
    void tutorUploadsImageAndGuestsCanViewIt(String extension) throws Exception {
        TutorProfile owner = tutor();

        String imageUrl = upload(owner, image(extension));

        assertThat(storedUrl(owner)).isEqualTo(imageUrl);
        assertThat(imagePath(imageUrl)).isRegularFile();
        var response = mockMvc.perform(get(URI.create(imageUrl).getPath()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(extension.equals("png") ? "image/png" : "image/jpeg"))
                .andReturn().getResponse();
        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(response.getContentAsByteArray()));
        assertThat(decoded.getWidth()).isEqualTo(24);
        assertThat(decoded.getHeight()).isEqualTo(16);

        mockMvc.perform(get("/api/tutors/me").header(AUTHORIZATION, bearer(owner.getUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profileImageUrl").value(imageUrl));
        mockMvc.perform(get("/api/tutors/{userId}", owner.getUser().getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profileImageUrl").value(imageUrl));
    }

    @Test
    void replacementDeletesOldImageAfterCommitAndPreservesAnotherTutorsImage() throws Exception {
        TutorProfile owner = tutor();
        TutorProfile other = tutor();
        String oldUrl = upload(owner, image("png"));
        String otherUrl = upload(other, image("jpg"));

        String newUrl = upload(owner, image("jpg"));

        assertThat(newUrl).isNotEqualTo(oldUrl);
        assertThat(storedUrl(owner)).isEqualTo(newUrl);
        assertThat(imagePath(oldUrl)).doesNotExist();
        assertThat(imagePath(newUrl)).isRegularFile();
        assertThat(storedUrl(other)).isEqualTo(otherUrl);
        assertThat(imagePath(otherUrl)).isRegularFile();
        mockMvc.perform(get(URI.create(oldUrl).getPath())).andExpect(status().isNotFound());
    }

    @Test
    void rollbackPreservesOldImageAndRemovesNewlyStoredFile() throws Exception {
        TutorProfile owner = tutor();
        String oldUrl = upload(owner, image("png"));
        String baseUrl = oldUrl.substring(0, oldUrl.lastIndexOf('/') + 1);
        var file = image("jpg");

        String rolledBackUrl = new TransactionTemplate(transactionManager).execute(transaction -> {
            String imageUrl = imageService.upload(owner.getUser(), file, baseUrl);
            assertThat(imagePath(oldUrl)).isRegularFile();
            assertThat(imagePath(imageUrl)).isRegularFile();
            transaction.setRollbackOnly();
            return imageUrl;
        });

        assertThat(storedUrl(owner)).isEqualTo(oldUrl);
        assertThat(imagePath(oldUrl)).isRegularFile();
        assertThat(imagePath(rolledBackUrl)).doesNotExist();
    }

    @Test
    void invalidImageKeepsExistingImageAndDatabaseValue() throws Exception {
        TutorProfile owner = tutor();
        String oldUrl = upload(owner, image("png"));
        var invalid = new MockMultipartFile("file", "fake.png", "image/png", "not an image".getBytes());

        mockMvc.perform(multipart(UPLOAD_URL).file(invalid)
                        .header(AUTHORIZATION, bearer(owner.getUser())))
                .andExpect(status().isBadRequest());

        assertThat(storedUrl(owner)).isEqualTo(oldUrl);
        assertThat(imagePath(oldUrl)).isRegularFile();
    }

    @Test
    void oversizedImageIsRejected() throws Exception {
        TutorProfile owner = tutor();
        var oversized = new MockMultipartFile("file", "large.png", "image/png", new byte[5 * 1024 * 1024 + 1]);
        mockMvc.perform(multipart(UPLOAD_URL).file(oversized)
                        .header(AUTHORIZATION, bearer(owner.getUser())))
                .andExpect(status().isBadRequest());
        assertThat(storedUrl(owner)).isNull();
    }

    @Test
    void uploadRequiresAuthentication() throws Exception {
        mockMvc.perform(multipart(UPLOAD_URL).file(image("png")))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"STUDENT", "ADMIN"})
    void otherRolesCannotUploadTutorProfileImages(Role role) throws Exception {
        User user = user(role);
        mockMvc.perform(multipart(UPLOAD_URL).file(image("png"))
                        .header(AUTHORIZATION, bearer(user)))
                .andExpect(status().isForbidden());
    }

    @Test
    void tutorMustCreateProfileBeforeUploadingImage() throws Exception {
        User user = user(Role.TUTOR);
        mockMvc.perform(multipart(UPLOAD_URL).file(image("png"))
                        .header(AUTHORIZATION, bearer(user)))
                .andExpect(status().isNotFound());
    }

    @Test
    void filePartIsRequired() throws Exception {
        TutorProfile owner = tutor();
        mockMvc.perform(multipart(UPLOAD_URL).header(AUTHORIZATION, bearer(owner.getUser())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void missingImageReturnsNotFoundToGuests() throws Exception {
        mockMvc.perform(get("/api/tutors/profile-images/{fileName}", UUID.randomUUID() + ".png"))
                .andExpect(status().isNotFound());
    }

    private String upload(TutorProfile owner, MockMultipartFile file) throws Exception {
        String json = mockMvc.perform(multipart(UPLOAD_URL).file(file)
                        .header(AUTHORIZATION, bearer(owner.getUser())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(json).get("profileImageUrl").asText();
    }

    private String storedUrl(TutorProfile profile) {
        return jdbcTemplate.queryForObject("select profile_image_url from tutor_profiles where id = ?",
                String.class, profile.getId());
    }

    private Path imagePath(String imageUrl) {
        String path = URI.create(imageUrl).getPath();
        return IMAGE_DIRECTORY.resolve(path.substring(path.lastIndexOf('/') + 1));
    }

    private User user(Role role) {
        String email = "image-" + UUID.randomUUID() + "@example.com";
        User saved = userRepository.saveAndFlush(User.builder().name("Image").surname("Test")
                .username(email).email(email).password("encoded").role(role).build());
        userIds.add(saved.getId());
        return saved;
    }

    private TutorProfile tutor() {
        TutorProfile profile = new TutorProfile();
        profile.setUser(user(Role.TUTOR));
        profile.setAverageRating(0.0);
        profile.setTotalSessions(0);
        TutorProfile saved = tutorRepository.saveAndFlush(profile);
        tutorIds.add(saved.getId());
        return saved;
    }

    private MockMultipartFile image(String extension) throws Exception {
        String format = extension.equals("png") ? "png" : "jpeg";
        try (var output = new ByteArrayOutputStream()) {
            ImageIO.write(new BufferedImage(24, 16, BufferedImage.TYPE_INT_RGB), format, output);
            return new MockMultipartFile("file", "photo." + extension, "image/" + format, output.toByteArray());
        }
    }

    private String bearer(User user) {
        UserPrincipal principal = new UserPrincipal(user);
        var authentication = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        return "Bearer " + jwtTokenProvider.generateToken(authentication);
    }
}
