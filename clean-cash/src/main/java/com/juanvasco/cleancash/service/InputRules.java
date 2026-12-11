package com.juanvasco.cleancash.service;

import com.juanvasco.cleancash.exception.AttributeIsNotValidException;
import com.juanvasco.cleancash.exception.PasswordDontMatchException;
import com.juanvasco.cleancash.exception.PasswordIsNotValidException;

import java.util.regex.Pattern;

/**
 * Validation rules that the original API reports with their own error codes
 * (AttributeIsNotValid = 0, PasswordIsNotValid = 1, PasswordDontMatch = 2).
 */
public final class InputRules {

    public static final int MAX_USERNAME_LENGTH = 32;

    private static final Pattern NAME = Pattern.compile("^[a-zA-ZáéíóúÁÉÍÓÚüÜñÑ ]+$");
    private static final Pattern TEXT_AND_NUMBERS = Pattern.compile("^[0-9A-Za-záéíóúÁÉÍÓÚüÜñÑ ]+$");
    /** At least 8 characters, one lowercase letter, one uppercase letter and one number. */
    private static final Pattern PASSWORD = Pattern.compile("^(?=.*\\d)(?=.*[a-z])(?=.*[A-Z]).{8,}$");

    private InputRules() {
    }

    public static void requireValidName(String value, String attribute) {
        if (value == null || !NAME.matcher(value).matches()) {
            throw new AttributeIsNotValidException(attribute);
        }
    }

    public static void requireValidUsername(String value) {
        if (value == null || !TEXT_AND_NUMBERS.matcher(value).matches()
                || value.length() < 3 || value.length() > MAX_USERNAME_LENGTH) {
            throw new AttributeIsNotValidException("username");
        }
    }

    public static void requireValidPassword(String value) {
        if (value == null || !PASSWORD.matcher(value).matches()) {
            throw new PasswordIsNotValidException();
        }
    }

    /** Both passwords must be valid and equal (same order of checks as the original). */
    public static void requireNewPassword(String password, String rePassword) {
        requireValidPassword(password);
        requireValidPassword(rePassword);
        if (!password.equals(rePassword)) {
            throw new PasswordDontMatchException();
        }
    }
}
