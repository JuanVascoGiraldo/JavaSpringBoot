package com.juanvasco.cleancash.service.statement;

import com.juanvasco.cleancash.entity.transaction.TransactionType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Locale;

/**
 * Fingerprint of a movement inside a statement: date, amount, type and the original bank
 * description (normalized). Editing the title or category does not make it "different".
 */
public record MovementKey(LocalDate date, BigDecimal amount, TransactionType type, String description) {

    public static MovementKey of(LocalDate date, BigDecimal amount, TransactionType type, String description) {
        String text = description == null ? "" : String.join(" ",
                description.toLowerCase(Locale.ROOT).trim().split("\\s+"));
        return new MovementKey(date, amount.setScale(2, RoundingMode.HALF_UP), type, text);
    }
}
