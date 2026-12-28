package mk.ukim.finki.tutorapp.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class TutorIssueResponseRequest {

    @NotBlank(message = "Please enter your response")
    @Size(
            max = 1000,
            message = "Response must not exceed 1000 characters"
    )
    private String response;
}