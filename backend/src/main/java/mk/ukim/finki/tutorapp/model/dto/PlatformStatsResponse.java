package mk.ukim.finki.tutorapp.model.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class PlatformStatsResponse {
    private long activeTutors;
    private long subjects;
    private long completedSessions;
    private Double averageRating;
}
