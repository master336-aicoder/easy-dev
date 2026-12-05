package com.lc.model.page;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 运行时页面访问校验：页面必须以「page_{code}」挂到 lc_menu，且当前用户角色被授权。
 * 菜单授权链路与 lc-base 的菜单树一致：lc_menu -> lc_role_menu -> lc_user_role -> lc_role。
 */
@Mapper
public interface PageAccessMapper {

    @Select("SELECT id FROM lc_menu WHERE tenant_id = #{tenantId} AND code = #{code}"
            + " AND type = 'PAGE' AND status = 1 LIMIT 1")
    Long findPageMenuId(@Param("tenantId") Long tenantId, @Param("code") String code);

    @Select("SELECT COUNT(*) FROM lc_role_menu rm"
            + " JOIN lc_user_role ur ON ur.role_id = rm.role_id"
            + " JOIN lc_role r ON r.id = ur.role_id AND r.status = 1"
            + " WHERE ur.user_id = #{userId} AND rm.menu_id = #{menuId}")
    int countGranted(@Param("userId") Long userId, @Param("menuId") Long menuId);
}
