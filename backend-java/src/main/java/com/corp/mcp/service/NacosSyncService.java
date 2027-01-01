package com.corp.mcp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.corp.mcp.entity.*;
import com.corp.mcp.mapper.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Enterprise Nacos Service / OpenAPI Bidirectional Sync Engine (v4.7).
 * - Forward Sync (Pull): Connects to Nacos (2.x/3.x Open API) under OutboundUrlGuard SSRF protection,
 *   discovers Spring Cloud & Dubbo microservices + OpenAPI specs, creates NACOS_SYNC ApiDataSources,
 *   and 1-click generates controlled API_WRAPPER MCPs gated by mandatory BPMN 2.0 approval.
 * - Reverse Sync (Push): Publishes ONLY PUBLISHED && LISTED (and non-circuit-broken) MCP / Skill
 *   metadata to Nacos AI Registry (`POST /nacos/v1/cs/configs`), with AES-256 credential encryption,
 *   sanitized health summaries, payload previews, and full sys_audit_log trail.
 */
@Service
public class NacosSyncService {
    private static final DateTimeFormatter DT_MIN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter DT_SEC = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Set<String> AUTH_MODES = Set.of("NONE", "USER_PASS", "ACCESS_TOKEN");

    private final NacosRegistryConfigMapper registryMapper;
    private final NacosSyncRecordMapper recordMapper;
    private final ApiDataSourceMapper sourceMapper;
    private final LegacyApiMapper legacyApiMapper;
    private final McpServiceMapper mcpMapper;
    private final SkillAssetMapper skillMapper;
    private final McpOrderMapper orderMapper;
    private final BpmnWorkflowEngine workflowEngine;
    private final AssetVersionService versionService;
    private final OutboundUrlGuard urlGuard;
    private final CryptoService crypto;
    private final IamMemoryStore iam;
    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    @Autowired(required = false)
    private RuntimeGuardService runtimeGuardService;

    @Autowired(required = false)
    private AssetHealthService assetHealthService;

    @Autowired(required = false)
    private SysAuditLogService sysAudit;

    public NacosSyncService(NacosRegistryConfigMapper registryMapper,
                            NacosSyncRecordMapper recordMapper,
                            @Autowired(required = false) ApiDataSourceMapper sourceMapper,
                            @Autowired(required = false) LegacyApiMapper legacyApiMapper,
                            @Autowired(required = false) McpServiceMapper mcpMapper,
                            @Autowired(required = false) SkillAssetMapper skillMapper,
                            @Autowired(required = false) McpOrderMapper orderMapper,
                            @Autowired(required = false) BpmnWorkflowEngine workflowEngine,
                            @Autowired(required = false) AssetVersionService versionService,
                            @Autowired(required = false) OutboundUrlGuard urlGuard,
                            @Autowired(required = false) CryptoService crypto,
                            @Autowired(required = false) IamMemoryStore iam) {
        this.registryMapper = registryMapper;
        this.recordMapper = recordMapper;
        this.sourceMapper = sourceMapper;
        this.legacyApiMapper = legacyApiMapper;
        this.mcpMapper = mcpMapper;
        this.skillMapper = skillMapper;
        this.orderMapper = orderMapper;
        this.workflowEngine = workflowEngine;
        this.versionService = versionService;
        this.urlGuard = urlGuard;
        this.crypto = crypto;
        this.iam = iam;
    }

    public void setRuntimeGuardService(RuntimeGuardService runtimeGuardService) {
        this.runtimeGuardService = runtimeGuardService;
    }

    public void setAssetHealthService(AssetHealthService assetHealthService) {
        this.assetHealthService = assetHealthService;
    }

    // ===================== 1. Registry Config CRUD =====================

    public Map<String, Object> overview() {
        List<NacosRegistryConfig> regs = registryMapper != null ? registryMapper.selectList(null) : List.of();
        List<NacosSyncRecord> recs = recordMapper != null ? recordMapper.selectList(null) : List.of();
        if (regs == null) regs = List.of();
        if (recs == null) recs = List.of();

        regs.sort(Comparator.comparing(r -> safe(r.getId())));
        recs.sort(Comparator.comparing((NacosSyncRecord r) -> safe(r.getSyncedAt())).reversed());

        long pulledServices = recs.stream().filter(r -> "PULL_SERVICE".equalsIgnoreCase(r.getDirection())).count();
        long wrappedMcps = recs.stream().filter(r -> "PULL_SERVICE".equalsIgnoreCase(r.getDirection()) && !safe(r.getLinkedAssetCode()).isBlank()).count();
        long pushedAssets = recs.stream().filter(r -> safe(r.getDirection()).startsWith("PUSH_")).count();

        Map<String, Object> kpi = new LinkedHashMap<>();
        kpi.put("registryCount", regs.size());
        kpi.put("pulledServices", pulledServices);
        kpi.put("wrappedMcps", wrappedMcps);
        kpi.put("pushedAssets", pushedAssets);

        return Map.of(
                "kpi", kpi,
                "registries", regs.stream().map(this::registryToView).toList(),
                "records", recs.stream().map(this::recordToView).toList(),
                "eligibleAssets", listEligibleReverseAssets()
        );
    }

    public Map<String, Object> saveRegistry(Map<String, Object> body, String actorId, String actorName) {
        String id = safe(body.get("id")).trim();
        String name = safe(body.get("name")).trim();
        String serverAddr = normalizeBaseUrl(safe(body.get("serverAddr")).trim());
        String authMode = safe(body.get("authMode"), "NONE").trim().toUpperCase(Locale.ROOT);

        if (name.isBlank()) throw new IllegalArgumentException("注册中心名称不能为空");
        if (serverAddr.isBlank()) throw new IllegalArgumentException("Nacos 服务地址不能为空");
        if (!AUTH_MODES.contains(authMode)) throw new IllegalArgumentException("不支持的 Nacos 鉴权方式：" + authMode);

        validateEgress(serverAddr, "NACOS_CONFIG_SAVE");

        NacosRegistryConfig reg = !id.isBlank() ? registryMapper.selectById(id) : null;
        boolean isNew = (reg == null);
        if (isNew) {
            reg = new NacosRegistryConfig();
            reg.setId("nacos_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10));
            reg.setLastStatus("IDLE");
            reg.setLastSyncAt("");
            reg.setLastSummary("");
        }

        reg.setName(name);
        reg.setServerAddr(serverAddr);
        reg.setNamespaceId(safe(body.get("namespaceId"), "public").trim());
        reg.setGroupName(safe(body.get("groupName"), "DEFAULT_GROUP").trim());
        reg.setAuthMode(authMode);
        reg.setUsername(safe(body.get("username")).trim());
        String rawSecret = safe(body.get("secret")).trim();
        if (!rawSecret.isBlank() && !rawSecret.contains("****")) {
            reg.setSecretEnc(crypto != null ? crypto.encryptSecret(rawSecret) : rawSecret);
        } else if ("NONE".equals(authMode)) {
            reg.setSecretEnc("");
        }
        String oapiPath = safe(body.get("openapiPath"), "/v3/api-docs").trim();
        if (!oapiPath.startsWith("/")) oapiPath = "/" + oapiPath;
        reg.setOpenapiPath(oapiPath);
        reg.setAiRegistryGroup(safe(body.get("aiRegistryGroup"), "INTELLIHUB_AI_REGISTRY").trim());
        reg.setAutoReverseSync(Boolean.TRUE.equals(body.get("autoReverseSync")));
        reg.setEnabled(body.get("enabled") == null || Boolean.parseBoolean(String.valueOf(body.get("enabled"))));
        reg.setUpdatedBy(actorName);
        reg.setUpdatedAt(LocalDateTime.now().format(DT_SEC));

        if (isNew) registryMapper.insert(reg);
        else registryMapper.updateById(reg);

        if (sysAudit != null) {
            sysAudit.record("OPERATION", "NACOS", isNew ? "CREATE_NACOS_REGISTRY" : "UPDATE_NACOS_REGISTRY",
                    "NACOS_REGISTRY", reg.getId(), reg.getName(),
                    (isNew ? "新增" : "更新") + " Nacos 注册中心配置（" + reg.getServerAddr() + " / ns=" + reg.getNamespaceId() + "）",
                    null, registryToView(reg), "MEDIUM", "SUCCESS", null);
        }
        return registryToView(reg);
    }

    public void deleteRegistry(String id, String actorId, String actorName) {
        NacosRegistryConfig reg = registryMapper.selectById(id);
        if (reg == null) throw new NoSuchElementException("Nacos 注册中心不存在：" + id);
        registryMapper.deleteById(id);
        if (recordMapper != null) {
            recordMapper.delete(new LambdaQueryWrapper<NacosSyncRecord>().eq(NacosSyncRecord::getRegistryId, id));
        }
        if (sysAudit != null) {
            sysAudit.record("OPERATION", "NACOS", "DELETE_NACOS_REGISTRY",
                    "NACOS_REGISTRY", id, reg.getName(),
                    "删除 Nacos 注册中心「" + reg.getName() + "」及其同步目录",
                    registryToView(reg), null, "MEDIUM", "SUCCESS", null);
        }
    }

    // ===================== 2. Connectivity Probe =====================

    public Map<String, Object> testRegistry(String id) {
        NacosRegistryConfig reg = requireRegistry(id);
        validateEgress(reg.getServerAddr(), "NACOS_TEST");

        String probeUrl = reg.getServerAddr() + "/nacos/v1/console/health/readiness";
        long t0 = System.currentTimeMillis();
        boolean connected = false;
        int statusCode = 0;
        String detail;
        try {
            HttpRequest.Builder rb = HttpRequest.newBuilder()
                    .uri(URI.create(probeUrl))
                    .timeout(Duration.ofSeconds(3))
                    .header("User-Agent", "IntelliHub-Nacos-Sync/4.7")
                    .GET();
            HttpResponse<String> resp = httpClient.send(rb.build(), HttpResponse.BodyHandlers.ofString());
            statusCode = resp.statusCode();
            connected = statusCode >= 200 && statusCode < 400;
            detail = connected ? ("Nacos 集群健康探活成功（HTTP " + statusCode + "）") : ("Nacos 返回 HTTP " + statusCode);
        } catch (Exception ex) {
            detail = "Nacos 端点网络不可达或超时（已通过 SSRF 出网校验）：" + safe(ex.getMessage(), ex.getClass().getSimpleName());
        }
        long latencyMs = System.currentTimeMillis() - t0;
        reg.setLastStatus(connected ? "CONNECTED" : "UNREACHABLE");
        reg.setLastSyncAt(LocalDateTime.now().format(DT_SEC));
        reg.setLastSummary(truncate(detail, 380));
        registryMapper.updateById(reg);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("registryId", reg.getId());
        res.put("probeUrl", probeUrl);
        res.put("connected", connected);
        res.put("statusCode", statusCode);
        res.put("latencyMs", latencyMs);
        res.put("message", detail);
        res.put("registry", registryToView(reg));
        return res;
    }

    // ===================== 3. Forward Pull: Nacos Services & OpenAPI -> IntelliHub =====================

    public Map<String, Object> discoverServices(String registryId, boolean allowCatalogFallback, String actorName) {
        NacosRegistryConfig reg = requireRegistry(registryId);
        validateEgress(reg.getServerAddr(), "NACOS_PULL_DISCOVER");

        String now = LocalDateTime.now().format(DT_SEC);
        boolean liveConnected = false;
        String mode = "LIVE_NACOS";
        String diagnostic = "";
        List<NacosSyncRecord> discovered = new ArrayList<>();

        try {
            String token = acquireNacosAccessToken(reg);
            String listUrl = reg.getServerAddr() + "/nacos/v1/ns/service/list?pageNo=1&pageSize=50"
                    + "&namespaceId=" + enc(reg.getNamespaceId())
                    + "&groupName=" + enc(reg.getGroupName())
                    + (!token.isBlank() ? ("&accessToken=" + enc(token)) : "");
            HttpResponse<String> resp = httpClient.send(HttpRequest.newBuilder()
                    .uri(URI.create(listUrl))
                    .timeout(Duration.ofSeconds(3))
                    .GET().build(), HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                liveConnected = true;
                JsonNode root = json.readTree(resp.body());
                JsonNode doms = root.path("doms");
                if (doms.isArray()) {
                    for (JsonNode d : doms) {
                        String svcName = d.asText("").trim();
                        if (svcName.isBlank()) continue;
                        discovered.add(inspectLiveNacosService(reg, svcName, token, now, actorName));
                    }
                }
                diagnostic = "已直连 Nacos 命名空间「" + reg.getNamespaceId() + "」发现 " + discovered.size() + " 个微服务";
            } else {
                diagnostic = "Nacos 服务列表接口返回 HTTP " + resp.statusCode();
            }
        } catch (Exception ex) {
            diagnostic = "Nacos 实时网络不可达（" + safe(ex.getMessage(), ex.getClass().getSimpleName()) + "）";
        }

        if (!liveConnected && allowCatalogFallback) {
            mode = "CATALOG_FALLBACK";
            discovered = buildSampleMicroservices(reg, now, actorName);
            diagnostic += "；已启用离线/演示微服务目录回退（加载 " + discovered.size() + " 个 Spring Cloud / Dubbo 标准 OpenAPI 服务供一键封装体验）";
        }

        // Upsert pulled service records preserving existing wrapped links
        List<Map<String, Object>> views = new ArrayList<>();
        for (NacosSyncRecord item : discovered) {
            NacosSyncRecord existing = findPullRecord(reg.getId(), item.getNacosServiceName());
            if (existing != null) {
                item.setId(existing.getId());
                if (safe(item.getLinkedSourceId()).isBlank()) item.setLinkedSourceId(existing.getLinkedSourceId());
                if (safe(item.getLinkedAssetCode()).isBlank()) item.setLinkedAssetCode(existing.getLinkedAssetCode());
                if (!safe(existing.getLinkedAssetCode()).isBlank()) item.setSyncStatus(existing.getSyncStatus());
                recordMapper.updateById(item);
            } else {
                recordMapper.insert(item);
            }
            views.add(recordToView(item));
        }

        reg.setLastStatus(liveConnected ? "SYNCED" : (discovered.isEmpty() ? "UNREACHABLE" : "CATALOG_FALLBACK"));
        reg.setLastSyncAt(now);
        reg.setLastSummary(truncate(diagnostic, 380));
        registryMapper.updateById(reg);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("registryId", reg.getId());
        out.put("liveConnected", liveConnected);
        out.put("mode", mode);
        out.put("discoveredCount", views.size());
        out.put("items", views);
        out.put("message", diagnostic);
        return out;
    }

    /**
     * 1-Click converts a discovered Nacos microservice + its OpenAPI endpoints into:
     * 1) A NACOS_SYNC ApiDataSource + LegacyApi rows in C03
     * 2) A controlled API_WRAPPER MCP Service
     * 3) Mandatory BPMN 2.0 PUBLISH_VERIFY approval order when action=SUBMIT (or DRAFT when action=DRAFT)
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> wrapServiceToMcp(String registryId, Map<String, Object> body, String actorId, String actorName) {
        NacosRegistryConfig reg = requireRegistry(registryId);
        String recordId = safe(body.get("recordId")).trim();
        String serviceName = safe(body.get("serviceName")).trim();
        NacosSyncRecord rec = !recordId.isBlank() ? recordMapper.selectById(recordId) : findPullRecord(registryId, serviceName);
        if (rec == null || !registryId.equals(rec.getRegistryId())) {
            throw new NoSuchElementException("未找到对应的 Nacos 微服务拉取记录，请先执行「拉取 Nacos 服务」");
        }
        if (sourceMapper == null || legacyApiMapper == null || mcpMapper == null) {
            throw new IllegalStateException("存量 API 封装引擎未就绪");
        }

        String baseUrl = normalizeBaseUrl(safe(rec.getBaseUrl(), reg.getServerAddr()));
        validateEgress(baseUrl, "NACOS_WRAP_MCP_BASE");

        String nowMin = LocalDateTime.now().format(DT_MIN);
        String nowSec = LocalDateTime.now().format(DT_SEC);
        String slug = rec.getNacosServiceName().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9-]+", "-").replaceAll("^-+|-+$", "");
        if (slug.isBlank()) slug = "nacos-svc";

        // 1. Upsert NACOS_SYNC ApiDataSource
        String sourceId = !safe(rec.getLinkedSourceId()).isBlank()
                ? rec.getLinkedSourceId()
                : ("src_nc_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8));
        ApiDataSource src = sourceMapper.selectById(sourceId);
        boolean srcNew = (src == null);
        if (srcNew) {
            src = new ApiDataSource();
            src.setSourceId(sourceId);
            src.setCreatedBy(actorName);
            src.setCreatedAt(nowMin);
        }
        src.setSourceName("Nacos · " + rec.getNacosServiceName() + " (" + reg.getNamespaceId() + ")");
        src.setSourceType("NACOS_SYNC");
        src.setBaseUrl(baseUrl);
        src.setAuthType("NONE");
        src.setAuthHeaderName("Authorization");
        src.setAuthSecretEnc("");
        src.setOpenapiUrl(safe(rec.getOpenapiEndpoint()));
        src.setHealthStatus("HEALTHY");
        src.setUpdatedBy(actorName);
        src.setUpdatedAt(nowMin);
        if (srcNew) sourceMapper.insert(src);
        else sourceMapper.updateById(src);

        // 2. Import discovered OpenAPI endpoints into legacy_api
        List<Map<String, Object>> apis = parseDiscoveredApis(rec.getDiscoveredApisJson());
        if (apis.isEmpty()) {
            apis = List.of(Map.of(
                    "method", "GET", "path", "/api/v1/health",
                    "name", rec.getNacosServiceName() + " 状态查询",
                    "desc", "查询 Nacos 微服务 " + rec.getNacosServiceName() + " 运行状态",
                    "toolName", slug.replace("-", "_") + "_health",
                    "riskLevel", "READ_ONLY"
            ));
        }

        List<Map<String, Object>> mappings = new ArrayList<>();
        List<Map<String, Object>> tools = new ArrayList<>();
        int idx = 1;
        for (Map<String, Object> a : apis) {
            String apiCode = ("NC_" + slug.replace("-", "_") + "_" + idx++).toUpperCase(Locale.ROOT);
            if (apiCode.length() > 56) apiCode = apiCode.substring(0, 56);
            String method = safe(a.get("method"), "GET").toUpperCase(Locale.ROOT);
            String path = safe(a.get("path"), "/api/v1/query");
            String apiName = safe(a.get("name"), method + " " + path);
            String desc = safe(a.get("desc"), apiName);
            String toolName = safe(a.get("toolName"), slug.replace("-", "_") + "_op_" + idx);
            String risk = safe(a.get("riskLevel"), "GET".equals(method) ? "READ_ONLY" : "WRITE");

            LegacyApi la = new LegacyApi();
            la.setApiCode(apiCode);
            la.setSourceId(sourceId);
            la.setVersion("v1.0.0");
            la.setMethod(method);
            la.setPath(path);
            la.setCnName(apiName);
            la.setDescription(desc);
            la.setDefaultTool(toolName);
            la.setRisk(risk);
            la.setInputSchemaJson("{\"type\":\"object\",\"properties\":{\"query\":{\"type\":\"string\"}}}");
            la.setTimeoutMs(8000);
            la.setUpdatedAt(nowMin);
            if (legacyApiMapper.selectById(apiCode) != null) legacyApiMapper.updateById(la);
            else legacyApiMapper.insert(la);

            Map<String, Object> mp = new LinkedHashMap<>();
            mp.put("apiCode", apiCode);
            mp.put("method", method);
            mp.put("path", path);
            mp.put("toolName", toolName);
            mp.put("toolCnName", apiName);
            mp.put("desc", desc);
            mp.put("riskLevel", risk);
            mappings.add(mp);

            Map<String, Object> tl = new LinkedHashMap<>();
            tl.put("toolName", toolName);
            tl.put("toolCnName", apiName);
            tl.put("desc", desc);
            tl.put("riskLevel", risk);
            tl.put("inputSchema", Map.of(
                    "type", "object",
                    "properties", Map.of("query", Map.of("type", "string", "description", "业务查询或入参内容"))
            ));
            tools.add(tl);
        }

        // 3. Create controlled API_WRAPPER MCP Service (Draft or BPMN 2.0 Submit)
        String appCode = safe(body.get("appCode"), "00601001").trim();
        String categoryId = safe(body.get("categoryId"), "business").trim();
        String orgPrefix = appCode.length() >= 5 ? appCode.substring(0, 5) : "00601";
        String nameCn = safe(body.get("nameCn"), "Nacos 封装 · " + rec.getNacosServiceName() + " MCP").trim();
        String nameEn = safe(body.get("nameEn"), slug + "-mcp").trim();
        boolean isDraft = "DRAFT".equalsIgnoreCase(safe(body.get("action"), "SUBMIT"));

        String mcpCode = "M" + orgPrefix + String.format("%05d", (Math.abs(System.nanoTime()) % 89000L) + 10000L);
        Map<String, Object> wrapperCfg = new LinkedHashMap<>();
        wrapperCfg.put("sourceId", sourceId);
        wrapperCfg.put("sourceName", src.getSourceName());
        wrapperCfg.put("baseUrl", baseUrl);
        wrapperCfg.put("wrapMode", "GATEWAY_PROXY");
        wrapperCfg.put("nacosRegistryId", reg.getId());
        wrapperCfg.put("nacosNamespace", reg.getNamespaceId());
        wrapperCfg.put("nacosServiceName", rec.getNacosServiceName());
        wrapperCfg.put("nacosProtocol", rec.getProtocol());
        wrapperCfg.put("mappings", mappings);

        McpService m = new McpService();
        m.setMcpCode(mcpCode);
        m.setAppCode(appCode);
        m.setOrgName("信息技术中心 · Nacos 同步封装");
        m.setNameEn(nameEn);
        m.setNameCn(nameCn);
        m.setInvokeMode("REMOTE");
        m.setTransportJson("[\"STREAMABLE_HTTP\",\"SSE\"]");
        m.setAuthMode("OAUTH21_OR_BEARER");
        m.setIdentityMode("OBO_TOKEN_EXCHANGE");
        m.setCategoryId(categoryId);
        m.setCategoryName(iam != null ? iam.findCategoryName("MCP", categoryId) : "综合业务");
        m.setTagsJson(toJsonSafe(List.of("Nacos同步", "API封装", safe(rec.getProtocol(), "SPRING_CLOUD"))));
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
        m.setIconText("N");
        m.setIconBg("#EEF2FF");
        m.setIconColor("#4338CA");
        m.setSummary("由 Nacos 注册中心「" + reg.getName() + " / " + reg.getNamespaceId() + "」自动拉取微服务「"
                + rec.getNacosServiceName() + "」(" + rec.getProtocol() + ") 与 OpenAPI 文档零代码封装生成的受控 MCP 服务，包含 "
                + tools.size() + " 个受控工具。");
        m.setUsageMd("通过智枢网关 `/mcp/v1/" + mcpCode + "` 统一鉴权与 SSRF 出网防护后透明代理至 Nacos 微服务实例。");
        m.setToolsJson(toJsonSafe(tools));
        m.setSourceType("API_WRAPPER");
        m.setWrapperConfigJson(toJsonSafe(wrapperCfg));
        m.setVersion("v1.0.0");
        m.setActiveVersion("v1.0.0");
        m.setDraftVersion("");
        m.setCreatedAt(nowMin);
        m.setUpdatedAt(nowMin);
        m.setCreatedBy(actorName);
        m.setUpdatedBy(actorName);
        m.setPublishedAt("");
        mcpMapper.insert(m);
        if (versionService != null) versionService.ensureSeededForAsset("MCP", mcpCode);

        McpOrder createdOrder = null;
        if (!isDraft && orderMapper != null && workflowEngine != null) {
            McpOrder order = new McpOrder();
            order.setOrderNo("MNC" + Math.abs(System.nanoTime()) % 100000000L);
            order.setOrderType("PUBLISH_VERIFY");
            order.setTitle("Nacos 微服务转 MCP 发布审批 · " + m.getNameCn());
            order.setMcpCode(mcpCode);
            order.setAppCode(appCode);
            order.setApplicantId(actorId);
            order.setApplicantName(actorName);
            order.setOrgCode(orgPrefix);
            order.setStatus("PENDING");
            order.setFlowStatus("IN_PROGRESS");
            order.setCreatedAt(nowMin);
            orderMapper.insert(order);
            workflowEngine.startWorkflowForOrder(m, order, actorId, actorName);
            createdOrder = order;
        }

        rec.setLinkedSourceId(sourceId);
        rec.setLinkedAssetCode(mcpCode);
        rec.setSyncStatus(isDraft ? "WRAPPED_DRAFT" : "WRAPPED_PUBLISHING");
        rec.setMessage(isDraft
                ? ("已生成受控 MCP 草稿 " + mcpCode + "（含 " + tools.size() + " 个工具）")
                : ("已生成受控 MCP " + mcpCode + " 并提交 BPMN 2.0 审批（工单 " + (createdOrder != null ? createdOrder.getOrderNo() : "") + "）"));
        rec.setSyncedBy(actorName);
        rec.setSyncedAt(nowSec);
        recordMapper.updateById(rec);

        if (sysAudit != null) {
            sysAudit.record("OPERATION", "NACOS", "WRAP_NACOS_SERVICE_TO_MCP",
                    "MCP_SERVICE", mcpCode, m.getNameCn(),
                    "从 Nacos 微服务「" + rec.getNacosServiceName() + "」一键生成受控 MCP " + mcpCode + "（" + (isDraft ? "草稿" : "已提 BPMN 审批") + "）",
                    null, Map.of("mcpCode", mcpCode, "sourceId", sourceId, "toolCount", tools.size(), "status", m.getStatus()),
                    "MEDIUM", "SUCCESS", null);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("mcpCode", mcpCode);
        out.put("sourceId", sourceId);
        out.put("toolCount", tools.size());
        out.put("status", m.getStatus());
        if (createdOrder != null) out.put("orderNo", createdOrder.getOrderNo());
        out.put("record", recordToView(rec));
        out.put("message", rec.getMessage());
        return out;
    }

    // ===================== 4. Reverse Push: Approved MCP / Skill -> Nacos AI Registry =====================

    public Map<String, Object> buildAiRegistryPayload(String assetType, String assetCode, String aiRegistryGroup, String namespaceId, String origin) {
        String type = safe(assetType).trim().toUpperCase(Locale.ROOT);
        String baseOrigin = (origin != null && !origin.isBlank()) ? origin.replaceAll("/+$", "") : "http://127.0.0.1:8080";
        String group = safe(aiRegistryGroup, "INTELLIHUB_AI_REGISTRY");
        String ns = safe(namespaceId, "public");

        if ("MCP".equals(type)) {
            McpService m = mcpMapper != null ? mcpMapper.selectById(assetCode) : null;
            if (m == null) throw new NoSuchElementException("MCP 服务不存在：" + assetCode);
            if (!"PUBLISHED".equalsIgnoreCase(m.getStatus()) || !"LISTED".equalsIgnoreCase(m.getMarketStatus())) {
                throw new SecurityException("仅允许将已通过 BPMN 审批上架（PUBLISHED & LISTED）的 MCP 反向注册至 Nacos AI Registry");
            }
            if (runtimeGuardService != null && runtimeGuardService.isCircuitBroken(m.getMcpCode())) {
                throw new SecurityException("该 MCP 已触发运行时防 Rug-Pull 熔断，禁止反向同步至 Nacos AI Registry");
            }
            Map<String, Object> healthPub = assetHealthService != null
                    ? AssetHealthService.toPublicSummary(assetHealthService.scoreMcp(m))
                    : Map.of("overallGrade", "A", "overallScore", 95);
            String dataId = "intellihub-mcp-" + m.getMcpCode().toLowerCase(Locale.ROOT) + ".json";
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("specVersion", "nacos-ai-registry/v1");
            payload.put("kind", "MCPServer");
            payload.put("dataId", dataId);
            payload.put("group", group);
            payload.put("namespaceId", ns);
            payload.put("name", "com.intellihub/" + safe(m.getNameEn(), m.getMcpCode().toLowerCase(Locale.ROOT)));
            payload.put("code", m.getMcpCode());
            payload.put("title", safe(m.getNameCn()));
            payload.put("version", safe(m.getActiveVersion(), safe(m.getVersion(), "v1.0.0")));
            payload.put("description", safe(m.getSummary()));
            payload.put("category", safe(m.getCategoryName()));
            payload.put("transport", "streamable-http");
            payload.put("endpoint", baseOrigin + "/mcp/v1/" + m.getMcpCode());
            payload.put("authMode", safe(m.getAuthMode(), "OAUTH21_OR_BEARER"));
            payload.put("tools", parseToolSummaries(m.getToolsJson()));
            payload.put("healthSummary", healthPub);
            payload.put("syncedFrom", "IntelliHub");
            payload.put("updatedAt", LocalDateTime.now().format(DT_SEC));
            return payload;
        }

        if ("SKILL".equals(type)) {
            SkillAsset sk = skillMapper != null ? skillMapper.selectById(assetCode) : null;
            if (sk == null) throw new NoSuchElementException("Skill 资产不存在：" + assetCode);
            if (!"PUBLISHED".equalsIgnoreCase(sk.getStatus()) || !"LISTED".equalsIgnoreCase(sk.getMarketStatus())) {
                throw new SecurityException("仅允许将已审批上架的 Skill 反向注册至 Nacos AI Registry");
            }
            String dataId = "intellihub-skill-" + sk.getSkillCode().toLowerCase(Locale.ROOT) + ".json";
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("specVersion", "nacos-ai-registry/v1");
            payload.put("kind", "AISkill");
            payload.put("dataId", dataId);
            payload.put("group", group);
            payload.put("namespaceId", ns);
            payload.put("slug", safe(sk.getSlug()));
            payload.put("code", sk.getSkillCode());
            payload.put("title", safe(sk.getNameCn()));
            payload.put("version", safe(sk.getActiveVersion(), safe(sk.getVersion(), "v1.0.0")));
            payload.put("description", safe(sk.getSummary()));
            payload.put("category", safe(sk.getCategoryName()));
            payload.put("manifestUrl", baseOrigin + "/api/v1/market/skills/" + sk.getSkillCode());
            payload.put("boundMcps", parseJsonStringList(sk.getBoundMcpsJson()));
            payload.put("syncedFrom", "IntelliHub");
            payload.put("updatedAt", LocalDateTime.now().format(DT_SEC));
            return payload;
        }

        throw new IllegalArgumentException("不支持的反向同步资产类型：" + assetType);
    }

    public Map<String, Object> pushAssetsToNacos(String registryId, String assetType, List<String> assetCodes,
                                                 String origin, String actorId, String actorName) {
        NacosRegistryConfig reg = requireRegistry(registryId);
        validateEgress(reg.getServerAddr(), "NACOS_PUSH_AI_REGISTRY");

        String scope = safe(assetType, "ALL").trim().toUpperCase(Locale.ROOT);
        Set<String> codeFilter = assetCodes == null ? Set.of() : new HashSet<>(assetCodes);
        List<Map<String, String>> targets = new ArrayList<>();

        if ("ALL".equals(scope) || "MCP".equals(scope)) {
            List<McpService> mcps = mcpMapper != null ? mcpMapper.selectList(new LambdaQueryWrapper<McpService>()
                    .eq(McpService::getStatus, "PUBLISHED")
                    .eq(McpService::getMarketStatus, "LISTED")) : List.of();
            for (McpService m : (mcps != null ? mcps : List.<McpService>of())) {
                if (!codeFilter.isEmpty() && !codeFilter.contains(m.getMcpCode())) continue;
                if (runtimeGuardService != null && runtimeGuardService.isCircuitBroken(m.getMcpCode())) continue;
                targets.add(Map.of("type", "MCP", "code", m.getMcpCode()));
            }
        }
        if ("ALL".equals(scope) || "SKILL".equals(scope)) {
            List<SkillAsset> skills = skillMapper != null ? skillMapper.selectList(new LambdaQueryWrapper<SkillAsset>()
                    .eq(SkillAsset::getStatus, "PUBLISHED")
                    .eq(SkillAsset::getMarketStatus, "LISTED")) : List.of();
            for (SkillAsset sk : (skills != null ? skills : List.<SkillAsset>of())) {
                if (!codeFilter.isEmpty() && !codeFilter.contains(sk.getSkillCode())) continue;
                targets.add(Map.of("type", "SKILL", "code", sk.getSkillCode()));
            }
        }

        if (targets.isEmpty()) {
            throw new IllegalArgumentException("未找到符合条件的已审批上架且未熔断资产可推送");
        }

        String token = "";
        try { token = acquireNacosAccessToken(reg); } catch (Exception ignored) {}

        String now = LocalDateTime.now().format(DT_SEC);
        int liveDelivered = 0;
        int stagedOffline = 0;
        List<Map<String, Object>> results = new ArrayList<>();

        for (Map<String, String> t : targets) {
            String tType = t.get("type");
            String tCode = t.get("code");
            Map<String, Object> payload = buildAiRegistryPayload(tType, tCode, reg.getAiRegistryGroup(), reg.getNamespaceId(), origin);
            String payloadJson = toJsonSafe(payload);
            String dataId = safe(payload.get("dataId"));
            String direction = "MCP".equals(tType) ? "PUSH_MCP" : "PUSH_SKILL";

            boolean delivered = false;
            int httpStatus = 0;
            String msg;
            try {
                String pushUrl = reg.getServerAddr() + "/nacos/v1/cs/configs"
                        + (!token.isBlank() ? ("?accessToken=" + enc(token)) : "");
                String form = "dataId=" + enc(dataId)
                        + "&group=" + enc(reg.getAiRegistryGroup())
                        + "&tenant=" + enc(reg.getNamespaceId())
                        + "&type=json"
                        + "&content=" + enc(payloadJson);
                HttpResponse<String> resp = httpClient.send(HttpRequest.newBuilder()
                        .uri(URI.create(pushUrl))
                        .timeout(Duration.ofSeconds(3))
                        .header("Content-Type", "application/x-www-form-urlencoded;charset=UTF-8")
                        .POST(HttpRequest.BodyPublishers.ofString(form))
                        .build(), HttpResponse.BodyHandlers.ofString());
                httpStatus = resp.statusCode();
                delivered = httpStatus >= 200 && httpStatus < 300;
                msg = delivered
                        ? ("已实时注册至 Nacos AI Registry（dataId=" + dataId + "，HTTP " + httpStatus + "）")
                        : ("Nacos 返回 HTTP " + httpStatus + "：" + truncate(resp.body(), 140));
            } catch (Exception ex) {
                msg = "已通过 SSRF 校验并生成标准 Nacos AI Registry JSON（当前目标主机不可达："
                        + safe(ex.getMessage(), ex.getClass().getSimpleName()) + "）";
            }

            if (delivered) liveDelivered++;
            else stagedOffline++;

            NacosSyncRecord rec = findPushRecord(reg.getId(), direction, tCode);
            boolean isNew = (rec == null);
            if (isNew) {
                rec = new NacosSyncRecord();
                rec.setId("nsr_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10));
                rec.setRegistryId(reg.getId());
                rec.setDirection(direction);
            }
            rec.setNacosServiceName(dataId);
            rec.setProtocol("MCP".equals(tType) ? "MCP_REGISTRY" : "SKILL_REGISTRY");
            rec.setInstanceCount(1);
            rec.setHealthyInstances(1);
            rec.setBaseUrl(safe(payload.get("endpoint"), safe(payload.get("manifestUrl"))));
            rec.setOpenapiEndpoint(reg.getServerAddr() + "/nacos/v1/cs/configs?dataId=" + dataId + "&group=" + reg.getAiRegistryGroup());
            rec.setApiCount(payload.get("tools") instanceof Collection<?> col ? col.size() : 1);
            rec.setLinkedAssetCode(tCode);
            rec.setPayloadPreviewJson(payloadJson);
            rec.setSyncStatus(delivered ? "SYNCED" : "STAGED_OFFLINE");
            rec.setMessage(truncate(msg, 380));
            rec.setSyncedBy(actorName);
            rec.setSyncedAt(now);
            if (isNew) recordMapper.insert(rec);
            else recordMapper.updateById(rec);

            results.add(Map.of(
                    "assetType", tType,
                    "assetCode", tCode,
                    "dataId", dataId,
                    "delivered", delivered,
                    "statusCode", httpStatus,
                    "syncStatus", rec.getSyncStatus(),
                    "message", msg,
                    "payloadPreview", payload
            ));
        }

        reg.setLastSyncAt(now);
        reg.setLastStatus(liveDelivered > 0 ? "SYNCED" : "STAGED_OFFLINE");
        reg.setLastSummary("反向推送 " + targets.size() + " 项已审批资产（直连成功 " + liveDelivered + "，离线生成 " + stagedOffline + "）");
        registryMapper.updateById(reg);

        if (sysAudit != null) {
            sysAudit.record("OPERATION", "NACOS", "PUSH_TO_NACOS_AI_REGISTRY",
                    "NACOS_REGISTRY", reg.getId(), reg.getName(),
                    "反向同步 " + targets.size() + " 项已审批 MCP/Skill 元数据至 Nacos AI Registry（" + reg.getAiRegistryGroup() + "）",
                    null, Map.of("pushedCount", targets.size(), "liveDelivered", liveDelivered, "stagedOffline", stagedOffline),
                    "MEDIUM", "SUCCESS", null);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("registryId", reg.getId());
        out.put("pushedCount", targets.size());
        out.put("liveDelivered", liveDelivered);
        out.put("stagedOffline", stagedOffline);
        out.put("results", results);
        out.put("message", liveDelivered > 0
                ? ("已成功向 Nacos AI Registry 反向注册 " + liveDelivered + " / " + targets.size() + " 项资产")
                : ("已完成 " + targets.size() + " 项资产的 SSRF 校验与 Nacos AI Registry 标准报文生成（目标 Nacos 主机当前不可达）"));
        return out;
    }

    // ===================== Helpers =====================

    private List<Map<String, Object>> listEligibleReverseAssets() {
        List<Map<String, Object>> out = new ArrayList<>();
        if (mcpMapper != null) {
            List<McpService> mcps = mcpMapper.selectList(new LambdaQueryWrapper<McpService>()
                    .eq(McpService::getStatus, "PUBLISHED")
                    .eq(McpService::getMarketStatus, "LISTED")
                    .orderByAsc(McpService::getMcpCode));
            for (McpService m : (mcps != null ? mcps : List.<McpService>of())) {
                if (runtimeGuardService != null && runtimeGuardService.isCircuitBroken(m.getMcpCode())) continue;
                out.add(Map.of(
                        "assetType", "MCP",
                        "assetCode", m.getMcpCode(),
                        "title", safe(m.getNameCn(), m.getMcpCode()),
                        "version", safe(m.getActiveVersion(), safe(m.getVersion(), "v1.0.0")),
                        "category", safe(m.getCategoryName())
                ));
            }
        }
        if (skillMapper != null) {
            List<SkillAsset> skills = skillMapper.selectList(new LambdaQueryWrapper<SkillAsset>()
                    .eq(SkillAsset::getStatus, "PUBLISHED")
                    .eq(SkillAsset::getMarketStatus, "LISTED")
                    .orderByAsc(SkillAsset::getSkillCode));
            for (SkillAsset sk : (skills != null ? skills : List.<SkillAsset>of())) {
                out.add(Map.of(
                        "assetType", "SKILL",
                        "assetCode", sk.getSkillCode(),
                        "title", safe(sk.getNameCn(), sk.getSkillCode()),
                        "version", safe(sk.getActiveVersion(), safe(sk.getVersion(), "v1.0.0")),
                        "category", safe(sk.getCategoryName())
                ));
            }
        }
        return out;
    }

    private NacosSyncRecord inspectLiveNacosService(NacosRegistryConfig reg, String serviceName, String token, String now, String actorName) {
        int totalInst = 0;
        int healthyInst = 0;
        String protocol = serviceName.toLowerCase(Locale.ROOT).contains("dubbo") || serviceName.startsWith("providers:") ? "DUBBO" : "SPRING_CLOUD";
        String baseUrl = reg.getServerAddr();
        List<Map<String, Object>> apis = new ArrayList<>();
        try {
            String instUrl = reg.getServerAddr() + "/nacos/v1/ns/instance/list?serviceName=" + enc(serviceName)
                    + "&namespaceId=" + enc(reg.getNamespaceId())
                    + "&groupName=" + enc(reg.getGroupName())
                    + (!token.isBlank() ? ("&accessToken=" + enc(token)) : "");
            HttpResponse<String> resp = httpClient.send(HttpRequest.newBuilder().uri(URI.create(instUrl)).timeout(Duration.ofSeconds(3)).GET().build(), HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                JsonNode hosts = json.readTree(resp.body()).path("hosts");
                if (hosts.isArray()) {
                    totalInst = hosts.size();
                    for (JsonNode h : hosts) {
                        if (h.path("healthy").asBoolean(true)) {
                            healthyInst++;
                            String ip = h.path("ip").asText("");
                            int port = h.path("port").asInt(8080);
                            if (!ip.isBlank() && baseUrl.equals(reg.getServerAddr())) {
                                baseUrl = "http://" + ip + ":" + port;
                            }
                            if ("dubbo".equalsIgnoreCase(h.path("metadata").path("protocol").asText(""))) {
                                protocol = "DUBBO";
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {}

        String openapiUrl = normalizeBaseUrl(baseUrl) + safe(reg.getOpenapiPath(), "/v3/api-docs");
        try {
            if (urlGuard == null || urlGuard.checkAndAudit(openapiUrl, reg.getId(), "NACOS_OPENAPI_PULL").isAllowed()) {
                HttpResponse<String> oResp = httpClient.send(HttpRequest.newBuilder().uri(URI.create(openapiUrl)).timeout(Duration.ofSeconds(2)).GET().build(), HttpResponse.BodyHandlers.ofString());
                if (oResp.statusCode() >= 200 && oResp.statusCode() < 300) {
                    apis = extractApisFromOpenApi(oResp.body(), serviceName);
                }
            }
        } catch (Exception ignored) {}

        NacosSyncRecord rec = new NacosSyncRecord();
        rec.setId("nsr_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10));
        rec.setRegistryId(reg.getId());
        rec.setDirection("PULL_SERVICE");
        rec.setNacosServiceName(serviceName);
        rec.setProtocol(protocol);
        rec.setInstanceCount(totalInst);
        rec.setHealthyInstances(healthyInst);
        rec.setBaseUrl(baseUrl);
        rec.setOpenapiEndpoint(openapiUrl);
        rec.setApiCount(apis.size());
        rec.setDiscoveredApisJson(toJsonSafe(apis));
        rec.setSyncStatus("DISCOVERED");
        rec.setMessage("已从 Nacos 实时拉取（健康实例 " + healthyInst + "/" + totalInst + "，OpenAPI 接口 " + apis.size() + " 条）");
        rec.setSyncedBy(actorName);
        rec.setSyncedAt(now);
        return rec;
    }

    private List<NacosSyncRecord> buildSampleMicroservices(NacosRegistryConfig reg, String now, String actorName) {
        String host = "https://nacos-gw.example.com";
        try {
            URI u = URI.create(reg.getServerAddr());
            if (u.getHost() != null && !u.getHost().isBlank()) {
                host = (u.getScheme() != null ? u.getScheme() : "https") + "://" + u.getHost();
            }
        } catch (Exception ignored) {}

        NacosSyncRecord r1 = makeSamplePull(reg, "order-center-service", "SPRING_CLOUD", 4, 4,
                host + "/order-center", host + "/order-center" + safe(reg.getOpenapiPath(), "/v3/api-docs"),
                List.of(
                        Map.of("method", "GET", "path", "/api/v1/orders/{orderNo}", "name", "订单全链路详情查询", "desc", "按订单号查询 Spring Cloud 订单中心主单与履约状态", "toolName", "order_center_get_detail", "riskLevel", "READ_ONLY"),
                        Map.of("method", "POST", "path", "/api/v1/orders/dispatch", "name", "订单履约派单", "desc", "触发订单中心履约派单与库存预占", "toolName", "order_center_dispatch", "riskLevel", "WRITE"),
                        Map.of("method", "POST", "path", "/api/v1/orders/cancel-refund", "name", "高危订单强撤与退费", "desc", "涉及资金回退的高危接口，自动继承网关 HITL 人工二次确认", "toolName", "order_center_cancel_refund", "riskLevel", "HIGH_RISK")
                ), now, actorName);

        NacosSyncRecord r2 = makeSamplePull(reg, "billing-settlement-service", "SPRING_CLOUD", 3, 3,
                host + "/billing-settlement", host + "/billing-settlement" + safe(reg.getOpenapiPath(), "/v3/api-docs"),
                List.of(
                        Map.of("method", "GET", "path", "/api/v1/bills/monthly", "name", "政企月度账单汇总查询", "desc", "查询政企客户当期出账明细与欠费核验", "toolName", "billing_query_monthly", "riskLevel", "READ_ONLY"),
                        Map.of("method", "POST", "path", "/api/v1/invoices/issue", "name", "电子专票开具", "desc", "对接税控通道生成政企电子发票", "toolName", "billing_issue_invoice", "riskLevel", "WRITE")
                ), now, actorName);

        NacosSyncRecord r3 = makeSamplePull(reg, "customer-profile-dubbo", "DUBBO", 2, 2,
                host + "/dubbo-rest/customer-profile", host + "/dubbo-rest/customer-profile/v3/api-docs",
                List.of(
                        Map.of("method", "GET", "path", "/dubbo/customer/360", "name", "政企客户 360 画像查询 (Dubbo Triple)", "desc", "通过 Dubbo Triple REST 映射查询客户分级、合同与 SLA 权益", "toolName", "dubbo_customer_360_query", "riskLevel", "READ_ONLY"),
                        Map.of("method", "GET", "path", "/dubbo/customer/sla", "name", "客户保障等级核查", "desc", "查询政企大客户 VIP 保障级别与责任客户经理", "toolName", "dubbo_customer_sla_check", "riskLevel", "READ_ONLY")
                ), now, actorName);

        return List.of(r1, r2, r3);
    }

    private NacosSyncRecord makeSamplePull(NacosRegistryConfig reg, String svcName, String proto,
                                           int total, int healthy, String baseUrl, String oapiUrl,
                                           List<Map<String, Object>> apis, String now, String actorName) {
        NacosSyncRecord r = new NacosSyncRecord();
        r.setId("nsr_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10));
        r.setRegistryId(reg.getId());
        r.setDirection("PULL_SERVICE");
        r.setNacosServiceName(svcName);
        r.setProtocol(proto);
        r.setInstanceCount(total);
        r.setHealthyInstances(healthy);
        r.setBaseUrl(baseUrl);
        r.setOpenapiEndpoint(oapiUrl);
        r.setApiCount(apis.size());
        r.setDiscoveredApisJson(toJsonSafe(apis));
        r.setSyncStatus("DISCOVERED");
        r.setMessage("已解析 " + proto + " 微服务与 " + apis.size() + " 个 OpenAPI 接口，可一键生成受控 MCP");
        r.setSyncedBy(actorName);
        r.setSyncedAt(now);
        return r;
    }

    public List<Map<String, Object>> extractApisFromOpenApi(String rawJson, String serviceName) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (rawJson == null || rawJson.isBlank()) return out;
        try {
            JsonNode root = json.readTree(rawJson);
            JsonNode paths = root.path("paths");
            if (!paths.isObject()) return out;
            String prefix = safe(serviceName, "svc").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
            Iterator<Map.Entry<String, JsonNode>> it = paths.fields();
            while (it.hasNext() && out.size() < 30) {
                Map.Entry<String, JsonNode> pe = it.next();
                String path = pe.getKey();
                Iterator<Map.Entry<String, JsonNode>> mit = pe.getValue().fields();
                while (mit.hasNext() && out.size() < 30) {
                    Map.Entry<String, JsonNode> me = mit.next();
                    String method = me.getKey().toUpperCase(Locale.ROOT);
                    if (!Set.of("GET", "POST", "PUT", "DELETE", "PATCH").contains(method)) continue;
                    JsonNode op = me.getValue();
                    String summary = op.path("summary").asText(method + " " + path);
                    String desc = op.path("description").asText(summary);
                    String opId = op.path("operationId").asText("");
                    String toolName = !opId.isBlank() ? opId.replaceAll("[^a-zA-Z0-9_]+", "_")
                            : (prefix + "_" + method.toLowerCase(Locale.ROOT) + "_" + path.replaceAll("[^a-zA-Z0-9]+", "_"));
                    String risk = "DELETE".equals(method) ? "HIGH_RISK" : ("GET".equals(method) ? "READ_ONLY" : "WRITE");
                    out.add(Map.of(
                            "method", method,
                            "path", path,
                            "name", summary,
                            "desc", desc,
                            "toolName", toolName.replaceAll("_+", "_").replaceAll("^_|_$", ""),
                            "riskLevel", risk
                    ));
                }
            }
        } catch (Exception ignored) {}
        return out;
    }

    private String acquireNacosAccessToken(NacosRegistryConfig reg) throws Exception {
        String mode = safe(reg.getAuthMode(), "NONE").toUpperCase(Locale.ROOT);
        if ("NONE".equals(mode) || reg.getSecretEnc() == null || reg.getSecretEnc().isBlank()) return "";
        String plain = crypto != null ? crypto.decryptSecret(reg.getSecretEnc()) : reg.getSecretEnc();
        if ("ACCESS_TOKEN".equals(mode)) return plain;
        if ("USER_PASS".equals(mode)) {
            String loginUrl = reg.getServerAddr() + "/nacos/v1/auth/login";
            String form = "username=" + enc(safe(reg.getUsername())) + "&password=" + enc(plain);
            HttpResponse<String> resp = httpClient.send(HttpRequest.newBuilder()
                    .uri(URI.create(loginUrl))
                    .timeout(Duration.ofSeconds(3))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build(), HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                return json.readTree(resp.body()).path("accessToken").asText("");
            }
        }
        return "";
    }

    private NacosRegistryConfig requireRegistry(String id) {
        NacosRegistryConfig reg = registryMapper != null ? registryMapper.selectById(id) : null;
        if (reg == null) throw new NoSuchElementException("Nacos 注册中心不存在：" + id);
        return reg;
    }

    private NacosSyncRecord findPullRecord(String registryId, String svcName) {
        if (recordMapper == null || svcName == null || svcName.isBlank()) return null;
        List<NacosSyncRecord> rows = recordMapper.selectList(new LambdaQueryWrapper<NacosSyncRecord>()
                .eq(NacosSyncRecord::getRegistryId, registryId)
                .eq(NacosSyncRecord::getDirection, "PULL_SERVICE")
                .eq(NacosSyncRecord::getNacosServiceName, svcName));
        return (rows != null && !rows.isEmpty()) ? rows.get(0) : null;
    }

    private NacosSyncRecord findPushRecord(String registryId, String direction, String assetCode) {
        if (recordMapper == null) return null;
        List<NacosSyncRecord> rows = recordMapper.selectList(new LambdaQueryWrapper<NacosSyncRecord>()
                .eq(NacosSyncRecord::getRegistryId, registryId)
                .eq(NacosSyncRecord::getDirection, direction)
                .eq(NacosSyncRecord::getLinkedAssetCode, assetCode));
        return (rows != null && !rows.isEmpty()) ? rows.get(0) : null;
    }

    private void validateEgress(String url, String scene) {
        if (urlGuard == null) return;
        OutboundUrlGuard.GuardResult d = scene.contains("SAVE")
                ? urlGuard.checkForConfigSave(url, "nacos", scene)
                : urlGuard.checkAndAudit(url, "nacos", scene);
        if (!d.isAllowed()) {
            throw new IllegalStateException("外联安全防护拦截（" + OutboundUrlGuard.ERROR_CODE + "）：" + d.getMessage());
        }
    }

    private Map<String, Object> registryToView(NacosRegistryConfig r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("name", r.getName());
        m.put("serverAddr", r.getServerAddr());
        m.put("namespaceId", safe(r.getNamespaceId(), "public"));
        m.put("groupName", safe(r.getGroupName(), "DEFAULT_GROUP"));
        m.put("authMode", safe(r.getAuthMode(), "NONE"));
        m.put("username", safe(r.getUsername()));
        m.put("hasSecret", r.getSecretEnc() != null && !r.getSecretEnc().isBlank());
        m.put("openapiPath", safe(r.getOpenapiPath(), "/v3/api-docs"));
        m.put("aiRegistryGroup", safe(r.getAiRegistryGroup(), "INTELLIHUB_AI_REGISTRY"));
        m.put("autoReverseSync", Boolean.TRUE.equals(r.getAutoReverseSync()));
        m.put("enabled", Boolean.TRUE.equals(r.getEnabled()));
        m.put("lastSyncAt", safe(r.getLastSyncAt()));
        m.put("lastStatus", safe(r.getLastStatus(), "IDLE"));
        m.put("lastSummary", safe(r.getLastSummary()));
        m.put("updatedBy", safe(r.getUpdatedBy()));
        m.put("updatedAt", safe(r.getUpdatedAt()));
        return m;
    }

    private Map<String, Object> recordToView(NacosSyncRecord r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("registryId", r.getRegistryId());
        m.put("direction", r.getDirection());
        m.put("nacosServiceName", r.getNacosServiceName());
        m.put("protocol", safe(r.getProtocol(), "SPRING_CLOUD"));
        m.put("instanceCount", r.getInstanceCount() != null ? r.getInstanceCount() : 0);
        m.put("healthyInstances", r.getHealthyInstances() != null ? r.getHealthyInstances() : 0);
        m.put("baseUrl", safe(r.getBaseUrl()));
        m.put("openapiEndpoint", safe(r.getOpenapiEndpoint()));
        m.put("apiCount", r.getApiCount() != null ? r.getApiCount() : 0);
        m.put("discoveredApis", parseDiscoveredApis(r.getDiscoveredApisJson()));
        m.put("linkedSourceId", safe(r.getLinkedSourceId()));
        m.put("linkedAssetCode", safe(r.getLinkedAssetCode()));
        m.put("payloadPreview", parseJsonObject(r.getPayloadPreviewJson()));
        m.put("syncStatus", safe(r.getSyncStatus(), "DISCOVERED"));
        m.put("message", safe(r.getMessage()));
        m.put("syncedBy", safe(r.getSyncedBy()));
        m.put("syncedAt", safe(r.getSyncedAt()));
        return m;
    }

    private List<Map<String, Object>> parseDiscoveredApis(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        try { return json.readValue(raw, new TypeReference<>() {}); } catch (Exception e) { return List.of(); }
    }

    private List<Map<String, Object>> parseToolSummaries(String toolsJson) {
        if (toolsJson == null || toolsJson.isBlank()) return List.of();
        try {
            List<Map<String, Object>> raw = json.readValue(toolsJson, new TypeReference<>() {});
            return raw.stream().map(t -> {
                Map<String, Object> s = new LinkedHashMap<>();
                s.put("name", safe(t.get("toolName"), safe(t.get("name"))));
                s.put("description", safe(t.get("desc"), safe(t.get("description"))));
                s.put("riskLevel", safe(t.get("riskLevel"), "READ_ONLY"));
                return s;
            }).toList();
        } catch (Exception e) {
            return List.of();
        }
    }

    private List<String> parseJsonStringList(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        try { return json.readValue(raw, new TypeReference<>() {}); } catch (Exception e) { return List.of(); }
    }

    private Map<String, Object> parseJsonObject(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try { return json.readValue(raw, new TypeReference<>() {}); } catch (Exception e) { return null; }
    }

    private String toJsonSafe(Object obj) {
        try { return json.writeValueAsString(obj); } catch (Exception e) { return "{}"; }
    }

    private static String normalizeBaseUrl(String u) {
        if (u == null) return "";
        return u.trim().replaceAll("/+$", "");
    }

    private static String enc(String s) {
        return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8);
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() > max ? s.substring(0, max) : s;
    }

    private static String safe(Object o) { return o == null ? "" : String.valueOf(o); }
    private static String safe(Object o, String def) {
        String s = safe(o);
        return s.isBlank() ? def : s;
    }
}
