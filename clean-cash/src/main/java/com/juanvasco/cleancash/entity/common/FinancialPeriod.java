package com.juanvasco.cleancash.entity.common;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** How often a periodic transaction or goal payment repeats. */
public enum FinancialPeriod implements CodedEnum {
    DAILY(0),
    WEEKLY(1),
    MONTHLY(2),
    BIWEEKLY(3);

    private final int code;

    FinancialPeriod(int code) {
        this.code = code;
    }

    @Override
    @JsonValue
    public int code() {
        return code;
    }

    @JsonCreator
    public static FinancialPeriod fromCode(int code) {
        return CodedEnum.fromCode(FinancialPeriod.class, code);
    }
}
