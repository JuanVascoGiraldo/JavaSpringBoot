package com.juanvasco.cleancash.entity.transaction;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class TransactionSubtypeConverter implements AttributeConverter<TransactionSubtype, String> {

    @Override
    public String convertToDatabaseColumn(TransactionSubtype value) {
        return value == null ? null : value.value();
    }

    @Override
    public TransactionSubtype convertToEntityAttribute(String value) {
        return value == null ? null : TransactionSubtype.fromValue(value);
    }
}
