package com.lc.model.app;

import com.lc.common.api.ErrorCode;
import com.lc.common.context.UserContext;
import com.lc.common.exception.BizException;
import com.lc.model.security.AdminGuard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.regex.Pattern;

/** 应用管理：建模的最高组织单元。 */
@Service
public class AppService {

    /** 应用编码规则与 doc/06 一致：小写字母开头，允许小写字母、数字、下划线，长度 2~41。 */
    private static final Pattern CODE_PATTERN = Pattern.compile("^[a-z][a-z0-9_]{1,40}$");

    private final AppMapper appMapper;
    private final AdminGuard adminGuard;

    public AppService(AppMapper appMapper, AdminGuard adminGuard) {
        this.appMapper = appMapper;
        this.adminGuard = adminGuard;
    }

    public List<AppRow> list(String keyword) {
        adminGuard.requireAdmin();
        String kw = keyword == null || keyword.isBlank() ? null : keyword.trim();
        return appMapper.list(UserContext.tenantId(), kw);
    }

    @Transactional
    public Long create(AppForm form) {
        adminGuard.requireAdmin();
        validateCode(form.code());
        Long tenantId = UserContext.tenantId();
        if (appMapper.countByCode(tenantId, form.code(), null) > 0) {
            throw new BizException(ErrorCode.DATA_DUPLICATED, "应用编码已存在：" + form.code());
        }
        AppCommand cmd = new AppCommand();
        cmd.setTenantId(tenantId);
        cmd.setUserId(UserContext.require().userId());
        cmd.setCode(form.code());
        cmd.setName(form.name().trim());
        cmd.setIcon(form.icon());
        cmd.setRemark(form.remark());
        cmd.setSort(form.sort() == null ? 0 : form.sort());
        appMapper.insert(cmd);
        return cmd.getId();
    }

    @Transactional
    public void update(Long id, AppForm form) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        if (appMapper.findById(tenantId, id) == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "应用不存在");
        }
        validateCode(form.code());
        if (appMapper.countByCode(tenantId, form.code(), id) > 0) {
            throw new BizException(ErrorCode.DATA_DUPLICATED, "应用编码已存在：" + form.code());
        }
        AppCommand cmd = new AppCommand();
        cmd.setTenantId(tenantId);
        cmd.setId(id);
        cmd.setUserId(UserContext.require().userId());
        cmd.setCode(form.code());
        cmd.setName(form.name().trim());
        cmd.setIcon(form.icon());
        cmd.setRemark(form.remark());
        cmd.setSort(form.sort() == null ? 0 : form.sort());
        appMapper.update(cmd);
    }

    @Transactional
    public void updateStatus(Long id, Integer status) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        AppRow row = appMapper.findById(tenantId, id);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "应用不存在");
        }
        appMapper.updateStatus(tenantId, id, status != null && status == 1 ? 1 : 0,
                UserContext.require().userId());
    }

    @Transactional
    public void delete(Long id) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        AppRow row = appMapper.findById(tenantId, id);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "应用不存在");
        }
        if (row.entityCount() != null && row.entityCount() > 0) {
            throw new BizException(ErrorCode.BIZ_ERROR, "应用下还有实体，请先删除实体");
        }
        if (row.moduleCount() != null && row.moduleCount() > 0) {
            throw new BizException(ErrorCode.BIZ_ERROR, "应用下还有模块，请先删除模块");
        }
        appMapper.logicDelete(tenantId, id, UserContext.require().userId());
    }

    private void validateCode(String code) {
        if (code == null || !CODE_PATTERN.matcher(code).matches()) {
            throw new BizException(ErrorCode.BAD_REQUEST,
                    "应用编码只能以小写字母开头，包含小写字母、数字、下划线，长度 2~41");
        }
    }

    /** 前端提交的表单体。 */
    public record AppForm(String code, String name, String icon, String remark, Integer sort) {
    }
}
