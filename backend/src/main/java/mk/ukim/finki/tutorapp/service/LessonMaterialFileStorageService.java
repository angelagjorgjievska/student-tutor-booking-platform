package mk.ukim.finki.tutorapp.service;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

public interface LessonMaterialFileStorageService {
    StoredFile save(MultipartFile file);

    Resource load(String storedFileName);

    void delete(String storedFileName);

    record StoredFile(String storedFileName, String originalFileName) {
    }
}
