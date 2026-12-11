package com.juanvasco.cleancash.service;

import com.juanvasco.cleancash.exception.ApiException;
import com.juanvasco.cleancash.exception.AttributeIsNotValidException;
import com.juanvasco.cleancash.exception.PasswordDontMatchException;
import com.juanvasco.cleancash.exception.PasswordIsNotValidException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Input rules")
class InputRulesTest {

    @ParameterizedTest
    @ValueSource(strings = {"Ana", "José María", "Ñandú Peña", "Raúl Güemes"})
    @DisplayName("Names accept letters with accents and spaces")
    void validNames(String name) {
        assertThatCode(() -> InputRules.requireValidName(name, "name")).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Ana1", "Ana-María", "", "O'Neil"})
    @DisplayName("Names reject numbers and symbols with error code 0")
    void invalidNames(String name) {
        assertThatThrownBy(() -> InputRules.requireValidName(name, "name"))
                .isInstanceOf(AttributeIsNotValidException.class)
                .hasMessage("Attribute name is not valid")
                .satisfies(ex -> assertThat(((ApiException) ex).getErrorCode()).isZero());
    }

    @Test
    @DisplayName("Username must be 3 to 32 letters or numbers")
    void username() {
        assertThatCode(() -> InputRules.requireValidUsername("juan99")).doesNotThrowAnyException();
        assertThatThrownBy(() -> InputRules.requireValidUsername("ab")).isInstanceOf(AttributeIsNotValidException.class);
        assertThatThrownBy(() -> InputRules.requireValidUsername("a".repeat(33)))
                .isInstanceOf(AttributeIsNotValidException.class);
        assertThatThrownBy(() -> InputRules.requireValidUsername("juan_99"))
                .isInstanceOf(AttributeIsNotValidException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"secret123", "SECRET123", "Secretabc", "Sec123"})
    @DisplayName("Password needs 8 characters with lowercase, uppercase and a number")
    void weakPasswords(String password) {
        assertThatThrownBy(() -> InputRules.requireValidPassword(password))
                .isInstanceOf(PasswordIsNotValidException.class);
    }

    @Test
    @DisplayName("Both passwords must be valid and equal")
    void newPassword() {
        assertThatCode(() -> InputRules.requireNewPassword("Secret123", "Secret123")).doesNotThrowAnyException();
        assertThatThrownBy(() -> InputRules.requireNewPassword("Secret123", "Secret124"))
                .isInstanceOf(PasswordDontMatchException.class);
    }
}
