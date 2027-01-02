package com.corp.mcp.config;

import com.corp.mcp.service.I18nService;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.UserSessionContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Strict JWT Bearer authentication filter for all /api/** endpoints.
 * Unauthenticated or revoked requests receive HTTP 401 instead of falling back to a default user.
 */
@Component
public class AuthSessionFilter extends OncePerRequestFilter {
    private final UserSessionContext sessionContext;
    private final IamMemoryStore iam;
    private final I18nService i18n;

    public AuthSessionFilter(UserSessionContext sessionContext, IamMemoryStore iam, I18nService i18n) {
        this.sessionContext = sessionContext;
        this.iam = iam;
        this.i18n = i18n;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        if ("OPTIONS".equalsIgnoreCase(request.getMethod()) || isPublicPath(path)) {
            chain.doFilter(request, response);
            return;
        }

        String token = extractToken(request);
        try {
            // Support Personal Access Token (ih_pat_*) for local CLI wrapper & self-update endpoints
            if (token != null && token.startsWith("ih_pat_") && isCliPatPath(path)) {
                Map<String, Object> patUser = iam.findUserByActivePat(token);
                if (patUser != null) {
                    String status = String.valueOf(patUser.getOrDefault("status", "ACTIVE"));
                    if (!"LOCKED".equalsIgnoreCase(status) && !"CLOSED".equalsIgnoreCase(status) && !"RESIGNED".equalsIgnoreCase(status)) {
                        Map<String, Object> cur = new LinkedHashMap<>();
                        cur.put("userId", patUser.get("userId"));
                        cur.put("name", patUser.get("name"));
                        cur.put("phoneMasked", patUser.get("phoneMasked"));
                        cur.put("orgCode", patUser.get("orgId"));
                        cur.put("orgName", patUser.get("orgName"));
                        cur.put("roles", patUser.get("roles"));
                        sessionContext.setRequestContext(token, "pat_" + patUser.get("userId"), cur);
                        chain.doFilter(request, response);
                        return;
                    }
                }
            }
            UserSessionContext.VerifiedToken verified = sessionContext.verifyToken(token);
            if (verified == null) {
                writeUnauthorized(response, i18n.get(request, "auth.session.invalid"));
                return;
            }
            // Dynamically enforce shortened sessionTtlHours across all replicas via DB-backed gateway auth policy
            if (verified.iat() > 0) {
                Map<String, Object> authPolicy = iam.getGatewayAuthConfig();
                long policyTtlHours = 24L;
                try {
                    Object rawTtl = authPolicy.get("sessionTtlHours");
                    if (rawTtl != null) policyTtlHours = Math.max(1L, Long.parseLong(String.valueOf(rawTtl)));
                } catch (Exception ignored) {}
                long nowSec = java.time.Instant.now().getEpochSecond();
                if (nowSec - verified.iat() >= policyTtlHours * 3600L) {
                    sessionContext.revokeByJti(verified.jti());
                    writeUnauthorized(response, i18n.get(request, "auth.session.invalid"));
                    return;
                }
            }
            String uid = verified.userId();
            Map<String, Object> matched = iam.listUsers().stream()
                    .filter(u -> uid.equals(u.get("userId")))
                    .findFirst().orElse(null);
            if (matched == null) {
                writeUnauthorized(response, i18n.get(request, "auth.account.missing"));
                return;
            }
            String status = String.valueOf(matched.getOrDefault("status", "ACTIVE"));
            if ("LOCKED".equalsIgnoreCase(status) || "CLOSED".equalsIgnoreCase(status) || "RESIGNED".equalsIgnoreCase(status)) {
                sessionContext.revokeByJti(verified.jti());
                writeUnauthorized(response, i18n.get(request, "auth.account.locked"));
                return;
            }
            Map<String, Object> cur = new LinkedHashMap<>();
            cur.put("userId", matched.get("userId"));
            cur.put("name", matched.get("name"));
            cur.put("phoneMasked", matched.get("phoneMasked"));
            cur.put("orgCode", matched.get("orgId"));
            cur.put("orgName", matched.get("orgName"));
            cur.put("roles", matched.get("roles"));
            sessionContext.setRequestContext(token, verified.jti(), cur);
            if (isConsolePath(path) && !sessionContext.hasAnyConsolePermission(iam)) {
                writeForbidden(response, i18n.localizeMessage(request, "RBAC 拦截：普通消费者无权访问管控台接口"));
                return;
            }
            chain.doFilter(request, response);
        } finally {
            sessionContext.clear();
        }
    }

    private boolean isPublicPath(String path) {
        if (path == null || !path.startsWith("/api/")) return true;
        return "/api/v1/auth/login".equals(path)
                || "/api/v1/auth/config".equals(path)
                || "/api/v1/health".equals(path)
                || "/api/v1/health/live".equals(path)
                || "/api/v1/health/ready".equals(path)
                || path.startsWith("/api/v1/auth/sso/");
    }

    private boolean isCliPatPath(String path) {
        if (path == null) return false;
        return path.startsWith("/api/v1/cli/");
    }

    private boolean isConsolePath(String path) {
        if (path == null) return false;
        return path.startsWith("/api/v1/console/") || path.startsWith("/api/v1/workflows");
    }

    private void writeUnauthorized(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"error\":\"UNAUTHORIZED\",\"message\":\"" + message.replace("\"", "\\\"") + "\"}");
    }

    private void writeForbidden(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"error\":\"FORBIDDEN\",\"message\":\"" + message.replace("\"", "\\\"") + "\"}");
    }

    private String extractToken(HttpServletRequest req) {
        String auth = req.getHeader("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) {
            String t = auth.substring(7).trim();
            if (!t.isBlank()) return t;
        }
        String alt = req.getHeader("X-Auth-Token");
        return (alt != null && !alt.isBlank()) ? alt.trim() : null;
    }
}
