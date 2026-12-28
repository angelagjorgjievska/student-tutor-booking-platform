package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.model.exceptions.BadRequestException;
import mk.ukim.finki.tutorapp.model.exceptions.ResourceNotFoundException;
import mk.ukim.finki.tutorapp.service.LessonMaterialFileStorageService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class LocalLessonMaterialFileStorageService implements LessonMaterialFileStorageService {

    private static final long MAX_FILE_SIZE_BYTES = 10 * 1024 * 1024;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "doc", "docx");

    private final Path uploadDirectory;

    //Path.of(uploadDirectory) go pretvora String во Path.
    //toAbsolutePath() го pravi celosen path
    public LocalLessonMaterialFileStorageService(
            @Value("${app.upload.materials-dir:uploads/materials}") String uploadDirectory) {
        this.uploadDirectory = Path.of(uploadDirectory).toAbsolutePath().normalize();
    }

    @Override
    public StoredFile save(MultipartFile file) {
        validate(file);

        String originalFileName = cleanOriginalFileName(file);
        String extension = extensionOf(originalFileName);
        String storedFileName = UUID.randomUUID() + "." + extension;
        Path target = uploadDirectory.resolve(storedFileName).normalize();

        if (!target.startsWith(uploadDirectory)) {
            throw new BadRequestException("Invalid file path");
        }

        try (var input = file.getInputStream()) {
            Files.createDirectories(uploadDirectory);
            Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
            return new StoredFile(storedFileName, originalFileName);
        } catch (IOException ex) {
            throw new BadRequestException("Could not store uploaded file");
        }
    }

    @Override
    public Resource load(String storedFileName) {
        Path file = uploadDirectory.resolve(storedFileName).normalize();
        if (!file.startsWith(uploadDirectory) || !Files.exists(file)) {
            throw new ResourceNotFoundException("Lesson material file not found");
        }

        try {
            return new UrlResource(file.toUri());
        } catch (MalformedURLException ex) {
            throw new ResourceNotFoundException("Lesson material file not found");
        }
    }

    @Override
    public void delete(String storedFileName) {
        if (storedFileName == null || storedFileName.isBlank()) {
            return;
        }

        Path file = uploadDirectory.resolve(storedFileName).normalize();
        if (!file.startsWith(uploadDirectory)) {
            return;
        }

        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
            // Deleting the database row is still allowed if the file is already gone or locked.
        }
    }

    private void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("File is required");
        }

        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new BadRequestException("File size must be 10MB or less");
        }

        String extension = extensionOf(cleanOriginalFileName(file));
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BadRequestException("Only PDF, DOC, and DOCX files are allowed");
        }
    }

    private String cleanOriginalFileName(MultipartFile file) {
        String fileName = StringUtils.cleanPath(file.getOriginalFilename() == null ? "" : file.getOriginalFilename());
        if (fileName.isBlank() || fileName.contains("..")) {
            throw new BadRequestException("Invalid file name");
        }
        return fileName;
    }

    private String extensionOf(String fileName) {
        int lastDot = fileName.lastIndexOf('.');
        if (lastDot < 0 || lastDot == fileName.length() - 1) {
            throw new BadRequestException("File extension is required");
        }
        return fileName.substring(lastDot + 1).toLowerCase(Locale.ROOT);
    }
}
