package com.lc.model.module;

import java.util.ArrayList;
import java.util.List;

/** 模块树节点。 */
public class ModuleNode {

    private final Long id;
    private final Long appId;
    private final Long parentId;
    private final String code;
    private final String name;
    private final String icon;
    private final Integer sort;
    private final Integer status;
    private final Integer entityCount;
    private final List<ModuleNode> children = new ArrayList<>();

    public ModuleNode(ModuleRow row) {
        this.id = row.id();
        this.appId = row.appId();
        this.parentId = row.parentId();
        this.code = row.code();
        this.name = row.name();
        this.icon = row.icon();
        this.sort = row.sort();
        this.status = row.status();
        this.entityCount = row.entityCount();
    }

    public Long getId() {
        return id;
    }

    public Long getAppId() {
        return appId;
    }

    public Long getParentId() {
        return parentId;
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

    public Integer getSort() {
        return sort;
    }

    public Integer getStatus() {
        return status;
    }

    public Integer getEntityCount() {
        return entityCount;
    }

    public List<ModuleNode> getChildren() {
        return children;
    }
}
