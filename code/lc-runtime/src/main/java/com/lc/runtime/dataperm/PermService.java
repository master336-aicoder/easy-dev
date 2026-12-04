package com.lc.runtime.dataperm;

import com.lc.common.context.UserContext;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 计算当前用户对某个实体的有效数据权限。
 * 多条规则（多角色）取并集：可读/可写取并集，行范围取最宽
 * （ALL > DEPT_SUB > DEPT > SELF）。没有任何规则时视为不受限，保持老数据的行为不变。
 */
@Service
public class PermService {

    /** readFields / writeFields 为 null 表示全部字段；deptIds 仅在 DEPT / DEPT_SUB 时有值。 */
    public record Perm(Set<String> readFields, Set<String> writeFields, String rowScope,
                       List<Long> deptIds) {

        public boolean canRead(String code) {
            return readFields == null || readFields.contains(code);
        }

        public boolean canWrite(String code) {
            return writeFields == null || writeFields.contains(code);
        }

        public boolean selfOnly() {
            return "SELF".equals(rowScope);
        }

        public boolean deptLimited() {
            return "DEPT".equals(rowScope) || "DEPT_SUB".equals(rowScope);
        }
    }

    public static final Perm FULL = new Perm(null, null, "ALL", List.of());

    private final PermMapper permMapper;
    private final DeptScopeMapper deptScopeMapper;

    public PermService(PermMapper permMapper, DeptScopeMapper deptScopeMapper) {
        this.permMapper = permMapper;
        this.deptScopeMapper = deptScopeMapper;
    }

    /** 前端用的权限描述：null 字段表示「全部」。 */
    public record PermView(List<String> readFields, List<String> writeFields, String rowScope,
                           int deptCount) {
    }

    public PermView describe(Long entityId) {
        Perm perm = resolve(entityId);
        return new PermView(
                perm.readFields() == null ? null : List.copyOf(perm.readFields()),
                perm.writeFields() == null ? null : List.copyOf(perm.writeFields()),
                perm.rowScope(),
                perm.deptIds() == null ? 0 : perm.deptIds().size());
    }

    public Perm resolve(Long entityId) {
        UserContext.LoginUser user = UserContext.require();
        List<PermRow> rows = permMapper.listByRoles(user.tenantId(), entityId, user.roles());
        if (rows == null || rows.isEmpty()) {
            return FULL;
        }
        boolean allRead = false;
        boolean allWrite = false;
        int bestRank = 0;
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
            bestRank = Math.max(bestRank, rankOf(row.rowScope()));
        }
        // 「全部字段」与「零个字段」是两件事：没配可读字段时按全部处理，避免误配把数据锁死
        Set<String> readOut = allRead || read.isEmpty() ? null : read;
        Set<String> writeOut = allWrite || write.isEmpty() ? null : write;
        String scope = scopeOf(bestRank);
        return new Perm(readOut, writeOut, scope, deptIdsOf(scope, user));
    }

    /** ALL 4 / DEPT_SUB 3 / DEPT 2 / SELF 1，未知值按最严的 SELF 处理。 */
    private int rankOf(String raw) {
        if (raw == null) {
            return 1;
        }
        switch (raw.trim().toUpperCase()) {
            case "ALL":
                return 4;
            case "DEPT_SUB":
                return 3;
            case "DEPT":
                return 2;
            default:
                return 1;
        }
    }

    private String scopeOf(int rank) {
        switch (rank) {
            case 4:
                return "ALL";
            case 3:
                return "DEPT_SUB";
            case 2:
                return "DEPT";
            default:
                return "SELF";
        }
    }

    /** DEPT 只取本部门；DEPT_SUB 取本部门及其全部下级。用户没有部门时返回空集合，查不到数据。 */
    private List<Long> deptIdsOf(String scope, UserContext.LoginUser user) {
        if (!"DEPT".equals(scope) && !"DEPT_SUB".equals(scope)) {
            return List.of();
        }
        Long deptId = user.deptId();
        if (deptId == null || deptId <= 0) {
            return List.of();
        }
        if ("DEPT".equals(scope)) {
            List<Long> single = new ArrayList<>();
            single.add(deptId);
            return single;
        }
        List<Long> ids = deptScopeMapper.subtree(user.tenantId(), deptId);
        return ids == null ? List.of() : ids;
    }
}
