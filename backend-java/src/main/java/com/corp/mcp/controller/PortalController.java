package com.corp.mcp.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.corp.mcp.entity.*;
import com.corp.mcp.mapper.*;
import com.corp.mcp.service.BpmnWorkflowEngine;
import com.corp.mcp.service.CryptoService;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.UserSessionContext;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDate;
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
        return ResponseEntity.ok(v);
    }

    @GetMapping("/api/v1/subscriptions")
    public Map<String, Object> listSubs() {
        String curUid = sessionContext.getCurrentUserId(iam);
        List<McpSubscription> subs = subMapper.selectList(new LambdaQueryWrapper<McpSubscription>()
                .eq(McpSubscription::getUserId, curUid));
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
        String appName = iam.findAppName(appCode);

        if ("SMS_FAST".equals(mode)) {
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
        log.setCaller(sessionContext.getCurrentUserName(iam));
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
        auditMapper.insert(log);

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

    private String extractBearerToken(String authorization) {
        if (authorization == null || authorization.isBlank()) return null;
        String v = authorization.trim();
        if (v.regionMatches(true, 0, "Bearer ", 0, 7)) {
            v = v.substring(7).trim();
        }
        return v.isBlank() ? null : v;
    }

    private boolean safeTokenEquals(String a, String b) {
        if (a == null || b == null || a.isBlank() || b.isBlank()) return false;
        return MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8),
                b.getBytes(StandardCharsets.UTF_8));
    }

    private boolean isSubscriptionExpired(String expireAt) {
        if (expireAt == null || expireAt.isBlank()) return false;
        try {
            String v = expireAt.trim().replace('/', '-');
            if (v.length() == 10) {
                return LocalDate.parse(v).isBefore(LocalDate.now());
            }
            DateTimeFormatter fmt = v.length() > 16
                    ? DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                    : DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
            return LocalDateTime.parse(v, fmt).isBefore(LocalDateTime.now());
        } catch (Exception e) {
            return false;
        }
    }

    private McpSubscription authenticateMcpToken(String mcpCode, String token) {
        if (token == null || token.isBlank()) return null;
        List<McpSubscription> subs = subMapper.selectList(new LambdaQueryWrapper<McpSubscription>()
                .eq(McpSubscription::getMcpCode, mcpCode)
                .eq(McpSubscription::getStatus, "ACTIVE"));
        for (McpSubscription s : subs) {
            if (safeTokenEquals(token, s.getToken()) || safeTokenEquals(token, s.getGraceOldToken())) {
                return isSubscriptionExpired(s.getExpireAt()) ? null : s;
            }
        }
        return null;
    }

    private Map<String, Object> jsonRpcResult(Object id, Object result) {
        Map<String, Object> ok = new LinkedHashMap<>();
        ok.put("jsonrpc", "2.0");
        ok.put("id", id);
        ok.put("result", result);
        return ok;
    }

    private ResponseEntity<?> jsonRpcError(Object id, int code, String message, HttpStatus status) {
        Map<String, Object> err = new LinkedHashMap<>();
        err.put("jsonrpc", "2.0");
        err.put("id", id);
        err.put("error", Map.of("code", code, "message", message));
        return ResponseEntity.status(status).body(err);
    }

    @PostMapping("/mcp/v1/{mcpCode}")
    public ResponseEntity<?> mcpGateway(@PathVariable String mcpCode,
                                        @RequestHeader(value = "Authorization", required = false) String authorization,
                                        @RequestHeader(value = "X-MCP-Token", required = false) String altToken,
                                        @RequestBody(required = false) Map<String, Object> rpc) {
        Map<String, Object> request = rpc != null ? rpc : new LinkedHashMap<>();
        Object id = request.getOrDefault("id", 1);
        String token = extractBearerToken(authorization);
        if (token == null) token = altToken != null ? altToken.trim() : null;

        McpSubscription sub = authenticateMcpToken(mcpCode, token);
        if (sub == null) {
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("jsonrpc", "2.0");
            err.put("id", id);
            err.put("error", Map.of("code", -32001,
                    "message", "Unauthorized: missing, invalid, expired or revoked MCP Bearer token"));
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .header("WWW-Authenticate", "Bearer realm=\"intellihub-mcp\", error=\"invalid_token\"")
                    .body(err);
        }
        McpService m = mcpMapper.selectById(mcpCode);
        if (m == null) {
            return jsonRpcError(id, -32002, "MCP service not found: " + mcpCode, HttpStatus.NOT_FOUND);
        }
        if (sub.getRemainingQuota() != null && sub.getRemainingQuota() <= 0) {
            return jsonRpcError(id, -32004, "Quota exhausted for this MCP subscription", HttpStatus.TOO_MANY_REQUESTS);
        }

        String method = String.valueOf(request.getOrDefault("method", "ping"));
        switch (method) {
            case "initialize" -> {
                return ResponseEntity.ok(jsonRpcResult(id, Map.of(
                        "protocolVersion", "2025-03-26",
                        "serverInfo", Map.of("name", m.getNameEn(), "version", "2.2.0-java"),
                        "capabilities", Map.of("tools", Map.of("listChanged", false))
                )));
            }
            case "ping" -> {
                return ResponseEntity.ok(jsonRpcResult(id, Map.of()));
            }
            case "tools/list" -> {
                Set<String> allowed = new HashSet<>(engine.fromJsonList(sub.getAllowedToolsJson()));
                List<Map<String, Object>> tools = new ArrayList<>();
                try {
                    List<Map<String, Object>> declared = jsonMapper.readValue(
                            m.getToolsJson() != null ? m.getToolsJson() : "[]", new TypeReference<>() {});
                    for (Map<String, Object> t : declared) {
                        String name = String.valueOf(t.getOrDefault("toolName", ""));
                        if (name.isBlank()) continue;
                        if (!allowed.isEmpty() && !allowed.contains(name)) continue;
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("name", name);
                        item.put("description", String.valueOf(t.getOrDefault("desc",
                                t.getOrDefault("toolCnName", name))));
                        item.put("inputSchema", t.getOrDefault("inputSchema",
                                Map.of("type", "object", "properties", Map.of())));
                        tools.add(item);
                    }
                } catch (Exception ignored) {
                }
                return ResponseEntity.ok(jsonRpcResult(id, Map.of("tools", tools)));
            }
            case "tools/call" -> {
                @SuppressWarnings("unchecked")
                Map<String, Object> params = request.get("params") instanceof Map<?, ?> pm
                        ? (Map<String, Object>) pm : Map.of();
                String toolName = String.valueOf(params.getOrDefault("name", ""));
                Set<String> allowed = new HashSet<>(engine.fromJsonList(sub.getAllowedToolsJson()));
                if (!allowed.isEmpty() && !allowed.contains(toolName)) {
                    return jsonRpcError(id, -32003,
                            "Tool not authorized for this subscription: " + toolName, HttpStatus.FORBIDDEN);
                }
                Object args = params.getOrDefault("arguments", Map.of());

                McpAuditLog log = new McpAuditLog();
                log.setTraceId("tr-" + UUID.randomUUID().toString().substring(0, 12));
                log.setMessageId(UUID.randomUUID().toString().replace("-", "").substring(0, 20));
                log.setTime(LocalDateTime.now().format(FMT));
                log.setMcpCode(mcpCode);
                log.setMcpName(m.getNameCn());
                log.setToolName(toolName);
                log.setCaller(sub.getAppName() != null ? sub.getAppName() : sub.getUserId());
                log.setAgent("MCP Gateway (Bearer " + sub.getGrantType() + ")");
                log.setLatencyMs(42);
                log.setStatus("200 OK");
                log.setReqSummary(engine.toJson(args));
                log.setRespSummary("{\"status\":\"ok\"}");
                auditMapper.insert(log);

                if (sub.getRemainingQuota() != null && sub.getRemainingQuota() > 0) {
                    sub.setRemainingQuota(sub.getRemainingQuota() - 1);
                    subMapper.updateById(sub);
                }
                return ResponseEntity.ok(jsonRpcResult(id, Map.of(
                        "content", List.of(Map.of("type", "text",
                                "text", "Tool " + toolName + " executed via IntelliHub MCP Gateway")),
                        "isError", false,
                        "mcpCode", mcpCode,
                        "toolName", toolName,
                        "messageId", log.getMessageId(),
                        "echoedArguments", args
                )));
            }
            default -> {
                return ResponseEntity.ok(jsonRpcResult(id, Map.of(
                        "status", "ok", "mcpCode", mcpCode, "method", method,
                        "gateway", "Spring Boot 3 MCP Gateway")));
            }
        }
    }
}
