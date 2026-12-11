package com.juanvasco.cleancash.security;

import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Argon2id password hashing (64 MB, 3 iterations, 4 lanes). Hashes use the standard PHC format,
 * so hashes created by other Argon2 implementations with the same parameters are also valid.
 */
@Component
public class PasswordHasher {

    private final Argon2PasswordEncoder encoder = new Argon2PasswordEncoder(16, 32, 4, 65536, 3);

    public String hash(String plainPassword) {
        return encoder.encode(plainPassword);
    }

    public boolean matches(String plainPassword, String hash) {
        try {
            return encoder.matches(plainPassword, hash);
        } catch (RuntimeException invalidHash) {
            return false;
        }
    }

    /** True when the hash was created with weaker parameters and should be recomputed. */
    public boolean needsRehash(String hash) {
        try {
            return encoder.upgradeEncoding(hash);
        } catch (RuntimeException invalidHash) {
            return true;
        }
    }
}
