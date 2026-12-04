package com.lc.runtime.meta;

import com.lc.common.api.ErrorCode;
import com.lc.common.api.R;
import com.lc.common.context.UserContext;
import com.lc.common.exception.BizException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 运行时只读元数据接口。
 *
 * <p>运行时页面渲染需要字段元数据（列、标签、字典、必填），而 lc-model 侧的设计器接口
 * 只允许管理员访问。这里提供一份「登录即可读」的最小视图，只暴露渲染必需字段，不含
 * 锁定快照、评审记录等设计期信息。</p>
 */
@RestController
@RequestMapping("/api/runtime/meta")
public class MetaController {

    private final MetaMapper metaMapper;

    public MetaController(MetaMapper metaMapper) {
        this.metaMapper = metaMapper;
    }

    /** 实体渲染视图：基本信息 + 字段列表。 */
    public record EntityView(Long id, String code, String name, String tableName, Integer status,
                             List<FieldMeta> fields) {
    }

    /** 字段渲染视图：去掉了物理列名等运行时不关心、也不宜暴露给普通用户的信息。 */
    public record FieldView(Long id, String code, String name, String dataType, Integer length, Integer scale,
                            Integer required, Integer uniqueFlag, String defaultValue, String dictCode,
                            Long refEntityId, Integer sort) {

        static FieldView of(FieldMeta f) {
            return new FieldView(f.id(), f.code(), f.name(), f.dataType(), f.length(), f.scale(),
                    f.required(), f.uniqueFlag(), f.defaultValue(), f.dictCode(), f.refEntityId(), f.sort());
        }
    }

    public record EntityRender(Long id, String code, String name, String tableName, Integer status,
                               List<FieldView> fields) {
    }

    @GetMapping("/entity/{id}")
    public R<EntityRender> entity(@PathVariable("id") Long id) {
        Long tenantId = UserContext.tenantId();
        EntityMeta meta = metaMapper.findEntityById(tenantId, id);
        if (meta == null || meta.status() == null || meta.status() != 1) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "实体不存在或未启用");
        }
        List<FieldView> fields = metaMapper.listFields(tenantId, id).stream().map(FieldView::of).toList();
        return R.ok(new EntityRender(meta.id(), meta.code(), meta.name(), meta.tableName(), meta.status(), fields));
    }

    /** 按编码取实体，运行时页面用编码定位实体时使用。 */
    @GetMapping("/entity/by-code")
    public R<EntityRender> entityByCode(String code) {
        Long tenantId = UserContext.tenantId();
        EntityMeta meta = metaMapper.findEntityByCode(tenantId, code);
        if (meta == null || meta.status() == null || meta.status() != 1) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "实体不存在或未启用");
        }
        List<FieldView> fields = metaMapper.listFields(tenantId, meta.id()).stream().map(FieldView::of).toList();
        return R.ok(new EntityRender(meta.id(), meta.code(), meta.name(), meta.tableName(), meta.status(), fields));
    }
}