package com.juanvasco.cleancash.controller.transaction;

import com.fasterxml.jackson.annotation.JsonValue;
import com.juanvasco.cleancash.entity.transaction.TransactionType;

/**
 * The {kind} segment of the transaction routes: "bills" or "incomes".
 * Lets one controller method serve /api/transactions/bills and /api/transactions/incomes.
 */
public enum TransactionKind {
    BILLS("bills", TransactionType.BILL),
    INCOMES("incomes", TransactionType.INCOME);

    /** Regular expression used in the mappings, so other paths (e.g. /statement) never match. */
    public static final String PATTERN = "{kind:bills|incomes}";

    private final String path;
    private final TransactionType type;

    TransactionKind(String path, TransactionType type) {
        this.path = path;
        this.type = type;
    }

    /** Value used in the URL (also shown in the OpenAPI documentation). */
    @JsonValue
    public String path() {
        return path;
    }

    public TransactionType type() {
        return type;
    }

    public static TransactionKind fromPath(String path) {
        for (TransactionKind kind : values()) {
            if (kind.path.equals(path)) {
                return kind;
            }
        }
        throw new IllegalArgumentException("Unknown transaction kind: " + path);
    }

    @Override
    public String toString() {
        return path;
    }
}
