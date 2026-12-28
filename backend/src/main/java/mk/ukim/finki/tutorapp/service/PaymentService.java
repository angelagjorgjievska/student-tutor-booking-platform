package mk.ukim.finki.tutorapp.service;

import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.*;
import mk.ukim.finki.tutorapp.model.enumerations.PaymentStatus;
import mk.ukim.finki.tutorapp.model.dto.TutorPaymentsResponse;

public interface PaymentService {
    PaymentResponse getPaymentForBooking(User user, Long bookingId);

    PaymentResponse createPaidDemoPayment(User user, Long bookingId, String providerReference);

    PaymentResponse refundPayment(User user, Long bookingId);

    StudentPaymentsResponse getStudentPayments(User user);

    PageResponse<AdminPaymentRowResponse> getAdminPayments(
            User user,
            String search,
            PaymentStatus status,
            int page,
            int size
    );

    AdminPaymentSummaryResponse getAdminPaymentSummary(User user);

    TutorPaymentsResponse getTutorPayments(User user, Long subjectId, PaymentStatus status, int page, int size);
}
