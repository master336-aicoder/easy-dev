package com.lc.base.dept;

import com.lc.base.security.AdminGuard;
import com.lc.common.api.ErrorCode;
import com.lc.common.context.UserContext;
import com.lc.common.exception.BizException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 部门维护。删除为逻辑停用，存在子部门或在职用户时拒绝。 */
@Service
public class DeptService {

    private final DeptMapper deptMapper;
    private final AdminGuard adminGuard;

    public DeptService(DeptMapper deptMapper, AdminGuard adminGuard) {
        this.deptMapper = deptMapper;
        this.adminGuard = adminGuard;
    }

    public List<DeptNode> tree() {
        Long tenantId = UserContext.tenantId();
        List<DeptRow> rows = deptMapper.listByTenant(tenantId);

        Map<Long, DeptNode> index = new LinkedHashMap<>();
        for (DeptRow row : rows) {
            index.put(row.id(), new DeptNode(row.id(), row.name(), row.code(), row.parentId(),
                    row.leader(), row.sort(), new ArrayList<>()));
        }

        List<DeptNode> roots = new ArrayList<>();
        for (DeptRow row : rows) {
            DeptNode node = index.get(row.id());
            DeptNode parent = row.parentId() == null ? null : index.get(row.parentId());
            if (parent != null) {
                parent.children().add(node);
            } else {
                roots.add(node);
            }
        }
        return roots;
    }

    @Transactional
    public Long create(DeptCommand cmd) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        if (deptMapper.countByCode(tenantId, cmd.code(), null) > 0) {
            throw new BizException(ErrorCode.DATA_DUPLICATED, "部门编码已存在：" + cmd.code());
        }
        if (cmd.parentId() != null && deptMapper.findById(tenantId, cmd.parentId()) == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "上级部门不存在");
        }
        deptMapper.insert(tenantId, cmd.parentId(), cmd.code(), cmd.name(),
                cmd.leader(), cmd.sort() == null ? 0 : cmd.sort());
        return deptMapper.lastInsertId();
    }

    @Transactional
    public void update(Long id, DeptCommand cmd) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        DeptRow current = deptMapper.findById(tenantId, id);
        if (current == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "部门不存在");
        }
        if (id.equals(cmd.parentId())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "上级部门不能是自己");
        }
        if (deptMapper.countByCode(tenantId, cmd.code(), id) > 0) {
            throw new BizException(ErrorCode.DATA_DUPLICATED, "部门编码已存在：" + cmd.code());
        }
        deptMapper.update(tenantId, id, cmd.parentId(), cmd.code(), cmd.name(),
                cmd.leader(), cmd.sort() == null ? current.sort() : cmd.sort());
    }

    @Transactional
    public void delete(Long id) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        if (deptMapper.findById(tenantId, id) == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "部门不存在");
        }
        if (deptMapper.countChildren(tenantId, id) > 0) {
            throw new BizException(ErrorCode.BIZ_ERROR, "请先删除下级部门");
        }
        if (deptMapper.countUsers(tenantId, id) > 0) {
            throw new BizException(ErrorCode.BIZ_ERROR, "该部门下还有用户，不能删除");
        }
        deptMapper.disable(tenantId, id);
    }

    public record DeptCommand(String code, String name, Long parentId, String leader, Integer sort) {
    }

    public record DeptNode(Long id, String name, String code, Long parentId,
                           String leader, Integer sort, List<DeptNode> children) {
    }
}
