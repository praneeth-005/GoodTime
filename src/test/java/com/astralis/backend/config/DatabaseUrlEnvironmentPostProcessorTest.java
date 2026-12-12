package com.astralis.backend.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

class DatabaseUrlEnvironmentPostProcessorTest {
    private final DatabaseUrlEnvironmentPostProcessor processor = new DatabaseUrlEnvironmentPostProcessor();

    @Test
    void parsesPostgresUrlIntoSpringDatasourceProperties() {
        var env = new MockEnvironment();
        env.getPropertySources().addLast(new MapPropertySource("env", java.util.Map.of(
                "DATABASE_URL", "postgres://goodtime:p%40ss%3Aword@goodtime-db.internal:5432/goodtime_db?sslmode=disable")));

        processor.postProcessEnvironment(env, new SpringApplication());

        assertThat(env.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://goodtime-db.internal:5432/goodtime_db?sslmode=disable");
        assertThat(env.getProperty("spring.datasource.username")).isEqualTo("goodtime");
        assertThat(env.getProperty("spring.datasource.password")).isEqualTo("p@ss:word");
    }

    @Test
    void preservesExplicitDbUrlWhenPresent() {
        var env = new MockEnvironment();
        env.getPropertySources().addLast(new MapPropertySource("env", java.util.Map.of(
                "DB_URL", "jdbc:postgresql://custom:5432/custom_db",
                "DATABASE_URL", "postgres://ignored:ignored@other:5432/other_db")));

        processor.postProcessEnvironment(env, new SpringApplication());

        assertThat(env.getProperty("spring.datasource.url")).isNull();
    }
}
