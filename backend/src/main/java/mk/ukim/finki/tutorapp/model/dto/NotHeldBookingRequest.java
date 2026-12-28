package mk.ukim.finki.tutorapp.model.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import mk.ukim.finki.tutorapp.model.enumerations.LessonNotHeldReason;

@Data
public class NotHeldBookingRequest {

    @NotNull
    private LessonNotHeldReason reason;

    @Size(max = 1000)
    private String description;
}