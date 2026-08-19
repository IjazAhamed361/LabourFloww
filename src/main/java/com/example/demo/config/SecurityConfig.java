package com.example.demo.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * LF-201 Fix: Spring Security must enable .cors() so that CORS preflight
 * OPTIONS requests are handled BEFORE authentication filters.
 *
 * Without this, OPTIONS requests return 401/403 before the CORS headers
 * are added, causing browsers to block all cross-origin requests.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            // LF-201: Enable CORS — picks up the CorsConfig WebMvcConfigurer bean
            .cors()
            .and()
            // Disable CSRF for stateless REST API
            .csrf().disable()
            // Permit all API endpoints — add auth rules here when needed
            .authorizeRequests()
                .antMatchers("/api/**").permitAll()
                .anyRequest().authenticated();

        return http.build();
    }
}
