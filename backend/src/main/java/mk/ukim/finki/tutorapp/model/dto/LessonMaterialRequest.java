package mk.ukim.finki.tutorapp.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import mk.ukim.finki.tutorapp.model.enumerations.LessonMaterialType;

@Data
public class LessonMaterialRequest {
    @NotNull
    private LessonMaterialType type;

    @NotBlank
    @Size(max = 120)
    private String title;

    @Size(max = 5000)
    private String content;

    @Size(max = 1000)
    private String fileUrl;

    @Size(max = 255)
    private String originalFileName;
}
