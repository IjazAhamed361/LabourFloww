package com.example.demo.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

/**
 * LF-201 Fix: CORS configuration via WebMvcConfigurer bean.
 *
 * Why this approach:
 * - Defines CORS globally for all endpoints in one place
 * - Allowed origins are externalized to application.yml (cors.allowed-origins)
 * - Must be registered BEFORE Spring Security auth filters — ensured by SecurityConfig
 *   which sets .cors() on the HttpSecurity to pick up this bean automatically
 */
@Slf4j
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    @Value("${cors.allowed-origins:http://localhost:3000}")
    private List<String> allowedOrigins;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        log.info("CORS configured for origins: {}", allowedOrigins);
        registry.addMapping("/api/**")
                .allowedOrigins(allowedOrigins.toArray(new String[0]))
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }

    /**
     * Bean used by SecurityConfig to apply CORS before auth filters.
     */
    @Bean
    public WebMvcConfigurer corsConfigurer() {
        return this;
    }
}
