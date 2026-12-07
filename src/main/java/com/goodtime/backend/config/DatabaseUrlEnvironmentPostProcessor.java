package com.goodtime.backend.config;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.Profiles;

/** Translates Fly.io / Heroku style DATABASE_URL (postgres://...) into Spring datasource properties when DB_URL is unset. */
public class DatabaseUrlEnvironmentPostProcessor implements EnvironmentPostProcessor {
    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        if (environment.acceptsProfiles(Profiles.of("test"))) return;
        String explicit = environment.getProperty("DB_URL");
        if (explicit != null && !explicit.isBlank()) return;
        String raw = environment.getProperty("DATABASE_URL");
        if (raw == null || raw.isBlank()) return;
        Map<String, Object> parsed = parse(raw.strip());
        if (!parsed.isEmpty()) {
            environment.getPropertySources().addFirst(new MapPropertySource("flyDatabaseUrl", parsed));
        }
    }

    static Map<String, Object> parse(String raw) {
        if (!raw.startsWith("postgres://") && !raw.startsWith("postgresql://")) return Map.of();
        URI uri = URI.create(raw);
        if (uri.getHost() == null || uri.getRawPath() == null || uri.getRawPath().length() <= 1) return Map.of();
        var props = new HashMap<String, Object>();
        StringBuilder jdbc = new StringBuilder("jdbc:postgresql://").append(uri.getHost());
        if (uri.getPort() > 0) jdbc.append(':').append(uri.getPort());
        jdbc.append(uri.getRawPath());
        if (uri.getRawQuery() != null && !uri.getRawQuery().isBlank()) jdbc.append('?').append(uri.getRawQuery());
        props.put("spring.datasource.url", jdbc.toString());
        String userInfo = uri.getRawUserInfo();
        if (userInfo != null && !userInfo.isBlank()) {
            String[] parts = userInfo.split(":", 2);
            props.put("spring.datasource.username", URLDecoder.decode(parts[0], StandardCharsets.UTF_8));
            if (parts.length == 2) props.put("spring.datasource.password", URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
        }
        return Map.copyOf(props);
    }
}
