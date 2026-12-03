package com.lc.base.menu;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

/**
 * 菜单服务。M0 按角色返回固定菜单树，M1 改为读 lc_menu + lc_role_menu。
 * 菜单结构按"设计态 / 运行态 / 管理域"三段划分，与需求 FR-APP、FR-MENU 对应。
 */
@Service
public class MenuService {

    public List<MenuNode> treeByRoles(Set<String> roles) {
        boolean admin = roles.contains("ADMIN");

        MenuNode design = new MenuNode(1L, "design", "应用设计", "Grid", "/design", "DIR", 10)
                .add(new MenuNode(11L, "design.app", "应用管理", "Box", "/design/app", "PAGE", 11))
                .add(new MenuNode(12L, "design.entity", "数据建模", "Coin", "/design/entity", "PAGE", 12))
                .add(new MenuNode(13L, "design.form", "表单设计", "Document", "/design/form", "PAGE", 13))
                .add(new MenuNode(14L, "design.page", "页面设计", "Monitor", "/design/page", "PAGE", 14))
                .add(new MenuNode(15L, "design.flow", "流程设计", "Share", "/design/flow", "PAGE", 15));

        MenuNode run = new MenuNode(2L, "run", "业务办理", "Suitcase", "/run", "DIR", 20)
                .add(new MenuNode(21L, "run.todo", "我的待办", "Bell", "/run/todo", "PAGE", 21))
                .add(new MenuNode(22L, "run.done", "我的已办", "Finished", "/run/done", "PAGE", 22))
                .add(new MenuNode(23L, "run.start", "发起流程", "Promotion", "/run/start", "PAGE", 23))
                .add(new MenuNode(24L, "run.cc", "抄送我的", "Message", "/run/cc", "PAGE", 24));

        MenuNode report = new MenuNode(3L, "report", "数据分析", "DataLine", "/report", "DIR", 30)
                .add(new MenuNode(31L, "report.board", "我的看板", "PieChart", "/report/board", "PAGE", 31));

        MenuNode adminNode = new MenuNode(4L, "admin", "系统管理", "Setting", "/admin", "DIR", 90)
                .add(new MenuNode(41L, "admin.org", "组织架构", "OfficeBuilding", "/admin/org", "PAGE", 41))
                .add(new MenuNode(42L, "admin.user", "用户管理", "User", "/admin/user", "PAGE", 42))
                .add(new MenuNode(43L, "admin.role", "角色权限", "Lock", "/admin/role", "PAGE", 43))
                .add(new MenuNode(44L, "admin.dict", "数据字典", "Collection", "/admin/dict", "PAGE", 44))
                .add(new MenuNode(45L, "admin.log", "操作日志", "Tickets", "/admin/log", "PAGE", 45));

        if (admin) {
            return List.of(design, run, report, adminNode);
        }
        return List.of(run, report);
    }
}