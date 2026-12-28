package mk.ukim.finki.tutorapp.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.time.Instant;

@Entity
@Table(name = "tutor_google_connections")
public class TutorGoogleConnection {

    @Id
    @Column(name = "tutor_user_id")
    private Long tutorUserId;

    @Column(name = "encrypted_refresh_token", nullable = false, columnDefinition = "text")
    private String encryptedRefreshToken;

    @Column(name = "connected_at", nullable = false)
    private Instant connectedAt;

    @Column(name = "google_email")
    private String googleEmail;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private Status status = Status.CONNECTED;

    protected TutorGoogleConnection() {
    }

    public TutorGoogleConnection(Long tutorUserId, String encryptedRefreshToken, Instant connectedAt) {
        this.tutorUserId = tutorUserId;
        this.encryptedRefreshToken = encryptedRefreshToken;
        this.connectedAt = connectedAt;
    }

    public String getEncryptedRefreshToken() {
        return encryptedRefreshToken;
    }

    public String getGoogleEmail() {
        return googleEmail;
    }

    public Status getStatus() {
        return status;
    }

    public enum Status {
        CONNECTED,
        RECONNECT_REQUIRED
    }

    public Long getTutorUserId() {
        return tutorUserId;
    }
}