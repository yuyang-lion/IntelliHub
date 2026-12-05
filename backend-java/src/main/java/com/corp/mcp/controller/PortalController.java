package com.corp.mcp.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.corp.mcp.entity.*;
import com.corp.mcp.mapper.*;
import com.corp.mcp.service.BpmnWorkflowEngine;
import com.corp.mcp.service.IamMemoryStore;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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
    private final BpmnWorkflowEngine engine;
    private final IamMemoryStore iam;

    public PortalController(McpServiceMapper mcpMapper, McpSubscriptionMapper subMapper,
                            McpOrderMapper orderMapper, McpAuditLogMapper auditMapper,
                            BpmnWorkflowEngine engine, IamMemoryStore iam) {
        this.mcpMapper = mcpMapper;
        this.subMapper = subMapper;
        this.orderMapper = orderMapper;
        this.auditMapper = auditMapper;
        this.engine = engine;
        this.iam = iam;
    }

    private String maskToken(String tok) {
        if (tok == null || tok.length() < 10) return "****";
        return tok.substring(0, 10) + "****" + tok.substring(tok.length() - 4);
    }

    private Map<String, Object> toView(McpService m) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("mcpCode", m.getMcpCode());
        map.put("appCode", m.getAppCode());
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
        map.put("updatedAt", m.getUpdatedAt());
        map.put("docs", List.of(Map.of("name", m.getNameCn() + "_接入规范_v2.0.docx", "size", "1.42 MB")));
        try {
            map.put("tools", new com.fasterxml.jackson.databind.ObjectMapper().readValue(
                    m.getToolsJson() != null ? m.getToolsJson() : "[]", List.class));
        } catch (Exception e) {
            map.put("tools", List.of());
        }
        return map;
    }

    @GetMapping("/api/v1/market/mcps")
    public Map<String, Object> marketList(@RequestParam(required = false) String q,
                                          @RequestParam(required = false) String categoryId,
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
                .eq(McpService::getMarketStatus, "LISTED"));
        List<Map<String, Object>> items = list.stream()
                .filter(m -> !Boolean.TRUE.equals(mine) || mineCodes.contains(m.getMcpCode()))
                .filter(m -> categoryId == null || categoryId.isBlank() || categoryId.equals(m.getCategoryId()))
                .filter(m -> !Boolean.TRUE.equals(featured) || Boolean.TRUE.equals(m.getFeatured()))
                .filter(m -> invokeMode == null || invokeMode.isBlank() || invokeMode.equals(m.getInvokeMode()))
                .filter(m -> transport == null || transport.isBlank() || (m.getTransportJson() != null && m.getTransportJson().contains(transport)))
                .filter(m -> q == null || q.isBlank() ||
                        m.getNameCn().toLowerCase().contains(q.toLowerCase()) ||
                        m.getNameEn().toLowerCase().contains(q.toLowerCase()) ||
                        m.getMcpCode().toLowerCase().contains(q.toLowerCase()))
                .map(this::toView)
                .toList();
        return Map.of("items", items);
    }

    @GetMapping("/api/v1/market/mcps/{code}")
    public ResponseEntity<?> marketDetail(@PathVariable String code) {
        McpService m = mcpMapper.selectById(code);
        if (m == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "服务不存在"));
        Map<String, Object> v = toView(m);
        List<Map<String, Object>> subs = subMapper.selectList(new LambdaQueryWrapper<McpSubscription>()
                .eq(McpSubscription::getMcpCode, code)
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
        return ResponseEntity.ok(v);
    }

    @GetMapping("/api/v1/subscriptions")
    public Map<String, Object> listSubs() {
        List<McpSubscription> subs = subMapper.selectList(null);
        List<Map<String, Object>> items = subs.stream().map(s -> {
            McpService m = mcpMapper.selectById(s.getMcpCode());
            Map<String, Object> sm = new LinkedHashMap<>();
            sm.put("id", s.getId());
            sm.put("mcpCode", s.getMcpCode());
            sm.put("mcpName", m != null ? m.getNameCn() : s.getMcpCode());
            sm.put("grantType", s.getGrantType());
            sm.put("appCode", s.getAppCode());
            sm.put("appName", s.getAppName());
            sm.put("tokenMasked", maskToken(s.getToken()));
            sm.put("graceOldToken", s.getGraceOldToken() != null ? maskToken(s.getGraceOldToken()) : null);
            sm.put("remainingQuota", s.getRemainingQuota());
            sm.put("totalQuota", s.getTotalQuota());
            sm.put("expireAt", s.getExpireAt());
            sm.put("status", s.getStatus());
            return sm;
        }).toList();
        return Map.of("items", items);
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
        sub.setUserId(String.valueOf(iam.currentUser.get("userId")));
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
        String appName = iam.apps.stream().filter(a -> appCode.equals(a.get("appCode")))
                .map(a -> String.valueOf(a.get("appName"))).findFirst().orElse(appCode);

        if ("SMS_FAST".equals(mode)) {
            McpSubscription sub = new McpSubscription();
            sub.setId("SUB" + System.currentTimeMillis() % 100000000);
            sub.setMcpCode(mcpCode);
            sub.setGrantType("FORMAL");
            sub.setAppCode(appCode);
            sub.setAppName(appName);
            sub.setUserId(String.valueOf(iam.currentUser.get("userId")));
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
        order.setApplicantId("u_external_req");
        order.setApplicantName(String.valueOf(iam.currentUser.get("name")));
        order.setOrgCode("00601");
        order.setStatus("PENDING");
        order.setReason(String.valueOf(body.getOrDefault("reason", "业务智能体接入申请")));
        order.setCreatedAt(LocalDateTime.now().format(DT_MIN));
        orderMapper.insert(order);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("fastApproved", false, "order", order, "message", "授权工单 " + order.getOrderNo() + " 已提交，请在 C04 审批工作台审批"));
    }

    @PostMapping("/api/v1/subscriptions/{id}/rotate")
    public ResponseEntity<?> rotateSub(@PathVariable String id) {
        McpSubscription sub = subMapper.selectById(id);
        if (sub == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "订阅不存在"));
        String newTok = "mcp_live_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
        sub.setGraceOldToken(sub.getToken());
        sub.setToken(newTok);
        subMapper.updateById(sub);
        return ResponseEntity.ok(Map.of("newToken", newTok, "message", "密钥轮换成功，旧密钥保留 24 小时双活过渡期"));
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

        boolean isHighRisk = toolName.contains("adjust") || toolName.contains("high_risk");
        if (isHighRisk && !hitlConfirmed) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    "error", "MCP_HITL_REQUIRED",
                    "message", "高危工具需人工二次确认 (HITL) 后方可放行"
            ));
        }

        McpAuditLog log = new McpAuditLog();
        log.setTraceId("tr-" + UUID.randomUUID().toString().substring(0, 12));
        log.setMessageId(UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        log.setTime(LocalDateTime.now().format(FMT));
        log.setMcpCode(code);
        log.setMcpName(m != null ? m.getNameCn() : code);
        log.setToolName(toolName);
        log.setCaller(String.valueOf(iam.currentUser.get("name")));
        log.setAgent("Tool Inspector (Spring Boot Gateway)");
        log.setLatencyMs(64);
        log.setStatus("200 OK");
        log.setReqSummary(engine.toJson(body.get("arguments")));
        log.setRespSummary("{\"BizCode\":\"0000\",\"status\":\"ok\"}");
        auditMapper.insert(log);

        return ResponseEntity.ok(Map.of(
                "statusCode", 200,
                "latencyMs", 64,
                "messageId", log.getMessageId(),
                "result", Map.of("BizCode", "0000", "status", "ok", "toolName", toolName, "echoedArgs", body.getOrDefault("arguments", Map.of()))
        ));
    }

    @PostMapping("/api/v1/playground/chat")
    public Map<String, Object> playgroundChat(@RequestBody Map<String, Object> body) {
        String prompt = String.valueOf(body.getOrDefault("prompt", ""));
        String model = String.valueOf(body.getOrDefault("model", "Qwen3-Coder-480B"));
        boolean hitlApproved = Boolean.TRUE.equals(body.get("hitlApproved"));

        if ((prompt.contains("调账") || prompt.contains("退费")) && !hitlApproved) {
            return Map.of(
                    "hitlRequired", true,
                    "mcpName", "综合业务查询办理 MCP",
                    "toolName", "account-balance-adjust",
                    "args", Map.of("ServiceNumber", "13800138000", "AmountYuan", 200, "Reason", prompt),
                    "text", "检测到高危资金调账意图，MCP Gateway 已拦截调用并请求人工二次确认（HITL）。"
            );
        }
        if (prompt.contains("图表") || prompt.contains("柱状图") || prompt.contains("对比")) {
            return Map.of(
                    "toolCall", Map.of("mcpName", "智能图表处理 MCP", "toolName", "generate_bar_chart", "latencyMs", 156, "status", "SUCCESS", "arguments", Map.of("title", "核心业务线调用量对比"), "result", Map.of("status", "success")),
                    "chart", Map.of("title", "2026 核心业务线 MCP 调用量对比（万次）", "bars", List.of(
                            Map.of("label", "智慧办公", "value", 146.7, "color", "#1677FF"),
                            Map.of("label", "营销支撑", "value", 118.2, "color", "#0EA5E9"),
                            Map.of("label", "云网运维", "value", 89.5, "color", "#10B981"),
                            Map.of("label", "数据洞察", "value", 67.4, "color", "#8B5CF6")
                    )),
                    "text", "已通过 " + model + " 调用「智能图表处理 MCP」完成实时聚合与柱状图渲染。"
            );
        }
        return Map.of(
                "toolCall", Map.of("mcpName", "综合业务查询办理 MCP", "toolName", "order-business-query", "latencyMs", 92, "status", "SUCCESS", "arguments", Map.of("query", prompt), "result", Map.of("BizCode", "0000", "status", "ACTIVE")),
                "text", hitlApproved ? "✓ 人工确认已放行，高危调账操作执行成功（流水号 ADJ20261204009）。" : ("已通过 " + model + " 调用企业 MCP 网关完成查询并返回结果。")
        );
    }

    @PostMapping("/mcp/v1/{mcpCode}")
    public Map<String, Object> mcpGateway(@PathVariable String mcpCode, @RequestBody Map<String, Object> rpc) {
        String method = String.valueOf(rpc.getOrDefault("method", "ping"));
        Object id = rpc.getOrDefault("id", 1);
        McpService m = mcpMapper.selectById(mcpCode);
        if ("initialize".equals(method)) {
            return Map.of("jsonrpc", "2.0", "id", id, "result", Map.of(
                    "protocolVersion", "2025-03-26",
                    "serverInfo", Map.of("name", m != null ? m.getNameEn() : mcpCode, "version", "2.2.0-java")
            ));
        }
        return Map.of("jsonrpc", "2.0", "id", id, "result", Map.of("status", "ok", "mcpCode", mcpCode, "gateway", "Spring Boot 3 MCP Gateway"));
    }
}
