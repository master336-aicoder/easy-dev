package com.lc.base.user;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/** 用户表访问。角色编码用子查询聚合，避免多行结果集拆分。 */
@Mapper
public interface UserMapper {

    @Select("""
            SELECT u.id, u.username, u.password_hash, u.display_name,
                   u.tenant_id, u.dept_id, d.name AS dept_name,
                   u.status, u.fail_count, u.lock_until,
                   (SELECT GROUP_CONCAT(r.code ORDER BY r.id)
                      FROM lc_user_role ur
                      JOIN lc_role r ON r.id = ur.role_id AND r.status = 1
                     WHERE ur.user_id = u.id) AS role_codes
              FROM lc_user u
              LEFT JOIN lc_dept d ON d.id = u.dept_id
             WHERE u.tenant_id = #{tenantId} AND u.username = #{username}
            """)
    UserAuthRow findByUsername(@Param("tenantId") Long tenantId, @Param("username") String username);

    @Select("""
            SELECT u.id, u.username, u.password_hash, u.display_name,
                   u.tenant_id, u.dept_id, d.name AS dept_name,
                   u.status, u.fail_count, u.lock_until,
                   (SELECT GROUP_CONCAT(r.code ORDER BY r.id)
                      FROM lc_user_role ur
                      JOIN lc_role r ON r.id = ur.role_id AND r.status = 1
                     WHERE ur.user_id = u.id) AS role_codes
              FROM lc_user u
              LEFT JOIN lc_dept d ON d.id = u.dept_id
             WHERE u.id = #{id}
            """)
    UserAuthRow findById(@Param("id") Long id);

    @Select("""
            SELECT u.id, u.username, u.password_hash, u.display_name,
                   u.tenant_id, u.dept_id, d.name AS dept_name,
                   u.status, u.fail_count, u.lock_until,
                   (SELECT GROUP_CONCAT(r.code ORDER BY r.id)
                      FROM lc_user_role ur
                      JOIN lc_role r ON r.id = ur.role_id AND r.status = 1
                     WHERE ur.user_id = u.id) AS role_codes
              FROM lc_user u
              LEFT JOIN lc_dept d ON d.id = u.dept_id
             WHERE u.tenant_id = #{tenantId}
             ORDER BY u.id
            """)
    List<UserAuthRow> listByTenant(@Param("tenantId") Long tenantId);

    @Update("UPDATE lc_user SET fail_count = fail_count + 1 WHERE id = #{id}")
    int increaseFail(@Param("id") Long id);

    @Update("UPDATE lc_user SET fail_count = 0, lock_until = #{lockUntil} WHERE id = #{id}")
    int lock(@Param("id") Long id, @Param("lockUntil") LocalDateTime lockUntil);

    @Update("UPDATE lc_user SET fail_count = 0, lock_until = NULL, last_login_at = NOW() WHERE id = #{id}")
    int markLoginSuccess(@Param("id") Long id);
}