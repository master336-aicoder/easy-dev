package com.lc.base.security;

import com.lc.common.api.ErrorCode;
import com.lc.common.context.UserContext;
import com.lc.common.exception.BizException;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 管理端权限校验。M1 阶段按角色编码判定 ADMIN，待权限表建成后改为按权限点校验。
 * 所有管理类接口（用户、部门、角色、字典）在 Service 层统一调用，避免漏加注解。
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
