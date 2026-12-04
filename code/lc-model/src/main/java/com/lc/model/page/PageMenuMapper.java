package com.lc.model.page;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 页面挂菜单：在 lc_model 侧直接维护 lc_menu / lc_role_menu。
 * 只做「页面菜单」这一种写入，不去动系统管理菜单。
 */
@Mapper
public interface PageMenuMapper {

    String COLS = "id, parent_id, code, name, type, path, icon, sort, visible, status";

    @Select("SELECT " + COLS + " FROM lc_menu WHERE tenant_id = #{tenantId} AND code = #{code} LIMIT 1")
    PageMenuRow findByCode(@Param("tenantId") Long tenantId, @Param("code") String code);

    @Select("SELECT COALESCE(MAX(id), 0) + 1 FROM lc_menu")
    Long nextId();

    @Select("SELECT COUNT(*) FROM lc_menu WHERE tenant_id = #{tenantId} AND id = #{id}"
            + " AND type = 'DIR' AND status = 1")
    int countDir(@Param("tenantId") Long tenantId, @Param("id") Long id);

    @Insert("INSERT INTO lc_menu (id, tenant_id, parent_id, code, name, type, path, component, icon, perm,"
            + " sort, visible, status) VALUES (#{id}, #{tenantId}, #{parentId}, #{code}, #{name}, 'PAGE',"
            + " #{path}, NULL, #{icon}, NULL, #{sort}, #{visible}, 1)")
    int insert(PageMenuCommand cmd);

    @Update("UPDATE lc_menu SET parent_id = #{parentId}, name = #{name}, path = #{path}, icon = #{icon},"
            + " sort = #{sort} WHERE tenant_id = #{tenantId} AND id = #{id}")
    int update(PageMenuCommand cmd);

    @Update("UPDATE lc_menu SET visible = #{visible} WHERE tenant_id = #{tenantId} AND id = #{id}")
    int updateVisible(@Param("tenantId") Long tenantId, @Param("id") Long id,
                      @Param("visible") Integer visible);

    @Select("SELECT id FROM lc_role WHERE tenant_id = #{tenantId} AND code = 'ADMIN' AND status = 1 LIMIT 1")
    Long findAdminRoleId(@Param("tenantId") Long tenantId);

    /** lc_role 没有 deleted 列，只按 tenant + status 判断可用。 */
    @Select("SELECT COUNT(*) FROM lc_role WHERE tenant_id = #{tenantId} AND id = #{roleId} AND status = 1")
    int countRole(@Param("tenantId") Long tenantId, @Param("roleId") Long roleId);

    @Insert("INSERT IGNORE INTO lc_role_menu (role_id, menu_id) VALUES (#{roleId}, #{menuId})")
    int grantRole(@Param("roleId") Long roleId, @Param("menuId") Long menuId);

    @Delete("DELETE FROM lc_role_menu WHERE menu_id = #{menuId} AND role_id = #{roleId}")
    int revokeRole(@Param("roleId") Long roleId, @Param("menuId") Long menuId);

    @Select("SELECT role_id FROM lc_role_menu WHERE menu_id = #{menuId} ORDER BY role_id")
    List<Long> listRoleIdsByMenu(@Param("menuId") Long menuId);

    /** 沿 parent_id 逐级向上取祖先目录（含自身），用于给授权角色自动补上父目录。 */
    @Select("SELECT id FROM lc_menu WHERE tenant_id = #{tenantId} AND id = #{menuId} AND status = 1")
    Long findMenuId(@Param("tenantId") Long tenantId, @Param("menuId") Long menuId);

    @Select("SELECT parent_id FROM lc_menu WHERE tenant_id = #{tenantId} AND id = #{menuId} AND status = 1")
    Long findParentId(@Param("tenantId") Long tenantId, @Param("menuId") Long menuId);
}