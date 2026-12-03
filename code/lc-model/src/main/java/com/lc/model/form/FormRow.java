package com.lc.model.form;

import java.time.LocalDateTime;

/** 表单列表行（不含 schema，避免列表接口过大）。 */
public record FormRow(
        Long id,
        Long appId,
        Long entityId,
        String code,
        String name,
        String mode,
        Integer status,
        Integer version,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
