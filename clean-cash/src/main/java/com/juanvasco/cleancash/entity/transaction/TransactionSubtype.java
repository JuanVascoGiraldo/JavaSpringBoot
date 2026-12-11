package com.juanvasco.cleancash.entity.transaction;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * UNIQUE: a single movement. PERIODIC: repeats with no end date.
 * ESTIMATED: repeats until an end date.
 */
public enum TransactionSubtype {
    UNIQUE("unique"),
    ESTIMATED("estimated"),
    PERIODIC("periodic");

    private final String value;

    TransactionSubtype(String value) {
        this.value = value;
    }

    @JsonValue
    public String value() {
        return value;
    }

    public static TransactionSubtype fromValue(String value) {
        for (TransactionSubtype subtype : values()) {
            if (subtype.value.equals(value)) {
                return subtype;
            }
        }
        throw new IllegalArgumentException("Invalid subtype " + value);
    }
}
