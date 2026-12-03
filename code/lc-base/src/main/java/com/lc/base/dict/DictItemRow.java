package com.lc.base.dict;

/**
 * 字典项行。列顺序必须与 DictMapper 的 SELECT 一致：
 * id, typeCode, label, value, sort。
 */
public record DictItemRow(
        Long id,
        String typeCode,
        String label,
        String value,
        Integer sort) {
}
