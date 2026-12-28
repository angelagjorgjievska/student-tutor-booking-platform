package mk.ukim.finki.tutorapp.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class DemoPaymentRequest {

    @NotBlank(message = "Demo payment token is required")
    @Pattern(
            regexp = "demo-approved|demo-declined",
            message = "Invalid demo payment token"
    )
    private String token;
}