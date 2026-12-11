package com.juanvasco.cleancash.entity.transaction;

import com.juanvasco.cleancash.entity.common.CodedEnumConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class IncomeConceptConverter extends CodedEnumConverter<IncomeConcept> {
    public IncomeConceptConverter() {
        super(IncomeConcept.class);
    }
}
