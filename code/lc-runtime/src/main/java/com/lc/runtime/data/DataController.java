package com.lc.runtime.data;

import com.lc.common.api.PageResult;
import com.lc.common.api.R;
import com.lc.runtime.dataperm.PermService;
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
import java.util.Map;

/** 运行时动态数据接口：路径按实体 id，业务列由元数据决定。 */
@RestController
@RequestMapping("/api/runtime/data")
public class DataController {

    private final DataService dataService;
    private final PermService permService;

    public DataController(DataService dataService, PermService permService) {
        this.dataService = dataService;
        this.permService = permService;
    }

    /** 当前用户对该实体的有效数据权限（前端据此隐藏不可读列、禁用不可写字段）。 */
    @GetMapping("/{entityId}/perm")
    public R<PermService.PermView> perm(@PathVariable("entityId") Long entityId) {
        return R.ok(permService.describe(entityId));
    }

    @GetMapping("/{entityId}")
    public R<PageResult<Map<String, Object>>> page(@PathVariable("entityId") Long entityId,
                                                   @RequestParam(value = "page", defaultValue = "1") int page,
                                                   @RequestParam(value = "size", defaultValue = "20") int size,
                                                   @RequestParam(value = "keyword", required = false) String keyword,
                                                   @RequestParam(value = "sortField", required = false) String sortField,
                                                   @RequestParam(value = "sortOrder", required = false) String sortOrder,
                                                   @RequestParam(value = "viewId", required = false) Long viewId) {
        return R.ok(dataService.page(entityId, page, size, keyword, sortField, sortOrder, viewId));
    }

    @GetMapping("/{entityId}/{id}")
    public R<Map<String, Object>> detail(@PathVariable("entityId") Long entityId,
                                         @PathVariable("id") Long id) {
        return R.ok(dataService.detail(entityId, id));
    }

    @PostMapping("/{entityId}")
    public R<Long> create(@PathVariable("entityId") Long entityId,
                          @RequestBody Map<String, Object> body) {
        return R.ok(dataService.create(entityId, body));
    }

    @PutMapping("/{entityId}/{id}")
    public R<Void> update(@PathVariable("entityId") Long entityId,
                          @PathVariable("id") Long id,
                          @RequestBody Map<String, Object> body) {
        dataService.update(entityId, id, body);
        return R.ok();
    }

    @DeleteMapping("/{entityId}/{id}")
    public R<Void> delete(@PathVariable("entityId") Long entityId,
                          @PathVariable("id") Long id) {
        dataService.delete(entityId, id);
        return R.ok();
    }

    // ---- 子表（主从明细）：路径里总是带主实体与主行 id，外键只从查询参数给 ----

    @GetMapping("/{entityId}/{id}/sub/{childEntityId}")
    public R<List<Map<String, Object>>> subList(@PathVariable("entityId") Long entityId,
                                                @PathVariable("id") Long id,
                                                @PathVariable("childEntityId") Long childEntityId,
                                                @RequestParam("foreignKey") String foreignKey) {
        return R.ok(dataService.subList(entityId, id, childEntityId, foreignKey));
    }

    @PostMapping("/{entityId}/{id}/sub/{childEntityId}")
    public R<Long> subCreate(@PathVariable("entityId") Long entityId,
                             @PathVariable("id") Long id,
                             @PathVariable("childEntityId") Long childEntityId,
                             @RequestParam("foreignKey") String foreignKey,
                             @RequestBody Map<String, Object> body) {
        return R.ok(dataService.subCreate(entityId, id, childEntityId, foreignKey, body));
    }

    @PutMapping("/{entityId}/{id}/sub/{childEntityId}/{childId}")
    public R<Void> subUpdate(@PathVariable("entityId") Long entityId,
                             @PathVariable("id") Long id,
                             @PathVariable("childEntityId") Long childEntityId,
                             @PathVariable("childId") Long childId,
                             @RequestParam("foreignKey") String foreignKey,
                             @RequestBody Map<String, Object> body) {
        dataService.subUpdate(entityId, id, childEntityId, foreignKey, childId, body);
        return R.ok();
    }

    @DeleteMapping("/{entityId}/{id}/sub/{childEntityId}/{childId}")
    public R<Void> subDelete(@PathVariable("entityId") Long entityId,
                             @PathVariable("id") Long id,
                             @PathVariable("childEntityId") Long childEntityId,
                             @PathVariable("childId") Long childId,
                             @RequestParam("foreignKey") String foreignKey) {
        dataService.subDelete(entityId, id, childEntityId, foreignKey, childId);
        return R.ok();
    }
}