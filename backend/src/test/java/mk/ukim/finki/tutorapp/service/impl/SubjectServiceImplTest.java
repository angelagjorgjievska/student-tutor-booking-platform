package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.model.Subject;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.SubjectRequest;
import mk.ukim.finki.tutorapp.model.dto.SubjectResponse;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.model.enumerations.SubjectStatus;
import mk.ukim.finki.tutorapp.model.exceptions.ConflictException;
import mk.ukim.finki.tutorapp.repository.SubjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SubjectServiceImplTest {

    @Test
    void deletingReferencedSubjectReturnsConflict() {
        Subject subject = new Subject();
        subject.setId(42L);
        when(subjectRepository.findById(42L)).thenReturn(Optional.of(subject));
        org.mockito.Mockito.doThrow(new org.springframework.dao.DataIntegrityViolationException("referenced"))
                .when(subjectRepository).flush();
        assertThatThrownBy(() -> subjectService.deleteSubject(42L))
                .isInstanceOf(ConflictException.class)
                .hasMessage("This subject is used by tutors or bookings and cannot be deleted");
    }

    @Test
    void unusedSubjectCanBeDeleted() {
        Subject subject = new Subject();
        subject.setId(42L);
        when(subjectRepository.findById(42L)).thenReturn(Optional.of(subject));
        subjectService.deleteSubject(42L);
        verify(subjectRepository).delete(subject);
        verify(subjectRepository).flush();
    }

    @Mock
    private SubjectRepository subjectRepository;

    private SubjectServiceImpl subjectService;

    @BeforeEach
    void setUp() {
        subjectService = new SubjectServiceImpl(subjectRepository);
    }

    @Test
    void proposeSubjectStoresProposalReason() {
        User tutor = User.builder()
                .id(5L)
                .username("ana_tutor")
                .email("ana@example.com")
                .password("encoded")
                .role(Role.TUTOR)
                .build();
        SubjectRequest request = new SubjectRequest();
        request.setName("  Algorithms   ");
        request.setProposalReason("  Needed for Computer Science students.  ");

        when(subjectRepository.findByNameIgnoreCase("Algorithms")).thenReturn(Optional.empty());
        when(subjectRepository.save(any(Subject.class))).thenAnswer(invocation -> {
            Subject subject = invocation.getArgument(0);
            subject.setId(10L);
            return subject;
        });

        SubjectResponse response = subjectService.proposeSubject(tutor, request);

        assertThat(response.getId()).isEqualTo(10L);
        assertThat(response.getName()).isEqualTo("Algorithms");
        assertThat(response.getStatus()).isEqualTo(SubjectStatus.PENDING);
        assertThat(response.getProposedByUserId()).isEqualTo(tutor.getId());
        assertThat(response.getProposedByEmail()).isEqualTo(tutor.getEmail());
        assertThat(response.getProposalReason()).isEqualTo("Needed for Computer Science students.");
    }

    @Test
    void duplicatePendingSubjectExplainsThatApprovalIsAlreadyAwaited() {
        Subject existing = new Subject();
        existing.setName("Machine Learning");
        existing.setStatus(SubjectStatus.PENDING);
        SubjectRequest request = new SubjectRequest();
        request.setName("  Machine   Learning  ");

        when(subjectRepository.findByNameIgnoreCase("Machine Learning"))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> subjectService.proposeSubject(new User(), request))
                .isInstanceOf(ConflictException.class)
                .hasMessage("A request for this subject is already awaiting administrator approval.");

        verify(subjectRepository, never()).save(any(Subject.class));
    }

    @ParameterizedTest
    @EnumSource(value = SubjectStatus.class, names = {"APPROVED", "REJECTED"})
    void otherExistingStatusesKeepTheAlreadyExistsMessage(SubjectStatus status) {
        Subject existing = new Subject();
        existing.setName("Mathematics");
        existing.setStatus(status);
        SubjectRequest request = new SubjectRequest();
        request.setName("Mathematics");

        when(subjectRepository.findByNameIgnoreCase("Mathematics"))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> subjectService.proposeSubject(new User(), request))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Subject already exists.");

        verify(subjectRepository, never()).save(any(Subject.class));
    }
}
