package mk.ukim.finki.tutorapp.web.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.SubjectRequest;
import mk.ukim.finki.tutorapp.model.dto.SubjectResponse;
import mk.ukim.finki.tutorapp.model.dto.SubjectReviewRequest;
import mk.ukim.finki.tutorapp.service.SubjectService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/subjects")
@RequiredArgsConstructor
public class SubjectController {

    private final SubjectService subjectService;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SubjectResponse> create(@Valid @RequestBody SubjectRequest request) {
        return ResponseEntity.status(201).body(subjectService.createSubject(request));
    }

    @PostMapping("/propose")
    @PreAuthorize("hasRole('TUTOR')")
    public ResponseEntity<SubjectResponse> propose(@AuthenticationPrincipal(expression = "user") User user,
                                                   @Valid @RequestBody SubjectRequest request) {
        return ResponseEntity.status(201).body(subjectService.proposeSubject(user, request));
    }

    @GetMapping
    public List<SubjectResponse> getAll() {
        return subjectService.getAllSubjects();
    }

    @GetMapping("/pending")
    @PreAuthorize("hasRole('ADMIN')")
    public List<SubjectResponse> getPendingSubjects() {
        return subjectService.getPendingSubjects();
    }

    @GetMapping("/requests")
    @PreAuthorize("hasRole('ADMIN')")
    public List<SubjectResponse> getSubjectRequests() {
        return subjectService.getSubjectRequests();
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public SubjectResponse update(@PathVariable Long id,
                                  @Valid @RequestBody SubjectRequest request) {
        return subjectService.updateSubject(id, request);
    }

    @PutMapping("/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public SubjectResponse approve(@AuthenticationPrincipal(expression = "user") User admin,
                                   @PathVariable Long id,
                                   @Valid @RequestBody(required = false) SubjectReviewRequest request) {
        return subjectService.approveSubject(admin, id, request);
    }

    @PutMapping("/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public SubjectResponse reject(@AuthenticationPrincipal(expression = "user") User admin,
                                  @PathVariable Long id,
                                  @Valid @RequestBody(required = false) SubjectReviewRequest request) {
        return subjectService.rejectSubject(admin, id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        subjectService.deleteSubject(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/my-requests")
    @PreAuthorize("hasRole('TUTOR')")
    public List<SubjectResponse> getMyRequests(@AuthenticationPrincipal(expression = "user") User user){
        return subjectService.getMySubjectRequests(user);
    }
}
