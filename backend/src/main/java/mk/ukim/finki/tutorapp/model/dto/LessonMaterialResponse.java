package mk.ukim.finki.tutorapp.model.dto;

import lombok.Builder;
import lombok.Data;
import mk.ukim.finki.tutorapp.model.enumerations.LessonMaterialType;

import java.time.LocalDateTime;

@Data
@Builder
public class LessonMaterialResponse {
    private Long id;
    private Long bookingId;
    private Long tutorId;
    private Long studentId;
    private LessonMaterialType type;
    private String title;
    private String content;
    private String fileUrl;
    private String originalFileName;
    private LocalDateTime createdAt;
}
