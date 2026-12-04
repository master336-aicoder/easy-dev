package com.lc.model.dataperm;

/** 数据权限写操作参数（普通类：MyBatis 需要 getter/setter）。 */
public class DataPermCommand {

    private Long id;
    private Long tenantId;
    private Long entityId;
    private Long roleId;
    private String readFields;
    private String writeFields;
    private String rowScope;
    private Integer status;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getTenantId() {
        return tenantId;
    }

    public void setTenantId(Long tenantId) {
        this.tenantId = tenantId;
    }

    public Long getEntityId() {
        return entityId;
    }

    public void setEntityId(Long entityId) {
        this.entityId = entityId;
    }

    public Long getRoleId() {
        return roleId;
    }

    public void setRoleId(Long roleId) {
        this.roleId = roleId;
    }

    public String getReadFields() {
        return readFields;
    }

    public void setReadFields(String readFields) {
        this.readFields = readFields;
    }

    public String getWriteFields() {
        return writeFields;
    }

    public void setWriteFields(String writeFields) {
        this.writeFields = writeFields;
    }

    public String getRowScope() {
        return rowScope;
    }

    public void setRowScope(String rowScope) {
        this.rowScope = rowScope;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}
