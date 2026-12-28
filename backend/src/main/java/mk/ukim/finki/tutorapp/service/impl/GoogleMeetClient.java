package mk.ukim.finki.tutorapp.service.impl;

import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Component
public class GoogleMeetClient {

    private final RestClient restClient;

    public GoogleMeetClient() {
        SimpleClientHttpRequestFactory requestFactory =
                new SimpleClientHttpRequestFactory();

        requestFactory.setConnectTimeout(5_000);
        requestFactory.setReadTimeout(10_000);

        this.restClient = RestClient.builder()
                .baseUrl("https://meet.googleapis.com")
                .requestFactory(requestFactory)
                .build();
    }

    public String createMeetingLink(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            throw new IllegalArgumentException("Google access token is required.");
        }

        MeetingSpace space = restClient.post()
                .uri("/v2/spaces")
                .headers(headers -> headers.setBearerAuth(accessToken))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of())
                .retrieve()
                .body(MeetingSpace.class);

        if (space == null || space.meetingUri() == null || space.meetingUri().isBlank()) {
            throw new IllegalStateException("Google Meet did not return a meeting link.");
        }

        return space.meetingUri();
    }

    public record MeetingSpace(String meetingUri) {
    }
}