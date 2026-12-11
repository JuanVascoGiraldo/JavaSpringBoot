package com.juanvasco.cleancash.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Money is handled as BigDecimal with 2 decimals (the Python version used float). */
public final class Money {

    private Money() {
    }

    public static BigDecimal of(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal of(double value) {
        return of(BigDecimal.valueOf(value));
    }

    /** "$10,000.00" / "-$1,250.50", the format used in emails and PDF reports. */
    public static String format(BigDecimal value) {
        DecimalFormat format = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US));
        String text = "$" + format.format(value.abs());
        return value.signum() < 0 ? "-" + text : text;
    }
}
