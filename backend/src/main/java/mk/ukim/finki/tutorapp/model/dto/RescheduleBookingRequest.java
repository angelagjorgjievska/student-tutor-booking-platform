package mk.ukim.finki.tutorapp.model.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public class RescheduleBookingRequest {

    @NotNull(message = "Please select a new slot")
    @Positive(message = "Slot ID must be positive")
    private Long slotId;
}