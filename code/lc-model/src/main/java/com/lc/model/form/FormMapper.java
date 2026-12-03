package com.lc.model.form;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface FormMapper {

    String COLS = "id, app_id, entity_id, code, name, mode, status, version, created_at, updated_at";

    @Select("<script>"
            + "SELECT " + COLS + " FROM lc_form"
            + " WHERE tenant_id = #{tenantId} AND entity_id = #{entityId} AND deleted = 0"
            + "<if test='keyword != null and keyword != \"\"'>"
            + " AND (code LIKE CONCAT('%', #{keyword}, '%') OR name LIKE CONCAT('%', #{keyword}, '%'))"
            + "</if>"
            + " ORDER BY id DESC"
            + "</script>")
    List<FormRow> list(@Param("tenantId") Long tenantId,
                       @Param("entityId") Long entityId,
                       @Param("keyword") String keyword);

    @Select("SELECT " + COLS + " FROM lc_form WHERE tenant_id = #{tenantId} AND id = #{id} AND deleted = 0")
    FormRow findById(@Param("tenantId") Long tenantId, @Param("id") Long id);

    @Select("SELECT schema_json FROM lc_form WHERE tenant_id = #{tenantId} AND id = #{id} AND deleted = 0")
    String findSchema(@Param("tenantId") Long tenantId, @Param("id") Long id);

    @Select("SELECT COUNT(*) FROM lc_form WHERE tenant_id = #{tenantId} AND entity_id = #{entityId}"
            + " AND code = #{code} AND deleted = 0")
    int countByCode(@Param("tenantId") Long tenantId,
                    @Param("entityId") Long entityId,
                    @Param("code") String code);

    @Select("SELECT COUNT(*) FROM lc_form WHERE tenant_id = #{tenantId} AND entity_id = #{entityId}"
            + " AND code = #{code} AND deleted = 0 AND id != #{id}")
    int countByCodeExclude(@Param("tenantId") Long tenantId,
                           @Param("entityId") Long entityId,
                           @Param("code") String code,
                           @Param("id") Long id);

    @Insert("INSERT INTO lc_form (tenant_id, app_id, entity_id, code, name, mode, schema_json, status,"
            + " created_by, updated_by) VALUES (#{tenantId}, #{appId}, #{entityId}, #{code}, #{name}, #{mode},"
            + " #{schemaJson}, #{status}, #{createdBy}, #{updatedBy})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(FormCommand cmd);

    @Update("UPDATE lc_form SET name = #{name}, mode = #{mode}, schema_json = #{schemaJson},"
            + " updated_by = #{updatedBy} WHERE tenant_id = #{tenantId} AND id = #{id} AND deleted = 0")
    int update(FormCommand cmd);

    @Update("UPDATE lc_form SET status = #{status}, updated_by = #{updatedBy}"
            + " WHERE tenant_id = #{tenantId} AND id = #{id} AND deleted = 0")
    int updateStatus(@Param("tenantId") Long tenantId, @Param("id") Long id,
                     @Param("status") Integer status, @Param("updatedBy") Long updatedBy);

    @Update("UPDATE lc_form SET deleted = 1, code = CONCAT(LEFT(code, 30), '#del', id),"
            + " updated_by = #{updatedBy} WHERE tenant_id = #{tenantId} AND id = #{id}")
    int logicDelete(@Param("tenantId") Long tenantId, @Param("id") Long id,
                    @Param("updatedBy") Long updatedBy);

    @Delete("DELETE FROM lc_form WHERE tenant_id = #{tenantId} AND entity_id = #{entityId}")
    int deleteByEntity(@Param("tenantId") Long tenantId, @Param("entityId") Long entityId);
}
