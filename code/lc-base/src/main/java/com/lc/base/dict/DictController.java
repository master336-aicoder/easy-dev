package com.lc.base.dict;

import com.lc.common.api.R;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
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

/** 数据字典接口。items 对登录用户开放，其余需管理员。 */
@RestController
@RequestMapping("/api/base/dict")
public class DictController {

    private final DictService dictService;

    public DictController(DictService dictService) {
        this.dictService = dictService;
    }

    @GetMapping("/items")
    public R<List<DictItemRow>> items(@RequestParam("typeCode") String typeCode) {
        return R.ok(dictService.items(typeCode));
    }

    @GetMapping("/types")
    public R<List<DictTypeRow>> types() {
        return R.ok(dictService.listTypes());
    }

    @PostMapping("/types")
    public R<Long> createType(@Valid @RequestBody TypeRequest req) {
        return R.ok(dictService.createType(req.code().trim(), req.name().trim(), req.remark()));
    }

    @PutMapping("/types/{id}")
    public R<Void> updateType(@PathVariable("id") Long id, @Valid @RequestBody TypeUpdateRequest req) {
        dictService.updateType(id, req.name().trim(), req.remark());
        return R.ok();
    }

    @DeleteMapping("/types/{id}")
    public R<Void> deleteType(@PathVariable("id") Long id) {
        dictService.deleteType(id);
        return R.ok();
    }

    @PostMapping("/items")
    public R<Long> createItem(@Valid @RequestBody ItemRequest req) {
        return R.ok(dictService.createItem(req.typeCode().trim(), req.label().trim(),
                req.value().trim(), req.sort()));
    }

    @PutMapping("/items/{id}")
    public R<Void> updateItem(@PathVariable("id") Long id, @Valid @RequestBody ItemRequest req) {
        dictService.updateItem(id, req.label().trim(), req.value().trim(), req.sort());
        return R.ok();
    }

    @DeleteMapping("/items/{id}")
    public R<Void> deleteItem(@PathVariable("id") Long id) {
        dictService.deleteItem(id);
        return R.ok();
    }

    public record TypeRequest(
            @NotBlank(message = "类型编码不能为空") @Size(max = 64) String code,
            @NotBlank(message = "类型名称不能为空") @Size(max = 128) String name,
            @Size(max = 255) String remark) {
    }

    public record TypeUpdateRequest(
            @NotBlank(message = "类型名称不能为空") @Size(max = 128) String name,
            @Size(max = 255) String remark) {
    }

    public record ItemRequest(
            @NotBlank(message = "字典类型不能为空") String typeCode,
            @NotBlank(message = "显示文本不能为空") @Size(max = 128) String label,
            @NotBlank(message = "存储值不能为空") @Size(max = 128) String value,
            Integer sort) {
    }
}
