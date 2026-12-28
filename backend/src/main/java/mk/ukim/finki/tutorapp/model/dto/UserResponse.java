package mk.ukim.finki.tutorapp.model.dto;

import lombok.Builder;
import lombok.Data;
import mk.ukim.finki.tutorapp.model.enumerations.Role;

import java.time.LocalDate;

@Data
@Builder
public class UserResponse {
    private Long id;
    private String username;
    private LocalDate dateOfBirth;
    private String email;
    private String name;
    private String surname;
    private Role role;
    private String profileImageUrl;
}
