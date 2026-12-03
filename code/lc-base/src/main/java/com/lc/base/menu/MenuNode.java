package com.lc.base.menu;

import java.util.ArrayList;
import java.util.List;

/** 菜单节点。前端据此渲染侧边导航，children 为空表示叶子节点。 */
public class MenuNode {

    private Long id;
    private String code;
    private String name;
    private String icon;
    private String path;
    private String type;
    private Integer sort;
    private List<MenuNode> children = new ArrayList<>();

    public MenuNode() {
    }

    public MenuNode(Long id, String code, String name, String icon, String path, String type, Integer sort) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.icon = icon;
        this.path = path;
        this.type = type;
        this.sort = sort;
    }

    public MenuNode add(MenuNode child) {
        this.children.add(child);
        return this;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getIcon() {
        return icon;
    }

    public String getPath() {
        return path;
    }

    public String getType() {
        return type;
    }

    public Integer getSort() {
        return sort;
    }

    public List<MenuNode> getChildren() {
        return children;
    }
}