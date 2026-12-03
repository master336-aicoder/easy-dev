package com.lc.base.role;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface RoleMapper {

    @Select("""
            SELECT id, code, name, data_scope
              FROM lc_role
             WHERE tenant_id = #{tenantId} AND status = 1
             ORDER BY id
            """)
    List<RoleRow> listByTenant(@Param("tenantId") Long tenantId);
}