package com.lc.runtime.meta;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 运行时读取实体与字段元数据（只读，不修改）。 */
@Mapper
public interface MetaMapper {

    @Select("SELECT id, app_id, module_id, code, name, table_name, pk_strategy, status"
            + " FROM lc_entity WHERE tenant_id = #{tenantId} AND id = #{id} AND deleted = 0")
    EntityMeta findEntityById(@Param("tenantId") Long tenantId, @Param("id") Long id);

    @Select("SELECT id, app_id, module_id, code, name, table_name, pk_strategy, status"
            + " FROM lc_entity WHERE tenant_id = #{tenantId} AND code = #{code} AND deleted = 0")
    EntityMeta findEntityByCode(@Param("tenantId") Long tenantId, @Param("code") String code);

    @Select("SELECT id, entity_id, code, column_name, name, data_type, length, scale,"
            + " required, unique_flag, default_value, dict_code, ref_entity_id, sort"
            + " FROM lc_field WHERE tenant_id = #{tenantId} AND entity_id = #{entityId} ORDER BY sort, id")
    List<FieldMeta> listFields(@Param("tenantId") Long tenantId, @Param("entityId") Long entityId);
}