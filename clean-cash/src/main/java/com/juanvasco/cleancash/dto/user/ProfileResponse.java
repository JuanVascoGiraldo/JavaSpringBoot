package com.juanvasco.cleancash.dto.user;

public record ProfileResponse(String name, String lastName, String username, boolean emailIsVerified) {
}
