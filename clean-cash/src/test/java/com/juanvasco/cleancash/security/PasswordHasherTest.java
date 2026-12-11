package com.juanvasco.cleancash.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Argon2 password hashing")
class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher();

    @Test
    @DisplayName("Hashes are salted Argon2id and verify the right password only")
    void hashAndMatch() {
        String hash = hasher.hash("Secret123");
        assertThat(hash).startsWith("$argon2id$").isNotEqualTo(hasher.hash("Secret123"));
        assertThat(hasher.matches("Secret123", hash)).isTrue();
        assertThat(hasher.matches("Secret124", hash)).isFalse();
        assertThat(hasher.needsRehash(hash)).isFalse();
    }

    @Test
    @DisplayName("Hashes created by argon2-cffi (Python) are still accepted")
    void pythonHash() {
        // Generated with: python -c "from argon2 import PasswordHasher; print(PasswordHasher().hash('Secret123'))"
        String python = "$argon2id$v=19$m=65536,t=3,p=4$28TCntw6X22mRZyurLKOlQ$"
                + "L1KWYbYFnGptqPm/5EWgr7xkVFxZJifT4ZrNWAGuFz8";
        assertThat(hasher.matches("Secret123", python)).isTrue();
        assertThat(hasher.matches("Secret124", python)).isFalse();
        assertThat(hasher.matches("x", "not-a-hash")).isFalse();
        assertThat(hasher.needsRehash("not-a-hash")).isTrue();
    }
}
