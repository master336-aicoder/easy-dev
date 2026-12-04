package com.lc.model.dataperm;

import com.lc.common.api.ErrorCode;
import com.lc.common.context.UserContext;
import com.lc.common.exception.BizException;
import com.lc.model.security.AdminGuard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 运行时数据权限配置：一个角色对某个实体配备「可读字段 / 可写字段 / 行级范围」。
 * 多条规则按并集生效：可读可写取并集，行范围取最宽（有一条 ALL 就是 ALL）。
 */
@Service
public class DataPermService {

    /** 行级范围：ALL 全部；SELF 仅本人；DEPT 本部门；DEPT_SUB 本部门及下级部门。 */
    public static final Set<String> ROW_SCOPES = Set.of("ALL", "SELF", "DEPT", "DEPT_SUB");
    public static final int MAX_FIELDS = 200;

    private final DataPermMapper dataPermMapper;
    private final DataPermLogMapper dataPermLogMapper;
    private final AdminGuard adminGuard;

    public DataPermService(DataPermMapper dataPermMapper, DataPermLogMapper dataPermLogMapper,
                           AdminGuard adminGuard) {
        this.dataPermMapper = dataPermMapper;
        this.dataPermLogMapper = dataPermLogMapper;
        this.adminGuard = adminGuard;
    }

    /** 某个实体的权限变更审计（最近 100 条）。 */
    public List<DataPermLogRow> listLogs(Long entityId) {
        adminGuard.requireAdmin();
        if (entityId == null || entityId <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "实体不能为空");
        }
        return dataPermLogMapper.listByEntity(UserContext.tenantId(), entityId);
    }

    public List<DataPermRow> list(Long entityId) {
        adminGuard.requireAdmin();
        if (entityId == null || entityId <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "实体不能为空");
        }
        return dataPermMapper.list(UserContext.tenantId(), entityId);
    }

    @Transactional
    public Long create(SaveForm form) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        Long entityId = requireEntity(form);
        Long roleId = requireRole(form);
        if (dataPermMapper.countByRole(tenantId, entityId, roleId) > 0) {
            throw new BizException(ErrorCode.DATA_DUPLICATED, "该角色在这个实体上已有权限配置");
        }
        DataPermCommand cmd = toCommand(form, tenantId, entityId, roleId);
        cmd.setId(dataPermMapper.nextId());
        dataPermMapper.insert(cmd);
        audit("CREATE", cmd);
        return cmd.getId();
    }

    @Transactional
    public void update(Long id, SaveForm form) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        DataPermRow exist = dataPermMapper.findById(tenantId, id);
        if (exist == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "权限配置不存在");
        }
        Long entityId = exist.entityId();
        Long roleId = requireRole(form);
        if (dataPermMapper.countByRoleExclude(tenantId, entityId, roleId, id) > 0) {
            throw new BizException(ErrorCode.DATA_DUPLICATED, "该角色在这个实体上已有权限配置");
        }
        SaveForm merged = new SaveForm(entityId, roleId, form.readFields(), form.writeFields(),
                form.rowScope(), form.status());
        DataPermCommand cmd = toCommand(merged, tenantId, entityId, roleId);
        cmd.setId(id);
        dataPermMapper.update(cmd);
        audit("UPDATE", cmd);
    }

    @Transactional
    public void delete(Long id) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        DataPermRow exist = dataPermMapper.findById(tenantId, id);
        if (exist == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "权限配置不存在");
        }
        dataPermMapper.delete(tenantId, id);
        audit("DELETE", exist.id(), exist.entityId(), exist.roleId(), exist.rowScope(),
                exist.readFields(), exist.writeFields(), exist.status());
    }

    /** 写一条权限变更审计，失败不影响主流程（审计是辅助能力）。 */
    private void audit(String action, DataPermCommand cmd) {
        audit(action, cmd.getId(), cmd.getEntityId(), cmd.getRoleId(), cmd.getRowScope(),
                cmd.getReadFields(), cmd.getWriteFields(), cmd.getStatus());
    }

    private void audit(String action, Long permId, Long entityId, Long roleId, String rowScope,
                       String readFields, String writeFields, Integer status) {
        UserContext.LoginUser user = UserContext.require();
        dataPermLogMapper.insert(dataPermLogMapper.nextId(), user.tenantId(), permId, entityId, roleId,
                action, rowScope, readFields, writeFields, status, user.userId(), user.username());
    }

    private Long requireEntity(SaveForm form) {
        if (form.entityId() == null || form.entityId() <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "实体不能为空");
        }
        if (dataPermMapper.countEntity(UserContext.tenantId(), form.entityId()) == 0) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "实体不存在");
        }
        return form.entityId();
    }

    private Long requireRole(SaveForm form) {
        if (form.roleId() == null || form.roleId() <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "角色不能为空");
        }
        if (dataPermMapper.countRole(UserContext.tenantId(), form.roleId()) == 0) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "角色不存在");
        }
        return form.roleId();
    }

    private DataPermCommand toCommand(SaveForm form, Long tenantId, Long entityId, Long roleId) {
        String scope = form.rowScope() == null || form.rowScope().isBlank() ? "ALL" : form.rowScope().trim().toUpperCase();
        if (!ROW_SCOPES.contains(scope)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "行级范围只能是 ALL / SELF / DEPT / DEPT_SUB");
        }
        List<String> read = normalizeFields(form.readFields(), "可读字段");
        List<String> write = normalizeFields(form.writeFields(), "可写字段");
        List<String> entityFields = dataPermMapper.listFieldCodes(tenantId, entityId);
        if (("DEPT".equals(scope) || "DEPT_SUB".equals(scope))
                && entityFields.stream().noneMatch("dept_id"::equalsIgnoreCase)) {
            throw new BizException(ErrorCode.BAD_REQUEST,
                    "行级范围选了部门，但实体没有 dept_id 字段；请先在字段设计里新增 dept_id（BIGINT）并应用结构变更");
        }
        requireKnownFields(read, entityFields, "可读字段");
        requireKnownFields(write, entityFields, "可写字段");
        if (read != null && write != null) {
            List<String> missing = new ArrayList<>(write);
            missing.removeAll(read);
            if (!missing.isEmpty()) {
                throw new BizException(ErrorCode.BAD_REQUEST, "可写字段必须同时可读：" + String.join(",", missing));
            }
        }
        DataPermCommand cmd = new DataPermCommand();
        cmd.setTenantId(tenantId);
        cmd.setEntityId(entityId);
        cmd.setRoleId(roleId);
        cmd.setReadFields(read == null ? null : String.join(",", read));
        cmd.setWriteFields(write == null ? null : String.join(",", write));
        cmd.setRowScope(scope);
        Integer status = form.status() == null ? 1 : form.status();
        if (status != 0 && status != 1) {
            throw new BizException(ErrorCode.BAD_REQUEST, "状态只能是 0 或 1");
        }
        cmd.setStatus(status);
        return cmd;
    }

    /** 空集合视为「全部字段」（存 null）；同时去重并做编码格式校验。 */
    private List<String> normalizeFields(List<String> fields, String label) {
        if (fields == null || fields.isEmpty()) {
            return null;
        }
        List<String> out = new ArrayList<>();
        for (String raw : fields) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String code = raw.trim().toLowerCase();
            if (!code.matches("^[a-z][a-z0-9_]{0,63}$")) {
                throw new BizException(ErrorCode.BAD_REQUEST, label + "编码非法：" + code);
            }
            if (!out.contains(code)) {
                out.add(code);
            }
        }
        if (out.isEmpty()) {
            return null;
        }
        if (out.size() > MAX_FIELDS) {
            throw new BizException(ErrorCode.BAD_REQUEST, label + "最多 " + MAX_FIELDS + " 个");
        }
        return out;
    }

    /** 字段必须属于当前实体，避免配置一个根本不存在（或属于别的实体）的列。 */
    private void requireKnownFields(List<String> fields, List<String> entityFields, String label) {
        if (fields == null) {
            return;
        }
        for (String code : fields) {
            if (entityFields.stream().noneMatch(code::equalsIgnoreCase)) {
                throw new BizException(ErrorCode.BAD_REQUEST, label + "不存在于该实体：" + code);
            }
        }
    }

    /** 保存参数：字段权限用字段编码列表，null/空表示全部。 */
    public record SaveForm(Long entityId, Long roleId, List<String> readFields, List<String> writeFields,
                           String rowScope, Integer status) {
    }
}
