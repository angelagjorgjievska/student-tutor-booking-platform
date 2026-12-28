package mk.ukim.finki.tutorapp.model.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class SlotResponse {
    private Long id;
    private Long tutorId;
    private LocalDateTime start;
    private LocalDateTime end;
    private boolean booked;
}
