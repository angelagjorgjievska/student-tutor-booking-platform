package mk.ukim.finki.tutorapp.web.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.ChangePasswordRequest;
import mk.ukim.finki.tutorapp.model.dto.UpdateAccountRequest;
import mk.ukim.finki.tutorapp.model.dto.UserResponse;
import mk.ukim.finki.tutorapp.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/me")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class UserController {

    private final UserService userService;

    @GetMapping
    public UserResponse getMyAccount(@AuthenticationPrincipal(expression = "user") User user) {
        return userService.getMyAccount(user);
    }

    @PutMapping
    public UserResponse updateMyAccount(@AuthenticationPrincipal(expression = "user") User user,
                                        @Valid @RequestBody UpdateAccountRequest request) {
        return userService.updateMyAccount(user, request);
    }

    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal(expression = "user") User user,
                                               @Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(user, request);

        return ResponseEntity.noContent().build();
    }
}