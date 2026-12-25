package com.vinsguru.netflux.user;

import com.vinsguru.netflux.user.config.RsaProperties;
import com.vinsguru.netflux.user.config.SecurityConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtEncoder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class RsaKeyConfigurationTests {

    // length of the PKCS#8 header that precedes the PKCS#1 content of a 2048-bit key
    private static final int PKCS8_HEADER_LENGTH = 26;

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("Should start with a valid PKCS#8 key")
    void shouldStartWithValidKey() {
        var path = tempDir.resolve("key.pem");
        TestRsaKey.writePrivateKey(path);

        runner(path.toString()).run(context -> assertThat(context).hasSingleBean(JwtEncoder.class));
    }

    @Test
    @DisplayName("Should fail startup when the key path is blank")
    void shouldFailWhenPathIsBlank() {
        runner("").run(context -> assertThat(context).hasFailed());
    }

    @Test
    @DisplayName("Should fail startup when the key file does not exist")
    void shouldFailWhenFileIsMissing() {
        runner(tempDir.resolve("missing.pem").toString())
                .run(context -> assertThat(context)
                        .getFailure()
                        .hasRootCauseInstanceOf(NoSuchFileException.class));
    }

    @Test
    @DisplayName("Should fail startup when the file is not a PEM key")
    void shouldFailWhenContentIsInvalid() throws IOException {
        assertStartupFails("not a key");
    }

    @Test
    @DisplayName("Should fail startup when the key is in PKCS#1 format")
    void shouldFailWhenKeyIsPkcs1() throws IOException {
        var pkcs8 = TestRsaKey.KEY_PAIR.getPrivate().getEncoded();
        var pkcs1 = Arrays.copyOfRange(pkcs8, PKCS8_HEADER_LENGTH, pkcs8.length);

        assertStartupFails(TestRsaKey.toPem("RSA PRIVATE KEY", pkcs1));
    }

    @Test
    @DisplayName("Should fail startup when the key is shorter than 2048 bits")
    void shouldFailWhenKeyIsTooShort() throws IOException {
        var shortKey = TestRsaKey.generate(1024).getPrivate().getEncoded();

        assertStartupFails(TestRsaKey.toPem("PRIVATE KEY", shortKey));
    }

    private void assertStartupFails(String keyFileContent) throws IOException {
        var path = Files.writeString(tempDir.resolve("key.pem"), keyFileContent);

        runner(path.toString()).run(context -> assertThat(context).hasFailed());
    }

    private ApplicationContextRunner runner(String privateKeyPath) {
        return new ApplicationContextRunner()
                .withUserConfiguration(TestConfig.class)
                .withPropertyValues("rsa.private-key=" + privateKeyPath);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(RsaProperties.class)
    @Import(SecurityConfig.class)
    static class TestConfig {
    }

}
