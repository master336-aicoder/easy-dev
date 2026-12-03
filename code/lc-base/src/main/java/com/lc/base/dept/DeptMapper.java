package com.lc.base.dept;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 部门访问。DeptRow 是 record，MyBatis 按结果集列顺序回填构造器，
 * SELECT 的列顺序必须与 DeptRow 参数顺序一致：id, parentId, code, name, leader, sort。
 */
@Mapper
public interface DeptMapper {

    @Select("""
            SELECT id, parent_id, code, name, leader, sort
              FROM lc_dept
             WHERE tenant_id = #{tenantId} AND status = 1
             ORDER BY sort, id
            """)
    List<DeptRow> listByTenant(@Param("tenantId") Long tenantId);

    @Select("""
            SELECT id, parent_id, code, name, leader, sort
              FROM lc_dept
             WHERE tenant_id = #{tenantId} AND id = #{id} AND status = 1
            """)
    DeptRow findById(@Param("tenantId") Long tenantId, @Param("id") Long id);

    @Select("""
            SELECT COUNT(1) FROM lc_dept
             WHERE tenant_id = #{tenantId} AND parent_id = #{parentId} AND status = 1
            """)
    long countChildren(@Param("tenantId") Long tenantId, @Param("parentId") Long parentId);

    @Select("""
            SELECT COUNT(1) FROM lc_user
             WHERE tenant_id = #{tenantId} AND dept_id = #{deptId} AND status = 1
            """)
    long countUsers(@Param("tenantId") Long tenantId, @Param("deptId") Long deptId);

    @Select("""
            SELECT COUNT(1) FROM lc_dept
             WHERE tenant_id = #{tenantId} AND code = #{code} AND status = 1
               AND (#{excludeId} IS NULL OR id <> #{excludeId})
            """)
    long countByCode(@Param("tenantId") Long tenantId,
                     @Param("code") String code,
                     @Param("excludeId") Long excludeId);

    @Insert("""
            INSERT INTO lc_dept (tenant_id, parent_id, code, name, leader, sort, status)
            VALUES (#{tenantId}, #{parentId}, #{code}, #{name}, #{leader}, #{sort}, 1)
            """)
    int insert(@Param("tenantId") Long tenantId,
               @Param("parentId") Long parentId,
               @Param("code") String code,
               @Param("name") String name,
               @Param("leader") String leader,
               @Param("sort") Integer sort);

    @Select("SELECT LAST_INSERT_ID()")
    long lastInsertId();

    @Update("""
            UPDATE lc_dept
               SET parent_id = #{parentId}, code = #{code}, name = #{name},
                   leader = #{leader}, sort = #{sort}, updated_at = NOW()
             WHERE tenant_id = #{tenantId} AND id = #{id}
            """)
    int update(@Param("tenantId") Long tenantId,
               @Param("id") Long id,
               @Param("parentId") Long parentId,
               @Param("code") String code,
               @Param("name") String name,
               @Param("leader") String leader,
               @Param("sort") Integer sort);

    @Update("""
            UPDATE lc_dept
               SET parent_id = #{parentId}, sort = #{sort}, updated_at = NOW()
             WHERE tenant_id = #{tenantId} AND id = #{id}
            """)
    int move(@Param("tenantId") Long tenantId,
             @Param("id") Long id,
             @Param("parentId") Long parentId,
             @Param("sort") Integer sort);

    @Update("""
            UPDATE lc_dept SET sort = #{sort}, updated_at = NOW()
             WHERE tenant_id = #{tenantId} AND id = #{id}
            """)
    int updateSort(@Param("tenantId") Long tenantId,
                   @Param("id") Long id,
                   @Param("sort") Integer sort);

    @Update("""
            UPDATE lc_dept SET status = 0, updated_at = NOW()
             WHERE tenant_id = #{tenantId} AND id = #{id}
            """)
    int disable(@Param("tenantId") Long tenantId, @Param("id") Long id);
}
