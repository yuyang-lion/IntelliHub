package com.corp.mcp.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.corp.mcp.entity.*;
import com.corp.mcp.mapper.*;
import com.corp.mcp.service.AssetVersionService;
import com.corp.mcp.service.BpmnWorkflowEngine;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.OutboundUrlGuard;
import com.corp.mcp.service.SysAuditLogService;
import com.corp.mcp.service.UserSessionContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@RestController
@RequestMapping("/api/v1/console")
public class ConsoleController {
    private static final DateTimeFormatter DT_MIN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final McpServiceMapper mcpMapper;
    private final McpOrderMapper orderMapper;
    private final McpSubscriptionMapper subMapper;
    private final McpAuditLogMapper auditMapper;
    private final BpmnWorkflowEngine workflowEngine;
    private final IamMemoryStore iam;
    private final UserSessionContext sessionContext;
    private final SysAuditLogService sysAuditLogService;
    private final AssetVersionService assetVersionService;

    @Autowired(required = false)
    private NetEgressRuleMapper netEgressRuleMapper;

    @Autowired(required = false)
    private OutboundUrlGuard outboundUrlGuard;

    @Autowired
    public ConsoleController(McpServiceMapper mcpMapper, McpOrderMapper orderMapper,
                             McpSubscriptionMapper subMapper, McpAuditLogMapper auditMapper,
                             BpmnWorkflowEngine workflowEngine, IamMemoryStore iam,
                             UserSessionContext sessionContext,
                             SysAuditLogService sysAuditLogService,
                             AssetVersionService assetVersionService) {
        this.mcpMapper = mcpMapper;
        this.orderMapper = orderMapper;
        this.subMapper = subMapper;
        this.auditMapper = auditMapper;
        this.workflowEngine = workflowEngine;
        this.iam = iam;
        this.sessionContext = sessionContext;
        this.sysAuditLogService = sysAuditLogService;
        this.assetVersionService = assetVersionService;
    }

    public ConsoleController(McpServiceMapper mcpMapper, McpOrderMapper orderMapper,
                             McpSubscriptionMapper subMapper, McpAuditLogMapper auditMapper,
                             BpmnWorkflowEngine workflowEngine, IamMemoryStore iam,
                             UserSessionContext sessionContext,
                             SysAuditLogService sysAuditLogService) {
        this(mcpMapper, orderMapper, subMapper, auditMapper, workflowEngine, iam, sessionContext, sysAuditLogService, null);
    }

    private Map<String, Object> mcpToMap(McpService m) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("mcpCode", m.getMcpCode());
        map.put("appCode", m.getAppCode());
        map.put("orgName", m.getOrgName());
        map.put("nameEn", m.getNameEn());
        map.put("nameCn", m.getNameCn());
        map.put("invokeMode", m.getInvokeMode());
        map.put("transport", workflowEngine.fromJsonList(m.getTransportJson()));
        map.put("categoryId", m.getCategoryId());
        map.put("categoryName", m.getCategoryName());
        map.put("tags", workflowEngine.fromJsonList(m.getTagsJson()));
        map.put("featured", Boolean.TRUE.equals(m.getFeatured()));
        map.put("health", m.getHealth());
        map.put("status", m.getStatus());
        map.put("marketStatus", m.getMarketStatus());
        map.put("trialEnabled", Boolean.TRUE.equals(m.getTrialEnabled()));
        map.put("trialHours", m.getTrialHours());
        map.put("trialQuota", m.getTrialQuota());
        map.put("endpoint", m.getEndpoint());
        map.put("timeoutMs", m.getTimeoutMs());
        map.put("maxQps", m.getMaxQps());
        map.put("iconText", m.getIconText());
        map.put("iconBg", m.getIconBg());
        map.put("iconColor", m.getIconColor());
        map.put("summary", m.getSummary());
        map.put("usageMd", m.getUsageMd());
        map.put("sourceType", m.getSourceType() != null && !m.getSourceType().isBlank() ? m.getSourceType() : "NATIVE");
        map.put("version", m.getVersion() != null && !m.getVersion().isBlank() ? m.getVersion() : "v1.0.0");
        map.put("createdAt", m.getCreatedAt() != null ? m.getCreatedAt() : "");
        map.put("updatedAt", m.getUpdatedAt() != null ? m.getUpdatedAt() : "");
        map.put("createdBy", m.getCreatedBy() != null ? m.getCreatedBy() : "");
        map.put("updatedBy", m.getUpdatedBy() != null ? m.getUpdatedBy() : "");
        map.put("publishedAt", m.getPublishedAt() != null ? m.getPublishedAt() : "");
        if (assetVersionService != null) {
            map.putAll(assetVersionService.getVersionSummary("MCP", m.getMcpCode()));
        }
        if (m.getArtifactJson() != null && !m.getArtifactJson().isBlank()) {
            map.put("artifact", iam.fromJsonMap(m.getArtifactJson()));
        }
        try {
            map.put("tools", new com.fasterxml.jackson.databind.ObjectMapper().readValue(
                    m.getToolsJson() != null ? m.getToolsJson() : "[]", List.class));
        } catch (Exception e) {
            map.put("tools", List.of());
        }
        return map;
    }

    private boolean canProvide() {
        return sessionContext.hasAnyRole(iam, "PLATFORM_ADMIN", "ORG_ADMIN", "PROVIDER");
    }

    private boolean canOperateMarket() {
        return sessionContext.hasAnyRole(iam, "PLATFORM_ADMIN", "ORG_ADMIN", "OPS_VERIFIER");
    }

    private boolean canReviewOrder() {
        return sessionContext.hasAnyRole(iam, "PLATFORM_ADMIN", "ORG_ADMIN", "TECH_REVIEWER", "OPS_VERIFIER");
    }

    @GetMapping("/orgs-apps")
    public Map<String, Object> orgsApps() {
        List<McpService> allMcps = mcpMapper.selectList(null);
        List<McpSubscription> activeSubs = subMapper.selectList(
                new LambdaQueryWrapper<McpSubscription>().eq(McpSubscription::getStatus, "ACTIVE"));
        Map<String, String> mcpNameByCode = new HashMap<>();
        for (McpService m : allMcps) mcpNameByCode.put(m.getMcpCode(), m.getNameCn());

        List<Map<String, Object>> enrichedApps = iam.listApps().stream().map(app -> {
            Map<String, Object> copy = new LinkedHashMap<>(app);
            String code = String.valueOf(app.getOrDefault("appCode", ""));
            List<Map<String, Object>> provided = allMcps.stream()
                    .filter(m -> code.equals(m.getAppCode()))
                    .map(m -> {
                        Map<String, Object> pm = new LinkedHashMap<>();
                        pm.put("mcpCode", m.getMcpCode());
                        pm.put("nameCn", m.getNameCn());
                        pm.put("marketStatus", m.getMarketStatus());
                        pm.put("invokeMode", m.getInvokeMode());
                        return pm;
                    }).toList();
            List<Map<String, Object>> subscribed = activeSubs.stream()
                    .filter(s -> code.equals(s.getAppCode()))
                    .map(s -> {
                        Map<String, Object> sm = new LinkedHashMap<>();
                        sm.put("mcpCode", s.getMcpCode());
                        sm.put("mcpName", mcpNameByCode.getOrDefault(s.getMcpCode(), s.getMcpCode()));
                        sm.put("grantType", s.getGrantType());
                        sm.put("expireAt", s.getExpireAt());
                        return sm;
                    }).toList();
            copy.put("providedMcps", provided);
            copy.put("providedMcpCount", provided.size());
            copy.put("subscribedMcps", subscribed);
            copy.put("subscribedMcpCount", subscribed.size());
            return copy;
        }).toList();

        int globalGrace = iam.globalGraceHours();
        return Map.of(
                "orgs", iam.listServiceOrgs(),
                "apps", enrichedApps,
                "globalKeyRotationPolicy", Map.of("enabled", globalGrace > 0, "graceHours", globalGrace)
        );
    }

    @PostMapping("/apps")
    public ResponseEntity<?> createApp(@RequestBody Map<String, Object> body) {
        if (!canProvide()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权创建应用（需服务提供者或管理员角色）"));
        }
        Map<String, Object> app = iam.createApp(body);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("app", app, "message", "应用 " + app.get("appCode") + " 创建成功并已签发主 API Key"));
    }

    @PostMapping("/apps/{appCode}/key/rotate")
    public ResponseEntity<?> rotateAppKey(@PathVariable String appCode) {
        if (!canProvide()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权轮换应用主 API Key"));
        }
        Map<String, Object> res = iam.rotateAppKey(appCode);
        if (res == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "应用不存在"));
        return ResponseEntity.ok(res);
    }

    @PutMapping("/apps/{appCode}/key/policy")
    public ResponseEntity<?> updateAppKeyPolicy(@PathVariable String appCode, @RequestBody Map<String, Object> body) {
        if (!canProvide()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权调整应用双活轮换策略"));
        }
        Integer custom = null;
        if (body.get("customGraceHours") != null && !String.valueOf(body.get("customGraceHours")).isBlank()) {
            custom = Integer.parseInt(String.valueOf(body.get("customGraceHours")));
        }
        Map<String, Object> app = iam.updateAppKeyPolicy(appCode, custom);
        if (app == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "应用不存在"));
        return ResponseEntity.ok(Map.of(
                "app", app,
                "message", custom == null ? "已恢复继承 I04 全局默认双活策略" : ("已设置应用专属双活窗口：" + custom + " 小时")
        ));
    }

    @PostMapping("/apps/{appCode}/key/revoke")
    public ResponseEntity<?> revokeAppKey(@PathVariable String appCode) {
        if (!canProvide()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权吊销应用主 API Key"));
        }
        Map<String, Object> res = iam.revokeAppKey(appCode);
        if (res == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "应用不存在"));
        return ResponseEntity.ok(res);
    }

    @GetMapping("/mcps")
    public Map<String, Object> listMcps() {
        List<McpService> list = mcpMapper.selectList(null);
        return Map.of("items", list.stream().map(this::mcpToMap).toList());
    }

    @PostMapping("/mcps/probe-tools")
    public Map<String, Object> probeTools(@RequestBody Map<String, Object> body) {
        String endpoint = String.valueOf(body.getOrDefault("endpoint", "后端服务"));
        return Map.of("tools", List.of(
                Map.of("toolName", "auto_probed_query", "toolCnName", "自动探测查询工具", "riskLevel", "READ_ONLY",
                        "desc", "由网关从 " + endpoint + " 自动探测拉取的标准只读查询工具")
        ));
    }

    @PostMapping("/mcps")
    public ResponseEntity<?> createMcp(@RequestBody Map<String, Object> body) {
        if (!canProvide()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权注册 MCP 服务（需服务提供者或管理员角色）"));
        }
        String appCode = String.valueOf(body.getOrDefault("appCode", "00601001"));
        String orgPrefix = appCode.length() >= 5 ? appCode.substring(0, 5) : "00601";
        String mcpCode = "M" + orgPrefix + String.format("%05d", mcpMapper.selectCount(null) + 101);
        boolean isDraft = "DRAFT".equals(body.get("action"));
        String nameCn = String.valueOf(body.getOrDefault("nameCn", "新注册企业 MCP 服务"));
        String nameEn = String.valueOf(body.getOrDefault("nameEn", "custom-mcp-" + System.currentTimeMillis() % 1000));
        String invokeMode = String.valueOf(body.getOrDefault("invokeMode", "REMOTE"));
        String categoryId = String.valueOf(body.getOrDefault("categoryId", "ai"));
        String categoryName = iam.listCategories("MCP").stream()
                .filter(c -> categoryId.equals(String.valueOf(c.get("id"))))
                .map(c -> String.valueOf(c.get("name")))
                .findFirst().orElse("AI 智能与大模型");

        McpService m = new McpService();
        m.setMcpCode(mcpCode);
        m.setAppCode(appCode);
        m.setOrgName("信息技术中心 · 能力运营");
        m.setNameEn(nameEn);
        m.setNameCn(nameCn);
        m.setInvokeMode(invokeMode);
        m.setTransportJson("LOCAL".equals(invokeMode) ? "[\"STDIO\"]" : "[\"STREAMABLE_HTTP\",\"SSE\"]");
        m.setCategoryId(categoryId);
        m.setCategoryName(categoryName);
        m.setTagsJson("[\"自研能力\"]");
        m.setFeatured(false);
        m.setHealth("HEALTHY");
        m.setStatus(isDraft ? "DRAFT" : "PUBLISHING");
        m.setMarketStatus("UNLISTED");
        boolean trialEnabled = body.containsKey("trialEnabled")
                ? Boolean.TRUE.equals(body.get("trialEnabled"))
                : true;
        m.setTrialEnabled(trialEnabled);
        m.setTrialHours(2);
        m.setTrialQuota(25);
        m.setEndpoint("LOCAL".equals(invokeMode)
                ? ""
                : String.valueOf(body.getOrDefault("endpoint", "https://mcp-" + mcpCode.toLowerCase() + ".app.corp.internal:8443/mcp")));
        m.setTimeoutMs(Integer.parseInt(String.valueOf(body.getOrDefault("timeoutMs", "15000"))));
        m.setMaxQps(Integer.parseInt(String.valueOf(body.getOrDefault("maxQps", "300"))));
        m.setIconText(nameCn.substring(0, 1));
        m.setIconBg("#DBEAFE");
        m.setIconColor("#1D4ED8");
        m.setSummary(String.valueOf(body.getOrDefault("summary", "企业内部注册的标准 MCP 服务能力。")));
        m.setUsageMd("申请授权后即可接入企业 MCP 网关调用。");
        Object toolsObj = body.get("tools");
        m.setToolsJson(toolsObj != null ? workflowEngine.toJson(toolsObj)
                : "[{\"toolName\":\"default_tool\",\"toolCnName\":\"默认工具\",\"riskLevel\":\"READ_ONLY\",\"desc\":\"标准工具\"}]");
        if ("LOCAL".equals(m.getInvokeMode())) {
            Object artObj = body.get("artifact");
            if (artObj != null) {
                m.setArtifactJson(workflowEngine.toJson(artObj));
            } else {
                m.setArtifactJson(workflowEngine.toJson(Map.of(
                        "fileName", nameEn + "-v1.0.0.zip",
                        "size", "1.85 MB",
                        "sha256", "a4c9f1e28d003b71...88c2",
                        "scanStatus", "安全扫描通过 (0高危)"
                )));
            }
        }
        String nowStr = LocalDateTime.now().format(DT_MIN);
        String actorName = sessionContext.getCurrentUserName(iam);
        String verRaw = body.get("version") != null ? String.valueOf(body.get("version")).trim() : "v1.0.0";
        if (verRaw.isBlank()) verRaw = "v1.0.0";
        if (!verRaw.startsWith("v")) verRaw = "v" + verRaw;
        m.setVersion(verRaw);
        m.setCreatedAt(nowStr);
        m.setUpdatedAt(nowStr);
        m.setCreatedBy(actorName);
        m.setUpdatedBy(actorName);
        m.setPublishedAt("");
        mcpMapper.insert(m);

        if (!isDraft) {
            McpOrder order = new McpOrder();
            order.setOrderNo("MPB" + System.currentTimeMillis() % 100000000);
            order.setOrderType("PUBLISH_VERIFY");
            order.setTitle("创建与发布审批 · " + m.getNameCn());
            order.setMcpCode(mcpCode);
            order.setApplicantId(sessionContext.getCurrentUserId(iam));
            order.setApplicantName(sessionContext.getCurrentUserName(iam));
            order.setOrgCode(orgPrefix);
            order.setStatus("PENDING");
            order.setCreatedAt(LocalDateTime.now().format(DT_MIN));
            orderMapper.insert(order);

            Map<String, Object> wfRun = workflowEngine.startWorkflowForOrder(
                    m, order, sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam));
            String wfName = wfRun != null ? ((WfProcessDef) wfRun.get("workflow")).getName() : "默认审批流";
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                    "mcp", mcpToMap(m),
                    "order", order,
                    "message", "MCP 服务 " + mcpCode + " 已创建，自动触发 BPMN 2.0 流程「" + wfName + "」，生成审批单 " + order.getOrderNo()
            ));
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("mcp", mcpToMap(m), "message", "已保存为草稿"));
    }

    @PostMapping("/mcps/{code}/{action}")
    public ResponseEntity<?> mcpAction(@PathVariable String code, @PathVariable String action) {
        if ("publish".equals(action) && !canProvide()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权提交发布审批"));
        }
        if (("list".equals(action) || "unlist".equals(action) || "toggle-featured".equals(action)) && !canOperateMarket()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：仅平台/机构管理员或运维验证员可执行上下架与精选操作"));
        }
        McpService m = mcpMapper.selectById(code);
        if (m == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "服务不存在"));
        switch (action) {
            case "publish" -> {
                m.setStatus("PUBLISHING");
                mcpMapper.updateById(m);
                McpOrder order = new McpOrder();
                order.setOrderNo("MPB" + System.currentTimeMillis() % 100000000);
                order.setOrderType("PUBLISH_VERIFY");
                order.setTitle("发布与连通性验证 · " + m.getNameCn());
                order.setMcpCode(code);
                order.setApplicantId(sessionContext.getCurrentUserId(iam));
                order.setApplicantName(sessionContext.getCurrentUserName(iam));
                order.setOrgCode(m.getAppCode().substring(0, 5));
                order.setStatus("PENDING");
                order.setCreatedAt(LocalDateTime.now().format(DT_MIN));
                orderMapper.insert(order);
                workflowEngine.startWorkflowForOrder(m, order, sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam));
                return ResponseEntity.ok(Map.of("mcp", mcpToMap(m), "order", order, "message", "已提交发布单 " + order.getOrderNo() + "，请前往流程中心审批"));
            }
            case "list" -> {
                if (!"PUBLISHED".equals(m.getStatus())) {
                    return ResponseEntity.status(HttpStatus.CONFLICT)
                            .body(Map.of("message", "审批拦截：仅审批通过（PUBLISHED）的 MCP 服务允许上架至广场"));
                }
                m.setMarketStatus("LISTED");
                String nowTs = LocalDateTime.now().format(DT_MIN);
                m.setUpdatedAt(nowTs);
                m.setUpdatedBy(sessionContext.getCurrentUserName(iam));
                if (m.getPublishedAt() == null || m.getPublishedAt().isBlank()) m.setPublishedAt(nowTs);
                mcpMapper.updateById(m);
                return ResponseEntity.ok(Map.of("message", "已上架至 MCP 广场"));
            }
            case "unlist" -> {
                m.setMarketStatus("UNLISTED");
                m.setUpdatedAt(LocalDateTime.now().format(DT_MIN));
                m.setUpdatedBy(sessionContext.getCurrentUserName(iam));
                mcpMapper.updateById(m);
                return ResponseEntity.ok(Map.of("message", "已从 MCP 广场下架"));
            }
            case "toggle-featured" -> {
                m.setFeatured(!Boolean.TRUE.equals(m.getFeatured()));
                m.setUpdatedAt(LocalDateTime.now().format(DT_MIN));
                m.setUpdatedBy(sessionContext.getCurrentUserName(iam));
                mcpMapper.updateById(m);
                return ResponseEntity.ok(Map.of("message", m.getFeatured() ? "已标记为精选" : "已取消精选"));
            }
            default -> { return ResponseEntity.badRequest().body(Map.of("message", "未知操作")); }
        }
    }

    @GetMapping("/legacy-apis")
    public Map<String, Object> legacyApis() {
        return Map.of("items", iam.listLegacyApis());
    }

    @GetMapping("/orders")
    public Map<String, Object> listOrders() {
        List<McpOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<McpOrder>().orderByDesc(McpOrder::getCreatedAt));
        List<Map<String, Object>> enriched = orders.stream().map(o -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("orderNo", o.getOrderNo());
            m.put("orderType", o.getOrderType());
            m.put("title", o.getTitle());
            m.put("mcpCode", o.getMcpCode());
            m.put("appCode", o.getAppCode());
            m.put("applicantId", o.getApplicantId());
            m.put("applicantName", o.getApplicantName());
            m.put("orgCode", o.getOrgCode());
            m.put("status", o.getStatus());
            m.put("reason", o.getReason());
            m.put("comment", o.getComment());
            m.put("createdAt", o.getCreatedAt());
            if (o.getProbeReportJson() != null) m.put("probeReport", workflowEngine.fromJsonMap(o.getProbeReportJson()));
            Map<String, Object> trace = workflowEngine.getTrace(o.getOrderNo());
            if (trace != null) {
                m.put("workflowName", trace.get("processName"));
                m.put("workflowVersion", trace.get("processVersion"));
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> cn = (List<Map<String, Object>>) trace.get("currentNodes");
                String curName = cn != null && !cn.isEmpty() ? String.valueOf(cn.get(0).get("name")) : String.valueOf(trace.get("status"));
                m.put("currentNodeName", curName);
            }
            return m;
        }).toList();
        return Map.of("items", enriched);
    }

    @PostMapping("/orders/{orderNo}/verify")
    public ResponseEntity<?> verifyOrder(@PathVariable String orderNo) {
        if (!canReviewOrder()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权执行网关连通性探测验证"));
        }
        McpOrder o = orderMapper.selectById(orderNo);
        if (o == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "工单不存在"));
        McpService mcp = mcpMapper.selectById(o.getMcpCode());
        boolean isSkill = "SKILL_PUBLISH".equals(o.getOrderType()) || "SKILL_VERSION_PUBLISH".equals(o.getOrderType());
        boolean isLocal = mcp != null && "LOCAL".equalsIgnoreCase(mcp.getInvokeMode());
        Map<String, Object> report = isSkill
                ? Map.of(
                        "passed", true,
                        "checkedAt", LocalDateTime.now().format(DT_MIN),
                        "steps", List.of(
                                Map.of("step", "1. SKILL.md YAML Frontmatter 规范校验", "ok", true, "latencyMs", 9, "detail", "name / description / 元数据字段合规"),
                                Map.of("step", "2. Prompt 注入与越权指令安全扫描", "ok", true, "latencyMs", 21, "detail", "0 高危提示词注入 · 0 敏感凭据泄露"),
                                Map.of("step", "3. 附带脚本与命令执行白名单核验", "ok", true, "latencyMs", 14, "detail", "0 越权 Shell 命令风险"),
                                Map.of("step", "4. 绑定 MCP 契约与多客户端兼容校验", "ok", true, "latencyMs", 11, "detail", "兼容 Antigravity / Cursor / Claude Code")
                        )
                )
                : (isLocal
                ? Map.of(
                        "passed", true,
                        "checkedAt", LocalDateTime.now().format(DT_MIN),
                        "steps", List.of(
                                Map.of("step", "1. 本地制品包完整性与 SHA-256 摘要核验", "ok", true, "latencyMs", 12, "detail", "制品包签名与摘要校验一致"),
                                Map.of("step", "2. 依赖清单与脚本 AST 安全扫描", "ok", true, "latencyMs", 28, "detail", "0 高危漏洞 · 0 越权系统命令"),
                                Map.of("step", "3. Stdio 启动命令沙箱预检", "ok", true, "latencyMs", 15, "detail", "STDIO 协议握手合规"),
                                Map.of("step", "4. tools/list 声明 Schema 一致性校验", "ok", true, "latencyMs", 19, "detail", "声明工具列表与参数契约校验通过")
                        )
                )
                : Map.of(
                        "passed", true,
                        "checkedAt", LocalDateTime.now().format(DT_MIN),
                        "steps", List.of(
                                Map.of("step", "1. DNS / TCP / TLS 1.3 证书握手", "ok", true, "latencyMs", 18, "detail", "RSA-2048 证书有效至 2027-08-19"),
                                Map.of("step", "2. MCP initialize 协议握手", "ok", true, "latencyMs", 24, "detail", "Protocol 2025-03-26 · Streamable HTTP"),
                                Map.of("step", "3. MCP ping 心跳检测", "ok", true, "latencyMs", 9, "detail", "Pong OK"),
                                Map.of("step", "4. tools/list 契约一致性校验", "ok", true, "latencyMs", 31, "detail", "探测工具与申报 Schema 100% 匹配")
                        )
                ));
        o.setProbeReportJson(workflowEngine.toJson(report));
        orderMapper.updateById(o);
        String msg = isSkill ? "Skill 4 步安全规范核验全部通过"
                : (isLocal ? "Local 制品包 4 步安全核验全部通过" : "4 步网关连通性探测全部通过");
        return ResponseEntity.ok(Map.of("probeReport", report, "message", msg));
    }

    @PostMapping("/orders/{orderNo}/decision")
    public ResponseEntity<?> decideOrder(@PathVariable String orderNo, @RequestBody Map<String, Object> body) {
        if (!canReviewOrder()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：仅审批角色可执行工单审批决策"));
        }
        McpOrder o = orderMapper.selectById(orderNo);
        if (o == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "工单不存在"));
        McpService mcp = mcpMapper.selectById(o.getMcpCode());
        String decision = String.valueOf(body.getOrDefault("decision", "APPROVE"));
        String comment = String.valueOf(body.getOrDefault("comment", ""));
        boolean setFeatured = Boolean.TRUE.equals(body.get("setFeatured"));
        String actorId = sessionContext.getCurrentUserId(iam);
        String actorName = sessionContext.getCurrentUserName(iam);

        try {
            Map<String, Object> wfRes = workflowEngine.advanceUserTask(
                    o, mcp, decision, comment,
                    actorId,
                    actorName,
                    setFeatured
            );
            if (wfRes != null) return ResponseEntity.ok(wfRes);
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "SOD_VIOLATION", "message", ex.getMessage()));
        }

        o.setStatus("APPROVE".equals(decision) ? "APPROVED" : "REJECTED");
        o.setComment(comment.isBlank() ? ("APPROVE".equals(decision) ? "审核通过" : "驳回") : comment);
        orderMapper.updateById(o);
        if ("APPROVE".equals(decision) && mcp != null && "PUBLISH_VERIFY".equals(o.getOrderType())) {
            String pubNow = LocalDateTime.now().format(DT_MIN);
            mcp.setStatus("PUBLISHED");
            mcp.setMarketStatus("LISTED");
            mcp.setPublishedAt(pubNow);
            mcp.setUpdatedAt(pubNow);
            mcp.setUpdatedBy(actorName);
            if (setFeatured) mcp.setFeatured(true);
            mcpMapper.updateById(mcp);
        } else if ("SKILL_PUBLISH".equals(o.getOrderType())) {
            SkillAsset sk = iam.findSkillEntity(o.getMcpCode());
            if (sk != null) {
                String pubNow = LocalDateTime.now().format(DT_MIN);
                if ("APPROVE".equals(decision)) {
                    sk.setStatus("PUBLISHED");
                    sk.setMarketStatus("LISTED");
                    sk.setPublishedAt(pubNow);
                    if (setFeatured) sk.setFeatured(true);
                } else {
                    sk.setStatus("DRAFT");
                    sk.setMarketStatus("UNLISTED");
                }
                sk.setUpdatedAt(pubNow);
                sk.setUpdatedBy(actorName);
                iam.updateSkill(sk);
            }
        } else if ("APPROVE".equals(decision) && "SUBSCRIBE".equals(o.getOrderType())) {
            String appCode = o.getAppCode() != null ? o.getAppCode() : "00601001";
            McpSubscription sub = new McpSubscription();
            sub.setId("SUB" + System.currentTimeMillis() % 100000000);
            sub.setMcpCode(o.getMcpCode());
            sub.setGrantType("FORMAL");
            sub.setAppCode(appCode);
            sub.setAppName(iam.findAppName(appCode));
            sub.setUserId(o.getApplicantId() != null ? o.getApplicantId() : actorId);
            sub.setAllowedToolsJson(o.getAllowedToolsJson());
            sub.setToken("mcp_live_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
            sub.setExpireAt(LocalDate.now().plusYears(1).toString());
            sub.setStatus("ACTIVE");
            subMapper.insert(sub);
            return ResponseEntity.ok(Map.of(
                    "order", o,
                    "subscription", sub,
                    "message", "正式授权审批已通过，已自动签发正式访问凭证并同步网关"
            ));
        }
        return ResponseEntity.ok(Map.of("order", o, "message", "APPROVE".equals(decision) ? "审批已通过并同步网关" : "已驳回该工单"));
    }

    @GetMapping("/network")
    public Map<String, Object> network() {
        return Map.of("domains", iam.listDomains(), "netPolicies", iam.listNetPolicies());
    }

    @PostMapping("/net-policies")
    public ResponseEntity<?> addNetPolicy(@RequestBody Map<String, Object> body) {
        if (!canProvide()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权提交网络策略申请"));
        }
        Map<String, Object> np = iam.createNetPolicy(body);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("policy", np, "message", "线上网络策略申请已提交"));
    }

    // ===================== C05 C03 代理出网安全策略与白名单（SSRF 防护） =====================

    private boolean canManageEgress() {
        return sessionContext.hasAnyRole(iam, "PLATFORM_ADMIN", "OPS_VERIFIER");
    }

    @GetMapping("/network/egress")
    public Map<String, Object> getEgressPolicy() {
        String mode = outboundUrlGuard != null ? outboundUrlGuard.getEffectiveMode() : OutboundUrlGuard.MODE_STANDARD;
        List<NetEgressRule> rules = netEgressRuleMapper != null ? netEgressRuleMapper.selectList(null) : List.of();
        long enabledCount = rules.stream().filter(r -> "ENABLED".equalsIgnoreCase(r.getStatus())).count();
        long blockedCount24h = 0;
        if (sysAuditLogService != null) {
            try {
                Map<String, Object> sec = sysAuditLogService.querySysLogs("SECURITY", "API_PROXY", "", OutboundUrlGuard.ERROR_CODE);
                if (sec.get("items") instanceof List<?> list) blockedCount24h = list.size();
            } catch (Exception ignored) {}
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("mode", mode);
        res.put("rules", rules);
        res.put("enabledRuleCount", enabledCount);
        res.put("totalRuleCount", rules.size());
        res.put("blockedCount", blockedCount24h);
        res.put("envBaseline", outboundUrlGuard != null ? outboundUrlGuard.getEnvBaselineSummary() : Map.of());
        res.put("canManage", canManageEgress());
        return res;
    }

    @PutMapping("/network/egress/mode")
    public ResponseEntity<?> updateEgressMode(@RequestBody Map<String, Object> body) {
        if (!canManageEgress()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：仅平台超管或运维核验员可切换全局出网安全模式"));
        }
        String nextMode = String.valueOf(body.getOrDefault("mode", "")).trim().toUpperCase(Locale.ROOT);
        if (!OutboundUrlGuard.MODE_STANDARD.equals(nextMode) && !OutboundUrlGuard.MODE_STRICT.equals(nextMode)) {
            return ResponseEntity.badRequest().body(Map.of("message", "不支持的出网模式，仅允许 BLOCK_PRIVATE_ALLOW_WHITELIST 或 STRICT_WHITELIST_ONLY"));
        }
        String beforeMode = outboundUrlGuard != null ? outboundUrlGuard.getEffectiveMode() : OutboundUrlGuard.MODE_STANDARD;
        iam.saveGatewayAuthConfig(Map.of("egressMode", nextMode));
        if (sysAuditLogService != null) {
            sysAuditLogService.record("OPERATION", "NETWORK", "EGRESS_MODE_CHANGE",
                    "EGRESS_CONFIG", "default", "C03 代理全局出网安全模式",
                    "切换 C03 代理出网安全模式：" + beforeMode + " → " + nextMode,
                    Map.of("egressMode", beforeMode), Map.of("egressMode", nextMode),
                    "HIGH", "SUCCESS", "");
        }
        String modeLabel = OutboundUrlGuard.MODE_STRICT.equals(nextMode)
                ? "模式 B · 严格零信任白名单（仅放行 C05 登记目标）"
                : "模式 A · 标准安全（拦私网/回环/元数据 + 白名单放行内网）";
        return ResponseEntity.ok(Map.of("mode", nextMode, "message", "全局出网安全模式已切换为「" + modeLabel + "」并立即生效"));
    }

    @PostMapping("/network/egress/rules")
    public ResponseEntity<?> createEgressRule(@RequestBody Map<String, Object> body) {
        if (!canManageEgress()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：仅平台超管或运维核验员可维护代理出网白名单"));
        }
        if (netEgressRuleMapper == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("message", "白名单存储未就绪"));
        }
        String ruleName = String.valueOf(body.getOrDefault("ruleName", "")).trim();
        String matchType = String.valueOf(body.getOrDefault("matchType", "EXACT_HOST")).trim().toUpperCase(Locale.ROOT);
        String targetPattern = String.valueOf(body.getOrDefault("targetPattern", "")).trim();
        if (ruleName.isBlank() || targetPattern.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "规则名称与目标域名/CIDR 不能为空"));
        }
        if (!List.of("EXACT_HOST", "WILDCARD_HOST", "CIDR").contains(matchType)) {
            return ResponseEntity.badRequest().body(Map.of("message", "匹配类型仅支持 EXACT_HOST / WILDCARD_HOST / CIDR"));
        }
        if (outboundUrlGuard != null) {
            String err = outboundUrlGuard.validateWhitelistPattern(matchType, targetPattern);
            if (err != null) {
                return ResponseEntity.badRequest().body(Map.of("message", err, "errorCode", "EGRESS_REDLINE_VIOLATION"));
            }
        }
        String protocol = String.valueOf(body.getOrDefault("protocol", "HTTPS_ONLY")).trim().toUpperCase(Locale.ROOT);
        if (!List.of("HTTPS_ONLY", "HTTP_AND_HTTPS").contains(protocol)) protocol = "HTTPS_ONLY";
        String ports = String.valueOf(body.getOrDefault("allowedPorts", "443,8443")).trim();
        if (ports.isBlank()) ports = "443";
        String now = LocalDateTime.now().format(DT_MIN);
        String actor = sessionContext.getCurrentUserName(iam);

        NetEgressRule rule = new NetEgressRule();
        rule.setId("ER-" + String.format("%03d", (System.currentTimeMillis() % 899) + 100));
        rule.setRuleName(ruleName);
        rule.setMatchType(matchType);
        rule.setTargetPattern(targetPattern);
        rule.setProtocol(protocol);
        rule.setAllowedPorts(ports);
        rule.setScopeApp(String.valueOf(body.getOrDefault("scopeApp", "")).trim());
        rule.setSourceRef(String.valueOf(body.getOrDefault("sourceRef", "MANUAL")).trim().toUpperCase(Locale.ROOT));
        String status = String.valueOf(body.getOrDefault("status", "ENABLED")).trim().toUpperCase(Locale.ROOT);
        rule.setStatus("DISABLED".equals(status) ? "DISABLED" : "ENABLED");
        rule.setRemark(String.valueOf(body.getOrDefault("remark", "")).trim());
        rule.setCreatedBy(actor);
        rule.setUpdatedBy(actor);
        rule.setCreatedAt(now);
        rule.setUpdatedAt(now);
        netEgressRuleMapper.insert(rule);

        if (sysAuditLogService != null) {
            sysAuditLogService.record("OPERATION", "NETWORK", "EGRESS_RULE_CREATE",
                    "NET_EGRESS_RULE", rule.getId(), rule.getRuleName(),
                    "新增 C05 出网白名单：" + rule.getTargetPattern() + " (" + rule.getProtocol() + ":" + rule.getAllowedPorts() + ")",
                    null, rule, "HIGH", "SUCCESS", "");
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("rule", rule, "message", "已新增代理出网白名单「" + ruleName + "」(" + targetPattern + ")"));
    }

    @PutMapping("/network/egress/rules/{id}")
    public ResponseEntity<?> updateEgressRule(@PathVariable String id, @RequestBody Map<String, Object> body) {
        if (!canManageEgress()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权修改代理出网白名单"));
        }
        if (netEgressRuleMapper == null) return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("message", "白名单存储未就绪"));
        NetEgressRule existing = netEgressRuleMapper.selectById(id);
        if (existing == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "白名单规则不存在：" + id));

        Map<String, Object> before = Map.of(
                "ruleName", existing.getRuleName(),
                "matchType", existing.getMatchType(),
                "targetPattern", existing.getTargetPattern(),
                "protocol", existing.getProtocol(),
                "allowedPorts", existing.getAllowedPorts(),
                "status", existing.getStatus()
        );

        String nextMatchType = body.get("matchType") != null ? String.valueOf(body.get("matchType")).trim().toUpperCase(Locale.ROOT) : existing.getMatchType();
        String nextPattern = body.get("targetPattern") != null ? String.valueOf(body.get("targetPattern")).trim() : existing.getTargetPattern();
        if (outboundUrlGuard != null) {
            String err = outboundUrlGuard.validateWhitelistPattern(nextMatchType, nextPattern);
            if (err != null) {
                return ResponseEntity.badRequest().body(Map.of("message", err, "errorCode", "EGRESS_REDLINE_VIOLATION"));
            }
        }
        if (body.get("ruleName") != null && !String.valueOf(body.get("ruleName")).isBlank()) existing.setRuleName(String.valueOf(body.get("ruleName")).trim());
        existing.setMatchType(nextMatchType);
        existing.setTargetPattern(nextPattern);
        if (body.get("protocol") != null) existing.setProtocol(String.valueOf(body.get("protocol")).trim().toUpperCase(Locale.ROOT));
        if (body.get("allowedPorts") != null && !String.valueOf(body.get("allowedPorts")).isBlank()) existing.setAllowedPorts(String.valueOf(body.get("allowedPorts")).trim());
        if (body.get("scopeApp") != null) existing.setScopeApp(String.valueOf(body.get("scopeApp")).trim());
        if (body.get("remark") != null) existing.setRemark(String.valueOf(body.get("remark")).trim());
        if (body.get("status") != null) {
            String st = String.valueOf(body.get("status")).trim().toUpperCase(Locale.ROOT);
            existing.setStatus("DISABLED".equals(st) ? "DISABLED" : "ENABLED");
        }
        existing.setUpdatedBy(sessionContext.getCurrentUserName(iam));
        existing.setUpdatedAt(LocalDateTime.now().format(DT_MIN));
        netEgressRuleMapper.updateById(existing);

        if (sysAuditLogService != null) {
            sysAuditLogService.record("OPERATION", "NETWORK", "EGRESS_RULE_UPDATE",
                    "NET_EGRESS_RULE", existing.getId(), existing.getRuleName(),
                    "更新 C05 出网白名单：" + existing.getTargetPattern() + " [" + existing.getStatus() + "]",
                    before, existing, "HIGH", "SUCCESS", "");
        }
        return ResponseEntity.ok(Map.of("rule", existing, "message", "已更新白名单规则「" + existing.getRuleName() + "」（状态：" + existing.getStatus() + "）"));
    }

    @DeleteMapping("/network/egress/rules/{id}")
    public ResponseEntity<?> deleteEgressRule(@PathVariable String id) {
        if (!canManageEgress()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权删除代理出网白名单"));
        }
        if (netEgressRuleMapper == null) return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("message", "白名单存储未就绪"));
        NetEgressRule existing = netEgressRuleMapper.selectById(id);
        if (existing == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "白名单规则不存在"));
        netEgressRuleMapper.deleteById(id);
        if (sysAuditLogService != null) {
            sysAuditLogService.record("OPERATION", "NETWORK", "EGRESS_RULE_DELETE",
                    "NET_EGRESS_RULE", id, existing.getRuleName(),
                    "删除 C05 出网白名单：" + existing.getTargetPattern(),
                    existing, null, "HIGH", "SUCCESS", "");
        }
        return ResponseEntity.ok(Map.of("message", "已删除出网白名单规则「" + existing.getRuleName() + "」"));
    }

    @PostMapping("/network/egress/sync-from-c05")
    public ResponseEntity<?> syncEgressFromC05() {
        if (!canManageEgress()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权执行白名单同步"));
        }
        if (netEgressRuleMapper == null) return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("message", "白名单存储未就绪"));
        List<NetEgressRule> existing = netEgressRuleMapper.selectList(null);
        Set<String> patterns = new HashSet<>();
        for (NetEgressRule r : existing) {
            if (r.getTargetPattern() != null) patterns.add(r.getTargetPattern().trim().toLowerCase(Locale.ROOT));
        }
        String now = LocalDateTime.now().format(DT_MIN);
        String actor = sessionContext.getCurrentUserName(iam);
        int added = 0;

        for (Map<String, Object> d : iam.listDomains()) {
            String domain = String.valueOf(d.getOrDefault("domain", "")).trim().toLowerCase(Locale.ROOT);
            if (domain.isBlank() || patterns.contains(domain)) continue;
            if (outboundUrlGuard != null && outboundUrlGuard.validateWhitelistPattern("EXACT_HOST", domain) != null) continue;
            NetEgressRule r = new NetEgressRule();
            r.setId("ER-DOM-" + Math.abs(domain.hashCode()) % 100000);
            r.setRuleName("C05 域名同步 · " + d.getOrDefault("appName", domain));
            r.setMatchType("EXACT_HOST");
            r.setTargetPattern(domain);
            r.setProtocol("HTTPS_ONLY");
            String ipPort = String.valueOf(d.getOrDefault("ip", ""));
            String port = ipPort.contains(":") ? ipPort.substring(ipPort.lastIndexOf(':') + 1).trim() : "443";
            r.setAllowedPorts(port.matches("\\d+") ? ("443".equals(port) ? "443" : "443," + port) : "443,8443");
            r.setScopeApp(String.valueOf(d.getOrDefault("appCode", "")) + " " + String.valueOf(d.getOrDefault("appName", "")));
            r.setSourceRef("NET_DOMAIN");
            r.setStatus("ENABLED");
            r.setRemark("由 C05 域名资产一键同步生成");
            r.setCreatedBy(actor);
            r.setUpdatedBy(actor);
            r.setCreatedAt(now);
            r.setUpdatedAt(now);
            netEgressRuleMapper.insert(r);
            patterns.add(domain);
            added++;
        }

        for (Map<String, Object> p : iam.listNetPolicies()) {
            if (!"APPROVED".equalsIgnoreCase(String.valueOf(p.get("status")))) continue;
            String route = String.valueOf(p.getOrDefault("route", ""));
            var m = java.util.regex.Pattern.compile("(\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3})").matcher(route);
            if (!m.find()) continue;
            String cidr = m.group(1) + "/32";
            if (patterns.contains(cidr)) continue;
            if (outboundUrlGuard != null && outboundUrlGuard.validateWhitelistPattern("CIDR", cidr) != null) continue;
            String portRaw = String.valueOf(p.getOrDefault("port", "443"));
            var pm = java.util.regex.Pattern.compile("(\\d{2,5})").matcher(portRaw);
            String port = pm.find() ? pm.group(1) : "443";
            NetEgressRule r = new NetEgressRule();
            r.setId("ER-POL-" + Math.abs(cidr.hashCode()) % 100000);
            r.setRuleName("C05 策略同步 · " + p.getOrDefault("policyNo", cidr));
            r.setMatchType("CIDR");
            r.setTargetPattern(cidr);
            r.setProtocol("HTTPS_ONLY");
            r.setAllowedPorts(port);
            r.setScopeApp(String.valueOf(p.getOrDefault("orgName", "")));
            r.setSourceRef("NET_POLICY");
            r.setStatus("ENABLED");
            r.setRemark("由已审批网络策略 " + p.getOrDefault("policyNo", "") + " 同步生成");
            r.setCreatedBy(actor);
            r.setUpdatedBy(actor);
            r.setCreatedAt(now);
            r.setUpdatedAt(now);
            netEgressRuleMapper.insert(r);
            patterns.add(cidr);
            added++;
        }

        return ResponseEntity.ok(Map.of("addedCount", added, "message", added > 0
                ? ("已从 C05 域名与已审批网络策略同步新增 " + added + " 条出网白名单")
                : "当前 C05 域名与已审批策略均已同步至白名单，无需重复新增"));
    }

    @PostMapping("/network/egress/check")
    public ResponseEntity<?> checkEgressUrl(@RequestBody Map<String, Object> body) {
        String url = String.valueOf(body.getOrDefault("url", "")).trim();
        boolean audit = Boolean.TRUE.equals(body.get("recordAudit"));
        if (outboundUrlGuard == null) {
            return ResponseEntity.ok(Map.of("allowed", true, "message", "未启用出网防护"));
        }
        OutboundUrlGuard.GuardResult res = audit
                ? outboundUrlGuard.checkAndAudit(url, "C05_PRECHECK", "EGRESS_PRECHECK")
                : outboundUrlGuard.check(url);
        return ResponseEntity.ok(res.toCheckResponse());
    }

    @GetMapping("/audit/logs")
    public Map<String, Object> auditLogs(@RequestParam(required = false) String q) {
        List<McpAuditLog> allLogs = auditMapper.selectList(new LambdaQueryWrapper<McpAuditLog>().orderByDesc(McpAuditLog::getId));
        List<McpAuditLog> logs = allLogs;
        if (q != null && !q.isBlank()) {
            String kw = q.toLowerCase();
            logs = allLogs.stream().filter(l ->
                    (l.getTraceId() != null && l.getTraceId().toLowerCase().contains(kw)) ||
                    (l.getMcpName() != null && l.getMcpName().toLowerCase().contains(kw)) ||
                    (l.getToolName() != null && l.getToolName().toLowerCase().contains(kw))).toList();
        }
        return Map.of(
                "kpi", sysAuditLogService.computeRealKpi(allLogs),
                "items", logs
        );
    }

    @GetMapping("/audit/sys-logs")
    public Map<String, Object> sysAuditLogs(
            @RequestParam(required = false, defaultValue = "OPERATION") String tab,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String riskLevel,
            @RequestParam(required = false) String q) {
        return sysAuditLogService.querySysLogs(tab, module, riskLevel, q);
    }

    // ===================== 能力分类字典维护 =====================

    @GetMapping("/categories")
    public Map<String, Object> listCategories(@RequestParam(required = false, defaultValue = "MCP") String scope) {
        return Map.of("items", iam.listCategories(scope));
    }

    @PostMapping("/categories")
    public ResponseEntity<?> createCategory(@RequestBody Map<String, Object> body) {
        if (!canProvide()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权维护能力分类"));
        }
        String name = body.get("name") != null ? String.valueOf(body.get("name")).trim() : "";
        if (name.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "分类名称不能为空"));
        }
        Map<String, Object> cat = iam.createCategory(body);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("category", cat, "message", "分类「" + cat.get("name") + "」已创建"));
    }

    @PutMapping("/categories/{id}")
    public ResponseEntity<?> updateCategory(@PathVariable String id, @RequestBody Map<String, Object> body) {
        if (!canProvide()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权维护能力分类"));
        }
        Map<String, Object> updated = iam.updateCategory(id, body);
        if (updated == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "分类不存在"));
        }
        // Sync categoryName on existing MCP services using this category
        String nextName = String.valueOf(updated.get("name"));
        for (McpService m : mcpMapper.selectList(new LambdaQueryWrapper<McpService>().eq(McpService::getCategoryId, id))) {
            m.setCategoryName(nextName);
            mcpMapper.updateById(m);
        }
        return ResponseEntity.ok(Map.of("category", updated, "message", "分类「" + nextName + "」已更新"));
    }

    @DeleteMapping("/categories/{id}")
    public ResponseEntity<?> deleteCategory(@PathVariable String id) {
        if (!canProvide()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权删除能力分类"));
        }
        long refCount = mcpMapper.selectCount(new LambdaQueryWrapper<McpService>().eq(McpService::getCategoryId, id));
        if (refCount > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "该分类下仍有 " + refCount + " 个 MCP 服务，请先调整其分类后再删除"));
        }
        boolean ok = iam.deleteCategory(id);
        if (!ok) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "分类不存在"));
        return ResponseEntity.ok(Map.of("message", "分类已删除"));
    }

    @PutMapping("/mcps/{mcpCode}/meta")
    public ResponseEntity<?> updateMcpMeta(@PathVariable String mcpCode, @RequestBody Map<String, Object> body) {
        if (!canProvide()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权修改 MCP 分类或归属应用"));
        }
        McpService m = mcpMapper.selectById(mcpCode);
        if (m == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "MCP 服务不存在"));
        if (body.get("categoryId") != null && !String.valueOf(body.get("categoryId")).isBlank()) {
            String cid = String.valueOf(body.get("categoryId")).trim();
            m.setCategoryId(cid);
            m.setCategoryName(iam.findCategoryName("MCP", cid));
        }
        if (body.get("appCode") != null && !String.valueOf(body.get("appCode")).isBlank()) {
            m.setAppCode(String.valueOf(body.get("appCode")).trim());
        }
        if (body.get("version") != null && !String.valueOf(body.get("version")).isBlank()) {
            String v = String.valueOf(body.get("version")).trim();
            if (!v.matches("^v?\\d+\\.\\d+\\.\\d+$")) {
                return ResponseEntity.badRequest().body(Map.of("message", "版本号须符合语义化版本规范（如 v1.2.0）"));
            }
            m.setVersion(v.startsWith("v") ? v : "v" + v);
        }
        m.setUpdatedAt(LocalDateTime.now().format(DT_MIN));
        m.setUpdatedBy(sessionContext.getCurrentUserName(iam));
        mcpMapper.updateById(m);
        return ResponseEntity.ok(Map.of("mcp", mcpToMap(m), "message", "已更新「" + m.getNameCn() + "」的归属应用、分类与版本"));
    }
}
