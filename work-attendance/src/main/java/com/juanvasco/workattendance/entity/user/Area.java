package com.juanvasco.workattendance.entity.user;

import com.juanvasco.workattendance.entity.common.CodedEnum;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Company area: 1 operations, 2 logistics, 3 human resources, 4 finance, 5 IT. */
public enum Area implements CodedEnum {
    OPERATIONS(1),
    LOGISTICS(2),
    HR(3),
    FINANCE(4),
    IT(5);

    private final int code;

    Area(int code) {
        this.code = code;
    }

    @Override
    @JsonValue
    public int code() {
        return code;
    }

    @JsonCreator
    public static Area fromCode(int code) {
        return CodedEnum.fromCode(Area.class, code);
    }
}
