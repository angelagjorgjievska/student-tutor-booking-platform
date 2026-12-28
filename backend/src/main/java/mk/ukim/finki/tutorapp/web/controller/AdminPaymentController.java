package mk.ukim.finki.tutorapp.web.controller;

import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.AdminPaymentRowResponse;
import mk.ukim.finki.tutorapp.model.dto.AdminPaymentSummaryResponse;
import mk.ukim.finki.tutorapp.model.dto.PageResponse;
import mk.ukim.finki.tutorapp.model.enumerations.PaymentStatus;
import mk.ukim.finki.tutorapp.service.PaymentService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/payments")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminPaymentController {

    private final PaymentService paymentService;

    @GetMapping
    public PageResponse<AdminPaymentRowResponse> getPayments(
            @AuthenticationPrincipal(expression = "user") User user,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) PaymentStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return paymentService.getAdminPayments(user, search, status, page, size);
    }

    @GetMapping("/summary")
    public AdminPaymentSummaryResponse getPaymentSummary(
            @AuthenticationPrincipal(expression = "user") User user
    ) {
        return paymentService.getAdminPaymentSummary(user);
    }
}