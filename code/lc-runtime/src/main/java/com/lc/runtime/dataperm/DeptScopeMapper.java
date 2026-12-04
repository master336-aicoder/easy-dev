package com.lc.runtime.dataperm;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 部门树：给 DEPT_SUB 行范围算「本部门及其全部下级」。 */
@Mapper
public interface DeptScopeMapper {

    @Select("WITH RECURSIVE d AS ("
            + " SELECT id FROM lc_dept WHERE tenant_id = #{tenantId} AND id = #{rootId} AND status = 1"
            + " UNION ALL"
            + " SELECT c.id FROM lc_dept c JOIN d ON c.parent_id = d.id"
            + " WHERE c.tenant_id = #{tenantId} AND c.status = 1"
            + ") SELECT id FROM d")
    List<Long> subtree(@Param("tenantId") Long tenantId, @Param("rootId") Long rootId);
}
