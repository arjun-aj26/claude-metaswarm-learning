package com.enterprise.crm.common.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class JwtRevocationService {

    private static final String BLOCKLIST_PREFIX      = "blocklist:";
    private static final String USER_REVOKED_PREFIX   = "user_revoked:";

    private final StringRedisTemplate redisTemplate;

    public void revokeToken(String jti, Instant expiresAt) {
        Duration ttl = Duration.between(Instant.now(), expiresAt);
        if (!ttl.isNegative()) {
            redisTemplate.opsForValue().set(BLOCKLIST_PREFIX + jti, "1", ttl);
            log.debug("Token revoked: jti={}", jti);
        }
    }

    public boolean isRevoked(String jti) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(BLOCKLIST_PREFIX + jti));
    }

    public void revokeAllUserTokens(UUID userId) {
        String key = USER_REVOKED_PREFIX + userId;
        redisTemplate.opsForValue().set(key, Instant.now().toString(), Duration.ofDays(30));
        log.info("All tokens revoked for user: {}", userId);
    }

    public boolean isAllRevoked(UUID userId, Instant tokenIssuedAt) {
        String key    = USER_REVOKED_PREFIX + userId;
        String revokedAt = redisTemplate.opsForValue().get(key);
        if (revokedAt == null) return false;
        Instant revokedInstant = Instant.parse(revokedAt);
        return tokenIssuedAt.isBefore(revokedInstant);
    }
}
