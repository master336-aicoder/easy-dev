package com.lc.base.user;

import com.lc.base.security.PasswordHasher;
import com.lc.common.api.ErrorCode;
import com.lc.common.api.PageResult;
import com.lc.common.context.UserContext;
import com.lc.common.exception.BizException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 用户管理。M1 仅超管可操作，权限点校验在服务层统一收口。 */
@Service
public class UserAdminService {

    private static final int MAX_PAGE_SIZE = 100;

    private final UserAdminMapper mapper;

    public UserAdminService(UserAdminMapper mapper) {
        this.mapper = mapper;
    }

    public PageResult<UserAdminRow> page(int pageNum, int pageSize, String keyword) {
        requireAdmin();
        int num = Math.max(pageNum, 1);
        int size = Math.min(Math.max(pageSize, 1), MAX_PAGE_SIZE);
        Long tenantId = UserContext.tenantId();

        long total = mapper.count(tenantId, keyword);
        if (total == 0) {
            return PageResult.empty(num, size);
        }
        List<UserAdminRow> rows = mapper.page(tenantId, keyword, (num - 1) * size, size);
        return PageResult.of(total, num, size, rows);
    }

    @Transactional
    public Long create(CreateRequest req) {
        requireAdmin();
        Long tenantId = UserContext.tenantId();

        if (mapper.countByUsername(tenantId, req.username()) > 0) {
            throw new BizException(ErrorCode.DATA_DUPLICATED, "账号已存在：" + req.username());
        }

        mapper.insert(tenantId, req.deptId(), req.username(),
                PasswordHasher.hash(req.password()), req.displayName(),
                req.mobile(), req.email());

        Long userId = mapper.findIdByUsername(tenantId, req.username());
        assignRoles(userId, req.roleIds());
        return userId;
    }

    @Transactional
    public void update(Long id, UpdateRequest req) {
        requireAdmin();
        Long tenantId = UserContext.tenantId();
        if (mapper.exists(tenantId, id) == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "用户不存在");
        }
        mapper.updateProfile(tenantId, id, req.displayName(), req.deptId(), req.mobile(), req.email());
        assignRoles(id, req.roleIds());
    }

    public void updateStatus(Long id, boolean enabled) {
        requireAdmin();
        if (id.equals(UserContext.userId()) && !enabled) {
            throw new BizException(ErrorCode.BIZ_ERROR, "不能停用当前登录账号");
        }
        Long tenantId = UserContext.tenantId();
        if (mapper.exists(tenantId, id) == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "用户不存在");
        }
        mapper.updateStatus(tenantId, id, enabled ? 1 : 0);
    }

    public void resetPassword(Long id, String rawPassword) {
        requireAdmin();
        Long tenantId = UserContext.tenantId();
        if (mapper.exists(tenantId, id) == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "用户不存在");
        }
        mapper.updatePassword(tenantId, id, PasswordHasher.hash(rawPassword));
    }

    private void assignRoles(Long userId, List<Long> roleIds) {
        mapper.clearRoles(userId);
        if (roleIds == null) {
            return;
        }
        roleIds.stream().distinct().forEach(roleId -> mapper.insertRole(userId, roleId));
    }

    private void requireAdmin() {
        UserContext.LoginUser user = UserContext.require();
        if (user.roles() == null || !user.roles().contains("ADMIN")) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
    }

    public record CreateRequest(String username, String displayName, String password,
                                Long deptId, String mobile, String email, List<Long> roleIds) {
    }

    public record UpdateRequest(String displayName, Long deptId, String mobile,
                                String email, List<Long> roleIds) {
    }
}