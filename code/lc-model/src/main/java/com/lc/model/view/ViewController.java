package com.lc.model.view;

import com.lc.common.api.R;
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

@RestController
@RequestMapping("/api/model/view")
public class ViewController {

    private final ViewService viewService;

    public ViewController(ViewService viewService) {
        this.viewService = viewService;
    }

    @GetMapping
    public R<List<ViewRow>> list(@RequestParam Long entityId,
                                 @RequestParam(required = false) String keyword) {
        return R.ok(viewService.list(entityId, keyword));
    }

    @GetMapping("/default")
    public R<ViewService.ViewDetail> defaultView(@RequestParam Long entityId) {
        List<ViewRow> rows = viewService.list(entityId, null);
        for (ViewRow row : rows) {
            if (row.isDefault() != null && row.isDefault() == 1) {
                return R.ok(viewService.detail(row.id()));
            }
        }
        return R.ok(null);
    }

    @GetMapping("/{id}")
    public R<ViewService.ViewDetail> detail(@PathVariable Long id) {
        return R.ok(viewService.detail(id));
    }

    @GetMapping("/{id}/config")
    public R<String> config(@PathVariable Long id) {
        return R.ok(viewService.config(id));
    }

    @GetMapping("/{id}/default-config")
    public R<String> defaultConfig(@PathVariable Long id) {
        ViewService.ViewDetail detail = viewService.detail(id);
        return R.ok(viewService.buildDefaultConfig(detail.view().entityId()));
    }

    @PostMapping
    public R<Long> create(@RequestParam Long entityId, @RequestBody ViewService.ViewForm form) {
        return R.ok(viewService.create(entityId, form));
    }

    @PutMapping("/{id}")
    public R<Void> update(@PathVariable Long id, @RequestBody ViewService.ViewForm form) {
        viewService.update(id, form);
        return R.ok(null);
    }

    @PutMapping("/{id}/default")
    public R<Void> setDefault(@PathVariable Long id) {
        viewService.setDefault(id);
        return R.ok(null);
    }

    @PutMapping("/{id}/status")
    public R<Void> updateStatus(@PathVariable Long id, @RequestParam Integer status) {
        viewService.updateStatus(id, status);
        return R.ok(null);
    }

    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        viewService.delete(id);
        return R.ok(null);
    }
}