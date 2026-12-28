package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.config.GoogleMeetProperties;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@Service
public class GoogleMeetAuthorizationService {

    private static final String AUTHORIZATION_URL = "https://accounts.google.com/o/oauth2/v2/auth";

    private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";

    private static final String MEETING_SCOPE = "https://www.googleapis.com/auth/meetings.space.created";

    private final GoogleMeetProperties properties;

    private final RestClient tokenClient;

    private static final Duration STATE_LIFETIME = Duration.ofMinutes(10);

    private final Map<String, PendingAuthorization> pendingAuthorizations = new ConcurrentHashMap<>();

    private record PendingAuthorization(Long tutorUserId, Instant expiresAt) {
    }

    public GoogleMeetAuthorizationService(GoogleMeetProperties properties) {
        this.properties = properties;

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(10));

        this.tokenClient = RestClient.builder()
                .requestFactory(requestFactory)
                .build();
    }

    public String startAuthorization(Long tutorUserId) {
        Instant now = Instant.now();

        pendingAuthorizations.entrySet().removeIf(
                entry -> !entry.getValue().expiresAt().isAfter(now)
        );

        String state = UUID.randomUUID().toString();
        String authorizationUrl = buildAuthorizationUrl(state);

        pendingAuthorizations.put(
                state,
                new PendingAuthorization(tutorUserId, now.plus(STATE_LIFETIME))
        );

        return authorizationUrl;
    }

    public Long consumeState(String state) {
        if (state == null || state.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Missing Google authorization state."
            );
        }

        PendingAuthorization pending = pendingAuthorizations.remove(state);

        if (pending == null || !pending.expiresAt().isAfter(Instant.now())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Google authorization state is invalid or expired."
            );
        }

        return pending.tutorUserId();
    }

    public GoogleTokenResponse exchangeAuthorizationCode(String code) {
        LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("code", code);
        form.add("client_id", properties.clientId());
        form.add("client_secret", properties.clientSecret());
        form.add("redirect_uri", properties.redirectUri());
        form.add("grant_type", "authorization_code");

        return requestTokens(form);
    }

    public String refreshAccessToken(String refreshToken) {
        LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("refresh_token", refreshToken);
        form.add("client_id", properties.clientId());
        form.add("client_secret", properties.clientSecret());
        form.add("grant_type", "refresh_token");

        return requestTokens(form).accessToken();
    }

    private boolean isInvalidGrant(RestClientResponseException exception) {
        try {
            GoogleOAuthError response =
                    exception.getResponseBodyAs(GoogleOAuthError.class);
            return response != null && "invalid_grant".equals(response.error());
        } catch (RestClientException | IllegalStateException ignored) {
            return false;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GoogleOAuthError(String error) {
    }

    public static class GoogleReconnectRequiredException extends ResponseStatusException {

        public GoogleReconnectRequiredException() {
            super(HttpStatus.CONFLICT, "This tutor’s Google account needs to be reconnected.");
        }
    }

    private GoogleTokenResponse requestTokens(LinkedMultiValueMap<String, String> form) {

        GoogleTokenResponse tokens;

        try {
            tokens = tokenClient.post()
                    .uri(TOKEN_URL)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(GoogleTokenResponse.class);
        } catch (RestClientException exception) {
            if ("refresh_token".equals(form.getFirst("grant_type"))
                    && exception instanceof RestClientResponseException responseException
                    && isInvalidGrant(responseException)) {
                throw new GoogleReconnectRequiredException();
            }

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Unable to obtain a Google access token."
            );
        }

        if (tokens == null || tokens.accessToken() == null || tokens.accessToken().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Google did not return an access token."
            );
        }

        return tokens;
    }

    public record GoogleTokenResponse(@JsonProperty("access_token") String accessToken,
                                      @JsonProperty("refresh_token") String refreshToken,
                                      @JsonProperty("scope") String scope) {
        public boolean hasMeetingScope() {
            if (scope == null || scope.isBlank()) {
                return false;
            }

            return java.util.Arrays.stream(scope.trim().split("\\s+"))
                    .anyMatch(MEETING_SCOPE::equals);
        }
    }

    public String getGoogleEmail(String accessToken) {
        GoogleUserInfo userInfo;

        try {
            userInfo = tokenClient.get()
                    .uri("https://openidconnect.googleapis.com/v1/userinfo")
                    .headers(headers -> headers.setBearerAuth(accessToken))
                    .retrieve()
                    .body(GoogleUserInfo.class);
        } catch (RestClientException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Unable to read the connected Google account."
            );
        }

        if (userInfo == null || userInfo.email() == null || userInfo.email().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Google did not return an email address."
            );
        }

        return userInfo.email();
    }

    private record GoogleUserInfo(String email) {
    }

    public String buildAuthorizationUrl(String state) {
        return UriComponentsBuilder.fromUriString(AUTHORIZATION_URL)
                .queryParam("client_id", properties.clientId())
                .queryParam("redirect_uri", properties.redirectUri())
                .queryParam("response_type", "code")
                .queryParam("scope", "openid email " + MEETING_SCOPE)
                .queryParam("access_type", "offline")
                .queryParam("prompt", "select_account consent")
                .queryParam("state", state)
                .build()
                .encode()
                .toUriString();
    }
}