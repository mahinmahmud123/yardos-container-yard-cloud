package com.isoftstone.container.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration
@EnableCaching
public class CacheConfig {

    public static final String CACHE_BY_NO = "containerByNo";
    public static final String CACHE_AVAILABLE = "containerAvailable";
    public static final String CACHE_STATS = "containerStats";

    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager(CACHE_BY_NO, CACHE_AVAILABLE, CACHE_STATS);
        manager.setCaffeine(Caffeine.newBuilder()
                .maximumSize(800)
                .expireAfterWrite(Duration.ofSeconds(60))
                .recordStats());
        return manager;
    }
}
