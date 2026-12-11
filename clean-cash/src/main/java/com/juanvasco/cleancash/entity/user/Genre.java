package com.juanvasco.cleancash.entity.user;

import com.juanvasco.cleancash.entity.common.CodedEnum;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Gender of the user. */
public enum Genre implements CodedEnum {
    OTHER(0),
    FEMALE(1),
    MALE(2);

    private final int code;

    Genre(int code) {
        this.code = code;
    }

    @Override
    @JsonValue
    public int code() {
        return code;
    }

    @JsonCreator
    public static Genre fromCode(int code) {
        return CodedEnum.fromCode(Genre.class, code);
    }
}
