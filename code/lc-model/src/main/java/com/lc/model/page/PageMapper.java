package com.lc.model.page;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface PageMapper {

    String COLS = "id, app_id, entity_id, code, name, type, view_id, form_id, status, version, created_at, updated_at";

    @Select("<script>"
            + "SELECT " + COLS + " FROM lc_page"
            + " WHERE tenant_id = #{tenantId} AND deleted = 0"
            + "<if test='appId != null'> AND app_id = #{appId}</if>"
            + "<if test='entityId != null'> AND entity_id = #{entityId}</if>"
            + "<if test='type != null and type != \"\"'> AND type = #{type}</if>"
            + "<if test='keyword != null and keyword != \"\"'>"
            + " AND (code LIKE CONCAT('%', #{keyword}, '%') OR name LIKE CONCAT('%', #{keyword}, '%'))"
            + "</if>"
            + " ORDER BY id DESC"
            + "</script>")
    List<PageRow> list(@Param("tenantId") Long tenantId,
                       @Param("appId") Long appId,
                       @Param("entityId") Long entityId,
                       @Param("type") String type,
                       @Param("keyword") String keyword);

    @Select("SELECT " + COLS + " FROM lc_page WHERE tenant_id = #{tenantId} AND id = #{id} AND deleted = 0")
    PageRow findById(@Param("tenantId") Long tenantId, @Param("id") Long id);

    @Select("SELECT " + COLS + " FROM lc_page WHERE tenant_id = #{tenantId} AND code = #{code} AND deleted = 0")
    PageRow findByCode(@Param("tenantId") Long tenantId, @Param("code") String code);

    @Select("SELECT config_json FROM lc_page WHERE tenant_id = #{tenantId} AND id = #{id} AND deleted = 0")
    String findConfig(@Param("tenantId") Long tenantId, @Param("id") Long id);

    @Select("SELECT COUNT(*) FROM lc_page WHERE tenant_id = #{tenantId} AND app_id = #{appId}"
            + " AND code = #{code} AND deleted = 0")
    int countByCode(@Param("tenantId") Long tenantId, @Param("appId") Long appId, @Param("code") String code);

    @Select("SELECT COUNT(*) FROM lc_page WHERE tenant_id = #{tenantId} AND app_id = #{appId}"
            + " AND code = #{code} AND deleted = 0 AND id != #{id}")
    int countByCodeExclude(@Param("tenantId") Long tenantId, @Param("appId") Long appId,
                           @Param("code") String code, @Param("id") Long id);

    @Select("SELECT COUNT(*) FROM lc_page WHERE tenant_id = #{tenantId} AND view_id = #{viewId} AND deleted = 0")
    int countByView(@Param("tenantId") Long tenantId, @Param("viewId") Long viewId);

    @Select("SELECT COUNT(*) FROM lc_page WHERE tenant_id = #{tenantId} AND form_id = #{formId} AND deleted = 0")
    int countByForm(@Param("tenantId") Long tenantId, @Param("formId") Long formId);

    @Insert("INSERT INTO lc_page (tenant_id, app_id, entity_id, code, name, type, view_id, form_id,"
            + " config_json, remark, status, created_by, updated_by) VALUES (#{tenantId}, #{appId}, #{entityId},"
            + " #{code}, #{name}, #{type}, #{viewId}, #{formId}, #{configJson}, #{remark}, #{status},"
            + " #{createdBy}, #{updatedBy})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(PageCommand cmd);

    @Update("UPDATE lc_page SET name = #{name}, type = #{type}, view_id = #{viewId}, form_id = #{formId},"
            + " config_json = #{configJson}, remark = #{remark}, version = version + 1,"
            + " updated_by = #{updatedBy} WHERE tenant_id = #{tenantId} AND id = #{id} AND deleted = 0")
    int update(PageCommand cmd);

    @Update("UPDATE lc_page SET status = #{status}, updated_by = #{updatedBy}"
            + " WHERE tenant_id = #{tenantId} AND id = #{id} AND deleted = 0")
    int updateStatus(@Param("tenantId") Long tenantId, @Param("id") Long id,
                     @Param("status") Integer status, @Param("updatedBy") Long updatedBy);

    /** 逻辑删除同时改写编码，释放 uk_page_code 唯一索引。 */
    @Update("UPDATE lc_page SET deleted = 1, code = CONCAT(LEFT(code, 30), '#del', id),"
            + " updated_by = #{updatedBy} WHERE tenant_id = #{tenantId} AND id = #{id}")
    int logicDelete(@Param("tenantId") Long tenantId, @Param("id") Long id,
                    @Param("updatedBy") Long updatedBy);
}