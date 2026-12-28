package mk.ukim.finki.tutorapp.repository;

import mk.ukim.finki.tutorapp.model.TutorGoogleConnection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import java.util.List;

public interface TutorGoogleConnectionRepository extends JpaRepository<TutorGoogleConnection, Long> {
    @Transactional
    @Modifying
    @Query(value = """
        insert into tutor_google_connections
            (tutor_user_id, encrypted_refresh_token, connected_at, google_email)
        values (:tutorUserId, :encryptedRefreshToken, current_timestamp, :googleEmail)
        on conflict (tutor_user_id) do update
        set encrypted_refresh_token = excluded.encrypted_refresh_token,
            connected_at = excluded.connected_at,
            google_email = excluded.google_email,
            status = 'CONNECTED'
        """, nativeQuery = true)
    void saveConnection(
            @Param("tutorUserId") Long tutorUserId,
            @Param("encryptedRefreshToken") String encryptedRefreshToken,
            @Param("googleEmail") String googleEmail
    );

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @Modifying
    @Query(value = """
        update tutor_google_connections
        set status = 'RECONNECT_REQUIRED'
        where tutor_user_id = :tutorUserId
          and status = 'CONNECTED'
          and encrypted_refresh_token = :encryptedRefreshToken
        """, nativeQuery = true)
    int markReconnectRequired(
            @Param("tutorUserId") Long tutorUserId,
            @Param("encryptedRefreshToken") String encryptedRefreshToken
    );

    boolean existsByTutorUserIdAndStatus(
            Long tutorUserId,
            TutorGoogleConnection.Status status
    );

    default boolean hasConnectedAccount(Long tutorUserId) {
        return existsByTutorUserIdAndStatus(
                tutorUserId,
                TutorGoogleConnection.Status.CONNECTED
        );
    }

    List<TutorGoogleConnection> findAllByStatus(TutorGoogleConnection.Status status);

}
