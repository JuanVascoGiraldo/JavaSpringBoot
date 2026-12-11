package com.juanvasco.cleancash.dto.common;

public record SuccessResponse(boolean success) {

    public static final SuccessResponse OK = new SuccessResponse(true);
}
