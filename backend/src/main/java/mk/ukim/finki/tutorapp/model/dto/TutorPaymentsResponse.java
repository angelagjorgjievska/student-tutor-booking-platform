package mk.ukim.finki.tutorapp.model.dto;

import mk.ukim.finki.tutorapp.model.enumerations.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record TutorPaymentsResponse(PageResponse<PaymentRow> payments, BigDecimal totalEarned, String currency, List<SubjectOption> subjects) {
    public record PaymentRow(
            Long id,
            Long bookingId,
            String studentName,
            String subjectName,
            BigDecimal amount,
            String currency,
            PaymentStatus status,
            LocalDateTime createdAt
    ) {
    }

    public record SubjectOption(Long id, String name) {
    }
}