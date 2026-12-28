package mk.ukim.finki.tutorapp.service.impl;

import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.SavedTutor;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.TutorProfileResponse;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.model.exceptions.ResourceNotFoundException;
import mk.ukim.finki.tutorapp.repository.SavedTutorRepository;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import mk.ukim.finki.tutorapp.service.SavedTutorService;
import mk.ukim.finki.tutorapp.service.TutorService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SavedTutorServiceImpl implements SavedTutorService {

    private final SavedTutorRepository savedTutorRepository;
    private final TutorProfileRepository tutorProfileRepository;
    private final TutorService tutorService;

    @Override
    public List<TutorProfileResponse> getSavedTutors(User user) {
        ensureStudent(user);

        List<Long> tutorIds = savedTutorRepository
                .findAllByStudent_IdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(SavedTutor::getTutor)
                .map(TutorProfile::getId)
                .toList();
        return tutorService.getTutorProfilesByIds(tutorIds);
    }

    @Override
    @Transactional
    public void saveTutor(User user, Long tutorId) {
        ensureStudent(user);

        if (!tutorProfileRepository.existsById(tutorId)) {
            throw new ResourceNotFoundException("Tutor not found");
        }

        savedTutorRepository.insertIfAbsent(user.getId(), tutorId);
    }

    @Override
    @Transactional
    public void removeTutor(User user, Long tutorId) {
        ensureStudent(user);

        savedTutorRepository.deleteByStudent_IdAndTutor_Id(
                user.getId(),
                tutorId
        );
    }

    @Override
    public boolean isTutorSaved(User user, Long tutorId) {
        ensureStudent(user);

        return savedTutorRepository.existsByStudent_IdAndTutor_Id(
                user.getId(),
                tutorId
        );
    }

    private void ensureStudent(User user) {
        if (user == null || user.getRole() != Role.STUDENT) {
            throw new AccessDeniedException(
                    "Only students can manage saved tutors"
            );
        }
    }
}
