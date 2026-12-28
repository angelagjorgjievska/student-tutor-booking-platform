package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.model.AvailabilitySlot;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.*;
import mk.ukim.finki.tutorapp.model.exceptions.BadRequestException;
import mk.ukim.finki.tutorapp.model.exceptions.ConflictException;
import mk.ukim.finki.tutorapp.model.exceptions.ResourceNotFoundException;
import mk.ukim.finki.tutorapp.repository.*;
import mk.ukim.finki.tutorapp.service.AvailabilitySlotService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import mk.ukim.finki.tutorapp.model.Booking;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.BookingHistory;
import mk.ukim.finki.tutorapp.model.enumerations.BookingHistoryAction;
import mk.ukim.finki.tutorapp.model.dto.TutorSlotHistoryResponse;

import java.util.HashMap;
import java.util.Map;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class AvailabilitySlotServiceImpl implements AvailabilitySlotService {

    private final AvailabilitySlotRepository slotRepository;
    private final TutorProfileRepository tutorRepository;
    private final BookingRepository bookingRepository;
    private final BookingHistoryRepository bookingHistoryRepository;
    private final TutorGoogleConnectionRepository googleConnectionRepository;

    private static final List<BookingHistoryAction> CALENDAR_HISTORY_ACTIONS =
            List.of(
                    BookingHistoryAction.CREATED,
                    BookingHistoryAction.CANCELLED,
                    BookingHistoryAction.COMPLETED,
                    BookingHistoryAction.NOT_HELD,
                    BookingHistoryAction.RESCHEDULED,
                    BookingHistoryAction.OUTCOME_CORRECTED
            );

    public AvailabilitySlotServiceImpl(
            AvailabilitySlotRepository slotRepository,
            TutorProfileRepository tutorRepository,
            BookingRepository bookingRepository,
            BookingHistoryRepository bookingHistoryRepository,
            TutorGoogleConnectionRepository googleConnectionRepository
    ) {
        this.slotRepository = slotRepository;
        this.tutorRepository = tutorRepository;
        this.bookingRepository = bookingRepository;
        this.bookingHistoryRepository = bookingHistoryRepository;
        this.googleConnectionRepository = googleConnectionRepository;
    }

    @Override
    @Transactional
    public SlotResponse createSlot(User user, SlotRequest request) {
        if (user.getRole() != Role.TUTOR) {
            throw new AccessDeniedException("Only tutors can create availability slots");
        }

        if (!googleConnectionRepository.hasConnectedAccount(user.getId())) {
            throw new ConflictException("Connect your Google account before adding time slots.");
        }

        LocalDateTime start = request.getStart();
        LocalDateTime end = request.getEnd();

        if (start.isAfter(end) || start.equals(end)) {
            throw new BadRequestException("Slot end time must be after start time");
        }

        if (start.isBefore(LocalDateTime.now())) {
            throw new BadRequestException("Cannot create slot in the past");
        }

        if (!end.equals(start.plusMinutes(60))) {
            throw new BadRequestException(
                    "Slot must last exactly 60 minutes"
            );
        }

        TutorProfile tutor = tutorRepository.findByUser_Id(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Tutor profile not found"));

        boolean overlapsExistingSlot = slotRepository
                .existsByTutorIdAndStartTimeLessThanAndEndTimeGreaterThan(tutor.getId(), end, start);
        if (overlapsExistingSlot) {
            throw new ConflictException("Slot overlaps with an existing slot");
        }

        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setTutor(tutor);
        slot.setStartTime(start);
        slot.setEndTime(end);
        slot.setBooked(false);

        return mapToResponse(slotRepository.save(slot));
    }

    @Override
    @Transactional(readOnly = true)
    public List<SlotResponse> getAvailableSlots(Long tutorId) {
        TutorProfile tutor = tutorRepository.findById(tutorId)
                .orElseThrow(() -> new ResourceNotFoundException("Tutor profile not found"));

        if (!googleConnectionRepository.hasConnectedAccount(tutor.getUser().getId())) {
            return List.of();
        }

        return slotRepository
                .findFutureAvailableSlotsForTutors(
                        List.of(tutorId),
                        LocalDateTime.now()
                )
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SlotResponse> getTutorCalendarSlots(Long tutorId, LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new BadRequestException("From date cannot be after to date");
        }

        TutorProfile tutor = tutorRepository.findById(tutorId)
                .orElseThrow(() -> new ResourceNotFoundException("Tutor profile not found"));

        if (!googleConnectionRepository.hasConnectedAccount(tutor.getUser().getId())) {
            return List.of();
        }

        return slotRepository
                .findByTutorIdAndStartTimeGreaterThanEqualAndStartTimeLessThanOrderByStartTimeAsc(
                        tutorId,
                        from.atStartOfDay(),
                        to.plusDays(1).atStartOfDay()
                )
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional
    public LocalDateTime holdSlot(User user, Long slotId) {
        if (user.getRole() != Role.STUDENT) {
            throw new AccessDeniedException("Only students can hold slots");
        }

        AvailabilitySlot slot = slotRepository.findWithLockingById(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Slot not found"));

        if (!googleConnectionRepository.hasConnectedAccount(slot.getTutor().getUser().getId())) {
            throw new ConflictException("This time slot is no longer available");
        }

        LocalDateTime now = LocalDateTime.now();

        if (slot.isWithdrawn()) {
            throw new ConflictException("This time slot is no longer available");
        }

        if (slot.isBooked()) {
            throw new ConflictException("Slot already booked");
        }

        if (!slot.getStartTime().isAfter(now)) {
            throw new BadRequestException("Cannot hold a slot that has already started");
        }

        if (!slot.getEndTime().equals(slot.getStartTime().plusMinutes(60))) {
            throw new BadRequestException("Only 60-minute slots can be held");
        }

        boolean hasActiveHold = slot.getHeldBy() != null
                && slot.getHeldUntil() != null
                && slot.getHeldUntil().isAfter(now);

        if (hasActiveHold) {
            if (slot.getHeldBy().getId().equals(user.getId())) {
                return slot.getHeldUntil();
            }

            throw new ConflictException("Slot is temporarily held by another student");
        }

        LocalDateTime heldUntil = now.plusMinutes(5);

        if (heldUntil.isAfter(slot.getStartTime())) {
            heldUntil = slot.getStartTime();
        }

        slot.setHeldBy(user);
        slot.setHeldUntil(heldUntil);

        slotRepository.save(slot);

        return heldUntil;
    }



    @Override
    @Transactional
    public void releaseSlotHold(User user, Long slotId) {
        if (user.getRole() != Role.STUDENT) {
            throw new AccessDeniedException("Only students can release slot holds");
        }

        AvailabilitySlot slot = slotRepository.findWithLockingById(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Slot not found"));

        if (slot.isBooked() || slot.getHeldBy() == null) {
            return;
        }

        if (!slot.getHeldBy().getId().equals(user.getId())) {
            return;
        }

        slot.setHeldBy(null);
        slot.setHeldUntil(null);

        slotRepository.save(slot);
    }

    @Override
    @Transactional
    public void withdrawSlot(User user, Long slotId) {
        if (user.getRole() != Role.TUTOR) {
            throw new AccessDeniedException(
                    "Only tutors can remove availability slots"
            );
        }

        AvailabilitySlot slot = slotRepository.findWithLockingById(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Slot not found"));

        if (!slot.getTutor().getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You can only remove your own availability slots");
        }

        if (slot.isWithdrawn()) {
            return;
        }

        if (slot.isBooked()) {
            throw new ConflictException("Booked slots cannot be removed. Cancel the booking instead.");
        }

        LocalDateTime now = LocalDateTime.now();

        if (!slot.getStartTime().isAfter(now)) {
            throw new BadRequestException(
                    "Only future slots can be removed"
            );
        }

        boolean hasActiveHold = slot.getHeldBy() != null
                && slot.getHeldUntil() != null
                && slot.getHeldUntil().isAfter(now);

        if (hasActiveHold) {
            throw new ConflictException(
                    "This slot is temporarily held by a student. Please try again later."
            );
        }

        slot.setWithdrawn(true);
        slot.setHeldBy(null);
        slot.setHeldUntil(null);

        slotRepository.save(slot);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TutorCalendarSlotResponse> getMyCalendarSlots(User user, LocalDate from, LocalDate to) {
        if (user.getRole() != Role.TUTOR) {
            throw new AccessDeniedException("Only tutors can access their private calendar");
        }

        if (from.isAfter(to)) {
            throw new BadRequestException("From date cannot be after to date");
        }

        TutorProfile tutor = tutorRepository.findByUser_Id(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Tutor profile not found"));

        List<AvailabilitySlot> slots = slotRepository.findTutorCalendarSlots(
                tutor.getId(),
                from.atStartOfDay(),
                to.plusDays(1).atStartOfDay(),
                BookingHistoryAction.CANCELLED,
                Role.TUTOR
        );

        if (slots.isEmpty()) {
            return List.of();
        }

        List<Long> slotIds = slots.stream()
                .map(AvailabilitySlot::getId)
                .toList();

        List<Booking> bookings = bookingRepository.findCalendarBookings(
                tutor.getId(),
                slotIds,
                BookingStatus.CANCELLED
        );

        Map<Long, Booking> bookingsBySlot = new HashMap<>();

        for (Booking booking : bookings) {
            bookingsBySlot.put(booking.getSlot().getId(), booking);
        }

        List<BookingHistory> history = bookingHistoryRepository
                .findCalendarHistory(
                        tutor.getId(),
                        slotIds,
                        CALENDAR_HISTORY_ACTIONS
                );

        Map<Long, BookingHistory> lastChangeBySlot = new HashMap<>();

        for (BookingHistory change : history) {
            if (change.getPreviousSlot() != null) {
                lastChangeBySlot.put(
                        change.getPreviousSlot().getId(),
                        change
                );
            }

            lastChangeBySlot.put(
                    change.getNewSlot().getId(),
                    change
            );
        }

        LocalDateTime now = LocalDateTime.now();

        return slots.stream()
                .map(slot -> {
                    Booking booking = bookingsBySlot.get(slot.getId());
                    BookingHistory lastChange =
                            lastChangeBySlot.get(slot.getId());

                    boolean hasStarted = !slot.getStartTime().isAfter(now);

                    boolean movedAway =
                            lastChange != null
                                    && lastChange.getAction()
                                    == BookingHistoryAction.RESCHEDULED
                                    && lastChange.getPreviousSlot() != null
                                    && lastChange.getPreviousSlot().getId()
                                    .equals(slot.getId())
                                    && !lastChange.getNewSlot().getId()
                                    .equals(slot.getId());

                    Booking displayedBooking = booking;

                    if (displayedBooking == null && hasStarted && lastChange != null) {
                        displayedBooking = lastChange.getBooking();
                    }

                    String studentName = displayedBooking == null
                            ? null
                            : (
                            displayedBooking.getStudent().getName()
                            + " "
                            + displayedBooking.getStudent().getSurname()
                    ).trim();

                    BookingStatus displayedStatus = booking == null
                            ? null
                            : booking.getStatus();

                    if (booking == null && hasStarted && lastChange != null) {
                        displayedStatus = movedAway
                                ? lastChange.getPreviousStatus()
                                : lastChange.getNewStatus();
                    }

                    Role cancelledBy = null;

                    if (slot.isWithdrawn()) {
                        displayedStatus = BookingStatus.CANCELLED;
                        cancelledBy = Role.TUTOR;
                    } else if (displayedStatus == BookingStatus.CANCELLED
                            && lastChange != null
                            && lastChange.getAction() == BookingHistoryAction.CANCELLED
                            && lastChange.getChangedBy() != null) {
                        cancelledBy = lastChange.getChangedBy().getRole();
                    }

                    return TutorCalendarSlotResponse.builder()
                            .id(slot.getId())
                            .tutorId(tutor.getId())
                            .start(slot.getStartTime())
                            .end(slot.getEndTime())
                            .booked(slot.isBooked())
                            .bookingId(
                                    booking == null ? null : booking.getId()
                            )
                            .studentName(studentName)
                            .bookingStatus(displayedStatus)
                            .cancelledBy(cancelledBy)
                            .rescheduled(
                                    booking == null
                                            && hasStarted
                                            && movedAway
                            )
                            .hasHistory(lastChange != null)
                            .build();
                })
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TutorSlotHistoryResponse> getMySlotHistory(User user, Long slotId) {
        if (user == null || user.getRole() != Role.TUTOR) {
            throw new AccessDeniedException("Only tutors can access slot history");
        }

        TutorProfile tutor = tutorRepository.findByUser_Id(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Tutor profile not found"));

        AvailabilitySlot slot = slotRepository.findById(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Slot not found"));

        if (!slot.getTutor().getId().equals(tutor.getId())) {
            throw new AccessDeniedException("You can only view history for your own slots");
        }

        return bookingHistoryRepository.findCalendarHistory(
                        tutor.getId(),
                        List.of(slotId),
                        CALENDAR_HISTORY_ACTIONS
                )
                .stream()
                .map(change -> {
                    AvailabilitySlot previousSlot = change.getPreviousSlot();
                    AvailabilitySlot newSlot = change.getNewSlot();
                    User student = change.getBooking().getStudent();

                    return TutorSlotHistoryResponse.builder()
                            .id(change.getId())
                            .bookingId(change.getBooking().getId())
                            .studentName(
                                    (student.getName() + " " + student.getSurname()).trim()
                            )
                            .action(change.getAction())
                            .changedByRole(change.getChangedBy().getRole())
                            .createdAt(change.getCreatedAt())
                            .reason(change.getReason())
                            .previousStatus(change.getPreviousStatus())
                            .newStatus(change.getNewStatus())
                            .previousSlotId(
                                    previousSlot == null ? null : previousSlot.getId()
                            )
                            .newSlotId(newSlot.getId())
                            .previousStartTime(
                                    previousSlot == null
                                            ? null
                                            : previousSlot.getStartTime()
                            )
                            .previousEndTime(
                                    previousSlot == null
                                            ? null
                                            : previousSlot.getEndTime()
                            )
                            .newStartTime(newSlot.getStartTime())
                            .newEndTime(newSlot.getEndTime())
                            .build();
                })
                .toList();
    }


    private SlotResponse mapToResponse(AvailabilitySlot slot) {
        return SlotResponse.builder()
                .id(slot.getId())
                .tutorId(slot.getTutor().getId())
                .start(slot.getStartTime())
                .end(slot.getEndTime())
                .booked(slot.isBooked())
                .build();
    }

}
