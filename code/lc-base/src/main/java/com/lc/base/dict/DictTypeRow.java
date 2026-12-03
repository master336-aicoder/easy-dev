package com.lc.base.dict;

import java.time.LocalDateTime;

/**
 * 字典类型行。列顺序必须与 DictMapper 的 SELECT 一致：
 * id, code, name, remark, itemCount, createdAt。
 */
public record DictTypeRow(
        Long id,
        String code,
        String name,
        String remark,
        Long itemCount,
        LocalDateTime createdAt) {
}
