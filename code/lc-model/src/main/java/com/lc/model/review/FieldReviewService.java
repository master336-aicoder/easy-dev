package com.lc.model.review;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lc.common.api.ErrorCode;
import com.lc.common.context.UserContext;
import com.lc.common.exception.BizException;
import com.lc.model.entity.EntityMapper;
import com.lc.model.entity.EntityRow;
import com.lc.model.entity.FieldRow;
import com.lc.model.security.AdminGuard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/** 已发布字段的变更评审：改结构或删字段必须先申请，审批通过后保存才会放行。 */
@Service
public class FieldReviewService {

    public static final String MODIFY = "MODIFY";
    public static final String DROP = "DROP";
    private static final Set<String> CHANGE_TYPES = Set.of(MODIFY, DROP);
    private static final Set<String> STATUSES = Set.of("PENDING", "APPROVED", "REJECTED", "APPLIED");

    private final FieldReviewMapper reviewMapper;
    private final EntityMapper entityMapper;
    private final AdminGuard adminGuard;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public FieldReviewService(FieldReviewMapper reviewMapper, EntityMapper entityMapper, AdminGuard adminGuard) {
        this.reviewMapper = reviewMapper;
        this.entityMapper = entityMapper;
        this.adminGuard = adminGuard;
    }

    public List<FieldReviewRow> list(Long entityId, String status) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        requireEntity(tenantId, entityId);
        String st = status == null || status.isBlank() ? null : status.trim().toUpperCase();
        if (st != null && !STATUSES.contains(st)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "评审状态不支持：" + status);
        }
        return reviewMapper.list(tenantId, entityId, st);
    }

    @Transactional
    public Long submit(SubmitForm form) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        EntityRow entity = requireEntity(tenantId, form.entityId());
        String changeType = form.changeType() == null ? "" : form.changeType().trim().toUpperCase();
        if (!CHANGE_TYPES.contains(changeType)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "变更类型只支持 MODIFY 或 DROP");
        }
        String fieldCode = form.fieldCode() == null ? "" : form.fieldCode().trim();
        if (fieldCode.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "字段编码不能为空");
        }
        FieldRow current = entityMapper.listFields(entity.id()).stream()
                .filter(f -> fieldCode.equals(f.getCode())).findFirst().orElse(null);
        if (current == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "字段不存在：" + fieldCode);
        }
        if (changeType.equals(MODIFY) && form.after() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "修改字段结构必须提交变更后的结构");
        }
        if (reviewMapper.countPending(tenantId, entity.id(), fieldCode, changeType) > 0) {
            throw new BizException(ErrorCode.DATA_DUPLICATED, "该字段已有待审批的申请：" + fieldCode);
        }
        FieldReviewCommand cmd = new FieldReviewCommand();
        cmd.setTenantId(tenantId);
        cmd.setEntityId(entity.id());
        cmd.setEntityCode(entity.code());
        cmd.setFieldCode(fieldCode);
        cmd.setChangeType(changeType);
        cmd.setBeforeJson(fingerprint(current.getDataType(), current.getLength(), current.getScale(),
                current.getRequired(), current.getUniqueFlag(), current.getDefaultValue()));
        cmd.setAfterJson(changeType.equals(DROP) ? null : fingerprint(form.after()));
        cmd.setRemark(form.remark());
        cmd.setApplicantId(UserContext.require().userId());
        cmd.setApplicantName(UserContext.require().username());
        reviewMapper.insert(cmd);
        return cmd.getId();
    }

    @Transactional
    public void approve(Long id, String remark) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        FieldReviewRow row = reviewMapper.findById(tenantId, id);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "评审单不存在");
        }
        if (!"PENDING".equals(row.status())) {
            throw new BizException(ErrorCode.BIZ_ERROR, "只有待审批的申请可以审批");
        }
        FieldReviewCommand cmd = new FieldReviewCommand();
        cmd.setTenantId(tenantId);
        cmd.setId(id);
        cmd.setReviewerId(UserContext.require().userId());
        cmd.setReviewerName(UserContext.require().username());
        cmd.setRemark(remark);
        reviewMapper.approve(cmd);
    }

    @Transactional
    public void reject(Long id, String remark) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        FieldReviewRow row = reviewMapper.findById(tenantId, id);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "评审单不存在");
        }
        if (!"PENDING".equals(row.status())) {
            throw new BizException(ErrorCode.BIZ_ERROR, "只有待审批的申请可以驳回");
        }
        FieldReviewCommand cmd = new FieldReviewCommand();
        cmd.setTenantId(tenantId);
        cmd.setId(id);
        cmd.setReviewerId(UserContext.require().userId());
        cmd.setReviewerName(UserContext.require().username());
        cmd.setRemark(remark == null || remark.isBlank() ? null : remark.trim());
        reviewMapper.reject(cmd);
    }

    /** 保存实体时调用：找出与本次提交完全一致的已批准评审单，返回其 id。 */
    public Long matchApproved(Long tenantId, Long entityId, String fieldCode, String changeType, String afterJson) {
        List<FieldReviewRow> approved = reviewMapper.listApproved(tenantId, entityId, fieldCode, changeType);
        for (FieldReviewRow r : approved) {
            if (changeType.equals(DROP)) {
                return r.id();
            }
            if (afterJson != null && afterJson.equals(r.afterJson())) {
                return r.id();
            }
        }
        return null;
    }

    /** 已生效的变更单：用于把锁定基线推到最新结构。 */
    public List<FieldReviewRow> appliedList(Long tenantId, Long entityId) {
        return reviewMapper.listApplied(tenantId, entityId);
    }

    public void markApplied(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        Long tenantId = UserContext.tenantId();
        for (Long id : ids) {
            reviewMapper.markApplied(tenantId, id);
        }
    }

    /** 结构指纹：只取影响物理表的 6 个属性，字段顺序固定，用于前后比对。 */
    public static String fingerprint(String dataType, Integer length, Integer scale,
                                     Integer required, Integer uniqueFlag, String defaultValue) {
        ObjectNode n = new ObjectMapper().createObjectNode();
        n.put("dataType", dataType == null ? "" : dataType.trim().toUpperCase());
        n.put("length", length == null ? 0 : length);
        n.put("scale", scale == null ? 0 : scale);
        n.put("required", required == null ? 0 : required);
        n.put("uniqueFlag", uniqueFlag == null ? 0 : uniqueFlag);
        n.put("defaultValue", defaultValue == null ? "" : defaultValue.trim());
        return n.toString();
    }

    private String fingerprint(SubmitForm.FieldShape shape) {
        return fingerprint(shape.dataType(), shape.length(), shape.scale(),
                shape.required(), shape.uniqueFlag(), shape.defaultValue());
    }

    private EntityRow requireEntity(Long tenantId, Long entityId) {
        EntityRow row = entityId == null ? null : entityMapper.findById(tenantId, entityId);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "实体不存在");
        }
        return row;
    }

    /** 前端提交的表单。 */
    public record SubmitForm(Long entityId, String fieldCode, String changeType,
                             FieldShape after, String remark) {

        public record FieldShape(String dataType, Integer length, Integer scale,
                                 Integer required, Integer uniqueFlag, String defaultValue) {
        }
    }
}