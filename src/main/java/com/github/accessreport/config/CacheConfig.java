package com.github.accessreport.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

@Configuration
public class CacheConfig {

    public static final String REPOS_CACHE = "repositories";
    public static final String COLLABORATORS_CACHE = "collaborators";
    public static final String TEAMS_CACHE = "teams";
    public static final String REPORT_CACHE = "accessReport";

    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager cacheManager = new CaffeineCacheManager(
            REPOS_CACHE, COLLABORATORS_CACHE, TEAMS_CACHE, REPORT_CACHE
        );
        cacheManager.setCaffeine(
            Caffeine.newBuilder()
                .maximumSize(500)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
        );
        return cacheManager;
    }
}
