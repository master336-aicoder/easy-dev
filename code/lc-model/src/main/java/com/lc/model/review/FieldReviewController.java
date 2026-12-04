package com.lc.model.review;

import com.lc.common.api.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 字段变更评审接口。 */
@RestController
@RequestMapping("/api/model/field-review")
public class FieldReviewController {

    private final FieldReviewService reviewService;

    public FieldReviewController(FieldReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping
    public R<List<FieldReviewRow>> list(@RequestParam("entityId") Long entityId,
                                        @RequestParam(value = "status", required = false) String status) {
        return R.ok(reviewService.list(entityId, status));
    }

    @PostMapping
    public R<Long> submit(@RequestBody FieldReviewService.SubmitForm form) {
        return R.ok(reviewService.submit(form));
    }

    @PutMapping("/{id}/approve")
    public R<Void> approve(@PathVariable("id") Long id,
                           @RequestParam(value = "remark", required = false) String remark) {
        reviewService.approve(id, remark);
        return R.ok(null);
    }

    @PutMapping("/{id}/reject")
    public R<Void> reject(@PathVariable("id") Long id,
                          @RequestParam(value = "remark", required = false) String remark) {
        reviewService.reject(id, remark);
        return R.ok(null);
    }
}