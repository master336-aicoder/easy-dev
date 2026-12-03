package com.lc.base.auth;

import com.lc.base.user.SysUser;
import com.lc.base.user.UserRepository;
import com.lc.common.api.ErrorCode;
import com.lc.common.exception.BizException;
import com.lc.common.security.JwtUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** 登录服务：校验密码、失败计数锁定、签发令牌。 */
@Service
public class AuthService {

    private static final int MAX_FAILURES = 5;
    private static final long LOCK_MILLIS = 10 * 60 * 1000L;
    private static final long TOKEN_TTL_MILLIS = 8 * 60 * 60 * 1000L;

    private final UserRepository userRepository;
    private final String jwtSecret;

    /** username -> 失败状态。多实例部署时迁移到 Redis。 */
    private final Map<String, FailState> failures = new ConcurrentHashMap<>();

    private static final class FailState {
        int count;
        long lockedUntil;
    }

    public AuthService(UserRepository userRepository,
                       @Value("${lc.auth.jwt-secret}") String jwtSecret) {
        this.userRepository = userRepository;
        this.jwtSecret = jwtSecret;
    }

    public LoginResult login(String username, String password) {
        FailState state = failures.computeIfAbsent(username, k -> new FailState());
        long now = System.currentTimeMillis();
        if (state.lockedUntil > now) {
            long remainMinutes = (state.lockedUntil - now) / 60000L + 1;
            throw new BizException(ErrorCode.ACCOUNT_LOCKED,
                    "账号已锁定，请 " + remainMinutes + " 分钟后再试");
        }

        SysUser user = userRepository.findByUsername(username)
                .orElseThrow(() -> {
                    recordFailure(state);
                    return new BizException(ErrorCode.LOGIN_FAILED);
                });

        if (!user.enabled()) {
            throw new BizException(ErrorCode.ACCOUNT_LOCKED, "账号已停用，请联系管理员");
        }
        if (!com.lc.base.security.PasswordHasher.matches(password, user.passwordHash())) {
            recordFailure(state);
            throw new BizException(ErrorCode.LOGIN_FAILED);
        }

        failures.remove(username);

        long iat = System.currentTimeMillis();
        JwtUtil.Claims claims = new JwtUtil.Claims(
                user.id(), user.username(), user.tenantId(), user.deptId(),
                user.roles(), iat, iat + TOKEN_TTL_MILLIS);
        String token = JwtUtil.sign(claims, jwtSecret);

        return new LoginResult(token, TOKEN_TTL_MILLIS / 1000,
                new UserProfile(user.id(), user.username(), user.displayName(),
                        user.tenantId(), user.deptId(), user.deptName(), user.roles()));
    }

    public UserProfile profile(Long userId) {
        SysUser user = userRepository.findById(userId)
                .orElseThrow(() -> new BizException(ErrorCode.DATA_NOT_FOUND, "用户不存在"));
        return new UserProfile(user.id(), user.username(), user.displayName(),
                user.tenantId(), user.deptId(), user.deptName(), user.roles());
    }

    private void recordFailure(FailState state) {
        state.count++;
        if (state.count >= MAX_FAILURES) {
            state.lockedUntil = System.currentTimeMillis() + LOCK_MILLIS;
            state.count = 0;
        }
    }

    public record LoginResult(String token, long expiresIn, UserProfile user) {
    }

    public record UserProfile(Long id, String username, String displayName,
                              Long tenantId, Long deptId, String deptName, List<String> roles) {
    }
}