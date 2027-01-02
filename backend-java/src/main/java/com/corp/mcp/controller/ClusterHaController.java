package com.corp.mcp.controller;

import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.SysAuditLogService;
import com.corp.mcp.service.UserSessionContext;
import com.corp.mcp.service.ha.ClusterHaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Kubernetes Health Probes & Distributed HA Cluster Observability Controller (v5.0.0).
 * - Public probes: GET /api/v1/health/live (200 UP), GET /api/v1/health/ready (200 READY / 503 NOT_READY)
 * - Console HA endpoints (RBAC C15): overview, probes detail, rate-limit verification,
 *   Pub/Sub broadcast verification, and Helm / Docker Compose HA manifest generation.
 */
@RestController
@RequestMapping("/api/v1")
public class ClusterHaController {

    private final ClusterHaService haService;
    private final IamMemoryStore iam;
    private final UserSessionContext sessionContext;

    @Autowired(required = false)
    private SysAuditLogService sysAudit;

    public ClusterHaController(ClusterHaService haService,
                               IamMemoryStore iam,
                               UserSessionContext sessionContext) {
        this.haService = haService;
        this.iam = iam;
        this.sessionContext = sessionContext;
    }

    private boolean canRead() {
        return sessionContext.hasPermission(iam, "C15") || sessionContext.hasPermission(iam, "C06");
    }

    private boolean canOperate() {
        return sessionContext.hasWritePermission(iam, "C15") || sessionContext.hasWritePermission(iam, "I04");
    }

    // ==================== Public Kubernetes Probes ====================

    @GetMapping("/health/live")
    public ResponseEntity<Map<String, Object>> liveness() {
        return ResponseEntity.ok(haService.evaluateLiveness());
    }

    @GetMapping("/health/ready")
    public ResponseEntity<Map<String, Object>> readiness() {
        Map<String, Object> body = haService.evaluateReadiness();
        boolean ready = Boolean.TRUE.equals(body.get("ready"));
        return ResponseEntity.status(ready ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE).body(body);
    }

    // ==================== Console HA Observability & Diagnostics (C15) ====================

    @GetMapping("/console/ha/overview")
    public ResponseEntity<?> overview() {
        if (!canRead()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「集群高可用与运行态」查看权限"));
        }
        Map<String, Object> data = haService.getClusterOverview();
        data.put("canOperate", canOperate());
        return ResponseEntity.ok(data);
    }

    @GetMapping("/console/ha/probes")
    public ResponseEntity<?> probes() {
        if (!canRead()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「集群高可用与运行态」查看权限"));
        }
        return ResponseEntity.ok(Map.of(
                "liveness", haService.evaluateLiveness(),
                "readiness", haService.evaluateReadiness()
        ));
    }

    @PostMapping("/console/ha/verify-ratelimit")
    public ResponseEntity<?> verifyRateLimit(@RequestBody(required = false) Map<String, Object> body) {
        if (!canOperate()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：仅管理员或运维角色可执行限流压测验证"));
        }
        int burst = parseInt(body != null ? body.get("burstCount") : null, 15);
        int limit = parseInt(body != null ? body.get("limitPerWindow") : null, 10);
        Map<String, Object> res = haService.runRateLimitVerification(burst, limit);
        if (sysAudit != null) {
            sysAudit.record("OPERATION", "CLUSTER_HA", "VERIFY_RATELIMIT", "CLUSTER", haService.getInstanceId(),
                    "网关限流自检", String.valueOf(res.get("message")), null, res, "LOW", "SUCCESS", "");
        }
        return ResponseEntity.ok(res);
    }

    @PostMapping("/console/ha/verify-broadcast")
    public ResponseEntity<?> verifyBroadcast(@RequestBody(required = false) Map<String, Object> body) {
        if (!canOperate()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：仅管理员或运维角色可执行缓存广播验证"));
        }
        String scope = body != null && body.get("scope") != null ? String.valueOf(body.get("scope")) : "HEALTH_CACHE";
        Map<String, Object> res = haService.runBroadcastVerification(scope);
        if (sysAudit != null) {
            sysAudit.record("OPERATION", "CLUSTER_HA", "VERIFY_BROADCAST", "CLUSTER", haService.getInstanceId(),
                    "缓存广播自检", String.valueOf(res.get("message")), null, res, "LOW", "SUCCESS", "");
        }
        return ResponseEntity.ok(res);
    }

    @PostMapping("/console/ha/generate-manifests")
    public ResponseEntity<?> generateManifests(@RequestBody(required = false) Map<String, Object> body) {
        if (!canRead()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「集群高可用与运行态」查看权限"));
        }
        return ResponseEntity.ok(haService.generateDeploymentManifests(body));
    }

    private static int parseInt(Object raw, int def) {
        if (raw == null) return def;
        try {
            return Integer.parseInt(String.valueOf(raw).trim());
        } catch (Exception e) {
            return def;
        }
    }
}
