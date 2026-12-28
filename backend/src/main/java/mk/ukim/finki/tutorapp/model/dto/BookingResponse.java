package mk.ukim.finki.tutorapp.model.dto;

import lombok.Builder;
import lombok.Data;
import mk.ukim.finki.tutorapp.model.enumerations.BookingIssueType;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.model.enumerations.BookingIssueStatus;
import mk.ukim.finki.tutorapp.model.enumerations.LessonNotHeldReason;
import java.time.LocalDateTime;


@Data
@Builder
public class BookingResponse {
    private Long id;

    private Long studentId;
    private String studentName;
    private String studentEmail;
    private Long tutorId;
    private Long slotId;

    private Long tutorUserId;
    private String tutorName;

    private String tutorImageUrl;

    private LocalDateTime startTime;
    private LocalDateTime endTime;

    private String subjectName;
    private String topic;

    private String meetLink;

    @com.fasterxml.jackson.annotation.JsonInclude(
            com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private String meetHostEmail;

    private BookingStatus status;
    private boolean awaitingTutorUpdate;

    private boolean reviewed;

    private BookingIssueType issueType;
    private Role issueReportedBy;
    private String issueDescription;

    private Role cancelledBy;
    private String cancellationReason;
    private java.time.LocalDateTime cancelledAt;

    private LessonNotHeldReason notHeldReason;
    private String notHeldDescription;
    private BookingIssueStatus issueStatus;

    private String issueResolution;
    private LocalDateTime issueResolvedAt;
    private Long issueResolvedByUserId;
    private String issueResolvedByName;
    private Long issueId;

    private String tutorResponse;
    private LocalDateTime tutorRespondedAt;
    private LocalDateTime tutorResponseUpdatedAt;
}
