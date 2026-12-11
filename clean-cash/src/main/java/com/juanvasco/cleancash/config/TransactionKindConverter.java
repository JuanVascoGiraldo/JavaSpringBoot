package com.juanvasco.cleancash.config;

import com.juanvasco.cleancash.controller.transaction.TransactionKind;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

/** Converts the "bills" / "incomes" path segment into a {@link TransactionKind}. Registered automatically by Spring Boot. */
@Component
public class TransactionKindConverter implements Converter<String, TransactionKind> {

    @Override
    public TransactionKind convert(String source) {
        return TransactionKind.fromPath(source);
    }
}
