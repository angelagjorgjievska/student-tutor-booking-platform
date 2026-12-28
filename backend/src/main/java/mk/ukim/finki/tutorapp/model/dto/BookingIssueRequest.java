package mk.ukim.finki.tutorapp.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import mk.ukim.finki.tutorapp.model.enumerations.BookingIssueType;

@Data
public class BookingIssueRequest {
    @NotNull
    private BookingIssueType issueType;

    @NotBlank(message = "Please describe what happened.")
    @Size(max = 1000)
    private String description;
}
