package com.lc.model.module;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface ModuleMapper {

    String COLS = "id, app_id, parent_id, code, name, icon, sort, status, "
            + "(SELECT COUNT(*) FROM lc_entity e WHERE e.module_id = m.id AND e.deleted = 0) AS entity_count, "
            + "created_at ";

    @Select("SELECT " + COLS + "FROM lc_module m "
            + "WHERE m.tenant_id = #{tenantId} AND m.app_id = #{appId} AND m.deleted = 0 "
            + "ORDER BY m.sort, m.id")
    List<ModuleRow> list(@Param("tenantId") Long tenantId, @Param("appId") Long appId);

    @Select("SELECT " + COLS + "FROM lc_module m "
            + "WHERE m.tenant_id = #{tenantId} AND m.id = #{id} AND m.deleted = 0")
    ModuleRow findById(@Param("tenantId") Long tenantId, @Param("id") Long id);

    @Select("<script>"
            + "SELECT COUNT(*) FROM lc_module WHERE tenant_id = #{tenantId} AND app_id = #{appId} AND code = #{code} "
            + "<if test='excludeId != null'>AND id &lt;&gt; #{excludeId}</if>"
            + "</script>")
    int countByCode(@Param("tenantId") Long tenantId, @Param("appId") Long appId,
                    @Param("code") String code, @Param("excludeId") Long excludeId);

    @Select("SELECT COUNT(*) FROM lc_module WHERE tenant_id = #{tenantId} "
            + "AND app_id = #{appId} AND parent_id = #{parentId} AND deleted = 0")
    int countChildren(@Param("tenantId") Long tenantId, @Param("appId") Long appId,
                      @Param("parentId") Long parentId);

    @Insert("INSERT INTO lc_module(tenant_id, app_id, parent_id, code, name, icon, sort, status, created_by, updated_by) "
            + "VALUES(#{tenantId}, #{appId}, #{parentId}, #{code}, #{name}, #{icon}, #{sort}, 1, #{userId}, #{userId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(ModuleCommand cmd);

    @Update("UPDATE lc_module SET parent_id = #{parentId}, code = #{code}, name = #{name}, icon = #{icon}, "
            + "sort = #{sort}, updated_by = #{userId} "
            + "WHERE tenant_id = #{tenantId} AND id = #{id} AND deleted = 0")
    int update(ModuleCommand cmd);

    @Update("UPDATE lc_module SET status = #{status}, updated_by = #{userId} "
            + "WHERE tenant_id = #{tenantId} AND id = #{id} AND deleted = 0")
    int updateStatus(@Param("tenantId") Long tenantId, @Param("id") Long id,
                     @Param("status") Integer status, @Param("userId") Long userId);

    @Update("UPDATE lc_module SET deleted = 1, code = CONCAT(LEFT(code, 30), '#del', id), updated_by = #{userId} "
            + "WHERE tenant_id = #{tenantId} AND id = #{id}")
    int logicDelete(@Param("tenantId") Long tenantId, @Param("id") Long id, @Param("userId") Long userId);
}
