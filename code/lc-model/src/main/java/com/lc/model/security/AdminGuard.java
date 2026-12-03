package com.lc.model.security;

import com.lc.common.api.ErrorCode;
import com.lc.common.context.UserContext;
import com.lc.common.exception.BizException;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 管理端权限校验：角色编码含 ADMIN 才允许建模操作。
 * 与 lc-base 的实现保持一致，待权限点表建成后统一改为按 perm 校验。
 */
@Component
public class AdminGuard {

    public void requireAdmin() {
        UserContext.LoginUser user = UserContext.require();
        List<String> roles = user.roles();
        if (roles == null || !roles.contains("ADMIN")) {
            throw new BizException(ErrorCode.FORBIDDEN, "没有操作权限");
        }
    }
}
