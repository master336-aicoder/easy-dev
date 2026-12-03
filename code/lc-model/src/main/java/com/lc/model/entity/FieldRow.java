package com.lc.model.entity;

/** 字段行，同时用于查询结果与写入载体（普通类，便于 MyBatis 读取）。 */
public class FieldRow {

    private Long id;
    private Long tenantId;
    private Long entityId;
    private String code;
    private String columnName;
    private String name;
    private String dataType;
    private Integer length;
    private Integer scale;
    private Integer required;
    private Integer uniqueFlag;
    private String defaultValue;
    private String dictCode;
    private Long refEntityId;
    private Integer sort;

    public Long getId() {
        return id;
    }

    public Long getTenantId() {
        return tenantId;
    }

    public void setTenantId(Long tenantId) {
        this.tenantId = tenantId;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getEntityId() {
        return entityId;
    }

    public void setEntityId(Long entityId) {
        this.entityId = entityId;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getColumnName() {
        return columnName;
    }

    public void setColumnName(String columnName) {
        this.columnName = columnName;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDataType() {
        return dataType;
    }

    public void setDataType(String dataType) {
        this.dataType = dataType;
    }

    public Integer getLength() {
        return length;
    }

    public void setLength(Integer length) {
        this.length = length;
    }

    public Integer getScale() {
        return scale;
    }

    public void setScale(Integer scale) {
        this.scale = scale;
    }

    public Integer getRequired() {
        return required;
    }

    public void setRequired(Integer required) {
        this.required = required;
    }

    public Integer getUniqueFlag() {
        return uniqueFlag;
    }

    public void setUniqueFlag(Integer uniqueFlag) {
        this.uniqueFlag = uniqueFlag;
    }

    public String getDefaultValue() {
        return defaultValue;
    }

    public void setDefaultValue(String defaultValue) {
        this.defaultValue = defaultValue;
    }

    public String getDictCode() {
        return dictCode;
    }

    public void setDictCode(String dictCode) {
        this.dictCode = dictCode;
    }

    public Long getRefEntityId() {
        return refEntityId;
    }

    public void setRefEntityId(Long refEntityId) {
        this.refEntityId = refEntityId;
    }

    public Integer getSort() {
        return sort;
    }

    public void setSort(Integer sort) {
        this.sort = sort;
    }
}