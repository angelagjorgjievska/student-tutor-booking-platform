package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.model.Subject;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.TutorSubject;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.TutorSubjectPriceRequest;
import mk.ukim.finki.tutorapp.model.dto.TutorSubjectRequest;
import mk.ukim.finki.tutorapp.model.dto.TutorSubjectResponse;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.model.enumerations.SubjectStatus;
import mk.ukim.finki.tutorapp.model.exceptions.BadRequestException;
import mk.ukim.finki.tutorapp.model.exceptions.ConflictException;
import mk.ukim.finki.tutorapp.model.exceptions.ResourceNotFoundException;
import mk.ukim.finki.tutorapp.repository.SubjectRepository;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import mk.ukim.finki.tutorapp.repository.TutorSubjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TutorSubjectServiceImplTest {

    @Mock
    private TutorSubjectRepository tutorSubjectRepository;

    @Mock
    private TutorProfileRepository tutorProfileRepository;

    @Mock
    private SubjectRepository subjectRepository;

    private TutorSubjectServiceImpl tutorSubjectService;

    @BeforeEach
    void setUp() {
        tutorSubjectService = new TutorSubjectServiceImpl(
                tutorSubjectRepository,
                tutorProfileRepository,
                subjectRepository
        );
    }

    @Test
    void addSubjectToTutorCreatesTutorSubject() {
        User tutorUser = user(20L);
        TutorProfile profile = tutorProfile(2L, tutorUser);
        Subject subject = subject(5L, "Mathematics");
        TutorSubjectRequest request = tutorSubjectRequest(subject.getId(), 900.0);

        when(tutorProfileRepository.findByUser_Id(tutorUser.getId())).thenReturn(Optional.of(profile));
        when(subjectRepository.findById(subject.getId())).thenReturn(Optional.of(subject));
        when(tutorSubjectRepository.existsByTutorProfile_IdAndSubject_Id(profile.getId(), subject.getId())).thenReturn(false);
        when(tutorSubjectRepository.save(any(TutorSubject.class))).thenAnswer(invocation -> {
            TutorSubject tutorSubject = invocation.getArgument(0);
            tutorSubject.setId(9L);
            return tutorSubject;
        });

        TutorSubjectResponse response = tutorSubjectService.addSubjectToTutor(tutorUser, request);

        assertThat(response.getId()).isEqualTo(9L);
        assertThat(response.getSubjectId()).isEqualTo(subject.getId());
        assertThat(response.getSubjectName()).isEqualTo("Mathematics");
        assertThat(response.getPrice()).isEqualByComparingTo(BigDecimal.valueOf(900.0));
    }

    @Test
    void addSubjectToTutorRejectsDuplicateSubject() {
        User tutorUser = user(20L);
        TutorProfile profile = tutorProfile(2L, tutorUser);
        Subject subject = subject(5L, "Mathematics");

        when(tutorProfileRepository.findByUser_Id(tutorUser.getId())).thenReturn(Optional.of(profile));
        when(subjectRepository.findById(subject.getId())).thenReturn(Optional.of(subject));
        when(tutorSubjectRepository.existsByTutorProfile_IdAndSubject_Id(profile.getId(), subject.getId())).thenReturn(true);

        assertThatThrownBy(() -> tutorSubjectService.addSubjectToTutor(tutorUser, tutorSubjectRequest(subject.getId(), 900.0)))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Subject already added for this tutor");

        verify(tutorSubjectRepository, never()).save(any());
    }

    @Test
    void addSubjectToTutorRejectsPendingSubject() {
        User tutorUser = user(20L);
        TutorProfile profile = tutorProfile(2L, tutorUser);
        Subject subject = subject(5L, "Mathematics");
        subject.setStatus(SubjectStatus.PENDING);

        when(tutorProfileRepository.findByUser_Id(tutorUser.getId())).thenReturn(Optional.of(profile));
        when(subjectRepository.findById(subject.getId())).thenReturn(Optional.of(subject));

        assertThatThrownBy(() -> tutorSubjectService.addSubjectToTutor(tutorUser, tutorSubjectRequest(subject.getId(), 900.0)))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Only approved subjects can be added to tutor profile");

        verify(tutorSubjectRepository, never()).existsByTutorProfile_IdAndSubject_Id(any(), any());
        verify(tutorSubjectRepository, never()).save(any());
    }

    @Test
    void addSubjectToTutorRequiresTutorProfile() {
        User tutorUser = user(20L);

        when(tutorProfileRepository.findByUser_Id(tutorUser.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> tutorSubjectService.addSubjectToTutor(tutorUser, tutorSubjectRequest(5L, 900.0)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Tutor profile not found");

        verify(subjectRepository, never()).findById(any());
        verify(tutorSubjectRepository, never()).save(any());
    }

    @Test
    void getMySubjectsReturnsOnlyAuthenticatedTutorSubjects() {
        User tutorUser = user(20L);
        TutorProfile profile = tutorProfile(2L, tutorUser);
        TutorSubject tutorSubject = tutorSubject(9L, profile, subject(5L, "Physics"), 700.0);

        when(tutorProfileRepository.findByUser_Id(tutorUser.getId())).thenReturn(Optional.of(profile));
        when(tutorSubjectRepository.findAllByTutorProfile_Id(profile.getId())).thenReturn(List.of(tutorSubject));

        List<TutorSubjectResponse> response = tutorSubjectService.getMySubjects(tutorUser);

        assertThat(response).hasSize(1);
        assertThat(response.get(0).getSubjectName()).isEqualTo("Physics");
        assertThat(response.get(0).getPrice()).isEqualByComparingTo(BigDecimal.valueOf(700.0));
    }

    @Test
    void removeSubjectDeletesOnlyAuthenticatedTutorSubject() {
        User tutorUser = user(20L);
        TutorProfile profile = tutorProfile(2L, tutorUser);
        TutorSubject tutorSubject = tutorSubject(9L, profile, subject(5L, "Physics"), 700.0);

        when(tutorProfileRepository.findByUser_Id(tutorUser.getId())).thenReturn(Optional.of(profile));
        when(tutorSubjectRepository.findByTutorProfile_IdAndSubject_Id(profile.getId(), 5L)).thenReturn(Optional.of(tutorSubject));

        tutorSubjectService.removeSubject(tutorUser, 5L);

        verify(tutorSubjectRepository).delete(tutorSubject);
    }

    @Test
    void updateSubjectPriceUpdatesExistingSubjectForAuthenticatedTutor() {
        User tutorUser = user(20L);
        TutorProfile profile = tutorProfile(2L, tutorUser);
        Subject subject = subject(5L, "Mathematics");
        TutorSubject tutorSubject = tutorSubject(9L, profile, subject, 20.0);
        TutorSubjectPriceRequest request = new TutorSubjectPriceRequest();
        request.setPrice(new BigDecimal("25.50"));

        when(tutorProfileRepository.findByUser_Id(tutorUser.getId())).thenReturn(Optional.of(profile));
        when(tutorSubjectRepository.findByTutorProfile_IdAndSubject_Id(profile.getId(), subject.getId()))
                .thenReturn(Optional.of(tutorSubject));

        TutorSubjectResponse response = tutorSubjectService.updateSubjectPrice(tutorUser, subject.getId(), request);

        assertThat(response.getId()).isEqualTo(9L);
        assertThat(response.getSubjectId()).isEqualTo(5L);
        assertThat(response.getSubjectName()).isEqualTo("Mathematics");
        assertThat(response.getPrice()).isEqualByComparingTo("25.50");
        assertThat(tutorSubject.getTutorProfile()).isSameAs(profile);
        assertThat(tutorSubject.getSubject()).isSameAs(subject);
        verify(tutorSubjectRepository).save(tutorSubject);
    }

    @Test
    void updateSubjectPriceRequiresTutorProfile() {
        User tutorUser = user(20L);
        TutorSubjectPriceRequest request = new TutorSubjectPriceRequest();
        request.setPrice(new BigDecimal("25.00"));

        when(tutorProfileRepository.findByUser_Id(tutorUser.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> tutorSubjectService.updateSubjectPrice(tutorUser, 5L, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Tutor profile not found");

        verify(tutorSubjectRepository, never()).findByTutorProfile_IdAndSubject_Id(any(), any());
        verify(tutorSubjectRepository, never()).save(any());
    }

    @Test
    void updateSubjectPriceRejectsSubjectNotAssignedToAuthenticatedTutor() {
        User tutorUser = user(20L);
        TutorProfile profile = tutorProfile(2L, tutorUser);
        TutorSubjectPriceRequest request = new TutorSubjectPriceRequest();
        request.setPrice(new BigDecimal("25.00"));

        when(tutorProfileRepository.findByUser_Id(tutorUser.getId())).thenReturn(Optional.of(profile));
        when(tutorSubjectRepository.findByTutorProfile_IdAndSubject_Id(profile.getId(), 5L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> tutorSubjectService.updateSubjectPrice(tutorUser, 5L, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Tutor subject not found");

        verify(tutorSubjectRepository, never()).save(any());
    }

    private TutorSubjectRequest tutorSubjectRequest(Long subjectId, Double price) {
        TutorSubjectRequest request = new TutorSubjectRequest();
        request.setSubjectId(subjectId);
        request.setPrice(BigDecimal.valueOf(price));
        return request;
    }

    private TutorSubject tutorSubject(Long id, TutorProfile tutorProfile, Subject subject, Double price) {
        TutorSubject tutorSubject = new TutorSubject();
        tutorSubject.setId(id);
        tutorSubject.setTutorProfile(tutorProfile);
        tutorSubject.setSubject(subject);
        tutorSubject.setPrice(BigDecimal.valueOf(price));
        return tutorSubject;
    }

    private TutorProfile tutorProfile(Long id, User user) {
        TutorProfile tutor = new TutorProfile();
        tutor.setId(id);
        tutor.setUser(user);
        return tutor;
    }

    private Subject subject(Long id, String name) {
        Subject subject = new Subject();
        subject.setId(id);
        subject.setName(name);
        subject.setStatus(SubjectStatus.APPROVED);
        return subject;
    }

    private User user(Long id) {
        return User.builder()
                .id(id)
                .username("tutor" + id)
                .email("tutor" + id + "@example.com")
                .password("encoded")
                .role(Role.TUTOR)
                .build();
    }
}
