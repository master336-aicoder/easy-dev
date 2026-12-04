package com.lc.model.entity;

import java.util.List;

/** 实体详情：实体本体 + 字段列表 + 已发布（锁定）字段编码。 */
public class EntityDetail {

    private Long id;
    private Long appId;
    private Long moduleId;
    private String code;
    private String name;
    private String tableName;
    private String pkStrategy;
    private String remark;
    private Integer status;
    private List<FieldRow> fields;
    private List<String> lockedFields;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getAppId() {
        return appId;
    }

    public void setAppId(Long appId) {
        this.appId = appId;
    }

    public Long getModuleId() {
        return moduleId;
    }

    public void setModuleId(Long moduleId) {
        this.moduleId = moduleId;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getTableName() {
        return tableName;
    }

    public void setTableName(String tableName) {
        this.tableName = tableName;
    }

    public String getPkStrategy() {
        return pkStrategy;
    }

    public void setPkStrategy(String pkStrategy) {
        this.pkStrategy = pkStrategy;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public List<FieldRow> getFields() {
        return fields;
    }

    public void setFields(List<FieldRow> fields) {
        this.fields = fields;
    }

    public List<String> getLockedFields() {
        return lockedFields;
    }

    public void setLockedFields(List<String> lockedFields) {
        this.lockedFields = lockedFields;
    }
}