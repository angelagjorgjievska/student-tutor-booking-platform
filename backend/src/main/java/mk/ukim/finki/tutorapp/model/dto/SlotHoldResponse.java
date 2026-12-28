package mk.ukim.finki.tutorapp.model.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class SlotHoldResponse {
    private Long slotId;
    private LocalDateTime heldUntil;
}