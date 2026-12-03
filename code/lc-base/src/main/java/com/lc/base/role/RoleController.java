package com.lc.base.role;

import com.lc.common.api.R;
import com.lc.common.context.UserContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 角色查询。M1 只读，角色维护与权限分配随第二批页面提供。 */
@RestController
@RequestMapping("/api/base/role")
public class RoleController {

    private final RoleMapper roleMapper;

    public RoleController(RoleMapper roleMapper) {
        this.roleMapper = roleMapper;
    }

    @GetMapping("/options")
    public R<List<RoleRow>> options() {
        return R.ok(roleMapper.listByTenant(UserContext.tenantId()));
    }
}