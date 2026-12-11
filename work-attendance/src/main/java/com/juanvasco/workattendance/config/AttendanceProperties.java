package com.juanvasco.workattendance.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.time.LocalTime;
import java.time.ZoneId;

/** Working hours configured in application.yml (prefix "attendance"). */
@ConfigurationProperties(prefix = "attendance")
public record AttendanceProperties(
        @DefaultValue("America/Mexico_City") ZoneId timezone,
        @DefaultValue("09:00") LocalTime checkInHour,
        @DefaultValue("17:00") LocalTime checkOutHour,
        @DefaultValue("15m") Duration lateTolerance,
        @DefaultValue("60m") Duration absentAfter) {
}
