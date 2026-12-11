package com.juanvasco.workattendance.entity.common;

import jakarta.persistence.AttributeConverter;

/** Stores an enum as its numeric code (1, 2, 3...) instead of its name. */
public abstract class CodedEnumConverter<E extends Enum<E> & CodedEnum> implements AttributeConverter<E, Integer> {

    private final Class<E> type;

    protected CodedEnumConverter(Class<E> type) {
        this.type = type;
    }

    @Override
    public Integer convertToDatabaseColumn(E value) {
        return value == null ? null : value.code();
    }

    @Override
    public E convertToEntityAttribute(Integer code) {
        return code == null ? null : CodedEnum.fromCode(type, code);
    }
}
