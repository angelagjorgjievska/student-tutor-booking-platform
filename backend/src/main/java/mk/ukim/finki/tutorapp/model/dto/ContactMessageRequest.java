package mk.ukim.finki.tutorapp.model.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ContactMessageRequest {

    @NotBlank(message = "Please enter your name.")
    @Size(max = 100, message = "Name must not exceed 100 characters.")
    private String name;

    @NotBlank(message = "Please enter your email address.")
    @Email(message = "Please enter a valid email address.")
    @Size(max = 254, message = "Email must not exceed 254 characters.")
    private String email;

    @NotBlank(message = "Please enter a subject.")
    @Size(max = 150, message = "Subject must not exceed 150 characters.")
    private String subject;

    @NotBlank(message = "Please enter your message.")
    @Size(max = 3000, message = "Message must not exceed 3000 characters.")
    private String message;
}