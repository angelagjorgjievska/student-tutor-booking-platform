package mk.ukim.finki.tutorapp.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ReviewReplyRequest {

    @NotBlank(message = "Please enter a reply")
    @Size(
            max = 1000,
            message = "Reply must not exceed 1000 characters"
    )
    private String reply;
}