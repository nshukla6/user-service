package com.vinsguru.netflux.user.config;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.RSAPublicKeySpec;

@Configuration
public class SecurityConfig {

    private static final int MIN_KEY_BITS = 2048;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // The key is loaded while creating this bean, so a missing or invalid key fails startup
    @Bean
    public JwtEncoder jwtEncoder(RsaProperties properties) throws IOException, GeneralSecurityException {
        var privateKey = loadPrivateKey(Path.of(properties.privateKey()));
        var publicKeySpec = new RSAPublicKeySpec(privateKey.getModulus(), privateKey.getPublicExponent());
        var publicKey = (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(publicKeySpec);
        var rsaKey = new RSAKey.Builder(publicKey)
                .privateKey(privateKey)
                .build();
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(rsaKey)));
    }

    private RSAPrivateCrtKey loadPrivateKey(Path path) throws IOException {
        try (var inputStream = Files.newInputStream(path)) {
            // RsaKeyConverters.pkcs8() accepts "BEGIN PRIVATE KEY" only
            if (RsaKeyConverters.pkcs8().convert(inputStream) instanceof RSAPrivateCrtKey key
                    && key.getModulus().bitLength() >= MIN_KEY_BITS) {
                return key;
            }
            throw new IllegalStateException("rsa.private-key must be an RSA key of at least 2048 bits");
        }
    }

}
