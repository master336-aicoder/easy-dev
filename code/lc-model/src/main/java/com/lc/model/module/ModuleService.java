package com.lc.model.module;

import com.lc.common.api.ErrorCode;
import com.lc.common.context.UserContext;
import com.lc.common.exception.BizException;
import com.lc.model.app.AppRow;
import com.lc.model.app.AppMapper;
import com.lc.model.security.AdminGuard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** 模块管理：应用下的分组树。 */
@Service
public class ModuleService {

    private static final Pattern CODE_PATTERN = Pattern.compile("^[a-z][a-z0-9_]{1,40}$");

    private final ModuleMapper moduleMapper;
    private final AppMapper appMapper;
    private final AdminGuard adminGuard;

    public ModuleService(ModuleMapper moduleMapper, AppMapper appMapper, AdminGuard adminGuard) {
        this.moduleMapper = moduleMapper;
        this.appMapper = appMapper;
        this.adminGuard = adminGuard;
    }

    public List<ModuleNode> tree(Long appId) {
        adminGuard.requireAdmin();
        requireApp(appId);
        List<ModuleRow> rows = moduleMapper.list(UserContext.tenantId(), appId);
        Map<Long, ModuleNode> index = new LinkedHashMap<>();
        for (ModuleRow row : rows) {
            index.put(row.id(), new ModuleNode(row));
        }
        List<ModuleNode> roots = new ArrayList<>();
        for (ModuleNode node : index.values()) {
            Long parentId = node.getParentId();
            ModuleNode parent = parentId == null || parentId == 0 ? null : index.get(parentId);
            if (parent == null) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }

    @Transactional
    public Long create(ModuleForm form) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        requireApp(form.appId());
        validateCode(form.code());
        Long parentId = normalizeParent(form.parentId());
        checkParent(tenantId, form.appId(), parentId, null);
        if (moduleMapper.countByCode(tenantId, form.appId(), form.code(), null) > 0) {
            throw new BizException(ErrorCode.DATA_DUPLICATED, "同一应用下模块编码已存在：" + form.code());
        }
        ModuleCommand cmd = new ModuleCommand();
        cmd.setTenantId(tenantId);
        cmd.setAppId(form.appId());
        cmd.setParentId(parentId);
        cmd.setCode(form.code());
        cmd.setName(form.name().trim());
        cmd.setIcon(form.icon());
        cmd.setSort(form.sort() == null ? 0 : form.sort());
        cmd.setUserId(UserContext.require().userId());
        moduleMapper.insert(cmd);
        return cmd.getId();
    }

    @Transactional
    public void update(Long id, ModuleForm form) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        ModuleRow current = moduleMapper.findById(tenantId, id);
        if (current == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "模块不存在");
        }
        validateCode(form.code());
        Long parentId = normalizeParent(form.parentId());
        if (id.equals(parentId)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "上级模块不能是自己");
        }
        checkParent(tenantId, current.appId(), parentId, id);
        if (isDescendant(tenantId, current.appId(), id, parentId)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "上级模块不能是自己的下级");
        }
        if (moduleMapper.countByCode(tenantId, current.appId(), form.code(), id) > 0) {
            throw new BizException(ErrorCode.DATA_DUPLICATED, "同一应用下模块编码已存在：" + form.code());
        }
        ModuleCommand cmd = new ModuleCommand();
        cmd.setTenantId(tenantId);
        cmd.setId(id);
        cmd.setParentId(parentId);
        cmd.setCode(form.code());
        cmd.setName(form.name().trim());
        cmd.setIcon(form.icon());
        cmd.setSort(form.sort() == null ? 0 : form.sort());
        cmd.setUserId(UserContext.require().userId());
        moduleMapper.update(cmd);
    }

    @Transactional
    public void updateStatus(Long id, Integer status) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        ModuleRow current = moduleMapper.findById(tenantId, id);
        if (current == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "模块不存在");
        }
        moduleMapper.updateStatus(tenantId, id, status != null && status == 1 ? 1 : 0,
                UserContext.require().userId());
    }

    @Transactional
    public void delete(Long id) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        ModuleRow current = moduleMapper.findById(tenantId, id);
        if (current == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "模块不存在");
        }
        if (moduleMapper.countChildren(tenantId, current.appId(), id) > 0) {
            throw new BizException(ErrorCode.BIZ_ERROR, "模块下还有子模块，请先删除子模块");
        }
        if (current.entityCount() != null && current.entityCount() > 0) {
            throw new BizException(ErrorCode.BIZ_ERROR, "模块下还有实体，请先删除实体");
        }
        moduleMapper.logicDelete(tenantId, id, UserContext.require().userId());
    }

    private AppRow requireApp(Long appId) {
        AppRow app = appId == null ? null : appMapper.findById(UserContext.tenantId(), appId);
        if (app == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "应用不存在");
        }
        return app;
    }

    private void checkParent(Long tenantId, Long appId, Long parentId, Long selfId) {
        if (parentId == null || parentId == 0) {
            return;
        }
        ModuleRow parent = moduleMapper.findById(tenantId, parentId);
        if (parent == null || !appId.equals(parent.appId())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "上级模块不存在或不属于当前应用");
        }
        if (selfId != null && selfId.equals(parentId)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "上级模块不能是自己");
        }
    }

    /** 判断 candidate 是否是 id 的子孙，避免把父节点挂到自己的后代下面形成环。 */
    private boolean isDescendant(Long tenantId, Long appId, Long id, Long candidate) {
        if (candidate == null || candidate == 0) {
            return false;
        }
        Map<Long, Long> parents = new LinkedHashMap<>();
        for (ModuleRow row : moduleMapper.list(tenantId, appId)) {
            parents.put(row.id(), row.parentId() == null ? 0L : row.parentId());
        }
        Long cursor = candidate;
        int guard = 0;
        while (cursor != null && cursor != 0 && guard++ < 64) {
            if (cursor.equals(id)) {
                return true;
            }
            cursor = parents.get(cursor);
        }
        return false;
    }

    private static Long normalizeParent(Long parentId) {
        return parentId == null || parentId == 0 ? 0L : parentId;
    }

    private void validateCode(String code) {
        if (code == null || !CODE_PATTERN.matcher(code).matches()) {
            throw new BizException(ErrorCode.BAD_REQUEST,
                    "模块编码只能以小写字母开头，包含小写字母、数字、下划线，长度 2~41");
        }
    }

    /** 前端提交的表单。 */
    public record ModuleForm(Long appId, Long parentId, String code, String name,
                             String icon, Integer sort) {
    }
}
