package com.juanvasco.cleancash.dto.transaction;

public record ImportMovementsResponse(boolean success, int imported, int skipped) {
}
