package mk.ukim.finki.tutorapp.model.dto;

import lombok.Builder;
import lombok.Data;
import mk.ukim.finki.tutorapp.model.enumerations.Role;

@Data
@Builder
public class BookingReliabilityResponse {
    private Role role;
    private long totalBookings;
    private long cancelledBookings;
    private double cancellationRate;
}
