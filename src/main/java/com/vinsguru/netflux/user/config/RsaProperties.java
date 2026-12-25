package com.vinsguru.netflux.user.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "rsa")
public record RsaProperties(@NotBlank String privateKey) {
}
