package com.powerassetintelligence.infrastructure.web.dto;

public record LoginRequest(
        String username,
        String password
) {
}
