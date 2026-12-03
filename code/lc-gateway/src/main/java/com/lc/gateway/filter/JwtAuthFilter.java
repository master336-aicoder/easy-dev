package com.lc.gateway.filter;

import com.lc.common.api.ErrorCode;
import com.lc.common.security.JwtUtil;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 网关统一鉴权。放行白名单以外的请求必须携带有效 JWT，
 * 校验通过后把用户身份写入内部请求头，下游服务不再重复解析令牌。
 */
@Component
public class JwtAuthFilter implements GlobalFilter, Ordered {

    private static final List<String> WHITE_LIST = List.of(
            "/api/auth/login",
            "/api/auth/captcha",
            "/actuator/health",
            "/actuator/info"
    );

    private final LcGatewayProperties props;
    private final ReactiveStringRedisTemplate redis;

    public JwtAuthFilter(LcGatewayProperties props, ReactiveStringRedisTemplate redis) {
        this.props = props;
        this.redis = redis;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();

        if (isWhiteListed(path)) {
            return chain.filter(exchange);
        }

        String auth = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        String token = auth != null && auth.startsWith("Bearer ") ? auth.substring(7) : null;

        try {
            JwtUtil.Claims claims = JwtUtil.verify(token, props.getJwtSecret());
            ServerHttpRequest mutated = exchange.getRequest().mutate()
                    .header("X-User-Id", String.valueOf(claims.userId()))
                    .header("X-Username", claims.username() == null ? "" : claims.username())
                    .header("X-Tenant-Id", String.valueOf(claims.tenantId()))
                    .header("X-Dept-Id", String.valueOf(claims.deptId()))
                    .header("X-Roles", String.join(",", claims.roles() == null ? List.of() : claims.roles()))
                    .header("X-Trace-Id", java.util.UUID.randomUUID().toString().replace("-", ""))
                    .build();
            String blackKey = "lc:token:black:" + JwtUtil.tokenKey(token);
            return redis.hasKey(blackKey)
                    .onErrorReturn(false)
                    .defaultIfEmpty(false)
                    .flatMap(revoked -> Boolean.TRUE.equals(revoked)
                            ? unauthorized(exchange.getResponse(), ErrorCode.UNAUTHORIZED.getCode(),
                                    "登录已失效，请重新登录")
                            : chain.filter(exchange.mutate().request(mutated).build()));
        } catch (Exception e) {
            return unauthorized(exchange.getResponse(), ErrorCode.UNAUTHORIZED.getCode(),
                    ErrorCode.UNAUTHORIZED.getMessage());
        }
    }

    private boolean isWhiteListed(String path) {
        return WHITE_LIST.stream().anyMatch(path::startsWith);
    }

    private Mono<Void> unauthorized(ServerHttpResponse response, int code, String message) {
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = "{\"code\":" + code + ",\"message\":\"" + message + "\",\"data\":null}";
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -100;
    }
}