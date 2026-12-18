package com.agentai.lokerradar.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AdminTokenTest {

    private final AdminToken token = new AdminToken("s3cret-value");

    @Test
    void acceptsTheExactBearerHeader() {
        assertThat(token.matches("Bearer s3cret-value")).isTrue();
    }

    @Test
    void rejectsAWrongValue() {
        assertThat(token.matches("Bearer something-else")).isFalse();
    }

    @Test
    void rejectsAMissingOrMalformedHeader() {
        assertThat(token.matches(null)).isFalse();
        assertThat(token.matches("")).isFalse();
        assertThat(token.matches("s3cret-value")).isFalse();
        assertThat(token.matches("Basic s3cret-value")).isFalse();
    }

    @Test
    void rejectsEverythingWhenNoTokenIsConfigured() {
        assertThat(new AdminToken("").matches("Bearer ")).isFalse();
        assertThat(new AdminToken(null).matches("Bearer ")).isFalse();
    }
}
