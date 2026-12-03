package com.lc.base.role;

import com.lc.base.security.AdminGuard;
import com.lc.common.api.ErrorCode;
import com.lc.common.context.UserContext;
import com.lc.common.exception.BizException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 角色维护与菜单授权。内置 ADMIN 角色不可删除，编码不可修改。 */
@Service
public class RoleService {

    private final RoleMapper roleMapper;
    private final AdminGuard adminGuard;

    public RoleService(RoleMapper roleMapper, AdminGuard adminGuard) {
        this.roleMapper = roleMapper;
        this.adminGuard = adminGuard;
    }

    public List<RoleListRow> list() {
        adminGuard.requireAdmin();
        return roleMapper.listAdmin(UserContext.tenantId());
    }

    @Transactional
    public Long create(RoleCommand cmd) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        if (roleMapper.countByCode(tenantId, cmd.code(), null) > 0) {
            throw new BizException(ErrorCode.DATA_DUPLICATED, "角色编码已存在：" + cmd.code());
        }
        roleMapper.insert(tenantId, cmd.code(), cmd.name(),
                cmd.dataScope() == null ? 1 : cmd.dataScope(), cmd.remark());
        return roleMapper.lastInsertId();
    }

    @Transactional
    public void update(Long id, RoleCommand cmd) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        RoleListRow current = roleMapper.findById(tenantId, id);
        if (current == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "角色不存在");
        }
        if (roleMapper.countByCode(tenantId, cmd.code(), id) > 0) {
            throw new BizException(ErrorCode.DATA_DUPLICATED, "角色编码已存在：" + cmd.code());
        }
        if ("ADMIN".equals(current.code()) && !"ADMIN".equals(cmd.code())) {
            throw new BizException(ErrorCode.BIZ_ERROR, "内置管理员角色编码不可修改");
        }
        roleMapper.update(tenantId, id, cmd.code(), cmd.name(),
                cmd.dataScope() == null ? current.dataScope() : cmd.dataScope(), cmd.remark());
    }

    @Transactional
    public void delete(Long id) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        RoleListRow current = roleMapper.findById(tenantId, id);
        if (current == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "角色不存在");
        }
        if ("ADMIN".equals(current.code())) {
            throw new BizException(ErrorCode.BIZ_ERROR, "内置管理员角色不可删除");
        }
        if (roleMapper.countMembers(id) > 0) {
            throw new BizException(ErrorCode.BIZ_ERROR, "该角色下还有用户，不能删除");
        }
        roleMapper.clearMenus(id);
        roleMapper.disable(tenantId, id);
    }

    public List<Long> menuIds(Long roleId) {
        adminGuard.requireAdmin();
        return roleMapper.menuIds(roleId);
    }

    @Transactional
    public void assignMenus(Long roleId, List<Long> menuIds) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        RoleListRow current = roleMapper.findById(tenantId, roleId);
        if (current == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "角色不存在");
        }
        roleMapper.clearMenus(roleId);
        if (menuIds != null && !menuIds.isEmpty()) {
            roleMapper.insertMenus(roleId, menuIds);
        }
    }

    public record RoleCommand(String code, String name, Integer dataScope, String remark) {
    }

    /** 角色成员列表。 */
    public List<RoleMemberRow> members(Long roleId) {
        adminGuard.requireAdmin();
        return roleMapper.listMembers(roleId);
    }

    /** 批量添加成员，已有关系会被忽略。 */
    @Transactional
    public int addMembers(Long roleId, List<Long> userIds) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        if (roleMapper.findById(tenantId, roleId) == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "角色不存在");
        }
        if (userIds == null || userIds.isEmpty()) {
            return 0;
        }
        return roleMapper.insertMembers(roleId, userIds);
    }

    /** 移除单个成员；内置 admin 账号不可从 ADMIN 角色移除。 */
    @Transactional
    public void removeMember(Long roleId, Long userId) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        RoleListRow current = roleMapper.findById(tenantId, roleId);
        if (current == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "角色不存在");
        }
        if ("ADMIN".equals(current.code())) {
            List<RoleMemberRow> members = roleMapper.listMembers(roleId);
            boolean isBuiltinAdmin = members.stream()
                    .anyMatch(m -> m.id().equals(userId) && "admin".equals(m.username()));
            if (isBuiltinAdmin) {
                throw new BizException(ErrorCode.BIZ_ERROR, "内置管理员账号不可从管理员角色移除");
            }
        }
        roleMapper.deleteMember(roleId, userId);
    }
}
