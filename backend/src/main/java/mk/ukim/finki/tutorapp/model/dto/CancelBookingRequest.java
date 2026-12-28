package mk.ukim.finki.tutorapp.model.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CancelBookingRequest {
    @Size(max = 1000)
    private String reason;
}
