package mk.ukim.finki.tutorapp.service.impl;

import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.*;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.model.exceptions.BadRequestException;
import mk.ukim.finki.tutorapp.model.exceptions.ConflictException;
import mk.ukim.finki.tutorapp.model.exceptions.ResourceNotFoundException;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import mk.ukim.finki.tutorapp.repository.UserRepository;
import mk.ukim.finki.tutorapp.security.JwtTokenProvider;
import mk.ukim.finki.tutorapp.service.UserService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import mk.ukim.finki.tutorapp.model.dto.UpdateAccountRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import mk.ukim.finki.tutorapp.model.TutorProfile;

import java.util.Locale;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final TutorProfileRepository tutorProfileRepository;


    @Override
    @Transactional
    public UserResponse register(RegisterRequest request) {
        if (!request.getPassword().equals(request.getRepeatPassword())) {
            throw new BadRequestException("Passwords do not match");
        }

        if (request.getRole() == Role.ADMIN) {
            throw new BadRequestException("Admin users cannot self-register");
        }

        if (userRepository.existsByEmail(request.getEmail())) {
            throw new ConflictException("Email already exists");
        }

        User user = User.builder()
                .username(request.getEmail())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .name(request.getName())
                .surname(request.getSurname())
                .role(request.getRole())
                .build();

        User savedUser = userRepository.save(user);

        if (savedUser.getRole() == Role.TUTOR) {
            TutorProfile profile = new TutorProfile();
            profile.setUser(savedUser);
            profile.setAverageRating(0.0);
            profile.setTotalSessions(0);

            tutorProfileRepository.save(profile);
        }

        return mapToUserResponse(savedUser);
    }

    @Override
    public AuthResponse login(LoginRequest request) {
        var authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getEmail(),
                        request.getPassword()
                )
        );

        String token = jwtTokenProvider.generateToken(authentication);

        User user = userRepository
                .findByUsernameOrEmail(
                        request.getEmail(),
                        request.getEmail()
                )
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found")
                );

        return AuthResponse.builder()
                .token(token)
                .user(mapToUserResponse(user))
                .build();
    }

    @Override
    public Optional<User> findById(Long id) {
        return userRepository.findById(id);
    }

    @Override
    public Optional<User> findByUsername(String username) {
        return userRepository.findByUsername(username);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(email);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getMyAccount(User user) {
        User account = userRepository.findById(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        return mapToUserResponse(account);
    }

    @Override
    @Transactional
    public UserResponse updateMyAccount(User user, UpdateAccountRequest request) {
        User account = userRepository.findById(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        account.setName(request.getName().trim());
        account.setSurname(request.getSurname().trim());

        return mapToUserResponse(userRepository.save(account));
    }

    @Override
    public void changePassword(User user, ChangePasswordRequest request) {
        User account = userRepository.findById(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!request.getNewPassword().equals(request.getRepeatPassword())) {
            throw new BadRequestException("Passwords do not match");
        }

        if (!passwordEncoder.matches(request.getCurrentPassword(), account.getPassword())) {
            throw new BadRequestException("Current password is incorrect");
        }

        if (request.getNewPassword()
                .getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadRequestException("New password is too long for the supported password encoding");
        }

        if (passwordEncoder.matches(request.getNewPassword(), account.getPassword())) {
            throw new BadRequestException("New password must be different from your current password");
        }

        account.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(account);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserResponse> getUsers(String search, Role role, int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new BadRequestException("Invalid pagination parameters");
        }

        if (role != null && role != Role.STUDENT && role != Role.TUTOR) {
            throw new BadRequestException("Only student and tutor roles can be selected");
        }

        String normalizedSearch = search == null
                ? ""
                : search.trim().toLowerCase(Locale.ROOT);

        if (normalizedSearch.length() > 100) {
            throw new BadRequestException(
                    "Search must not exceed 100 characters"
            );
        }

        Specification<User> specification = (root, query, builder) ->
                root.get("role").in(Role.STUDENT, Role.TUTOR);

        if (role != null) {
            specification = specification.and(
                    (root, query, builder) ->
                            builder.equal(root.get("role"), role)
            );
        }

        if (!normalizedSearch.isEmpty()) {
            String pattern = "%" + normalizedSearch + "%";

            specification = specification.and(
                    (root, query, builder) -> {
                        var fullName = builder.concat(
                                builder.concat(
                                        builder.coalesce(
                                                root.<String>get("name"),
                                                ""
                                        ),
                                        " "
                                ),
                                builder.coalesce(
                                        root.<String>get("surname"),
                                        ""
                                )
                        );

                        return builder.or(
                                builder.like(
                                        builder.lower(fullName),
                                        pattern
                                ),
                                builder.like(
                                        builder.lower(root.<String>get("email")),
                                        pattern
                                )
                        );
                    }
            );
        }

        Page<User> result = userRepository.findAll(
                specification,
                PageRequest.of(
                        page,
                        size,
                        Sort.by(Sort.Direction.DESC, "id")
                )
        );

        return PageResponse.<UserResponse>builder()
                .content(
                        result.getContent()
                                .stream()
                                .map(this::mapToUserResponse)
                                .toList()
                )
                .page(result.getNumber())
                .size(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .last(result.isLast())
                .build();
    }

    private UserResponse mapToUserResponse(User user) {
        String profileImageUrl = null;

        if (user.getRole() == Role.TUTOR) {
            profileImageUrl = tutorProfileRepository
                    .findByUser_Id(user.getId())
                    .map(profile -> profile.getProfileImageUrl())
                    .orElse(null);
        }

        return UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .name(user.getName())
                .surname(user.getSurname())
                .dateOfBirth(user.getDateOfBirth())
                .role(user.getRole())
                .profileImageUrl(profileImageUrl)
                .build();
    }
}
