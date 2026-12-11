package com.juanvasco.workattendance.config;

import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import com.juanvasco.workattendance.exception.InvalidTimestampException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;

/**
 * Resolves controller parameters annotated with {@link RequestTimestamp}.
 * Reads the optional TIMESTAMP header (same as the original API) so clients and tests can
 * simulate the time of an event; without the header it uses the injected {@link Clock}.
 */
@Component
public class RequestTimestampResolver implements HandlerMethodArgumentResolver {

    public static final String HEADER = "TIMESTAMP";

    private final Clock clock;

    public RequestTimestampResolver(Clock clock) {
        this.clock = clock;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(RequestTimestamp.class)
                && Instant.class.equals(parameter.getParameterType());
    }

    @Override
    public Instant resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                   NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        String raw = webRequest.getHeader(HEADER);
        if (raw == null || raw.isBlank()) {
            return Instant.now(clock);
        }
        return parse(raw.trim());
    }

    /** Accepts timestamps with an offset ("...Z", "...+00:00") and without one (assumed UTC). */
    static Instant parse(String value) {
        try {
            return OffsetDateTime.parse(value).toInstant();
        } catch (DateTimeParseException withoutOffset) {
            try {
                return LocalDateTime.parse(value).toInstant(ZoneOffset.UTC);
            } catch (DateTimeParseException invalid) {
                throw new InvalidTimestampException(value);
            }
        }
    }
}
