package com.lc.model.review;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/** 字段变更评审单读写。 */
@Mapper
public interface FieldReviewMapper {

    String COLS = "id, entity_id, entity_code, field_code, change_type, before_json, after_json, remark, "
            + "status, applicant_id, applicant_name, reviewer_id, reviewer_name, reviewed_at, created_at ";

    @Select("<script>"
            + "SELECT " + COLS + "FROM lc_field_review WHERE tenant_id = #{tenantId} AND entity_id = #{entityId} "
            + "<if test='status != null and status != \"\"'>AND status = #{status} </if>"
            + "ORDER BY id DESC LIMIT 200"
            + "</script>")
    List<FieldReviewRow> list(@Param("tenantId") Long tenantId, @Param("entityId") Long entityId,
                              @Param("status") String status);

    @Select("SELECT " + COLS + "FROM lc_field_review WHERE tenant_id = #{tenantId} AND id = #{id}")
    FieldReviewRow findById(@Param("tenantId") Long tenantId, @Param("id") Long id);

    /** 已批准的评审单（同实体 + 同字段 + 同变更类型）。 */
    @Select("SELECT " + COLS + "FROM lc_field_review WHERE tenant_id = #{tenantId} AND entity_id = #{entityId} "
            + "AND field_code = #{fieldCode} AND change_type = #{changeType} AND status = 'APPROVED' "
            + "ORDER BY id DESC")
    List<FieldReviewRow> listApproved(@Param("tenantId") Long tenantId, @Param("entityId") Long entityId,
                                      @Param("fieldCode") String fieldCode, @Param("changeType") String changeType);

    @Select("SELECT " + COLS + "FROM lc_field_review WHERE tenant_id = #{tenantId} AND entity_id = #{entityId} "
            + "AND status = 'APPLIED' ORDER BY id")
    List<FieldReviewRow> listApplied(@Param("tenantId") Long tenantId, @Param("entityId") Long entityId);

    @Select("SELECT COUNT(*) FROM lc_field_review WHERE tenant_id = #{tenantId} AND entity_id = #{entityId} "
            + "AND field_code = #{fieldCode} AND change_type = #{changeType} AND status = 'PENDING'")
    int countPending(@Param("tenantId") Long tenantId, @Param("entityId") Long entityId,
                     @Param("fieldCode") String fieldCode, @Param("changeType") String changeType);

    @Insert("INSERT INTO lc_field_review (tenant_id, entity_id, entity_code, field_code, change_type, "
            + "before_json, after_json, remark, status, applicant_id, applicant_name) VALUES "
            + "(#{tenantId}, #{entityId}, #{entityCode}, #{fieldCode}, #{changeType}, #{beforeJson}, #{afterJson}, "
            + "#{remark}, 'PENDING', #{applicantId}, #{applicantName})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(FieldReviewCommand cmd);

    @Update("UPDATE lc_field_review SET status = 'APPROVED', reviewer_id = #{reviewerId}, "
            + "reviewer_name = #{reviewerName}, reviewed_at = NOW() "
            + "WHERE tenant_id = #{tenantId} AND id = #{id} AND status = 'PENDING'")
    int approve(FieldReviewCommand cmd);

    @Update("UPDATE lc_field_review SET status = 'REJECTED', reviewer_id = #{reviewerId}, "
            + "reviewer_name = #{reviewerName}, reviewed_at = NOW(), remark = #{remark} "
            + "WHERE tenant_id = #{tenantId} AND id = #{id} AND status = 'PENDING'")
    int reject(FieldReviewCommand cmd);

    @Update("UPDATE lc_field_review SET status = 'APPLIED' WHERE tenant_id = #{tenantId} AND id = #{id} "
            + "AND status = 'APPROVED'")
    int markApplied(@Param("tenantId") Long tenantId, @Param("id") Long id);
}