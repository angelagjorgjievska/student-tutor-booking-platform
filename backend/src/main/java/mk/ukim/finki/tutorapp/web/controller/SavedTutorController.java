package mk.ukim.finki.tutorapp.web.controller;

import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.TutorProfileResponse;
import mk.ukim.finki.tutorapp.service.SavedTutorService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/saved-tutors")
@RequiredArgsConstructor
@PreAuthorize("hasRole('STUDENT')")
public class SavedTutorController {

    private final SavedTutorService savedTutorService;

    @GetMapping
    public List<TutorProfileResponse> getSavedTutors(
            @AuthenticationPrincipal(expression = "user") User user
    ) {
        return savedTutorService.getSavedTutors(user);
    }

    @GetMapping("/{tutorId}/status")
    public boolean isTutorSaved(
            @AuthenticationPrincipal(expression = "user") User user,
            @PathVariable Long tutorId
    ) {
        return savedTutorService.isTutorSaved(user, tutorId);
    }

    @PutMapping("/{tutorId}")
    public ResponseEntity<Void> saveTutor(
            @AuthenticationPrincipal(expression = "user") User user,
            @PathVariable Long tutorId
    ) {
        savedTutorService.saveTutor(user, tutorId);

        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{tutorId}")
    public ResponseEntity<Void> removeTutor(
            @AuthenticationPrincipal(expression = "user") User user,
            @PathVariable Long tutorId
    ) {
        savedTutorService.removeTutor(user, tutorId);

        return ResponseEntity.noContent().build();
    }
}