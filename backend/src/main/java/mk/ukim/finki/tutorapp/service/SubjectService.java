package mk.ukim.finki.tutorapp.service;

import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.SubjectRequest;
import mk.ukim.finki.tutorapp.model.dto.SubjectResponse;
import mk.ukim.finki.tutorapp.model.dto.SubjectReviewRequest;

import java.util.List;

public interface SubjectService {
    SubjectResponse createSubject(SubjectRequest request);

    SubjectResponse proposeSubject(User user, SubjectRequest request);

    List<SubjectResponse> getAllSubjects();

    List<SubjectResponse> getPendingSubjects();

    SubjectResponse updateSubject(Long id, SubjectRequest request);

    SubjectResponse approveSubject(User admin, Long id, SubjectReviewRequest request);

    SubjectResponse rejectSubject(User admin, Long id, SubjectReviewRequest request);

    void deleteSubject(Long id);

    List<SubjectResponse> getMySubjectRequests(User user);

    List<SubjectResponse> getSubjectRequests();
}
