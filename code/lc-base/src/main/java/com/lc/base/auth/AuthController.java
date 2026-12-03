package com.lc.base.auth;

import com.lc.common.api.R;
import com.lc.common.context.UserContext;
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

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public R<AuthService.LoginResult> login(@Valid @RequestBody LoginRequest req,
                                            HttpServletRequest request) {
        return R.ok(authService.login(req.username().trim(), req.password(),
                clientIp(request), request.getHeader("User-Agent")));
    }

    @PostMapping("/logout")
    public R<Void> logout() {
        // 无状态 JWT 的服务端不做会话销毁，前端丢弃令牌即可；
        // 强制失效需引入令牌黑名单，排在 M1 后续批次。
        return R.ok();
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