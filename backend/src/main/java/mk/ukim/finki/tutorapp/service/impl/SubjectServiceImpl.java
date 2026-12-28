package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.model.Subject;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.SubjectRequest;
import mk.ukim.finki.tutorapp.model.dto.SubjectResponse;
import mk.ukim.finki.tutorapp.model.dto.SubjectReviewRequest;
import mk.ukim.finki.tutorapp.model.enumerations.SubjectStatus;
import mk.ukim.finki.tutorapp.model.exceptions.ConflictException;
import mk.ukim.finki.tutorapp.model.exceptions.ResourceNotFoundException;
import mk.ukim.finki.tutorapp.repository.SubjectRepository;
import mk.ukim.finki.tutorapp.service.SubjectService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class SubjectServiceImpl implements SubjectService {

    private final SubjectRepository subjectRepository;

    public SubjectServiceImpl(SubjectRepository subjectRepository) {
        this.subjectRepository = subjectRepository;
    }

    @Override
    @Transactional
    public SubjectResponse createSubject(SubjectRequest request) {
        String name = normalizeName(request.getName());
        if (subjectRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Subject already exists");
        }

        Subject subject = new Subject();
        subject.setName(name);
        subject.setStatus(SubjectStatus.APPROVED);

        subjectRepository.save(subject);

        return mapToResponse(subject);
    }

    @Override
    @Transactional
    public SubjectResponse proposeSubject(User user, SubjectRequest request) {
        String name = normalizeName(request.getName());
        Subject existingSubject = subjectRepository
                .findByNameIgnoreCase(name)
                .orElse(null);

        if (existingSubject != null) {
            if (existingSubject.getStatus() == SubjectStatus.PENDING) {
                throw new ConflictException(
                        "A request for this subject is already awaiting administrator approval."
                );
            }

            throw new ConflictException("Subject already exists.");
        }

        Subject subject = new Subject();
        subject.setName(name);
        subject.setStatus(SubjectStatus.PENDING);
        subject.setProposedBy(user);
        subject.setProposalReason(trimToNull(request.getProposalReason()));
        subject.setSubmittedAt(LocalDateTime.now());

        subjectRepository.save(subject);

        return mapToResponse(subject);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubjectResponse> getAllSubjects() {
        Map<Long, Long> tutorCounts = new HashMap<>();

        for (Object[] row : subjectRepository.countTutorsBySubject()) {
            tutorCounts.put((Long) row[0], (Long) row[1]);
        }

        return subjectRepository.findAllByStatus(SubjectStatus.APPROVED)
                .stream()
                .map(subject -> {
                    SubjectResponse response = mapToResponse(subject);
                    response.setTutorCount(tutorCounts.getOrDefault(subject.getId(), 0L));
                    return response;
                })
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubjectResponse> getPendingSubjects() {
        return subjectRepository.findAllByStatus(SubjectStatus.PENDING)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubjectResponse> getSubjectRequests() {
        return subjectRepository
                .findAllByProposedByIsNotNullOrderByIdDesc()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional
    public SubjectResponse updateSubject(Long id, SubjectRequest request) {
        Subject subject = subjectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subject not found"));

        String name = normalizeName(request.getName());
        if (!subject.getName().equalsIgnoreCase(name) && subjectRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Subject already exists");
        }

        subject.setName(name);
        subjectRepository.save(subject);
        return mapToResponse(subject);
    }

    @Override
    @Transactional
    public SubjectResponse approveSubject(User admin, Long id, SubjectReviewRequest request) {
        Subject subject = getPendingSubjectForReview(id);

        subject.setStatus(SubjectStatus.APPROVED);
        subject.setReviewedBy(admin);
        subject.setReviewedAt(LocalDateTime.now());
        subject.setAdminMessage(reviewMessage(request));
        subjectRepository.save(subject);

        return mapToResponse(subject);
    }

    @Override
    @Transactional
    public SubjectResponse rejectSubject(User admin, Long id, SubjectReviewRequest request) {
        Subject subject = getPendingSubjectForReview(id);

        subject.setStatus(SubjectStatus.REJECTED);
        subject.setReviewedBy(admin);
        subject.setReviewedAt(LocalDateTime.now());
        subject.setAdminMessage(reviewMessage(request));
        subjectRepository.save(subject);

        return mapToResponse(subject);
    }

    @Override
    @Transactional
    public void deleteSubject(Long id) {
        Subject subject = subjectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subject not found"));

        try {
            subjectRepository.delete(subject);
            subjectRepository.flush();
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            throw new ConflictException("This subject is used by tutors or bookings and cannot be deleted");
        }

    }

    @Override
    @Transactional(readOnly = true)
    public List<SubjectResponse> getMySubjectRequests(User user) {
        return subjectRepository
                .findAllByProposedBy_IdOrderByIdDesc(user.getId())
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    private SubjectResponse mapToResponse(Subject s){
        SubjectResponse res = new SubjectResponse();
        res.setId(s.getId());
        res.setName(s.getName());
        res.setStatus(s.getStatus());
        if (s.getProposedBy() != null) {
            res.setProposedByUserId(s.getProposedBy().getId());
            res.setProposedByEmail(s.getProposedBy().getEmail());
        }
        res.setProposalReason(s.getProposalReason());
        res.setSubmittedAt(s.getSubmittedAt());
        if (s.getReviewedBy() != null) {
            res.setReviewedByUserId(s.getReviewedBy().getId());
            res.setReviewedByEmail(s.getReviewedBy().getEmail());
        }
        res.setReviewedAt(s.getReviewedAt());
        res.setAdminMessage(s.getAdminMessage());

        return res;
    }

    private Subject getPendingSubjectForReview(Long id) {
        Subject subject = subjectRepository.findByIdForReview(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subject not found"));

        if (subject.getStatus() != SubjectStatus.PENDING) {
            throw new ConflictException("This subject request has already been reviewed");
        }

        return subject;
    }

    private String normalizeName(String name) {
        return name.trim().replaceAll("\\s+", " ");
    }

    private String reviewMessage(SubjectReviewRequest request) {
        if (request == null || request.getAdminMessage() == null) {
            return null;
        }

        return trimToNull(request.getAdminMessage());
    }

    private String trimToNull(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return value.trim();
    }
}
