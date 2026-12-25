package com.powerassetintelligence.infrastructure.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "username must not be blank")
        @Size(max = 128, message = "username must not exceed 128 characters")
        String username,

        @NotBlank(message = "password must not be blank")
        @Size(max = 256, message = "password must not exceed 256 characters")
        String password
) {
}
