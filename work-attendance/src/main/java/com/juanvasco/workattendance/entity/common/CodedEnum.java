package com.juanvasco.workattendance.entity.common;

import java.util.Arrays;

/**
 * Enum with a stable numeric code: it is what travels in the JSON
 * and what is stored in the database.
 */
public interface CodedEnum {

    int code();

    static <E extends Enum<E> & CodedEnum> E fromCode(Class<E> type, int code) {
        return Arrays.stream(type.getEnumConstants())
                .filter(value -> value.code() == code)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Invalid value " + code + " for " + type.getSimpleName()));
    }
}
