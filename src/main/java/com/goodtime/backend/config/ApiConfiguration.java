package com.goodtime.backend.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.servlet.config.annotation.*;

@Configuration
@EnableScheduling
public class ApiConfiguration implements WebMvcConfigurer {
    private final String[] origins;

    public ApiConfiguration(@Value("${goodtime.cors-origins}") String[] origins) {
        this.origins = origins;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/v1/**").allowedOrigins(origins)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("Content-Type", VisitorFilter.HEADER)
                .exposedHeaders(VisitorFilter.HEADER).allowCredentials(true).maxAge(3600);
    }

    @Bean
    OpenAPI goodtimeOpenApi() {
        return new OpenAPI().info(new Info().title("Goodtime.today API").version("v1")
                .description("Location-aware Panchang, daily Muhurat, and visitor-scoped profiles. "
                        + "Guests repeat the X-Visitor-Id header. Signed-in sessions use the gt_visitor_id cookie."));
    }
}
