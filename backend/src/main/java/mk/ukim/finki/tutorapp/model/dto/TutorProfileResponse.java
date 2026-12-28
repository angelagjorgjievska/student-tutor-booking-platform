package mk.ukim.finki.tutorapp.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@NoArgsConstructor
@AllArgsConstructor
@Data
@Builder
public class TutorProfileResponse {
    private Long id;
    private Long userId;

    private String name;
    private String surname;
    private String email;

    private String headline;
    private String bio;

    private String profileImageUrl;
    private Double averageRating;
    private Long reviewCount;
    private LocalDateTime nextAvailableSlot;
    private String availabilityLabel;
    private Double tutorCancellationRate;

    private List<TutorSubjectResponse> subjects;
    private Integer totalSessions;
}
