package com.lc.base.dict;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 字典访问。DictTypeRow / DictItemRow 为 record，SELECT 列顺序必须与 record 参数顺序一致。
 */
@Mapper
public interface DictMapper {

    @Select("""
            SELECT t.id, t.code, t.name, t.remark,
                   (SELECT COUNT(1) FROM lc_dict_item i
                     WHERE i.tenant_id = t.tenant_id AND i.type_code = t.code AND i.status = 1) AS item_count,
                   t.created_at
              FROM lc_dict_type t
             WHERE t.tenant_id = #{tenantId} AND t.status = 1
             ORDER BY t.code
            """)
    List<DictTypeRow> listTypes(@Param("tenantId") Long tenantId);

    @Select("""
            SELECT t.id, t.code, t.name, t.remark,
                   (SELECT COUNT(1) FROM lc_dict_item i
                     WHERE i.tenant_id = t.tenant_id AND i.type_code = t.code AND i.status = 1) AS item_count,
                   t.created_at
              FROM lc_dict_type t
             WHERE t.tenant_id = #{tenantId} AND t.id = #{id} AND t.status = 1
            """)
    DictTypeRow findType(@Param("tenantId") Long tenantId, @Param("id") Long id);

    @Select("""
            SELECT COUNT(1) FROM lc_dict_type
             WHERE tenant_id = #{tenantId} AND code = #{code} AND status = 1
               AND (#{excludeId} IS NULL OR id <> #{excludeId})
            """)
    long countTypeCode(@Param("tenantId") Long tenantId,
                       @Param("code") String code,
                       @Param("excludeId") Long excludeId);

    @Insert("""
            INSERT INTO lc_dict_type (tenant_id, code, name, remark, status)
            VALUES (#{tenantId}, #{code}, #{name}, #{remark}, 1)
            """)
    int insertType(@Param("tenantId") Long tenantId,
                   @Param("code") String code,
                   @Param("name") String name,
                   @Param("remark") String remark);

    @Select("SELECT LAST_INSERT_ID()")
    long lastInsertId();

    @Update("""
            UPDATE lc_dict_type
               SET name = #{name}, remark = #{remark}, updated_at = NOW()
             WHERE tenant_id = #{tenantId} AND id = #{id}
            """)
    int updateType(@Param("tenantId") Long tenantId,
                   @Param("id") Long id,
                   @Param("name") String name,
                   @Param("remark") String remark);

    @Update("""
            UPDATE lc_dict_type SET status = 0, updated_at = NOW()
             WHERE tenant_id = #{tenantId} AND id = #{id}
            """)
    int disableType(@Param("tenantId") Long tenantId, @Param("id") Long id);

    @Update("""
            UPDATE lc_dict_item SET status = 0, updated_at = NOW()
             WHERE tenant_id = #{tenantId} AND type_code = #{typeCode}
            """)
    int disableItemsByType(@Param("tenantId") Long tenantId, @Param("typeCode") String typeCode);

    @Select("""
            SELECT id, type_code, label, value, sort
              FROM lc_dict_item
             WHERE tenant_id = #{tenantId} AND type_code = #{typeCode} AND status = 1
             ORDER BY sort, id
            """)
    List<DictItemRow> listItems(@Param("tenantId") Long tenantId, @Param("typeCode") String typeCode);

    @Insert("""
            INSERT INTO lc_dict_item (tenant_id, type_code, label, value, sort, status)
            VALUES (#{tenantId}, #{typeCode}, #{label}, #{value}, #{sort}, 1)
            """)
    int insertItem(@Param("tenantId") Long tenantId,
                   @Param("typeCode") String typeCode,
                   @Param("label") String label,
                   @Param("value") String value,
                   @Param("sort") Integer sort);

    @Update("""
            UPDATE lc_dict_item
               SET label = #{label}, value = #{value}, sort = #{sort}, updated_at = NOW()
             WHERE tenant_id = #{tenantId} AND id = #{id}
            """)
    int updateItem(@Param("tenantId") Long tenantId,
                   @Param("id") Long id,
                   @Param("label") String label,
                   @Param("value") String value,
                   @Param("sort") Integer sort);

    @Delete("""
            DELETE FROM lc_dict_item
             WHERE tenant_id = #{tenantId} AND id = #{id}
            """)
    int deleteItem(@Param("tenantId") Long tenantId, @Param("id") Long id);
}
