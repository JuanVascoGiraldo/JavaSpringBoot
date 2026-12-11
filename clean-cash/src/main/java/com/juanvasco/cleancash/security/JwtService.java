package com.juanvasco.cleancash.security;

import com.juanvasco.cleancash.config.AppProperties;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.util.Optional;

/** Signs and verifies session JWTs with HS256 (shared secret, at least 32 bytes). */
@Component
public class JwtService {

    private final byte[] secret;

    public JwtService(AppProperties properties) {
        this.secret = properties.security().jwtSecret().getBytes(StandardCharsets.UTF_8);
        if (secret.length < 32) {
            throw new IllegalStateException("app.security.jwt-secret must have at least 32 bytes for HS256");
        }
    }

    public String sign(SessionClaims claims) {
        JWTClaimsSet set = new JWTClaimsSet.Builder()
                .claim("id", claims.id())
                .claim("token", claims.token())
                .claim("user_id", claims.userId())
                .claim("expire_at", claims.expireAt())
                .claim("created_at", claims.createdAt())
                .claim("updated_at", claims.updatedAt())
                .claim("signature", claims.signature())
                .build();
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), set);
            jwt.sign(new MACSigner(secret));
            return jwt.serialize();
        } catch (JOSEException ex) {
            throw new IllegalStateException("Could not sign the session token", ex);
        }
    }

    /** Empty when the token is malformed, signed with another key or misses a claim. */
    public Optional<SessionClaims> verify(String token) {
        try {
            SignedJWT jwt = SignedJWT.parse(token);
            if (!JWSAlgorithm.HS256.equals(jwt.getHeader().getAlgorithm()) || !jwt.verify(new MACVerifier(secret))) {
                return Optional.empty();
            }
            JWTClaimsSet set = jwt.getJWTClaimsSet();
            SessionClaims claims = new SessionClaims(
                    set.getStringClaim("id"), set.getStringClaim("token"), set.getStringClaim("user_id"),
                    set.getStringClaim("expire_at"), set.getStringClaim("created_at"),
                    set.getStringClaim("updated_at"), set.getStringClaim("signature"));
            if (claims.id() == null || claims.token() == null || claims.userId() == null) {
                return Optional.empty();
            }
            return Optional.of(claims);
        } catch (ParseException | JOSEException | RuntimeException invalid) {
            return Optional.empty();
        }
    }
}
