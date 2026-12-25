package com.corp.mcp.controller;

import com.corp.mcp.service.AssetVersionService;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.UserSessionContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/v1/console/assets/{type}/{code}/versions")
public class AssetVersionController {
    private final AssetVersionService versionService;
    private final IamMemoryStore iam;
    private final UserSessionContext sessionContext;

    public AssetVersionController(AssetVersionService versionService,
                                  IamMemoryStore iam,
                                  UserSessionContext sessionContext) {
        this.versionService = versionService;
        this.iam = iam;
        this.sessionContext = sessionContext;
    }

    private boolean canManage() {
        return sessionContext.hasAnyRole(iam, "PLATFORM_ADMIN", "ORG_ADMIN", "PROVIDER", "OPS_VERIFIER");
    }

    @GetMapping
    public ResponseEntity<?> list(@PathVariable String type, @PathVariable String code) {
        Map<String, Object> data = versionService.getWorkbenchData(type, code);
        if (data == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "资产不存在"));
        return ResponseEntity.ok(data);
    }

    @PostMapping("/draft")
    public ResponseEntity<?> createDraft(@PathVariable String type, @PathVariable String code,
                                         @RequestBody(required = false) Map<String, Object> body) {
        if (!canManage()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权创建新版本草稿"));
        }
        try {
            String ver = body != null && body.get("version") != null ? String.valueOf(body.get("version")) : "";
            String changelog = body != null && body.get("changelog") != null ? String.valueOf(body.get("changelog")) : "";
            Map<String, Object> draft = versionService.createDraftVersion(
                    type, code, ver, changelog, sessionContext.getCurrentUserName(iam));
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("version", draft, "message", "已基于当前线上版本创建设计中版本 " + draft.get("version")));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        }
    }

    @PutMapping("/{ver}")
    public ResponseEntity<?> updateDraft(@PathVariable String type, @PathVariable String code,
                                         @PathVariable String ver, @RequestBody Map<String, Object> body) {
        if (!canManage()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权编辑版本草稿"));
        }
        try {
            Map<String, Object> updated = versionService.updateDraftVersion(
                    type, code, ver, body, sessionContext.getCurrentUserName(iam));
            return ResponseEntity.ok(Map.of("version", updated, "message", "草稿版本 " + ver + " 已保存"));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/{ver}")
    public ResponseEntity<?> deleteDraft(@PathVariable String type, @PathVariable String code, @PathVariable String ver) {
        if (!canManage()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权删除版本草稿"));
        }
        try {
            versionService.deleteDraftVersion(type, code, ver);
            return ResponseEntity.ok(Map.of("message", "已删除草稿版本 " + ver));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/{ver}/submit")
    public ResponseEntity<?> submit(@PathVariable String type, @PathVariable String code, @PathVariable String ver) {
        if (!canManage()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权提交版本审批"));
        }
        try {
            Map<String, Object> res = versionService.submitDraftForApproval(
                    type, code, ver, sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam));
            return ResponseEntity.ok(res);
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/{ver}/rollback")
    public ResponseEntity<?> rollback(@PathVariable String type, @PathVariable String code, @PathVariable String ver) {
        if (!sessionContext.hasAnyRole(iam, "PLATFORM_ADMIN", "ORG_ADMIN", "OPS_VERIFIER")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：仅平台/机构管理员或运维验证员可执行版本直接回切"));
        }
        try {
            Map<String, Object> res = versionService.rollbackToVersion(
                    type, code, ver, sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam));
            return ResponseEntity.ok(res);
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/diff")
    public ResponseEntity<?> diff(@PathVariable String type, @PathVariable String code,
                                  @RequestParam(required = false) String from,
                                  @RequestParam(required = false) String to) {
        return ResponseEntity.ok(versionService.diffVersions(type, code, from, to));
    }
}
