package com.campusmarket.security;

import java.time.Duration;
import java.util.Locale;

import org.springframework.stereotype.Service;

import com.campusmarket.config.SecurityProperties;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

/**
 * 基于 Caffeine 的登录失败次数限制（单机内存，重启会清空）。
 * 后续如果多实例部署，需改成 Redis 等共享存储。
 */
@Service
public class LoginAttemptService {

    private final int maxFailures;
    private final Cache<String, Integer> failures;

    public LoginAttemptService(SecurityProperties securityProperties) {
        this.maxFailures = securityProperties.loginMaxFailures();
        this.failures = Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(Duration.ofMinutes(securityProperties.loginWindowMinutes()))
                .build();
    }

    public boolean isBlocked(String email) {
        Integer count = failures.getIfPresent(key(email));
        return count != null && count >= maxFailures;
    }

    public void recordFailure(String email) {
        failures.asMap().merge(key(email), 1, Integer::sum);
    }

    public void reset(String email) {
        failures.invalidate(key(email));
    }

    private String key(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
