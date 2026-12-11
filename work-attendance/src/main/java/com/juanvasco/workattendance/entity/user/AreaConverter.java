package com.juanvasco.workattendance.entity.user;

import com.juanvasco.workattendance.entity.common.CodedEnumConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class AreaConverter extends CodedEnumConverter<Area> {
    public AreaConverter() {
        super(Area.class);
    }
}
