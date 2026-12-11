package com.juanvasco.cleancash.entity.common;

import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class FinancialPeriodConverter extends CodedEnumConverter<FinancialPeriod> {
    public FinancialPeriodConverter() {
        super(FinancialPeriod.class);
    }
}
