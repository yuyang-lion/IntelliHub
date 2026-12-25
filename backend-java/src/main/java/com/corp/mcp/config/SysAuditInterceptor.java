package com.corp.mcp.config;

import com.corp.mcp.service.SysAuditLogService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Automatic fallback audit interceptor capturing all API write mutations (POST/PUT/DELETE),
 * RBAC 403 denials, and 5xx system errors that were not already recorded with fine-grained diffs.
 */
@Configuration
public class SysAuditInterceptor implements HandlerInterceptor, WebMvcConfigurer {
    private final SysAuditLogService auditLogService;

    public SysAuditInterceptor(SysAuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/**");
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        if (Boolean.TRUE.equals(request.getAttribute(SysAuditLogService.REQ_AUDIT_LOGGED))) {
            return;
        }
        String method = request.getMethod();
        String path = request.getRequestURI();
        int status = response.getStatus();

        boolean isWrite = "POST".equalsIgnoreCase(method) || "PUT".equalsIgnoreCase(method) || "DELETE".equalsIgnoreCase(method);
        boolean isForbidden = status == 403;
        boolean isServerError = status >= 500 || ex != null;

        if (!isWrite && !isForbidden && !isServerError) {
            return;
        }
        // Skip noisy read/chat endpoints
        if (path != null && (path.startsWith("/api/v1/playground/chat") || path.startsWith("/api/v1/notifications/"))) {
            return;
        }

        String module = inferModule(path);
        if (isServerError) {
            auditLogService.record("SYSTEM_ERROR", "SYSTEM", "SYSTEM_500",
                    "ENDPOINT", path, path,
                    method + " " + path + " 返回异常状态 " + status,
                    null, null, "HIGH", "FAILED",
                    ex != null ? ex.getMessage() : ("HTTP " + status));
        } else if (isForbidden) {
            auditLogService.record("SECURITY", module, "AUTH_FORBIDDEN",
                    "ENDPOINT", path, path,
                    "权限拦截：尝试访问 " + method + " " + path + " 被拒绝 (HTTP 403)",
                    null, null, "HIGH", "DENIED", "HTTP 403 Forbidden");
        } else {
            String res = status >= 400 ? "FAILED" : "SUCCESS";
            String risk = ("IAM".equals(module) || "MODEL".equals(module) || "NETWORK".equals(module)) ? "MEDIUM" : "LOW";
            auditLogService.record("OPERATION", module, method + "_" + module,
                    module, path, path,
                    "执行管理操作：" + method + " " + path + " (HTTP " + status + ")",
                    null, null, risk, res, status >= 400 ? ("HTTP " + status) : "");
        }
    }

    private String inferModule(String path) {
        if (path == null) return "SYSTEM";
        if (path.contains("/iam/")) return "IAM";
        if (path.contains("/auth/")) return "AUTH";
        if (path.contains("/models")) return "MODEL";
        if (path.contains("/skills")) return "SKILL";
        if (path.contains("/workflows") || path.contains("/process-center") || path.contains("/orders")) return "WORKFLOW";
        if (path.contains("/network") || path.contains("/net-policies")) return "NETWORK";
        if (path.contains("/mcps") || path.contains("/subscriptions") || path.contains("/apps") || path.contains("/legacy-apis")) return "MCP";
        return "SYSTEM";
    }
}
