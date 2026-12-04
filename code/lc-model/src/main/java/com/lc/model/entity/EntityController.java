package com.lc.model.entity;

import com.lc.common.api.R;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 实体建模接口。 */
@RestController
@RequestMapping("/api/model/entity")
public class EntityController {

    private final EntityService entityService;
    private final ReleaseService releaseService;

    public EntityController(EntityService entityService, ReleaseService releaseService) {
        this.entityService = entityService;
        this.releaseService = releaseService;
    }

    @GetMapping
    public R<List<EntityRow>> list(@RequestParam(name = "appId") Long appId,
                                   @RequestParam(name = "moduleId", required = false) Long moduleId,
                                   @RequestParam(name = "keyword", required = false) String keyword) {
        return R.ok(entityService.list(appId, moduleId, keyword));
    }

    @GetMapping("/{id}")
    public R<EntityDetail> detail(@PathVariable("id") Long id) {
        return R.ok(entityService.detail(id));
    }

    @PostMapping
    public R<Long> create(@Valid @RequestBody EntityRequest req) {
        return R.ok(entityService.create(toForm(req)));
    }

    @PutMapping("/{id}")
    public R<Void> update(@PathVariable("id") Long id, @Valid @RequestBody EntityRequest req) {
        entityService.update(id, toForm(req));
        return R.ok();
    }

    @PutMapping("/{id}/status")
    public R<Void> updateStatus(@PathVariable("id") Long id,
                                @RequestParam(name = "status") Integer status) {
        entityService.updateStatus(id, status);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable("id") Long id) {
        entityService.delete(id);
        return R.ok();
    }

    /** 预览建表 / 改表 DDL，不执行。 */
    @GetMapping("/{id}/ddl")
    public R<ReleaseService.Preview> previewDdl(@PathVariable("id") Long id) {
        return R.ok(releaseService.preview(id));
    }

    /** 发布：把实体与字段兑现成真实业务表。 */
    @PostMapping("/{id}/publish")
    public R<ReleaseService.PublishResult> publish(@PathVariable("id") Long id) {
        return R.ok(releaseService.publish(id));
    }

    /** 发布历史。 */
    @GetMapping("/{id}/releases")
    public R<List<ReleaseRow>> releases(@PathVariable("id") Long id) {
        return R.ok(releaseService.history(id));
    }

    /** 预览元数据与物理表的结构差异，不执行。 */
    @GetMapping("/{id}/structure")
    public R<ReleaseService.StructurePlan> structure(@PathVariable("id") Long id) {
        return R.ok(releaseService.planStructure(id));
    }

    /** 应用结构变更：把已审批的元数据 ALTER 到物理表。 */
    @PostMapping("/{id}/structure/apply")
    public R<ReleaseService.PublishResult> applyStructure(@PathVariable("id") Long id) {
        return R.ok(releaseService.applyStructure(id));
    }

    private static EntityService.EntityForm toForm(EntityRequest req) {
        List<EntityService.EntityForm.FieldForm> fields = req.fields() == null ? List.of()
                : req.fields().stream()
                .map(f -> new EntityService.EntityForm.FieldForm(
                        f.code() == null ? null : f.code().trim(), f.name(), f.dataType(),
                        f.length(), f.scale(), f.required(), f.uniqueFlag(), f.defaultValue(),
                        f.dictCode(), f.refEntityId(), f.sort()))
                .toList();
        return new EntityService.EntityForm(req.appId(), req.moduleId(),
                req.code() == null ? null : req.code().trim(), req.name(),
                req.pkStrategy(), req.remark(), fields);
    }

    public record EntityRequest(
            @NotNull(message = "所属应用不能为空") Long appId,
            Long moduleId,
            @NotBlank(message = "实体编码不能为空") @Size(max = 50) String code,
            @NotBlank(message = "实体名称不能为空") @Size(max = 100) String name,
            @Size(max = 20) String pkStrategy,
            @Size(max = 255) String remark,
            @Valid List<FieldRequest> fields) {
    }

    public record FieldRequest(
            @NotBlank(message = "字段编码不能为空") @Size(max = 50) String code,
            @Size(max = 100) String name,
            @NotBlank(message = "字段类型不能为空") String dataType,
            Integer length,
            Integer scale,
            Integer required,
            Integer uniqueFlag,
            @Size(max = 255) String defaultValue,
            @Size(max = 50) String dictCode,
            Long refEntityId,
            Integer sort) {
    }
}