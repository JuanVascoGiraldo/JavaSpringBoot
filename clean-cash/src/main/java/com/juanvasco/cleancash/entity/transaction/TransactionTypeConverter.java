package com.juanvasco.cleancash.entity.transaction;

import com.juanvasco.cleancash.entity.common.CodedEnumConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class TransactionTypeConverter extends CodedEnumConverter<TransactionType> {
    public TransactionTypeConverter() {
        super(TransactionType.class);
    }
}
