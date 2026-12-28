package mk.ukim.finki.tutorapp.model.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class TutorLessonMaterialsResponse {
    private Long bookingId;

    private Long subjectId;
    private String subjectName;

    private Long studentId;
    private String studentName;

    private LocalDateTime startTime;
    private LocalDateTime endTime;

    private List<LessonMaterialResponse> materials;
}
