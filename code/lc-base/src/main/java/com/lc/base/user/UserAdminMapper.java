package com.lc.base.user;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 用户管理写操作与列表查询。与登录用的 UserMapper 分开，避免鉴权路径被管理逻辑污染。
 * 注意：UserAdminRow 是 record，MyBatis 按结果集列顺序回填构造器，SELECT 的列顺序必须与 record 参数顺序一致。
 */
@Mapper
public interface UserAdminMapper {

    @Select("""
            <script>
            SELECT COUNT(1)
              FROM lc_user u
             WHERE u.tenant_id = #{tenantId}
             <if test="keyword != null and keyword != ''">
               AND (u.username LIKE CONCAT('%', #{keyword}, '%')
                    OR u.display_name LIKE CONCAT('%', #{keyword}, '%')
                    OR u.mobile LIKE CONCAT('%', #{keyword}, '%'))
             </if>
            </script>
            """)
    long count(@Param("tenantId") Long tenantId, @Param("keyword") String keyword);

    @Select("""
            <script>
            SELECT u.id, u.username, u.display_name, u.dept_id, d.name AS dept_name,
                   u.mobile, u.email, u.status,
                   (SELECT GROUP_CONCAT(r.code ORDER BY r.id)
                      FROM lc_user_role ur JOIN lc_role r ON r.id = ur.role_id
                     WHERE ur.user_id = u.id) AS role_codes,
                   (SELECT GROUP_CONCAT(r.name ORDER BY r.id)
                      FROM lc_user_role ur JOIN lc_role r ON r.id = ur.role_id
                     WHERE ur.user_id = u.id) AS role_names,
                   u.last_login_at, u.created_at
              FROM lc_user u
              LEFT JOIN lc_dept d ON d.id = u.dept_id
             WHERE u.tenant_id = #{tenantId}
             <if test="keyword != null and keyword != ''">
               AND (u.username LIKE CONCAT('%', #{keyword}, '%')
                    OR u.display_name LIKE CONCAT('%', #{keyword}, '%')
                    OR u.mobile LIKE CONCAT('%', #{keyword}, '%'))
             </if>
             ORDER BY u.id
             LIMIT #{offset}, #{size}
            </script>
            """)
    List<UserAdminRow> page(@Param("tenantId") Long tenantId,
                            @Param("keyword") String keyword,
                            @Param("offset") int offset,
                            @Param("size") int size);

    @Select("SELECT COUNT(1) FROM lc_user WHERE tenant_id = #{tenantId} AND username = #{username}")
    long countByUsername(@Param("tenantId") Long tenantId, @Param("username") String username);

    @Insert("""
            INSERT INTO lc_user (tenant_id, dept_id, username, password_hash, display_name,
                                 mobile, email, status)
            VALUES (#{tenantId}, #{deptId}, #{username}, #{passwordHash}, #{displayName},
                    #{mobile}, #{email}, 1)
            """)
    int insert(@Param("tenantId") Long tenantId,
               @Param("deptId") Long deptId,
               @Param("username") String username,
               @Param("passwordHash") String passwordHash,
               @Param("displayName") String displayName,
               @Param("mobile") String mobile,
               @Param("email") String email);

    @Select("SELECT id FROM lc_user WHERE tenant_id = #{tenantId} AND username = #{username}")
    Long findIdByUsername(@Param("tenantId") Long tenantId, @Param("username") String username);

    @Update("""
            UPDATE lc_user
               SET display_name = #{displayName}, dept_id = #{deptId},
                   mobile = #{mobile}, email = #{email}
             WHERE id = #{id} AND tenant_id = #{tenantId}
            """)
    int updateProfile(@Param("tenantId") Long tenantId,
                      @Param("id") Long id,
                      @Param("displayName") String displayName,
                      @Param("deptId") Long deptId,
                      @Param("mobile") String mobile,
                      @Param("email") String email);

    @Update("UPDATE lc_user SET status = #{status} WHERE id = #{id} AND tenant_id = #{tenantId}")
    int updateStatus(@Param("tenantId") Long tenantId,
                     @Param("id") Long id,
                     @Param("status") Integer status);

    @Update("""
            UPDATE lc_user
               SET password_hash = #{passwordHash}, fail_count = 0, lock_until = NULL
             WHERE id = #{id} AND tenant_id = #{tenantId}
            """)
    int updatePassword(@Param("tenantId") Long tenantId,
                       @Param("id") Long id,
                       @Param("passwordHash") String passwordHash);

    @Delete("DELETE FROM lc_user_role WHERE user_id = #{userId}")
    int clearRoles(@Param("userId") Long userId);

    @Insert("INSERT INTO lc_user_role (user_id, role_id) VALUES (#{userId}, #{roleId})")
    int insertRole(@Param("userId") Long userId, @Param("roleId") Long roleId);

    @Select("SELECT id FROM lc_user WHERE id = #{id} AND tenant_id = #{tenantId}")
    Long exists(@Param("tenantId") Long tenantId, @Param("id") Long id);
}