package mk.ukim.finki.tutorapp.model.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SubjectReviewRequest {

    @Size(max = 1000)
    private String adminMessage;
}
