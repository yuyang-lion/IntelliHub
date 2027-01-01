package com.corp.mcp.controller;

import com.corp.mcp.entity.IamUser;
import com.corp.mcp.entity.ImNotifyLog;
import com.corp.mcp.mapper.NacosRegistryConfigMapper;
import com.corp.mcp.mapper.SiemExportSinkMapper;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.ImWebhookService;
import com.corp.mcp.service.UserSessionContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
public class ImWebhookController {
    private final ImWebhookService imWebhookService;
    private final IamMemoryStore iam;
    private final UserSessionContext sessionContext;

    @Autowired(required = false)
    private NacosRegistryConfigMapper nacosRegistryConfigMapper;

    @Autowired(required = false)
    private SiemExportSinkMapper siemExportSinkMapper;

    public ImWebhookController(ImWebhookService imWebhookService,
                               IamMemoryStore iam,
                               UserSessionContext sessionContext) {
        this.imWebhookService = imWebhookService;
        this.iam = iam;
        this.sessionContext = sessionContext;
    }

    private boolean canReadConnectors() {
        return sessionContext.hasPermission(iam, "C14") || sessionContext.hasPermission(iam, "C07");
    }

    private boolean canWriteConnectors() {
        return sessionContext.hasWritePermission(iam, "C14") || sessionContext.hasWritePermission(iam, "C07");
    }

    @GetMapping({"/api/v1/channel-connectors", "/api/v1/workflows/im-channels"})
    public ResponseEntity<?> listChannels(@RequestParam(required = false) String region,
                                          @RequestParam(required = false) Boolean includeEcosystem) {
        if (!canReadConnectors()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权查看渠道连接器配置"));
        }
        List<Map<String, Object>> items = new ArrayList<>(imWebhookService.listChannels(region));
        long installedCount = items.stream().filter(m -> Boolean.TRUE.equals(m.get("installed"))).count();
        long enabledCount = items.stream().filter(m -> Boolean.TRUE.equals(m.get("enabled"))).count();
        long globalCount = items.stream().filter(m -> "GLOBAL".equals(m.get("region"))).count();
        long domesticCount = items.stream().filter(m -> "DOMESTIC".equals(m.get("region"))).count();

        List<Map<String, Object>> ecosystem = new ArrayList<>();
        if (Boolean.TRUE.equals(includeEcosystem)) {
            long nacosCount = 0;
            try { if (nacosRegistryConfigMapper != null) nacosCount = nacosRegistryConfigMapper.selectCount(null); } catch (Exception ignored) {}
            Map<String, Object> nacosCard = new LinkedHashMap<>();
            nacosCard.put("id", "eco_nacos");
            nacosCard.put("platform", "NACOS");
            nacosCard.put("category", "REGISTRY");
            nacosCard.put("name", "Nacos");
            nacosCard.put("description", "双向同步微服务接口与注册目录");
            nacosCard.put("builtin", true);
            nacosCard.put("installed", nacosCount > 0);
            nacosCard.put("enabled", nacosCount > 0);
            nacosCard.put("externalRoute", "/console/c03");
            ecosystem.add(nacosCard);

            long siemCount = 0;
            try { if (siemExportSinkMapper != null) siemCount = siemExportSinkMapper.selectCount(null); } catch (Exception ignored) {}
            Map<String, Object> siemCard = new LinkedHashMap<>();
            siemCard.put("id", "eco_siem");
            siemCard.put("platform", "SIEM");
            siemCard.put("category", "SIEM");
            siemCard.put("name", "SIEM / OTLP");
            siemCard.put("description", "实时外推安全告警与全链路审计日志");
            siemCard.put("builtin", true);
            siemCard.put("installed", siemCount > 0);
            siemCard.put("enabled", siemCount > 0);
            siemCard.put("externalRoute", "/console/c06");
            ecosystem.add(siemCard);
        }

        return ResponseEntity.ok(Map.of(
                "items", items,
                "ecosystem", ecosystem,
                "summary", Map.of(
                        "total", items.size(),
                        "installed", installedCount,
                        "enabled", enabledCount,
                        "global", globalCount,
                        "domestic", domesticCount
                )
        ));
    }

    @PostMapping({"/api/v1/channel-connectors", "/api/v1/workflows/im-channels"})
    public ResponseEntity<?> createChannel(@RequestBody Map<String, Object> body) {
        return saveChannelInternal(body.get("id") != null ? String.valueOf(body.get("id")) : null, body);
    }

    @PutMapping({"/api/v1/channel-connectors/{id}", "/api/v1/workflows/im-channels/{id}"})
    public ResponseEntity<?> updateChannel(@PathVariable String id, @RequestBody Map<String, Object> body) {
        return saveChannelInternal(id, body);
    }

    @DeleteMapping("/api/v1/channel-connectors/{id}")
    public ResponseEntity<?> deleteChannel(@PathVariable String id) {
        if (!canWriteConnectors()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权删除渠道连接器"));
        }
        try {
            imWebhookService.deleteChannel(id, sessionContext.getCurrentUserName(iam));
            return ResponseEntity.ok(Map.of("deleted", true, "message", "自定义渠道连接器已删除"));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", ex.getMessage()));
        }
    }

    @PostMapping("/api/v1/channel-connectors/{id}/install")
    public ResponseEntity<?> installChannel(@PathVariable String id) {
        if (!canWriteConnectors()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权安装渠道连接器"));
        }
        try {
            Map<String, Object> saved = imWebhookService.installChannel(id, sessionContext.getCurrentUserName(iam));
            return ResponseEntity.ok(Map.of("channel", saved, "message", "连接器已安装，请填写连接凭证"));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", ex.getMessage()));
        }
    }

    @PostMapping("/api/v1/channel-connectors/{id}/uninstall")
    public ResponseEntity<?> uninstallChannel(@PathVariable String id) {
        if (!canWriteConnectors()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权卸载渠道连接器"));
        }
        try {
            Map<String, Object> saved = imWebhookService.uninstallChannel(id, sessionContext.getCurrentUserName(iam));
            return ResponseEntity.ok(Map.of("channel", saved, "message", "连接器已卸载"));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", ex.getMessage()));
        }
    }

    @PostMapping("/api/v1/channel-connectors/{id}/toggle")
    public ResponseEntity<?> toggleChannel(@PathVariable String id, @RequestBody Map<String, Object> body) {
        if (!canWriteConnectors()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权切换渠道连接器状态"));
        }
        try {
            boolean enabled = Boolean.TRUE.equals(body.get("enabled"));
            Map<String, Object> saved = imWebhookService.toggleChannel(id, enabled, sessionContext.getCurrentUserName(iam));
            return ResponseEntity.ok(Map.of("channel", saved, "message", enabled ? "已启用连接器" : "已停用连接器"));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", ex.getMessage()));
        }
    }

    private ResponseEntity<?> saveChannelInternal(String id, Map<String, Object> body) {
        if (!canWriteConnectors()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权编辑渠道连接器"));
        }
        try {
            String actor = sessionContext.getCurrentUserName(iam);
            Map<String, Object> saved = imWebhookService.upsertChannel(id, body, actor);
            return ResponseEntity.ok(Map.of("channel", saved, "message", "渠道连接器已保存"));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of(
                    "error", "SSRF_EGRESS_BLOCKED",
                    "message", ex.getMessage().replace("SSRF_EGRESS_BLOCKED:", "")
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", ex.getMessage()));
        }
    }

    @PostMapping("/api/v1/channel-connectors/test-draft")
    public ResponseEntity<?> testDraft(@RequestBody Map<String, Object> body) {
        if (!canWriteConnectors()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权测试渠道连接器"));
        }
        boolean dryRun = Boolean.TRUE.equals(body.get("dryRun"));
        try {
            ImNotifyLog log = imWebhookService.testDraft(body, dryRun);
            return buildTestResponse(log);
        } catch (SecurityException ex) {
            return ResponseEntity.ok(Map.of(
                    "ok", false,
                    "error", "SSRF_EGRESS_BLOCKED",
                    "message", ex.getMessage().replace("SSRF_EGRESS_BLOCKED:", "")
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.ok(Map.of("ok", false, "message", ex.getMessage()));
        }
    }

    @PostMapping({"/api/v1/channel-connectors/{id}/test", "/api/v1/workflows/im-channels/{id}/test"})
    public ResponseEntity<?> testChannel(@PathVariable String id, @RequestBody(required = false) Map<String, Object> body) {
        if (!canWriteConnectors()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权测试渠道连接器"));
        }
        // Default to REAL connectivity test (dryRun=false); SIMULATED only when caller explicitly requests dryRun=true
        boolean dryRun = body != null && Boolean.TRUE.equals(body.get("dryRun"));
        String orderNo = body != null && body.get("orderNo") != null ? String.valueOf(body.get("orderNo")) : "MNC772104";
        try {
            ImNotifyLog log = imWebhookService.sendTest(id, dryRun, orderNo);
            return buildTestResponse(log);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", ex.getMessage()));
        }
    }

    private ResponseEntity<?> buildTestResponse(ImNotifyLog log) {
        boolean ok = "SENT".equals(log.getDeliveryStatus()) || "SIMULATED".equals(log.getDeliveryStatus());
        String msg = "SENT".equals(log.getDeliveryStatus())
                ? "已连通 · " + log.getLatencyMs() + "ms"
                : ("SIMULATED".equals(log.getDeliveryStatus())
                ? "演练校验通过（未真实外发）"
                : (log.getErrorMessage() != null && !log.getErrorMessage().isBlank() ? log.getErrorMessage() : "连接失败"));
        return ResponseEntity.ok(Map.of("ok", ok, "log", log, "message", msg));
    }

    @GetMapping({"/api/v1/channel-connectors/logs", "/api/v1/workflows/im-notify-logs"})
    public ResponseEntity<?> listNotifyLogs(@RequestParam(required = false) String platform,
                                            @RequestParam(required = false) String orderNo,
                                            @RequestParam(defaultValue = "50") int limit) {
        if (!canReadConnectors()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权查看连接器推送日志"));
        }
        List<ImNotifyLog> logs = imWebhookService.listLogs(platform, orderNo, limit);
        return ResponseEntity.ok(Map.of("items", logs, "total", logs.size()));
    }

    @GetMapping("/api/v1/portal/process-center/im-pref")
    public Map<String, Object> getUserImPref() {
        String uid = sessionContext.getCurrentUserId(iam);
        IamUser u = iam.findUserEntity(uid);
        String defaultEmail = u != null && u.getEmail() != null ? u.getEmail() : (uid + "@corp.internal");
        return Map.of("pref", imWebhookService.getUserPref(uid, defaultEmail));
    }

    @PutMapping("/api/v1/portal/process-center/im-pref")
    public Map<String, Object> saveUserImPref(@RequestBody Map<String, Object> body) {
        String uid = sessionContext.getCurrentUserId(iam);
        IamUser u = iam.findUserEntity(uid);
        String defaultEmail = u != null && u.getEmail() != null ? u.getEmail() : (uid + "@corp.internal");
        Map<String, Object> saved = imWebhookService.saveUserPref(uid, body, defaultEmail);
        return Map.of("pref", saved, "message", "个人 IM 待办提醒偏好已保存");
    }
}
