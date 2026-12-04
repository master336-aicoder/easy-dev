package com.lc.runtime.dataperm;

import com.lc.common.context.UserContext;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 计算当前用户对某个实体的有效数据权限。
 * 多条规则（多角色）取并集：可读/可写取并集，行范围取最宽 —— 只要有一条 ALL 就是 ALL。
 * 没有任何规则时视为不受限，保持老数据的行为不变。
 */
@Service
public class PermService {

    /** readFields / writeFields 为 null 表示全部字段。 */
    public record Perm(Set<String> readFields, Set<String> writeFields, String rowScope) {

        public boolean canRead(String code) {
            return readFields == null || readFields.contains(code);
        }

        public boolean canWrite(String code) {
            return writeFields == null || writeFields.contains(code);
        }

        public boolean selfOnly() {
            return "SELF".equals(rowScope);
        }
    }

    public static final Perm FULL = new Perm(null, null, "ALL");

    private final PermMapper permMapper;

    public PermService(PermMapper permMapper) {
        this.permMapper = permMapper;
    }

    /** 前端用的权限描述：null 字段表示「全部」。 */
    public record PermView(List<String> readFields, List<String> writeFields, String rowScope) {
    }

    public PermView describe(Long entityId) {
        Perm perm = resolve(entityId);
        return new PermView(
                perm.readFields() == null ? null : List.copyOf(perm.readFields()),
                perm.writeFields() == null ? null : List.copyOf(perm.writeFields()),
                perm.rowScope());
    }

    public Perm resolve(Long entityId) {
        UserContext.LoginUser user = UserContext.require();
        List<PermRow> rows = permMapper.listByRoles(user.tenantId(), entityId, user.roles());
        if (rows == null || rows.isEmpty()) {
            return FULL;
        }
        boolean allRead = false;
        boolean allWrite = false;
        boolean anyAllScope = false;
        Set<String> read = new LinkedHashSet<>();
        Set<String> write = new LinkedHashSet<>();
        for (PermRow row : rows) {
            if (row.readFields() == null || row.readFields().isBlank()) {
                allRead = true;
            } else {
                for (String code : row.readFields().split(",")) {
                    if (!code.isBlank()) {
                        read.add(code.trim().toLowerCase());
                    }
                }
            }
            if (row.writeFields() == null || row.writeFields().isBlank()) {
                allWrite = true;
            } else {
                for (String code : row.writeFields().split(",")) {
                    if (!code.isBlank()) {
                        write.add(code.trim().toLowerCase());
                    }
                }
            }
            if (!"SELF".equalsIgnoreCase(row.rowScope())) {
                anyAllScope = true;
            }
        }
        // 「全部字段」与「零个字段」是两件事：没配可读字段时按全部处理，避免误配把数据锁死
        Set<String> readOut = allRead || read.isEmpty() ? null : read;
        Set<String> writeOut = allWrite || write.isEmpty() ? null : write;
        return new Perm(readOut, writeOut, anyAllScope ? "ALL" : "SELF");
    }
}
