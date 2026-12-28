package mk.ukim.finki.tutorapp.service.impl;

import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.Booking;
import mk.ukim.finki.tutorapp.model.LessonMaterial;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.LessonMaterialRequest;
import mk.ukim.finki.tutorapp.model.dto.LessonMaterialResponse;
import mk.ukim.finki.tutorapp.model.dto.StudentLessonMaterialsResponse;
import mk.ukim.finki.tutorapp.model.dto.TutorLessonMaterialsResponse;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.LessonMaterialType;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.model.exceptions.BadRequestException;
import mk.ukim.finki.tutorapp.model.exceptions.ResourceNotFoundException;
import mk.ukim.finki.tutorapp.repository.BookingRepository;
import mk.ukim.finki.tutorapp.repository.LessonMaterialRepository;
import mk.ukim.finki.tutorapp.service.LessonMaterialFileStorageService;
import mk.ukim.finki.tutorapp.service.LessonMaterialService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LessonMaterialServiceImpl implements LessonMaterialService {

    private final LessonMaterialRepository materialRepository;
    private final BookingRepository bookingRepository;
    private final LessonMaterialFileStorageService fileStorageService;

    @Override
    @Transactional
    public LessonMaterialResponse createMaterial(User user, Long bookingId, LessonMaterialRequest request) {
        Booking booking = getBooking(bookingId);
        ensureTutorOwner(user, booking);
        ensureCanAddMaterials(booking);

        validateMaterialRequest(request);

        LessonMaterial material = new LessonMaterial();
        material.setBooking(booking);
        material.setTutor(booking.getTutor());
        material.setStudent(booking.getStudent());
        material.setType(request.getType());
        material.setTitle(trimToNull(request.getTitle()));
        material.setContent(trimToNull(request.getContent()));
        material.setFileUrl(trimToNull(request.getFileUrl()));
        material.setOriginalFileName(trimToNull(request.getOriginalFileName()));

        return mapToResponse(materialRepository.save(material));
    }

    @Override
    @Transactional
    public LessonMaterialResponse uploadFileMaterial(User user, Long bookingId, String title, MultipartFile file) {
        Booking booking = getBooking(bookingId);
        ensureTutorOwner(user, booking);
        ensureCanAddMaterials(booking);

        String normalizedTitle = trimToNull(title);
        if (normalizedTitle == null) {
            throw new BadRequestException("Title is required");
        }

        LessonMaterialFileStorageService.StoredFile storedFile = fileStorageService.save(file);

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        fileStorageService.delete(storedFile.storedFileName());
                    }
                }
            });
        }

        LessonMaterial material = new LessonMaterial();
        material.setBooking(booking);
        material.setTutor(booking.getTutor());
        material.setStudent(booking.getStudent());
        material.setType(LessonMaterialType.FILE);
        material.setTitle(normalizedTitle);
        material.setStoredFileName(storedFile.storedFileName());
        material.setOriginalFileName(storedFile.originalFileName());

        LessonMaterial saved;
        try {
            saved = materialRepository.save(material);
        } catch (RuntimeException ex) {
            fileStorageService.delete(storedFile.storedFileName());
            throw ex;
        }
        saved.setFileUrl("/api/lesson-materials/" + saved.getId() + "/file");

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LessonMaterialResponse> getBookingMaterials(User user, Long bookingId) {
        Booking booking = getBooking(bookingId);
        ensureParticipant(user, booking);

        return materialRepository.findAllByBooking_IdOrderByCreatedAtDesc(bookingId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<StudentLessonMaterialsResponse> getStudentMaterials(User user) {

        if (user == null || user.getRole() != Role.STUDENT) {
            throw new AccessDeniedException(
                    "Only students can access their lesson materials"
            );
        }

        List<LessonMaterial> materials = materialRepository
                .findAllByStudent_IdOrderByCreatedAtDesc(user.getId());

        Map<Long, List<LessonMaterial>> materialsByBooking = materials.stream()
                .collect(Collectors.groupingBy(
                        material -> material.getBooking().getId()
                ));

        return materialsByBooking.values().stream()
                .map(bookingMaterials -> {
                    Booking booking = bookingMaterials.getFirst().getBooking();

                    return mapToStudentLessonMaterialsResponse(
                            booking,
                            bookingMaterials
                    );
                })
                .sorted(Comparator.comparing(
                        StudentLessonMaterialsResponse::getStartTime
                ).reversed())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public MaterialFile getMaterialFile(User user, Long materialId) {
        LessonMaterial material = materialRepository.findById(materialId)
                .orElseThrow(() -> new ResourceNotFoundException("Lesson material not found"));

        ensureParticipant(user, material.getBooking());

        if (material.getType() != LessonMaterialType.FILE || trimToNull(material.getStoredFileName()) == null) {
            throw new BadRequestException("Lesson material does not have an uploaded file");
        }

        return new MaterialFile(
                fileStorageService.load(material.getStoredFileName()),
                material.getOriginalFileName()
        );
    }

    @Override
    @Transactional
    public void deleteMaterial(User user, Long materialId) {
        LessonMaterial material = materialRepository.findById(materialId)
                .orElseThrow(() -> new ResourceNotFoundException("Lesson material not found"));

        ensureTutorOwner(user, material.getBooking());
        materialRepository.delete(material);
        String storedFileName = material.getStoredFileName();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    fileStorageService.delete(storedFileName);
                }
            });
        } else {
            fileStorageService.delete(storedFileName);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<TutorLessonMaterialsResponse> getTutorMaterials(User user) {
        if (user == null || user.getRole() != Role.TUTOR) {
            throw new AccessDeniedException(
                    "Only tutors can access their shared lesson materials"
            );
        }

        List<LessonMaterial> materials = materialRepository
                .findAllByTutor_User_IdOrderByCreatedAtDescIdDesc(user.getId());

        Map<Long, List<LessonMaterial>> materialsByBooking = materials.stream()
                .collect(Collectors.groupingBy(
                        material -> material.getBooking().getId()
                ));

        return materialsByBooking.values().stream()
                .map(bookingMaterials -> {
                    Booking booking = bookingMaterials.getFirst().getBooking();

                    return mapToTutorLessonMaterialsResponse(
                            booking,
                            bookingMaterials
                    );
                })
                .sorted(
                        Comparator.comparing(
                                TutorLessonMaterialsResponse::getStartTime
                        ).reversed()
                )
                .toList();
    }

    private Booking getBooking(Long bookingId) {
        return bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
    }

    private void ensureParticipant(User user, Booking booking) {
        if (booking.getStudent().getId().equals(user.getId())) {
            return;
        }

        if (user.getRole() == Role.TUTOR && booking.getTutor().getUser().getId().equals(user.getId())) {
            return;
        }

        throw new AccessDeniedException("You are not allowed to access these materials");
    }

    private void ensureTutorOwner(User user, Booking booking) {
        if (user.getRole() != Role.TUTOR || !booking.getTutor().getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Only the booking tutor can manage lesson materials");
        }
    }

    private void validateMaterialRequest(LessonMaterialRequest request) {
        if (request.getType() == LessonMaterialType.TEXT && trimToNull(request.getContent()) == null) {
            throw new BadRequestException("Text material requires content");
        }

        if (request.getType() == LessonMaterialType.LINK && trimToNull(request.getContent()) == null) {
            throw new BadRequestException("Link material requires content");
        }

        if (request.getType() == LessonMaterialType.FILE && trimToNull(request.getFileUrl()) == null) {
            throw new BadRequestException("File material requires file URL");
        }
    }

    private void ensureCanAddMaterials(Booking booking) {
        BookingStatus status = booking.getStatus();

        boolean canAddMaterials =
                        status == BookingStatus.BOOKED ||
                        status == BookingStatus.COMPLETED;

        if (!canAddMaterials) {
            throw new BadRequestException("Materials can only be added to booked or completed lessons");
        }
    }
    private LessonMaterialResponse mapToResponse(LessonMaterial material) {
        return LessonMaterialResponse.builder()
                .id(material.getId())
                .bookingId(material.getBooking().getId())
                .tutorId(material.getTutor().getId())
                .studentId(material.getStudent().getId())
                .type(material.getType())
                .title(material.getTitle())
                .content(material.getContent())
                .fileUrl(material.getFileUrl())
                .originalFileName(material.getOriginalFileName())
                .createdAt(material.getCreatedAt())
                .build();
    }

    private StudentLessonMaterialsResponse mapToStudentLessonMaterialsResponse(
            Booking booking,
            List<LessonMaterial> materials) {

        User tutorUser = booking.getTutor().getUser();

        return StudentLessonMaterialsResponse.builder()
                .bookingId(booking.getId())
                .subjectId(booking.getSubject().getId())
                .subjectName(booking.getSubject().getName())
                .tutorId(booking.getTutor().getId())
                .tutorName(tutorUser.getName() + " " + tutorUser.getSurname())
                .startTime(booking.getSlot().getStartTime())
                .endTime(booking.getSlot().getEndTime())
                .materials(
                        materials.stream()
                                .map(this::mapToResponse)
                                .toList()
                )
                .build();
    }

    private TutorLessonMaterialsResponse mapToTutorLessonMaterialsResponse(
            Booking booking,
            List<LessonMaterial> materials
    ) {
        User student = booking.getStudent();

        return TutorLessonMaterialsResponse.builder()
                .bookingId(booking.getId())
                .subjectId(booking.getSubject().getId())
                .subjectName(booking.getSubject().getName())
                .studentId(student.getId())
                .studentName(
                        (student.getName() + " " + student.getSurname()).trim()
                )
                .startTime(booking.getSlot().getStartTime())
                .endTime(booking.getSlot().getEndTime())
                .materials(
                        materials.stream()
                                .map(this::mapToResponse)
                                .toList()
                )
                .build();
    }

    private String trimToNull(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return value.trim();
    }
}
