package com.vinsguru.netflux.user.dto;

import com.vinsguru.netflux.user.util.BcryptUtils;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Objects;

// PostgreSQL cannot store the NUL character in text columns
public record RegisterRequest(@NotBlank @Size(max = 50) @Pattern(regexp = "[^\\x00]*") String username,
                              @NotBlank String password,
                              @NotBlank @Size(max = 100) @Pattern(regexp = "[^\\x00]*") String name) {

    @AssertTrue(message = "Password must not exceed 72 bytes")
    public boolean isPasswordWithinLimit() {
        return Objects.isNull(password) || BcryptUtils.isWithinLimit(password);
    }

}
