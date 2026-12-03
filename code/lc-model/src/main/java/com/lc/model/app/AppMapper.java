package com.lc.model.app;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface AppMapper {

    String COLS = "id, code, name, icon, remark, sort, status, "
            + "(SELECT COUNT(*) FROM lc_module m WHERE m.app_id = a.id AND m.deleted = 0) AS module_count, "
            + "(SELECT COUNT(*) FROM lc_entity e WHERE e.app_id = a.id AND e.deleted = 0) AS entity_count, "
            + "created_at ";

    @Select("<script>"
            + "SELECT " + COLS + "FROM lc_app a "
            + "WHERE a.tenant_id = #{tenantId} AND a.deleted = 0 "
            + "<if test='keyword != null and keyword != \"\"'>"
            + "AND (a.code LIKE CONCAT('%', #{keyword}, '%') OR a.name LIKE CONCAT('%', #{keyword}, '%')) "
            + "</if>"
            + "ORDER BY a.sort, a.id"
            + "</script>")
    List<AppRow> list(@Param("tenantId") Long tenantId, @Param("keyword") String keyword);

    @Select("SELECT " + COLS + "FROM lc_app a WHERE a.tenant_id = #{tenantId} AND a.id = #{id} AND a.deleted = 0")
    AppRow findById(@Param("tenantId") Long tenantId, @Param("id") Long id);

    @Select("<script>"
            + "SELECT COUNT(*) FROM lc_app WHERE tenant_id = #{tenantId} AND code = #{code} AND deleted = 0 "
            + "<if test='excludeId != null'>AND id &lt;&gt; #{excludeId}</if>"
            + "</script>")
    int countByCode(@Param("tenantId") Long tenantId, @Param("code") String code,
                    @Param("excludeId") Long excludeId);

    @Insert("INSERT INTO lc_app(tenant_id, code, name, icon, remark, sort, status, created_by, updated_by) "
            + "VALUES(#{tenantId}, #{code}, #{name}, #{icon}, #{remark}, #{sort}, 1, #{userId}, #{userId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(AppCommand cmd);

    @Update("UPDATE lc_app SET code = #{code}, name = #{name}, icon = #{icon}, remark = #{remark}, "
            + "sort = #{sort}, updated_by = #{userId}, version = version + 1 "
            + "WHERE tenant_id = #{tenantId} AND id = #{id} AND deleted = 0")
    int update(AppCommand cmd);

    @Update("UPDATE lc_app SET status = #{status}, updated_by = #{userId} "
            + "WHERE tenant_id = #{tenantId} AND id = #{id} AND deleted = 0")
    int updateStatus(@Param("tenantId") Long tenantId, @Param("id") Long id,
                     @Param("status") Integer status, @Param("userId") Long userId);

    @Update("UPDATE lc_app SET deleted = 1, code = CONCAT(LEFT(code, 30), '#del', id), updated_by = #{userId} "
            + "WHERE tenant_id = #{tenantId} AND id = #{id}")
    int logicDelete(@Param("tenantId") Long tenantId, @Param("id") Long id, @Param("userId") Long userId);
}
