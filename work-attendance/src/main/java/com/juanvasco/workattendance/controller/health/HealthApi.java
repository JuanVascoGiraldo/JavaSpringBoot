package com.juanvasco.workattendance.controller.health;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.Map;

/** OpenAPI documentation of the health check. */
@Tag(name = "health", description = "Service status")
public interface HealthApi {

    @Operation(summary = "Check that the API is running", description = "Public. Used by Docker and load balancers.")
    @ApiResponse(responseCode = "200", description = "The API is up (empty JSON object)")
    Map<String, Object> health();
}
