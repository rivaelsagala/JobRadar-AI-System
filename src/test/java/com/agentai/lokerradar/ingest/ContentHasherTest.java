package com.agentai.lokerradar.ingest;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ContentHasherTest {

    private final ContentHasher hasher = new ContentHasher();

    @Test
    void sameContentProducesSameHash() {
        String first = hasher.hash("Java Engineer", "Acme", "Remote", "Build services");
        String second = hasher.hash("Java Engineer", "Acme", "Remote", "Build services");

        assertThat(first).isEqualTo(second).hasSize(64);
    }

    @Test
    void hashIgnoresCaseAndWhitespaceNoise() {
        String noisy = hasher.hash("Java  Engineer ", " ACME", "Remote ", "Build\n services");
        String clean = hasher.hash("java engineer", "acme", "remote", "build services");

        assertThat(noisy).isEqualTo(clean);
    }

    @Test
    void differentTitleProducesDifferentHash() {
        String first = hasher.hash("Java Engineer", "Acme", "Remote", "x");
        String second = hasher.hash("Java Developer", "Acme", "Remote", "x");

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void nullLocationIsTreatedAsEmpty() {
        String missing = hasher.hash("Java Engineer", "Acme", null, "x");
        String empty = hasher.hash("Java Engineer", "Acme", "", "x");

        assertThat(missing).isEqualTo(empty);
    }
}
