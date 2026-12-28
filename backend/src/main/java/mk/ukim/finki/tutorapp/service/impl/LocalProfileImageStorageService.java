package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.model.exceptions.BadRequestException;
import mk.ukim.finki.tutorapp.model.exceptions.ResourceNotFoundException;
import mk.ukim.finki.tutorapp.service.ProfileImageStorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;

@Service
public class LocalProfileImageStorageService
        implements ProfileImageStorageService {

    private static final Logger logger =
            LoggerFactory.getLogger(LocalProfileImageStorageService.class);

    private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
    private static final int MAX_DIMENSION = 4096;

    private final Path uploadDirectory;

    public LocalProfileImageStorageService(
            @Value("${app.upload.profile-images-dir:uploads/profile-images}")
            String uploadDirectory
    ) {
        this.uploadDirectory = Path.of(uploadDirectory)
                .toAbsolutePath()
                .normalize();
    }

    @Override
    public String save(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please select a profile image");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new BadRequestException("Profile image must be 5MB or less");
        }

        Path target = null;

        try (
                InputStream stream = file.getInputStream();
                ImageInputStream imageInput =
                        ImageIO.createImageInputStream(stream)
        ) {
            if (imageInput == null) {
                throw new BadRequestException("Unable to read this image");
            }

            var readers = ImageIO.getImageReaders(imageInput);

            if (!readers.hasNext()) {
                throw new BadRequestException("Please upload a valid JPEG or PNG image");
            }

            ImageReader reader = readers.next();

            try {
                String format = reader.getFormatName()
                        .toLowerCase(Locale.ROOT);

                if (!format.equals("jpeg") && !format.equals("png")) {
                    throw new BadRequestException("Only JPEG and PNG images are allowed");
                }

                reader.setInput(imageInput, true, true);

                int width = reader.getWidth(0);
                int height = reader.getHeight(0);

                if (
                        width <= 0 || height <= 0 ||
                                width > MAX_DIMENSION || height > MAX_DIMENSION
                ) {
                    throw new BadRequestException(
                            "Image dimensions must not exceed 4096 × 4096 pixels"
                    );
                }

                BufferedImage image = reader.read(0);

                String extension = format.equals("jpeg") ? "jpg" : "png";
                String storedFileName = UUID.randomUUID() + "." + extension;

                Files.createDirectories(uploadDirectory);
                target = uploadDirectory.resolve(storedFileName);

                boolean written = ImageIO.write(
                        image,
                        format,
                        target.toFile()
                );

                if (!written) {
                    throw new IOException("No image writer available");
                }

                return storedFileName;
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            if (target != null) {
                delete(target.getFileName().toString());
            }

            throw new BadRequestException("Unable to store this profile image");
        }
    }

    @Override
    public Resource load(String storedFileName) {
        Path file = resolveFile(storedFileName);

        if (!Files.isRegularFile(file) || !Files.isReadable(file)) {
            throw new ResourceNotFoundException("Profile image not found");
        }

        try {
            return new UrlResource(file.toUri());
        } catch (IOException exception) {
            throw new ResourceNotFoundException("Profile image not found");
        }
    }

    @Override
    public void delete(String storedFileName) {
        if (storedFileName == null || storedFileName.isBlank()) {
            return;
        }

        Path file = resolveFile(storedFileName);

        try {
            Files.deleteIfExists(file);
        } catch (IOException exception) {
            logger.warn(
                    "Could not delete profile image {}",
                    storedFileName,
                    exception
            );
        }
    }

    private Path resolveFile(String storedFileName) {
        if (
                storedFileName == null ||
                        !storedFileName.matches("[a-f0-9-]{36}\\.(jpg|png)")
        ) {
            throw new ResourceNotFoundException("Profile image not found");
        }

        return uploadDirectory.resolve(storedFileName).normalize();
    }
}