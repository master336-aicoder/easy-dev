package com.lc.base.auth;

import com.lc.common.api.R;
import com.lc.common.context.UserContext;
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
    public R<AuthService.LoginResult> login(@Valid @RequestBody LoginRequest req) {
        return R.ok(authService.login(req.username().trim(), req.password()));
    }

    @PostMapping("/logout")
    public R<Void> logout() {
        // 无状态 JWT 的服务端不做会话销毁，前端丢弃令牌即可；
        // 若需强制失效，M1 引入 Redis 黑名单后在此写入 jti。
        return R.ok();
    }

    @GetMapping("/profile")
    public R<AuthService.UserProfile> profile() {
        return R.ok(authService.profile(UserContext.userId()));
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