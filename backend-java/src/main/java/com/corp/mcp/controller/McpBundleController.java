package com.corp.mcp.controller;

import com.corp.mcp.entity.IamApp;
import com.corp.mcp.entity.IamUser;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.McpBundleService;
import com.corp.mcp.service.UserSessionContext;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * REST API & Streamable HTTP Aggregated Gateway for Enterprise Virtual Aggregated MCP (vMCP / Role Bundle):
 * - Console C12: CRUD, heterogeneous source catalog, conditional BPMN 2.0 publish, offline, Preview as User
 * - Portal: My Role Bundles 1-Click Setup & P02 duplicate-mount detection
 * - Gateway: POST /mcp/bundle/{bundleCode} (JSON-RPC 2.0 with DIRECT & DYNAMIC_SEARCH Tool Search)
 */
@RestController
public class McpBundleController {

    private final McpBundleService bundleService;
    private final IamMemoryStore iam;
    private final UserSessionContext sessionContext;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.corp.mcp.service.ha.ClusterHaService clusterHaService;

    public McpBundleController(McpBundleService bundleService,
                               IamMemoryStore iam,
                               UserSessionContext sessionContext) {
        this.bundleService = bundleService;
        this.iam = iam;
        this.sessionContext = sessionContext;
    }

    // ==================== CONSOLE C12 APIs ====================

    @GetMapping("/api/v1/console/bundles")
    public ResponseEntity<?> listConsoleBundles(@RequestParam(required = false) String keyword,
                                                @RequestParam(required = false) String status,
                                                @RequestParam(required = false) String exposureMode) {
        if (!hasC12Access()) return forbidden("RBAC 拦截：当前账号无权访问「岗位能力包 (vMCP)」");
        return ResponseEntity.ok(bundleService.listConsoleBundles(keyword, status, exposureMode));
    }

    @GetMapping("/api/v1/console/bundles/sources")
    public ResponseEntity<?> listSources() {
        if (!hasC12Access()) return forbidden("RBAC 拦截：当前账号无权访问「岗位能力包 (vMCP)」");
        return ResponseEntity.ok(bundleService.listAvailableSources());
    }

    @GetMapping("/api/v1/console/bundles/{bundleCode}")
    public ResponseEntity<?> getBundleDetail(@PathVariable String bundleCode) {
        if (!hasC12Access()) return forbidden("RBAC 拦截：当前账号无权访问「岗位能力包 (vMCP)」");
        Map<String, Object> detail = bundleService.getBundleDetail(bundleCode);
        if (detail == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "岗位能力包不存在"));
        return ResponseEntity.ok(detail);
    }

    @PostMapping("/api/v1/console/bundles")
    public ResponseEntity<?> createBundle(@RequestBody Map<String, Object> body) {
        if (!hasC12Write()) return forbidden("RBAC 拦截：当前角色仅有只读权限，禁止新建岗位能力包");
        try {
            return ResponseEntity.ok(bundleService.saveBundle(body, false, null, currentUserId(), currentUserName()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PutMapping("/api/v1/console/bundles/{bundleCode}")
    public ResponseEntity<?> updateBundle(@PathVariable String bundleCode, @RequestBody Map<String, Object> body) {
        if (!hasC12Write()) return forbidden("RBAC 拦截：当前角色仅有只读权限，禁止编辑岗位能力包");
        try {
            return ResponseEntity.ok(bundleService.saveBundle(body, true, bundleCode, currentUserId(), currentUserName()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/api/v1/console/bundles/{bundleCode}/publish")
    public ResponseEntity<?> publishBundle(@PathVariable String bundleCode,
                                           @RequestBody(required = false) Map<String, Object> body) {
        if (!hasC12Write()) return forbidden("RBAC 拦截：当前角色无权发布岗位能力包");
        boolean forceWf = body != null && Boolean.parseBoolean(String.valueOf(body.getOrDefault("forceWorkflow", false)));
        try {
            return ResponseEntity.ok(bundleService.publishBundle(bundleCode, forceWf, currentUserId(), currentUserName(), currentOrgCode()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/api/v1/console/bundles/{bundleCode}/offline")
    public ResponseEntity<?> offlineBundle(@PathVariable String bundleCode) {
        if (!hasC12Write()) return forbidden("RBAC 拦截：当前角色无权下架岗位能力包");
        try {
            return ResponseEntity.ok(bundleService.offlineBundle(bundleCode, currentUserId(), currentUserName()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/api/v1/console/bundles/{bundleCode}")
    public ResponseEntity<?> deleteBundle(@PathVariable String bundleCode) {
        if (!hasC12Write()) return forbidden("RBAC 拦截：当前角色无权删除岗位能力包");
        try {
            bundleService.deleteBundle(bundleCode, currentUserId(), currentUserName());
            return ResponseEntity.ok(Map.of("ok", true, "message", "岗位能力包已删除"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/api/v1/console/bundles/{bundleCode}/preview")
    public ResponseEntity<?> previewAsUser(@PathVariable String bundleCode,
                                           @RequestBody(required = false) Map<String, Object> body) {
        if (!hasC12Access()) return forbidden("RBAC 拦截：当前账号无权预览岗位能力包");
        String targetUserId = body != null && body.get("userId") != null ? String.valueOf(body.get("userId")) : currentUserId();
        String sampleQuery = body != null && body.get("query") != null ? String.valueOf(body.get("query")) : "查询";
        try {
            return ResponseEntity.ok(bundleService.previewAsUser(bundleCode, targetUserId, sampleQuery));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    // ==================== PORTAL EMPLOYEE APIs ====================

    @GetMapping("/api/v1/portal/bundles")
    public ResponseEntity<?> listMyPortalBundles(HttpServletRequest req) {
        Map<String, Object> user = findCurrentUserFull();
        String origin = req.getScheme() + "://" + req.getServerName()
                + ((req.getServerPort() == 80 || req.getServerPort() == 443) ? "" : ":" + req.getServerPort());
        List<Map<String, Object>> bundles = bundleService.listPortalBundlesForUser(user, origin);
        return ResponseEntity.ok(Map.of(
                "user", Map.of(
                        "userId", currentUserId(),
                        "name", currentUserName(),
                        "orgName", user != null ? String.valueOf(user.getOrDefault("orgName", "")) : "",
                        "roles", user != null ? user.getOrDefault("roles", List.of()) : List.of()
                ),
                "items", bundles
        ));
    }

    @GetMapping("/api/v1/portal/bundles/covered-by/{mcpCode}")
    public ResponseEntity<?> checkCoveredByBundle(@PathVariable String mcpCode) {
        Map<String, Object> user = findCurrentUserFull();
        List<Map<String, Object>> bundles = bundleService.findBundlesCoveringMcp(mcpCode, user);
        return ResponseEntity.ok(Map.of("covered", !bundles.isEmpty(), "bundles", bundles));
    }

    // ==================== AGGREGATED STREAMABLE HTTP GATEWAY (/mcp/bundle/{bundleCode}) ====================

    @PostMapping("/mcp/bundle/{bundleCode}")
    public ResponseEntity<?> bundleGatewayRpc(@PathVariable String bundleCode,
                                              @RequestHeader(value = "Authorization", required = false) String authHeader,
                                              @RequestBody Map<String, Object> rpc) {
        Object id = rpc.get("id");
        String method = String.valueOf(rpc.getOrDefault("method", ""));
        boolean isNotification = method.startsWith("notifications/") || (id == null && !method.isBlank());

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                    "jsonrpc", "2.0", "id", id != null ? id : 0,
                    "error", Map.of("code", -32001, "message", "缺少 Authorization Bearer 密钥（请使用个人 PAT ih_pat_* 或企业应用密钥 app_live_*）")
            ));
        }

        String bearer = authHeader.substring(7).trim();
        Map<String, Object> authUser = null;
        String callerLabel = null;
        boolean expiredGrace = false;

        if (bearer.startsWith("ih_pat_")) {
            Map<String, Object> patUser = iam.findUserByActivePat(bearer);
            if (patUser != null) {
                authUser = patUser;
                callerLabel = String.valueOf(patUser.getOrDefault("name", patUser.get("userId"))) + " (PAT)";
            } else {
                // Check if expired grace token
                for (IamUser u : iam.listUserEntities()) {
                    if (bearer.equals(u.getPatGraceOldToken()) && !iam.isGraceTimeActive(u.getPatGraceExpireAt())) {
                        expiredGrace = true;
                        break;
                    }
                }
            }
        } else if (bearer.startsWith("app_live_")) {
            for (IamApp app : iam.listAppEntities()) {
                boolean prim = bearer.equals(app.getApiKey());
                boolean gr = !prim && bearer.equals(app.getGraceOldKey());
                if (prim || gr) {
                    if (gr && !iam.isGraceTimeActive(app.getGraceExpireAt())) {
                        expiredGrace = true;
                    } else {
                        callerLabel = app.getAppName() + " (" + app.getAppCode() + ")";
                    }
                    break;
                }
            }
        }

        if (callerLabel == null) {
            String msg = expiredGrace
                    ? "旧密钥双活过渡期已失效，请切换至轮换后的新密钥"
                    : "无效的岗位能力包访问密钥（请使用有效的个人 PAT ih_pat_* 或企业应用密钥 app_live_*）";
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                    "jsonrpc", "2.0", "id", id != null ? id : 0,
                    "error", Map.of("code", -32001, "message", msg)
            ));
        }

        if (isNotification) {
            return ResponseEntity.accepted().build();
        }

        if (clusterHaService != null) {
            var rl = clusterHaService.checkGatewayRateLimit("bundle:" + bundleCode + ":" + callerLabel);
            if (!rl.allowed()) {
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                        .header("Retry-After", String.valueOf(Math.max(1L, (rl.retryAfterMs() + 999) / 1000)))
                        .body(Map.of(
                                "jsonrpc", "2.0", "id", id != null ? id : 0,
                                "error", Map.of("code", -32029, "message",
                                        "网关限流拦截（" + rl.mode() + "）：超出 QPS 阈值 " + rl.limit() + "，请稍后重试")
                        ));
            }
        }

        Map<String, Object> res = bundleService.handleGatewayRpc(bundleCode, rpc, authUser, callerLabel);
        int status = res.get("httpStatus") instanceof Number n ? n.intValue() : 200;
        if (status == 202) return ResponseEntity.accepted().build();
        return ResponseEntity.status(status).body(res.get("body"));
    }

    // ==================== AUTH HELPERS ====================

    private boolean hasC12Access() {
        return sessionContext.hasPermission(iam, "C12");
    }

    private boolean hasC12Write() {
        return sessionContext.hasWritePermission(iam, "C12");
    }

    private String currentUserId() { return sessionContext.getCurrentUserId(iam); }
    private String currentUserName() { return sessionContext.getCurrentUserName(iam); }
    private String currentOrgCode() {
        Map<String, Object> u = sessionContext.getCurrentUser(iam.currentUser);
        return u != null && u.get("orgCode") != null ? String.valueOf(u.get("orgCode")) : "00601";
    }

    private Map<String, Object> findCurrentUserFull() {
        String uid = currentUserId();
        Map<String, Object> base = iam.listUsers().stream()
                .filter(u -> uid.equals(u.get("userId")))
                .findFirst().orElse(null);
        Map<String, Object> out = base != null ? new LinkedHashMap<>(base) : new LinkedHashMap<>();
        for (IamUser eu : iam.listUserEntities()) {
            if (uid.equals(eu.getUserId())) {
                out.put("personalPat", eu.getPatToken() != null ? eu.getPatToken() : "");
                break;
            }
        }
        return out;
    }

    private ResponseEntity<?> forbidden(String msg) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "FORBIDDEN", "message", msg));
    }
}
