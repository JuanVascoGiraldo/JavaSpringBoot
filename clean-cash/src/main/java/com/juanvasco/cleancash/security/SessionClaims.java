package com.juanvasco.cleancash.security;

import com.juanvasco.cleancash.entity.user.Session;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Content of the session JWT, with the same claims as the Python SessionContainer:
 * id, token, user_id, expire_at, created_at, updated_at and signature (SHA-256 of the session id).
 */
public record SessionClaims(
        String id,
        String token,
        String userId,
        String expireAt,
        String createdAt,
        String updatedAt,
        String signature) {

    public static SessionClaims of(Session session) {
        String id = session.getId().toString();
        return new SessionClaims(id, session.getToken(), session.getUserId().toString(),
                session.getExpirationDate().toString(), session.getCreatedAt().toString(),
                session.getUpdatedAt().toString(), signatureOf(id));
    }

    public UUID sessionId() {
        return UUID.fromString(id);
    }

    public UUID userUuid() {
        return UUID.fromString(userId);
    }

    public boolean hasValidSignature() {
        return signature != null && signature.equals(signatureOf(id));
    }

    static String signatureOf(String sessionId) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(sessionId.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
