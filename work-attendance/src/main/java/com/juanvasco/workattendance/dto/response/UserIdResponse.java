package com.juanvasco.workattendance.dto.response;

import java.util.UUID;

public record UserIdResponse(boolean success, UUID userId) {
}
