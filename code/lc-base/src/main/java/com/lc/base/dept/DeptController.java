package com.lc.base.dept;

import com.lc.common.api.R;
import com.lc.common.context.UserContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 部门查询。M1 只读，维护能力随组织架构页面一起提供。 */
@RestController
@RequestMapping("/api/base/dept")
public class DeptController {

    private final DeptMapper deptMapper;

    public DeptController(DeptMapper deptMapper) {
        this.deptMapper = deptMapper;
    }

    @GetMapping("/tree")
    public R<List<DeptNode>> tree() {
        Long tenantId = UserContext.tenantId();
        List<DeptRow> rows = deptMapper.listByTenant(tenantId);

        Map<Long, DeptNode> index = new LinkedHashMap<>();
        for (DeptRow row : rows) {
            index.put(row.id(), new DeptNode(row.id(), row.name(), row.code(), row.parentId(), new ArrayList<>()));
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
        return R.ok(roots);
    }

    public record DeptNode(Long id, String name, String code, Long parentId, List<DeptNode> children) {
    }
}