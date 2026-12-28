package mk.ukim.finki.tutorapp.web.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.dto.AuthResponse;
import mk.ukim.finki.tutorapp.model.dto.LoginRequest;
import mk.ukim.finki.tutorapp.model.dto.RegisterRequest;
import mk.ukim.finki.tutorapp.model.dto.UserResponse;
import mk.ukim.finki.tutorapp.service.UserService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;

    @PostMapping("/register")
    public UserResponse register(@Valid @RequestBody RegisterRequest request){
        return userService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request){
        return userService.login(request);
    }

}
