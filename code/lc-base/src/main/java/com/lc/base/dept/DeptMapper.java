package com.lc.base.dept;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface DeptMapper {

    @Select("""
            SELECT id, parent_id, code, name, leader, sort
              FROM lc_dept
             WHERE tenant_id = #{tenantId} AND status = 1
             ORDER BY sort, id
            """)
    List<DeptRow> listByTenant(@Param("tenantId") Long tenantId);
}