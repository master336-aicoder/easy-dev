package com.lc.model.dataperm;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface DataPermMapper {

    String COLS = "p.id, p.entity_id, p.role_id, r.code AS role_code, r.name AS role_name,"
            + " p.read_fields, p.write_fields, p.row_scope, p.status, p.created_at, p.updated_at";

    @Select("SELECT " + COLS + " FROM lc_data_perm p LEFT JOIN lc_role r ON r.id = p.role_id"
            + " WHERE p.tenant_id = #{tenantId} AND p.entity_id = #{entityId} ORDER BY p.id")
    List<DataPermRow> list(@Param("tenantId") Long tenantId, @Param("entityId") Long entityId);

    @Select("SELECT " + COLS + " FROM lc_data_perm p LEFT JOIN lc_role r ON r.id = p.role_id"
            + " WHERE p.tenant_id = #{tenantId} AND p.id = #{id}")
    DataPermRow findById(@Param("tenantId") Long tenantId, @Param("id") Long id);

    @Select("SELECT COUNT(*) FROM lc_data_perm WHERE tenant_id = #{tenantId}"
            + " AND entity_id = #{entityId} AND role_id = #{roleId}")
    int countByRole(@Param("tenantId") Long tenantId, @Param("entityId") Long entityId,
                    @Param("roleId") Long roleId);

    @Select("SELECT COUNT(*) FROM lc_data_perm WHERE tenant_id = #{tenantId}"
            + " AND entity_id = #{entityId} AND role_id = #{roleId} AND id != #{id}")
    int countByRoleExclude(@Param("tenantId") Long tenantId, @Param("entityId") Long entityId,
                           @Param("roleId") Long roleId, @Param("id") Long id);

    /** 主键走自增基址 +1，保证小于 2^53（JSON 到前端不丢精度）。 */
    @Select("SELECT COALESCE(MAX(id), 7000000000000) + 1 FROM lc_data_perm")
    Long nextId();

    @Select("SELECT COUNT(*) FROM lc_entity WHERE tenant_id = #{tenantId} AND id = #{entityId} AND deleted = 0")
    int countEntity(@Param("tenantId") Long tenantId, @Param("entityId") Long entityId);

    @Select("SELECT COUNT(*) FROM lc_role WHERE tenant_id = #{tenantId} AND id = #{roleId}")
    int countRole(@Param("tenantId") Long tenantId, @Param("roleId") Long roleId);

    @Select("SELECT code FROM lc_field WHERE tenant_id = #{tenantId} AND entity_id = #{entityId}")
    List<String> listFieldCodes(@Param("tenantId") Long tenantId, @Param("entityId") Long entityId);

    @Insert("INSERT INTO lc_data_perm (id, tenant_id, entity_id, role_id, read_fields, write_fields,"
            + " row_scope, status) VALUES (#{id}, #{tenantId}, #{entityId}, #{roleId}, #{readFields},"
            + " #{writeFields}, #{rowScope}, #{status})")
    int insert(DataPermCommand cmd);

    @Update("UPDATE lc_data_perm SET role_id = #{roleId}, read_fields = #{readFields},"
            + " write_fields = #{writeFields}, row_scope = #{rowScope}, status = #{status}"
            + " WHERE tenant_id = #{tenantId} AND id = #{id}")
    int update(DataPermCommand cmd);

    @Delete("DELETE FROM lc_data_perm WHERE tenant_id = #{tenantId} AND id = #{id}")
    int delete(@Param("tenantId") Long tenantId, @Param("id") Long id);
}
