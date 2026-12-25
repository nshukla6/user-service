package com.vinsguru.netflux.user.util;

import java.nio.charset.StandardCharsets;

public class BcryptUtils {

    private static final int MAX_BYTES = 72;

    public static boolean isWithinLimit(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
    }

}
