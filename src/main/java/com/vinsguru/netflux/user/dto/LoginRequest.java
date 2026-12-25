package com.vinsguru.netflux.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

// PostgreSQL cannot store the NUL character in text columns
public record LoginRequest(@NotBlank @Pattern(regexp = "[^\\x00]*") String username,
                           @NotBlank String password) {
}
