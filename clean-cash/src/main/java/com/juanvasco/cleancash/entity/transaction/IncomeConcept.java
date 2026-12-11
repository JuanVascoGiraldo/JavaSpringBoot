package com.juanvasco.cleancash.entity.transaction;

import com.juanvasco.cleancash.entity.common.CodedEnum;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Income categories. GOAL_PAYMENT is only used by reports. */
public enum IncomeConcept implements CodedEnum {
    SALARY(0),
    BONUSES(1),
    PRODUCT_SALES(2),
    PROFESSIONAL_SERVICE(3),
    BANK_INTEREST(4),
    PRIZES(5),
    FAMILY_SUPPORT(6),
    OTHER(7),
    GOAL_PAYMENT(99);

    private final int code;

    IncomeConcept(int code) {
        this.code = code;
    }

    @Override
    @JsonValue
    public int code() {
        return code;
    }

    @JsonCreator
    public static IncomeConcept fromCode(int code) {
        return CodedEnum.fromCode(IncomeConcept.class, code);
    }
}
