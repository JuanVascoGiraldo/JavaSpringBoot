package com.juanvasco.cleancash.dto.transaction;

import jakarta.validation.constraints.NotBlank;

/** Bank statement PDF in base64, plain or as a data URL ("data:application/pdf;base64,..."). */
public record StatementRequest(@NotBlank String file) {
}
