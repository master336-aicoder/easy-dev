package com.lc.model.config;

import com.lc.common.context.UserContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

/** 从网关注入的请求头还原用户上下文（与 lc-base 保持一致）。 */
@Component
public class UserContextFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String userId = request.getHeader("X-User-Id");
        if (userId != null && !userId.isBlank() && !"null".equals(userId)) {
            String rolesHeader = request.getHeader("X-Roles");
            List<String> roles = rolesHeader == null || rolesHeader.isBlank()
                    ? List.of()
                    : Arrays.stream(rolesHeader.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();

            UserContext.set(new UserContext.LoginUser(
                    Long.valueOf(userId),
                    request.getHeader("X-Username"),
                    parseLong(request.getHeader("X-Tenant-Id")),
                    parseLong(request.getHeader("X-Dept-Id")),
                    roles));
        }
        try {
            chain.doFilter(request, response);
        } finally {
            UserContext.clear();
        }
    }

    private Long parseLong(String v) {
        try {
            return v == null || v.isBlank() || "null".equals(v) ? null : Long.valueOf(v);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
