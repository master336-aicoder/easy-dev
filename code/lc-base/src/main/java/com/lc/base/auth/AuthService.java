package com.lc.base.auth;

import com.lc.base.security.PasswordHasher;
import com.lc.base.user.UserAuthRow;
import com.lc.base.user.UserRepository;
import com.lc.base.user.SysUser;
import com.lc.common.api.ErrorCode;
import com.lc.common.exception.BizException;
import com.lc.common.security.JwtUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 登录服务。M1 起失败计数与锁定时间落到 lc_user 表，多实例共享同一份状态。
 * 登录日志同时写入 lc_login_log，便于审计与异常登录排查。
 */
@Service
public class AuthService {

    private static final int MAX_FAILURES = 5;
    private static final long LOCK_MINUTES = 10L;
    private static final long TOKEN_TTL_MILLIS = 8 * 60 * 60 * 1000L;

    private final UserRepository userRepository;
    private final LoginLogService loginLogService;
    private final String jwtSecret;
    private final Long defaultTenantId;

    public AuthService(UserRepository userRepository,
                       LoginLogService loginLogService,
                       @Value("${lc.auth.jwt-secret}") String jwtSecret,
                       @Value("${lc.tenant.default-id:1}") Long defaultTenantId) {
        this.userRepository = userRepository;
        this.loginLogService = loginLogService;
        this.jwtSecret = jwtSecret;
        this.defaultTenantId = defaultTenantId;
    }

    public LoginResult login(String username, String password, String ip, String userAgent) {
        LocalDateTime now = LocalDateTime.now();

        UserAuthRow row = userRepository.findForLogin(defaultTenantId, username).orElse(null);
        if (row == null) {
            loginLogService.record(defaultTenantId, username, false, "用户不存在", ip, userAgent);
            throw new BizException(ErrorCode.LOGIN_FAILED);
        }

        if (!row.enabled()) {
            loginLogService.record(row.tenantId(), username, false, "账号已停用", ip, userAgent);
            throw new BizException(ErrorCode.ACCOUNT_LOCKED, "账号已停用，请联系管理员");
        }

        if (row.lockUntil() != null && row.lockUntil().isAfter(now)) {
            long remain = java.time.Duration.between(now, row.lockUntil()).toMinutes() + 1;
            loginLogService.record(row.tenantId(), username, false, "账号锁定中", ip, userAgent);
            throw new BizException(ErrorCode.ACCOUNT_LOCKED,
                    "账号已锁定，请 " + remain + " 分钟后再试");
        }

        if (!PasswordHasher.matches(password, row.passwordHash())) {
            int fails = row.failCountSafe() + 1;
            if (fails >= MAX_FAILURES) {
                userRepository.lock(row.id(), now.plusMinutes(LOCK_MINUTES));
                loginLogService.record(row.tenantId(), username, false,
                        "密码连续错误 " + fails + " 次，已锁定", ip, userAgent);
                throw new BizException(ErrorCode.ACCOUNT_LOCKED,
                        "密码连续错误 " + MAX_FAILURES + " 次，账号已锁定 " + LOCK_MINUTES + " 分钟");
            }
            userRepository.increaseFail(row.id());
            loginLogService.record(row.tenantId(), username, false, "密码错误", ip, userAgent);
            throw new BizException(ErrorCode.LOGIN_FAILED,
                    "账号或密码错误，还可尝试 " + (MAX_FAILURES - fails) + " 次");
        }

        userRepository.markLoginSuccess(row.id());
        loginLogService.record(row.tenantId(), username, true, null, ip, userAgent);

        long iat = System.currentTimeMillis();
        JwtUtil.Claims claims = new JwtUtil.Claims(
                row.id(), row.username(), row.tenantId(), row.deptId(),
                row.roles(), iat, iat + TOKEN_TTL_MILLIS);
        String token = JwtUtil.sign(claims, jwtSecret);

        return new LoginResult(token, TOKEN_TTL_MILLIS / 1000, toProfile(row));
    }

    /** 供登出时校验令牌使用。 */
    String jwtSecret() {
        return jwtSecret;
    }

    public UserProfile profile(Long userId) {
        SysUser user = userRepository.findById(userId)
                .orElseThrow(() -> new BizException(ErrorCode.DATA_NOT_FOUND, "用户不存在"));
        return new UserProfile(user.id(), user.username(), user.displayName(),
                user.tenantId(), user.deptId(), user.deptName(), user.roles());
    }

    private UserProfile toProfile(UserAuthRow row) {
        return new UserProfile(row.id(), row.username(), row.displayName(),
                row.tenantId(), row.deptId(), row.deptName(), row.roles());
    }

    public record LoginResult(String token, long expiresIn, UserProfile user) {
    }

    public record UserProfile(Long id, String username, String displayName,
                              Long tenantId, Long deptId, String deptName, List<String> roles) {
    }
}