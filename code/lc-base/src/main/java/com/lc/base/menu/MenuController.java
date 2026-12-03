package com.lc.base.menu;

import com.lc.common.api.R;
import com.lc.common.context.UserContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/base/menu")
public class MenuController {

    private final MenuService menuService;

    public MenuController(MenuService menuService) {
        this.menuService = menuService;
    }

    /** 当前用户可见菜单树，前端登录后立即调用。 */
    @GetMapping("/tree")
    public R<List<MenuNode>> tree() {
        UserContext.LoginUser user = UserContext.require();
        return R.ok(menuService.treeByUser(user.userId(), user.tenantId()));
    }

    /** 全部菜单树（含按钮），角色授权勾选用。 */
    @GetMapping("/all")
    public R<List<MenuNode>> all() {
        return R.ok(menuService.treeAll(UserContext.tenantId()));
    }
}