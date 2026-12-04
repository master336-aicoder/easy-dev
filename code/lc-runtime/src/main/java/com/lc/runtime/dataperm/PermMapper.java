package com.lc.runtime.dataperm;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface PermMapper {

    @Select("<script>"
            + "SELECT r.code AS role_code, p.read_fields, p.write_fields, p.row_scope"
            + " FROM lc_data_perm p JOIN lc_role r ON r.id = p.role_id"
            + " WHERE p.tenant_id = #{tenantId} AND p.entity_id = #{entityId} AND p.status = 1"
            + "<choose>"
            + "<when test='roles != null and roles.size() > 0'>"
            + " AND r.code IN <foreach collection='roles' item='code' open='(' separator=',' close=')'>#{code}</foreach>"
            + "</when>"
            + "<otherwise> AND 1 = 0 </otherwise>"
            + "</choose>"
            + "</script>")
    List<PermRow> listByRoles(@Param("tenantId") Long tenantId,
                              @Param("entityId") Long entityId,
                              @Param("roles") List<String> roles);
}
