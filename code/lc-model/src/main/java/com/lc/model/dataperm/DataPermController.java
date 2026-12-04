package com.lc.model.dataperm;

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

/** 运行时数据权限配置（仅管理员）。 */
@RestController
@RequestMapping("/api/model/data-perm")
public class DataPermController {

    private final DataPermService dataPermService;

    public DataPermController(DataPermService dataPermService) {
        this.dataPermService = dataPermService;
    }

    @GetMapping
    public R<List<DataPermRow>> list(@RequestParam("entityId") Long entityId) {
        return R.ok(dataPermService.list(entityId));
    }

    /** 权限变更审计（最近 100 条）。 */
    @GetMapping("/logs")
    public R<List<DataPermLogRow>> logs(@RequestParam("entityId") Long entityId) {
        return R.ok(dataPermService.listLogs(entityId));
    }

    @PostMapping
    public R<Long> create(@RequestBody DataPermService.SaveForm form) {
        return R.ok(dataPermService.create(form));
    }

    @PutMapping("/{id}")
    public R<Void> update(@PathVariable("id") Long id, @RequestBody DataPermService.SaveForm form) {
        dataPermService.update(id, form);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable("id") Long id) {
        dataPermService.delete(id);
        return R.ok();
    }
}
