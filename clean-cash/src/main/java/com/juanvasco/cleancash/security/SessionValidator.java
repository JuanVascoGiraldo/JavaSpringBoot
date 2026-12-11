package com.juanvasco.cleancash.security;

import com.juanvasco.cleancash.config.TimeProvider;
import com.juanvasco.cleancash.repository.SessionRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Checks a session JWT against the database: valid signature, the session exists for that user,
 * the random token matches and it has not expired or been revoked.
 */
@Component
public class SessionValidator {

    public record ValidSession(UUID userId, Instant validUntil) {
    }

    private final JwtService jwtService;
    private final SessionRepository sessions;
    private final TimeProvider time;

    public SessionValidator(JwtService jwtService, SessionRepository sessions, TimeProvider time) {
        this.jwtService = jwtService;
        this.sessions = sessions;
        this.time = time;
    }

    @Transactional(readOnly = true)
    public Optional<ValidSession> validate(String jwt) {
        if (jwt == null || jwt.isBlank()) {
            return Optional.empty();
        }
        return jwtService.verify(stripScheme(jwt))
                .filter(SessionClaims::hasValidSignature)
                .flatMap(claims -> {
                    try {
                        return sessions.findById(claims.sessionId())
                                .filter(session -> session.getUserId().equals(claims.userUuid()))
                                .filter(session -> session.accepts(claims.token(), time.now()));
                    } catch (IllegalArgumentException malformedId) {
                        return Optional.empty();
                    }
                })
                .map(session -> new ValidSession(session.getUserId(), session.getExpirationDate()));
    }

    /** Accepts "JWT <token>" (the format the frontend sends), "Bearer <token>" or the bare token. */
    static String stripScheme(String header) {
        String value = header.trim();
        for (String scheme : new String[]{"JWT ", "Bearer "}) {
            if (value.regionMatches(true, 0, scheme, 0, scheme.length())) {
                return value.substring(scheme.length()).trim();
            }
        }
        return value;
    }
}
