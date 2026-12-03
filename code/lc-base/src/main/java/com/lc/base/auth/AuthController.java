package com.lc.base.auth;

import com.lc.base.security.TokenBlacklistService;
import com.lc.common.api.R;
import com.lc.common.context.UserContext;
import com.lc.common.security.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final TokenBlacklistService blacklistService;

    public AuthController(AuthService authService, TokenBlacklistService blacklistService) {
        this.authService = authService;
        this.blacklistService = blacklistService;
    }

    @PostMapping("/login")
    public R<AuthService.LoginResult> login(@Valid @RequestBody LoginRequest req,
                                            HttpServletRequest request) {
        return R.ok(authService.login(req.username().trim(), req.password(),
                clientIp(request), request.getHeader("User-Agent")));
    }

    @PostMapping("/logout")
    public R<Void> logout(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7);
            try {
                JwtUtil.Claims claims = JwtUtil.verify(token, jwtSecret());
                blacklistService.revoke(token, claims.expiresAt() - System.currentTimeMillis());
            } catch (RuntimeException ignored) {
                // 令牌已失效时无需吊销，登出接口始终返回成功
            }
        }
        return R.ok();
    }

    private String jwtSecret() {
        return authService.jwtSecret();
    }

    @GetMapping("/profile")
    public R<AuthService.UserProfile> profile() {
        return R.ok(authService.profile(UserContext.userId()));
    }

    private static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    public record LoginRequest(
            @NotBlank(message = "账号不能为空")
            @Size(max = 50, message = "账号长度不能超过 50")
            String username,

            @NotBlank(message = "密码不能为空")
            @Size(min = 6, max = 64, message = "密码长度需在 6~64 之间")
            String password
    ) {
    }
}