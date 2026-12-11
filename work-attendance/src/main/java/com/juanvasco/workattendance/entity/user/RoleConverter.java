package com.juanvasco.workattendance.entity.user;

import com.juanvasco.workattendance.entity.common.CodedEnumConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class RoleConverter extends CodedEnumConverter<Role> {
    public RoleConverter() {
        super(Role.class);
    }
}
