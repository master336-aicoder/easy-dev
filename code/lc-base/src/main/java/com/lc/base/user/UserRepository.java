package com.lc.base.user;

import com.lc.base.security.PasswordHasher;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 用户存储。M0 使用内存实现，接口与 M1 的 lc_user 表访问保持一致，替换时只改本类。
 * 初始账号：admin / Admin@123，密码以散列形式保存，不存明文。
 */
@Repository
public class UserRepository {

    private final AtomicLong idGen = new AtomicLong(1000);
    private final List<SysUser> users;

    public UserRepository() {
        this.users = List.of(
                new SysUser(idGen.incrementAndGet(), "admin",
                        PasswordHasher.hash("Admin@123"), "系统管理员",
                        1L, 100L, "总部", List.of("ADMIN"), true),
                new SysUser(idGen.incrementAndGet(), "zhangsan",
                        PasswordHasher.hash("User@123"), "张三",
                        1L, 110L, "研发中心", List.of("USER"), true)
        );
    }

    public Optional<SysUser> findByUsername(String username) {
        if (username == null) {
            return Optional.empty();
        }
        return users.stream()
                .filter(u -> u.username().equalsIgnoreCase(username))
                .findFirst();
    }

    public Optional<SysUser> findById(Long id) {
        return users.stream().filter(u -> u.id().equals(id)).findFirst();
    }
}