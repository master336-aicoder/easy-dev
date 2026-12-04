package com.lc.runtime.meta;

/**
 * 运行时读取视图配置所需的最小信息：视图归属实体 + 配置 JSON。
 * 列顺序与 SQL 一致（entity_id, config_json）。
 */
public record ViewMeta(Long entityId, String configJson) {
}