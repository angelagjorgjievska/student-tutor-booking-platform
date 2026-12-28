package mk.ukim.finki.tutorapp.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class BookingRequest {
    @NotNull
    private Long slotId;

    @NotNull
    private Long subjectId;

    @NotBlank(message = "Lesson topic is required")
    @Size(max = 250, message = "Lesson topic must not exceed 250 characters")
    private String topic;
}
