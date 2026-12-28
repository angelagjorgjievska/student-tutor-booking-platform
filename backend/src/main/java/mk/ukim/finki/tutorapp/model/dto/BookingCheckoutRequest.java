package mk.ukim.finki.tutorapp.model.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class BookingCheckoutRequest {

    @NotNull(message = "Booking details are required")
    @Valid
    private BookingRequest booking;

    @NotNull(message = "Demo payment details are required")
    @Valid
    private DemoPaymentRequest payment;
}