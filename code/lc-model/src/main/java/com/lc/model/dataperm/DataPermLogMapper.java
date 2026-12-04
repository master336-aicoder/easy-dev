package com.lc.model.dataperm;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 数据权限变更审计。 */
@Mapper
public interface DataPermLogMapper {

    @Select("SELECT COALESCE(MAX(id), 7100000000000) + 1 FROM lc_data_perm_log")
    Long nextId();

    @Insert("INSERT INTO lc_data_perm_log (id, tenant_id, perm_id, entity_id, role_id, action,"
            + " row_scope, read_fields, write_fields, status, operator_id, operator_name)"
            + " VALUES (#{id}, #{tenantId}, #{permId}, #{entityId}, #{roleId}, #{action},"
            + " #{rowScope}, #{readFields}, #{writeFields}, #{status}, #{operatorId}, #{operatorName})")
    int insert(@Param("id") Long id, @Param("tenantId") Long tenantId, @Param("permId") Long permId,
               @Param("entityId") Long entityId, @Param("roleId") Long roleId,
               @Param("action") String action, @Param("rowScope") String rowScope,
               @Param("readFields") String readFields, @Param("writeFields") String writeFields,
               @Param("status") Integer status, @Param("operatorId") Long operatorId,
               @Param("operatorName") String operatorName);

    @Select("SELECT l.id, l.perm_id, l.entity_id, l.role_id, l.action, l.row_scope, l.read_fields,"
            + " l.write_fields, l.status, l.operator_id, l.operator_name,"
            + " DATE_FORMAT(l.created_at, '%Y-%m-%d %H:%i:%s') AS created_at"
            + " FROM lc_data_perm_log l WHERE l.tenant_id = #{tenantId} AND l.entity_id = #{entityId}"
            + " ORDER BY l.id DESC LIMIT 100")
    List<DataPermLogRow> listByEntity(@Param("tenantId") Long tenantId, @Param("entityId") Long entityId);
}
