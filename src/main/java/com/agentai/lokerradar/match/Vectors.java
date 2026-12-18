package com.agentai.lokerradar.match;

import java.util.Arrays;
import java.util.stream.Collectors;

/** pgvector text literals: {@code [1.0,0.5,...]}. */
final class Vectors {

    private Vectors() {
    }

    static String format(float[] vector) {
        return Arrays.stream(toBoxed(vector))
                .map(String::valueOf)
                .collect(Collectors.joining(",", "[", "]"));
    }

    static float[] parse(String literal) {
        String inner = literal.substring(1, literal.length() - 1);
        if (inner.isBlank()) {
            return new float[0];
        }
        String[] parts = inner.split(",");
        float[] vector = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            vector[i] = Float.parseFloat(parts[i].trim());
        }
        return vector;
    }

    private static Float[] toBoxed(float[] vector) {
        Float[] boxed = new Float[vector.length];
        for (int i = 0; i < vector.length; i++) {
            boxed[i] = vector[i];
        }
        return boxed;
    }
}
