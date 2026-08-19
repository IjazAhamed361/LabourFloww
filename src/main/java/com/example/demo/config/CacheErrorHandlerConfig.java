package com.example.demo.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.annotation.CachingConfigurerSupport;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Configuration;

/**
 * LF-202 Fix: Runtime cache error handler.
 *
 * Catches any Redis exceptions that occur AFTER startup (network blip,
 * Redis restart, connection pool exhaustion) and logs them without
 * propagating the exception to the caller.
 *
 * This means all @Cacheable/@CachePut/@CacheEvict annotated methods
 * degrade gracefully to direct DB access if Redis is unavailable.
 */
@Slf4j
@Configuration
public class CacheErrorHandlerConfig extends CachingConfigurerSupport {

    @Override
    public CacheErrorHandler errorHandler() {
        return new CacheErrorHandler() {

            @Override
            public void handleCacheGetError(RuntimeException e, Cache cache, Object key) {
                log.warn("[Cache GET] Cache '{}' failed for key '{}': {}",
                        cache.getName(), key, e.getMessage());
                // Return null → method proceeds to real DB call
            }

            @Override
            public void handleCachePutError(RuntimeException e, Cache cache, Object key, Object value) {
                log.warn("[Cache PUT] Cache '{}' failed for key '{}': {}",
                        cache.getName(), key, e.getMessage());
                // Data was already fetched from DB — just skip caching
            }

            @Override
            public void handleCacheEvictError(RuntimeException e, Cache cache, Object key) {
                log.warn("[Cache EVICT] Cache '{}' failed for key '{}': {}",
                        cache.getName(), key, e.getMessage());
                // Stale cache entry may remain — acceptable for our use case
            }

            @Override
            public void handleCacheClearError(RuntimeException e, Cache cache) {
                log.warn("[Cache CLEAR] Cache '{}' failed: {}", cache.getName(), e.getMessage());
            }
        };
    }
}
