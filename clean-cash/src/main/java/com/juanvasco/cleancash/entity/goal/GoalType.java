package com.juanvasco.cleancash.entity.goal;

import com.juanvasco.cleancash.entity.common.CodedEnum;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Goal with a fixed amount or with a payment per period. */
public enum GoalType implements CodedEnum {
    PERIODIC_AMOUNT(1),
    SPECIFIC_AMOUNT(2);

    private final int code;

    GoalType(int code) {
        this.code = code;
    }

    @Override
    @JsonValue
    public int code() {
        return code;
    }

    @JsonCreator
    public static GoalType fromCode(int code) {
        return CodedEnum.fromCode(GoalType.class, code);
    }
}
