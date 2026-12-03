package com.lc.model.app;

import java.time.LocalDateTime;

/**
 * 应用列表行。
 * 注意：MyBatis 对 record 走构造器按列顺序映射，SELECT 列顺序必须与本记录参数顺序严格一致。
 */
public record AppRow(
        Long id,
        String code,
        String name,
        String icon,
        String remark,
        Integer sort,
        Integer status,
        Integer moduleCount,
        Integer entityCount,
        LocalDateTime createdAt) {
}
