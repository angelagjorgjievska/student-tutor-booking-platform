package mk.ukim.finki.tutorapp.web.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.LessonMaterialRequest;
import mk.ukim.finki.tutorapp.model.dto.LessonMaterialResponse;
import mk.ukim.finki.tutorapp.model.dto.StudentLessonMaterialsResponse;
import mk.ukim.finki.tutorapp.model.dto.TutorLessonMaterialsResponse;
import mk.ukim.finki.tutorapp.service.LessonMaterialService;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class LessonMaterialController {

    private final LessonMaterialService lessonMaterialService;

    @PostMapping("/bookings/{bookingId}/materials")
    @PreAuthorize("hasRole('TUTOR')")
    public ResponseEntity<LessonMaterialResponse> createMaterial(
            @AuthenticationPrincipal(expression = "user") User user,
            @PathVariable Long bookingId,
            @Valid @RequestBody LessonMaterialRequest request) {
        return ResponseEntity.status(201).body(lessonMaterialService.createMaterial(user, bookingId, request));
    }

    @PostMapping(value = "/bookings/{bookingId}/materials/file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('TUTOR')")
    public ResponseEntity<LessonMaterialResponse> uploadFileMaterial(
            @AuthenticationPrincipal(expression = "user") User user,
            @PathVariable Long bookingId,
            @RequestParam String title,
            @RequestParam MultipartFile file) {
        return ResponseEntity.status(201).body(lessonMaterialService.uploadFileMaterial(user, bookingId, title, file));
    }

    @GetMapping("/bookings/{bookingId}/materials")
    public List<LessonMaterialResponse> getBookingMaterials(
            @AuthenticationPrincipal(expression = "user") User user,
            @PathVariable Long bookingId) {
        return lessonMaterialService.getBookingMaterials(user, bookingId);
    }

    @GetMapping("/student/materials")
    @PreAuthorize("hasRole('STUDENT')")
    public List<StudentLessonMaterialsResponse> getStudentMaterials(
            @AuthenticationPrincipal(expression = "user") User user) {

        return lessonMaterialService.getStudentMaterials(user);
    }

    @GetMapping("/lesson-materials/{id}/file")
    public ResponseEntity<Resource> getMaterialFile(@AuthenticationPrincipal(expression = "user") User user,
                                                    @PathVariable Long id) {
        LessonMaterialService.MaterialFile materialFile = lessonMaterialService.getMaterialFile(user, id);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(materialFile.originalFileName())
                        .build()
                        .toString())
                .body(materialFile.resource());
    }

    @DeleteMapping("/lesson-materials/{id}")
    @PreAuthorize("hasRole('TUTOR')")
    public ResponseEntity<Void> deleteMaterial(@AuthenticationPrincipal(expression = "user") User user,
                                               @PathVariable Long id) {
        lessonMaterialService.deleteMaterial(user, id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/tutor/materials")
    @PreAuthorize("hasRole('TUTOR')")
    public List<TutorLessonMaterialsResponse> getTutorMaterials(@AuthenticationPrincipal(expression = "user") User user) {
        return lessonMaterialService.getTutorMaterials(user);
    }
}
