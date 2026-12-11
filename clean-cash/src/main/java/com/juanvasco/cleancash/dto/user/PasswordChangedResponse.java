package com.juanvasco.cleancash.dto.user;

import com.fasterxml.jackson.annotation.JsonProperty;

/** The original API spells the field "succes"; it is kept so the frontend keeps working. */
public record PasswordChangedResponse(@JsonProperty("succes") boolean succes) {
}
