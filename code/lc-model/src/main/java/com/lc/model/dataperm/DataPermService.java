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

    public static final Set<String> ROW_SCOPES = Set.of("ALL", "SELF");
    public static final int MAX_FIELDS = 200;

    private final DataPermMapper dataPermMapper;
    private final AdminGuard adminGuard;

    public DataPermService(DataPermMapper dataPermMapper, AdminGuard adminGuard) {
        this.dataPermMapper = dataPermMapper;
        this.adminGuard = adminGuard;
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
    }

    @Transactional
    public void delete(Long id) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        if (dataPermMapper.findById(tenantId, id) == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "权限配置不存在");
        }
        dataPermMapper.delete(tenantId, id);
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
            throw new BizException(ErrorCode.BAD_REQUEST, "行级范围只能是 ALL 或 SELF");
        }
        List<String> read = normalizeFields(form.readFields(), "可读字段");
        List<String> write = normalizeFields(form.writeFields(), "可写字段");
        List<String> entityFields = dataPermMapper.listFieldCodes(tenantId, entityId);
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
