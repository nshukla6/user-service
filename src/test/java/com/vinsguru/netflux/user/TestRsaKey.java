package com.vinsguru.netflux.user;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

class TestRsaKey {

    static final KeyPair KEY_PAIR = generate(2048);

    static KeyPair generate(int bits) {
        try {
            var generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(bits);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    static void writePrivateKey(Path path) {
        try {
            Files.createDirectories(path.toAbsolutePath().getParent());
            Files.writeString(path, toPem("PRIVATE KEY", KEY_PAIR.getPrivate().getEncoded()));
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    static String toPem(String type, byte[] content) {
        return """
                -----BEGIN %1$s-----
                %2$s
                -----END %1$s-----
                """.formatted(type, Base64.getMimeEncoder().encodeToString(content));
    }

}
