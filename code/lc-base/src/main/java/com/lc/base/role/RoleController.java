package com.lc.base.role;

import com.lc.common.api.R;
import com.lc.common.context.UserContext;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 角色管理：列表、增删改、菜单授权。 */
@RestController
@RequestMapping("/api/base/role")
public class RoleController {

    private final RoleMapper roleMapper;
    private final RoleService roleService;

    public RoleController(RoleMapper roleMapper, RoleService roleService) {
        this.roleMapper = roleMapper;
        this.roleService = roleService;
    }

    /** 下拉选项，登录即可访问。 */
    @GetMapping("/options")
    public R<List<RoleRow>> options() {
        return R.ok(roleMapper.listByTenant(UserContext.tenantId()));
    }

    @GetMapping
    public R<List<RoleListRow>> list() {
        return R.ok(roleService.list());
    }

    @PostMapping
    public R<Long> create(@Valid @RequestBody RoleRequest req) {
        return R.ok(roleService.create(new RoleService.RoleCommand(
                req.code().trim(), req.name().trim(), req.dataScope(), req.remark())));
    }

    @PutMapping("/{id}")
    public R<Void> update(@PathVariable("id") Long id, @Valid @RequestBody RoleRequest req) {
        roleService.update(id, new RoleService.RoleCommand(
                req.code().trim(), req.name().trim(), req.dataScope(), req.remark()));
        return R.ok();
    }

    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable("id") Long id) {
        roleService.delete(id);
        return R.ok();
    }

    @GetMapping("/{id}/menus")
    public R<List<Long>> menuIds(@PathVariable("id") Long id) {
        return R.ok(roleService.menuIds(id));
    }

    @PutMapping("/{id}/menus")
    public R<Void> assignMenus(@PathVariable("id") Long id,
                               @RequestBody List<Long> menuIds) {
        roleService.assignMenus(id, menuIds);
        return R.ok();
    }

    @GetMapping("/{id}/members")
    public R<List<RoleMemberRow>> members(@PathVariable("id") Long id) {
        return R.ok(roleService.members(id));
    }

    @PostMapping("/{id}/members")
    public R<Integer> addMembers(@PathVariable("id") Long id,
                                 @RequestBody List<Long> userIds) {
        return R.ok(roleService.addMembers(id, userIds));
    }

    @DeleteMapping("/{id}/members/{userId}")
    public R<Void> removeMember(@PathVariable("id") Long id,
                                @PathVariable("userId") Long userId) {
        roleService.removeMember(id, userId);
        return R.ok();
    }

    public record RoleRequest(
            @NotBlank(message = "角色编码不能为空") @Size(max = 64) String code,
            @NotBlank(message = "角色名称不能为空") @Size(max = 128) String name,
            Integer dataScope,
            @Size(max = 255) String remark) {
    }
}
