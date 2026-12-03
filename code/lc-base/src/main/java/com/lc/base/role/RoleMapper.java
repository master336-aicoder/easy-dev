package com.lc.base.role;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 角色访问。RoleRow / RoleListRow 均为 record，MyBatis 按结果集列顺序回填，
 * SELECT 列顺序必须与 record 参数顺序严格一致。
 */
@Mapper
public interface RoleMapper {

    @Select("""
            SELECT id, code, name, data_scope
              FROM lc_role
             WHERE tenant_id = #{tenantId} AND status = 1
             ORDER BY id
            """)
    List<RoleRow> listByTenant(@Param("tenantId") Long tenantId);

    @Select("""
            SELECT r.id, r.code, r.name, r.data_scope, r.remark,
                   (SELECT COUNT(1) FROM lc_user_role ur WHERE ur.role_id = r.id) AS member_count,
                   (SELECT COUNT(1) FROM lc_role_menu rm WHERE rm.role_id = r.id) AS menu_count,
                   r.created_at
              FROM lc_role r
             WHERE r.tenant_id = #{tenantId} AND r.status = 1
             ORDER BY r.id
            """)
    List<RoleListRow> listAdmin(@Param("tenantId") Long tenantId);

    @Select("""
            SELECT r.id, r.code, r.name, r.data_scope, r.remark,
                   (SELECT COUNT(1) FROM lc_user_role ur WHERE ur.role_id = r.id) AS member_count,
                   (SELECT COUNT(1) FROM lc_role_menu rm WHERE rm.role_id = r.id) AS menu_count,
                   r.created_at
              FROM lc_role r
             WHERE r.tenant_id = #{tenantId} AND r.id = #{id} AND r.status = 1
            """)
    RoleListRow findById(@Param("tenantId") Long tenantId, @Param("id") Long id);

    @Select("""
            SELECT COUNT(1) FROM lc_role
             WHERE tenant_id = #{tenantId} AND code = #{code} AND status = 1
               AND (#{excludeId} IS NULL OR id <> #{excludeId})
            """)
    long countByCode(@Param("tenantId") Long tenantId,
                     @Param("code") String code,
                     @Param("excludeId") Long excludeId);

    @Insert("""
            INSERT INTO lc_role (tenant_id, code, name, data_scope, remark, status)
            VALUES (#{tenantId}, #{code}, #{name}, #{dataScope}, #{remark}, 1)
            """)
    int insert(@Param("tenantId") Long tenantId,
               @Param("code") String code,
               @Param("name") String name,
               @Param("dataScope") Integer dataScope,
               @Param("remark") String remark);

    @Select("SELECT LAST_INSERT_ID()")
    long lastInsertId();

    @Update("""
            UPDATE lc_role
               SET code = #{code}, name = #{name}, data_scope = #{dataScope},
                   remark = #{remark}, updated_at = NOW()
             WHERE tenant_id = #{tenantId} AND id = #{id}
            """)
    int update(@Param("tenantId") Long tenantId,
               @Param("id") Long id,
               @Param("code") String code,
               @Param("name") String name,
               @Param("dataScope") Integer dataScope,
               @Param("remark") String remark);

    @Update("""
            UPDATE lc_role SET status = 0, updated_at = NOW()
             WHERE tenant_id = #{tenantId} AND id = #{id}
            """)
    int disable(@Param("tenantId") Long tenantId, @Param("id") Long id);

    @Select("SELECT COUNT(1) FROM lc_user_role WHERE role_id = #{roleId}")
    long countMembers(@Param("roleId") Long roleId);

    @Select("SELECT menu_id FROM lc_role_menu WHERE role_id = #{roleId} ORDER BY menu_id")
    List<Long> menuIds(@Param("roleId") Long roleId);

    @Delete("DELETE FROM lc_role_menu WHERE role_id = #{roleId}")
    int clearMenus(@Param("roleId") Long roleId);

    @Insert("""
            <script>
            INSERT INTO lc_role_menu (role_id, menu_id) VALUES
            <foreach collection="menuIds" item="menuId" separator=",">
              (#{roleId}, #{menuId})
            </foreach>
            </script>
            """)
    int insertMenus(@Param("roleId") Long roleId, @Param("menuIds") List<Long> menuIds);

    @Select("""
            SELECT u.id, u.username, u.display_name,
                   (SELECT d.name FROM lc_dept d WHERE d.id = u.dept_id) AS dept_name
              FROM lc_user u
              JOIN lc_user_role ur ON ur.user_id = u.id
             WHERE ur.role_id = #{roleId} AND u.status = 1
             ORDER BY u.id
            """)
    List<RoleMemberRow> listMembers(@Param("roleId") Long roleId);

    @Insert("""
            <script>
            INSERT IGNORE INTO lc_user_role (user_id, role_id) VALUES
            <foreach collection="userIds" item="userId" separator=",">
              (#{userId}, #{roleId})
            </foreach>
            </script>
            """)
    int insertMembers(@Param("roleId") Long roleId, @Param("userIds") List<Long> userIds);

    @Delete("DELETE FROM lc_user_role WHERE role_id = #{roleId} AND user_id = #{userId}")
    int deleteMember(@Param("roleId") Long roleId, @Param("userId") Long userId);
}
