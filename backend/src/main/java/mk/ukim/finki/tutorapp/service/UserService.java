package mk.ukim.finki.tutorapp.service;

import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.*;
import mk.ukim.finki.tutorapp.model.enumerations.Role;

import java.util.Optional;

public interface UserService {
    UserResponse register(RegisterRequest request);
    AuthResponse login(LoginRequest request);

    Optional<User> findById(Long id);
    Optional<User> findByUsername(String username);
    Optional<User> findByEmail(String email);

    UserResponse getMyAccount(User user);

    UserResponse updateMyAccount(User user, UpdateAccountRequest request);

    void changePassword(User user, ChangePasswordRequest request);

    PageResponse<UserResponse> getUsers(String search, Role role, int page, int size);
}
