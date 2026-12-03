package com.lc.base.user;

import com.lc.common.api.PageResult;
import com.lc.common.api.R;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 用户管理接口。权限校验在 UserAdminService 统一处理。 */
@RestController
@RequestMapping("/api/base/user")
public class UserAdminController {

    private final UserAdminService service;

    public UserAdminController(UserAdminService service) {
        this.service = service;
    }

    @GetMapping("/page")
    public R<PageResult<UserAdminRow>> page(
            @RequestParam(name = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(name = "pageSize", defaultValue = "10") int pageSize,
            @RequestParam(name = "keyword", required = false) String keyword) {
        return R.ok(service.page(pageNum, pageSize, keyword));
    }

    @PostMapping
    public R<Long> create(@Valid @RequestBody CreateRequest req) {
        return R.ok(service.create(new UserAdminService.CreateRequest(
                req.username().trim(), req.displayName().trim(), req.password(),
                req.deptId(), req.mobile(), req.email(), req.roleIds())));
    }

    @PutMapping("/{id}")
    public R<Void> update(@PathVariable("id") Long id, @Valid @RequestBody UpdateRequest req) {
        service.update(id, new UserAdminService.UpdateRequest(
                req.displayName().trim(), req.deptId(), req.mobile(), req.email(), req.roleIds()));
        return R.ok();
    }

    @PutMapping("/{id}/status")
    public R<Void> updateStatus(@PathVariable("id") Long id,
                                @RequestParam(name = "enabled") boolean enabled) {
        service.updateStatus(id, enabled);
        return R.ok();
    }

    @PutMapping("/{id}/password")
    public R<Void> resetPassword(@PathVariable("id") Long id,
                                 @Valid @RequestBody ResetPasswordRequest req) {
        service.resetPassword(id, req.password());
        return R.ok();
    }

    public record CreateRequest(
            @NotBlank(message = "账号不能为空") @Size(max = 50) String username,
            @NotBlank(message = "姓名不能为空") @Size(max = 50) String displayName,
            @NotBlank(message = "初始密码不能为空") @Size(min = 6, max = 64) String password,
            @NotNull(message = "请选择部门") Long deptId,
            String mobile,
            String email,
            List<Long> roleIds) {
    }

    public record UpdateRequest(
            @NotBlank(message = "姓名不能为空") @Size(max = 50) String displayName,
            @NotNull(message = "请选择部门") Long deptId,
            String mobile,
            String email,
            List<Long> roleIds) {
    }

    public record ResetPasswordRequest(
            @NotBlank(message = "新密码不能为空") @Size(min = 6, max = 64) String password) {
    }
}