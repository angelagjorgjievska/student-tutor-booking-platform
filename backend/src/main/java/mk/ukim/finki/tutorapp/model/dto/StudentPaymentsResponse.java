package mk.ukim.finki.tutorapp.model.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
public class StudentPaymentsResponse {

    private List<PaymentResponse> payments;

    private BigDecimal totalSpent;

    private BigDecimal totalRefunded;

    private String currency;
}