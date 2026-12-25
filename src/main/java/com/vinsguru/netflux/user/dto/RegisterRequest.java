package com.vinsguru.netflux.user.dto;

import com.vinsguru.netflux.user.util.BcryptUtils;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Objects;

public record RegisterRequest(@NotBlank @Size(max = 50) String username,
                              @NotBlank String password,
                              @NotBlank @Size(max = 100) String name) {

    @AssertTrue(message = "Password must not exceed 72 bytes")
    public boolean isPasswordWithinLimit() {
        return Objects.isNull(password) || BcryptUtils.isWithinLimit(password);
    }

}
