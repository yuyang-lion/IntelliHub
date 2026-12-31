package com.corp.mcp.controller;

import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.RuntimeGuardService;
import com.corp.mcp.service.UserSessionContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/console/runtime-guard")
public class RuntimeGuardController {
    private final RuntimeGuardService guardService;
    private final IamMemoryStore iam;
    private final UserSessionContext sessionContext;

    public RuntimeGuardController(RuntimeGuardService guardService,
                                  IamMemoryStore iam,
                                  UserSessionContext sessionContext) {
        this.guardService = guardService;
        this.iam = iam;
        this.sessionContext = sessionContext;
    }

    private boolean canRead() {
        return sessionContext.hasPermission(iam, "C13");
    }

    private boolean canWrite() {
        return sessionContext.hasWritePermission(iam, "C13");
    }

    @GetMapping("/overview")
    public ResponseEntity<?> overview(@RequestParam(required = false) String keyword,
                                      @RequestParam(required = false) String driftStatus) {
        if (!canRead()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权访问运行时内容防护模块"));
        return ResponseEntity.ok(guardService.getOverview(keyword, driftStatus));
    }

    @PutMapping("/policy")
    public ResponseEntity<?> updatePolicy(@RequestBody Map<String, Object> body) {
        if (!canWrite()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权修改运行时内容防护全局策略"));
        return ResponseEntity.ok(guardService.updatePolicy(body,
                sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam)));
    }

    @PostMapping("/verify-all")
    public ResponseEntity<?> verifyAll() {
        if (!canWrite()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权执行全量契约巡检"));
        return ResponseEntity.ok(guardService.verifyAllContracts(
                sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam)));
    }

    @PostMapping("/verify/{mcpCode}")
    public ResponseEntity<?> verifyOne(@PathVariable String mcpCode) {
        if (!canWrite()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权执行契约巡检"));
        try {
            return ResponseEntity.ok(guardService.verifySingleContract(mcpCode,
                    sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/contracts/{mcpCode}/diff")
    public ResponseEntity<?> contractDiff(@PathVariable String mcpCode) {
        if (!canRead()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权查看契约变更 Diff"));
        try {
            return ResponseEntity.ok(guardService.getContractDiff(mcpCode));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/contracts/{mcpCode}/simulate-drift")
    public ResponseEntity<?> simulateDrift(@PathVariable String mcpCode) {
        if (!canWrite()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权触发契约投毒熔断演练"));
        try {
            return ResponseEntity.ok(guardService.simulateRugPullDrift(mcpCode,
                    sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/contracts/{mcpCode}/trust-baseline")
    public ResponseEntity<?> trustBaseline(@PathVariable String mcpCode) {
        if (!canWrite()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权信任新契约基线"));
        try {
            return ResponseEntity.ok(guardService.trustBaseline(mcpCode,
                    sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam)));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/contracts/{mcpCode}/restore-baseline")
    public ResponseEntity<?> restoreBaseline(@PathVariable String mcpCode) {
        if (!canWrite()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权恢复已审批安全基线"));
        try {
            return ResponseEntity.ok(guardService.restoreVerifiedBaseline(mcpCode,
                    sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/contracts/{mcpCode}/reapprove")
    public ResponseEntity<?> submitReapprove(@PathVariable String mcpCode,
                                             @RequestBody(required = false) Map<String, Object> body) {
        if (!canWrite()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权提交契约复审单"));
        try {
            String reason = body != null && body.get("reason") != null ? String.valueOf(body.get("reason")) : "";
            return ResponseEntity.ok(guardService.submitReapproveOrder(mcpCode,
                    sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam), reason));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/pii-rules")
    public ResponseEntity<?> listPiiRules() {
        if (!canRead()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权查看脱敏规则"));
        return ResponseEntity.ok(Map.of("items", guardService.listPiiRules()));
    }

    @PostMapping("/pii-rules")
    public ResponseEntity<?> createPiiRule(@RequestBody Map<String, Object> body) {
        if (!canWrite()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权新增脱敏规则"));
        try {
            return ResponseEntity.ok(guardService.savePiiRule(body,
                    sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", e.getMessage()));
        }
    }

    @PutMapping("/pii-rules/{id}")
    public ResponseEntity<?> updatePiiRule(@PathVariable String id, @RequestBody Map<String, Object> body) {
        if (!canWrite()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权编辑脱敏规则"));
        try {
            body.put("id", id);
            return ResponseEntity.ok(guardService.savePiiRule(body,
                    sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam)));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", e.getMessage()));
        }
    }

    @PutMapping("/pii-rules/{id}/toggle")
    public ResponseEntity<?> togglePiiRule(@PathVariable String id, @RequestBody Map<String, Object> body) {
        if (!canWrite()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权启停脱敏规则"));
        try {
            boolean enabled = Boolean.parseBoolean(String.valueOf(body.getOrDefault("enabled", true)));
            return ResponseEntity.ok(guardService.togglePiiRule(id, enabled,
                    sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam)));
        } catch (IllegalStateException | IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/pii-rules/{id}")
    public ResponseEntity<?> deletePiiRule(@PathVariable String id) {
        if (!canWrite()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权删除脱敏规则"));
        try {
            guardService.deletePiiRule(id,
                    sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam));
            return ResponseEntity.ok(Map.of("deleted", true));
        } catch (IllegalStateException | IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/simulate")
    public ResponseEntity<?> simulate(@RequestBody Map<String, Object> body) {
        if (!canRead()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权使用运行时安全演练台"));
        String sampleText = body.get("sampleText") != null ? String.valueOf(body.get("sampleText")) : "";
        String mode = body.get("mode") != null ? String.valueOf(body.get("mode")) : "ALL";
        return ResponseEntity.ok(guardService.simulateGuard(sampleText, mode));
    }
}
