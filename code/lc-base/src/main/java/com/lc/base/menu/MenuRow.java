package com.lc.base.menu;

/** 菜单行投影，供树组装使用。 */
public record MenuRow(
        Long id,
        Long parentId,
        String code,
        String name,
        String type,
        String path,
        String icon,
        Integer sort) {

    public MenuNode toNode() {
        MenuNode node = new MenuNode(id, code, name, icon, path, type, sort);
        return node;
    }
}