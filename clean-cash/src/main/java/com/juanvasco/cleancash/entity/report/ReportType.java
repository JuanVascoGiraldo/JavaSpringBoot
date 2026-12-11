package com.juanvasco.cleancash.entity.report;

import com.juanvasco.cleancash.entity.common.CodedEnum;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Which movements a report includes. */
public enum ReportType implements CodedEnum {
    BALANCE(0),
    BILLING(1),
    INCOME(2);

    private final int code;

    ReportType(int code) {
        this.code = code;
    }

    @Override
    @JsonValue
    public int code() {
        return code;
    }

    @JsonCreator
    public static ReportType fromCode(int code) {
        return CodedEnum.fromCode(ReportType.class, code);
    }
}
