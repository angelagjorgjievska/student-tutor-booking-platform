package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.model.Booking;
import mk.ukim.finki.tutorapp.model.TutorGoogleConnection;
import mk.ukim.finki.tutorapp.repository.TutorGoogleConnectionRepository;
import mk.ukim.finki.tutorapp.service.MeetingLinkService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class GoogleMeetingLinkService implements MeetingLinkService {

    private final TutorGoogleConnectionRepository connectionRepository;
    private final GoogleMeetTokenEncryption tokenEncryption;
    private final GoogleMeetAuthorizationService authorizationService;
    private final GoogleMeetClient googleMeetClient;
    private final GoogleMeetReconnectService reconnectService;

    public GoogleMeetingLinkService(
            TutorGoogleConnectionRepository connectionRepository,
            GoogleMeetTokenEncryption tokenEncryption,
            GoogleMeetAuthorizationService authorizationService,
            GoogleMeetClient googleMeetClient,
            GoogleMeetReconnectService reconnectService
    ) {
        this.connectionRepository = connectionRepository;
        this.tokenEncryption = tokenEncryption;
        this.authorizationService = authorizationService;
        this.googleMeetClient = googleMeetClient;
        this.reconnectService = reconnectService;
    }

    @Override
    public MeetingLink createMeetingLink(Booking booking) {
        Long tutorUserId = booking.getTutor().getUser().getId();

        var connection = connectionRepository.findById(tutorUserId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "This tutor must connect a Google account before accepting bookings."
                ));

        if (connection.getStatus() == TutorGoogleConnection.Status.RECONNECT_REQUIRED) {
            throw new GoogleMeetAuthorizationService.GoogleReconnectRequiredException();
        }

        String encryptedRefreshToken = connection.getEncryptedRefreshToken();
        String refreshToken = tokenEncryption.decrypt(encryptedRefreshToken);

        String accessToken;
        try {
            accessToken = authorizationService.refreshAccessToken(refreshToken);
        } catch (GoogleMeetAuthorizationService.GoogleReconnectRequiredException exception) {
            reconnectService.requireReconnect(tutorUserId, encryptedRefreshToken);
            throw exception;
        }

        String meetingUrl = googleMeetClient.createMeetingLink(accessToken);
        return new MeetingLink(meetingUrl, connection.getGoogleEmail());
    }
}