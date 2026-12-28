package mk.ukim.finki.tutorapp.service;

import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.TutorProfileResponse;

import java.util.List;

public interface SavedTutorService {

    List<TutorProfileResponse> getSavedTutors(User user);

    void saveTutor(User user, Long tutorId);

    void removeTutor(User user, Long tutorId);

    boolean isTutorSaved(User user, Long tutorId);
}