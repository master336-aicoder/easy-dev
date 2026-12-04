package com.lc.model.entity;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 实体发布记录。 */
@Mapper
public interface ReleaseMapper {

    @Select("SELECT COALESCE(MAX(version), 0) FROM lc_release WHERE tenant_id = #{tenantId} AND entity_id = #{entityId}")
    int maxVersion(@Param("tenantId") Long tenantId, @Param("entityId") Long entityId);

    @Select("SELECT id, version, table_name AS tableName, change_type AS changeType, ddl_text AS ddlText, created_at AS createdAt "
            + "FROM lc_release WHERE tenant_id = #{tenantId} AND entity_id = #{entityId} ORDER BY version DESC")
    List<ReleaseRow> listByEntity(@Param("tenantId") Long tenantId, @Param("entityId") Long entityId);

    /** 最近一次发布时的字段快照；没发过布返回 null。 */
    @Select("SELECT field_snapshot FROM lc_release WHERE tenant_id = #{tenantId} AND entity_id = #{entityId} "
            + "AND field_snapshot IS NOT NULL ORDER BY version DESC LIMIT 1")
    String latestSnapshot(@Param("tenantId") Long tenantId, @Param("entityId") Long entityId);

    @Insert("INSERT INTO lc_release (tenant_id, app_id, entity_id, version, table_name, change_type, ddl_text, "
            + "field_snapshot, created_by) "
            + "VALUES (#{tenantId}, #{appId}, #{entityId}, #{version}, #{tableName}, #{changeType}, #{ddlText}, "
            + "#{fieldSnapshot}, #{createdBy})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(ReleaseCommand cmd);
}