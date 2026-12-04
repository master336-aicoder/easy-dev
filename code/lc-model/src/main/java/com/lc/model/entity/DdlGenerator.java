package com.lc.model.entity;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 按实体与字段元数据生成物理表 DDL。
 *
 * <p>只做「加列」这一种增量变更：业务表一旦上线，删列/改类型会破坏历史数据，
 * 所以平台只允许新增字段后重新发布，其余变更走人工评审。</p>
 */
@Component
public class DdlGenerator {

    /** 每张业务表都带的平台公共列，与 lc_app 等元数据表保持一致的口径。 */
    static final List<Column> BASE_COLUMNS = List.of(
            new Column("tenant_id", "BIGINT NOT NULL", "租户"),
            new Column("created_by", "BIGINT NULL", "创建人"),
            new Column("created_at", "DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP", "创建时间"),
            new Column("updated_by", "BIGINT NULL", "更新人"),
            new Column("updated_at", "DATETIME NULL ON UPDATE CURRENT_TIMESTAMP", "更新时间"),
            new Column("deleted", "TINYINT NOT NULL DEFAULT 0", "逻辑删除")
    );

    public record Column(String name, String definition, String comment) {
    }

    /** 主键列定义取决于主键策略。 */
    public Column pkColumn(String pkStrategy) {
        String strategy = pkStrategy == null ? "AUTO" : pkStrategy.toUpperCase(Locale.ROOT);
        return switch (strategy) {
            case "SNOWFLAKE" -> new Column("id", "BIGINT NOT NULL", "主键（雪花）");
            case "UUID" -> new Column("id", "VARCHAR(36) NOT NULL", "主键（UUID）");
            default -> new Column("id", "BIGINT NOT NULL AUTO_INCREMENT", "主键");
        };
    }

    /** 期望的完整列清单：主键 + 业务字段 + 公共列。 */
    public List<Column> expectedColumns(EntityDetail detail) {
        List<Column> columns = new ArrayList<>();
        columns.add(pkColumn(detail.getPkStrategy()));
        for (FieldRow f : detail.getFields()) {
            columns.add(new Column(f.getColumnName(), columnDefinition(f), f.getName()));
        }
        columns.addAll(BASE_COLUMNS);
        return columns;
    }

    public String columnDefinition(FieldRow f) {
        String type = f.getDataType() == null ? "STRING" : f.getDataType().toUpperCase(Locale.ROOT);
        Integer len = f.getLength();
        Integer scale = f.getScale();
        String base = switch (type) {
            case "TEXT" -> "TEXT";
            case "INT" -> "INT";
            case "BIGINT", "REF" -> "BIGINT";
            case "DECIMAL" -> "DECIMAL(" + (len == null || len <= 0 ? 18 : Math.min(len, 65))
                    + "," + (scale == null || scale < 0 ? 2 : Math.min(scale, 30)) + ")";
            case "BOOL" -> "TINYINT(1)";
            case "DATE" -> "DATE";
            case "DATETIME" -> "DATETIME";
            case "DICT" -> "VARCHAR(" + (len == null || len <= 0 ? 64 : Math.min(len, 255)) + ")";
            default -> "VARCHAR(" + (len == null || len <= 0 ? 255 : Math.min(len, 2000)) + ")";
        };
        StringBuilder sb = new StringBuilder(base);
        if (f.getRequired() != null && f.getRequired() == 1) {
            sb.append(" NOT NULL");
        }
        if (f.getDefaultValue() != null && !f.getDefaultValue().isBlank()) {
            sb.append(" DEFAULT ").append(quoteDefault(type, f.getDefaultValue()));
        }
        return sb.toString();
    }

    private String quoteDefault(String type, String raw) {
        String value = raw.trim();
        switch (type) {
            case "INT", "BIGINT", "BOOL", "DECIMAL", "REF":
                if (value.matches("-?\\d+(\\.\\d+)?")) {
                    return value;
                }
                break;
            case "DATE", "DATETIME":
                if (value.matches("\\d{4}-\\d{2}-\\d{2}( \\d{2}:\\d{2}:\\d{2})?")) {
                    return "'" + value + "'";
                }
                break;
            default:
                break;
        }
        return "'" + value.replace("'", "''") + "'";
    }

    /** 建表语句，含主键与公共索引。 */
    public String createTable(EntityDetail detail, List<Column> columns) {
        StringBuilder sb = new StringBuilder();
        sb.append("CREATE TABLE `").append(detail.getTableName()).append("` (\n");
        for (Column c : columns) {
            sb.append("  `").append(c.name()).append("` ").append(c.definition())
                    .append(" COMMENT '").append(escape(c.comment())).append("',\n");
        }
        sb.append("  PRIMARY KEY (`id`),\n");
        sb.append("  KEY `idx_").append(abbreviate(detail.getTableName())).append("_tenant` (`tenant_id`)\n");
        sb.append(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='")
                .append(escape(detail.getName())).append("'");
        return sb.toString();
    }

    /** 补列语句，一张表可能产生多条。 */
    public List<String> addColumns(String tableName, List<Column> missing) {
        List<String> list = new ArrayList<>();
        for (Column c : missing) {
            list.add("ALTER TABLE `" + tableName + "` ADD COLUMN `" + c.name() + "` "
                    + c.definition() + " COMMENT '" + escape(c.comment()) + "'");
        }
        return list;
    }

    /** 改列定义语句：只用于把元数据声明的结构真正落到物理列上。 */
    public String modifyColumn(String tableName, Column c) {
        return "ALTER TABLE `" + tableName + "` MODIFY COLUMN `" + c.name() + "` "
                + c.definition() + " COMMENT '" + escape(c.comment()) + "'";
    }

    /** 取定义里的类型段，如 `VARCHAR(255) NOT NULL` -> `VARCHAR(255)`。 */
    static String typeOnly(String definition) {
        String d = definition == null ? "" : definition.trim();
        if (d.isEmpty()) {
            return "";
        }
        String upper = d.toUpperCase(Locale.ROOT);
        int cut = upper.length();
        for (String marker : new String[]{" NOT NULL", " NULL", " DEFAULT"}) {
            int i = upper.indexOf(marker);
            if (i >= 0 && i < cut) {
                cut = i;
            }
        }
        return d.substring(0, cut).trim();
    }

    /** 定义里是否声明了 NOT NULL。 */
    static boolean required(String definition) {
        return definition != null && definition.toUpperCase(Locale.ROOT).contains("NOT NULL");
    }

    private static String escape(String text) {
        return text == null ? "" : text.replace("\\", "\\\\").replace("'", "''");
    }

    private static String abbreviate(String tableName) {
        String name = tableName.toLowerCase(Locale.ROOT);
        return name.length() <= 40 ? name : name.substring(name.length() - 40);
    }
}