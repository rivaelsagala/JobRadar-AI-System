package com.agentai.lokerradar.ingest;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Dedupe key across sources: SHA-256 over the normalized fields the PRD names.
 * Case and whitespace are folded so trivial formatting changes do not create a
 * second row for the same job.
 */
@Component
public class ContentHasher {

    private static final String FIELD_SEPARATOR = "|";

    public String hash(String title, String company, String location, String description) {
        String canonical = String.join(FIELD_SEPARATOR,
                normalize(title), normalize(company), normalize(location), normalize(description));
        return sha256Hex(canonical);
    }

    private static String normalize(String value) {
        if (value == null) {
            return "";
        }
        return value.toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 missing from the JVM", impossible);
        }
    }
}
