package com.agentai.lokerradar.api;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Bearer-token check for the admin surface. Comparison is constant-time so a
 * wrong token cannot be discovered byte by byte.
 */
public class AdminToken {

    private static final String SCHEME = "Bearer ";

    private final byte[] expected;

    public AdminToken(String token) {
        this.expected = token == null || token.isBlank()
                ? null
                : (SCHEME + token).getBytes(StandardCharsets.UTF_8);
    }

    public boolean matches(String authorizationHeader) {
        if (expected == null || authorizationHeader == null) {
            return false;
        }
        return MessageDigest.isEqual(expected, authorizationHeader.getBytes(StandardCharsets.UTF_8));
    }
}
