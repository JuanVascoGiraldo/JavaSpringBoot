package com.juanvasco.workattendance.entity.user;

import com.juanvasco.workattendance.entity.common.CodedEnum;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** User role, sent and stored as its numeric code (1 USER, 2 SUPERVISOR, 3 ADMIN). */
public enum Role implements CodedEnum {
    USER(1),
    SUPERVISOR(2),
    ADMIN(3);

    private final int code;

    Role(int code) {
        this.code = code;
    }

    @Override
    @JsonValue
    public int code() {
        return code;
    }

    @JsonCreator
    public static Role fromCode(int code) {
        return CodedEnum.fromCode(Role.class, code);
    }
}
