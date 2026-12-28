package mk.ukim.finki.tutorapp.service.impl;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

@Component
public class GoogleMeetTokenEncryption {

    private static final int NONCE_LENGTH = 12;
    private static final int TAG_LENGTH_BITS = 128;

    private final SecureRandom random = new SecureRandom();
    private final String encodedKey;

    public GoogleMeetTokenEncryption(
            @Value("${google.meet.token-encryption-key}") String encodedKey
    ) {
        this.encodedKey = encodedKey;
    }

    public String encrypt(String refreshToken) {
        SecretKeySpec key = encryptionKey();
        byte[] nonce = new byte[NONCE_LENGTH];
        random.nextBytes(nonce);

        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, nonce));
            byte[] encrypted = cipher.doFinal(refreshToken.getBytes(StandardCharsets.UTF_8));

            byte[] storedValue = ByteBuffer.allocate(nonce.length + encrypted.length)
                    .put(nonce)
                    .put(encrypted)
                    .array();

            return Base64.getEncoder().encodeToString(storedValue);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Unable to encrypt Google refresh token.", exception);
        }
    }

    public String decrypt(String encryptedRefreshToken) {
        SecretKeySpec key = encryptionKey();

        try {
            byte[] storedValue = Base64.getDecoder().decode(encryptedRefreshToken);

            if (storedValue.length <= NONCE_LENGTH + TAG_LENGTH_BITS / Byte.SIZE) {
                throw new IllegalArgumentException("Invalid encrypted token length.");
            }

            ByteBuffer buffer = ByteBuffer.wrap(storedValue);
            byte[] nonce = new byte[NONCE_LENGTH];
            buffer.get(nonce);

            byte[] encrypted = new byte[buffer.remaining()];
            buffer.get(encrypted);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, nonce));

            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException | GeneralSecurityException exception) {
            throw new IllegalStateException("Unable to decrypt Google refresh token.", exception);
        }
    }

    private SecretKeySpec encryptionKey() {
        byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(encodedKey);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("Google Meet encryption key must be valid Base64.");
        }

        if (keyBytes.length != 32) {
            throw new IllegalStateException("Google Meet encryption key must contain 32 bytes.");
        }

        return new SecretKeySpec(keyBytes, "AES");
    }
}