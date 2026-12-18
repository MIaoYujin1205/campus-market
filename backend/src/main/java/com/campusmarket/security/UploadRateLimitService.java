package com.campusmarket.security;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.campusmarket.common.BizException;
import com.campusmarket.config.StorageProperties;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

/**
 * 单机 Caffeine 上传频率限制。仅按用户 ID 计数，重启后清空。
 * 多实例部署时需要替换为 Redis 等共享存储。
 */
@Service
public class UploadRateLimitService {

    private final int maxUploadsPerHour;
    private final Cache<Long, AtomicInteger> counters;

    public UploadRateLimitService(StorageProperties storageProperties) {
        this.maxUploadsPerHour = storageProperties.maxUploadsPerHour();
        this.counters = Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(Duration.ofHours(1))
                .build();
    }

    public void checkAllowed(Long userId) {
        AtomicInteger count = counters.getIfPresent(userId);
        if (count != null && count.get() >= maxUploadsPerHour) {
            throw new BizException(HttpStatus.TOO_MANY_REQUESTS, "图片上传过于频繁，请稍后再试");
        }
    }

    public void recordUpload(Long userId) {
        counters.get(userId, key -> new AtomicInteger()).incrementAndGet();
    }
}
