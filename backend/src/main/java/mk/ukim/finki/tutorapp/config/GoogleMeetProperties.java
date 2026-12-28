package mk.ukim.finki.tutorapp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "google.meet")
public record GoogleMeetProperties(
        String clientId,
        String clientSecret,
        String redirectUri
) {
}