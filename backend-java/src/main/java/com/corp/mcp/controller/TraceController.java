package com.corp.mcp.controller;

import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.TraceService;
import com.corp.mcp.service.UserSessionContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;

/**
 * Distributed Full-Chain Trace Waterfall & Risk/Latency Analytics Controller (v4.8).
 * Guarded by Audit Center (C06) RBAC permission and organization dataScope.
 */
@RestController
@RequestMapping("/api/v1/console/traces")
public class TraceController {

    private final TraceService traceService;
    private final IamMemoryStore iam;
    private final UserSessionContext sessionContext;

    public TraceController(TraceService traceService, IamMemoryStore iam, UserSessionContext sessionContext) {
        this.traceService = traceService;
        this.iam = iam;
        this.sessionContext = sessionContext;
    }

    private Set<String> resolveAllowedOrgs() {
        return sessionContext.isFullDataScope(iam) ? Set.of() : sessionContext.getAllowedOrgCodes(iam);
    }

    @GetMapping
    public ResponseEntity<?> list(
            @RequestParam(required = false, defaultValue = "") String q,
            @RequestParam(required = false, defaultValue = "ALL") String rootType,
            @RequestParam(required = false, defaultValue = "ALL") String status,
            @RequestParam(required = false, defaultValue = "false") boolean securityOnly,
            @RequestParam(required = false, defaultValue = "168") int hours,
            @RequestParam(required = false, defaultValue = "1") int page,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        if (!sessionContext.hasPermission(iam, "C06")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权查看全链路 Trace 追踪数据"));
        }
        return ResponseEntity.ok(traceService.listTraces(q, rootType, status, securityOnly, hours, page, pageSize, resolveAllowedOrgs()));
    }

    @GetMapping("/analytics")
    public ResponseEntity<?> analytics(@RequestParam(required = false, defaultValue = "168") int hours) {
        if (!sessionContext.hasPermission(iam, "C06")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权查看性能与安全风险画像"));
        }
        return ResponseEntity.ok(traceService.getAnalytics(hours, resolveAllowedOrgs()));
    }

    @GetMapping("/{traceId}")
    public ResponseEntity<?> detail(@PathVariable String traceId) {
        if (!sessionContext.hasPermission(iam, "C06")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权查看全链路 Trace 瀑布流详情"));
        }
        try {
            return ResponseEntity.ok(traceService.getTraceDetail(traceId, resolveAllowedOrgs()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", e.getMessage()));
        }
    }
}
