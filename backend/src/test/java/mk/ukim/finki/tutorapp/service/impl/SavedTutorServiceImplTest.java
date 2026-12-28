package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.model.SavedTutor;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.TutorProfileResponse;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.repository.SavedTutorRepository;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import mk.ukim.finki.tutorapp.service.TutorService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SavedTutorServiceImplTest {
    @Mock private SavedTutorRepository savedTutorRepository;
    @Mock private TutorProfileRepository tutorProfileRepository;
    @Mock private TutorService tutorService;
    @InjectMocks private SavedTutorServiceImpl service;

    @Test
    void loadsSavedTutorsInSavedOrderWithOneBatchCall() {
        User student = User.builder().id(10L).role(Role.STUDENT).build();
        SavedTutor newest = savedTutor(3L);
        SavedTutor oldest = savedTutor(2L);
        TutorProfileResponse first = TutorProfileResponse.builder().id(3L).build();
        TutorProfileResponse second = TutorProfileResponse.builder().id(2L).build();
        when(savedTutorRepository.findAllByStudent_IdOrderByCreatedAtDesc(10L))
                .thenReturn(List.of(newest, oldest));
        when(tutorService.getTutorProfilesByIds(List.of(3L, 2L))).thenReturn(List.of(first, second));

        assertThat(service.getSavedTutors(student)).containsExactly(first, second);
        verify(tutorService).getTutorProfilesByIds(List.of(3L, 2L));
    }

    private SavedTutor savedTutor(Long id) {
        TutorProfile profile = new TutorProfile();
        profile.setId(id);
        SavedTutor saved = new SavedTutor();
        saved.setTutor(profile);
        return saved;
    }
}
