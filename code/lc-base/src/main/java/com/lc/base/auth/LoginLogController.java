package com.lc.base.auth;

import com.lc.common.api.PageResult;
import com.lc.common.api.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 登录日志查询。仅管理员可访问。 */
@RestController
@RequestMapping("/api/base/log")
public class LoginLogController {

    private final LoginLogService loginLogService;

    public LoginLogController(LoginLogService loginLogService) {
        this.loginLogService = loginLogService;
    }

    @GetMapping("/login/page")
    public R<PageResult<LoginLogRow>> page(
            @RequestParam(name = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(name = "pageSize", defaultValue = "20") int pageSize,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "success", required = false) Integer success) {
        return R.ok(loginLogService.page(pageNum, pageSize, keyword, success));
    }
}
