package com.juanvasco.workattendance.entity.attendance;

import com.juanvasco.workattendance.entity.common.CodedEnum;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Workday status, sent and stored as its numeric code (1 complete, 2 open, 3 late, 4 absent). */
public enum AttendanceStatus implements CodedEnum {
    COMPLETE(1),
    OPEN(2),
    LATE(3),
    ABSENT(4);

    private final int code;

    AttendanceStatus(int code) {
        this.code = code;
    }

    @Override
    @JsonValue
    public int code() {
        return code;
    }

    @JsonCreator
    public static AttendanceStatus fromCode(int code) {
        return CodedEnum.fromCode(AttendanceStatus.class, code);
    }
}
