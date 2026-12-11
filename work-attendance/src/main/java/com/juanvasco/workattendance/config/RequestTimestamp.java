package com.juanvasco.workattendance.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Injects the request time into an {@code Instant} parameter:
 * the TIMESTAMP header (ISO-8601) when present, otherwise the current UTC time.
 * Equivalent to the get_utc_timestamp dependency in the FastAPI version.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequestTimestamp {
}
