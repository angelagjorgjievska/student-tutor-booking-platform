package mk.ukim.finki.tutorapp.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import mk.ukim.finki.tutorapp.model.enumerations.SubjectStatus;

import java.time.LocalDateTime;

@NoArgsConstructor
@AllArgsConstructor
@Data
@Builder
public class SubjectResponse{
    private Long id;
    private String name;
    private SubjectStatus status;
    private Long proposedByUserId;
    private String proposedByEmail;
    private String proposalReason;
    private LocalDateTime submittedAt;
    private Long reviewedByUserId;
    private String reviewedByEmail;
    private LocalDateTime reviewedAt;
    private String adminMessage;
    private long tutorCount;
}
