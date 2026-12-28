package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.model.TutorGoogleConnection;
import mk.ukim.finki.tutorapp.repository.TutorGoogleConnectionRepository;
import mk.ukim.finki.tutorapp.service.impl.GoogleMeetAuthorizationService.GoogleReconnectRequiredException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class GoogleMeetConnectionCheck {

    private static final Logger log = LoggerFactory.getLogger(GoogleMeetConnectionCheck.class);

    private final TutorGoogleConnectionRepository connectionRepository;
    private final GoogleMeetTokenEncryption tokenEncryption;
    private final GoogleMeetAuthorizationService authorizationService;

    private final GoogleMeetReconnectService reconnectService;

    public GoogleMeetConnectionCheck(
            TutorGoogleConnectionRepository connectionRepository,
            GoogleMeetTokenEncryption tokenEncryption,
            GoogleMeetAuthorizationService authorizationService,
            GoogleMeetReconnectService reconnectService
    ) {
        this.connectionRepository = connectionRepository;
        this.tokenEncryption = tokenEncryption;
        this.authorizationService = authorizationService;
        this.reconnectService = reconnectService;
    }

    @Scheduled(
            initialDelayString = "${google.meet.connection-check-delay-ms:900000}",
            fixedDelayString = "${google.meet.connection-check-delay-ms:900000}"
    )
    public void checkConnectedAccounts() {
        var connections = connectionRepository.findAllByStatus(
                TutorGoogleConnection.Status.CONNECTED
        );

        for (TutorGoogleConnection connection : connections) {
            try {
                checkConnection(connection);
            } catch (RuntimeException exception) {
                log.warn("Google Meet connection check failed for tutor user {} ({})",
                        connection.getTutorUserId(), exception.getClass().getSimpleName());
            }
        }
    }

    private void checkConnection(TutorGoogleConnection connection) {
        String encryptedRefreshToken = connection.getEncryptedRefreshToken();
        String refreshToken = tokenEncryption.decrypt(encryptedRefreshToken);

        try {
            authorizationService.refreshAccessToken(refreshToken);
        } catch (GoogleReconnectRequiredException exception) {
            reconnectService.requireReconnect(
                    connection.getTutorUserId(), encryptedRefreshToken
            );
        }
    }
}