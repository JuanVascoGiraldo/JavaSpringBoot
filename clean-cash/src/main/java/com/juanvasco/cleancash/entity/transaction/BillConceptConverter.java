package com.juanvasco.cleancash.entity.transaction;

import com.juanvasco.cleancash.entity.common.CodedEnumConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class BillConceptConverter extends CodedEnumConverter<BillConcept> {
    public BillConceptConverter() {
        super(BillConcept.class);
    }
}
