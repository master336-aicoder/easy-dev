package com.lc.base.menu;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 菜单服务。数据来源 lc_menu + lc_role_menu + lc_user_role，按用户授权角色实时计算。
 * 菜单树来自数据库，改权限后无需重启，用户下次请求即生效。
 */
@Service
public class MenuService {

    private final MenuMapper menuMapper;

    public MenuService(MenuMapper menuMapper) {
        this.menuMapper = menuMapper;
    }

    public List<MenuNode> treeByUser(Long userId, Long tenantId) {
        List<MenuRow> rows = menuMapper.selectByUser(userId, tenantId);
        if (rows.isEmpty()) {
            return List.of();
        }

        Map<Long, MenuNode> index = new LinkedHashMap<>();
        for (MenuRow row : rows) {
            index.put(row.id(), row.toNode());
        }

        List<MenuNode> roots = new ArrayList<>();
        for (MenuRow row : rows) {
            MenuNode node = index.get(row.id());
            MenuNode parent = row.parentId() == null ? null : index.get(row.parentId());
            if (parent != null) {
                parent.add(node);
            } else {
                roots.add(node);
            }
        }
        return roots;
    }

    /** 全部菜单树（含按钮），供角色授权勾选。 */
    public List<MenuNode> treeAll(Long tenantId) {
        return buildTree(menuMapper.selectAll(tenantId));
    }

    private List<MenuNode> buildTree(List<MenuRow> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<Long, MenuNode> index = new LinkedHashMap<>();
        for (MenuRow row : rows) {
            index.put(row.id(), row.toNode());
        }
        List<MenuNode> roots = new ArrayList<>();
        for (MenuRow row : rows) {
            MenuNode node = index.get(row.id());
            MenuNode parent = row.parentId() == null ? null : index.get(row.parentId());
            if (parent != null) {
                parent.add(node);
            } else {
                roots.add(node);
            }
        }
        return roots;
    }
}