package com.example.demo.config;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.support.NoOpCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * Redis wiring with graceful degradation (LF-202):
 *  - if Redis is unreachable at startup, cacheManager() falls back to a NoOpCacheManager
 *    so the application still boots (combined with spring.redis.connect-timeout);
 *  - runtime cache failures are swallowed by CacheErrorHandlerConfig.
 *
 * The RedisTemplate uses a dedicated ObjectMapper (with default typing) so stored DTOs
 * round-trip to their concrete type. It is intentionally NOT exposed as a bean — that keeps
 * default typing out of the Spring MVC ObjectMapper, so REST responses stay free of @class.
 */
@Slf4j
@Configuration
@EnableCaching
public class RedisConfig {

    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory factory) {
        ObjectMapper redisMapper = new ObjectMapper();
        redisMapper.registerModule(new JavaTimeModule());
        redisMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        redisMapper.activateDefaultTyping(
                BasicPolymorphicTypeValidator.builder()
                        .allowIfSubType("com.example.demo.")
                        .allowIfSubType("java.")
                        .build(),
                ObjectMapper.DefaultTyping.NON_FINAL,
                JsonTypeInfo.As.PROPERTY);

        GenericJackson2JsonRedisSerializer json = new GenericJackson2JsonRedisSerializer(redisMapper);

        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);
        template.setKeySerializer(new StringRedisSerializer());
        template.setValueSerializer(json);
        template.setHashKeySerializer(new StringRedisSerializer());
        template.setHashValueSerializer(json);
        template.afterPropertiesSet();
        return template;
    }

    @Bean
    public CacheManager cacheManager(RedisConnectionFactory factory) {
        try {
            factory.getConnection().ping();
            log.info("Redis reachable — using RedisCacheManager.");
            return RedisCacheManager.builder(factory).build();
        } catch (Exception e) {
            log.warn("Redis unavailable at startup ({}). Falling back to NoOpCacheManager.", e.getMessage());
            return new NoOpCacheManager();
        }
    }
}
