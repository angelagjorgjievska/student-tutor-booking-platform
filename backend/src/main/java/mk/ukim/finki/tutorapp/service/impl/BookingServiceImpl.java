package mk.ukim.finki.tutorapp.service.impl;

import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.AvailabilitySlot;
import mk.ukim.finki.tutorapp.model.Booking;
import mk.ukim.finki.tutorapp.model.BookingHistory;
import mk.ukim.finki.tutorapp.model.BookingIssue;
import mk.ukim.finki.tutorapp.model.Subject;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.*;
import mk.ukim.finki.tutorapp.model.enumerations.*;
import mk.ukim.finki.tutorapp.model.exceptions.BadRequestException;
import mk.ukim.finki.tutorapp.model.exceptions.ConflictException;
import mk.ukim.finki.tutorapp.model.exceptions.ResourceNotFoundException;
import mk.ukim.finki.tutorapp.repository.*;
import mk.ukim.finki.tutorapp.service.BookingService;
import mk.ukim.finki.tutorapp.service.EmailNotificationService;
import mk.ukim.finki.tutorapp.service.MeetingLinkService;
import mk.ukim.finki.tutorapp.service.PaymentService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Sort;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import mk.ukim.finki.tutorapp.service.BookingIssueService;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class BookingServiceImpl implements BookingService {

    private final BookingRepository bookingRepository;
    private final AvailabilitySlotRepository slotRepository;
    private final SubjectRepository subjectRepository;
    private final TutorSubjectRepository tutorSubjectRepository;
    private final TutorProfileRepository tutorProfileRepository;
    private final MeetingLinkService meetingLinkService;
    private final EmailNotificationService emailNotificationService;
    private final BookingHistoryRepository bookingHistoryRepository;
    private final ReviewRepository reviewRepository;
    private final PaymentService paymentService;
    private final BookingIssueService bookingIssueService;
    private final TutorGoogleConnectionRepository googleConnectionRepository;

    @Override
    @Transactional(readOnly = true)
    public java.util.List<BookingResponse> getStudentCalendar(User user, java.time.YearMonth month) {
        if (user.getRole() != Role.STUDENT) {
            throw new AccessDeniedException("Only students can view this calendar");
        }
        List<Booking> bookings = bookingRepository.findStudentCalendar(
                user.getId(), month.atDay(1).atStartOfDay(),
                month.plusMonths(1).atDay(1).atStartOfDay()
        );
        return mapBookingResponses(bookings);
    }

    @Override
    @Transactional
    public BookingResponse createBooking(User user, BookingRequest request) {
        if (user.getRole() != Role.STUDENT) {
            throw new AccessDeniedException("Only students can create bookings");
        }

        AvailabilitySlot slot = slotRepository.findWithLockingById(request.getSlotId())
                .orElseThrow(() -> new ResourceNotFoundException("Slot not found"));

        if (slot.isWithdrawn()) {
            throw new ConflictException("This time slot is no longer available");
        }

        if (slot.isBooked()) {
            throw new ConflictException("Slot already booked");
        }

        LocalDateTime now = LocalDateTime.now();

        if (!slot.getStartTime().isAfter(now)) {
            throw new BadRequestException(
                    "Cannot book a slot that has already started"
            );
        }

        if (!slot.getEndTime().equals(
                slot.getStartTime().plusMinutes(60)
        )) {
            throw new BadRequestException(
                    "Only 60-minute slots can be booked"
            );
        }

        Subject subject = subjectRepository.findById(request.getSubjectId())
                .orElseThrow(() -> new ResourceNotFoundException("Subject not found"));

        TutorProfile tutor = slot.getTutor();
        boolean tutorTeachesSubject = tutorSubjectRepository
                .existsByTutorProfile_IdAndSubject_Id(tutor.getId(), subject.getId());

        if (!tutorTeachesSubject) {
            throw new BadRequestException("Tutor does not teach the selected subject");
        }

        if (slot.getHeldBy() == null || slot.getHeldUntil() == null) {
            throw new ConflictException(
                    "Please review the booking before confirming payment"
            );
        }

        if (!slot.getHeldUntil().isAfter(now)) {
            throw new ConflictException(
                    "Slot hold has expired. Please review the booking again"
            );
        }

        if (!slot.getHeldBy().getId().equals(user.getId())) {
            throw new ConflictException(
                    "Slot is temporarily held by another student"
            );
        }

        Booking booking = Booking.builder()
                .student(user)
                .tutor(tutor)
                .slot(slot)
                .subject(subject)
                .topic(trimToNull(request.getTopic()))
                .status(BookingStatus.BOOKED)
                .build();

        MeetingLinkService.MeetingLink meeting = meetingLinkService.createMeetingLink(booking);
        booking.setMeetLink(meeting.url());
        booking.setMeetHostEmail(meeting.hostEmail());

        slot.setBooked(true);
        slot.setHeldBy(null);
        slot.setHeldUntil(null);

        slotRepository.save(slot);

        Booking saved = bookingRepository.save(booking);

        BookingHistory history = BookingHistory.builder()
                .booking(saved)
                .changedBy(user)
                .action(BookingHistoryAction.CREATED)
                .newSlot(saved.getSlot())
                .newStatus(saved.getStatus())
                .build();

        bookingHistoryRepository.save(history);

        emailNotificationService.bookingCreated(saved);

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public void cancelBooking(User user, Long bookingId, CancelBookingRequest request) {
        Booking booking = bookingRepository.findWithLockingById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

        ensureParticipant(user, booking);

        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw new ConflictException("Booking already cancelled");
        }

        if (booking.getStatus() != BookingStatus.BOOKED) {
            throw new ConflictException("Only active bookings can be cancelled");
        }

        AvailabilitySlot slot = slotRepository
                .findWithLockingById(booking.getSlot().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Slot not found"));

        LocalDateTime now = LocalDateTime.now();

        if (!now.isBefore(slot.getStartTime())) {
            throw new BadRequestException(
                    "Bookings can only be cancelled before the session starts"
            );
        }
        BookingStatus previousStatus = booking.getStatus();

        booking.setStatus(BookingStatus.CANCELLED);
        booking.setCancelledBy(user.getRole());
        booking.setCancellationReason(cancellationReason(request));
        booking.setCancelledAt(now);
        slot.setBooked(false);
        slot.setWithdrawn(user.getRole() == Role.TUTOR);
        slot.setHeldBy(null);
        slot.setHeldUntil(null);

        slotRepository.save(slot);
        bookingRepository.save(booking);
        BookingHistory history = BookingHistory.builder()
                .booking(booking)
                .changedBy(user)
                .action(BookingHistoryAction.CANCELLED)
                .previousSlot(slot)
                .newSlot(slot)
                .previousStatus(previousStatus)
                .newStatus(booking.getStatus())
                .reason(booking.getCancellationReason())
                .build();
        bookingHistoryRepository.save(history);
        emailNotificationService.bookingStatusChanged(booking, previousStatus);
    }

    @Override
    @Transactional
    public void completeBooking(User user, Long bookingId) {
        Booking booking = bookingRepository.findWithLockingById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

        ensureTutorOwner(user, booking);

        if (booking.getStatus() != BookingStatus.BOOKED) {
            throw new ConflictException("Only active bookings can be completed");
        }

        if (LocalDateTime.now().isBefore(booking.getSlot().getEndTime())) {
            throw new BadRequestException("Cannot complete a booking before the slot ends");
        }

        BookingStatus previousStatus = booking.getStatus();
        booking.setStatus(BookingStatus.COMPLETED);
        bookingRepository.save(booking);

        bookingHistoryRepository.save(
                BookingHistory.builder()
                        .booking(booking)
                        .changedBy(user)
                        .action(BookingHistoryAction.COMPLETED)
                        .previousSlot(booking.getSlot())
                        .newSlot(booking.getSlot())
                        .previousStatus(previousStatus)
                        .newStatus(booking.getStatus())
                        .build()
        );

        emailNotificationService.bookingStatusChanged(booking, previousStatus);
    }

    @Override
    @Transactional
    public BookingResponse reportIssue(User user, Long bookingId, BookingIssueRequest request) {
        BookingIssue issue = bookingIssueService.createIssue(user, bookingId, request);

        return mapToResponse(issue.getBooking());
    }

    @Override
    @Transactional(readOnly = true)
    public BookingResponse getBookingById(User user, Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

        ensureParticipant(user, booking);

        BookingResponse response = mapToResponse(booking);

        if (user.getRole() == Role.TUTOR
                && booking.getTutor().getUser().getId().equals(user.getId())) {
            response.setMeetHostEmail(booking.getMeetHostEmail());
        }

        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> getMyBookingsPage(User user, int page, int size, BookingFilter filter, BookingOutcomeFilter outcome, boolean openIssues) {
        return getMyBookingsPage(user, page, size, filter, outcome, openIssues, null);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> getMyBookingsPage(User user, int page, int size, BookingFilter filter, BookingOutcomeFilter outcome, boolean openIssues, BookingSortOrder sortOrder) {
        if (page < 0 || size < 1 || size > 100) {
            throw new BadRequestException(
                    "Page must be non-negative and size must be between 1 and 100"
            );
        }

        if (filter == null || outcome == null) {
            throw new BadRequestException("Choose valid booking filters");
        }

        if (filter != BookingFilter.PAST
                && outcome != BookingOutcomeFilter.ALL) {
            throw new BadRequestException("Outcome filtering is available only for past lessons");
        }

        if (user == null) {
            throw new AccessDeniedException("Please sign in to view bookings");
        }

        Specification<Booking> specification;

        if (user.getRole() == Role.STUDENT) {
            specification = (root, query, cb) ->
                    cb.equal(root.get("student").get("id"), user.getId());
        } else if (user.getRole() == Role.TUTOR) {
            TutorProfile tutor = tutorProfileRepository.findByUser_Id(user.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Tutor profile not found")
                    );

            specification = (root, query, cb) ->
                    cb.equal(root.get("tutor").get("id"), tutor.getId());
        } else {
            throw new AccessDeniedException("Bookings are available only for students and tutors"
            );
        }

        LocalDateTime now = LocalDateTime.now();

        specification = specification.and(
                buildBookingFilters(filter, outcome, openIssues, now)
        );

        Sort sort = Sort.by("id").descending();

        if (filter == BookingFilter.UPCOMING) {
            sort = Sort.by(
                    Sort.Order.asc("slot.startTime"),
                    Sort.Order.asc("id")
            );
        } else if (sortOrder != null) {
            String dateField = switch (filter) {
                case CANCELLED -> "cancelledAt";
                case PAST, COMPLETED -> "slot.endTime";
                default -> "slot.startTime";
            };
            Sort.Direction direction = sortOrder == BookingSortOrder.OLDEST
                    ? Sort.Direction.ASC : Sort.Direction.DESC;
            sort = Sort.by(direction, dateField, "id");
        } else if (filter == BookingFilter.PAST
                || filter == BookingFilter.COMPLETED) {
            sort = Sort.by(
                    Sort.Order.desc("slot.endTime"),
                    Sort.Order.desc("id")
            );
        }

        PageRequest pageable = PageRequest.of(page, size, sort);

        Page<Booking> result = bookingRepository.findAll(
                specification,
                pageable
        );

        return toBookingPageResponse(result);
    }

    private Specification<Booking> buildBookingFilters(BookingFilter filter, BookingOutcomeFilter outcome, boolean openIssues, LocalDateTime now) {
        return (root, query, cb) -> {
            List<Predicate> conditions = new ArrayList<>();

            switch (filter) {
                case ALL -> {
                    // No additional condition for the main filter.
                }

                case UPCOMING -> {
                    conditions.add(
                            cb.equal(root.get("status"), BookingStatus.BOOKED)
                    );

                    conditions.add(
                            cb.greaterThan(
                                    root.get("slot").get("endTime"),
                                    now
                            )
                    );
                }

                case PAST -> {
                    conditions.add(
                            root.get("status").in(
                                    BookingStatus.BOOKED,
                                    BookingStatus.COMPLETED,
                                    BookingStatus.NOT_HELD
                            )
                    );

                    conditions.add(
                            cb.lessThanOrEqualTo(
                                    root.get("slot").get("endTime"),
                                    now
                            )
                    );
                }

                case COMPLETED -> conditions.add(
                        cb.equal(root.get("status"), BookingStatus.COMPLETED)
                );

                case CANCELLED -> conditions.add(
                        cb.equal(root.get("status"), BookingStatus.CANCELLED)
                );
            }

            if (filter == BookingFilter.PAST) {
                switch (outcome) {
                    case ALL -> {
                        // Include all past lesson outcomes.
                    }

                    case COMPLETED -> conditions.add(
                            cb.equal(
                                    root.get("status"),
                                    BookingStatus.COMPLETED
                            )
                    );

                    case NOT_HELD -> conditions.add(
                            cb.equal(
                                    root.get("status"),
                                    BookingStatus.NOT_HELD
                            )
                    );

                    case AWAITING_UPDATE -> conditions.add(
                            cb.equal(root.get("status"), BookingStatus.BOOKED)
                    );
                }
            }

            if (openIssues) {
                var issueQuery = query.subquery(Long.class);
                var issue = issueQuery.from(BookingIssue.class);

                issueQuery
                        .select(issue.get("id"))
                        .where(
                                cb.equal(
                                        issue.get("booking").get("id"),
                                        root.get("id")
                                ),
                                cb.equal(
                                        issue.get("slot").get("id"),
                                        root.get("slot").get("id")
                                ),
                                cb.equal(
                                        issue.get("status"),
                                        BookingIssueStatus.OPEN
                                )
                        );

                conditions.add(cb.exists(issueQuery));
            }

            return cb.and(conditions.toArray(new Predicate[0]));
        };
    }

    @Override
    @Transactional(readOnly = true)
    public BookingReliabilityResponse getMyReliability(User user) {
        long totalBookings;
        long cancelledBookings;

        if (user.getRole() == Role.TUTOR) {
            TutorProfile tutor = tutorProfileRepository.findByUser_Id(user.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Tutor profile not found"));
            totalBookings = bookingRepository.countByTutor_Id(tutor.getId());
            cancelledBookings = bookingRepository.countByTutor_IdAndStatusAndCancelledBy(
                    tutor.getId(),
                    BookingStatus.CANCELLED,
                    Role.TUTOR
            );
        } else if (user.getRole() == Role.STUDENT) {
            totalBookings = bookingRepository.countByStudent_Id(user.getId());
            cancelledBookings = bookingRepository.countByStudent_IdAndStatusAndCancelledBy(
                    user.getId(),
                    BookingStatus.CANCELLED,
                    Role.STUDENT
            );
        } else {
            throw new BadRequestException("Reliability metrics are available only for students and tutors");
        }

        return BookingReliabilityResponse.builder()
                .role(user.getRole())
                .totalBookings(totalBookings)
                .cancelledBookings(cancelledBookings)
                .cancellationRate(cancellationRate(cancelledBookings, totalBookings))
                .build();
    }

    @Override
    @Transactional
    public BookingResponse rescheduleBooking(User user, Long bookingId, RescheduleBookingRequest request) {
        if (user.getRole() != Role.STUDENT){
            throw new AccessDeniedException("Only students can reschedule bookings");
        }

        Booking booking = bookingRepository.findWithLockingById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

        ensureStudentOwner(user, booking);

        PaymentResponse payment = paymentService.getPaymentForBooking(user, bookingId);

        if(!payment.isCanReschedule()) {
            throw new ConflictException("This booking is not eligible for rescheduling");
        }

        AvailabilitySlot newSlot = slotRepository.findWithLockingById(request.getSlotId())
                .orElseThrow(() -> new ResourceNotFoundException("Slot not found"));

        validateRescheduleSlot(user, booking, newSlot);

        AvailabilitySlot previousSlot = booking.getSlot();
        BookingStatus previousStatus = booking.getStatus();

        if (previousStatus == BookingStatus.BOOKED) {
            previousSlot = slotRepository
                    .findWithLockingById(previousSlot.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Slot not found"));

            previousSlot.setBooked(false);
            previousSlot.setHeldBy(null);
            previousSlot.setHeldUntil(null);

            slotRepository.save(previousSlot);
        }

        booking.setSlot(newSlot);
        booking.setStatus(BookingStatus.BOOKED);
        booking.setCancelledBy(null);
        booking.setCancellationReason(null);
        booking.setCancelledAt(null);

        booking.setNotHeldReason(null);
        booking.setNotHeldDescription(null);

        newSlot.setBooked(true);
        newSlot.setHeldBy(null);
        newSlot.setHeldUntil(null);

        slotRepository.save(newSlot);
        Booking saved = bookingRepository.save(booking);

        BookingHistory history = BookingHistory.builder()
                .booking(saved)
                .changedBy(user)
                .action(BookingHistoryAction.RESCHEDULED)
                .previousSlot(previousSlot)
                .newSlot(newSlot)
                .previousStatus(previousStatus)
                .newStatus(saved.getStatus())
                .reason("Rescheduled using the existing payment")
                .build();

        bookingHistoryRepository.save(history);

        emailNotificationService.bookingRescheduled(saved, previousSlot);

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public long getStudentSubjectsCount(User user) {
        if (user == null || user.getRole() != Role.STUDENT) {
            throw new AccessDeniedException(
                    "Only students can access their subject count"
            );
        }

        return bookingRepository.countStudentSubjects(
                user.getId(),
                BookingStatus.COMPLETED,
                List.of(BookingStatus.BOOKED),
                LocalDateTime.now()
        );
    }

    @Override
    @Transactional
    public BookingResponse markBookingNotHeld(User user, Long bookingId, NotHeldBookingRequest request) {
        Booking booking = bookingRepository.findWithLockingById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

        ensureTutorOwner(user, booking);

        if (booking.getStatus() != BookingStatus.BOOKED) {
            throw new ConflictException(
                    "Only active bookings can be marked as not held"
            );
        }

        if (LocalDateTime.now().isBefore(booking.getSlot().getEndTime())) {
            throw new BadRequestException(
                    "Cannot record the lesson outcome before the slot ends"
            );
        }

        if (request.getReason() == null) {
            throw new BadRequestException(
                    "Choose why the lesson was not held"
            );
        }

        String description = trimToNull(request.getDescription());

        if (request.getReason() == LessonNotHeldReason.OTHER && description == null) {
            throw new BadRequestException("Please explain why the lesson was not held");
        }

        BookingStatus previousStatus = booking.getStatus();

        booking.setStatus(BookingStatus.NOT_HELD);
        booking.setNotHeldReason(request.getReason());
        booking.setNotHeldDescription(description);

        Booking saved = bookingRepository.save(booking);

        BookingHistory history = BookingHistory.builder()
                .booking(saved)
                .changedBy(user)
                .action(BookingHistoryAction.NOT_HELD)
                .previousSlot(saved.getSlot())
                .newSlot(saved.getSlot())
                .previousStatus(previousStatus)
                .newStatus(saved.getStatus())
                .reason(saved.getNotHeldDescription())
                .build();

        bookingHistoryRepository.save(history);

        emailNotificationService.bookingStatusChanged(saved, previousStatus);

        return mapToResponse(saved);
    }




    private void validateRescheduleSlot(User user, Booking booking, AvailabilitySlot newSlot){
        if(newSlot.getId().equals(booking.getSlot().getId())){
            throw new BadRequestException("Please select a different slot");
        }

        if(!newSlot.getTutor().getId().equals(booking.getTutor().getId())){
            throw new BadRequestException( "The new slot must belong to the same tutor");
        }

        if (!googleConnectionRepository.hasConnectedAccount(booking.getTutor().getUser().getId())) {
            throw new ConflictException("This time slot is no longer available");
        }

        if (newSlot.isWithdrawn()) {
            throw new ConflictException("This time slot is no longer available");
        }

        if(newSlot.isBooked()){
            throw new ConflictException("Slot already booked");
        }

        LocalDateTime now = LocalDateTime.now();

        if(!newSlot.getStartTime().isAfter(now)) {
            throw new BadRequestException("Cannot reschedule to a slot that has already started");
        }

        if (!newSlot.getEndTime().equals(
                newSlot.getStartTime().plusMinutes(60)
        )) {
            throw new BadRequestException("Only 60-minute slots can be booked");
        }

        if (newSlot.getHeldBy() == null || newSlot.getHeldUntil() == null) {
            throw new ConflictException("Please review the rescheduling before confirming");
        }

        if (!newSlot.getHeldUntil().isAfter(now)) {
            throw new ConflictException("Slot hold has expired. Please select the slot again");
        }

        if (!newSlot.getHeldBy().getId().equals(user.getId())) {
            throw new ConflictException("Slot is temporarily held by another student");
        }
    }


    private void ensureParticipant(User user, Booking booking) {
        if (booking.getStudent().getId().equals(user.getId())) {
            return;
        }

        if (user.getRole() == Role.TUTOR && booking.getTutor().getUser().getId().equals(user.getId())) {
            return;
        }

        throw new AccessDeniedException("You are not allowed to access this booking");
    }

    private void ensureTutorOwner(User user, Booking booking) {
        if (user.getRole() != Role.TUTOR || !booking.getTutor().getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Only the booking tutor can complete this booking");
        }
    }

    private void ensureStudentOwner(User user, Booking booking) {
        if (!booking.getStudent().getId().equals(user.getId())) {
            throw new AccessDeniedException("Only the booking student can confirm this booking");
        }
    }

    private boolean isAwaitingTutorUpdate(Booking booking) {
        boolean isActive = booking.getStatus() == BookingStatus.BOOKED;

        return isActive && !booking.getSlot().getEndTime().isAfter(LocalDateTime.now());
    }

    private PageResponse<BookingResponse> toBookingPageResponse(Page<Booking> result) {
        return PageResponse.<BookingResponse>builder()
                .content(mapBookingResponses(result.getContent()))
                .page(result.getNumber())
                .size(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .last(result.isLast())
                .build();
    }

    private List<BookingResponse> mapBookingResponses(List<Booking> bookings) {
        if (bookings.isEmpty()) {
            return List.of();
        }

        List<Long> bookingIds = bookings.stream().map(Booking::getId).toList();
        Set<Long> reviewedBookingIds = reviewRepository.findReviewedBookingIds(bookingIds);
        Map<Long, BookingIssue> issuesByBookingId = bookingIssueService.findForCurrentSlots(bookings);

        return bookings.stream()
                .map(booking -> mapToResponse(booking, reviewedBookingIds.contains(booking.getId()),
                        issuesByBookingId.get(booking.getId())))
                .toList();
    }

    private BookingResponse mapToResponse(Booking booking) {
        boolean reviewed = reviewRepository
                .existsByBooking_Id(booking.getId());

        return mapToResponse(booking, reviewed);
    }

    private BookingResponse mapToResponse(Booking booking, boolean reviewed) {
        BookingIssue issue = bookingIssueService.findForCurrentSlot(booking).orElse(null);
        return mapToResponse(booking, reviewed, issue);
    }

    private BookingResponse mapToResponse(Booking booking, boolean reviewed, BookingIssue issue) {
        return BookingResponse.builder()
                .id(booking.getId())
                .studentId(booking.getStudent().getId())
                .studentName((booking.getStudent().getName() + " " + booking.getStudent().getSurname()).trim())
                .studentEmail(booking.getStudent().getEmail())
                .tutorId(booking.getTutor().getId())
                .tutorUserId(booking.getTutor().getUser().getId())
                .tutorImageUrl(booking.getTutor().getProfileImageUrl())
                .tutorName(booking.getTutor().getUser().getName() + " "+ booking.getTutor().getUser().getSurname())
                .slotId(booking.getSlot().getId())
                .startTime(booking.getSlot().getStartTime())
                .endTime(booking.getSlot().getEndTime())
                .subjectName(booking.getSubject().getName())
                .topic(booking.getTopic())
                .meetLink(booking.getMeetLink())
                .status(booking.getStatus())
                .awaitingTutorUpdate(isAwaitingTutorUpdate(booking))
                .notHeldReason(booking.getNotHeldReason())
                .notHeldDescription(booking.getNotHeldDescription())
                .reviewed(reviewed)
                .cancelledBy(booking.getCancelledBy())
                .cancellationReason(booking.getCancellationReason())
                .cancelledAt(booking.getCancelledAt())
                .issueId(issue == null ? null : issue.getId())
                .issueStatus(issue == null ? null : issue.getStatus())
                .issueType(issue == null ? null : issue.getIssueType())
                .issueDescription(issue == null ? null : issue.getDescription())
                .issueReportedBy(
                        issue == null || issue.getReportedBy() == null
                                ? null
                                : issue.getReportedBy().getRole()
                )
                .issueResolution(issue == null ? null : issue.getResolution())
                .issueResolvedAt(issue == null ? null : issue.getResolvedAt())
                .issueResolvedByUserId(issue == null || issue.getResolvedBy() == null
                                ? null
                                : issue.getResolvedBy().getId()
                )
                .issueResolvedByName(
                        issue == null || issue.getResolvedBy() == null
                                ? null
                                : (
                                issue.getResolvedBy().getName()
                                + " "
                                + issue.getResolvedBy().getSurname()
                        ).trim()
                )
                .tutorResponse(issue == null ? null : issue.getTutorResponse())
                .tutorRespondedAt(issue == null ? null : issue.getTutorRespondedAt())
                .tutorResponseUpdatedAt(issue == null ? null : issue.getTutorResponseUpdatedAt())
                .build();
    }

    private String cancellationReason(CancelBookingRequest request) {
        if (request == null) {
            return null;
        }

        return trimToNull(request.getReason());
    }

    private double cancellationRate(long cancelledBookings, long totalBookings) {
        if (totalBookings == 0) {
            return 0.0;
        }

        return (cancelledBookings * 100.0) / totalBookings;
    }

    private String trimToNull(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return value.trim();
    }

}
