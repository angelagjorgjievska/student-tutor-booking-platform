package mk.ukim.finki.tutorapp.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder

public class TutorSubjectResponse {
    private Long id;

    private Long subjectId;
    private String subjectName;

    private BigDecimal price;
}
