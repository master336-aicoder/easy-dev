package com.lc.model.form;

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

@RestController
@RequestMapping("/api/model/form")
public class FormController {

    private final FormService formService;

    public FormController(FormService formService) {
        this.formService = formService;
    }

    @GetMapping
    public R<List<FormRow>> list(@RequestParam("entityId") Long entityId,
                                 @RequestParam(value = "keyword", required = false) String keyword) {
        return R.ok(formService.list(entityId, keyword));
    }

    @GetMapping("/{id}")
    public R<FormService.FormDetail> detail(@PathVariable("id") Long id) {
        return R.ok(formService.detail(id));
    }

    /** 渲染取 schema。 */
    @GetMapping("/{id}/schema")
    public R<String> schema(@PathVariable("id") Long id) {
        return R.ok(formService.schema(id));
    }

    @PostMapping
    public R<Long> create(@RequestParam("entityId") Long entityId, @Valid @RequestBody FormRequest req) {
        return R.ok(formService.create(entityId, req.toForm()));
    }

    @PutMapping("/{id}")
    public R<Void> update(@PathVariable("id") Long id, @Valid @RequestBody FormRequest req) {
        formService.update(id, req.toForm());
        return R.ok();
    }

    @PutMapping("/{id}/status")
    public R<Void> updateStatus(@PathVariable("id") Long id, @RequestParam("status") Integer status) {
        formService.updateStatus(id, status);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable("id") Long id) {
        formService.delete(id);
        return R.ok();
    }

    public record FormRequest(
            @NotBlank(message = "表单编码不能为空") @Size(max = 64, message = "表单编码过长") String code,
            @NotBlank(message = "表单名称不能为空") @Size(max = 128, message = "表单名称过长") String name,
            String mode,
            String schemaJson
    ) {
        FormService.FormForm toForm() {
            return new FormService.FormForm(code, name, mode, schemaJson);
        }
    }
}
