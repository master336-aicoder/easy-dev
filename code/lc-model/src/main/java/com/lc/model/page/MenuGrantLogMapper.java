package com.lc.model.page;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 菜单授权审计：每次授权集合发生变化写一行；ADMIN 越权放行也写一行。
 * 只保留最近 100 条供设计器查看。
 */
@Mapper
public interface MenuGrantLogMapper {

    String COLS = "id, menu_id, page_id, page_code, page_name, action, before_role_ids, after_role_ids,"
            + " operator_id, operator_name, remark, created_at";

    @Insert("INSERT INTO lc_menu_grant_log (tenant_id, menu_id, page_id, page_code, page_name, action,"
            + " before_role_ids, after_role_ids, operator_id, operator_name, remark)"
            + " VALUES (#{tenantId}, #{menuId}, #{pageId}, #{pageCode}, #{pageName}, #{action},"
            + " #{beforeRoleIds}, #{afterRoleIds}, #{operatorId}, #{operatorName}, #{remark})")
    int insert(@Param("tenantId") Long tenantId,
               @Param("menuId") Long menuId,
               @Param("pageId") Long pageId,
               @Param("pageCode") String pageCode,
               @Param("pageName") String pageName,
               @Param("action") String action,
               @Param("beforeRoleIds") String beforeRoleIds,
               @Param("afterRoleIds") String afterRoleIds,
               @Param("operatorId") Long operatorId,
               @Param("operatorName") String operatorName,
               @Param("remark") String remark);

    @Select("SELECT " + COLS + " FROM lc_menu_grant_log WHERE tenant_id = #{tenantId}"
            + " AND page_id = #{pageId} ORDER BY id DESC LIMIT 100")
    List<MenuGrantLogRow> listByPage(@Param("tenantId") Long tenantId, @Param("pageId") Long pageId);

    @Select("SELECT " + COLS + " FROM lc_menu_grant_log WHERE tenant_id = #{tenantId}"
            + " AND action = 'ADMIN_BYPASS' ORDER BY id DESC LIMIT 100")
    List<MenuGrantLogRow> listBypass(@Param("tenantId") Long tenantId);
}
