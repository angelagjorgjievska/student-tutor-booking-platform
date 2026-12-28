package mk.ukim.finki.tutorapp.model.dto;

import lombok.Builder;
import lombok.Data;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.Role;

import java.time.LocalDateTime;

@Data
@Builder
public class TutorCalendarSlotResponse {
    private Long id;
    private Long tutorId;

    private LocalDateTime start;
    private LocalDateTime end;

    private boolean booked;

    private Long bookingId;
    private String studentName;

    private BookingStatus bookingStatus;
    private Role cancelledBy;
    private boolean rescheduled;
    private boolean hasHistory;
}