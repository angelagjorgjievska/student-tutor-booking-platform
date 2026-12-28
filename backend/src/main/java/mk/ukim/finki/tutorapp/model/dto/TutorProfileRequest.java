package mk.ukim.finki.tutorapp.model.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class TutorProfileRequest {
    @Size(max = 120)
    private String headline;

    @Size(max = 2000)
    private String bio;

    @Size(max = 500)
    private String profileImageUrl;
}
