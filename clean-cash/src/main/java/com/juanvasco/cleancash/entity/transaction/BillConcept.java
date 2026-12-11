package com.juanvasco.cleancash.entity.transaction;

import com.juanvasco.cleancash.entity.common.CodedEnum;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Bill categories. GOAL_PAYMENT is only used by reports. */
public enum BillConcept implements CodedEnum {
    FOOD(0),
    TRANSPORTATION(1),
    BASIC_SERVICES(2),
    INTERNET_SERVICES(3),
    ENTERTAINMENT(4),
    EDUCATION(5),
    HEALTHCARE(6),
    CLOTHING_FOOTWEAR(7),
    DEBTS_LOANS(8),
    PETS(9),
    TAXES(10),
    OTHER(11),
    GOAL_PAYMENT(99);

    private final int code;

    BillConcept(int code) {
        this.code = code;
    }

    @Override
    @JsonValue
    public int code() {
        return code;
    }

    @JsonCreator
    public static BillConcept fromCode(int code) {
        return CodedEnum.fromCode(BillConcept.class, code);
    }
}
