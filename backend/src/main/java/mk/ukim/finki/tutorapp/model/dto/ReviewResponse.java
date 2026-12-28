package mk.ukim.finki.tutorapp.model.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class ReviewResponse {
    private Long id;
    private Long bookingId;
    private Long tutorId;
    private Long studentId;
    private String studentName;
    private String studentSurname;
    private String subjectName;
    private Integer rating;
    private String comment;
    private LocalDateTime createdAt;
    private String tutorReply;
    private LocalDateTime tutorRepliedAt;
}
