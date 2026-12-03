package com.lc.model.page;

import java.time.LocalDateTime;

/**
 * 页面行：一条记录 = 一个可路由的页面（列表页或表单页），绑定实体与视图/表单。
 */
public record PageRow(Long id, Long appId, Long entityId, String code, String name, String type,
                      Long viewId, Long formId, Integer status, Integer version,
                      LocalDateTime createdAt, LocalDateTime updatedAt) {
}