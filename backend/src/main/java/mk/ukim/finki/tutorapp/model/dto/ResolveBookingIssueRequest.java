package mk.ukim.finki.tutorapp.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.LessonNotHeldReason;


@Data
public class ResolveBookingIssueRequest {

    @NotBlank(message = "Please explain how this issue was resolved")
    @Size(max = 1000, message = "Resolution must not exceed 1000 characters")
    private String resolution;

    private BookingStatus correctedStatus;

    private LessonNotHeldReason notHeldReason;
}