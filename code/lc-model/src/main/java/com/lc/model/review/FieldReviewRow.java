package com.lc.model.review;

import java.time.LocalDateTime;

/** 字段变更评审单行。 */
public record FieldReviewRow(Long id, Long entityId, String entityCode, String fieldCode,
                             String changeType, String beforeJson, String afterJson, String remark,
                             String status, Long applicantId, String applicantName,
                             Long reviewerId, String reviewerName, LocalDateTime reviewedAt,
                             LocalDateTime createdAt) {
}