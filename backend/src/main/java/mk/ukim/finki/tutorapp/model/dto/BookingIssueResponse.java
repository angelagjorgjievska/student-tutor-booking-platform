package mk.ukim.finki.tutorapp.model.dto;

import lombok.Builder;
import lombok.Data;
import mk.ukim.finki.tutorapp.model.enumerations.BookingIssueStatus;
import mk.ukim.finki.tutorapp.model.enumerations.BookingIssueType;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.LessonNotHeldReason;

import java.time.LocalDateTime;

@Data
@Builder
public class BookingIssueResponse {

    private Long id;
    private Long bookingId;
    private Long slotId;

    private String studentName;
    private String studentEmail;
    private String tutorName;
    private String tutorEmail;
    private String subjectName;

    private LocalDateTime startTime;
    private LocalDateTime endTime;

    private boolean currentSlot;
    private BookingStatus currentBookingStatus;

    private BookingIssueStatus issueStatus;
    private BookingIssueType issueType;
    private String issueDescription;
    private LocalDateTime reportedAt;

    private LessonNotHeldReason notHeldReason;
    private String notHeldDescription;
    private String cancellationReason;

    private String issueResolution;
    private LocalDateTime issueResolvedAt;
    private String issueResolvedByName;

    private String tutorResponse;
    private LocalDateTime tutorRespondedAt;
    private LocalDateTime tutorResponseUpdatedAt;

    private boolean canCorrectOutcome;
}
