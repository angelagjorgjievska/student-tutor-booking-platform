package mk.ukim.finki.tutorapp.service;

import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.LessonMaterialRequest;
import mk.ukim.finki.tutorapp.model.dto.LessonMaterialResponse;
import mk.ukim.finki.tutorapp.model.dto.StudentLessonMaterialsResponse;
import mk.ukim.finki.tutorapp.model.dto.TutorLessonMaterialsResponse;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface LessonMaterialService {
    LessonMaterialResponse createMaterial(User user, Long bookingId, LessonMaterialRequest request);

    LessonMaterialResponse uploadFileMaterial(User user, Long bookingId, String title, MultipartFile file);

    List<LessonMaterialResponse> getBookingMaterials(User user, Long bookingId);

    List<StudentLessonMaterialsResponse> getStudentMaterials(User user);

    MaterialFile getMaterialFile(User user, Long materialId);

    void deleteMaterial(User user, Long materialId);

    record MaterialFile(Resource resource, String originalFileName) {
    }

    List<TutorLessonMaterialsResponse> getTutorMaterials(User user);
}
