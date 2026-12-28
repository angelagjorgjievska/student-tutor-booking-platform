package mk.ukim.finki.tutorapp.service.impl;

import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.*;
import mk.ukim.finki.tutorapp.model.dto.TutorSubjectPriceRequest;
import mk.ukim.finki.tutorapp.model.dto.TutorSubjectRequest;
import mk.ukim.finki.tutorapp.model.dto.TutorSubjectResponse;
import mk.ukim.finki.tutorapp.model.enumerations.SubjectStatus;
import mk.ukim.finki.tutorapp.model.exceptions.BadRequestException;
import mk.ukim.finki.tutorapp.model.exceptions.ConflictException;
import mk.ukim.finki.tutorapp.model.exceptions.ResourceNotFoundException;
import mk.ukim.finki.tutorapp.repository.SubjectRepository;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import mk.ukim.finki.tutorapp.repository.TutorSubjectRepository;
import mk.ukim.finki.tutorapp.service.TutorSubjectService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TutorSubjectServiceImpl implements TutorSubjectService {

    private final TutorSubjectRepository tutorSubjectRepository;
    private final TutorProfileRepository tutorProfileRepository;
    private final SubjectRepository subjectRepository;

    @Override
    @Transactional
    public TutorSubjectResponse addSubjectToTutor(User user, TutorSubjectRequest request) {

        TutorProfile profile = tutorProfileRepository.findByUser_Id(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Tutor profile not found"));

        Subject subject = subjectRepository.findById(request.getSubjectId())
                .orElseThrow(() -> new ResourceNotFoundException("Subject not found"));

        if (subject.getStatus() != SubjectStatus.APPROVED) {
            throw new BadRequestException("Only approved subjects can be added to tutor profile");
        }

        // prevent duplicates
        boolean exists = tutorSubjectRepository
                .existsByTutorProfile_IdAndSubject_Id(profile.getId(), subject.getId());

        if (exists) {
            throw new ConflictException("Subject already added for this tutor");
        }

        TutorSubject ts = new TutorSubject();
        ts.setTutorProfile(profile);
        ts.setSubject(subject);
        ts.setPrice(request.getPrice());

        tutorSubjectRepository.save(ts);

        return mapToResponse(ts);
    }

    @Override
    public List<TutorSubjectResponse> getMySubjects(User user) {

        TutorProfile profile = tutorProfileRepository.findByUser_Id(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Tutor profile not found"));

        return tutorSubjectRepository.findAllByTutorProfile_Id(profile.getId())
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional
    public void removeSubject(User user, Long subjectId) {

        TutorProfile profile = tutorProfileRepository.findByUser_Id(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Tutor profile not found"));

        TutorSubject ts = tutorSubjectRepository
                .findByTutorProfile_IdAndSubject_Id(profile.getId(), subjectId)
                .orElseThrow(() -> new ResourceNotFoundException("Tutor subject not found"));

        tutorSubjectRepository.delete(ts);
    }

    @Override
    @Transactional
    public TutorSubjectResponse updateSubjectPrice(User user, Long subjectId, TutorSubjectPriceRequest request) {
        TutorProfile profile = tutorProfileRepository
                .findByUser_Id(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Tutor profile not found"));

        TutorSubject tutorSubject = tutorSubjectRepository
                .findByTutorProfile_IdAndSubject_Id(
                        profile.getId(),
                        subjectId
                )
                .orElseThrow(() -> new ResourceNotFoundException("Tutor subject not found"));

        tutorSubject.setPrice(request.getPrice());

        tutorSubjectRepository.save(tutorSubject);

        return mapToResponse(tutorSubject);
    }

    private TutorSubjectResponse mapToResponse(TutorSubject ts) {

        TutorSubjectResponse res = new TutorSubjectResponse();
        res.setId(ts.getId());
        res.setSubjectId(ts.getSubject().getId());
        res.setSubjectName(ts.getSubject().getName());
        res.setPrice(ts.getPrice());

        return res;
    }
}
