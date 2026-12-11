package com.juanvasco.cleancash.entity.transaction;

import com.juanvasco.cleancash.entity.common.CodedEnum;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Bill (money out) or income (money in). */
public enum TransactionType implements CodedEnum {
    BILL(0),
    INCOME(1);

    private final int code;

    TransactionType(int code) {
        this.code = code;
    }

    @Override
    @JsonValue
    public int code() {
        return code;
    }

    @JsonCreator
    public static TransactionType fromCode(int code) {
        return CodedEnum.fromCode(TransactionType.class, code);
    }
}
