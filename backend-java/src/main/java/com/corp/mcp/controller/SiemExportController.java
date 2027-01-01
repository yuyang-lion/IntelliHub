package com.corp.mcp.controller;

import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.SiemExportService;
import com.corp.mcp.service.UserSessionContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/console/audit/siem-sinks")
public class SiemExportController {
    private final SiemExportService siemService;
    private final IamMemoryStore iam;
    private final UserSessionContext sessionContext;

    public SiemExportController(SiemExportService siemService,
                                IamMemoryStore iam,
                                UserSessionContext sessionContext) {
        this.siemService = siemService;
        this.iam = iam;
        this.sessionContext = sessionContext;
    }

    @GetMapping
    public ResponseEntity<?> list() {
        if (!sessionContext.hasPermission(iam, "C06")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权查看 SIEM 日志外推通道"));
        }
        return ResponseEntity.ok(Map.of(
                "items", siemService.listSinks(),
                "queueStats", siemService.getQueueStats()
        ));
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody Map<String, Object> body) {
        if (!sessionContext.hasWritePermission(iam, "C06")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权新增 SIEM 日志外推通道"));
        }
        try {
            return ResponseEntity.ok(siemService.saveSink(body,
                    sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam)));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", e.getMessage()));
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable String id, @RequestBody Map<String, Object> body) {
        if (!sessionContext.hasWritePermission(iam, "C06")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权编辑 SIEM 日志外推通道"));
        }
        try {
            body.put("id", id);
            return ResponseEntity.ok(siemService.saveSink(body,
                    sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam)));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", e.getMessage()));
        }
    }

    @PutMapping("/{id}/toggle")
    public ResponseEntity<?> toggle(@PathVariable String id, @RequestBody Map<String, Object> body) {
        if (!sessionContext.hasWritePermission(iam, "C06")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权启停 SIEM 外推通道"));
        }
        try {
            boolean enabled = Boolean.parseBoolean(String.valueOf(body.getOrDefault("enabled", true)));
            return ResponseEntity.ok(siemService.toggleSink(id, enabled,
                    sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam)));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable String id) {
        if (!sessionContext.hasWritePermission(iam, "C06")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权删除 SIEM 外推通道"));
        }
        try {
            siemService.deleteSink(id, sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam));
            return ResponseEntity.ok(Map.of("deleted", true));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/{id}/test")
    public ResponseEntity<?> test(@PathVariable String id) {
        if (!sessionContext.hasWritePermission(iam, "C06")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "无权测试 SIEM 外推通道"));
        }
        try {
            return ResponseEntity.ok(siemService.testSink(id, sessionContext.getCurrentUserName(iam)));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        }
    }
}
