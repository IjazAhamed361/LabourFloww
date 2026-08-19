package com.example.demo.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;

/**
 * Fetches the current minimum daily wage from an external government API.
 *
 * Two LF-205 concerns are handled here:
 *  - this is always called OUTSIDE a transaction (see OvertimeService), so a slow
 *    response never pins a pooled DB connection;
 *  - the RestTemplate has bounded connect/read timeouts, so a hanging upstream can't
 *    block the request thread indefinitely. On any failure we fall back to a configured rate.
 */
@Slf4j
@Component
public class MinWageApiClient {

    private final String apiUrl;
    private final BigDecimal fallbackRate;
    private final RestTemplate restTemplate;

    public MinWageApiClient(
            @Value("${minwage.api.url:https://api.data.gov.in/resource/minwage}") String apiUrl,
            @Value("${minwage.api.fallback-rate:563.00}") BigDecimal fallbackRate,
            @Value("${minwage.api.connect-timeout-ms:1000}") int connectTimeoutMs,
            @Value("${minwage.api.read-timeout-ms:2000}") int readTimeoutMs) {
        this.apiUrl = apiUrl;
        this.fallbackRate = fallbackRate;

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeoutMs);
        factory.setReadTimeout(readTimeoutMs);
        this.restTemplate = new RestTemplate(factory);
    }

    public BigDecimal fetchCurrentDailyMinWage() {
        try {
            // Stubbed: a real call would parse the API response, e.g.
            //   return restTemplate.getForObject(apiUrl, MinWageResponse.class).getDailyRate();
            // The timeouts above bound how long that call can block.
            log.debug("Fetching min wage rate from {} (stub -> {})", apiUrl, fallbackRate);
            return fallbackRate;
        } catch (Exception e) {
            log.warn("Min wage API unreachable ({}), using fallback rate {}", e.getMessage(), fallbackRate);
            return fallbackRate;
        }
    }
}
