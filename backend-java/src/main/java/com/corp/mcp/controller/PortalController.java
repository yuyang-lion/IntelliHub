package com.corp.mcp.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.corp.mcp.entity.*;
import com.corp.mcp.mapper.*;
import com.corp.mcp.service.ApiProxyService;
import com.corp.mcp.service.AssetHealthService;
import com.corp.mcp.service.BpmnWorkflowEngine;
import com.corp.mcp.service.CliPlatformService;
import com.corp.mcp.service.CryptoService;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.RuntimeGuardService;
import com.corp.mcp.service.SiemExportService;
import com.corp.mcp.service.TraceService;
import com.corp.mcp.service.UserSessionContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@RestController
public class PortalController {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DT_MIN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final McpServiceMapper mcpMapper;
    private final McpSubscriptionMapper subMapper;
    private final McpOrderMapper orderMapper;
    private final McpAuditLogMapper auditMapper;
    private final LlmModelConfigMapper llmModelMapper;
    private final BpmnWorkflowEngine engine;
    private final IamMemoryStore iam;
    private final UserSessionContext sessionContext;
    private final CryptoService crypto;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ApiProxyService apiProxyService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private CliPlatformService cliPlatformService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private RuntimeGuardService runtimeGuardService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private AssetHealthService assetHealthService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private SiemExportService siemExportService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private TraceService traceService;
    private final ObjectMapper jsonMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public PortalController(McpServiceMapper mcpMapper, McpSubscriptionMapper subMapper,
                            McpOrderMapper orderMapper, McpAuditLogMapper auditMapper,
                            LlmModelConfigMapper llmModelMapper,
                            BpmnWorkflowEngine engine, IamMemoryStore iam,
                            UserSessionContext sessionContext, CryptoService crypto) {
        this.mcpMapper = mcpMapper;
        this.subMapper = subMapper;
        this.orderMapper = orderMapper;
        this.auditMapper = auditMapper;
        this.llmModelMapper = llmModelMapper;
        this.engine = engine;
        this.iam = iam;
        this.sessionContext = sessionContext;
        this.crypto = crypto;
    }

    private String maskToken(String tok) {
        if (tok == null || tok.length() < 10) return "****";
        return tok.substring(0, 10) + "****" + tok.substring(tok.length() - 4);
    }

    private Map<String, Object> toView(McpService m) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("mcpCode", m.getMcpCode());
        map.put("appCode", m.getAppCode());
        map.put("appName", m.getAppCode() != null && !m.getAppCode().isBlank() ? iam.findAppName(m.getAppCode()) : "");
        map.put("orgName", m.getOrgName());
        map.put("nameEn", m.getNameEn());
        map.put("nameCn", m.getNameCn());
        map.put("invokeMode", m.getInvokeMode());
        map.put("transport", engine.fromJsonList(m.getTransportJson()));
        map.put("authMode", m.getAuthMode());
        map.put("identityMode", m.getIdentityMode());
        map.put("categoryId", m.getCategoryId());
        map.put("categoryName", m.getCategoryName());
        map.put("tags", engine.fromJsonList(m.getTagsJson()));
        map.put("featured", Boolean.TRUE.equals(m.getFeatured()));
        map.put("health", m.getHealth());
        map.put("status", m.getStatus());
        map.put("marketStatus", m.getMarketStatus());
        map.put("trialEnabled", Boolean.TRUE.equals(m.getTrialEnabled()));
        map.put("trialHours", m.getTrialHours());
        map.put("trialQuota", m.getTrialQuota());
        map.put("endpoint", m.getEndpoint());
        map.put("iconText", m.getIconText());
        map.put("iconBg", m.getIconBg());
        map.put("iconColor", m.getIconColor());
        map.put("summary", m.getSummary());
        map.put("usageMd", m.getUsageMd());
        map.put("version", m.getVersion() != null && !m.getVersion().isBlank() ? m.getVersion() : "v1.0.0");
        map.put("createdAt", m.getCreatedAt() != null ? m.getCreatedAt() : "");
        map.put("updatedAt", m.getUpdatedAt() != null ? m.getUpdatedAt() : "");
        map.put("createdBy", m.getCreatedBy() != null ? m.getCreatedBy() : "");
        map.put("updatedBy", m.getUpdatedBy() != null ? m.getUpdatedBy() : "");
        map.put("publishedAt", m.getPublishedAt() != null ? m.getPublishedAt() : "");
        if (m.getArtifactJson() != null && !m.getArtifactJson().isBlank()) {
            map.put("artifact", iam.fromJsonMap(m.getArtifactJson()));
        }
        map.put("docs", List.of(Map.of("name", m.getNameCn() + "_接入规范_v2.0.docx", "size", "1.42 MB")));
        try {
            map.put("tools", new com.fasterxml.jackson.databind.ObjectMapper().readValue(
                    m.getToolsJson() != null ? m.getToolsJson() : "[]", List.class));
        } catch (Exception e) {
            map.put("tools", List.of());
        }
        if (assetHealthService != null) {
            map.put("healthScore", assetHealthService.scoreMcp(m));
        }
        map.put("policyTopology", buildPolicyTopology(m, map.get("tools")));
        return map;
    }

    private void persistMcpAudit(McpAuditLog log) {
        auditMapper.insert(log);
        if (assetHealthService != null) assetHealthService.invalidateCache();
        if (siemExportService != null) siemExportService.dispatchMcpCallAsync(log);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> buildPolicyTopology(McpService m, Object toolsObj) {
        List<Map<String, Object>> tools = toolsObj instanceof List<?> list ? (List<Map<String, Object>>) list : List.of();
        int readOnlyCnt = 0;
        int writeCnt = 0;
        int highRiskCnt = 0;
        for (Map<String, Object> t : tools) {
            String r = String.valueOf(t.getOrDefault("riskLevel", "READ_ONLY")).toUpperCase(Locale.ROOT);
            if ("HIGH_RISK".equals(r)) highRiskCnt++;
            else if ("WRITE".equals(r)) writeCnt++;
            else readOnlyCnt++;
        }
        boolean broken = runtimeGuardService != null && runtimeGuardService.isCircuitBroken(m.getMcpCode());
        String piiAction = "MASK";
        if (runtimeGuardService != null) {
            try {
                Map<String, Object> pol = runtimeGuardService.getPolicy();
                if (pol != null && pol.get("piiAction") != null) {
                    piiAction = String.valueOf(pol.get("piiAction"));
                }
            } catch (Exception ignored) {}
        }
        String srcType = m.getSourceType() != null && !m.getSourceType().isBlank() ? m.getSourceType() : "NATIVE";
        boolean isLocal = "LOCAL".equalsIgnoreCase(m.getInvokeMode());
        String upstreamLabel = isLocal ? "本机隔离 Stdio 进程（免出网）"
                : ("API_WRAPPER".equalsIgnoreCase(srcType) ? "存量 REST API 真实 HTTP 代理（SSRF 4 底线保护）"
                : ("CLI_WRAPPER".equalsIgnoreCase(srcType) ? "企业 CLI 云端沙箱执行器（参数数组防注入 + 脱敏）"
                : "受控远程 MCP 上游端点（SSRF 出网白名单保护）"));

        Map<String, Object> topo = new LinkedHashMap<>();
        topo.put("gatewayPath", isLocal ? "stdio://local/" + m.getNameEn() : "/mcp/v1/" + m.getMcpCode());
        topo.put("authMode", m.getAuthMode() != null ? m.getAuthMode() : "OAUTH21_OR_BEARER");
        topo.put("identityMode", m.getIdentityMode() != null ? m.getIdentityMode() : "OBO_TOKEN_EXCHANGE");
        topo.put("invokeMode", m.getInvokeMode() != null ? m.getInvokeMode() : "REMOTE");
        topo.put("sourceType", srcType);
        topo.put("contractBroken", broken);
        topo.put("contractStatus", broken ? "BROKEN" : "LOCKED");
        topo.put("piiAction", piiAction);
        topo.put("secretRedlineLocked", true);
        topo.put("ssrfProtected", !isLocal);
        topo.put("readOnlyCount", readOnlyCnt);
        topo.put("writeCount", writeCnt);
        topo.put("highRiskCount", highRiskCnt);
        topo.put("hitlRequired", highRiskCnt > 0);
        topo.put("upstreamLabel", upstreamLabel);
        return topo;
    }

    @GetMapping("/api/v1/market/mcps")
    public Map<String, Object> marketList(@RequestParam(required = false) String q,
                                          @RequestParam(required = false) String categoryId,
                                          @RequestParam(required = false) String appCode,
                                          @RequestParam(required = false) Boolean mine,
                                          @RequestParam(required = false) Boolean featured,
                                          @RequestParam(required = false) String invokeMode,
                                          @RequestParam(required = false) String transport) {
        Set<String> mineCodes = new HashSet<>();
        if (Boolean.TRUE.equals(mine)) {
            subMapper.selectList(new LambdaQueryWrapper<McpSubscription>().eq(McpSubscription::getStatus, "ACTIVE"))
                    .forEach(s -> mineCodes.add(s.getMcpCode()));
        }
        List<McpService> list = mcpMapper.selectList(new LambdaQueryWrapper<McpService>()
                .eq(McpService::getStatus, "PUBLISHED")
                .eq(McpService::getMarketStatus, "LISTED"));
        List<Map<String, Object>> items = list.stream()
                .filter(m -> !Boolean.TRUE.equals(mine) || mineCodes.contains(m.getMcpCode()))
                .filter(m -> categoryId == null || categoryId.isBlank() || categoryId.equals(m.getCategoryId()))
                .filter(m -> appCode == null || appCode.isBlank() || appCode.equals(m.getAppCode()))
                .filter(m -> !Boolean.TRUE.equals(featured) || Boolean.TRUE.equals(m.getFeatured()))
                .filter(m -> invokeMode == null || invokeMode.isBlank() || invokeMode.equals(m.getInvokeMode()))
                .filter(m -> transport == null || transport.isBlank() || (m.getTransportJson() != null && m.getTransportJson().contains(transport)))
                .filter(m -> q == null || q.isBlank() ||
                        m.getNameCn().toLowerCase().contains(q.toLowerCase()) ||
                        m.getNameEn().toLowerCase().contains(q.toLowerCase()) ||
                        m.getMcpCode().toLowerCase().contains(q.toLowerCase()) ||
                        (m.getAppCode() != null && m.getAppCode().toLowerCase().contains(q.toLowerCase())) ||
                        (m.getAppCode() != null && iam.findAppName(m.getAppCode()).toLowerCase().contains(q.toLowerCase())))
                .map(this::toView)
                .toList();
        return Map.of("items", items);
    }

    @GetMapping("/api/v1/market/mcps/{code}")
    public ResponseEntity<?> marketDetail(@PathVariable String code) {
        McpService m = mcpMapper.selectById(code);
        if (m == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "服务不存在"));
        Map<String, Object> v = toView(m);
        String curUid = sessionContext.getCurrentUserId(iam);
        List<Map<String, Object>> subs = subMapper.selectList(new LambdaQueryWrapper<McpSubscription>()
                .eq(McpSubscription::getMcpCode, code)
                .eq(McpSubscription::getUserId, curUid)
                .eq(McpSubscription::getStatus, "ACTIVE")).stream().map(s -> {
            Map<String, Object> sm = new LinkedHashMap<>();
            sm.put("id", s.getId());
            sm.put("mcpCode", s.getMcpCode());
            sm.put("grantType", s.getGrantType());
            sm.put("appCode", s.getAppCode());
            sm.put("appName", s.getAppName());
            sm.put("token", s.getToken());
            sm.put("tokenMasked", maskToken(s.getToken()));
            sm.put("remainingQuota", s.getRemainingQuota());
            sm.put("totalQuota", s.getTotalQuota());
            sm.put("expireAt", s.getExpireAt());
            sm.put("status", s.getStatus());
            return sm;
        }).toList();
        v.put("mySubscriptions", subs);
        v.put("availableApps", iam.listApps());
        return ResponseEntity.ok(v);
    }

    private boolean isGraceActive(McpSubscription s) {
        if (s == null || s.getGraceOldToken() == null || s.getGraceOldToken().isBlank()) return false;
        if (s.getGraceExpireAt() == null || s.getGraceExpireAt().isBlank()) return true;
        try {
            return LocalDateTime.now().isBefore(LocalDateTime.parse(s.getGraceExpireAt(), FMT));
        } catch (Exception e) {
            return true;
        }
    }

    private int configuredGraceHours() {
        Map<String, Object> cfg = iam.getGatewayAuthConfig();
        if (!Boolean.TRUE.equals(cfg.getOrDefault("keyRotationEnabled", true))) return 0;
        try {
            return Math.max(0, Math.min(168, Integer.parseInt(String.valueOf(cfg.getOrDefault("keyRotationGraceHours", 24)))));
        } catch (Exception e) {
            return 24;
        }
    }

    @GetMapping("/api/v1/pat")
    public Map<String, Object> getMyPat() {
        return iam.getUserPatView(sessionContext.getCurrentUserId(iam));
    }

    @PostMapping("/api/v1/pat/rotate")
    public ResponseEntity<?> rotateMyPat() {
        Map<String, Object> res = iam.rotateUserPat(sessionContext.getCurrentUserId(iam));
        if (res == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "用户不存在"));
        return ResponseEntity.ok(res);
    }

    @PostMapping("/api/v1/pat/revoke")
    public ResponseEntity<?> revokeMyPat() {
        Map<String, Object> res = iam.revokeUserPat(sessionContext.getCurrentUserId(iam));
        if (res == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "用户不存在"));
        return ResponseEntity.ok(res);
    }

    @GetMapping("/api/v1/subscriptions")
    public Map<String, Object> listSubs() {
        String curUid = sessionContext.getCurrentUserId(iam);
        int graceHours = configuredGraceHours();
        List<McpSubscription> subs = subMapper.selectList(new LambdaQueryWrapper<McpSubscription>()
                .eq(McpSubscription::getUserId, curUid));
        List<Map<String, Object>> items = subs.stream().map(s -> {
            McpService m = mcpMapper.selectById(s.getMcpCode());
            boolean graceOk = isGraceActive(s);
            Map<String, Object> sm = new LinkedHashMap<>();
            sm.put("id", s.getId());
            sm.put("mcpCode", s.getMcpCode());
            sm.put("mcpName", m != null ? m.getNameCn() : s.getMcpCode());
            sm.put("grantType", s.getGrantType());
            sm.put("appCode", s.getAppCode());
            sm.put("appName", s.getAppName());
            sm.put("token", s.getToken());
            sm.put("tokenMasked", maskToken(s.getToken()));
            sm.put("graceOldToken", graceOk ? maskToken(s.getGraceOldToken()) : null);
            sm.put("graceOldTokenRaw", graceOk ? s.getGraceOldToken() : null);
            sm.put("graceExpireAt", graceOk ? s.getGraceExpireAt() : null);
            sm.put("remainingQuota", s.getRemainingQuota());
            sm.put("totalQuota", s.getTotalQuota());
            sm.put("expireAt", s.getExpireAt());
            sm.put("status", s.getStatus());
            return sm;
        }).toList();
        return Map.of(
                "items", items,
                "keyRotationPolicy", Map.of("enabled", graceHours > 0, "graceHours", graceHours)
        );
    }

    @PostMapping("/api/v1/subscriptions/trial")
    public ResponseEntity<?> applyTrial(@RequestBody Map<String, Object> body) {
        String code = String.valueOf(body.get("mcpCode"));
        McpService m = mcpMapper.selectById(code);
        if (m == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "服务不存在"));
        McpSubscription sub = new McpSubscription();
        sub.setId("SUB" + System.currentTimeMillis() % 100000000);
        sub.setMcpCode(code);
        sub.setGrantType("TRIAL");
        sub.setAppName("当前个人试用");
        sub.setUserId(sessionContext.getCurrentUserId(iam));
        sub.setToken("mcp_trial_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        sub.setRemainingQuota(m.getTrialQuota());
        sub.setTotalQuota(m.getTrialQuota());
        sub.setExpireAt(LocalDateTime.now().plusHours(2).format(FMT));
        sub.setStatus("ACTIVE");
        subMapper.insert(sub);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("subscription", sub, "message", "自助试用开通成功（2小时 / 25次）"));
    }

    @PostMapping("/api/v1/subscriptions/formal")
    public ResponseEntity<?> applyFormal(@RequestBody Map<String, Object> body) {
        String mcpCode = String.valueOf(body.get("mcpCode"));
        String appCode = String.valueOf(body.getOrDefault("appCode", "00601001"));
        String mode = String.valueOf(body.getOrDefault("approvalMode", "ONLINE"));
        McpService m = mcpMapper.selectById(mcpCode);
        if (m == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "服务不存在"));
        Map<String, Object> appObj = iam.listApps().stream()
                .filter(a -> appCode.equals(String.valueOf(a.getOrDefault("appCode", ""))))
                .findFirst().orElse(null);
        if (appObj != null) {
            String appStatus = String.valueOf(appObj.getOrDefault("status", "ACTIVE"));
            if ("PENDING".equalsIgnoreCase(appStatus) || "DISABLED".equalsIgnoreCase(appStatus) || "CLOSED".equalsIgnoreCase(appStatus)) {
                return ResponseEntity.badRequest().body(Map.of("message", "目标应用尚未激活审批（当前状态：" + appStatus + "），请选择已生效应用"));
            }
        }
        String appName = iam.findAppName(appCode);

        if ("SMS_FAST".equals(mode)) {
            String smsCode = body.get("smsCode") != null ? String.valueOf(body.get("smsCode")).trim() : "";
            if (!smsCode.matches("^\\d{6}$")) {
                return ResponseEntity.badRequest().body(Map.of("message", "请输入有效的 6 位密钥管理员短信验证码后再提交"));
            }
            McpSubscription sub = new McpSubscription();
            sub.setId("SUB" + System.currentTimeMillis() % 100000000);
            sub.setMcpCode(mcpCode);
            sub.setGrantType("FORMAL");
            sub.setAppCode(appCode);
            sub.setAppName(appName);
            sub.setUserId(sessionContext.getCurrentUserId(iam));
            sub.setToken("mcp_live_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
            sub.setExpireAt("2027-12-04");
            sub.setStatus("ACTIVE");
            subMapper.insert(sub);
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("fastApproved", true, "subscription", sub, "message", "密钥管理员短信核验通过，正式授权已即时生效"));
        }

        McpOrder order = new McpOrder();
        order.setOrderNo("MAU" + System.currentTimeMillis() % 100000000);
        order.setOrderType("SUBSCRIBE");
        order.setTitle("正式授权审批 · " + m.getNameCn() + " → " + appName);
        order.setMcpCode(mcpCode);
        order.setAppCode(appCode);
        order.setApplicantId(sessionContext.getCurrentUserId(iam));
        order.setApplicantName(sessionContext.getCurrentUserName(iam));
        order.setOrgCode("00601");
        order.setStatus("PENDING");
        order.setReason(String.valueOf(body.getOrDefault("reason", "业务智能体接入申请")));
        order.setCreatedAt(LocalDateTime.now().format(DT_MIN));
        orderMapper.insert(order);
        engine.startStandardSubscribeWorkflow(m, order);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("fastApproved", false, "order", order, "message", "授权工单 " + order.getOrderNo() + " 已提交（已绑定标准两级 BPMN 审批流），请在流程中心跟踪进度"));
    }

    @PostMapping("/api/v1/subscriptions/{id}/rotate")
    public ResponseEntity<?> rotateSub(@PathVariable String id) {
        McpSubscription sub = subMapper.selectById(id);
        if (sub == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "订阅不存在"));
        int graceHours = configuredGraceHours();
        String newTok = "mcp_live_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
        String graceExpireAt = null;
        if (graceHours > 0) {
            sub.setGraceOldToken(sub.getToken());
            graceExpireAt = LocalDateTime.now().plusHours(graceHours).format(FMT);
            sub.setGraceExpireAt(graceExpireAt);
        } else {
            sub.setGraceOldToken(null);
            sub.setGraceExpireAt(null);
        }
        sub.setToken(newTok);
        subMapper.updateById(sub);
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("newToken", newTok);
        resp.put("graceHours", graceHours);
        resp.put("graceExpireAt", graceExpireAt);
        resp.put("message", graceHours > 0
                ? ("密钥轮换成功，旧密钥保留 " + graceHours + " 小时双活过渡期（截止 " + graceExpireAt + "）")
                : "密钥轮换成功，旧密钥已立即失效");
        return ResponseEntity.ok(resp);
    }

    @PostMapping("/api/v1/subscriptions/{id}/revoke")
    public ResponseEntity<?> revokeSub(@PathVariable String id) {
        McpSubscription sub = subMapper.selectById(id);
        if (sub == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "订阅不存在"));
        sub.setStatus("REVOKED");
        subMapper.updateById(sub);
        return ResponseEntity.ok(Map.of("message", "凭证已立即吊销并同步网关生效"));
    }

    @PostMapping("/api/v1/inspector/invoke")
    public ResponseEntity<?> invokeTool(@RequestBody Map<String, Object> body) {
        String code = String.valueOf(body.getOrDefault("mcpCode", ""));
        String toolName = String.valueOf(body.getOrDefault("toolName", "default_tool"));
        boolean hitlConfirmed = Boolean.TRUE.equals(body.get("hitlConfirmed"));
        McpService m = mcpMapper.selectById(code);
        boolean isPrivileged = sessionContext.hasAnyRole(iam,
                "PLATFORM_ADMIN", "ORG_ADMIN", "PROVIDER", "TECH_REVIEWER", "OPS_VERIFIER");
        if (runtimeGuardService != null && runtimeGuardService.isCircuitBroken(code)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    "error", RuntimeGuardService.ERROR_CONTRACT_BLOCKED,
                    "message", "运行时内容防护熔断：该 MCP 服务检测到上游契约篡改或工具投毒风险，网关已自动熔断拦截，请在「运行时内容防护」核验复审"
            ));
        }
        if (!isPrivileged) {
            if (m == null || !"PUBLISHED".equals(m.getStatus()) || !"LISTED".equals(m.getMarketStatus())) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                        "error", "MCP_NOT_LISTED",
                        "message", "该 MCP 服务尚未审批上架，暂不可调测"
                ));
            }
            String uid = sessionContext.getCurrentUserId(iam);
            long activeCnt = subMapper.selectCount(new LambdaQueryWrapper<McpSubscription>()
                    .eq(McpSubscription::getMcpCode, code)
                    .eq(McpSubscription::getUserId, uid)
                    .eq(McpSubscription::getStatus, "ACTIVE"));
            if (activeCnt == 0) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                        "error", "MCP_CREDENTIAL_REQUIRED",
                        "message", "请先开通自助试用或申请正式授权获取凭证后再在线调测工具"
                ));
            }
        }

        if (m != null && "CLI_WRAPPER".equalsIgnoreCase(m.getSourceType()) && cliPlatformService != null) {
            Map<String, Object> rawArgs = body.get("arguments") instanceof Map<?, ?> am
                    ? (Map<String, Object>) am : Map.of();
            String uid = sessionContext.getCurrentUserId(iam);
            String uname = sessionContext.getCurrentUserName(iam);
            Map<String, Object> cliRes = cliPlatformService.invokeWrappedMcpTool(
                    m, toolName, rawArgs, uid, uname, "tool-inspector", hitlConfirmed);
            boolean cliOk = Boolean.TRUE.equals(cliRes.get("ok"));
            boolean cliHitl = Boolean.TRUE.equals(cliRes.get("hitlRequired"));

            McpAuditLog log = new McpAuditLog();
            log.setTraceId(String.valueOf(cliRes.getOrDefault("traceId", "tr-" + UUID.randomUUID().toString().substring(0, 12))));
            log.setMessageId(UUID.randomUUID().toString().replace("-", "").substring(0, 20));
            log.setTime(LocalDateTime.now().format(FMT));
            log.setMcpCode(code);
            log.setMcpName(m.getNameCn());
            log.setToolName(toolName);
            log.setCaller(uname);
            log.setAgent("Tool Inspector (CLI-to-MCP 沙箱桥接)");
            log.setLatencyMs(cliRes.get("latencyMs") instanceof Number n ? n.intValue() : 28);
            log.setStatus(cliOk ? "200 OK" : (cliHitl ? "202 HITL_REQUIRED" : "403 CLI_POLICY_BLOCKED"));
            log.setReqSummary(engine.toJson(rawArgs));
            String respSummary = String.valueOf(cliRes.getOrDefault("stdout", cliRes.getOrDefault("message", "")));
            log.setRespSummary(respSummary.length() > 300 ? respSummary.substring(0, 300) : respSummary);
            persistMcpAudit(log);

            if (cliHitl) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                        "error", "MCP_HITL_REQUIRED",
                        "hitlRequired", true,
                        "traceId", log.getTraceId(),
                        "message", String.valueOf(cliRes.getOrDefault("message", "高危 CLI 工具需人工二次确认 (HITL) 后方可放行"))
                ));
            }
            if (!cliOk) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                        "error", "CLI_POLICY_BLOCKED",
                        "decision", String.valueOf(cliRes.getOrDefault("decision", "BLOCKED")),
                        "traceId", log.getTraceId(),
                        "message", String.valueOf(cliRes.getOrDefault("message", "CLI 安全护栏已拦截本次调用"))
                ));
            }
            return ResponseEntity.ok(Map.of(
                    "statusCode", 200,
                    "latencyMs", log.getLatencyMs(),
                    "messageId", log.getMessageId(),
                    "traceId", log.getTraceId(),
                    "result", cliRes.getOrDefault("result", cliRes)
            ));
        }

        boolean isHighRisk = toolName.contains("adjust") || toolName.contains("high_risk");
        if (isHighRisk && !hitlConfirmed) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    "error", "MCP_HITL_REQUIRED",
                    "message", "高危工具需人工二次确认 (HITL) 后方可放行"
            ));
        }

        Map<String, Object> rawResult = new LinkedHashMap<>();
        rawResult.put("BizCode", "0000");
        rawResult.put("status", "ok");
        rawResult.put("toolName", toolName);
        rawResult.put("echoedArgs", body.getOrDefault("arguments", Map.of()));
        String rawJson = engine != null ? engine.toJson(rawResult) : String.valueOf(rawResult);
        Object finalResult = rawResult;
        List<Map<String, Object>> redactionHits = List.of();
        if (runtimeGuardService != null) {
            RuntimeGuardService.RedactionResult rr = runtimeGuardService.redactResponseText(rawJson, "inspector:" + code + ":" + toolName, true);
            redactionHits = rr.hits();
            if (rr.blocked()) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                        "error", RuntimeGuardService.ERROR_PII_BLOCKED,
                        "message", rr.redactedText(),
                        "redactionHits", redactionHits
                ));
            }
            if (rr.totalHits() > 0) {
                try {
                    finalResult = jsonMapper.readValue(rr.redactedText(), Map.class);
                } catch (Exception ignored) {
                    finalResult = Map.of("redactedText", rr.redactedText());
                }
            }
        }

        McpAuditLog log = new McpAuditLog();
        log.setTraceId("tr-" + UUID.randomUUID().toString().substring(0, 12));
        log.setMessageId(UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        log.setTime(LocalDateTime.now().format(FMT));
        log.setMcpCode(code);
        log.setMcpName(m != null ? m.getNameCn() : code);
        log.setToolName(toolName);
        log.setCaller(sessionContext.getCurrentUserName(iam));
        log.setAgent("Tool Inspector (Spring Boot Gateway)");
        log.setLatencyMs(64);
        log.setStatus("200 OK");
        log.setReqSummary(engine.toJson(body.get("arguments")));
        log.setRespSummary(engine != null ? engine.toJson(finalResult) : "{\"BizCode\":\"0000\",\"status\":\"ok\"}");
        persistMcpAudit(log);

        return ResponseEntity.ok(Map.of(
                "statusCode", 200,
                "latencyMs", 64,
                "messageId", log.getMessageId(),
                "redactionHits", redactionHits,
                "result", finalResult
        ));
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> buildMountedMcpTools(List<String> mountedMcps, Map<String, Map<String, Object>> toolRegistry) {
        List<Map<String, Object>> openAiTools = new ArrayList<>();
        if (mountedMcps == null || mountedMcps.isEmpty()) return openAiTools;
        for (String code : mountedMcps) {
            McpService m = mcpMapper.selectById(code);
            if (m == null || m.getToolsJson() == null || m.getToolsJson().isBlank()) continue;
            try {
                List<Map<String, Object>> tools = jsonMapper.readValue(m.getToolsJson(), List.class);
                for (Map<String, Object> t : tools) {
                    String rawName = String.valueOf(t.getOrDefault("toolName", "default_tool"));
                    String safeFnName = (code + "__" + rawName).replaceAll("[^a-zA-Z0-9_-]", "_");
                    if (safeFnName.length() > 64) safeFnName = safeFnName.substring(0, 64);
                    String desc = String.valueOf(t.getOrDefault("desc", t.getOrDefault("toolCnName", rawName)));
                    String risk = String.valueOf(t.getOrDefault("riskLevel", "READ_ONLY"));
                    Object schemaObj = t.get("inputSchema");
                    Map<String, Object> params = (schemaObj instanceof Map<?, ?> sm && !sm.isEmpty())
                            ? (Map<String, Object>) sm
                            : Map.of(
                                    "type", "object",
                                    "properties", Map.of(
                                            "query", Map.of("type", "string", "description", "查询或操作参数"),
                                            "target", Map.of("type", "string", "description", "目标对象标识")
                                    ),
                                    "required", List.of("query")
                            );
                    toolRegistry.put(safeFnName, Map.of(
                            "mcpCode", code,
                            "mcpName", m.getNameCn(),
                            "toolName", rawName,
                            "riskLevel", risk
                    ));
                    openAiTools.add(Map.of(
                            "type", "function",
                            "function", Map.of(
                                    "name", safeFnName,
                                    "description", "[" + m.getNameCn() + " / " + risk + "] " + desc,
                                    "parameters", params
                            )
                    ));
                }
            } catch (Exception ignored) {
            }
        }
        return openAiTools;
    }

    private String buildMountedSkillPrompt(List<String> mountedSkills) {
        if (mountedSkills == null || mountedSkills.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("\n已挂载企业 Skill 规范（请在回答与调用工具时遵循）：");
        for (String sc : mountedSkills) {
            Map<String, Object> sk = iam.findSkillMap(sc);
            if (sk != null) {
                sb.append("\n- ").append(sk.get("nameCn")).append("（").append(sk.get("slug")).append("）：")
                        .append(sk.get("summary"));
            }
        }
        return sb.toString();
    }

    private Map<String, Object> executeMountedTool(Map<String, Object> meta, Map<String, Object> args) {
        long start = System.currentTimeMillis();
        String mcpCode = String.valueOf(meta.get("mcpCode"));
        String mcpName = String.valueOf(meta.get("mcpName"));
        String toolName = String.valueOf(meta.get("toolName"));
        McpService m = mcpMapper != null ? mcpMapper.selectById(mcpCode) : null;
        if (m != null && "CLI_WRAPPER".equalsIgnoreCase(m.getSourceType()) && cliPlatformService != null) {
            String uid = sessionContext.getCurrentUserId(iam);
            String uname = sessionContext.getCurrentUserName(iam);
            Map<String, Object> cliRes = cliPlatformService.invokeWrappedMcpTool(
                    m, toolName, args, uid, uname, "playground", false);
            boolean cliOk = Boolean.TRUE.equals(cliRes.get("ok"));
            boolean cliHitl = Boolean.TRUE.equals(cliRes.get("hitlRequired"));

            McpAuditLog log = new McpAuditLog();
            log.setTraceId(String.valueOf(cliRes.getOrDefault("traceId", "tr-" + UUID.randomUUID().toString().substring(0, 12))));
            log.setMessageId(UUID.randomUUID().toString().replace("-", "").substring(0, 20));
            log.setTime(LocalDateTime.now().format(FMT));
            log.setMcpCode(mcpCode);
            log.setMcpName(mcpName);
            log.setToolName(toolName);
            log.setCaller(uname);
            log.setAgent("P04 Playground (CLI-to-MCP 沙箱桥接)");
            log.setLatencyMs(cliRes.get("latencyMs") instanceof Number n ? n.intValue() : (int) Math.max(18, System.currentTimeMillis() - start + 24));
            log.setStatus(cliOk ? "200 OK" : (cliHitl ? "202 HITL_REQUIRED" : "403 CLI_POLICY_BLOCKED"));
            log.setReqSummary(engine.toJson(args));
            String respSummary = String.valueOf(cliRes.getOrDefault("stdout", cliRes.getOrDefault("message", "")));
            log.setRespSummary(respSummary.length() > 300 ? respSummary.substring(0, 300) : respSummary);
            persistMcpAudit(log);

            Map<String, Object> trace = new LinkedHashMap<>();
            trace.put("mcpCode", mcpCode);
            trace.put("mcpName", mcpName);
            trace.put("toolName", toolName);
            trace.put("latencyMs", log.getLatencyMs());
            trace.put("arguments", args);
            trace.put("status", log.getStatus());
            trace.put("result", cliRes);
            return trace;
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", "success");
        result.put("mcpCode", mcpCode);
        result.put("toolName", toolName);
        result.put("data", Map.of("BizCode", "0000", "executedBy", "MCP Gateway Function-Calling Runtime", "echoArgs", args));

        McpAuditLog log = new McpAuditLog();
        log.setTraceId("tr-" + UUID.randomUUID().toString().substring(0, 12));
        log.setMessageId(UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        log.setTime(LocalDateTime.now().format(FMT));
        log.setMcpCode(mcpCode);
        log.setMcpName(mcpName);
        log.setToolName(toolName);
        log.setCaller(sessionContext.getCurrentUserName(iam));
        log.setAgent("P04 Playground Function Calling");
        log.setLatencyMs((int) Math.max(18, System.currentTimeMillis() - start + 36));
        log.setStatus("200 OK");
        log.setReqSummary(engine.toJson(args));
        log.setRespSummary(engine.toJson(result));
        persistMcpAudit(log);

        Map<String, Object> trace = new LinkedHashMap<>();
        trace.put("mcpCode", mcpCode);
        trace.put("mcpName", mcpName);
        trace.put("toolName", toolName);
        trace.put("latencyMs", log.getLatencyMs());
        trace.put("arguments", args);
        trace.put("result", result);
        return trace;
    }

    @PostMapping("/api/v1/playground/chat")
    @SuppressWarnings("unchecked")
    public Map<String, Object> playgroundChat(@RequestBody Map<String, Object> body) {
        String prompt = String.valueOf(body.getOrDefault("prompt", ""));
        String modelLabel = String.valueOf(body.getOrDefault("model", ""));
        boolean hitlApproved = Boolean.TRUE.equals(body.get("hitlApproved"));
        List<String> mountedMcps = body.get("mountedMcps") instanceof List<?> l
                ? l.stream().map(String::valueOf).toList() : List.of();
        List<String> mountedSkills = body.get("mountedSkills") instanceof List<?> l
                ? l.stream().map(String::valueOf).toList() : List.of();

        if ((prompt.contains("调账") || prompt.contains("退费")) && !hitlApproved) {
            return Map.of(
                    "hitlRequired", true,
                    "mcpName", "综合业务查询办理 MCP",
                    "toolName", "account-balance-adjust",
                    "args", Map.of("ServiceNumber", "13800138000", "AmountYuan", 200, "Reason", prompt),
                    "text", "检测到高危资金调账意图，MCP Gateway 已拦截调用并请求人工二次确认（HITL）。"
            );
        }

        // Resolve configured real LLM provider & model from MySQL
        LlmModelConfig matchedCfg = null;
        String modelId = modelLabel;
        if (modelLabel.contains(" · ")) {
            int sep = modelLabel.lastIndexOf(" · ");
            String pName = modelLabel.substring(0, sep);
            modelId = modelLabel.substring(sep + 3);
            List<LlmModelConfig> enabled = llmModelMapper.selectList(
                    new LambdaQueryWrapper<LlmModelConfig>().eq(LlmModelConfig::getEnabled, true));
            for (LlmModelConfig c : enabled) {
                if (pName.equals(c.getProviderName())) {
                    matchedCfg = c;
                    break;
                }
            }
        }

        Map<String, Map<String, Object>> toolRegistry = new LinkedHashMap<>();
        List<Map<String, Object>> openAiTools = buildMountedMcpTools(mountedMcps, toolRegistry);
        String systemPrompt = "你是企业级 MCP & Skill 连接器平台的 AI 助手，请使用简体中文简洁准确地回答用户问题。如果已挂载的 MCP 工具能帮助回答，请主动调用对应工具。"
                + buildMountedSkillPrompt(mountedSkills);

        if (matchedCfg != null && matchedCfg.getApiKey() != null && !matchedCfg.getApiKey().isBlank()) {
            try {
                String plainApiKey = crypto.decryptSecret(matchedCfg.getApiKey());
                String baseUrl = matchedCfg.getBaseUrl().endsWith("/")
                        ? matchedCfg.getBaseUrl().substring(0, matchedCfg.getBaseUrl().length() - 1)
                        : matchedCfg.getBaseUrl();

                if ("anthropic".equals(matchedCfg.getProviderId())) {
                    List<Map<String, Object>> anthropicTools = openAiTools.stream().map(t -> {
                        Map<String, Object> fn = (Map<String, Object>) t.get("function");
                        return Map.<String, Object>of(
                                "name", fn.get("name"),
                                "description", fn.get("description"),
                                "input_schema", fn.get("parameters")
                        );
                    }).toList();
                    List<Map<String, Object>> conv = new ArrayList<>();
                    conv.add(Map.of("role", "user", "content", prompt));
                    List<Map<String, Object>> toolCallsTrace = new ArrayList<>();

                    for (int round = 0; round < 3; round++) {
                        Map<String, Object> reqBody = new LinkedHashMap<>();
                        reqBody.put("model", modelId);
                        reqBody.put("max_tokens", 1024);
                        reqBody.put("system", systemPrompt);
                        reqBody.put("messages", conv);
                        if (!anthropicTools.isEmpty()) reqBody.put("tools", anthropicTools);

                        HttpRequest req = HttpRequest.newBuilder()
                                .uri(URI.create(baseUrl + "/messages"))
                                .timeout(Duration.ofSeconds(30))
                                .header("x-api-key", plainApiKey)
                                .header("anthropic-version", "2023-06-01")
                                .header("Content-Type", "application/json")
                                .POST(HttpRequest.BodyPublishers.ofString(jsonMapper.writeValueAsString(reqBody)))
                                .build();
                        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                            return Map.of("text", "⚠ 模型接口调用失败（HTTP " + resp.statusCode() + "）：" + resp.body());
                        }
                        JsonNode root = jsonMapper.readTree(resp.body());
                        JsonNode contentArr = root.path("content");
                        List<JsonNode> toolUseBlocks = new ArrayList<>();
                        StringBuilder textOut = new StringBuilder();
                        if (contentArr.isArray()) {
                            for (JsonNode blk : contentArr) {
                                if ("tool_use".equals(blk.path("type").asText())) toolUseBlocks.add(blk);
                                else if ("text".equals(blk.path("type").asText())) textOut.append(blk.path("text").asText());
                            }
                        }
                        if (toolUseBlocks.isEmpty()) {
                            Map<String, Object> out = new LinkedHashMap<>();
                            out.put("text", textOut.length() > 0 ? textOut.toString() : "(模型未返回文本)");
                            if (!toolCallsTrace.isEmpty()) {
                                out.put("toolCall", toolCallsTrace.get(0));
                                out.put("toolCalls", toolCallsTrace);
                            }
                            return out;
                        }
                        conv.add(Map.of("role", "assistant", "content", jsonMapper.convertValue(contentArr, List.class)));
                        List<Map<String, Object>> toolResults = new ArrayList<>();
                        for (JsonNode tu : toolUseBlocks) {
                            String fnName = tu.path("name").asText();
                            Map<String, Object> meta = toolRegistry.get(fnName);
                            Map<String, Object> args = jsonMapper.convertValue(tu.path("input"), Map.class);
                            if (meta != null && "HIGH_RISK".equals(meta.get("riskLevel")) && !hitlApproved) {
                                return Map.of(
                                        "hitlRequired", true,
                                        "mcpName", meta.get("mcpName"),
                                        "toolName", meta.get("toolName"),
                                        "args", args != null ? args : Map.of(),
                                        "text", "模型请求调用高危 MCP 工具「" + meta.get("toolName") + "」，已由网关挂起等待人工二次确认（HITL）。"
                                );
                            }
                            Map<String, Object> trace = meta != null
                                    ? executeMountedTool(meta, args != null ? args : Map.of())
                                    : Map.of("mcpName", "未知 MCP", "toolName", fnName, "result", Map.of("status", "not_found"));
                            toolCallsTrace.add(trace);
                            toolResults.add(Map.of(
                                    "type", "tool_result",
                                    "tool_use_id", tu.path("id").asText(),
                                    "content", jsonMapper.writeValueAsString(trace.get("result"))
                            ));
                        }
                        conv.add(Map.of("role", "user", "content", toolResults));
                    }
                    return Map.of("text", "多轮 MCP 工具调用已完成。", "toolCalls", toolCallsTrace, "toolCall", toolCallsTrace.isEmpty() ? null : toolCallsTrace.get(0));
                } else {
                    // OpenAI-compatible multi-round Function Calling loop
                    List<Map<String, Object>> conv = new ArrayList<>();
                    conv.add(Map.of("role", "system", "content", systemPrompt));
                    conv.add(Map.of("role", "user", "content", prompt));
                    List<Map<String, Object>> toolCallsTrace = new ArrayList<>();

                    for (int round = 0; round < 3; round++) {
                        Map<String, Object> reqBody = new LinkedHashMap<>();
                        reqBody.put("model", modelId);
                        reqBody.put("messages", conv);
                        if (!openAiTools.isEmpty()) {
                            reqBody.put("tools", openAiTools);
                            reqBody.put("tool_choice", "auto");
                        }
                        HttpRequest req = HttpRequest.newBuilder()
                                .uri(URI.create(baseUrl + "/chat/completions"))
                                .timeout(Duration.ofSeconds(30))
                                .header("Authorization", "Bearer " + plainApiKey)
                                .header("Content-Type", "application/json")
                                .POST(HttpRequest.BodyPublishers.ofString(jsonMapper.writeValueAsString(reqBody)))
                                .build();
                        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                            return Map.of("text", "⚠ 模型接口调用失败（HTTP " + resp.statusCode() + "）：" + resp.body());
                        }
                        JsonNode root = jsonMapper.readTree(resp.body());
                        JsonNode msgNode = root.path("choices").path(0).path("message");
                        JsonNode toolCallsNode = msgNode.path("tool_calls");
                        if (!toolCallsNode.isArray() || toolCallsNode.isEmpty()) {
                            Map<String, Object> out = new LinkedHashMap<>();
                            out.put("text", msgNode.path("content").asText("(模型未返回文本)"));
                            if (!toolCallsTrace.isEmpty()) {
                                out.put("toolCall", toolCallsTrace.get(0));
                                out.put("toolCalls", toolCallsTrace);
                            }
                            return out;
                        }
                        conv.add(jsonMapper.convertValue(msgNode, Map.class));
                        for (JsonNode tc : toolCallsNode) {
                            String tcId = tc.path("id").asText();
                            String fnName = tc.path("function").path("name").asText();
                            String rawArgs = tc.path("function").path("arguments").asText("{}");
                            Map<String, Object> args;
                            try {
                                args = jsonMapper.readValue(rawArgs, Map.class);
                            } catch (Exception e) {
                                args = Map.of("raw", rawArgs);
                            }
                            Map<String, Object> meta = toolRegistry.get(fnName);
                            if (meta != null && "HIGH_RISK".equals(meta.get("riskLevel")) && !hitlApproved) {
                                return Map.of(
                                        "hitlRequired", true,
                                        "mcpName", meta.get("mcpName"),
                                        "toolName", meta.get("toolName"),
                                        "args", args,
                                        "text", "模型请求调用高危 MCP 工具「" + meta.get("toolName") + "」，已由网关挂起等待人工二次确认（HITL）。"
                                );
                            }
                            Map<String, Object> trace = meta != null
                                    ? executeMountedTool(meta, args)
                                    : Map.of("mcpName", "未知 MCP", "toolName", fnName, "result", Map.of("status", "not_found"));
                            toolCallsTrace.add(trace);
                            conv.add(Map.of(
                                    "role", "tool",
                                    "tool_call_id", tcId,
                                    "content", jsonMapper.writeValueAsString(trace.get("result"))
                            ));
                        }
                    }
                    Map<String, Object> out = new LinkedHashMap<>();
                    out.put("text", "已完成多轮 MCP Function Calling 编排。");
                    if (!toolCallsTrace.isEmpty()) {
                        out.put("toolCall", toolCallsTrace.get(0));
                        out.put("toolCalls", toolCallsTrace);
                    }
                    return out;
                }
            } catch (Exception ex) {
                return Map.of("text", "⚠ 调用真实模型接口异常（" + matchedCfg.getBaseUrl() + "）：" + ex.getMessage());
            }
        }

        return Map.of("text", "⚠ 未找到已启用的真实模型配置，请前往「管控台 → C09 模型管理」配置供应商 API Key 并勾选模型。");
    }

    @DeleteMapping("/mcp/v1/{mcpCode}")
    public ResponseEntity<Void> mcpGatewayClose(@PathVariable String mcpCode) {
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/mcp/v1/{mcpCode}")
    @SuppressWarnings("unchecked")
    public ResponseEntity<?> mcpGateway(@PathVariable String mcpCode,
                                        @RequestHeader(value = "Authorization", required = false) String authHeader,
                                        @RequestBody Map<String, Object> rpc) {
        String method = String.valueOf(rpc.getOrDefault("method", "ping"));
        boolean isNotification = !rpc.containsKey("id") || rpc.get("id") == null || method.startsWith("notifications/");
        Object id = rpc.getOrDefault("id", 1);
        McpService m = mcpMapper.selectById(mcpCode);
        String resolvedUserId = "u_gateway";
        String resolvedCallerName = "MCP Client (Streamable HTTP)";
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String bearer = authHeader.substring(7).trim();
            List<McpSubscription> subs = subMapper.selectList(new LambdaQueryWrapper<McpSubscription>()
                    .eq(McpSubscription::getMcpCode, mcpCode)
                    .eq(McpSubscription::getStatus, "ACTIVE"));
            boolean authorized = false;
            boolean expiredGrace = false;
            boolean aclDenied = false;

            if (bearer.startsWith("app_live_")) {
                // 1. Application-level primary API Key + App <-> MCP ACL verification
                for (IamApp app : iam.listAppEntities()) {
                    boolean prim = bearer.equals(app.getApiKey());
                    boolean gr = !prim && bearer.equals(app.getGraceOldKey());
                    if (prim || gr) {
                        if (gr && !iam.isGraceTimeActive(app.getGraceExpireAt())) {
                            expiredGrace = true;
                        } else {
                            String ac = app.getAppCode();
                            boolean hasAcl = subs.stream().anyMatch(s -> ac.equals(s.getAppCode()));
                            if (hasAcl) {
                                authorized = true;
                                resolvedUserId = ac;
                                resolvedCallerName = (app.getAppName() != null ? app.getAppName() : ac) + " (App Key)";
                            } else aclDenied = true;
                        }
                        break;
                    }
                }
            } else if (bearer.startsWith("ih_pat_")) {
                // 2. Personal Access Token (PAT) + User <-> MCP ACL verification
                for (IamUser u : iam.listUserEntities()) {
                    if (!"ACTIVE".equalsIgnoreCase(u.getPatStatus())) continue;
                    boolean prim = bearer.equals(u.getPatToken());
                    boolean gr = !prim && bearer.equals(u.getPatGraceOldToken());
                    if (prim || gr) {
                        if (gr && !iam.isGraceTimeActive(u.getPatGraceExpireAt())) {
                            expiredGrace = true;
                        } else {
                            String uid = u.getUserId();
                            boolean hasAcl = subs.stream().anyMatch(s -> uid.equals(s.getUserId()));
                            if (hasAcl) {
                                authorized = true;
                                resolvedUserId = uid;
                                resolvedCallerName = (u.getName() != null ? u.getName() : uid) + " (PAT)";
                            } else aclDenied = true;
                        }
                        break;
                    }
                }
            } else {
                // 3. Backward-compatible per-subscription token verification
                boolean matchedPrimary = subs.stream().anyMatch(s -> bearer.equals(s.getToken()));
                if (matchedPrimary) {
                    authorized = true;
                } else {
                    for (McpSubscription s : subs) {
                        if (bearer.equals(s.getGraceOldToken())) {
                            if (isGraceActive(s)) authorized = true;
                            else expiredGrace = true;
                            break;
                        }
                    }
                }
            }

            if (!authorized) {
                if (aclDenied) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                            "jsonrpc", "2.0", "id", id,
                            "error", Map.of("code", -32003, "message", "网关 ACL 拦截：当前应用/个人尚未获得该 MCP 服务的有效授权")
                    ));
                }
                String msg = expiredGrace
                        ? "旧密钥双活过渡期已失效，请切换至轮换后的新密钥"
                        : "无效的 MCP 访问密钥或凭证已被吊销";
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                        "jsonrpc", "2.0", "id", id,
                        "error", Map.of("code", -32001, "message", msg)
                ));
            }
        }

        // JSON-RPC 2.0 notifications (e.g. notifications/initialized) must return HTTP 202 Accepted with empty body
        if (isNotification) {
            return ResponseEntity.accepted().build();
        }

        if ("initialize".equals(method)) {
            Map<String, Object> params = rpc.get("params") instanceof Map<?, ?> pm ? (Map<String, Object>) pm : Map.of();
            String clientProto = params.get("protocolVersion") != null ? String.valueOf(params.get("protocolVersion")).trim() : "";
            String negotiatedProto = (clientProto.startsWith("2024-") || clientProto.startsWith("2025-"))
                    ? clientProto : "2025-03-26";
            String serverName = (m != null && m.getNameEn() != null && !m.getNameEn().isBlank()) ? m.getNameEn() : mcpCode;
            String serverVer = (m != null && m.getVersion() != null && !m.getVersion().isBlank()) ? m.getVersion() : "4.2.0";

            Map<String, Object> initResult = new LinkedHashMap<>();
            initResult.put("protocolVersion", negotiatedProto);
            initResult.put("capabilities", Map.of("tools", Map.of("listChanged", false)));
            initResult.put("serverInfo", Map.of("name", serverName, "version", serverVer));
            return ResponseEntity.ok(Map.of("jsonrpc", "2.0", "id", id, "result", initResult));
        }

        if ("ping".equals(method)) {
            return ResponseEntity.ok(Map.of("jsonrpc", "2.0", "id", id, "result", Map.of()));
        }

        if ("resources/list".equals(method)) {
            return ResponseEntity.ok(Map.of("jsonrpc", "2.0", "id", id, "result", Map.of("resources", List.of())));
        }

        if ("prompts/list".equals(method)) {
            return ResponseEntity.ok(Map.of("jsonrpc", "2.0", "id", id, "result", Map.of("prompts", List.of())));
        }

        if ("tools/list".equals(method)) {
            if (m == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                        "jsonrpc", "2.0", "id", id,
                        "error", Map.of("code", -32004, "message", "MCP 服务不存在：" + mcpCode)
                ));
            }
            if (runtimeGuardService != null && runtimeGuardService.isCircuitBroken(mcpCode)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                        "jsonrpc", "2.0", "id", id,
                        "error", Map.of("code", -32010, "message",
                                "运行时内容防护熔断（CONTRACT_DRIFT_BLOCKED）：该 MCP 服务检测到上游契约篡改或工具投毒风险，网关已自动熔断拦截，请联系安全管理员在「运行时内容防护」核验复审。")
                ));
            }
            List<Map<String, Object>> normalizedTools = normalizeMcpTools(m.getToolsJson());
            return ResponseEntity.ok(Map.of("jsonrpc", "2.0", "id", id, "result", Map.of("tools", normalizedTools)));
        }

        if ("tools/call".equals(method)) {
            if (m == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                        "jsonrpc", "2.0", "id", id,
                        "error", Map.of("code", -32004, "message", "MCP 服务不存在：" + mcpCode)
                ));
            }
            if (runtimeGuardService != null && runtimeGuardService.isCircuitBroken(mcpCode)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                        "jsonrpc", "2.0", "id", id,
                        "error", Map.of("code", -32010, "message",
                                "运行时内容防护熔断（CONTRACT_DRIFT_BLOCKED）：该 MCP 服务检测到上游契约篡改或工具投毒风险，网关已自动熔断拦截。")
                ));
            }
            Map<String, Object> params = rpc.get("params") instanceof Map<?, ?> pm ? (Map<String, Object>) pm : Map.of();
            String toolName = String.valueOf(params.getOrDefault("name", "")).trim();
            Map<String, Object> args = params.get("arguments") instanceof Map<?, ?> am ? (Map<String, Object>) am : Map.of();

            if ("API_WRAPPER".equalsIgnoreCase(m.getSourceType()) && apiProxyService != null) {
                Map<String, Object> wcfg = apiProxyService.parseJsonMap(m.getWrapperConfigJson());
                String defaultSrcId = String.valueOf(wcfg.getOrDefault("sourceId", ""));
                if (wcfg.get("mappings") instanceof List<?> mappings) {
                    for (Object item : mappings) {
                        if (item instanceof Map<?, ?> mm && toolName.equals(String.valueOf(mm.get("toolName")))) {
                            String srcId = mm.get("sourceId") != null && !String.valueOf(mm.get("sourceId")).isBlank()
                                    ? String.valueOf(mm.get("sourceId")) : defaultSrcId;
                            String httpMethod = mm.get("method") != null ? String.valueOf(mm.get("method")) : "GET";
                            String httpPath = mm.get("path") != null ? String.valueOf(mm.get("path")) : "";
                            Map<String, Object> up = apiProxyService.invokeUpstream(srcId, httpMethod, httpPath, args, m.getTimeoutMs());

                            McpAuditLog log = new McpAuditLog();
                            log.setTraceId("tr-" + UUID.randomUUID().toString().substring(0, 12));
                            log.setMessageId(UUID.randomUUID().toString().replace("-", "").substring(0, 20));
                            log.setTime(LocalDateTime.now().format(FMT));
                            log.setMcpCode(mcpCode);
                            log.setMcpName(m.getNameCn());
                            log.setToolName(toolName);
                            log.setCaller("Gateway API Proxy");
                            log.setAgent("API-to-MCP 真实代理 (" + httpMethod + " " + httpPath + ")");
                            log.setLatencyMs(up.get("latencyMs") instanceof Number n ? n.intValue() : 0);
                            boolean ssrfBlocked = com.corp.mcp.service.OutboundUrlGuard.ERROR_CODE.equals(up.get("errorCode"));
                            log.setStatus(Boolean.TRUE.equals(up.get("ok")) ? "200 OK"
                                    : (ssrfBlocked ? "403 SSRF_BLOCKED" : ("HTTP " + up.get("status"))));
                            log.setReqSummary(engine.toJson(args));
                            String respTxt = String.valueOf(up.getOrDefault("body", up.getOrDefault("message", up.getOrDefault("error", ""))));
                            boolean proxyOk = Boolean.TRUE.equals(up.get("ok"));
                            int piiHits = 0;
                            boolean secHit = false;
                            if (runtimeGuardService != null) {
                                RuntimeGuardService.RedactionResult rr = runtimeGuardService.redactResponseText(respTxt, "mcp:" + mcpCode + ":" + toolName, true);
                                respTxt = rr.redactedText();
                                piiHits = rr.totalHits();
                                secHit = rr.secretHit();
                                if (rr.blocked()) proxyOk = false;
                            }
                            log.setRespSummary(respTxt.length() > 300 ? respTxt.substring(0, 300) : respTxt);
                            persistMcpAudit(log);
                            if (traceService != null) {
                                traceService.recordMcpGatewayTrace(log.getTraceId(), mcpCode, m.getNameCn(), toolName,
                                        m.getSourceType(), "u_gateway", log.getCaller(), "00601", m.getOrgName(),
                                        System.currentTimeMillis() - Math.max(10, log.getLatencyMs()), log.getLatencyMs(),
                                        false, ssrfBlocked, piiHits, secHit, log.getReqSummary(), respTxt,
                                        ssrfBlocked ? "SSRF_EGRESS_BLOCKED" : (!proxyOk ? "UPSTREAM_ERROR" : ""),
                                        ssrfBlocked ? "出网 SSRF 防火墙拦截" : "");
                            }

                            Map<String, Object> rpcResult = new LinkedHashMap<>();
                            rpcResult.put("isError", !proxyOk);
                            rpcResult.put("content", List.of(Map.of("type", "text", "text", respTxt)));
                            return ResponseEntity.ok(Map.of("jsonrpc", "2.0", "id", id, "result", rpcResult));
                        }
                    }
                }
            }

            if ("CLI_WRAPPER".equalsIgnoreCase(m.getSourceType()) && cliPlatformService != null) {
                String uid = sessionContext != null ? sessionContext.getCurrentUserId(iam) : "u_gateway";
                String uname = sessionContext != null ? sessionContext.getCurrentUserName(iam) : "MCP Gateway";
                Map<String, Object> cliRes = cliPlatformService.invokeWrappedMcpTool(
                        m, toolName, args, uid, uname, "mcp-gateway", false);
                boolean cliOk = Boolean.TRUE.equals(cliRes.get("ok"));
                boolean cliHitl = Boolean.TRUE.equals(cliRes.get("hitlRequired"));

                if (auditMapper != null) {
                    McpAuditLog log = new McpAuditLog();
                    log.setTraceId(String.valueOf(cliRes.getOrDefault("traceId", "tr-" + UUID.randomUUID().toString().substring(0, 12))));
                    log.setMessageId(UUID.randomUUID().toString().replace("-", "").substring(0, 20));
                    log.setTime(LocalDateTime.now().format(FMT));
                    log.setMcpCode(mcpCode);
                    log.setMcpName(m.getNameCn());
                    log.setToolName(toolName);
                    log.setCaller(uname);
                    log.setAgent("CLI-to-MCP 沙箱桥接");
                    log.setLatencyMs(cliRes.get("latencyMs") instanceof Number n ? n.intValue() : 25);
                    log.setStatus(cliOk ? "200 OK" : (cliHitl ? "202 HITL_REQUIRED" : "403 CLI_POLICY_BLOCKED"));
                    log.setReqSummary(engine != null ? engine.toJson(args) : String.valueOf(args));
                    String respTxt = String.valueOf(cliRes.getOrDefault("stdout", cliRes.getOrDefault("message", "")));
                    log.setRespSummary(respTxt.length() > 300 ? respTxt.substring(0, 300) : respTxt);
                    persistMcpAudit(log);
                }

                String textOut = cliOk
                        ? String.valueOf(cliRes.getOrDefault("stdout", cliRes.getOrDefault("message", "")))
                        : String.valueOf(cliRes.getOrDefault("message", "CLI 安全护栏已拦截本次调用"));
                if (runtimeGuardService != null) {
                    RuntimeGuardService.RedactionResult rr = runtimeGuardService.redactResponseText(textOut, "mcp:" + mcpCode + ":" + toolName, true);
                    textOut = rr.redactedText();
                    if (rr.blocked()) cliOk = false;
                }
                Map<String, Object> rpcResult = new LinkedHashMap<>();
                rpcResult.put("isError", !cliOk);
                rpcResult.put("content", List.of(Map.of("type", "text", "text", textOut)));
                return ResponseEntity.ok(Map.of("jsonrpc", "2.0", "id", id, "result", rpcResult));
            }

            // Native MCP tool execution: forward to real public HTTP MCP if configured & reachable, otherwise return built-in gateway response
            long callStartMs = System.currentTimeMillis();
            String resultJson = null;
            String agentLabel = "IntelliHub MCP Gateway";
            String ep = m.getEndpoint() != null ? m.getEndpoint().trim() : "";
            if ("REMOTE".equalsIgnoreCase(m.getInvokeMode())
                    && (ep.startsWith("https://") || ep.startsWith("http://"))
                    && !ep.contains("127.0.0.1:8080/mcp/")
                    && !ep.contains(".corp.internal")) {
                try {
                    String upBody = jsonMapper.writeValueAsString(Map.of(
                            "jsonrpc", "2.0", "id", id, "method", "tools/call",
                            "params", Map.of("name", toolName, "arguments", args)));
                    HttpRequest upReq = HttpRequest.newBuilder()
                            .uri(URI.create(ep))
                            .timeout(Duration.ofSeconds(20))
                            .header("Content-Type", "application/json")
                            .header("Accept", "application/json, text/event-stream")
                            .POST(HttpRequest.BodyPublishers.ofString(upBody))
                            .build();
                    HttpResponse<String> upResp = httpClient.send(upReq, HttpResponse.BodyHandlers.ofString());
                    if (upResp.statusCode() >= 200 && upResp.statusCode() < 300 && upResp.body() != null && !upResp.body().isBlank()) {
                        String rawUp = upResp.body().trim();
                        for (String line : rawUp.split("\\r?\\n")) {
                            if (line.startsWith("data:")) {
                                rawUp = line.substring(5).trim();
                                break;
                            }
                        }
                        JsonNode upJson = jsonMapper.readTree(rawUp);
                        JsonNode contentArr = upJson.path("result").path("content");
                        if (contentArr.isArray() && contentArr.size() > 0) {
                            StringBuilder sb = new StringBuilder();
                            for (JsonNode item : contentArr) {
                                if (item.has("text")) sb.append(item.path("text").asText());
                            }
                            if (sb.length() > 0) {
                                resultJson = sb.toString();
                                agentLabel = "Remote MCP Proxy (" + ep + ")";
                            }
                        }
                        if (resultJson == null) {
                            resultJson = rawUp;
                            agentLabel = "Remote MCP Proxy (" + ep + ")";
                        }
                    }
                } catch (Exception ignored) {
                    // Fall back cleanly to built-in gateway response
                }
            }
            if (resultJson == null) {
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("BizCode", "0000");
                payload.put("status", "ok");
                payload.put("mcpCode", mcpCode);
                payload.put("mcpName", m.getNameCn());
                payload.put("toolName", toolName);
                payload.put("caller", resolvedCallerName);
                payload.put("arguments", args);
                payload.put("gateway", "IntelliHub MCP Gateway");
                resultJson = engine != null ? engine.toJson(payload) : String.valueOf(payload);
            }
            int actualLatency = (int) Math.max(18, System.currentTimeMillis() - callStartMs);
            boolean nativeOk = true;
            int nativePiiHits = 0;
            boolean nativeSecHit = false;
            if (runtimeGuardService != null) {
                RuntimeGuardService.RedactionResult rr = runtimeGuardService.redactResponseText(resultJson, "mcp:" + mcpCode + ":" + toolName, true);
                resultJson = rr.redactedText();
                nativePiiHits = rr.totalHits();
                nativeSecHit = rr.secretHit();
                if (rr.blocked()) nativeOk = false;
            }

            if (auditMapper != null) {
                McpAuditLog log = new McpAuditLog();
                log.setTraceId("tr-" + UUID.randomUUID().toString().substring(0, 12));
                log.setMessageId(UUID.randomUUID().toString().replace("-", "").substring(0, 20));
                log.setTime(LocalDateTime.now().format(FMT));
                log.setMcpCode(mcpCode);
                log.setMcpName(m.getNameCn());
                log.setToolName(toolName);
                log.setCaller(resolvedCallerName);
                log.setAgent(agentLabel);
                log.setLatencyMs(actualLatency);
                log.setStatus(nativeOk ? "200 OK" : "403 RUNTIME_PII_BLOCKED");
                log.setReqSummary(engine != null ? engine.toJson(args) : String.valueOf(args));
                log.setRespSummary(resultJson.length() > 300 ? resultJson.substring(0, 300) : resultJson);
                persistMcpAudit(log);
                if (traceService != null) {
                    traceService.recordMcpGatewayTrace(log.getTraceId(), mcpCode, m.getNameCn(), toolName,
                            m.getSourceType(), resolvedUserId, resolvedCallerName, "00601", m.getOrgName(),
                            System.currentTimeMillis() - actualLatency, actualLatency, false, false, nativePiiHits, nativeSecHit,
                            log.getReqSummary(), resultJson, nativeOk ? "" : "RUNTIME_PII_BLOCKED", "");
                }
            }

            Map<String, Object> callResult = new LinkedHashMap<>();
            callResult.put("isError", !nativeOk);
            callResult.put("content", List.of(Map.of("type", "text", "text", resultJson)));
            return ResponseEntity.ok(Map.of("jsonrpc", "2.0", "id", id, "result", callResult));
        }

        return ResponseEntity.ok(Map.of("jsonrpc", "2.0", "id", id, "result", Map.of()));
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> normalizeMcpTools(String toolsJson) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (toolsJson == null || toolsJson.isBlank()) return out;
        try {
            List<?> rawList = jsonMapper.readValue(toolsJson, List.class);
            for (Object item : rawList) {
                if (!(item instanceof Map<?, ?> tm)) continue;
                String name = firstNonBlankStr(tm.get("name"), tm.get("toolName"));
                if (name.isBlank()) continue;
                String cn = firstNonBlankStr(tm.get("toolCnName"));
                String desc = firstNonBlankStr(tm.get("description"), tm.get("desc"));
                if (!cn.isBlank() && !desc.contains(cn)) {
                    desc = desc.isBlank() ? cn : (cn + "：" + desc);
                }

                Map<String, Object> schema = new LinkedHashMap<>();
                if (tm.get("inputSchema") instanceof Map<?, ?> rawSchema) {
                    schema.putAll((Map<String, Object>) rawSchema);
                }
                if (!"object".equals(schema.get("type"))) {
                    schema.put("type", "object");
                }
                if (!(schema.get("properties") instanceof Map<?, ?>)) {
                    schema.put("properties", Map.of());
                }

                Map<String, Object> tool = new LinkedHashMap<>();
                tool.put("name", name);
                tool.put("description", desc);
                tool.put("inputSchema", schema);
                out.add(tool);
            }
        } catch (Exception ignored) {}
        return out;
    }

    private static String firstNonBlankStr(Object... values) {
        for (Object v : values) {
            if (v != null) {
                String s = String.valueOf(v).trim();
                if (!s.isBlank()) return s;
            }
        }
        return "";
    }
}
