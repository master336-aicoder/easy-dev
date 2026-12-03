package com.lc.base.user;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 用户存储（M1 起走 lc_user 表）。
 * 对外仍暴露 SysUser，避免上层感知数据库细节；登录锁定字段通过 UserAuthRow 暴露。
 */
@Repository
public class UserRepository {

    private final UserMapper userMapper;

    public UserRepository(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    public Optional<UserAuthRow> findForLogin(Long tenantId, String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(userMapper.findByUsername(tenantId, username));
    }

    public Optional<SysUser> findById(Long id) {
        return Optional.ofNullable(userMapper.findById(id)).map(UserAuthRow::toSysUser);
    }

    public Optional<SysUser> findByUsername(Long tenantId, String username) {
        return findForLogin(tenantId, username).map(UserAuthRow::toSysUser);
    }

    public List<SysUser> listByTenant(Long tenantId) {
        return userMapper.listByTenant(tenantId).stream().map(UserAuthRow::toSysUser).toList();
    }

    public void increaseFail(Long userId) {
        userMapper.increaseFail(userId);
    }

    public void lock(Long userId, java.time.LocalDateTime lockUntil) {
        userMapper.lock(userId, lockUntil);
    }

    public void markLoginSuccess(Long userId) {
        userMapper.markLoginSuccess(userId);
    }
}