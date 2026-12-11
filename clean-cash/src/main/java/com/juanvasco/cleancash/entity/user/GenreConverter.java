package com.juanvasco.cleancash.entity.user;

import com.juanvasco.cleancash.entity.common.CodedEnumConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class GenreConverter extends CodedEnumConverter<Genre> {
    public GenreConverter() {
        super(Genre.class);
    }
}
