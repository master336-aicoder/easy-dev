package com.lc.model.view;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface ViewMapper {

    String COLS = "id, app_id, entity_id, code, name, type, is_default, status, version, created_at, updated_at";

    @Select("<script>"
            + "SELECT " + COLS + " FROM lc_view"
            + " WHERE tenant_id = #{tenantId} AND entity_id = #{entityId} AND deleted = 0"
            + "<if test='keyword != null and keyword != \"\"'>"
            + " AND (code LIKE CONCAT('%', #{keyword}, '%') OR name LIKE CONCAT('%', #{keyword}, '%'))"
            + "</if>"
            + " ORDER BY is_default DESC, id DESC"
            + "</script>")
    List<ViewRow> list(@Param("tenantId") Long tenantId,
                       @Param("entityId") Long entityId,
                       @Param("keyword") String keyword);

    @Select("SELECT " + COLS + " FROM lc_view WHERE tenant_id = #{tenantId} AND id = #{id} AND deleted = 0")
    ViewRow findById(@Param("tenantId") Long tenantId, @Param("id") Long id);

    @Select("SELECT config_json FROM lc_view WHERE tenant_id = #{tenantId} AND id = #{id} AND deleted = 0")
    String findConfig(@Param("tenantId") Long tenantId, @Param("id") Long id);

    @Select("SELECT " + COLS + " FROM lc_view WHERE tenant_id = #{tenantId} AND entity_id = #{entityId}"
            + " AND is_default = 1 AND status = 1 AND deleted = 0 LIMIT 1")
    ViewRow findDefault(@Param("tenantId") Long tenantId, @Param("entityId") Long entityId);

    @Select("SELECT COUNT(*) FROM lc_view WHERE tenant_id = #{tenantId} AND entity_id = #{entityId}"
            + " AND code = #{code} AND deleted = 0")
    int countByCode(@Param("tenantId") Long tenantId,
                    @Param("entityId") Long entityId,
                    @Param("code") String code);

    @Select("SELECT COUNT(*) FROM lc_view WHERE tenant_id = #{tenantId} AND entity_id = #{entityId}"
            + " AND code = #{code} AND deleted = 0 AND id != #{id}")
    int countByCodeExclude(@Param("tenantId") Long tenantId,
                           @Param("entityId") Long entityId,
                           @Param("code") String code,
                           @Param("id") Long id);

    @Insert("INSERT INTO lc_view (tenant_id, app_id, entity_id, code, name, type, config_json, is_default,"
            + " status, created_by, updated_by) VALUES (#{tenantId}, #{appId}, #{entityId}, #{code}, #{name},"
            + " #{type}, #{configJson}, #{isDefault}, #{status}, #{createdBy}, #{updatedBy})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(ViewCommand cmd);

    @Update("UPDATE lc_view SET name = #{name}, type = #{type}, config_json = #{configJson},"
            + " is_default = #{isDefault}, updated_by = #{updatedBy}"
            + " WHERE tenant_id = #{tenantId} AND id = #{id} AND deleted = 0")
    int update(ViewCommand cmd);

    @Update("UPDATE lc_view SET is_default = 0, updated_by = #{updatedBy}"
            + " WHERE tenant_id = #{tenantId} AND entity_id = #{entityId} AND deleted = 0")
    int clearDefault(@Param("tenantId") Long tenantId, @Param("entityId") Long entityId,
                     @Param("updatedBy") Long updatedBy);

    @Update("UPDATE lc_view SET status = #{status}, updated_by = #{updatedBy}"
            + " WHERE tenant_id = #{tenantId} AND id = #{id} AND deleted = 0")
    int updateStatus(@Param("tenantId") Long tenantId, @Param("id") Long id,
                     @Param("status") Integer status, @Param("updatedBy") Long updatedBy);

    @Update("UPDATE lc_view SET deleted = 1, code = CONCAT(LEFT(code, 30), '#del', id),"
            + " updated_by = #{updatedBy} WHERE tenant_id = #{tenantId} AND id = #{id}")
    int logicDelete(@Param("tenantId") Long tenantId, @Param("id") Long id,
                    @Param("updatedBy") Long updatedBy);
}