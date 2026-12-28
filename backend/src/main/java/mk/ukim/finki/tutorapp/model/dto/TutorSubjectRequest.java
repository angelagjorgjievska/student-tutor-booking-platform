package mk.ukim.finki.tutorapp.model.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class TutorSubjectRequest {
    @NotNull
    private Long subjectId;

    @NotNull
    @Positive
    private BigDecimal price;
}
