package mk.ukim.finki.tutorapp.web.controller;

import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.service.impl.GoogleMeetAuthorizationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import mk.ukim.finki.tutorapp.repository.TutorGoogleConnectionRepository;
import mk.ukim.finki.tutorapp.service.impl.GoogleMeetTokenEncryption;
import org.springframework.web.bind.annotation.DeleteMapping;
import mk.ukim.finki.tutorapp.model.TutorGoogleConnection;

import java.net.URI;

@RestController
@RequestMapping("/api/integrations/google")
public class GoogleMeetIntegrationController {

    private static final URI TUTOR_SETTINGS_URL =
            URI.create("http://localhost:5173/tutor/settings");

    private final GoogleMeetAuthorizationService authorizationService;
    private final GoogleMeetTokenEncryption tokenEncryption;
    private final TutorGoogleConnectionRepository connectionRepository;

    public GoogleMeetIntegrationController(
            GoogleMeetAuthorizationService authorizationService,
            GoogleMeetTokenEncryption tokenEncryption,
            TutorGoogleConnectionRepository connectionRepository
    ) {
        this.authorizationService = authorizationService;
        this.tokenEncryption = tokenEncryption;
        this.connectionRepository = connectionRepository;
    }

    @PostMapping("/connect")
    public GoogleConnectResponse connect(
            @AuthenticationPrincipal(expression = "user") User user) {
        String authorizationUrl = authorizationService.startAuthorization(user.getId());
        return new GoogleConnectResponse(authorizationUrl);
    }

    @GetMapping("/status")
    public GoogleConnectionStatusResponse getStatus(@AuthenticationPrincipal(expression = "user") User user) {
        return connectionRepository.findById(user.getId())
                .map(connection -> new GoogleConnectionStatusResponse(
                        connection.getStatus() == TutorGoogleConnection.Status.CONNECTED,
                        connection.getGoogleEmail(),
                        connection.getStatus() == TutorGoogleConnection.Status.RECONNECT_REQUIRED
                ))
                .orElseGet(() -> new GoogleConnectionStatusResponse(false, null, false));
    }

    @DeleteMapping("/connection")
    public ResponseEntity<Void> disconnect(@AuthenticationPrincipal(expression = "user") User user) {
        connectionRepository.deleteById(user.getId());
        return ResponseEntity.noContent().build();
    }

    public record GoogleConnectionStatusResponse(boolean connected, String googleEmail, boolean reconnectRequired) {
    }

    @GetMapping("/callback")
    public ResponseEntity<Void> callback(@RequestParam(name = "state", required = false) String state,
                                         @RequestParam(name = "code", required = false) String code,
                                         @RequestParam(name = "error", required = false) String error) {
        Long tutorUserId = authorizationService.consumeState(state);

        if ("access_denied".equals(error)) {
            return ResponseEntity.status(HttpStatus.SEE_OTHER)
                    .location(URI.create(TUTOR_SETTINGS_URL + "?googleConnection=cancelled"))
                    .build();
        }

        if (error != null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Google authorization was not completed."
            );
        }

        if (code == null || code.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Missing Google authorization code."
            );
        }

        var tokens = authorizationService.exchangeAuthorizationCode(code);

        if (!tokens.hasMeetingScope()) {
            return ResponseEntity.status(HttpStatus.SEE_OTHER)
                    .location(URI.create(TUTOR_SETTINGS_URL + "?googleConnection=missingMeetScope"))
                    .build();
        }

        String refreshToken = tokens.refreshToken();

        if (refreshToken == null || refreshToken.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Google did not return a refresh token."
            );
        }

        String encryptedRefreshToken = tokenEncryption.encrypt(refreshToken);
        String googleEmail = authorizationService.getGoogleEmail(tokens.accessToken());
        connectionRepository.saveConnection(tutorUserId, encryptedRefreshToken, googleEmail);

        return ResponseEntity.status(HttpStatus.SEE_OTHER)
                .location(TUTOR_SETTINGS_URL)
                .build();
    }

    public record GoogleConnectResponse(String authorizationUrl) {
    }
}