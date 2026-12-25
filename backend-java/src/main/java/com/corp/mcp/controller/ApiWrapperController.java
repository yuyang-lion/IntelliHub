package com.corp.mcp.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.corp.mcp.entity.*;
import com.corp.mcp.mapper.*;
import com.corp.mcp.service.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@RestController
@RequestMapping("/api/v1/console")
public class ApiWrapperController {
    private static final DateTimeFormatter DT_MIN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final ApiDataSourceMapper sourceMapper;
    private final LegacyApiMapper legacyApiMapper;
    private final McpServiceMapper mcpMapper;
    private final McpOrderMapper orderMapper;
    private final BpmnWorkflowEngine workflowEngine;
    private final AssetVersionService versionService;
    private final ApiProxyService proxyService;
    private final OutboundUrlGuard urlGuard;
    private final CryptoService crypto;
    private final IamMemoryStore iam;
    private final UserSessionContext sessionContext;

    public ApiWrapperController(ApiDataSourceMapper sourceMapper,
                                LegacyApiMapper legacyApiMapper,
                                McpServiceMapper mcpMapper,
                                McpOrderMapper orderMapper,
                                BpmnWorkflowEngine workflowEngine,
                                AssetVersionService versionService,
                                ApiProxyService proxyService,
                                OutboundUrlGuard urlGuard,
                                CryptoService crypto,
                                IamMemoryStore iam,
                                UserSessionContext sessionContext) {
        this.sourceMapper = sourceMapper;
        this.legacyApiMapper = legacyApiMapper;
        this.mcpMapper = mcpMapper;
        this.orderMapper = orderMapper;
        this.workflowEngine = workflowEngine;
        this.versionService = versionService;
        this.proxyService = proxyService;
        this.urlGuard = urlGuard;
        this.crypto = crypto;
        this.iam = iam;
        this.sessionContext = sessionContext;
    }

    private boolean canProvide() {
        return sessionContext.hasAnyRole(iam, "PLATFORM_ADMIN", "ORG_ADMIN", "PROVIDER");
    }

    // ===================== 1. 三方 API 数据源管理 =====================

    @GetMapping("/api-sources")
    public Map<String, Object> listSources() {
        List<ApiDataSource> sources = sourceMapper.selectList(null);
        List<LegacyApi> allApis = legacyApiMapper.selectList(null);
        Map<String, List<Map<String, Object>>> bySource = new HashMap<>();
        for (LegacyApi a : allApis) {
            String sid = (a.getSourceId() != null && !a.getSourceId().isBlank()) ? a.getSourceId() : "src_amg";
            bySource.computeIfAbsent(sid, k -> new ArrayList<>()).add(apiToMap(a));
        }
        List<Map<String, Object>> items = sources.stream()
                .map(s -> sourceToMap(s, bySource.getOrDefault(s.getSourceId(), List.of())))
                .toList();
        return Map.of("items", items);
    }

    @PostMapping("/api-sources")
    public ResponseEntity<?> createSource(@RequestBody Map<String, Object> body) {
        if (!canProvide()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权维护三方数据源"));
        String name = String.valueOf(body.getOrDefault("sourceName", "")).trim();
        String baseUrl = String.valueOf(body.getOrDefault("baseUrl", "")).trim();
        if (name.isBlank() || baseUrl.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "数据源名称与 Base URL 不能为空"));
        }
        String openapiUrl = String.valueOf(body.getOrDefault("openapiUrl", "")).trim();
        if (urlGuard != null) {
            OutboundUrlGuard.GuardResult baseCheck = urlGuard.checkForConfigSave(baseUrl, name, "SOURCE_CREATE");
            if (!baseCheck.isAllowed()) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(baseCheck.toCheckResponse());
            }
            if (!openapiUrl.isBlank()) {
                OutboundUrlGuard.GuardResult oapiCheck = urlGuard.checkForConfigSave(openapiUrl, name, "SOURCE_CREATE_OPENAPI");
                if (!oapiCheck.isAllowed()) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(oapiCheck.toCheckResponse());
                }
            }
        }
        String now = LocalDateTime.now().format(DT_MIN);
        String actor = sessionContext.getCurrentUserName(iam);
        ApiDataSource s = new ApiDataSource();
        s.setSourceId("src_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8));
        s.setSourceName(name);
        s.setSourceType(String.valueOf(body.getOrDefault("sourceType", "OPENAPI")).toUpperCase());
        s.setBaseUrl(baseUrl);
        s.setAuthType(String.valueOf(body.getOrDefault("authType", "NONE")).toUpperCase());
        s.setAuthHeaderName(String.valueOf(body.getOrDefault("authHeaderName", "Authorization")).trim());
        String rawSecret = String.valueOf(body.getOrDefault("authSecret", "")).trim();
        s.setAuthSecretEnc(rawSecret.isBlank() ? "" : crypto.encryptSecret(rawSecret));
        s.setOpenapiUrl(openapiUrl);
        s.setHealthStatus("HEALTHY");
        s.setCreatedBy(actor);
        s.setUpdatedBy(actor);
        s.setCreatedAt(now);
        s.setUpdatedAt(now);
        sourceMapper.insert(s);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("source", sourceToMap(s, List.of()), "message", "已新增三方数据源「" + name + "」"));
    }

    @PutMapping("/api-sources/{sourceId}")
    public ResponseEntity<?> updateSource(@PathVariable String sourceId, @RequestBody Map<String, Object> body) {
        if (!canProvide()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权修改三方数据源"));
        ApiDataSource s = sourceMapper.selectById(sourceId);
        if (s == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "数据源不存在"));
        if (body.get("sourceName") != null && !String.valueOf(body.get("sourceName")).isBlank()) s.setSourceName(String.valueOf(body.get("sourceName")).trim());
        if (body.get("sourceType") != null) s.setSourceType(String.valueOf(body.get("sourceType")).toUpperCase());
        if (body.get("baseUrl") != null && !String.valueOf(body.get("baseUrl")).isBlank()) {
            String nextBase = String.valueOf(body.get("baseUrl")).trim();
            if (urlGuard != null) {
                OutboundUrlGuard.GuardResult baseCheck = urlGuard.checkForConfigSave(nextBase, sourceId, "SOURCE_UPDATE");
                if (!baseCheck.isAllowed()) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(baseCheck.toCheckResponse());
                }
            }
            s.setBaseUrl(nextBase);
        }
        if (body.get("authType") != null) s.setAuthType(String.valueOf(body.get("authType")).toUpperCase());
        if (body.get("authHeaderName") != null) s.setAuthHeaderName(String.valueOf(body.get("authHeaderName")).trim());
        if (body.containsKey("authSecret")) {
            String rawSecret = String.valueOf(body.get("authSecret") != null ? body.get("authSecret") : "").trim();
            if (!rawSecret.contains("****")) {
                s.setAuthSecretEnc(rawSecret.isBlank() ? "" : crypto.encryptSecret(rawSecret));
            }
        }
        if (body.get("openapiUrl") != null) {
            String nextOapi = String.valueOf(body.get("openapiUrl")).trim();
            if (!nextOapi.isBlank() && urlGuard != null) {
                OutboundUrlGuard.GuardResult oapiCheck = urlGuard.checkForConfigSave(nextOapi, sourceId, "SOURCE_UPDATE_OPENAPI");
                if (!oapiCheck.isAllowed()) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(oapiCheck.toCheckResponse());
                }
            }
            s.setOpenapiUrl(nextOapi);
        }
        s.setUpdatedBy(sessionContext.getCurrentUserName(iam));
        s.setUpdatedAt(LocalDateTime.now().format(DT_MIN));
        sourceMapper.updateById(s);
        List<Map<String, Object>> apis = legacyApiMapper.selectList(new LambdaQueryWrapper<LegacyApi>().eq(LegacyApi::getSourceId, sourceId))
                .stream().map(this::apiToMap).toList();
        return ResponseEntity.ok(Map.of("source", sourceToMap(s, apis), "message", "数据源「" + s.getSourceName() + "」配置已保存（凭据已 AES-256 加密）"));
    }

    @DeleteMapping("/api-sources/{sourceId}")
    public ResponseEntity<?> deleteSource(@PathVariable String sourceId) {
        if (!canProvide()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权删除数据源"));
        sourceMapper.deleteById(sourceId);
        legacyApiMapper.delete(new LambdaQueryWrapper<LegacyApi>().eq(LegacyApi::getSourceId, sourceId));
        return ResponseEntity.ok(Map.of("message", "已删除该三方数据源及其接口目录"));
    }

    @PostMapping("/api-sources/{sourceId}/test")
    public ResponseEntity<?> testSource(@PathVariable String sourceId) {
        ApiDataSource s = sourceMapper.selectById(sourceId);
        if (s == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "数据源不存在"));
        Map<String, Object> res = proxyService.testSourceConnectivity(s);
        if (OutboundUrlGuard.ERROR_CODE.equals(res.get("errorCode"))) {
            s.setHealthStatus("BLOCKED");
            sourceMapper.updateById(s);
            Map<String, Object> out = new LinkedHashMap<>(res);
            out.put("result", res);
            out.put("healthStatus", "BLOCKED");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(out);
        }
        boolean ok = Boolean.TRUE.equals(res.get("ok")) || (res.get("status") instanceof Number n && n.intValue() < 500);
        s.setHealthStatus(ok ? "HEALTHY" : "UNREACHABLE");
        sourceMapper.updateById(s);
        return ResponseEntity.ok(Map.of("result", res, "healthStatus", s.getHealthStatus(),
                "message", ok ? ("连通性测试成功（HTTP " + res.get("status") + " · " + res.get("latencyMs") + "ms）") : String.valueOf(res.getOrDefault("error", "连接不可达"))));
    }

    @SuppressWarnings("unchecked")
    @PostMapping("/api-sources/{sourceId}/import-openapi")
    public ResponseEntity<?> importOpenApi(@PathVariable String sourceId, @RequestBody Map<String, Object> body) {
        if (!canProvide()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权导入 OpenAPI"));
        ApiDataSource s = sourceMapper.selectById(sourceId);
        if (s == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "数据源不存在"));

        String rawJson = body.get("openapiJson") != null ? String.valueOf(body.get("openapiJson")).trim() : "";
        String url = body.get("openapiUrl") != null ? String.valueOf(body.get("openapiUrl")).trim() : "";
        if (rawJson.isBlank() && !url.isBlank()) {
            try {
                rawJson = proxyService.fetchTextUrl(url, sourceId);
                s.setOpenapiUrl(url);
                sourceMapper.updateById(s);
            } catch (ApiProxyService.EgressBlockedException ex) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ex.getGuardResult().toCheckResponse());
            } catch (Exception ex) {
                return ResponseEntity.badRequest().body(Map.of("message", "拉取 OpenAPI URL 失败：" + ex.getMessage()));
            }
        }
        if (rawJson.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "请提供 OpenAPI/Swagger URL 或粘贴/上传 OpenAPI JSON 内容"));
        }

        Map<String, Object> doc = proxyService.parseJsonMap(rawJson);
        Object pathsObj = doc.get("paths");
        if (!(pathsObj instanceof Map<?, ?> pathsMap) || pathsMap.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "未在 OpenAPI JSON 中解析到有效的 paths 接口定义"));
        }

        String now = LocalDateTime.now().format(DT_MIN);
        int imported = 0;
        for (Map.Entry<?, ?> pathEntry : pathsMap.entrySet()) {
            String pathStr = String.valueOf(pathEntry.getKey());
            if (!(pathEntry.getValue() instanceof Map<?, ?> methodsMap)) continue;
            for (Map.Entry<?, ?> mEntry : methodsMap.entrySet()) {
                String httpMethod = String.valueOf(mEntry.getKey()).toUpperCase();
                if (!List.of("GET", "POST", "PUT", "DELETE", "PATCH").contains(httpMethod)) continue;
                if (!(mEntry.getValue() instanceof Map<?, ?> op)) continue;

                String opId = op.get("operationId") != null ? String.valueOf(op.get("operationId")).trim() : "";
                String summary = op.get("summary") != null ? String.valueOf(op.get("summary")).trim() : (httpMethod + " " + pathStr);
                String desc = op.get("description") != null ? String.valueOf(op.get("description")).trim() : summary;
                String toolName = !opId.isBlank()
                        ? opId.replaceAll("[^a-zA-Z0-9_]", "_")
                        : (httpMethod.toLowerCase() + "_" + pathStr.replaceAll("[^a-zA-Z0-9]+", "_")).replaceAll("^_+|_+$", "");
                String risk = "GET".equals(httpMethod) ? "READ_ONLY"
                        : ("DELETE".equals(httpMethod) || pathStr.toLowerCase().contains("refund") || pathStr.toLowerCase().contains("pay") ? "HIGH_RISK" : "WRITE");

                String apiCode = "OAPI_" + Math.abs((sourceId + ":" + httpMethod + ":" + pathStr).hashCode()) % 10000000;
                LegacyApi api = new LegacyApi();
                api.setApiCode(apiCode);
                api.setSourceId(sourceId);
                api.setVersion("V1");
                api.setMethod(httpMethod);
                api.setPath(pathStr);
                api.setCnName(summary.length() > 80 ? summary.substring(0, 80) : summary);
                api.setDescription(desc.length() > 300 ? desc.substring(0, 300) : desc);
                api.setDefaultTool(toolName);
                api.setRisk(risk);
                api.setTimeoutMs(8000);
                api.setUpdatedAt(now);
                if (legacyApiMapper.selectById(apiCode) != null) legacyApiMapper.updateById(api);
                else legacyApiMapper.insert(api);
                imported++;
            }
        }
        return ResponseEntity.ok(Map.of("importedCount", imported, "message", "OpenAPI 解析成功，已导入 " + imported + " 个接口至「" + s.getSourceName() + "」"));
    }

    @PostMapping("/api-sources/{sourceId}/apis")
    public ResponseEntity<?> saveManualApi(@PathVariable String sourceId, @RequestBody Map<String, Object> body) {
        if (!canProvide()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权登记三方接口"));
        ApiDataSource s = sourceMapper.selectById(sourceId);
        if (s == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "数据源不存在"));
        String path = String.valueOf(body.getOrDefault("path", "")).trim();
        String method = String.valueOf(body.getOrDefault("method", "GET")).trim().toUpperCase();
        String cnName = String.valueOf(body.getOrDefault("cnName", "")).trim();
        String tool = String.valueOf(body.getOrDefault("defaultTool", "")).trim();
        if (path.isBlank() || cnName.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "接口路径与中文名称不能为空"));
        }
        if (tool.isBlank()) {
            tool = (method.toLowerCase() + "_" + path.replaceAll("[^a-zA-Z0-9]+", "_")).replaceAll("^_+|_+$", "");
        }
        String code = body.get("apiCode") != null && !String.valueOf(body.get("apiCode")).isBlank()
                ? String.valueOf(body.get("apiCode")).trim()
                : "API_" + (System.currentTimeMillis() % 100000000);
        LegacyApi api = new LegacyApi();
        api.setApiCode(code);
        api.setSourceId(sourceId);
        api.setVersion(String.valueOf(body.getOrDefault("version", "V1")));
        api.setMethod(method);
        api.setPath(path.startsWith("/") ? path : "/" + path);
        api.setCnName(cnName);
        api.setDescription(String.valueOf(body.getOrDefault("description", cnName)));
        api.setDefaultTool(tool);
        api.setRisk(String.valueOf(body.getOrDefault("risk", "GET".equals(method) ? "READ_ONLY" : "WRITE")).toUpperCase());
        api.setInputSchemaJson(String.valueOf(body.getOrDefault("inputSchemaJson", "{}")));
        api.setTimeoutMs(Integer.parseInt(String.valueOf(body.getOrDefault("timeoutMs", "8000"))));
        api.setUpdatedAt(LocalDateTime.now().format(DT_MIN));
        if (legacyApiMapper.selectById(code) != null) legacyApiMapper.updateById(api);
        else legacyApiMapper.insert(api);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("api", apiToMap(api), "message", "已登记三方接口「" + cnName + "」(" + method + " " + api.getPath() + ")"));
    }

    @DeleteMapping("/api-sources/{sourceId}/apis/{apiCode}")
    public ResponseEntity<?> deleteManualApi(@PathVariable String sourceId, @PathVariable String apiCode) {
        if (!canProvide()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权删除三方接口"));
        legacyApiMapper.deleteById(apiCode);
        return ResponseEntity.ok(Map.of("message", "已删除接口 " + apiCode));
    }

    @PostMapping("/api-sources/{sourceId}/sync-gateway")
    public ResponseEntity<?> syncGatewayCatalog(@PathVariable String sourceId) {
        if (!canProvide()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权同步网关目录"));
        ApiDataSource s = sourceMapper.selectById(sourceId);
        if (s == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "数据源不存在"));
        String now = LocalDateTime.now().format(DT_MIN);
        List<LegacyApi> catalog = List.of(
                makeSyncApi("AMG_GW_001", sourceId, "GET", "/api/v1/auth/users", "网关身份目录查询", "查询平台可访问目录与状态（支持真实本地代理验证）", "query_gateway_directory", "READ_ONLY", now),
                makeSyncApi("AMG_GW_002", sourceId, "POST", "/api/amg/quota/check", "应用限流配额核查", "查询指定消费应用当前 QPS 与配额水位", "check_app_quota", "READ_ONLY", now)
        );
        for (LegacyApi a : catalog) {
            if (legacyApiMapper.selectById(a.getApiCode()) != null) legacyApiMapper.updateById(a);
            else legacyApiMapper.insert(a);
        }
        return ResponseEntity.ok(Map.of("syncedCount", catalog.size(), "message", "已从网关同步 " + catalog.size() + " 条存量 API 目录"));
    }

    @SuppressWarnings("unchecked")
    @PostMapping("/api-sources/{sourceId}/test-api")
    public ResponseEntity<?> testSingleApi(@PathVariable String sourceId, @RequestBody Map<String, Object> body) {
        String method = String.valueOf(body.getOrDefault("method", "GET"));
        String path = String.valueOf(body.getOrDefault("path", ""));
        Map<String, Object> args = body.get("arguments") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
        Map<String, Object> res = proxyService.invokeUpstream(sourceId, method, path, args, 8000);
        if (OutboundUrlGuard.ERROR_CODE.equals(res.get("errorCode"))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(res);
        }
        return ResponseEntity.ok(res);
    }

    // ===================== 2. 存量 API 封装 MCP 列表 / 新建 / 编辑（强制走 BPMN） =====================

    @GetMapping("/wrappers")
    public Map<String, Object> listWrappers() {
        List<McpService> list = mcpMapper.selectList(new LambdaQueryWrapper<McpService>()
                .eq(McpService::getSourceType, "API_WRAPPER"));
        List<Map<String, Object>> items = list.stream().map(this::wrapperMcpToMap).toList();
        return Map.of("items", items);
    }

    @SuppressWarnings("unchecked")
    @PostMapping("/wrappers")
    public ResponseEntity<?> createWrapper(@RequestBody Map<String, Object> body) {
        if (!canProvide()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权创建 API 零代码封装"));
        }
        String nameCn = String.valueOf(body.getOrDefault("nameCn", "")).trim();
        String nameEn = String.valueOf(body.getOrDefault("nameEn", "")).trim();
        if (nameCn.isBlank() || nameEn.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "封装后 MCP 中英文名称不能为空"));
        }
        String sourceId = String.valueOf(body.getOrDefault("sourceId", "src_crm")).trim();
        String wrapMode = String.valueOf(body.getOrDefault("wrapMode", "GATEWAY_PROXY")).trim();
        String appCode = String.valueOf(body.getOrDefault("appCode", "00601001")).trim();
        String categoryId = String.valueOf(body.getOrDefault("categoryId", "marketing")).trim();
        String version = String.valueOf(body.getOrDefault("version", "v1.0.0")).trim();
        if (!version.startsWith("v")) version = "v" + version;
        boolean isDraft = "DRAFT".equalsIgnoreCase(String.valueOf(body.getOrDefault("action", "SUBMIT")));

        List<Map<String, Object>> mappings = resolveMappings(sourceId, body);
        if (mappings.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "请至少勾选 1 个三方 API 接口进行封装"));
        }
        List<Map<String, Object>> tools = mappings.stream().map(this::mappingToTool).toList();

        ApiDataSource src = sourceMapper.selectById(sourceId);
        String sourceName = src != null ? src.getSourceName() : sourceId;
        String orgPrefix = appCode.length() >= 5 ? appCode.substring(0, 5) : "00601";
        String mcpCode = "M" + orgPrefix + String.format("%05d", (System.currentTimeMillis() % 89000) + 10000);
        String now = LocalDateTime.now().format(DT_MIN);
        String actor = sessionContext.getCurrentUserName(iam);

        Map<String, Object> wrapperCfg = new LinkedHashMap<>();
        wrapperCfg.put("sourceId", sourceId);
        wrapperCfg.put("sourceName", sourceName);
        wrapperCfg.put("baseUrl", src != null ? src.getBaseUrl() : "");
        wrapperCfg.put("wrapMode", wrapMode);
        wrapperCfg.put("mappings", mappings);

        McpService m = new McpService();
        m.setMcpCode(mcpCode);
        m.setAppCode(appCode);
        m.setOrgName("信息技术中心 · API零代码封装");
        m.setNameEn(nameEn);
        m.setNameCn(nameCn);
        m.setInvokeMode("GATEWAY_PROXY".equals(wrapMode) ? "REMOTE" : "LOCAL");
        m.setTransportJson("GATEWAY_PROXY".equals(wrapMode) ? "[\"STREAMABLE_HTTP\",\"SSE\"]" : "[\"STDIO\"]");
        m.setCategoryId(categoryId);
        m.setCategoryName(iam.findCategoryName("MCP", categoryId));
        m.setTagsJson("[\"API封装\",\"" + sourceName + "\"]");
        m.setFeatured(false);
        m.setHealth("HEALTHY");
        m.setStatus(isDraft ? "DRAFT" : "PUBLISHING");
        m.setMarketStatus("UNLISTED");
        m.setTrialEnabled(true);
        m.setTrialHours(2);
        m.setTrialQuota(25);
        m.setEndpoint("http://127.0.0.1:8080/mcp/v1/" + mcpCode);
        m.setTimeoutMs(15000);
        m.setMaxQps(500);
        m.setIconText("封");
        m.setIconBg("#ECFEFF");
        m.setIconColor("#0E7490");
        m.setSummary(String.valueOf(body.getOrDefault("summary", "通过零代码封装引擎将「" + sourceName + "」的 " + mappings.size() + " 个 REST API 实时转为标准 MCP 服务。")));
        m.setUsageMd("通过智枢网关 `/mcp/v1/" + mcpCode + "` 调用即可透明转发至三方系统，无需暴露三方底层密钥。");
        m.setToolsJson(workflowEngine.toJson(tools));
        m.setSourceType("API_WRAPPER");
        m.setWrapperConfigJson(workflowEngine.toJson(wrapperCfg));
        m.setVersion(version);
        m.setActiveVersion(version);
        m.setDraftVersion("");
        m.setCreatedAt(now);
        m.setUpdatedAt(now);
        m.setCreatedBy(actor);
        m.setUpdatedBy(actor);
        m.setPublishedAt("");
        mcpMapper.insert(m);
        versionService.ensureSeededForAsset("MCP", mcpCode);

        if (!isDraft) {
            McpOrder order = new McpOrder();
            order.setOrderNo("MPB" + System.currentTimeMillis() % 100000000);
            order.setOrderType("PUBLISH_VERIFY");
            order.setTitle("API 封装发布审批 · " + m.getNameCn());
            order.setMcpCode(mcpCode);
            order.setAppCode(appCode);
            order.setApplicantId(sessionContext.getCurrentUserId(iam));
            order.setApplicantName(actor);
            order.setOrgCode(orgPrefix);
            order.setStatus("PENDING");
            order.setCreatedAt(now);
            orderMapper.insert(order);
            Map<String, Object> wfRun = workflowEngine.startWorkflowForOrder(m, order, sessionContext.getCurrentUserId(iam), actor);
            String wfName = wfRun != null && wfRun.get("workflow") != null ? ((WfProcessDef) wfRun.get("workflow")).getName() : "默认审批流";
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                    "mcp", wrapperMcpToMap(m),
                    "order", order,
                    "message", "API 封装 MCP " + mcpCode + " 已创建，自动触发 BPMN 2.0 流程「" + wfName + "」，审批单 " + order.getOrderNo()
            ));
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "mcp", wrapperMcpToMap(m),
                "message", "API 封装 MCP " + mcpCode + " 已保存为草稿，可随时编辑或提交 BPMN 审批"
        ));
    }

    @PutMapping("/wrappers/{mcpCode}")
    public ResponseEntity<?> updateWrapper(@PathVariable String mcpCode, @RequestBody Map<String, Object> body) {
        if (!canProvide()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权编辑 API 封装"));
        McpService m = mcpMapper.selectById(mcpCode);
        if (m == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "封装 MCP 不存在"));
        if ("PUBLISHING".equals(m.getStatus())) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "该封装正在 BPMN 审批中，暂不可直接编辑"));
        }

        String sourceId = String.valueOf(body.getOrDefault("sourceId", "src_crm")).trim();
        String wrapMode = String.valueOf(body.getOrDefault("wrapMode", "GATEWAY_PROXY")).trim();
        if (body.get("nameCn") != null && !String.valueOf(body.get("nameCn")).isBlank()) m.setNameCn(String.valueOf(body.get("nameCn")).trim());
        if (body.get("nameEn") != null && !String.valueOf(body.get("nameEn")).isBlank()) m.setNameEn(String.valueOf(body.get("nameEn")).trim());
        if (body.get("appCode") != null && !String.valueOf(body.get("appCode")).isBlank()) m.setAppCode(String.valueOf(body.get("appCode")).trim());
        if (body.get("categoryId") != null && !String.valueOf(body.get("categoryId")).isBlank()) {
            String cid = String.valueOf(body.get("categoryId")).trim();
            m.setCategoryId(cid);
            m.setCategoryName(iam.findCategoryName("MCP", cid));
        }
        if (body.get("summary") != null) m.setSummary(String.valueOf(body.get("summary")));
        if (body.get("version") != null && !String.valueOf(body.get("version")).isBlank()) {
            String v = String.valueOf(body.get("version")).trim();
            m.setVersion(v.startsWith("v") ? v : "v" + v);
        }

        List<Map<String, Object>> mappings = resolveMappings(sourceId, body);
        if (mappings.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "请至少保留 1 个映射的 API 接口"));
        }
        ApiDataSource src = sourceMapper.selectById(sourceId);
        Map<String, Object> wrapperCfg = new LinkedHashMap<>();
        wrapperCfg.put("sourceId", sourceId);
        wrapperCfg.put("sourceName", src != null ? src.getSourceName() : sourceId);
        wrapperCfg.put("baseUrl", src != null ? src.getBaseUrl() : "");
        wrapperCfg.put("wrapMode", wrapMode);
        wrapperCfg.put("mappings", mappings);

        m.setInvokeMode("GATEWAY_PROXY".equals(wrapMode) ? "REMOTE" : "LOCAL");
        m.setToolsJson(workflowEngine.toJson(mappings.stream().map(this::mappingToTool).toList()));
        m.setWrapperConfigJson(workflowEngine.toJson(wrapperCfg));
        m.setUpdatedAt(LocalDateTime.now().format(DT_MIN));
        m.setUpdatedBy(sessionContext.getCurrentUserName(iam));
        mcpMapper.updateById(m);

        boolean submitNow = "SUBMIT".equalsIgnoreCase(String.valueOf(body.getOrDefault("action", "")));
        if (submitNow && !"PUBLISHED".equals(m.getStatus())) {
            m.setStatus("PUBLISHING");
            m.setMarketStatus("UNLISTED");
            mcpMapper.updateById(m);
            McpOrder order = new McpOrder();
            order.setOrderNo("MPB" + System.currentTimeMillis() % 100000000);
            order.setOrderType("PUBLISH_VERIFY");
            order.setTitle("API 封装发布审批 · " + m.getNameCn());
            order.setMcpCode(mcpCode);
            order.setAppCode(m.getAppCode());
            order.setApplicantId(sessionContext.getCurrentUserId(iam));
            order.setApplicantName(sessionContext.getCurrentUserName(iam));
            order.setOrgCode(m.getAppCode() != null && m.getAppCode().length() >= 5 ? m.getAppCode().substring(0, 5) : "00601");
            order.setStatus("PENDING");
            order.setCreatedAt(LocalDateTime.now().format(DT_MIN));
            orderMapper.insert(order);
            workflowEngine.startWorkflowForOrder(m, order, sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam));
            return ResponseEntity.ok(Map.of("mcp", wrapperMcpToMap(m), "order", order, "message", "已更新配置并提交 BPMN 审批（工单 " + order.getOrderNo() + "）"));
        }
        return ResponseEntity.ok(Map.of("mcp", wrapperMcpToMap(m), "message", "API 封装配置已更新"));
    }

    // ===================== Helpers =====================

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> resolveMappings(String sourceId, Map<String, Object> body) {
        if (body.get("mappings") instanceof List<?> rawList && !rawList.isEmpty()) {
            List<Map<String, Object>> res = new ArrayList<>();
            for (Object item : rawList) {
                if (item instanceof Map<?, ?> mm) {
                    Map<String, Object> copy = new LinkedHashMap<>();
                    copy.put("apiCode", String.valueOf(mm.get("apiCode") != null ? mm.get("apiCode") : ""));
                    copy.put("sourceId", String.valueOf(mm.get("sourceId") != null ? mm.get("sourceId") : sourceId));
                    copy.put("method", String.valueOf(mm.get("method") != null ? mm.get("method") : "GET").toUpperCase());
                    copy.put("path", String.valueOf(mm.get("path") != null ? mm.get("path") : ""));
                    copy.put("toolName", String.valueOf(mm.get("toolName") != null ? mm.get("toolName") : "api_tool"));
                    copy.put("toolCnName", String.valueOf(mm.get("toolCnName") != null ? mm.get("toolCnName") : mm.get("toolName")));
                    copy.put("desc", String.valueOf(mm.get("desc") != null ? mm.get("desc") : ""));
                    copy.put("riskLevel", String.valueOf(mm.get("riskLevel") != null ? mm.get("riskLevel") : "READ_ONLY").toUpperCase());
                    res.add(copy);
                }
            }
            return res;
        }
        if (body.get("apiCodes") instanceof List<?> codes) {
            List<Map<String, Object>> res = new ArrayList<>();
            for (Object c : codes) {
                LegacyApi a = legacyApiMapper.selectById(String.valueOf(c));
                if (a != null) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("apiCode", a.getApiCode());
                    m.put("sourceId", a.getSourceId() != null ? a.getSourceId() : sourceId);
                    m.put("method", a.getMethod());
                    m.put("path", a.getPath());
                    m.put("toolName", a.getDefaultTool());
                    m.put("toolCnName", a.getCnName());
                    m.put("desc", a.getDescription());
                    m.put("riskLevel", a.getRisk());
                    res.add(m);
                }
            }
            return res;
        }
        return List.of();
    }

    private Map<String, Object> mappingToTool(Map<String, Object> m) {
        Map<String, Object> t = new LinkedHashMap<>();
        t.put("toolName", m.get("toolName"));
        t.put("toolCnName", m.get("toolCnName"));
        t.put("riskLevel", m.get("riskLevel"));
        t.put("desc", m.get("desc"));
        t.put("httpMethod", m.get("method"));
        t.put("httpPath", m.get("path"));
        return t;
    }

    private LegacyApi makeSyncApi(String code, String srcId, String method, String path, String cn, String desc, String tool, String risk, String now) {
        LegacyApi a = new LegacyApi();
        a.setApiCode(code);
        a.setSourceId(srcId);
        a.setVersion("V1");
        a.setMethod(method);
        a.setPath(path);
        a.setCnName(cn);
        a.setDescription(desc);
        a.setDefaultTool(tool);
        a.setRisk(risk);
        a.setTimeoutMs(8000);
        a.setUpdatedAt(now);
        return a;
    }

    private Map<String, Object> sourceToMap(ApiDataSource s, List<Map<String, Object>> apis) {
        String plain = "";
        if (s.getAuthSecretEnc() != null && !s.getAuthSecretEnc().isBlank()) {
            try { plain = crypto.decryptSecret(s.getAuthSecretEnc()); } catch (Exception e) { plain = s.getAuthSecretEnc(); }
        }
        String masked = plain.length() > 8
                ? plain.substring(0, 4) + "****" + plain.substring(plain.length() - 4)
                : (plain.isBlank() ? "" : "****");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sourceId", s.getSourceId());
        m.put("sourceName", s.getSourceName());
        m.put("sourceType", s.getSourceType());
        m.put("baseUrl", s.getBaseUrl());
        m.put("authType", s.getAuthType());
        m.put("authHeaderName", s.getAuthHeaderName());
        m.put("authSecret", plain);
        m.put("authSecretMasked", masked);
        m.put("openapiUrl", s.getOpenapiUrl() != null ? s.getOpenapiUrl() : "");
        m.put("healthStatus", s.getHealthStatus() != null ? s.getHealthStatus() : "HEALTHY");
        m.put("createdBy", s.getCreatedBy() != null ? s.getCreatedBy() : "");
        m.put("updatedBy", s.getUpdatedBy() != null ? s.getUpdatedBy() : "");
        m.put("createdAt", s.getCreatedAt() != null ? s.getCreatedAt() : "");
        m.put("updatedAt", s.getUpdatedAt() != null ? s.getUpdatedAt() : "");
        m.put("apiCount", apis.size());
        m.put("apis", apis);
        return m;
    }

    private Map<String, Object> apiToMap(LegacyApi a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("apiCode", a.getApiCode());
        m.put("sourceId", a.getSourceId() != null ? a.getSourceId() : "src_amg");
        m.put("version", a.getVersion());
        m.put("method", a.getMethod());
        m.put("path", a.getPath());
        m.put("cnName", a.getCnName());
        m.put("desc", a.getDescription());
        m.put("description", a.getDescription());
        m.put("defaultTool", a.getDefaultTool());
        m.put("risk", a.getRisk());
        m.put("timeoutMs", a.getTimeoutMs() != null ? a.getTimeoutMs() : 8000);
        m.put("updatedAt", a.getUpdatedAt() != null ? a.getUpdatedAt() : "");
        return m;
    }

    private Map<String, Object> wrapperMcpToMap(McpService m) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("mcpCode", m.getMcpCode());
        map.put("appCode", m.getAppCode());
        map.put("nameEn", m.getNameEn());
        map.put("nameCn", m.getNameCn());
        map.put("invokeMode", m.getInvokeMode());
        map.put("categoryId", m.getCategoryId());
        map.put("categoryName", m.getCategoryName());
        map.put("status", m.getStatus());
        map.put("marketStatus", m.getMarketStatus());
        map.put("sourceType", m.getSourceType() != null ? m.getSourceType() : "API_WRAPPER");
        map.put("wrapperConfig", proxyService.parseJsonMap(m.getWrapperConfigJson()));
        map.put("version", m.getVersion() != null ? m.getVersion() : "v1.0.0");
        map.put("createdAt", m.getCreatedAt() != null ? m.getCreatedAt() : "");
        map.put("updatedAt", m.getUpdatedAt() != null ? m.getUpdatedAt() : "");
        map.put("createdBy", m.getCreatedBy() != null ? m.getCreatedBy() : "");
        map.put("updatedBy", m.getUpdatedBy() != null ? m.getUpdatedBy() : "");
        map.put("publishedAt", m.getPublishedAt() != null ? m.getPublishedAt() : "");
        map.putAll(versionService.getVersionSummary("MCP", m.getMcpCode()));
        return map;
    }
}
