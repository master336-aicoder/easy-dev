package com.lc.base.dict;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lc.base.security.AdminGuard;
import com.lc.common.api.ErrorCode;
import com.lc.common.context.UserContext;
import com.lc.common.exception.BizException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.List;
import java.util.Set;

/**
 * 数据字典：类型与字典项的维护，以及按类型取字典项（前端下拉用）。
 * 字典项读取走 Redis 缓存（30 分钟），任何写操作按租户整体失效。
 */
@Service
public class DictService {

    private static final String KEY_PREFIX = "lc:dict:";
    private static final Duration TTL = Duration.ofMinutes(30);
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final TypeReference<List<DictItemRow>> ITEM_LIST = new TypeReference<>() {
    };

    private final DictMapper dictMapper;
    private final AdminGuard adminGuard;
    private final StringRedisTemplate redis;

    public DictService(DictMapper dictMapper, AdminGuard adminGuard, StringRedisTemplate redis) {
        this.dictMapper = dictMapper;
        this.adminGuard = adminGuard;
        this.redis = redis;
    }

    /** 字典项查询对登录用户开放，前端下拉直接用。 */
    public List<DictItemRow> items(String typeCode) {
        Long tenantId = UserContext.tenantId();
        String key = KEY_PREFIX + tenantId + ":" + typeCode;
        try {
            String cached = redis.opsForValue().get(key);
            if (cached != null) {
                return JSON.readValue(cached, ITEM_LIST);
            }
        } catch (Exception ignored) {
            // 缓存异常降级为查库
        }
        List<DictItemRow> rows = dictMapper.listItems(tenantId, typeCode);
        try {
            redis.opsForValue().set(key, JSON.writeValueAsString(rows), TTL);
        } catch (Exception ignored) {
            // 写缓存失败不影响返回
        }
        return rows;
    }

    public List<DictTypeRow> listTypes() {
        adminGuard.requireAdmin();
        return dictMapper.listTypes(UserContext.tenantId());
    }

    @Transactional
    public Long createType(String code, String name, String remark) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        if (dictMapper.countTypeCode(tenantId, code, null) > 0) {
            throw new BizException(ErrorCode.DATA_DUPLICATED, "字典类型编码已存在：" + code);
        }
        dictMapper.insertType(tenantId, code, name, remark);
        Long id = dictMapper.lastInsertId();
        evict(tenantId);
        return id;
    }

    @Transactional
    public void updateType(Long id, String name, String remark) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        if (dictMapper.findType(tenantId, id) == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "字典类型不存在");
        }
        dictMapper.updateType(tenantId, id, name, remark);
        evict(tenantId);
    }

    @Transactional
    public void deleteType(Long id) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        DictTypeRow row = dictMapper.findType(tenantId, id);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "字典类型不存在");
        }
        dictMapper.disableItemsByType(tenantId, row.code());
        dictMapper.disableType(tenantId, id);
        evict(tenantId);
    }

    @Transactional
    public Long createItem(String typeCode, String label, String value, Integer sort) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        dictMapper.insertItem(tenantId, typeCode, label, value, sort == null ? 0 : sort);
        Long id = dictMapper.lastInsertId();
        evict(tenantId);
        return id;
    }

    @Transactional
    public void updateItem(Long id, String label, String value, Integer sort) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        dictMapper.updateItem(tenantId, id, label, value, sort == null ? 0 : sort);
        evict(tenantId);
    }

    @Transactional
    public void deleteItem(Long id) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        dictMapper.deleteItem(tenantId, id);
        evict(tenantId);
    }

    /** 按租户清空字典项缓存，字典规模小，使用 keys 扫描可接受。 */
    private void evict(Long tenantId) {
        try {
            Set<String> keys = redis.keys(KEY_PREFIX + tenantId + ":*");
            if (keys != null && !keys.isEmpty()) {
                redis.delete(keys);
            }
        } catch (RuntimeException ignored) {
            // 缓存不可用时跳过
        }
    }
}
