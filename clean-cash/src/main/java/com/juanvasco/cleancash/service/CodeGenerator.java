package com.juanvasco.cleancash.service;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/** Random codes and tokens from a cryptographically secure generator. */
@Component
public class CodeGenerator {

    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private final SecureRandom random = new SecureRandom();

    /** 6-digit email verification code. */
    public String emailCode() {
        return digits(6);
    }

    /** 32-character session token stored with the session and embedded in the JWT. */
    public String sessionToken() {
        return alphanumeric(32);
    }

    /** 32-character password recovery token sent in the reset link. */
    public String passwordResetToken() {
        return alphanumeric(32);
    }

    private String digits(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(random.nextInt(10));
        }
        return sb.toString();
    }

    private String alphanumeric(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
