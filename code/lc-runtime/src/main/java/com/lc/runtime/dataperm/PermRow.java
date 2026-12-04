package com.lc.runtime.dataperm;

/** 数据权限行（运行时只读）。 */
public record PermRow(
        String roleCode,
        String readFields,
        String writeFields,
        String rowScope
) {
}
