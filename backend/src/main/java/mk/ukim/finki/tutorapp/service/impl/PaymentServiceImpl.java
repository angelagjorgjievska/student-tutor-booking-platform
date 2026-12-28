package mk.ukim.finki.tutorapp.service.impl;

import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.Booking;
import mk.ukim.finki.tutorapp.model.Payment;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.*;
import mk.ukim.finki.tutorapp.model.enumerations.PaymentStatus;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.model.exceptions.ConflictException;
import mk.ukim.finki.tutorapp.model.exceptions.ResourceNotFoundException;
import mk.ukim.finki.tutorapp.repository.BookingRepository;
import mk.ukim.finki.tutorapp.repository.PaymentRepository;
import mk.ukim.finki.tutorapp.repository.TutorSubjectRepository;
import mk.ukim.finki.tutorapp.service.PaymentService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.LessonNotHeldReason;
import mk.ukim.finki.tutorapp.model.exceptions.BadRequestException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.util.Locale;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;
    private final TutorSubjectRepository tutorSubjectRepository;

    @Override
    @Transactional(readOnly = true)
    public PaymentResponse getPaymentForBooking(User user, Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

        boolean isAdmin = user.getRole() == Role.ADMIN;

        boolean isParticipant =
                booking.getStudent().getId().equals(user.getId())
                        || booking.getTutor().getUser().getId().equals(user.getId());

        if (!isAdmin && !isParticipant) {
            throw new AccessDeniedException("You are not allowed to access this payment");
        }
        Payment payment = paymentRepository.findByBooking_Id(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));

        return mapToResponse(payment);
    }

    @Override
    @Transactional
    public PaymentResponse createPaidDemoPayment(
            User user,
            Long bookingId,
            String providerReference
    ) {
        Booking booking = bookingRepository.findWithLockingById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

        ensureStudentOwner(user, booking);

        if (booking.getStatus() != BookingStatus.BOOKED) {
            throw new ConflictException("Only booked lessons can be paid");
        }

        paymentRepository.findByBooking_Id(bookingId).ifPresent(existing -> {
            throw new ConflictException("Payment already exists for this booking");
        });

        Payment payment = new Payment();
        payment.setBooking(booking);
        payment.setAmount(resolveAmount(booking));
        payment.setCurrency("USD");
        payment.setStatus(PaymentStatus.PAID);
        payment.setProviderReference(providerReference);

        return mapToResponse(paymentRepository.save(payment));
    }

    @Transactional
    @Override
    public PaymentResponse refundPayment(User user, Long bookingId) {
        Booking booking = bookingRepository.findWithLockingById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

        ensureStudentOwner(user, booking);

        Payment payment = paymentRepository.findByBooking_Id(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));

        if (payment.getStatus() != PaymentStatus.PAID){
            throw new ConflictException("Only paid payments can be refunded");
        }

        if (!isEligibleForCompensation(booking)) {
            throw new ConflictException("This booking is not eligible for a refund");
        }

        payment.setStatus(PaymentStatus.REFUNDED);

        return mapToResponse(paymentRepository.save(payment));
    }

    @Override
    @Transactional(readOnly = true)
    public StudentPaymentsResponse getStudentPayments(User user) {
        if (user == null || user.getRole() != Role.STUDENT) {
            throw new AccessDeniedException("Only students can access their payments");
        }

        List<Payment> payments = paymentRepository
                .findAllByBooking_Student_IdOrderByCreatedAtDesc(user.getId());

        return StudentPaymentsResponse.builder()
                .payments(
                        payments.stream()
                                .map(this::mapToResponse)
                                .toList()
                )
                .totalSpent(calculateTotalByStatus(payments, PaymentStatus.PAID))
                .totalRefunded(calculateTotalByStatus(payments, PaymentStatus.REFUNDED))
                .currency("USD")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdminPaymentRowResponse> getAdminPayments(
            User user,
            String search,
            PaymentStatus status,
            int page,
            int size
    ) {
        if (user == null || user.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Only administrators can view all payments");
        }

        if (page < 0 || size < 1 || size > 100) {
            throw new BadRequestException("Invalid pagination parameters");
        }

        String normalizedSearch = search == null
                ? ""
                : search.trim().toLowerCase(Locale.ROOT);

        if (normalizedSearch.length() > 100) {
            throw new BadRequestException("Search must not exceed 100 characters");
        }

        Page<AdminPaymentRowResponse> result = paymentRepository.findAdminPayments(
                normalizedSearch,
                status,
                PageRequest.of(page, size)
        );

        return PageResponse.<AdminPaymentRowResponse>builder()
                .content(result.getContent())
                .page(result.getNumber())
                .size(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .last(result.isLast())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public AdminPaymentSummaryResponse getAdminPaymentSummary(User user) {
        if (user == null || user.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Only administrators can view payment statistics");
        }

        String currency = "USD";
        BigDecimal transactionTotal = paymentRepository.sumAmountsByCurrencyAndStatuses(
                currency,
                List.of(PaymentStatus.PAID, PaymentStatus.REFUNDED)
        );

        long paidCount = paymentRepository.countByCurrencyAndStatus(
                currency, PaymentStatus.PAID
        );
        long refundedCount = paymentRepository.countByCurrencyAndStatus(
                currency, PaymentStatus.REFUNDED
        );

        return new AdminPaymentSummaryResponse(
                transactionTotal == null ? BigDecimal.ZERO : transactionTotal,
                currency,
                paidCount,
                refundedCount
        );
    }

    @Override
    @Transactional(readOnly = true)
    public TutorPaymentsResponse getTutorPayments(User user, Long subjectId, PaymentStatus status, int page, int size) {
        if (user == null || user.getRole() != Role.TUTOR) {
            throw new AccessDeniedException("Only tutors can view tutor payments");
        }

        if (page < 0 || size < 1 || size > 100) {
            throw new BadRequestException("Invalid pagination parameters");
        }

        Long tutorUserId = user.getId();
        String currency = "USD";

        Page<TutorPaymentsResponse.PaymentRow> rows = paymentRepository
                .findTutorPayments(tutorUserId, subjectId, status, PageRequest.of(page, size))
                .map(payment -> {
                    Booking booking = payment.getBooking();
                    User student = booking.getStudent();

                    String studentName = (
                            (student.getName() == null ? "" : student.getName()) + " "
                                    + (student.getSurname() == null ? "" : student.getSurname())
                    ).trim();

                    return new TutorPaymentsResponse.PaymentRow(
                            payment.getId(),
                            booking.getId(),
                            studentName,
                            booking.getSubject().getName(),
                            payment.getAmount(),
                            payment.getCurrency(),
                            payment.getStatus(),
                            payment.getCreatedAt()
                    );
                });

        PageResponse<TutorPaymentsResponse.PaymentRow> payments =
                PageResponse.<TutorPaymentsResponse.PaymentRow>builder()
                        .content(rows.getContent())
                        .page(rows.getNumber())
                        .size(rows.getSize())
                        .totalElements(rows.getTotalElements())
                        .totalPages(rows.getTotalPages())
                        .last(rows.isLast())
                        .build();

        BigDecimal totalEarned = paymentRepository.sumTutorPaymentAmounts(
                tutorUserId, subjectId, PaymentStatus.PAID, currency
        );

        List<TutorPaymentsResponse.SubjectOption> subjects = paymentRepository
                .findTutorPaymentSubjects(tutorUserId)
                .stream()
                .map(subject -> new TutorPaymentsResponse.SubjectOption(
                        subject.getId(), subject.getName()
                ))
                .toList();

        return new TutorPaymentsResponse(
                payments,
                totalEarned == null ? BigDecimal.ZERO : totalEarned,
                currency,
                subjects
        );
    }

    private void ensureStudentOwner(User user, Booking booking) {
        if (!booking.getStudent().getId().equals(user.getId())) {
            throw new AccessDeniedException("Only the booking student can manage this payment");
        }
    }

    private BigDecimal resolveAmount(Booking booking) {
        return tutorSubjectRepository
                .findByTutorProfile_IdAndSubject_Id(
                        booking.getTutor().getId(),
                        booking.getSubject().getId()
                )
                .map(tutorSubject -> tutorSubject.getPrice())
                .orElseThrow(() -> new ConflictException("Tutor price is not available for this subject"));
    }

    private boolean isEligibleForCompensation(Booking booking) {
        if (booking.getStatus() == BookingStatus.NOT_HELD) {
            LessonNotHeldReason reason = booking.getNotHeldReason();

            if (reason == null) {
                return false;
            }

            return switch (reason) {
                case TUTOR_COULD_NOT_ATTEND, TECHNICAL_PROBLEM, OTHER -> true;
                case STUDENT_DID_NOT_ATTEND -> false;
            };
        }

        if (booking.getStatus() != BookingStatus.CANCELLED || booking.getCancelledAt() == null) {
            return false;
        }

        if (booking.getCancelledBy() == Role.TUTOR) {
            return true;
        }

        if (booking.getCancelledBy() != Role.STUDENT) {
            return false;
        }

        LocalDateTime cancellationDeadline = booking.getSlot().getStartTime().minusHours(6);

        return booking.getCancelledAt().isBefore(cancellationDeadline);
    }

    private PaymentResponse mapToResponse(Payment payment) {
        Booking booking = payment.getBooking();
        User tutorUser = booking.getTutor().getUser();

        boolean eligibleForCompensation =
                payment.getStatus() == PaymentStatus.PAID
                        && isEligibleForCompensation(booking);

        boolean canReschedule =
                payment.getStatus() == PaymentStatus.PAID
                        && (
                        eligibleForCompensation
                                || isEligibleForDirectReschedule(booking)
                );

        return PaymentResponse.builder()
                .id(payment.getId())
                .bookingId(booking.getId())
                .amount(payment.getAmount())
                .currency(payment.getCurrency())
                .status(payment.getStatus())
                .providerReference(payment.getProviderReference())
                .canRefund(eligibleForCompensation)
                .canReschedule(canReschedule)
                .subjectName(booking.getSubject().getName())
                .tutorName(tutorUser.getName() + " " + tutorUser.getSurname())
                .createdAt(payment.getCreatedAt())
                .build();
    }

    private BigDecimal calculateTotalByStatus(
            List<Payment> payments,
            PaymentStatus status) {

        return payments.stream()
                .filter(payment -> payment.getStatus() == status)
                .map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private boolean isEligibleForDirectReschedule(Booking booking) {
        return booking.getStatus() == BookingStatus.BOOKED
                && LocalDateTime.now().isBefore(
                booking.getSlot().getStartTime().minusHours(6)
        );
    }
}
