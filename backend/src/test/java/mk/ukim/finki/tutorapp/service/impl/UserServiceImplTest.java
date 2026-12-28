package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.dto.AuthResponse;
import mk.ukim.finki.tutorapp.model.dto.LoginRequest;
import mk.ukim.finki.tutorapp.model.dto.RegisterRequest;
import mk.ukim.finki.tutorapp.model.dto.UserResponse;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.model.exceptions.BadRequestException;
import mk.ukim.finki.tutorapp.model.exceptions.ConflictException;
import mk.ukim.finki.tutorapp.repository.UserRepository;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import mk.ukim.finki.tutorapp.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private TutorProfileRepository tutorProfileRepository;

    @Mock
    private Authentication authentication;

    private UserServiceImpl userService;

    @BeforeEach
    void setUp() {
        userService = new UserServiceImpl(
                userRepository,
                passwordEncoder,
                authenticationManager,
                jwtTokenProvider,
                tutorProfileRepository
        );
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"STUDENT", "TUTOR"})
    void registerCreatesUserWithEncodedPassword(Role role) {
        RegisterRequest request = registerRequest("ana@example.com", "password123", "password123", role);

        when(userRepository.existsByEmail(request.getEmail())).thenReturn(false);
        when(passwordEncoder.encode(request.getPassword())).thenReturn("encoded-password");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(10L);
            return user;
        });

        UserResponse response = userService.register(request);

        assertThat(response.getId()).isEqualTo(10L);
        assertThat(response.getUsername()).isEqualTo("ana@example.com");
        assertThat(response.getEmail()).isEqualTo("ana@example.com");
        verify(passwordEncoder).encode("password123");
        verify(userRepository).save(argThat(saved -> saved.getRole() == role
                && "encoded-password".equals(saved.getPassword())));
    }

    @Test
    void registerRejectsPasswordMismatch() {
        RegisterRequest request = registerRequest("ana@example.com", "password123", "different123", Role.STUDENT);

        assertThatThrownBy(() -> userService.register(request))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Passwords do not match");

        verify(userRepository, never()).save(any());
    }

    @Test
    void registerRejectsDuplicateEmail() {
        RegisterRequest request = registerRequest("ana@example.com", "password123", "password123", Role.STUDENT);

        when(userRepository.existsByEmail(request.getEmail())).thenReturn(true);

        assertThatThrownBy(() -> userService.register(request))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Email already exists");

        verify(userRepository, never()).save(any());
    }

    @Test
    void registerRejectsAdminSelfRegistration() {
        RegisterRequest request = registerRequest("admin@example.com", "password123", "password123", Role.ADMIN);

        assertThatThrownBy(() -> userService.register(request))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Admin users cannot self-register");

        verify(userRepository, never()).save(any());
    }

    @Test
    void loginReturnsTokenAndUser() {
        LoginRequest request = loginRequest("ana@example.com", "password123");
        User user = user(10L, request.getEmail(), Role.STUDENT);

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(authentication);
        when(jwtTokenProvider.generateToken(authentication)).thenReturn("jwt-token");
        when(userRepository.findByUsernameOrEmail(request.getEmail(), request.getEmail())).thenReturn(Optional.of(user));

        AuthResponse response = userService.login(request);

        assertThat(response.getToken()).isEqualTo("jwt-token");
        assertThat(response.getUser().getId()).isEqualTo(user.getId());
        assertThat(response.getUser().getEmail()).isEqualTo(user.getEmail());
        assertThat(response.getUser().getRole()).isEqualTo(Role.STUDENT);
        assertThat(response.getUser().getProfileImageUrl()).isNull();
        verify(tutorProfileRepository, never()).findByUser_Id(any());
    }

    @Test
    void tutorLoginReturnsProfileImage() {
        LoginRequest request = loginRequest("tutor@example.com", "password123");
        User user = user(20L, request.getEmail(), Role.TUTOR);
        TutorProfile profile = new TutorProfile();
        profile.setProfileImageUrl("/avatars/tutor.png");

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(authentication);
        when(jwtTokenProvider.generateToken(authentication)).thenReturn("jwt-token");
        when(userRepository.findByUsernameOrEmail(request.getEmail(), request.getEmail())).thenReturn(Optional.of(user));
        when(tutorProfileRepository.findByUser_Id(user.getId())).thenReturn(Optional.of(profile));

        AuthResponse response = userService.login(request);

        assertThat(response.getToken()).isEqualTo("jwt-token");
        assertThat(response.getUser().getRole()).isEqualTo(Role.TUTOR);
        assertThat(response.getUser().getProfileImageUrl()).isEqualTo("/avatars/tutor.png");
    }

    @Test
    void newlyRegisteredTutorCanLoginWithoutProfile() {
        LoginRequest request = loginRequest("tutor@example.com", "password123");
        User user = user(20L, request.getEmail(), Role.TUTOR);

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(authentication);
        when(jwtTokenProvider.generateToken(authentication)).thenReturn("jwt-token");
        when(userRepository.findByUsernameOrEmail(request.getEmail(), request.getEmail())).thenReturn(Optional.of(user));
        when(tutorProfileRepository.findByUser_Id(user.getId())).thenReturn(Optional.empty());

        AuthResponse response = userService.login(request);

        assertThat(response.getToken()).isEqualTo("jwt-token");
        assertThat(response.getUser().getId()).isEqualTo(user.getId());
        assertThat(response.getUser().getRole()).isEqualTo(Role.TUTOR);
        assertThat(response.getUser().getProfileImageUrl()).isNull();
    }

    @Test
    void loginPropagatesBadCredentials() {
        LoginRequest request = loginRequest("ana@example.com", "wrong-password");

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThatThrownBy(() -> userService.login(request))
                .isInstanceOf(BadCredentialsException.class);

        verify(jwtTokenProvider, never()).generateToken(any());
    }

    private RegisterRequest registerRequest(String email, String password, String repeatPassword, Role role) {
        RegisterRequest request = new RegisterRequest();
        request.setName("Ana");
        request.setSurname("Petrova");
        request.setEmail(email);
        request.setPassword(password);
        request.setRepeatPassword(repeatPassword);
        request.setRole(role);
        return request;
    }

    private LoginRequest loginRequest(String email, String password) {
        LoginRequest request = new LoginRequest();
        request.setEmail(email);
        request.setPassword(password);
        return request;
    }

    private User user(Long id, String email, Role role) {
        return User.builder()
                .id(id)
                .name("Ana")
                .surname("Petrova")
                .username(email)
                .email(email)
                .password("encoded-password")
                .role(role)
                .build();
    }
}
