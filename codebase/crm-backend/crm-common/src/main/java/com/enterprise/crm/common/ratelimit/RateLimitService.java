package com.enterprise.crm.common.ratelimit;

import com.enterprise.crm.common.exception.CrmRateLimitException;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
@Slf4j
public class RateLimitService {

    private static final Map<String, long[]> LIMITS = Map.of(
        "DEFAULT",         new long[]{100, 60},
        "WRITE",           new long[]{30,  60},
        "SEARCH",          new long[]{60,  60},
        "EXPORT",          new long[]{5,   60},
        "AUTH",            new long[]{10,  60},
        "LEAD_SCORE",      new long[]{20,  60}
    );

    private final Map<String, Bucket> localBuckets = new ConcurrentHashMap<>();

    public void checkLimit(UUID tenantId, UUID userId, String endpointGroup) {
        String key = "rl:" + tenantId + ":" + userId + ":" + endpointGroup;
        Bucket bucket = localBuckets.computeIfAbsent(key, k -> createBucket(endpointGroup));
        if (!bucket.tryConsume(1)) {
            long retryAfter = bucket.getAvailableTokens() >= 0
                    ? getLimitSeconds(endpointGroup) : 60L;
            log.warn("Rate limit exceeded for key={}", key);
            throw new CrmRateLimitException(retryAfter);
        }
    }

    private Bucket createBucket(String group) {
        long[] config = LIMITS.getOrDefault(group, LIMITS.get("DEFAULT"));
        long capacity = config[0];
        long refillPeriodSeconds = config[1];
        Bandwidth bandwidth = Bandwidth.builder()
                .capacity(capacity)
                .refillIntervally(capacity, Duration.ofSeconds(refillPeriodSeconds))
                .build();
        return Bucket.builder().addLimit(bandwidth).build();
    }

    private long getLimitSeconds(String group) {
        long[] config = LIMITS.getOrDefault(group, LIMITS.get("DEFAULT"));
        return config[1];
    }
}
