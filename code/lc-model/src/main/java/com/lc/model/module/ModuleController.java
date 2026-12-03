package com.lc.model.module;

import com.lc.common.api.R;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 模块管理接口。 */
@RestController
@RequestMapping("/api/model/module")
public class ModuleController {

    private final ModuleService moduleService;

    public ModuleController(ModuleService moduleService) {
        this.moduleService = moduleService;
    }

    @GetMapping
    public R<List<ModuleNode>> tree(@RequestParam(name = "appId") Long appId) {
        return R.ok(moduleService.tree(appId));
    }

    @PostMapping
    public R<Long> create(@Valid @RequestBody ModuleRequest req) {
        return R.ok(moduleService.create(new ModuleService.ModuleForm(
                req.appId(), req.parentId(), req.code().trim(), req.name(), req.icon(), req.sort())));
    }

    @PutMapping("/{id}")
    public R<Void> update(@PathVariable("id") Long id, @Valid @RequestBody ModuleRequest req) {
        moduleService.update(id, new ModuleService.ModuleForm(
                req.appId(), req.parentId(), req.code().trim(), req.name(), req.icon(), req.sort()));
        return R.ok();
    }

    @PutMapping("/{id}/status")
    public R<Void> updateStatus(@PathVariable("id") Long id,
                                @RequestParam(name = "status") Integer status) {
        moduleService.updateStatus(id, status);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable("id") Long id) {
        moduleService.delete(id);
        return R.ok();
    }

    public record ModuleRequest(
            @NotNull(message = "所属应用不能为空") Long appId,
            Long parentId,
            @NotBlank(message = "模块编码不能为空") @Size(max = 50) String code,
            @NotBlank(message = "模块名称不能为空") @Size(max = 100) String name,
            @Size(max = 64) String icon,
            Integer sort) {
    }
}
