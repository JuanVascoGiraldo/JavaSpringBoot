package com.juanvasco.workattendance.entity.attendance;

import com.juanvasco.workattendance.entity.common.CodedEnumConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class AttendanceStatusConverter extends CodedEnumConverter<AttendanceStatus> {
    public AttendanceStatusConverter() {
        super(AttendanceStatus.class);
    }
}
