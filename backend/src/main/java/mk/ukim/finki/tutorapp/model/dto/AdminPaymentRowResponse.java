package mk.ukim.finki.tutorapp.model.dto;

import mk.ukim.finki.tutorapp.model.enumerations.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AdminPaymentRowResponse(
        Long id,
        Long bookingId,
        String studentName,
        String tutorName,
        String studentEmail,
        String tutorEmail,
        String subjectName,
        BigDecimal amount,
        String currency,
        PaymentStatus status,
        LocalDateTime createdAt
) {
}