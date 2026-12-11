package com.juanvasco.cleancash.service.statement;

import com.fasterxml.jackson.databind.JsonNode;
import com.juanvasco.cleancash.entity.transaction.BillConcept;
import com.juanvasco.cleancash.entity.transaction.IncomeConcept;
import com.juanvasco.cleancash.entity.transaction.TransactionType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Turns the tool input returned by Claude into valid movements and a summary.
 * The model output is not trusted: invalid rows are dropped and texts are trimmed to the API limits.
 */
public final class StatementNormalizer {

    static final BigDecimal MAX_AMOUNT = BigDecimal.valueOf(1_000_000);

    private StatementNormalizer() {
    }

    public static StatementResult toResult(JsonNode data) {
        List<StatementMovement> movements = new ArrayList<>();
        JsonNode rawMovements = data == null ? null : data.get("movements");
        if (rawMovements != null && rawMovements.isArray()) {
            for (JsonNode raw : rawMovements) {
                if (raw.isObject()) {
                    toMovement(raw).ifPresent(movements::add);
                }
            }
        }
        movements.sort(Comparator.comparing(StatementMovement::date));

        JsonNode statement = data == null ? null : data.get("statement");
        if (statement == null || !statement.isObject()) {
            statement = com.fasterxml.jackson.databind.node.NullNode.getInstance();
        }
        String bank = fit(text(statement.get("bank")), 0, 60, "");
        StatementSummary summary = new StatementSummary(
                bank.isEmpty() ? null : bank,
                optionalDate(statement.get("period_start")),
                optionalDate(statement.get("period_end")),
                optionalAmount(statement.get("reported_charges")),
                optionalAmount(statement.get("reported_credits")),
                total(movements, TransactionType.BILL),
                total(movements, TransactionType.INCOME));
        return new StatementResult(List.copyOf(movements), summary);
    }

    /** Empty when the row has no valid date or a usable amount. */
    static Optional<StatementMovement> toMovement(JsonNode raw) {
        LocalDate date;
        BigDecimal amount;
        try {
            date = LocalDate.parse(raw.path("date").asText(""));
            JsonNode amountNode = raw.get("amount");
            if (amountNode == null || !(amountNode.isNumber() || amountNode.isTextual())) {
                return Optional.empty();
            }
            amount = new BigDecimal(amountNode.asText()).abs().setScale(2, RoundingMode.HALF_UP);
        } catch (DateTimeParseException | NumberFormatException invalid) {
            return Optional.empty();
        }
        if (amount.signum() <= 0 || amount.compareTo(MAX_AMOUNT) > 0) {
            return Optional.empty();
        }
        boolean income = "income".equals(raw.path("type").asText());
        int concept = validConcept(raw.get("concept"), income);
        String title = fit(text(raw.get("title")), 3, 50, income ? "Ingreso" : "Gasto");
        return Optional.of(new StatementMovement(
                date,
                title,
                fit(text(raw.get("description")), 3, 200, title),
                amount,
                income ? TransactionType.INCOME : TransactionType.BILL,
                concept,
                raw.path("own_transfer").asBoolean(false)));
    }

    /** Unknown categories (and goal payments) fall back to "Other". */
    private static int validConcept(JsonNode node, boolean income) {
        if (node != null && node.isIntegralNumber()) {
            int value = node.asInt();
            boolean valid = income
                    ? value >= 0 && value <= IncomeConcept.OTHER.code()
                    : value >= 0 && value <= BillConcept.OTHER.code();
            if (valid) {
                return value;
            }
        }
        return income ? IncomeConcept.OTHER.code() : BillConcept.OTHER.code();
    }

    /** Collapses whitespace, uses the fallback when too short and cuts to the max length. */
    static String fit(String text, int min, int max, String fallback) {
        String value = text == null ? "" : String.join(" ", text.trim().split("\\s+")).trim();
        if (value.length() < min) {
            value = fallback;
        }
        return value.length() > max ? value.substring(0, max).trim() : value;
    }

    private static String text(JsonNode node) {
        return node == null || node.isNull() ? "" : node.asText("");
    }

    private static LocalDate optionalDate(JsonNode node) {
        String value = text(node);
        if (value.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException invalid) {
            return null;
        }
    }

    private static BigDecimal optionalAmount(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        try {
            return new BigDecimal(node.asText()).abs().setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException invalid) {
            return null;
        }
    }

    private static BigDecimal total(List<StatementMovement> movements, TransactionType type) {
        return movements.stream()
                .filter(m -> m.type() == type)
                .map(StatementMovement::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }
}
