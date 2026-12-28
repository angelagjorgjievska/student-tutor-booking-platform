package mk.ukim.finki.tutorapp.model.dto;

import java.math.BigDecimal;

public record AdminPaymentSummaryResponse(
        BigDecimal transactionTotal,
        String currency,
        long paidCount,
        long refundedCount
) {
}