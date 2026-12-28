package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.model.Booking;
import mk.ukim.finki.tutorapp.model.LessonMaterial;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.LessonMaterialRequest;
import mk.ukim.finki.tutorapp.model.dto.LessonMaterialResponse;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.LessonMaterialType;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.model.exceptions.BadRequestException;
import mk.ukim.finki.tutorapp.repository.BookingRepository;
import mk.ukim.finki.tutorapp.repository.LessonMaterialRepository;
import mk.ukim.finki.tutorapp.service.LessonMaterialFileStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LessonMaterialServiceImplTest {

    @ParameterizedTest
    @ValueSource(ints = {TransactionSynchronization.STATUS_COMMITTED, TransactionSynchronization.STATUS_ROLLED_BACK})
    void uploadedFileIsRemovedOnlyOnRollback(int completionStatus) {
        User tutorUser = user(10L, Role.TUTOR);
        Booking booking = booking(7L, tutorProfile(3L, tutorUser), user(20L, Role.STUDENT), BookingStatus.BOOKED);
        MockMultipartFile file = new MockMultipartFile("file", "notes.pdf", "application/pdf", new byte[]{1});
        when(bookingRepository.findById(7L)).thenReturn(Optional.of(booking));
        when(fileStorageService.save(file)).thenReturn(
                new LessonMaterialFileStorageService.StoredFile("stored.pdf", "notes.pdf"));
        when(materialRepository.save(any(LessonMaterial.class))).thenAnswer(invocation -> {
            LessonMaterial saved = invocation.getArgument(0);
            saved.setId(11L);
            return saved;
        });
        TransactionSynchronizationManager.initSynchronization();
        try {
            lessonMaterialService.uploadFileMaterial(tutorUser, 7L, "Notes", file);
            verify(fileStorageService, never()).delete(any());
            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(callback -> callback.afterCompletion(completionStatus));
            if (completionStatus == TransactionSynchronization.STATUS_COMMITTED) {
                verify(fileStorageService, never()).delete(any());
            } else {
                verify(fileStorageService).delete("stored.pdf");
            }
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {TransactionSynchronization.STATUS_COMMITTED, TransactionSynchronization.STATUS_ROLLED_BACK})
    void deletingMaterialRemovesFileOnlyAfterCommit(int completionStatus) {
        User tutorUser = user(10L, Role.TUTOR);
        Booking booking = booking(7L, tutorProfile(3L, tutorUser), user(20L, Role.STUDENT), BookingStatus.COMPLETED);
        LessonMaterial material = material(11L, booking, LessonMaterialType.FILE, "Notes", null);
        material.setStoredFileName("stored.pdf");
        when(materialRepository.findById(11L)).thenReturn(Optional.of(material));
        TransactionSynchronizationManager.initSynchronization();
        try {
            lessonMaterialService.deleteMaterial(tutorUser, 11L);
            verify(materialRepository).delete(material);
            verify(fileStorageService, never()).delete(any());
            for (TransactionSynchronization callback : TransactionSynchronizationManager.getSynchronizations()) {
                if (completionStatus == TransactionSynchronization.STATUS_COMMITTED) {
                    callback.afterCommit();
                }
                callback.afterCompletion(completionStatus);
            }
            if (completionStatus == TransactionSynchronization.STATUS_COMMITTED) {
                verify(fileStorageService).delete("stored.pdf");
            } else {
                verify(fileStorageService, never()).delete(any());
            }
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Mock
    private LessonMaterialRepository materialRepository;

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private LessonMaterialFileStorageService fileStorageService;

    private LessonMaterialServiceImpl lessonMaterialService;

    @BeforeEach
    void setUp() {
        lessonMaterialService = new LessonMaterialServiceImpl(materialRepository, bookingRepository, fileStorageService);
    }

    @ParameterizedTest
    @EnumSource(value = BookingStatus.class, names = {
            "BOOKED", "COMPLETED"
    })
    void tutorCanCreateTextMaterialForEligibleBooking(BookingStatus status) {
        User tutorUser = user(10L, Role.TUTOR);
        User student = user(20L, Role.STUDENT);
        TutorProfile tutor = tutorProfile(3L, tutorUser);
        Booking booking = booking(7L, tutor, student, status);
        LessonMaterialRequest request = request(LessonMaterialType.TEXT, "Homework", "Solve exercises 1-5", null, null);

        when(bookingRepository.findById(booking.getId())).thenReturn(Optional.of(booking));
        when(materialRepository.save(any(LessonMaterial.class))).thenAnswer(invocation -> {
            LessonMaterial material = invocation.getArgument(0);
            material.setId(11L);
            return material;
        });

        LessonMaterialResponse response = lessonMaterialService.createMaterial(tutorUser, booking.getId(), request);

        assertThat(response.getId()).isEqualTo(11L);
        assertThat(response.getBookingId()).isEqualTo(booking.getId());
        assertThat(response.getTutorId()).isEqualTo(tutor.getId());
        assertThat(response.getStudentId()).isEqualTo(student.getId());
        assertThat(response.getType()).isEqualTo(LessonMaterialType.TEXT);
        assertThat(response.getTitle()).isEqualTo("Homework");
        assertThat(response.getContent()).isEqualTo("Solve exercises 1-5");
    }

    @ParameterizedTest
    @EnumSource(value = BookingStatus.class, names = {"CANCELLED", "NOT_HELD"})
    void createMaterialRejectsIneligibleBookings(BookingStatus status) {
        User tutorUser = user(10L, Role.TUTOR);
        User student = user(20L, Role.STUDENT);
        Booking booking = booking(7L, tutorProfile(3L, tutorUser), student, status);

        when(bookingRepository.findById(booking.getId())).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> lessonMaterialService.createMaterial(
                tutorUser,
                booking.getId(),
                request(LessonMaterialType.TEXT, "Homework", "Read chapter 2", null, null)
        ))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Materials can only be added to booked or completed lessons");

        verify(materialRepository, never()).save(any());
    }

    @Test
    void createMaterialRejectsStudent() {
        User tutorUser = user(10L, Role.TUTOR);
        User student = user(20L, Role.STUDENT);
        Booking booking = booking(7L, tutorProfile(3L, tutorUser), student, BookingStatus.COMPLETED);

        when(bookingRepository.findById(booking.getId())).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> lessonMaterialService.createMaterial(
                student,
                booking.getId(),
                request(LessonMaterialType.TEXT, "Homework", "Read chapter 2", null, null)
        ))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Only the booking tutor can manage lesson materials");

        verify(materialRepository, never()).save(any());
    }

    @Test
    void textMaterialRequiresContent() {
        User tutorUser = user(10L, Role.TUTOR);
        User student = user(20L, Role.STUDENT);
        Booking booking = booking(7L, tutorProfile(3L, tutorUser), student, BookingStatus.COMPLETED);

        when(bookingRepository.findById(booking.getId())).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> lessonMaterialService.createMaterial(
                tutorUser,
                booking.getId(),
                request(LessonMaterialType.TEXT, "Homework", " ", null, null)
        ))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Text material requires content");

        verify(materialRepository, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(BookingStatus.class)
    void studentCanReadExistingMaterialsRegardlessOfBookingStatus(BookingStatus status) {
        User tutorUser = user(10L, Role.TUTOR);
        User student = user(20L, Role.STUDENT);
        TutorProfile tutor = tutorProfile(3L, tutorUser);
        Booking booking = booking(7L, tutor, student, status);
        LessonMaterial material = material(11L, booking, LessonMaterialType.LINK, "Slides", "https://example.com/slides");

        when(bookingRepository.findById(booking.getId())).thenReturn(Optional.of(booking));
        when(materialRepository.findAllByBooking_IdOrderByCreatedAtDesc(booking.getId())).thenReturn(List.of(material));

        List<LessonMaterialResponse> response = lessonMaterialService.getBookingMaterials(student, booking.getId());

        assertThat(response).hasSize(1);
        assertThat(response.get(0).getId()).isEqualTo(material.getId());
        assertThat(response.get(0).getType()).isEqualTo(LessonMaterialType.LINK);
    }

    @Test
    void otherStudentCannotReadMaterials() {
        User tutorUser = user(10L, Role.TUTOR);
        User student = user(20L, Role.STUDENT);
        User otherStudent = user(30L, Role.STUDENT);
        Booking booking = booking(7L, tutorProfile(3L, tutorUser), student, BookingStatus.COMPLETED);

        when(bookingRepository.findById(booking.getId())).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> lessonMaterialService.getBookingMaterials(otherStudent, booking.getId()))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("You are not allowed to access these materials");

        verify(materialRepository, never()).findAllByBooking_IdOrderByCreatedAtDesc(any());
    }

    @ParameterizedTest
    @EnumSource(value = BookingStatus.class, names = {
            "BOOKED", "COMPLETED"
    })
    void tutorCanCreateLinkMaterialForEligibleBooking(BookingStatus status) {
        User tutorUser = user(10L, Role.TUTOR);
        Booking booking = booking(7L, tutorProfile(3L, tutorUser), user(20L, Role.STUDENT), status);
        when(bookingRepository.findById(booking.getId())).thenReturn(Optional.of(booking));
        when(materialRepository.save(any(LessonMaterial.class))).thenAnswer(invocation -> {
            LessonMaterial material = invocation.getArgument(0);
            material.setId(11L);
            return material;
        });

        LessonMaterialResponse response = lessonMaterialService.createMaterial(
                tutorUser, booking.getId(),
                request(LessonMaterialType.LINK, "Preparation", "https://example.com/practice", null, null)
        );

        assertThat(response.getType()).isEqualTo(LessonMaterialType.LINK);
        assertThat(response.getContent()).isEqualTo("https://example.com/practice");
        assertThat(response.getBookingId()).isEqualTo(booking.getId());
    }

    @ParameterizedTest
    @EnumSource(value = BookingStatus.class, names = {
            "BOOKED", "COMPLETED"
    })
    void tutorCanUploadFileForEligibleBooking(BookingStatus status) {
        User tutorUser = user(10L, Role.TUTOR);
        Booking booking = booking(7L, tutorProfile(3L, tutorUser), user(20L, Role.STUDENT), status);
        MockMultipartFile file = new MockMultipartFile("file", "practice.pdf", "application/pdf", new byte[]{1, 2});
        when(bookingRepository.findById(booking.getId())).thenReturn(Optional.of(booking));
        when(fileStorageService.save(file)).thenReturn(
                new LessonMaterialFileStorageService.StoredFile("stored-practice.pdf", "practice.pdf")
        );
        when(materialRepository.save(any(LessonMaterial.class))).thenAnswer(invocation -> {
            LessonMaterial material = invocation.getArgument(0);
            material.setId(11L);
            return material;
        });

        LessonMaterialResponse response = lessonMaterialService.uploadFileMaterial(
                tutorUser, booking.getId(), " Practice ", file
        );

        assertThat(response.getType()).isEqualTo(LessonMaterialType.FILE);
        assertThat(response.getTitle()).isEqualTo("Practice");
        assertThat(response.getOriginalFileName()).isEqualTo("practice.pdf");
        assertThat(response.getFileUrl()).isEqualTo("/api/lesson-materials/11/file");
        assertThat(response.getBookingId()).isEqualTo(booking.getId());
        verify(fileStorageService).save(file);
    }

    @ParameterizedTest
    @EnumSource(value = BookingStatus.class, names = {"CANCELLED", "NOT_HELD"})
    void uploadRejectsIneligibleBookingsBeforeStoringFile(BookingStatus status) {
        User tutorUser = user(10L, Role.TUTOR);
        Booking booking = booking(7L, tutorProfile(3L, tutorUser), user(20L, Role.STUDENT), status);
        MockMultipartFile file = new MockMultipartFile("file", "practice.pdf", "application/pdf", new byte[]{1});
        when(bookingRepository.findById(booking.getId())).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> lessonMaterialService.uploadFileMaterial(
                tutorUser, booking.getId(), "Practice", file
        ))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Materials can only be added to booked or completed lessons");

        verify(fileStorageService, never()).save(any());
        verify(materialRepository, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(BookingStatus.class)
    void tutorCanReadExistingMaterialsRegardlessOfBookingStatus(BookingStatus status) {
        User tutorUser = user(10L, Role.TUTOR);
        Booking booking = booking(7L, tutorProfile(3L, tutorUser), user(20L, Role.STUDENT), status);
        LessonMaterial material = material(11L, booking, LessonMaterialType.TEXT, "Recap", "Lesson notes");
        when(bookingRepository.findById(booking.getId())).thenReturn(Optional.of(booking));
        when(materialRepository.findAllByBooking_IdOrderByCreatedAtDesc(booking.getId())).thenReturn(List.of(material));

        assertThat(lessonMaterialService.getBookingMaterials(tutorUser, booking.getId()))
                .extracting(LessonMaterialResponse::getId)
                .containsExactly(material.getId());
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"STUDENT", "TUTOR"})
    void userOtherThanBookingTutorCannotCreateOrUploadMaterials(Role role) {
        Booking booking = booking(7L, tutorProfile(3L, user(10L, Role.TUTOR)), user(20L, Role.STUDENT), BookingStatus.BOOKED);
        User otherUser = user(30L, role);
        MockMultipartFile file = new MockMultipartFile("file", "practice.pdf", "application/pdf", new byte[]{1});
        when(bookingRepository.findById(booking.getId())).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> lessonMaterialService.createMaterial(
                otherUser, booking.getId(), request(LessonMaterialType.TEXT, "Practice", "Read chapter 1", null, null)
        )).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> lessonMaterialService.uploadFileMaterial(
                otherUser, booking.getId(), "Practice", file
        )).isInstanceOf(AccessDeniedException.class);

        verify(fileStorageService, never()).save(any());
        verify(materialRepository, never()).save(any());
    }

    private LessonMaterialRequest request(LessonMaterialType type, String title, String content, String fileUrl, String originalFileName) {
        LessonMaterialRequest request = new LessonMaterialRequest();
        request.setType(type);
        request.setTitle(title);
        request.setContent(content);
        request.setFileUrl(fileUrl);
        request.setOriginalFileName(originalFileName);
        return request;
    }

    private LessonMaterial material(Long id, Booking booking, LessonMaterialType type, String title, String content) {
        LessonMaterial material = new LessonMaterial();
        material.setId(id);
        material.setBooking(booking);
        material.setTutor(booking.getTutor());
        material.setStudent(booking.getStudent());
        material.setType(type);
        material.setTitle(title);
        material.setContent(content);
        return material;
    }

    private Booking booking(Long id, TutorProfile tutor, User student, BookingStatus status) {
        Booking booking = new Booking();
        booking.setId(id);
        booking.setTutor(tutor);
        booking.setStudent(student);
        booking.setStatus(status);
        return booking;
    }

    private TutorProfile tutorProfile(Long id, User user) {
        TutorProfile tutor = new TutorProfile();
        tutor.setId(id);
        tutor.setUser(user);
        return tutor;
    }

    private User user(Long id, Role role) {
        return User.builder()
                .id(id)
                .username("user" + id)
                .email("user" + id + "@example.com")
                .password("encoded")
                .role(role)
                .build();
    }
}
