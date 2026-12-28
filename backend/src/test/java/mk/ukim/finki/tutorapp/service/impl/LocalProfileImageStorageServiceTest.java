package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.model.exceptions.BadRequestException;
import mk.ukim.finki.tutorapp.model.exceptions.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalProfileImageStorageServiceTest {

    @TempDir Path temporaryDirectory;

    private Path imageDirectory;
    private LocalProfileImageStorageService storage;

    @BeforeEach
    void setUp() {
        imageDirectory = temporaryDirectory.resolve("profile-images");
        storage = new LocalProfileImageStorageService(imageDirectory.toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"png", "jpeg"})
    void savesAndLoadsRealImagesUsingGeneratedNamesAndDetectedFormats(String format) throws Exception {
        // Client-provided names and MIME types must not determine the stored format or path.
        var file = new MockMultipartFile("file", "../../photo.txt", "text/plain", image(format, 24, 16));

        String fileName = storage.save(file);

        assertThat(fileName).endsWith(format.equals("jpeg") ? ".jpg" : ".png");
        assertThat(UUID.fromString(fileName.substring(0, fileName.lastIndexOf('.')))).isNotNull();
        assertThat(imageDirectory.resolve(fileName)).isRegularFile();
        try (var stream = storage.load(fileName).getInputStream()) {
            BufferedImage decoded = ImageIO.read(stream);
            assertThat(decoded.getWidth()).isEqualTo(24);
            assertThat(decoded.getHeight()).isEqualTo(16);
        }
        assertThat(temporaryDirectory.resolve("photo.txt")).doesNotExist();
    }

    @Test
    void repeatedOriginalNamesDoNotOverwriteAndDeletingOnePreservesTheOther() throws Exception {
        var file = new MockMultipartFile("file", "photo.png", "image/png", image("png", 12, 12));
        String first = storage.save(file);
        String second = storage.save(file);

        assertThat(first).isNotEqualTo(second);
        storage.delete(first);
        storage.delete(first);

        assertThat(imageDirectory.resolve(first)).doesNotExist();
        assertThat(storage.load(second).exists()).isTrue();
    }

    @Test
    void rejectsTextDisguisedAsPng() {
        var file = new MockMultipartFile("file", "photo.png", "image/png", "not an image".getBytes());

        assertThatThrownBy(() -> storage.save(file))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Please upload a valid JPEG or PNG image");
        assertThat(imageDirectory).doesNotExist();
    }

    @Test
    void rejectsGifEvenWhenItsNameAndMimeTypeSayPng() throws Exception {
        var file = new MockMultipartFile("file", "photo.png", "image/png", image("gif", 12, 12));

        assertThatThrownBy(() -> storage.save(file))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Only JPEG and PNG images are allowed");
        assertThat(imageDirectory).doesNotExist();
    }

    @Test
    void rejectsMissingAndEmptyImages() {
        assertThatThrownBy(() -> storage.save(null))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Please select a profile image");
        assertThatThrownBy(() -> storage.save(new MockMultipartFile("file", new byte[0])))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Please select a profile image");
    }

    @Test
    void rejectsUploadsLargerThanFiveMegabytes() {
        var file = new MockMultipartFile("file", "photo.png", "image/png", new byte[5 * 1024 * 1024 + 1]);

        assertThatThrownBy(() -> storage.save(file))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Profile image must be 5MB or less");
        assertThat(imageDirectory).doesNotExist();
    }

    @Test
    void rejectsExcessiveDimensionsBeforeStoringAnImage() throws Exception {
        var file = new MockMultipartFile("file", "wide.png", "image/png", image("png", 4097, 1));

        assertThatThrownBy(() -> storage.save(file))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Image dimensions must not exceed 4096 × 4096 pixels");
        assertThat(imageDirectory).doesNotExist();
    }

    @Test
    void truncatedImageDoesNotLeaveAStoredFile() throws Exception {
        var file = new MockMultipartFile("file", "broken.png", "image/png",
                Arrays.copyOf(image("png", 12, 12), 33));

        assertThatThrownBy(() -> storage.save(file)).isInstanceOf(BadRequestException.class);
        assertThat(imageDirectory).doesNotExist();
    }

    @Test
    void cannotReadOrDeleteAFileOutsideTheImageDirectory() throws Exception {
        Path outside = temporaryDirectory.resolve("outside.png");
        Files.write(outside, image("png", 12, 12));

        assertThatThrownBy(() -> storage.load("../outside.png"))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> storage.delete("../outside.png"))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(outside).isRegularFile();
    }

    @Test
    void missingStoredImageReturnsNotFound() {
        assertThatThrownBy(() -> storage.load(UUID.randomUUID() + ".png"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Profile image not found");
    }

    private byte[] image(String format, int width, int height) throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        try (var output = new ByteArrayOutputStream()) {
            assertThat(ImageIO.write(image, format, output)).isTrue();
            return output.toByteArray();
        }
    }
}
