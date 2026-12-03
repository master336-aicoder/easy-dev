package com.lc.base.dept;

import com.lc.common.api.R;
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

/** 组织架构：部门树查询与维护。 */
@RestController
@RequestMapping("/api/base/dept")
public class DeptController {

    private final DeptService deptService;

    public DeptController(DeptService deptService) {
        this.deptService = deptService;
    }

    @GetMapping("/tree")
    public R<List<DeptService.DeptNode>> tree() {
        return R.ok(deptService.tree());
    }

    @PostMapping
    public R<Long> create(@Valid @RequestBody DeptRequest req) {
        return R.ok(deptService.create(new DeptService.DeptCommand(
                req.code().trim(), req.name().trim(), req.parentId(), req.leader(), req.sort())));
    }

    @PutMapping("/{id}")
    public R<Void> update(@PathVariable("id") Long id, @Valid @RequestBody DeptRequest req) {
        deptService.update(id, new DeptService.DeptCommand(
                req.code().trim(), req.name().trim(), req.parentId(), req.leader(), req.sort()));
        return R.ok();
    }

    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable("id") Long id) {
        deptService.delete(id);
        return R.ok();
    }

    @PutMapping("/{id}/move")
    public R<Void> move(@PathVariable("id") Long id, @RequestBody MoveRequest req) {
        deptService.move(id, req.parentId(), req.sort());
        return R.ok();
    }

    public record MoveRequest(Long parentId, Integer sort) {
    }

    public record DeptRequest(
            @NotBlank(message = "部门编码不能为空") @Size(max = 50) String code,
            @NotBlank(message = "部门名称不能为空") @Size(max = 50) String name,
            Long parentId,
            @Size(max = 50) String leader,
            Integer sort) {
    }
}
