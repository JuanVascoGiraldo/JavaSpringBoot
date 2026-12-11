package com.juanvasco.cleancash.entity.common;

import java.util.Arrays;
import java.util.Optional;

/**
 * Enum with a stable numeric code: it is what travels in the JSON
 * and what is stored in the database, as in the Python version.
 */
public interface CodedEnum {

    int code();

    static <E extends Enum<E> & CodedEnum> E fromCode(Class<E> type, int code) {
        return find(type, code).orElseThrow(() -> new IllegalArgumentException(
                "Invalid value " + code + " for " + type.getSimpleName()));
    }

    static <E extends Enum<E> & CodedEnum> Optional<E> find(Class<E> type, int code) {
        return Arrays.stream(type.getEnumConstants()).filter(value -> value.code() == code).findFirst();
    }
}
