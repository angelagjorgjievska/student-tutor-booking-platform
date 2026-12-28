package mk.ukim.finki.tutorapp.service;

import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.TutorSubjectPriceRequest;
import mk.ukim.finki.tutorapp.model.dto.TutorSubjectRequest;
import mk.ukim.finki.tutorapp.model.dto.TutorSubjectResponse;

import java.util.List;

public interface TutorSubjectService {

    TutorSubjectResponse addSubjectToTutor(User user, TutorSubjectRequest request);

    List<TutorSubjectResponse> getMySubjects(User user);

    void removeSubject(User user, Long subjectId);

    TutorSubjectResponse updateSubjectPrice(User user, Long subjectId, TutorSubjectPriceRequest request);
}