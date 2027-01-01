package com.corp.mcp.controller;

import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.NacosSyncService;
import com.corp.mcp.service.UserSessionContext;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/v1/console/nacos")
public class NacosSyncController {
    private final NacosSyncService nacosService;
    private final IamMemoryStore iam;
    private final UserSessionContext sessionContext;

    public NacosSyncController(NacosSyncService nacosService,
                               IamMemoryStore iam,
                               UserSessionContext sessionContext) {
        this.nacosService = nacosService;
        this.iam = iam;
        this.sessionContext = sessionContext;
    }

    private boolean canRead() {
        return sessionContext.hasPermission(iam, "C03");
    }

    private boolean canWrite() {
        return sessionContext.hasWritePermission(iam, "C03");
    }

    @GetMapping("/registries")
    public ResponseEntity<?> overview() {
        if (!canRead()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权查看 Nacos 双向同步配置"));
        return ResponseEntity.ok(nacosService.overview());
    }

    @PostMapping("/registries")
    public ResponseEntity<?> create(@RequestBody Map<String, Object> body) {
        if (!canWrite()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权新增 Nacos 注册中心"));
        try {
            return ResponseEntity.status(HttpStatus.CREATED).body(nacosService.saveRegistry(
                    body, sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam)));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PutMapping("/registries/{id}")
    public ResponseEntity<?> update(@PathVariable String id, @RequestBody Map<String, Object> body) {
        if (!canWrite()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权编辑 Nacos 注册中心"));
        try {
            body.put("id", id);
            return ResponseEntity.ok(nacosService.saveRegistry(
                    body, sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam)));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/registries/{id}")
    public ResponseEntity<?> delete(@PathVariable String id) {
        if (!canWrite()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权删除 Nacos 注册中心"));
        try {
            nacosService.deleteRegistry(id, sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam));
            return ResponseEntity.ok(Map.of("deleted", true));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/registries/{id}/test")
    public ResponseEntity<?> test(@PathVariable String id) {
        if (!canRead()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权测试 Nacos 连通性"));
        try {
            return ResponseEntity.ok(nacosService.testRegistry(id));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/registries/{id}/discover")
    public ResponseEntity<?> discover(@PathVariable String id, @RequestBody(required = false) Map<String, Object> body) {
        if (!canWrite()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权拉取 Nacos 服务目录"));
        boolean allowFallback = body == null || !Boolean.FALSE.equals(body.get("allowCatalogFallback"));
        try {
            return ResponseEntity.ok(nacosService.discoverServices(id, allowFallback, sessionContext.getCurrentUserName(iam)));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/registries/{id}/wrap-mcp")
    public ResponseEntity<?> wrapMcp(@PathVariable String id, @RequestBody Map<String, Object> body) {
        if (!canWrite()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权将 Nacos 服务封装为 MCP"));
        try {
            return ResponseEntity.status(HttpStatus.CREATED).body(nacosService.wrapServiceToMcp(
                    id, body, sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam)));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @SuppressWarnings("unchecked")
    @PostMapping("/registries/{id}/push-ai-registry")
    public ResponseEntity<?> pushAiRegistry(@PathVariable String id, @RequestBody(required = false) Map<String, Object> body, HttpServletRequest req) {
        if (!canWrite()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权反向推送至 Nacos AI Registry"));
        String assetType = body != null && body.get("assetType") != null ? String.valueOf(body.get("assetType")) : "ALL";
        List<String> codes = body != null && body.get("assetCodes") instanceof List<?> list
                ? list.stream().map(String::valueOf).toList() : List.of();
        try {
            return ResponseEntity.ok(nacosService.pushAssetsToNacos(
                    id, assetType, codes, resolveOrigin(req),
                    sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam)));
        } catch (IllegalStateException | SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/preview/{assetType}/{assetCode}")
    public ResponseEntity<?> previewPayload(@PathVariable String assetType, @PathVariable String assetCode,
                                            @RequestParam(required = false, defaultValue = "INTELLIHUB_AI_REGISTRY") String group,
                                            @RequestParam(required = false, defaultValue = "public") String namespaceId,
                                            HttpServletRequest req) {
        if (!canRead()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权预览 Nacos AI Registry 报文"));
        try {
            return ResponseEntity.ok(nacosService.buildAiRegistryPayload(assetType, assetCode, group, namespaceId, resolveOrigin(req)));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    private String resolveOrigin(HttpServletRequest req) {
        if (req == null) return "http://127.0.0.1:8080";
        String scheme = req.getScheme() != null ? req.getScheme() : "http";
        String host = req.getServerName() != null ? req.getServerName() : "127.0.0.1";
        int port = req.getServerPort();
        boolean def = ("http".equalsIgnoreCase(scheme) && port == 80) || ("https".equalsIgnoreCase(scheme) && port == 443) || port <= 0;
        return scheme + "://" + host + (def ? "" : (":" + port));
    }
}
