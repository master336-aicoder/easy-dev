package com.lc.base.dict;

import com.lc.base.security.AdminGuard;
import com.lc.common.api.ErrorCode;
import com.lc.common.context.UserContext;
import com.lc.common.exception.BizException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 数据字典：类型与字典项的维护，以及按类型取字典项（前端下拉用）。 */
@Service
public class DictService {

    private final DictMapper dictMapper;
    private final AdminGuard adminGuard;

    public DictService(DictMapper dictMapper, AdminGuard adminGuard) {
        this.dictMapper = dictMapper;
        this.adminGuard = adminGuard;
    }

    /** 字典项查询对登录用户开放，前端下拉直接用。 */
    public List<DictItemRow> items(String typeCode) {
        return dictMapper.listItems(UserContext.tenantId(), typeCode);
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
        return dictMapper.lastInsertId();
    }

    @Transactional
    public void updateType(Long id, String name, String remark) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        if (dictMapper.findType(tenantId, id) == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "字典类型不存在");
        }
        dictMapper.updateType(tenantId, id, name, remark);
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
    }

    @Transactional
    public Long createItem(String typeCode, String label, String value, Integer sort) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        dictMapper.insertItem(tenantId, typeCode, label, value, sort == null ? 0 : sort);
        return dictMapper.lastInsertId();
    }

    @Transactional
    public void updateItem(Long id, String label, String value, Integer sort) {
        adminGuard.requireAdmin();
        dictMapper.updateItem(UserContext.tenantId(), id, label, value, sort == null ? 0 : sort);
    }

    @Transactional
    public void deleteItem(Long id) {
        adminGuard.requireAdmin();
        dictMapper.deleteItem(UserContext.tenantId(), id);
    }
}
