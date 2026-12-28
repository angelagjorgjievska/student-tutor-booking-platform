package mk.ukim.finki.tutorapp.service.impl;

import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.Booking;
import mk.ukim.finki.tutorapp.model.BookingHistory;
import mk.ukim.finki.tutorapp.model.BookingIssue;
import mk.ukim.finki.tutorapp.model.Payment;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.*;
import mk.ukim.finki.tutorapp.model.enumerations.*;
import mk.ukim.finki.tutorapp.model.exceptions.BadRequestException;
import mk.ukim.finki.tutorapp.model.exceptions.ConflictException;
import mk.ukim.finki.tutorapp.model.exceptions.ResourceNotFoundException;
import mk.ukim.finki.tutorapp.repository.BookingHistoryRepository;
import mk.ukim.finki.tutorapp.repository.BookingIssueRepository;
import mk.ukim.finki.tutorapp.repository.BookingRepository;
import mk.ukim.finki.tutorapp.repository.PaymentRepository;
import mk.ukim.finki.tutorapp.service.BookingIssueService;
import mk.ukim.finki.tutorapp.service.EmailNotificationService;
import mk.ukim.finki.tutorapp.service.ReviewService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BookingIssueServiceImpl implements BookingIssueService {

    private final BookingRepository bookingRepository;
    private final BookingIssueRepository bookingIssueRepository;
    private final BookingHistoryRepository bookingHistoryRepository;
    private final EmailNotificationService emailNotificationService;
    private final ReviewService reviewService;
    private final PaymentRepository paymentRepository;

    @Override
    @Transactional
    public BookingIssue createIssue(User user, Long bookingId, BookingIssueRequest request) {
        if (user == null || user.getRole() != Role.STUDENT) {
            throw new AccessDeniedException("Only students can report booking issues");
        }

        Booking booking = bookingRepository
                .findWithLockingById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

        if (!booking.getStudent().getId().equals(user.getId())) {
            throw new AccessDeniedException("You can only report issues for your own bookings");
        }

        boolean alreadyReported = bookingIssueRepository.existsByBooking_IdAndSlot_Id(booking.getId(), booking.getSlot().getId());

        if (alreadyReported) {
            throw new ConflictException("This lesson already has a reported issue");
        }

        Set<BookingIssueType> allowedTypes = Set.of(
                BookingIssueType.TUTOR_DID_NOT_ATTEND,
                BookingIssueType.TECHNICAL_PROBLEM,
                BookingIssueType.OTHER
        );

        if (request.getIssueType() == null || !allowedTypes.contains(request.getIssueType())) {
            throw new BadRequestException("Please select a valid issue type");
        }

        String description = request.getDescription() == null
                ? ""
                : request.getDescription().trim();

        if (description.isEmpty()) {
            throw new BadRequestException("Please describe what happened");
        }

        if (description.length() > 1000) {
            throw new BadRequestException("Description must not exceed 1000 characters");
        }

        BookingIssue issue = BookingIssue.builder()
                .booking(booking)
                .slot(booking.getSlot())
                .reportedBy(user)
                .issueType(request.getIssueType())
                .status(BookingIssueStatus.OPEN)
                .description(description)
                .build();

        BookingIssue saved = bookingIssueRepository.save(issue);

        BookingHistory history = BookingHistory.builder()
                .booking(booking)
                .issue(saved)
                .changedBy(user)
                .action(BookingHistoryAction.ISSUE_REPORTED)
                .previousSlot(booking.getSlot())
                .newSlot(booking.getSlot())
                .previousStatus(booking.getStatus())
                .newStatus(booking.getStatus())
                .reason(description)
                .build();

        bookingHistoryRepository.save(history);

        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BookingIssue> findForCurrentSlot(Booking booking) {
        return bookingIssueRepository.findByBooking_IdAndSlot_Id(booking.getId(), booking.getSlot().getId()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, BookingIssue> findForCurrentSlots(List<Booking> bookings) {
        if (bookings.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = bookings.stream().map(Booking::getId).toList();
        return bookingIssueRepository.findForCurrentSlots(ids).stream()
                .collect(Collectors.toMap(issue -> issue.getBooking().getId(), issue -> issue));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<BookingIssueResponse> getReportedIssues(User user, BookingIssueStatus issueStatus, int page, int size) {
        ensureAdmin(user);

        if (page < 0 || size < 1 || size > 100) {
            throw new BadRequestException("Invalid pagination parameters");
        }

        if (issueStatus == null) {
            throw new BadRequestException("Issue status is required");
        }

        Page<BookingIssue> result = bookingIssueRepository.findReportedIssuesByStatus(
                issueStatus,
                PageRequest.of(
                        page,
                        size,
                        Sort.by(Sort.Direction.DESC, "id")
                )
        );

        return PageResponse.<BookingIssueResponse>builder()
                .content(
                        result.getContent()
                                .stream()
                                .map(this::mapToResponse)
                                .toList()
                )
                .page(result.getNumber())
                .size(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .last(result.isLast())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public BookingIssueResponse getReportedIssue(User user, Long issueId) {
        ensureAdmin(user);

        BookingIssue issue = bookingIssueRepository.findById(issueId)
                .orElseThrow(() -> new ResourceNotFoundException("Reported issue not found"));

        Booking booking = issue.getBooking();
        BookingIssueResponse response = mapToResponse(issue);
        response.setStudentEmail(booking.getStudent().getEmail());
        response.setTutorEmail(booking.getTutor().getUser().getEmail());
        return response;
    }

    @Override
    @Transactional
    public BookingIssueResponse resolveReportedIssue(User user, Long issueId, ResolveBookingIssueRequest request) {
        ensureAdmin(user);

        BookingIssue issue = getIssueForUpdate(issueId);
        Booking booking = issue.getBooking();

//        Long bookingId = bookingIssueRepository.findBookingIdForIssue(issueId)
//                .orElseThrow(() -> new ResourceNotFoundException("Reported issue not found"));
//
//        Booking booking = bookingRepository
//                .findWithLockingById(bookingId)
//                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
//
//        BookingIssue issue = bookingIssueRepository.findById(issueId)
//                .orElseThrow(() -> new ResourceNotFoundException("Reported issue not found"));
//
//        if (issue.getStatus() != BookingIssueStatus.OPEN) {
//            throw new ConflictException("This issue has already been resolved");
//        }

        String resolution = request.getResolution() == null
                ? ""
                : request.getResolution().trim();

        if (resolution.isEmpty()) {
            throw new BadRequestException("Please explain how this issue was resolved");
        }

        if (resolution.length() > 1000) {
            throw new BadRequestException("Resolution must not exceed 1000 characters");
        }

        correctLessonOutcome(user, issue, request.getCorrectedStatus(), request.getNotHeldReason(), resolution);

        issue.setStatus(BookingIssueStatus.RESOLVED);
        issue.setResolution(resolution);
        issue.setResolvedAt(LocalDateTime.now());
        issue.setResolvedBy(user);

        BookingIssue saved = bookingIssueRepository.save(issue);

        bookingHistoryRepository.save(
                BookingHistory.builder()
                        .booking(booking)
                        .issue(saved)
                        .changedBy(user)
                        .action(BookingHistoryAction.ISSUE_RESOLVED)
                        .previousSlot(booking.getSlot())
                        .newSlot(booking.getSlot())
                        .previousStatus(booking.getStatus())
                        .newStatus(booking.getStatus())
                        .reason(resolution)
                        .build()

        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public BookingIssueResponse respondToIssue(User user, Long issueId, TutorIssueResponseRequest request) {
        if (user == null || user.getRole() != Role.TUTOR) {
            throw new AccessDeniedException("Only tutors can respond to reported issues");
        }

        BookingIssue issue = getIssueForUpdate(issueId);
        Booking booking = issue.getBooking();

        if (!booking.getTutor().getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You can only respond to reports for your own lessons");
        }

        if (issue.getStatus() != BookingIssueStatus.OPEN) {
            throw new ConflictException("Responses cannot be changed after the issue is resolved");
        }

        String responseText = request.getResponse() == null
                ? ""
                : request.getResponse().trim();

        if (responseText.isEmpty()) {
            throw new BadRequestException("Please enter your response");
        }

        if (responseText.length() > 1000) {
            throw new BadRequestException("Response must not exceed 1000 characters");
        }

        if (responseText.equals(issue.getTutorResponse())) {
            return mapToResponse(issue);
        }

        boolean firstResponse = issue.getTutorRespondedAt() == null;
        LocalDateTime now = LocalDateTime.now();

        issue.setTutorResponse(responseText);

        if (firstResponse) {
            issue.setTutorRespondedAt(now);
        }

        issue.setTutorResponseUpdatedAt(now);

        BookingIssue saved = bookingIssueRepository.save(issue);

        bookingHistoryRepository.save(
                BookingHistory.builder()
                        .booking(booking)
                        .issue(saved)
                        .changedBy(user)
                        .action(
                                firstResponse
                                        ? BookingHistoryAction.ISSUE_RESPONSE_ADDED
                                        : BookingHistoryAction.ISSUE_RESPONSE_UPDATED
                        )
                        .previousSlot(booking.getSlot())
                        .newSlot(booking.getSlot())
                        .previousStatus(booking.getStatus())
                        .newStatus(booking.getStatus())
                        .reason(responseText)
                        .build()
        );

        return mapToResponse(saved);
    }

    private BookingIssue getIssueForUpdate(Long issueId) {
        Long bookingId = bookingIssueRepository
                .findBookingIdForIssue(issueId)
                .orElseThrow(() -> new ResourceNotFoundException("Reported issue not found"));

        bookingRepository.findWithLockingById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

        return bookingIssueRepository.findById(issueId)
                .orElseThrow(() -> new ResourceNotFoundException("Reported issue not found"));
    }

    private void correctLessonOutcome(User admin, BookingIssue issue, BookingStatus correctedStatus, LessonNotHeldReason notHeldReason, String resolution) {
        if (correctedStatus == null) {
            if (notHeldReason != null) {
                throw new BadRequestException("A not-held reason requires a corrected outcome");
            }

            return;
        }

        if (correctedStatus != BookingStatus.COMPLETED && correctedStatus != BookingStatus.NOT_HELD) {
            throw new BadRequestException("The corrected outcome must be completed or not held");
        }

        Booking booking = issue.getBooking();

        boolean currentSlot = issue.getSlot().getId().equals(booking.getSlot().getId());

        if (!currentSlot) {
            throw new ConflictException("This report belongs to a previous slot. " + "The current lesson outcome cannot be changed through it");
        }

        if (LocalDateTime.now().isBefore(booking.getSlot().getEndTime())) {
            throw new ConflictException("The lesson outcome cannot be corrected before the slot ends");
        }

        if (paymentRepository.findByBooking_Id(booking.getId())
                .map(Payment::getStatus).filter(status -> status == PaymentStatus.REFUNDED).isPresent()) {
            throw new ConflictException("The outcome of a refunded lesson cannot be changed");
        }

        Set<BookingStatus> allowedStatuses = Set.of(
                BookingStatus.BOOKED,
                BookingStatus.COMPLETED,
                BookingStatus.NOT_HELD
        );

        if (!allowedStatuses.contains(booking.getStatus())) {
            throw new ConflictException("This booking does not allow lesson outcome correction");
        }

        if (correctedStatus == BookingStatus.NOT_HELD && notHeldReason == null) {
            throw new BadRequestException("Choose why the lesson was not held");
        }

        if (correctedStatus == BookingStatus.COMPLETED && notHeldReason != null) {
            throw new BadRequestException("A completed lesson cannot have a not-held reason");
        }

        BookingStatus previousStatus = booking.getStatus();
        LessonNotHeldReason previousReason = booking.getNotHeldReason();

        booking.setStatus(correctedStatus);

        if (correctedStatus == BookingStatus.NOT_HELD) {
            booking.setNotHeldReason(notHeldReason);
            booking.setNotHeldDescription(resolution);
        } else {
            booking.setNotHeldReason(null);
            booking.setNotHeldDescription(null);
        }

        bookingRepository.save(booking);
        if (previousStatus != correctedStatus
                && (previousStatus == BookingStatus.COMPLETED || correctedStatus == BookingStatus.COMPLETED)) {
            reviewService.refreshTutorRating(booking.getTutor());
        }

        bookingHistoryRepository.save(
                BookingHistory.builder()
                        .booking(booking)
                        .issue(issue)
                        .changedBy(admin)
                        .action(BookingHistoryAction.OUTCOME_CORRECTED)
                        .previousSlot(booking.getSlot())
                        .newSlot(booking.getSlot())
                        .previousStatus(previousStatus)
                        .newStatus(booking.getStatus())
                        .reason(
                                "Not-held reason: "
                                        + previousReason
                                        + " -> "
                                        + booking.getNotHeldReason()
                                        + ". Full explanation is recorded in the issue resolution."
                        )
                        .build()
        );
        emailNotificationService.bookingStatusChanged(booking, previousStatus);
    }

    private void ensureAdmin(User user) {
        if (user == null || user.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Only administrators can manage reported issues");
        }
    }

    private BookingIssueResponse mapToResponse(BookingIssue issue) {
        Booking booking = issue.getBooking();

        boolean currentSlot = issue.getSlot().getId()
                .equals(booking.getSlot().getId());

        User student = booking.getStudent();
        User tutor = booking.getTutor().getUser();
        User resolver = issue.getResolvedBy();

        return BookingIssueResponse.builder()
                .id(issue.getId())
                .bookingId(booking.getId())
                .slotId(issue.getSlot().getId())
                .studentName(
                        (student.getName() + " " + student.getSurname()).trim()
                )
                .tutorName(
                        (tutor.getName() + " " + tutor.getSurname()).trim()
                )
                .subjectName(booking.getSubject().getName())
                .startTime(issue.getSlot().getStartTime())
                .endTime(issue.getSlot().getEndTime())
                .currentSlot(currentSlot)
                .currentBookingStatus(booking.getStatus())
                .issueStatus(issue.getStatus())
                .issueType(issue.getIssueType())
                .issueDescription(issue.getDescription())
                .reportedAt(issue.getReportedAt())
                .notHeldReason(
                        currentSlot ? booking.getNotHeldReason() : null
                )
                .notHeldDescription(
                        currentSlot ? booking.getNotHeldDescription() : null
                )
                .cancellationReason(
                        currentSlot ? booking.getCancellationReason() : null
                )
                .issueResolution(issue.getResolution())
                .issueResolvedAt(issue.getResolvedAt())
                .issueResolvedByName(
                        resolver == null
                                ? null
                                : (
                                resolver.getName()
                                + " "
                                + resolver.getSurname()
                        ).trim()
                )
                .tutorResponse(issue.getTutorResponse())
                .tutorRespondedAt(issue.getTutorRespondedAt())
                .tutorResponseUpdatedAt(issue.getTutorResponseUpdatedAt())
                .canCorrectOutcome(
                        currentSlot
                                && Set.of(
                                BookingStatus.BOOKED,
                                BookingStatus.COMPLETED,
                                BookingStatus.NOT_HELD
                        ).contains(booking.getStatus())
                                && !booking.getSlot().getEndTime().isAfter(LocalDateTime.now())
                )
                .build();
    }
}
