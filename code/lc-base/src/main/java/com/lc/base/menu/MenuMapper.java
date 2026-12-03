package com.lc.base.menu;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 菜单表访问：按用户已授权角色取可见菜单（目录与页面）。 */
@Mapper
public interface MenuMapper {

    @Select("""
            SELECT DISTINCT m.id, m.parent_id, m.code, m.name, m.type,
                            m.path, m.icon, m.sort
              FROM lc_menu m
              JOIN lc_role_menu rm ON rm.menu_id = m.id
              JOIN lc_user_role ur ON ur.role_id = rm.role_id
              JOIN lc_role r ON r.id = ur.role_id AND r.status = 1
             WHERE ur.user_id = #{userId}
               AND m.tenant_id = #{tenantId}
               AND m.status = 1
               AND m.visible = 1
               AND m.type IN ('DIR', 'PAGE')
             ORDER BY m.sort, m.id
            """)
    List<MenuRow> selectByUser(@Param("userId") Long userId, @Param("tenantId") Long tenantId);

    /** 全部菜单（含目录/页面/按钮），供角色授权勾选。 */
    @Select("""
            SELECT id, parent_id, code, name, type, path, icon, sort
              FROM lc_menu
             WHERE tenant_id = #{tenantId} AND status = 1
             ORDER BY sort, id
            """)
    List<MenuRow> selectAll(@Param("tenantId") Long tenantId);
}