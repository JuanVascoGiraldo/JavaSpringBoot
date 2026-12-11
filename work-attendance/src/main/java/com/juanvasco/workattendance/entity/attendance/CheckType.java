package com.juanvasco.workattendance.entity.attendance;

import com.juanvasco.workattendance.entity.common.CodedEnum;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Kind of check: 1 = check-in, 2 = check-out. */
public enum CheckType implements CodedEnum {
    IN(1),
    OUT(2);

    private final int code;

    CheckType(int code) {
        this.code = code;
    }

    @Override
    @JsonValue
    public int code() {
        return code;
    }

    @JsonCreator
    public static CheckType fromCode(int code) {
        return CodedEnum.fromCode(CheckType.class, code);
    }
}
