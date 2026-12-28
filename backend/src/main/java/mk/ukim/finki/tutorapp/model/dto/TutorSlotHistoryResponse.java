package mk.ukim.finki.tutorapp.model.dto;

import lombok.Builder;
import lombok.Data;
import mk.ukim.finki.tutorapp.model.enumerations.BookingHistoryAction;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.Role;

import java.time.LocalDateTime;

@Data
@Builder
public class TutorSlotHistoryResponse {

    private Long id;
    private Long bookingId;
    private String studentName;

    private BookingHistoryAction action;
    private Role changedByRole;
    private LocalDateTime createdAt;
    private String reason;

    private BookingStatus previousStatus;
    private BookingStatus newStatus;

    private Long previousSlotId;
    private Long newSlotId;

    private LocalDateTime previousStartTime;
    private LocalDateTime previousEndTime;
    private LocalDateTime newStartTime;
    private LocalDateTime newEndTime;
}