package com.lc.model.entity;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface EntityMapper {

    String COLS = "id, app_id, module_id, code, name, table_name, pk_strategy, remark, status, "
            + "(SELECT COUNT(*) FROM lc_field f WHERE f.entity_id = e.id) AS field_count, "
            + "created_at ";

    @Select("<script>"
            + "SELECT " + COLS + "FROM lc_entity e "
            + "WHERE e.tenant_id = #{tenantId} AND e.app_id = #{appId} AND e.deleted = 0 "
            + "<if test='moduleId != null and moduleId != 0'>AND e.module_id = #{moduleId} </if>"
            + "<if test='keyword != null and keyword != \"\"'>"
            + "AND (e.code LIKE CONCAT('%', #{keyword}, '%') OR e.name LIKE CONCAT('%', #{keyword}, '%') "
            + "OR e.table_name LIKE CONCAT('%', #{keyword}, '%')) "
            + "</if>"
            + "ORDER BY e.id"
            + "</script>")
    List<EntityRow> list(@Param("tenantId") Long tenantId, @Param("appId") Long appId,
                         @Param("moduleId") Long moduleId, @Param("keyword") String keyword);

    @Select("SELECT " + COLS + "FROM lc_entity e "
            + "WHERE e.tenant_id = #{tenantId} AND e.id = #{id} AND e.deleted = 0")
    EntityRow findById(@Param("tenantId") Long tenantId, @Param("id") Long id);

    @Select("<script>"
            + "SELECT COUNT(*) FROM lc_entity WHERE tenant_id = #{tenantId} AND app_id = #{appId} AND code = #{code} "
            + "AND deleted = 0 <if test='excludeId != null'>AND id &lt;&gt; #{excludeId}</if>"
            + "</script>")
    int countByCode(@Param("tenantId") Long tenantId, @Param("appId") Long appId,
                    @Param("code") String code, @Param("excludeId") Long excludeId);

    @Select("<script>"
            + "SELECT COUNT(*) FROM lc_entity WHERE tenant_id = #{tenantId} AND table_name = #{tableName} "
            + "AND deleted = 0 <if test='excludeId != null'>AND id &lt;&gt; #{excludeId}</if>"
            + "</script>")
    int countByTable(@Param("tenantId") Long tenantId, @Param("tableName") String tableName,
                     @Param("excludeId") Long excludeId);

    @Insert("INSERT INTO lc_entity(tenant_id, app_id, module_id, code, name, table_name, pk_strategy, remark, "
            + "status, created_by, updated_by) "
            + "VALUES(#{tenantId}, #{appId}, #{moduleId}, #{code}, #{name}, #{tableName}, #{pkStrategy}, #{remark}, "
            + "1, #{userId}, #{userId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(EntityCommand cmd);

    @Update("UPDATE lc_entity SET module_id = #{moduleId}, name = #{name}, pk_strategy = #{pkStrategy}, "
            + "remark = #{remark}, updated_by = #{userId}, version = version + 1 "
            + "WHERE tenant_id = #{tenantId} AND id = #{id} AND deleted = 0")
    int update(EntityCommand cmd);

    @Update("UPDATE lc_entity SET status = #{status}, updated_by = #{userId} "
            + "WHERE tenant_id = #{tenantId} AND id = #{id} AND deleted = 0")
    int updateStatus(@Param("tenantId") Long tenantId, @Param("id") Long id,
                     @Param("status") Integer status, @Param("userId") Long userId);

    @Update("UPDATE lc_entity SET deleted = 1, code = CONCAT(LEFT(code, 30), '#del', id), "
            + "table_name = CONCAT(LEFT(table_name, 40), '#del', id), updated_by = #{userId} "
            + "WHERE tenant_id = #{tenantId} AND id = #{id}")
    int logicDelete(@Param("tenantId") Long tenantId, @Param("id") Long id, @Param("userId") Long userId);

    // ---------------- 字段 ----------------

    @Select("SELECT id, entity_id, code, column_name, name, data_type, length, scale, required, unique_flag, "
            + "default_value, dict_code, ref_entity_id, sort FROM lc_field "
            + "WHERE entity_id = #{entityId} ORDER BY sort, id")
    List<FieldRow> listFields(@Param("entityId") Long entityId);

    @Delete("DELETE FROM lc_field WHERE entity_id = #{entityId}")
    int deleteFields(@Param("entityId") Long entityId);

    @Insert("<script>"
            + "INSERT INTO lc_field(tenant_id, entity_id, code, column_name, name, data_type, length, scale, "
            + "required, unique_flag, default_value, dict_code, ref_entity_id, sort) VALUES "
            + "<foreach collection='list' item='f' separator=','>"
            + "(#{f.tenantId}, #{f.entityId}, #{f.code}, #{f.columnName}, #{f.name}, #{f.dataType}, "
            + "#{f.length}, #{f.scale}, #{f.required}, #{f.uniqueFlag}, #{f.defaultValue}, "
            + "#{f.dictCode}, #{f.refEntityId}, #{f.sort})"
            + "</foreach>"
            + "</script>")
    int insertFields(@Param("list") List<FieldRow> fields);
}