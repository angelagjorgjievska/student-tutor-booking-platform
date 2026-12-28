package mk.ukim.finki.tutorapp.web.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.*;
import mk.ukim.finki.tutorapp.service.ProfileImageStorageService;
import mk.ukim.finki.tutorapp.service.TutorProfileImageService;
import mk.ukim.finki.tutorapp.service.TutorService;
import mk.ukim.finki.tutorapp.service.TutorSubjectService;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.format.annotation.DateTimeFormat;
import mk.ukim.finki.tutorapp.model.dto.TutorSubjectPriceRequest;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/tutors")
@RequiredArgsConstructor
public class TutorController {
    private final TutorService tutorService;
    private final TutorSubjectService tutorSubjectService;
    private final TutorProfileImageService tutorProfileImageService;
    private final ProfileImageStorageService profileImageStorageService;


    @PostMapping
    @PreAuthorize("hasRole('TUTOR')")
    public ResponseEntity<TutorProfileResponse> createTutorProfile(@AuthenticationPrincipal(expression = "user") User user,
                                                                   @Valid @RequestBody TutorProfileRequest request){
        return ResponseEntity.status(201).body(tutorService.createTutorProfile(user, request));
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('TUTOR')")
    public TutorProfileResponse getMyProfile(@AuthenticationPrincipal(expression = "user") User user) {
        return tutorService.getMyProfile(user);
    }

    @GetMapping("/{userId}")
    public TutorProfileResponse getTutorProfile(@PathVariable Long userId) {
        return tutorService.getTutorProfileByUserId(userId);
    }

    @GetMapping
    public PageResponse<TutorProfileResponse> getTutors(@RequestParam(required = false) Long subjectId,
                                                        @RequestParam(required = false) String search,
                                                        @RequestParam(required = false) BigDecimal minPrice,
                                                        @RequestParam(required = false) BigDecimal maxPrice,
                                                        @RequestParam(required = false) Double minRating,
                                                        @RequestParam(required = false) LocalDate availabilityDate,
                                                        @RequestParam(required = false) LocalDate availabilityFrom,
                                                        @RequestParam(required = false) LocalDate availabilityTo,
                                                        @RequestParam(required = false)
                                                            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                                            List<LocalDate> availabilityDates,
                                                        @RequestParam(defaultValue = "0") int page,
                                                        @RequestParam(defaultValue = "10") int size,
                                                        @RequestParam(defaultValue = "topRated") String sort){
        return tutorService.searchTutors(
                subjectId,
                search,
                minPrice,
                maxPrice,
                minRating,
                availabilityDate,
                availabilityFrom,
                availabilityTo,
                availabilityDates,
                page,
                size,
                sort
        );
    }

    @GetMapping("/featured")
    public List<TutorProfileResponse> getFeaturedTutors() {
        return tutorService.getFeaturedTutors();
    }

    @PutMapping
    @PreAuthorize("hasRole('TUTOR')")
    public TutorProfileResponse updateProfile(
            @AuthenticationPrincipal(expression = "user") User user,
            @Valid @RequestBody TutorProfileRequest request) {

        return tutorService.updateTutorProfile(user, request);
    }

    @PostMapping("/me/subjects")
    @PreAuthorize("hasRole('TUTOR')")
    public ResponseEntity<TutorSubjectResponse> addSubjectToTutor(@AuthenticationPrincipal(expression = "user") User user,
                                                                  @Valid @RequestBody TutorSubjectRequest request) {
        return ResponseEntity.status(201).body(tutorSubjectService.addSubjectToTutor(user, request));
    }

    @GetMapping("/me/subjects")
    @PreAuthorize("hasRole('TUTOR')")
    public List<TutorSubjectResponse> getMySubjects(@AuthenticationPrincipal(expression = "user") User user) {
        return tutorSubjectService.getMySubjects(user);
    }

    @PutMapping("/me/subjects/{subjectId}/price")
    @PreAuthorize("hasRole('TUTOR')")
    public TutorSubjectResponse updateSubjectPrice(
            @AuthenticationPrincipal(expression = "user") User user,
            @PathVariable Long subjectId,
            @Valid @RequestBody TutorSubjectPriceRequest request){
        return tutorSubjectService.updateSubjectPrice(
                user,
                subjectId,
                request
        );
    }

    @DeleteMapping("/me/subjects/{subjectId}")
    @PreAuthorize("hasRole('TUTOR')")
    public ResponseEntity<Void> removeSubject(@AuthenticationPrincipal(expression = "user") User user,
                                              @PathVariable Long subjectId) {
        tutorSubjectService.removeSubject(user, subjectId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/me/profile-image",
                 consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('TUTOR')")
    public ProfileImageResponse uploadProfileImage(@AuthenticationPrincipal(expression = "user") User user,
                                                   @RequestParam("file") MultipartFile file) {
        String imageBaseUrl = ServletUriComponentsBuilder
                .fromCurrentContextPath()
                .path("/api/tutors/profile-images/")
                .toUriString();

        String imageUrl = tutorProfileImageService.upload(
                user,
                file,
                imageBaseUrl
        );

        return new ProfileImageResponse(imageUrl);
    }

    @GetMapping("/profile-images/{fileName}")
    public ResponseEntity<Resource> getProfileImage(@PathVariable String fileName) {
        Resource image = profileImageStorageService.load(fileName);

        MediaType contentType = fileName.endsWith(".png")
                ? MediaType.IMAGE_PNG
                : MediaType.IMAGE_JPEG;

        return ResponseEntity.ok()
                .contentType(contentType)
                .body(image);
    }
}
