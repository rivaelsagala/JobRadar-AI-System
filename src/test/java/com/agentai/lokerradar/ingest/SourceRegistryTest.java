package com.agentai.lokerradar.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.agentai.lokerradar.source.JobSource;
import com.agentai.lokerradar.source.RawJob;
import java.util.List;
import org.junit.jupiter.api.Test;

class SourceRegistryTest {

    @Test
    void findsASourceByItsName() {
        SourceRegistry registry = new SourceRegistry(List.of(source("remotive"), source("arbeitnow")));

        assertThat(registry.byName("arbeitnow").name()).isEqualTo("arbeitnow");
        assertThat(registry.all()).hasSize(2);
    }

    @Test
    void rejectsANameNobodyRegistered() {
        SourceRegistry registry = new SourceRegistry(List.of(source("remotive")));

        assertThatThrownBy(() -> registry.byName("jobstreet"))
                .isInstanceOf(UnknownSourceException.class)
                .hasMessageContaining("jobstreet")
                .hasMessageContaining("remotive");
    }

    private static JobSource source(String name) {
        return new JobSource() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public List<RawJob> fetch() {
                return List.of();
            }
        };
    }
}
