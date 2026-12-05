package com.lc.model.page;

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

/** 页面配置接口：一个页面 = 实体 + 视图/表单 + 布局开关，可直接挂到菜单。 */
@RestController
@RequestMapping("/api/model/page")
public class PageController {

    private final PageService pageService;

    public PageController(PageService pageService) {
        this.pageService = pageService;
    }

    @GetMapping
    public R<List<PageRow>> list(@RequestParam(value = "appId", required = false) Long appId,
                                 @RequestParam(value = "entityId", required = false) Long entityId,
                                 @RequestParam(value = "type", required = false) String type,
                                 @RequestParam(value = "keyword", required = false) String keyword) {
        return R.ok(pageService.list(appId, entityId, type, keyword));
    }

    @GetMapping("/by-code")
    public R<PageService.PageDetail> detailByCode(@RequestParam("code") String code) {
        return R.ok(pageService.detailByCode(code));
    }

    @GetMapping("/{id}")
    public R<PageService.PageDetail> detail(@PathVariable("id") Long id) {
        return R.ok(pageService.detail(id));
    }

    @GetMapping("/{id}/config")
    public R<String> config(@PathVariable("id") Long id) {
        return R.ok(pageService.detail(id).configJson());
    }

    /** 页面菜单的实际授权角色（含祖先目录自动授权结果），供设计器回显。 */
    @GetMapping("/{id}/menu-grant")
    public R<PageService.MenuGrant> menuGrant(@PathVariable("id") Long id) {
        return R.ok(pageService.menuGrant(id));
    }

    /** 菜单授权变更记录（最近 100 条）：授权集合、操作人、时间。 */
    @GetMapping("/{id}/menu-grant/logs")
    public R<List<MenuGrantLogRow>> menuGrantLogs(@PathVariable("id") Long id) {
        return R.ok(pageService.menuGrantLogs(id));
    }

    /** ADMIN 越权放行记录（最近 100 条）：页面未挂菜单或菜单未授权，管理员直接放行。 */
    @GetMapping("/admin-bypass/logs")
    public R<List<MenuGrantLogRow>> adminBypassLogs() {
        return R.ok(pageService.adminBypassLogs());
    }

    /** 设计器起步用：按页面类型生成一份默认配置，不落库。 */
    @GetMapping("/default-config")
    public R<String> defaultConfig(@RequestParam(value = "type", defaultValue = "LIST") String type,
                                   @RequestParam(value = "title", required = false) String title,
                                   @RequestParam(value = "withForm", defaultValue = "false") boolean withForm) {
        return R.ok(pageService.buildDefaultConfig(type, title, withForm));
    }

    @PostMapping
    public R<Long> create(@RequestParam("entityId") Long entityId,
                          @RequestBody PageService.PageForm form) {
        return R.ok(pageService.create(entityId, form));
    }

    @PutMapping("/{id}")
    public R<Void> update(@PathVariable("id") Long id, @RequestBody PageService.PageForm form) {
        pageService.update(id, form);
        return R.ok();
    }

    @PutMapping("/{id}/status")
    public R<Void> updateStatus(@PathVariable("id") Long id, @RequestParam("status") Integer status) {
        pageService.updateStatus(id, status);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable("id") Long id) {
        pageService.delete(id);
        return R.ok();
    }
}