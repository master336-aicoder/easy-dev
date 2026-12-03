package com.lc.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lc.common.api.ErrorCode;
import com.lc.common.exception.BizException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 轻量 JWT 实现（HS256），不依赖第三方库。
 * 只做签名与过期校验，不做加密；载荷中不放敏感信息。
 */
public final class JwtUtil {

    private static final Base64.Encoder ENC = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DEC = Base64.getUrlDecoder();
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String HEADER_JSON = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";

    private JwtUtil() {
    }

    /** 登录成功后签发的用户身份。 */
    public record Claims(Long userId, String username, Long tenantId, Long deptId,
                         List<String> roles, long issuedAt, long expiresAt) {
    }

    public static String sign(Claims c, String secret) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("sub", c.userId());
            payload.put("usr", c.username());
            payload.put("tid", c.tenantId());
            payload.put("did", c.deptId());
            payload.put("rol", c.roles());
            payload.put("iat", c.issuedAt());
            payload.put("exp", c.expiresAt());

            String head = ENC.encodeToString(HEADER_JSON.getBytes(StandardCharsets.UTF_8));
            String body = ENC.encodeToString(MAPPER.writeValueAsBytes(payload));
            String content = head + "." + body;
            return content + "." + ENC.encodeToString(hmac(content, secret));
        } catch (Exception e) {
            throw new BizException(ErrorCode.SYSTEM_ERROR, "签发令牌失败");
        }
    }

    public static Claims verify(String token, String secret) {
        if (token == null || token.isBlank()) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw new BizException(ErrorCode.TOKEN_INVALID);
        }
        String content = parts[0] + "." + parts[1];
        byte[] expected = hmac(content, secret);
        byte[] actual = DEC.decode(parts[2]);
        if (!MessageDigest.isEqual(expected, actual)) {
            throw new BizException(ErrorCode.TOKEN_INVALID);
        }
        try {
            Map<?, ?> payload = MAPPER.readValue(DEC.decode(parts[1]), Map.class);
            long exp = ((Number) payload.get("exp")).longValue();
            if (exp < System.currentTimeMillis()) {
                throw new BizException(ErrorCode.UNAUTHORIZED);
            }
            Long userId = payload.get("sub") == null ? null : ((Number) payload.get("sub")).longValue();
            Long tenantId = payload.get("tid") == null ? null : ((Number) payload.get("tid")).longValue();
            Long deptId = payload.get("did") == null ? null : ((Number) payload.get("did")).longValue();
            List<String> roles = new ArrayList<>();
            Object rolRaw = payload.get("rol");
            if (rolRaw instanceof List<?> list) {
                for (Object item : list) {
                    if (item != null) {
                        roles.add(String.valueOf(item));
                    }
                }
            }
            return new Claims(userId, (String) payload.get("usr"), tenantId, deptId, roles,
                    ((Number) payload.get("iat")).longValue(), exp);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ErrorCode.TOKEN_INVALID);
        }
    }

    /** 令牌指纹：用作黑名单键，不存储原始令牌。 */
    public static String tokenKey(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new BizException(ErrorCode.SYSTEM_ERROR, "令牌指纹计算失败");
        }
    }

    private static byte[] hmac(String content, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(content.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new BizException(ErrorCode.SYSTEM_ERROR, "签名计算失败");
        }
    }
}