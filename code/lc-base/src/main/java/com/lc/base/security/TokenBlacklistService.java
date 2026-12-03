package com.lc.base.security;

import com.lc.common.security.JwtUtil;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 令牌黑名单。登出时把令牌指纹写入 Redis，过期时间与令牌剩余有效期一致，
 * 到点自动清理，不会无限增长。Redis 不可用时降级为"不吊销"，不影响主流程。
 */
@Service
public class TokenBlacklistService {

    private static final String PREFIX = "lc:token:black:";

    private final StringRedisTemplate redis;

    public TokenBlacklistService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** 吊销令牌，ttlMillis 为剩余有效期，小于等于 0 时忽略。 */
    public void revoke(String token, long ttlMillis) {
        if (token == null || token.isBlank() || ttlMillis <= 0) {
            return;
        }
        try {
            redis.opsForValue().set(PREFIX + JwtUtil.tokenKey(token), "1", Duration.ofMillis(ttlMillis));
        } catch (RuntimeException ignored) {
            // 缓存不可用不阻断登出，前端已丢弃令牌
        }
    }

    public boolean isRevoked(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(redis.hasKey(PREFIX + JwtUtil.tokenKey(token)));
        } catch (RuntimeException e) {
            return false;
        }
    }
}
