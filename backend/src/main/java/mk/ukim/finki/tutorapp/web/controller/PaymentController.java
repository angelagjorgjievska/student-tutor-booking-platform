package mk.ukim.finki.tutorapp.web.controller;

import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.PaymentResponse;
import mk.ukim.finki.tutorapp.model.dto.StudentPaymentsResponse;
import mk.ukim.finki.tutorapp.model.enumerations.PaymentStatus;
import mk.ukim.finki.tutorapp.service.PaymentService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import mk.ukim.finki.tutorapp.model.dto.TutorPaymentsResponse;
import org.springframework.web.bind.annotation.RequestParam;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @GetMapping
    @PreAuthorize("hasRole('STUDENT')")
    public StudentPaymentsResponse getStudentPayments(
            @AuthenticationPrincipal(expression = "user") User user) {

        return paymentService.getStudentPayments(user);
    }

    @GetMapping("/tutor")
    @PreAuthorize("hasRole('TUTOR')")
    public TutorPaymentsResponse getTutorPayments(
            @AuthenticationPrincipal(expression = "user") User user,
            @RequestParam(name = "subjectId", required = false) Long subjectId,
            @RequestParam(name = "status", required = false) PaymentStatus status,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size
    ) {
        return paymentService.getTutorPayments(user, subjectId, status, page, size);
    }

    @GetMapping("/booking/{bookingId}")
    public PaymentResponse getPayment(@AuthenticationPrincipal(expression = "user") User user,
                                      @PathVariable Long bookingId) {
        return paymentService.getPaymentForBooking(user, bookingId);
    }

    @PostMapping("/booking/{bookingId}/refund")
    @PreAuthorize("hasRole('STUDENT')")
    public PaymentResponse refundPayment(
            @AuthenticationPrincipal(expression = "user") User user,
            @PathVariable Long bookingId
    ) {
        return paymentService.refundPayment(user, bookingId);
    }
}
