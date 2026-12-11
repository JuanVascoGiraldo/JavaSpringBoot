package com.juanvasco.cleancash.dto.user;

import com.fasterxml.jackson.annotation.JsonProperty;

/** The field is spelled "succes": that is the name the frontend reads. */
public record PasswordChangedResponse(@JsonProperty("succes") boolean succes) {
}
