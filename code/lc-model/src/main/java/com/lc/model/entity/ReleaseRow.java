package com.lc.model.entity;

import java.time.LocalDateTime;

/** 发布记录行。 */
public record ReleaseRow(Long id, Integer version, String tableName,
                         String changeType, String ddlText, LocalDateTime createdAt) {
}