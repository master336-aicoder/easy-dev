package com.lc.model.app;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 应用管理接口。 */
@RestController
@RequestMapping("/api/model/app")
public class AppController {

    private final AppService appService;

    public AppController(AppService appService) {
        this.appService = appService;
    }

    @GetMapping
    public R<List<AppRow>> list(@RequestParam(name = "keyword", required = false) String keyword) {
        return R.ok(appService.list(keyword));
    }

    @PostMapping
    public R<Long> create(@Valid @RequestBody AppRequest req) {
        return R.ok(appService.create(new AppService.AppForm(
                req.code().trim(), req.name(), req.icon(), req.remark(), req.sort())));
    }

    @PutMapping("/{id}")
    public R<Void> update(@PathVariable("id") Long id, @Valid @RequestBody AppRequest req) {
        appService.update(id, new AppService.AppForm(
                req.code().trim(), req.name(), req.icon(), req.remark(), req.sort()));
        return R.ok();
    }

    @PutMapping("/{id}/status")
    public R<Void> updateStatus(@PathVariable("id") Long id,
                                @RequestParam(name = "status") Integer status) {
        appService.updateStatus(id, status);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable("id") Long id) {
        appService.delete(id);
        return R.ok();
    }

    public record AppRequest(
            @NotBlank(message = "应用编码不能为空") @Size(max = 50) String code,
            @NotBlank(message = "应用名称不能为空") @Size(max = 100) String name,
            @Size(max = 64) String icon,
            @Size(max = 255) String remark,
            Integer sort) {
    }
}
