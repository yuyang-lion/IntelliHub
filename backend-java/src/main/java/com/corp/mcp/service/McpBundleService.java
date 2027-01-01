package com.corp.mcp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.corp.mcp.entity.*;
import com.corp.mcp.mapper.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Enterprise Virtual Aggregated MCP (vMCP / Role Bundle) + Dynamic Tool Discovery Engine.
 * Supports:
 * - Heterogeneous tool aggregation across NATIVE MCP, API_WRAPPER, and CLI_WRAPPER
 * - Tool-level allowlisting & conflict-safe domain prefixing
 * - DIRECT vs DYNAMIC_SEARCH (Tool Search) exposure with live capability summary
 * - Preview as User (RBAC + resigned check + visual policy topology + read-only simulation)
 * - Conditional BPMN 2.0 release approval (write/high-risk -> WF_GLOBAL_BUNDLE_PUBLISH)
 * - Unified Streamable HTTP JSON-RPC 2.0 dispatch for /mcp/bundle/{bundleCode}
 */
@Service
public class McpBundleService {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    public static final String META_SEARCH_TOOL = "intellihub_search_tools";
    public static final String META_CALL_TOOL = "intellihub_call_tool";

    private final McpBundleMapper bundleMapper;
    private final McpBundleToolMapper bundleToolMapper;
    private final McpServiceMapper mcpMapper;
    private final SkillAssetMapper skillMapper;
    private final McpOrderMapper orderMapper;
    private final McpAuditLogMapper auditMapper;
    private final IamMemoryStore iam;
    private final BpmnWorkflowEngine workflowEngine;
    private final SysAuditLogService sysAudit;
    private final ObjectMapper json = new ObjectMapper();

    @Autowired(required = false)
    private ApiProxyService apiProxyService;

    @Autowired(required = false)
    private CliPlatformService cliPlatformService;

    @Autowired(required = false)
    private CliCommandPolicyMapper cliPolicyMapper;

    @Autowired(required = false)
    private RuntimeGuardService runtimeGuardService;

    @Autowired(required = false)
    private TraceService traceService;

    public McpBundleService(McpBundleMapper bundleMapper,
                            McpBundleToolMapper bundleToolMapper,
                            McpServiceMapper mcpMapper,
                            SkillAssetMapper skillMapper,
                            McpOrderMapper orderMapper,
                            McpAuditLogMapper auditMapper,
                            IamMemoryStore iam,
                            BpmnWorkflowEngine workflowEngine,
                            SysAuditLogService sysAudit) {
        this.bundleMapper = bundleMapper;
        this.bundleToolMapper = bundleToolMapper;
        this.mcpMapper = mcpMapper;
        this.skillMapper = skillMapper;
        this.orderMapper = orderMapper;
        this.auditMapper = auditMapper;
        this.iam = iam;
        this.workflowEngine = workflowEngine;
        this.sysAudit = sysAudit;
    }

    // ==================== CONSOLE LIST & KPI ====================

    public Map<String, Object> listConsoleBundles(String keyword, String status, String exposureMode) {
        List<McpBundle> all = bundleMapper.selectList(
                new LambdaQueryWrapper<McpBundle>().orderByDesc(McpBundle::getUpdatedAt));
        List<McpBundleTool> allTools = bundleToolMapper.selectList(
                new LambdaQueryWrapper<McpBundleTool>().eq(McpBundleTool::getEnabled, true));
        Map<String, List<McpBundleTool>> toolsByBundle = allTools.stream()
                .collect(Collectors.groupingBy(McpBundleTool::getBundleCode));

        List<McpService> listedMcps = mcpMapper.selectList(new LambdaQueryWrapper<McpService>()
                .eq(McpService::getStatus, "PUBLISHED")
                .eq(McpService::getMarketStatus, "LISTED"));
        Map<String, Integer> totalToolsByMcp = new HashMap<>();
        for (McpService m : listedMcps) {
            totalToolsByMcp.put(m.getMcpCode(), parseMcpTools(m.getToolsJson()).size());
        }

        List<Map<String, Object>> activeUsers = iam.listUsers().stream()
                .filter(u -> "ACTIVE".equalsIgnoreCase(String.valueOf(u.getOrDefault("status", "ACTIVE"))))
                .toList();

        int publishedCount = 0;
        int pendingCount = 0;
        int draftCount = 0;
        int dynamicCount = 0;
        int totalSelectedTools = 0;
        int totalUnderlyingTools = 0;
        Set<String> coveredUsers = new HashSet<>();

        List<Map<String, Object>> items = new ArrayList<>();
        for (McpBundle b : all) {
            if ("PUBLISHED".equals(b.getStatus())) publishedCount++;
            else if ("PENDING_APPROVAL".equals(b.getStatus())) pendingCount++;
            else if ("DRAFT".equals(b.getStatus())) draftCount++;
            if ("DYNAMIC_SEARCH".equals(b.getExposureMode())) dynamicCount++;

            List<McpBundleTool> bt = toolsByBundle.getOrDefault(b.getBundleCode(), List.of());
            Set<String> srcCodes = bt.stream().map(McpBundleTool::getSourceMcpCode).collect(Collectors.toCollection(LinkedHashSet::new));
            int underlying = 0;
            for (String sc : srcCodes) underlying += Math.max(1, totalToolsByMcp.getOrDefault(sc, 3));
            totalSelectedTools += bt.size();
            totalUnderlyingTools += underlying;

            List<String> targetRoles = parseStrList(b.getTargetRoleCodesJson());
            List<String> targetOrgs = parseStrList(b.getTargetOrgIdsJson());
            int eligibleCount = 0;
            for (Map<String, Object> u : activeUsers) {
                if (isUserEligibleForBundle(u, targetRoles, targetOrgs)) {
                    eligibleCount++;
                    if ("PUBLISHED".equals(b.getStatus())) {
                        coveredUsers.add(String.valueOf(u.get("userId")));
                    }
                }
            }

            // Apply filters
            if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status) && !status.equalsIgnoreCase(b.getStatus())) {
                continue;
            }
            if (exposureMode != null && !exposureMode.isBlank() && !"ALL".equalsIgnoreCase(exposureMode) && !exposureMode.equalsIgnoreCase(b.getExposureMode())) {
                continue;
            }
            if (keyword != null && !keyword.isBlank()) {
                String kw = keyword.trim().toLowerCase(Locale.ROOT);
                String hay = (safe(b.getName()) + " " + safe(b.getBundleCode()) + " " + safe(b.getDescription()) + " " + String.join(" ", targetRoles)).toLowerCase(Locale.ROOT);
                if (!hay.contains(kw)) continue;
            }

            items.add(toBundleSummary(b, bt, underlying, eligibleCount));
        }

        int compressionPct = totalUnderlyingTools > 0
                ? Math.max(0, Math.min(99, (int) Math.round((1.0 - (double) totalSelectedTools / totalUnderlyingTools) * 100)))
                : 0;

        Map<String, Object> kpi = new LinkedHashMap<>();
        kpi.put("totalCount", all.size());
        kpi.put("publishedCount", publishedCount);
        kpi.put("pendingCount", pendingCount);
        kpi.put("draftCount", draftCount);
        kpi.put("dynamicSearchCount", dynamicCount);
        kpi.put("selectedToolCount", totalSelectedTools);
        kpi.put("underlyingToolCount", totalUnderlyingTools);
        kpi.put("compressionPct", compressionPct);
        kpi.put("coveredUserCount", coveredUsers.size());

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("kpi", kpi);
        res.put("items", items);
        return res;
    }

    public Map<String, Object> getBundleDetail(String bundleCode) {
        McpBundle b = bundleMapper.selectById(bundleCode);
        if (b == null) return null;
        List<McpBundleTool> bt = bundleToolMapper.selectList(
                new LambdaQueryWrapper<McpBundleTool>().eq(McpBundleTool::getBundleCode, bundleCode));
        Map<String, Object> out = toBundleSummary(b, bt, computeUnderlyingToolCount(bt), countEligibleActiveUsers(b));
        out.put("tools", bt);
        return out;
    }

    public Map<String, Object> listAvailableSources() {
        List<McpService> services = mcpMapper.selectList(new LambdaQueryWrapper<McpService>()
                .eq(McpService::getStatus, "PUBLISHED")
                .eq(McpService::getMarketStatus, "LISTED")
                .orderByAsc(McpService::getMcpCode));
        List<Map<String, Object>> sourceGroups = new ArrayList<>();
        for (McpService m : services) {
            List<Map<String, Object>> tools = parseMcpTools(m.getToolsJson());
            // For CLI_WRAPPER, also check FORBIDDEN commands to surface locked redline items
            Set<String> forbiddenNames = new HashSet<>();
            if ("CLI_WRAPPER".equalsIgnoreCase(m.getSourceType()) && cliPolicyMapper != null) {
                Map<String, Object> wcfg = parseMap(m.getWrapperConfigJson());
                String cliCode = safe(wcfg.get("cliCode"));
                if (!cliCode.isBlank()) {
                    List<CliCommandPolicy> policies = cliPolicyMapper.selectList(
                            new LambdaQueryWrapper<CliCommandPolicy>().eq(CliCommandPolicy::getCliCode, cliCode));
                    for (CliCommandPolicy p : policies) {
                        if ("FORBIDDEN".equalsIgnoreCase(p.getRiskLevel())) {
                            String fname = (safe(wcfg.get("commandName")) + "_" + safe(p.getSubcommand())).replaceAll("[^a-zA-Z0-9_\\-]", "_");
                            forbiddenNames.add(fname);
                            boolean exists = tools.stream().anyMatch(t -> fname.equals(t.get("name")));
                            if (!exists) {
                                Map<String, Object> locked = new LinkedHashMap<>();
                                locked.put("name", fname);
                                locked.put("description", safe(p.getDescription()) + "（CLI 护栏红线禁止入包）");
                                locked.put("riskLevel", "FORBIDDEN");
                                locked.put("locked", true);
                                locked.put("inputSchema", Map.of("type", "object", "properties", Map.of()));
                                tools.add(locked);
                            }
                        }
                    }
                }
            }
            String srcType = safe(m.getSourceType()).isBlank() ? "NATIVE" : m.getSourceType();
            Map<String, Object> grp = new LinkedHashMap<>();
            grp.put("mcpCode", m.getMcpCode());
            grp.put("nameCn", m.getNameCn());
            grp.put("nameEn", m.getNameEn());
            grp.put("sourceType", srcType);
            grp.put("domainPrefix", deriveDomainPrefix(m));
            grp.put("tools", tools);
            sourceGroups.add(grp);
        }

        List<SkillAsset> skills = skillMapper != null
                ? skillMapper.selectList(new LambdaQueryWrapper<SkillAsset>()
                        .eq(SkillAsset::getStatus, "PUBLISHED")
                        .eq(SkillAsset::getMarketStatus, "LISTED"))
                : List.of();
        List<Map<String, Object>> skillItems = skills.stream().map(s -> {
            Map<String, Object> sm = new LinkedHashMap<>();
            sm.put("skillCode", s.getSkillCode());
            sm.put("slug", s.getSlug());
            sm.put("nameCn", s.getNameCn());
            sm.put("version", s.getVersion());
            return sm;
        }).toList();

        List<Map<String, Object>> roles = iam.listRoles();
        List<Map<String, Object>> orgs = iam.listOrgUnits();
        List<Map<String, Object>> users = iam.listUsers().stream().map(u -> {
            Map<String, Object> um = new LinkedHashMap<>();
            um.put("userId", u.get("userId"));
            um.put("name", u.get("name"));
            um.put("orgId", u.get("orgId"));
            um.put("orgName", u.get("orgName"));
            um.put("roles", u.get("roles"));
            um.put("status", u.get("status"));
            return um;
        }).toList();

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("sources", sourceGroups);
        res.put("skills", skillItems);
        res.put("roles", roles);
        res.put("orgs", orgs);
        res.put("users", users);
        return res;
    }

    // ==================== CRUD & PUBLISH ====================

    @SuppressWarnings("unchecked")
    public Map<String, Object> saveBundle(Map<String, Object> body, boolean isUpdate, String existingCode,
                                          String actorId, String actorName) {
        String name = safe(body.get("name")).trim();
        if (name.isBlank()) throw new IllegalArgumentException("岗位能力包名称不能为空");

        String rawCode = isUpdate ? existingCode : safe(body.get("bundleCode")).trim();
        if (rawCode.isBlank()) {
            rawCode = "vmcp-" + UUID.randomUUID().toString().substring(0, 8);
        }
        String bundleCode = rawCode.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\-_]", "-");
        if (bundleCode.length() < 3) throw new IllegalArgumentException("能力包编码长度不能少于 3 位");

        McpBundle existing = bundleMapper.selectById(bundleCode);
        if (!isUpdate && existing != null) {
            throw new IllegalArgumentException("能力包编码已存在：" + bundleCode);
        }
        if (isUpdate && existing == null) {
            throw new IllegalArgumentException("能力包不存在：" + bundleCode);
        }

        String now = LocalDateTime.now().format(FMT);
        String exposureMode = "DYNAMIC_SEARCH".equalsIgnoreCase(safe(body.get("exposureMode")))
                ? "DYNAMIC_SEARCH" : "DIRECT";
        boolean prefixEnabled = body.get("namePrefixEnabled") == null || Boolean.parseBoolean(String.valueOf(body.get("namePrefixEnabled")));

        List<String> roleCodes = toStringList(body.get("targetRoleCodes"));
        List<String> orgIds = toStringList(body.get("targetOrgIds"));
        List<String> skillCodes = toStringList(body.get("linkedSkillCodes"));
        List<Map<String, Object>> reqTools = body.get("tools") instanceof List<?> tl
                ? tl.stream().filter(x -> x instanceof Map<?, ?>).map(x -> (Map<String, Object>) x).toList()
                : List.of();

        // Reject FORBIDDEN tools explicitly
        for (Map<String, Object> t : reqTools) {
            if ("FORBIDDEN".equalsIgnoreCase(safe(t.get("riskLevel")))) {
                throw new IllegalArgumentException("安全红线拦截：禁止将 FORBIDDEN 级别命令纳入岗位能力包：" + safe(t.get("originalToolName")));
            }
        }

        McpBundle b = existing != null ? existing : new McpBundle();
        b.setBundleCode(bundleCode);
        b.setName(name);
        b.setDescription(safe(body.get("description")));
        b.setExposureMode(exposureMode);
        b.setNamePrefixEnabled(prefixEnabled);
        b.setTargetRoleCodesJson(toJson(roleCodes));
        b.setTargetOrgIdsJson(toJson(orgIds));
        b.setLinkedSkillCodesJson(toJson(skillCodes));
        b.setUpdatedBy(actorName);
        b.setUpdatedAt(now);
        if (!isUpdate) {
            b.setStatus("DRAFT");
            b.setVersion(safe(body.get("version")).isBlank() ? "v1.0.0" : safe(body.get("version")));
            b.setOrderNo("");
            b.setCreatedBy(actorName);
            b.setCreatedAt(now);
            b.setPublishedAt("");
            bundleMapper.insert(b);
        } else {
            if (!safe(body.get("version")).isBlank()) b.setVersion(safe(body.get("version")));
            bundleMapper.updateById(b);
        }

        // Replace bundle tools atomically
        bundleToolMapper.delete(new LambdaQueryWrapper<McpBundleTool>().eq(McpBundleTool::getBundleCode, bundleCode));
        Set<String> usedExposed = new HashSet<>();
        int idx = 1;
        for (Map<String, Object> t : reqTools) {
            String srcCode = safe(t.get("sourceMcpCode")).trim();
            String origName = safe(t.get("originalToolName")).trim();
            if (srcCode.isBlank() || origName.isBlank()) continue;
            McpService src = mcpMapper.selectById(srcCode);
            String domainPrefix = safe(t.get("domainPrefix")).trim();
            if (domainPrefix.isBlank()) {
                domainPrefix = src != null ? deriveDomainPrefix(src) : srcCode.toLowerCase(Locale.ROOT);
            }
            String exposed = prefixEnabled && !origName.startsWith(domainPrefix + "__")
                    ? domainPrefix + "__" + origName : origName;
            if (usedExposed.contains(exposed)) {
                exposed = exposed + "_" + idx;
            }
            usedExposed.add(exposed);

            McpBundleTool bt = new McpBundleTool();
            bt.setId("bt_" + bundleCode + "_" + idx + "_" + UUID.randomUUID().toString().substring(0, 6));
            bt.setBundleCode(bundleCode);
            bt.setSourceMcpCode(srcCode);
            bt.setSourceMcpName(src != null ? src.getNameCn() : safe(t.get("sourceMcpName")));
            bt.setSourceType(src != null && !safe(src.getSourceType()).isBlank() ? src.getSourceType() : safe(t.get("sourceType"), "NATIVE"));
            bt.setDomainPrefix(domainPrefix);
            bt.setOriginalToolName(origName);
            bt.setExposedToolName(exposed);
            bt.setToolDescription(safe(t.get("toolDescription")));
            bt.setInputSchemaJson(t.get("inputSchemaJson") != null
                    ? String.valueOf(t.get("inputSchemaJson"))
                    : (t.get("inputSchema") != null ? toJson(t.get("inputSchema")) : "{\"type\":\"object\",\"properties\":{}}"));
            bt.setRiskLevel(safe(t.get("riskLevel"), "READ_ONLY"));
            bt.setEnabled(t.get("enabled") == null || Boolean.parseBoolean(String.valueOf(t.get("enabled"))));
            bundleToolMapper.insert(bt);
            idx++;
        }

        if (sysAudit != null) {
            sysAudit.record("ADMIN", "MCP_BUNDLE", isUpdate ? "BUNDLE_UPDATE" : "BUNDLE_CREATE",
                    "MCP_BUNDLE", bundleCode, name,
                    (isUpdate ? "更新" : "创建") + "岗位能力包「" + name + "」，共精选 " + (idx - 1) + " 个工具，模式：" + exposureMode,
                    existing, b, "LOW", "SUCCESS", "");
        }

        return getBundleDetail(bundleCode);
    }

    public Map<String, Object> publishBundle(String bundleCode, boolean forceWorkflow, String actorId, String actorName, String orgCode) {
        McpBundle b = bundleMapper.selectById(bundleCode);
        if (b == null) throw new IllegalArgumentException("岗位能力包不存在：" + bundleCode);
        List<McpBundleTool> tools = bundleToolMapper.selectList(
                new LambdaQueryWrapper<McpBundleTool>().eq(McpBundleTool::getBundleCode, bundleCode).eq(McpBundleTool::getEnabled, true));
        if (tools.isEmpty()) throw new IllegalArgumentException("请至少勾选 1 个精选工具后再发布");

        boolean hasWriteOrHighRisk = tools.stream()
                .anyMatch(t -> "WRITE".equalsIgnoreCase(t.getRiskLevel()) || "HIGH_RISK".equalsIgnoreCase(t.getRiskLevel()));

        String now = LocalDateTime.now().format(FMT);
        if (hasWriteOrHighRisk || forceWorkflow) {
            // Submit BPMN 2.0 workflow WF_GLOBAL_BUNDLE_PUBLISH
            McpOrder order = new McpOrder();
            order.setOrderNo("BDL" + System.currentTimeMillis() % 100000000);
            order.setOrderType("BUNDLE_PUBLISH");
            order.setTitle("岗位能力包发布审批 · " + b.getName());
            order.setMcpCode(bundleCode);
            order.setApplicantId(actorId);
            order.setApplicantName(actorName);
            order.setOrgCode(orgCode != null && !orgCode.isBlank() ? orgCode : "00601");
            order.setCreatedAt(now);
            order.setStatus("PENDING");
            order.setReason("岗位能力包发布审批（模式：" + b.getExposureMode() + "，工具数：" + tools.size() + "）");
            order.setComment("");
            orderMapper.insert(order);

            b.setStatus("PENDING_APPROVAL");
            b.setOrderNo(order.getOrderNo());
            b.setUpdatedBy(actorName);
            b.setUpdatedAt(now);
            bundleMapper.updateById(b);

            if (workflowEngine != null) {
                workflowEngine.startBundleWorkflowForOrder(b, order, actorId, actorName);
            }
            if (sysAudit != null) {
                sysAudit.record("ADMIN", "MCP_BUNDLE", "BUNDLE_SUBMIT_APPROVAL",
                        "MCP_BUNDLE", bundleCode, b.getName(),
                        "提交岗位能力包 BPMN 2.0 发布审批：" + order.getOrderNo(),
                        null, Map.of("orderNo", order.getOrderNo(), "hasWriteOrHighRisk", hasWriteOrHighRisk),
                        "HIGH", "SUCCESS", "");
            }
            return Map.of(
                    "mode", "BPMN_APPROVAL",
                    "orderNo", order.getOrderNo(),
                    "status", "PENDING_APPROVAL",
                    "message", "能力包含写操作或高危工具，已提交 BPMN 2.0 审批单（" + order.getOrderNo() + "），审批通过后全员客户端自动热更新生效",
                    "bundle", getBundleDetail(bundleCode)
            );
        }

        // Pure READ_ONLY fast-track publish
        b.setStatus("PUBLISHED");
        b.setPublishedAt(now);
        b.setUpdatedBy(actorName);
        b.setUpdatedAt(now);
        bundleMapper.updateById(b);
        if (sysAudit != null) {
            sysAudit.record("ADMIN", "MCP_BUNDLE", "BUNDLE_PUBLISH_DIRECT",
                    "MCP_BUNDLE", bundleCode, b.getName(),
                    "纯只读岗位能力包「" + b.getName() + "」直发上线，全员客户端热更新生效",
                    null, b, "LOW", "SUCCESS", "");
        }
        return Map.of(
                "mode", "DIRECT_PUBLISH",
                "status", "PUBLISHED",
                "message", "纯只读岗位能力包已发布上线，适用岗位员工无需修改配置即可自动热更新使用",
                "bundle", getBundleDetail(bundleCode)
        );
    }

    public Map<String, Object> offlineBundle(String bundleCode, String actorId, String actorName) {
        McpBundle b = bundleMapper.selectById(bundleCode);
        if (b == null) throw new IllegalArgumentException("岗位能力包不存在：" + bundleCode);
        b.setStatus("OFFLINE");
        b.setUpdatedBy(actorName);
        b.setUpdatedAt(LocalDateTime.now().format(FMT));
        bundleMapper.updateById(b);
        if (sysAudit != null) {
            sysAudit.record("ADMIN", "MCP_BUNDLE", "BUNDLE_OFFLINE",
                    "MCP_BUNDLE", bundleCode, b.getName(),
                    "下架岗位能力包「" + b.getName() + "」",
                    null, b, "MEDIUM", "SUCCESS", "");
        }
        return getBundleDetail(bundleCode);
    }

    public void deleteBundle(String bundleCode, String actorId, String actorName) {
        McpBundle b = bundleMapper.selectById(bundleCode);
        if (b == null) throw new IllegalArgumentException("岗位能力包不存在：" + bundleCode);
        if ("PUBLISHED".equals(b.getStatus())) {
            throw new IllegalArgumentException("已发布运行中的能力包不可直接删除，请先下架");
        }
        bundleToolMapper.delete(new LambdaQueryWrapper<McpBundleTool>().eq(McpBundleTool::getBundleCode, bundleCode));
        bundleMapper.deleteById(bundleCode);
        if (sysAudit != null) {
            sysAudit.record("ADMIN", "MCP_BUNDLE", "BUNDLE_DELETE",
                    "MCP_BUNDLE", bundleCode, b.getName(),
                    "删除岗位能力包「" + b.getName() + "」",
                    b, null, "HIGH", "SUCCESS", "");
        }
    }

    // ==================== PREVIEW AS USER (MINTIVE BENCHMARK) ====================

    public Map<String, Object> previewAsUser(String bundleCode, String targetUserId, String sampleQuery) {
        McpBundle b = bundleMapper.selectById(bundleCode);
        if (b == null) throw new IllegalArgumentException("岗位能力包不存在：" + bundleCode);

        Map<String, Object> user = iam.listUsers().stream()
                .filter(u -> targetUserId != null && targetUserId.equals(u.get("userId")))
                .findFirst()
                .orElseGet(() -> iam.listUsers().isEmpty() ? Map.of("userId", "u_unknown", "name", "未知员工", "status", "ACTIVE", "roles", List.of()) : iam.listUsers().get(0));

        String userStatus = String.valueOf(user.getOrDefault("status", "ACTIVE"));
        boolean isResignedOrLocked = "RESIGNED".equalsIgnoreCase(userStatus) || "LOCKED".equalsIgnoreCase(userStatus) || "CLOSED".equalsIgnoreCase(userStatus);
        List<String> targetRoles = parseStrList(b.getTargetRoleCodesJson());
        List<String> targetOrgs = parseStrList(b.getTargetOrgIdsJson());
        boolean eligible = !isResignedOrLocked && isUserEligibleForBundle(user, targetRoles, targetOrgs);

        List<McpBundleTool> enabledTools = bundleToolMapper.selectList(
                new LambdaQueryWrapper<McpBundleTool>().eq(McpBundleTool::getBundleCode, bundleCode).eq(McpBundleTool::getEnabled, true));

        List<Map<String, Object>> clientExposedTools = eligible
                ? buildGatewayToolsList(b, enabledTools)
                : List.of();

        // Compute cropped / hidden tools from the underlying sources
        List<Map<String, Object>> blockedOrHidden = new ArrayList<>();
        Set<String> selectedKeySet = enabledTools.stream()
                .map(t -> t.getSourceMcpCode() + "::" + t.getOriginalToolName())
                .collect(Collectors.toSet());
        Set<String> srcCodes = enabledTools.stream().map(McpBundleTool::getSourceMcpCode).collect(Collectors.toCollection(LinkedHashSet::new));
        for (String sc : srcCodes) {
            McpService m = mcpMapper.selectById(sc);
            if (m == null) continue;
            for (Map<String, Object> raw : parseMcpTools(m.getToolsJson())) {
                String tname = safe(raw.get("name"));
                if (!selectedKeySet.contains(sc + "::" + tname)) {
                    Map<String, Object> hid = new LinkedHashMap<>();
                    hid.put("toolName", deriveDomainPrefix(m) + "__" + tname);
                    hid.put("sourceMcpName", m.getNameCn());
                    hid.put("riskLevel", safe(raw.get("riskLevel"), "READ_ONLY"));
                    hid.put("reason", "HIGH_RISK".equalsIgnoreCase(safe(raw.get("riskLevel")))
                            ? "已裁剪 · 高危工具未纳入当前岗位能力包"
                            : "已裁剪 · 冗余工具已屏蔽以防客户端超载");
                    blockedOrHidden.add(hid);
                }
            }
        }

        // Visual Policy Topology Payload (Client -> vMCP Gateway -> Heterogeneous Backends)
        List<Map<String, Object>> backends = new ArrayList<>();
        Map<String, List<McpBundleTool>> bySrc = enabledTools.stream().collect(Collectors.groupingBy(McpBundleTool::getSourceMcpCode));
        for (Map.Entry<String, List<McpBundleTool>> e : bySrc.entrySet()) {
            McpBundleTool first = e.getValue().get(0);
            McpService m = mcpMapper.selectById(e.getKey());
            int totalInSrc = m != null ? parseMcpTools(m.getToolsJson()).size() : e.getValue().size();
            Map<String, Object> bk = new LinkedHashMap<>();
            bk.put("mcpCode", e.getKey());
            bk.put("name", first.getSourceMcpName());
            bk.put("sourceType", first.getSourceType());
            bk.put("selectedCount", e.getValue().size());
            bk.put("totalCount", Math.max(totalInSrc, e.getValue().size()));
            backends.add(bk);
        }

        // Simulated read-only search trace
        String q = (sampleQuery != null && !sampleQuery.isBlank()) ? sampleQuery.trim() : "查询";
        List<Map<String, Object>> searchHits = eligible ? searchBundleTools(enabledTools, q, 5) : List.of();
        List<String> simTrace = new ArrayList<>();
        if (!eligible) {
            simTrace.add("1. [Auth]  员工 " + user.get("name") + "（状态：" + userStatus + "）未命中岗位范围或已离职 → DENY (HTTP 403)");
        } else {
            simTrace.add("1. [Auth]  校验员工 " + user.get("name") + " 在职且命中角色范围 → ALLOW");
            if ("DYNAMIC_SEARCH".equals(b.getExposureMode())) {
                String hitName = searchHits.isEmpty() ? "(无匹配，可换关键词)" : safe(searchHits.get(0).get("name"));
                simTrace.add("2. [Search] query=\"" + q + "\" → 命中 " + searchHits.size() + " 项（首选：" + hitName + " · 耗时 3ms）");
            } else {
                simTrace.add("2. [Direct] tools/list 直接返回 " + clientExposedTools.size() + " 个已裁剪精选工具");
            }
            String routeTarget = !enabledTools.isEmpty()
                    ? enabledTools.get(0).getSourceMcpCode() + " (" + enabledTools.get(0).getSourceType() + ")"
                    : "无底层工具";
            simTrace.add("3. [Route]  透明路由至 " + routeTarget + " · 全链路审计就绪 · TraceID: tr_vmcp_sim");
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("bundleCode", b.getBundleCode());
        out.put("bundleName", b.getName());
        out.put("exposureMode", b.getExposureMode());
        out.put("user", Map.of(
                "userId", safe(user.get("userId")),
                "name", safe(user.get("name")),
                "orgName", safe(user.get("orgName")),
                "status", userStatus,
                "roles", user.getOrDefault("roles", List.of())
        ));
        out.put("eligible", eligible);
        out.put("denyReason", isResignedOrLocked
                ? "员工账号处于「" + userStatus + "」状态，网关强制拒绝接入"
                : (!eligible ? "员工当前角色/组织不在该岗位能力包适用范围内" : ""));
        out.put("clientToolCount", clientExposedTools.size());
        out.put("underlyingEnabledCount", enabledTools.size());
        out.put("clientExposedTools", clientExposedTools);
        out.put("blockedOrHiddenTools", blockedOrHidden);
        out.put("topology", Map.of(
                "gatewayPath", "/mcp/bundle/" + b.getBundleCode(),
                "guards", List.of(
                        "角色与离职状态实时校验",
                        "工具白名单裁剪 (" + enabledTools.size() + " 精选)",
                        "DYNAMIC_SEARCH".equals(b.getExposureMode()) ? "动态工具发现 (仅占 2 元工具位)" : "标准直接暴露",
                        "4 底线 SSRF 防护 + 高危 HITL + 全链路审计"
                ),
                "backends", backends
        ));
        out.put("simulationTrace", simTrace);
        out.put("searchHits", searchHits);
        return out;
    }

    // ==================== PORTAL EMPLOYEE BUNDLES & DUPLICATE CHECK ====================

    public List<Map<String, Object>> listPortalBundlesForUser(Map<String, Object> user, String baseUrl) {
        List<McpBundle> published = bundleMapper.selectList(
                new LambdaQueryWrapper<McpBundle>().eq(McpBundle::getStatus, "PUBLISHED").orderByDesc(McpBundle::getPublishedAt));
        List<McpBundleTool> allTools = bundleToolMapper.selectList(
                new LambdaQueryWrapper<McpBundleTool>().eq(McpBundleTool::getEnabled, true));
        Map<String, List<McpBundleTool>> byBundle = allTools.stream()
                .collect(Collectors.groupingBy(McpBundleTool::getBundleCode));

        List<Map<String, Object>> result = new ArrayList<>();
        String pat = user != null ? safe(user.get("personalPat")) : "";
        String origin = (baseUrl != null && !baseUrl.isBlank()) ? baseUrl.replaceAll("/+$", "") : "http://127.0.0.1:8080";

        for (McpBundle b : published) {
            List<String> roles = parseStrList(b.getTargetRoleCodesJson());
            List<String> orgs = parseStrList(b.getTargetOrgIdsJson());
            if (!isUserEligibleForBundle(user, roles, orgs)) continue;

            List<McpBundleTool> bt = byBundle.getOrDefault(b.getBundleCode(), List.of());
            Map<String, Object> item = toBundleSummary(b, bt, computeUnderlyingToolCount(bt), 0);
            item.put("tools", bt);

            // Plain-language capability summary grouped by source MCP
            Map<String, List<McpBundleTool>> bySrc = bt.stream().collect(Collectors.groupingBy(McpBundleTool::getSourceMcpCode, LinkedHashMap::new, Collectors.toList()));
            List<Map<String, Object>> capCards = new ArrayList<>();
            for (Map.Entry<String, List<McpBundleTool>> e : bySrc.entrySet()) {
                McpBundleTool first = e.getValue().get(0);
                Map<String, Object> cc = new LinkedHashMap<>();
                cc.put("mcpCode", e.getKey());
                cc.put("name", first.getSourceMcpName());
                cc.put("sourceType", first.getSourceType());
                cc.put("toolCount", e.getValue().size());
                cc.put("sampleDesc", first.getToolDescription());
                capCards.add(cc);
            }
            item.put("capabilityCards", capCards);

            // Linked Skill details
            List<String> skillCodes = parseStrList(b.getLinkedSkillCodesJson());
            List<Map<String, Object>> linkedSkills = new ArrayList<>();
            if (skillMapper != null) {
                for (String sc : skillCodes) {
                    SkillAsset sk = skillMapper.selectById(sc);
                    if (sk != null) {
                        linkedSkills.add(Map.of(
                                "skillCode", sk.getSkillCode(),
                                "slug", safe(sk.getSlug()),
                                "nameCn", safe(sk.getNameCn()),
                                "version", safe(sk.getVersion())
                        ));
                    }
                }
            }
            item.put("linkedSkills", linkedSkills);

            String endpointUrl = origin + "/mcp/bundle/" + b.getBundleCode();
            item.put("endpointUrl", endpointUrl);
            item.put("clientToolCount", "DYNAMIC_SEARCH".equals(b.getExposureMode()) ? 2 : bt.size());
            item.put("configJson", buildClientConfigJson(b.getBundleCode(), endpointUrl, pat.isBlank() ? "<你的个人 PAT (ih_pat_...)>" : pat));
            item.put("configJsonMasked", buildClientConfigJson(b.getBundleCode(), endpointUrl, maskPat(pat)));
            result.add(item);
        }
        return result;
    }

    public List<Map<String, Object>> findBundlesCoveringMcp(String mcpCode, Map<String, Object> user) {
        if (mcpCode == null || mcpCode.isBlank()) return List.of();
        List<McpBundleTool> matches = bundleToolMapper.selectList(
                new LambdaQueryWrapper<McpBundleTool>()
                        .eq(McpBundleTool::getSourceMcpCode, mcpCode)
                        .eq(McpBundleTool::getEnabled, true));
        Set<String> codes = matches.stream().map(McpBundleTool::getBundleCode).collect(Collectors.toCollection(LinkedHashSet::new));
        List<Map<String, Object>> out = new ArrayList<>();
        for (String code : codes) {
            McpBundle b = bundleMapper.selectById(code);
            if (b == null || !"PUBLISHED".equals(b.getStatus())) continue;
            if (!isUserEligibleForBundle(user, parseStrList(b.getTargetRoleCodesJson()), parseStrList(b.getTargetOrgIdsJson()))) continue;
            long toolCount = matches.stream().filter(t -> code.equals(t.getBundleCode())).count();
            out.add(Map.of(
                    "bundleCode", b.getBundleCode(),
                    "name", b.getName(),
                    "exposureMode", b.getExposureMode(),
                    "coveredToolCount", toolCount
            ));
        }
        return out;
    }

    // ==================== STREAMABLE HTTP AGGREGATED GATEWAY (/mcp/bundle/{bundleCode}) ====================

    @SuppressWarnings("unchecked")
    public Map<String, Object> handleGatewayRpc(String bundleCode, Map<String, Object> rpc, Map<String, Object> authUser, String callerLabel) {
        Object id = rpc.get("id");
        String method = String.valueOf(rpc.getOrDefault("method", ""));

        McpBundle bundle = bundleMapper.selectById(bundleCode);
        if (bundle == null || !"PUBLISHED".equals(bundle.getStatus())) {
            return Map.of("httpStatus", 404, "body", Map.of(
                    "jsonrpc", "2.0", "id", id != null ? id : 0,
                    "error", Map.of("code", -32004, "message", "岗位能力包不存在或未发布上架：" + bundleCode)
            ));
        }

        if (authUser != null) {
            String uStatus = String.valueOf(authUser.getOrDefault("status", "ACTIVE"));
            if ("RESIGNED".equalsIgnoreCase(uStatus) || "LOCKED".equalsIgnoreCase(uStatus) || "CLOSED".equalsIgnoreCase(uStatus)) {
                return Map.of("httpStatus", 403, "body", Map.of(
                        "jsonrpc", "2.0", "id", id != null ? id : 0,
                        "error", Map.of("code", -32003, "message", "账号已停用或离职，岗位能力包访问权限已自动回收")
                ));
            }
            if (!isUserEligibleForBundle(authUser, parseStrList(bundle.getTargetRoleCodesJson()), parseStrList(bundle.getTargetOrgIdsJson()))) {
                return Map.of("httpStatus", 403, "body", Map.of(
                        "jsonrpc", "2.0", "id", id != null ? id : 0,
                        "error", Map.of("code", -32003, "message", "当前账号不在岗位能力包「" + bundle.getName() + "」的适用角色或组织范围内")
                ));
            }
        }

        if (method.startsWith("notifications/") || (id == null && !method.isBlank())) {
            return Map.of("httpStatus", 202);
        }

        if ("initialize".equals(method)) {
            Map<String, Object> params = rpc.get("params") instanceof Map<?, ?> pm ? (Map<String, Object>) pm : Map.of();
            String clientProto = params.get("protocolVersion") != null ? String.valueOf(params.get("protocolVersion")).trim() : "";
            String negotiated = (clientProto.startsWith("2024-") || clientProto.startsWith("2025-")) ? clientProto : "2025-03-26";
            Map<String, Object> initRes = new LinkedHashMap<>();
            initRes.put("protocolVersion", negotiated);
            initRes.put("capabilities", Map.of("tools", Map.of("listChanged", true)));
            initRes.put("serverInfo", Map.of(
                    "name", "intellihub-bundle-" + bundle.getBundleCode(),
                    "version", safe(bundle.getVersion(), "v1.0.0")
            ));
            return Map.of("httpStatus", 200, "body", Map.of("jsonrpc", "2.0", "id", id, "result", initRes));
        }

        if ("ping".equals(method)) {
            return Map.of("httpStatus", 200, "body", Map.of("jsonrpc", "2.0", "id", id, "result", Map.of()));
        }
        if ("resources/list".equals(method)) {
            return Map.of("httpStatus", 200, "body", Map.of("jsonrpc", "2.0", "id", id, "result", Map.of("resources", List.of())));
        }
        if ("prompts/list".equals(method)) {
            return Map.of("httpStatus", 200, "body", Map.of("jsonrpc", "2.0", "id", id, "result", Map.of("prompts", List.of())));
        }

        List<McpBundleTool> allEnabledTools = bundleToolMapper.selectList(
                new LambdaQueryWrapper<McpBundleTool>().eq(McpBundleTool::getBundleCode, bundleCode).eq(McpBundleTool::getEnabled, true));
        Set<String> brokenMcpCodes = runtimeGuardService != null ? runtimeGuardService.listCircuitBrokenMcpCodes() : Set.of();
        List<McpBundleTool> enabledTools = brokenMcpCodes.isEmpty()
                ? allEnabledTools
                : allEnabledTools.stream().filter(t -> !brokenMcpCodes.contains(t.getSourceMcpCode())).toList();

        if ("tools/list".equals(method)) {
            List<Map<String, Object>> toolsList = buildGatewayToolsList(bundle, enabledTools);
            return Map.of("httpStatus", 200, "body", Map.of("jsonrpc", "2.0", "id", id, "result", Map.of("tools", toolsList)));
        }

        if ("tools/call".equals(method)) {
            Map<String, Object> params = rpc.get("params") instanceof Map<?, ?> pm ? (Map<String, Object>) pm : Map.of();
            String calledName = safe(params.get("name")).trim();
            Map<String, Object> args = params.get("arguments") instanceof Map<?, ?> am ? (Map<String, Object>) am : Map.of();

            // Dynamic Search Meta-Tool 1: intellihub_search_tools
            if (META_SEARCH_TOOL.equals(calledName)) {
                String query = safe(args.get("query"));
                int limit = 8;
                try {
                    if (args.get("limit") != null) limit = Math.max(1, Math.min(20, Integer.parseInt(String.valueOf(args.get("limit")))));
                } catch (Exception ignored) {}
                List<Map<String, Object>> hits = searchBundleTools(enabledTools, query, limit);
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("bundleCode", bundle.getBundleCode());
                payload.put("bundleName", bundle.getName());
                payload.put("query", query);
                payload.put("matchedCount", hits.size());
                payload.put("tools", hits);
                payload.put("hint", "请使用 intellihub_call_tool(tool_name, arguments) 调用上述匹配到的工具。");
                return Map.of("httpStatus", 200, "body", Map.of("jsonrpc", "2.0", "id", id, "result", Map.of(
                        "isError", false,
                        "content", List.of(Map.of("type", "text", "text", toJson(payload)))
                )));
            }

            // Dynamic Search Meta-Tool 2: intellihub_call_tool
            String targetToolName = calledName;
            Map<String, Object> targetArgs = args;
            if (META_CALL_TOOL.equals(calledName)) {
                targetToolName = safe(args.get("tool_name")).trim();
                targetArgs = args.get("arguments") instanceof Map<?, ?> inner ? (Map<String, Object>) inner : Map.of();
            }

            String finalTarget = targetToolName;
            // Check if the target tool belongs to a circuit-broken source MCP (local per-MCP isolation)
            McpBundleTool isolatedMatch = allEnabledTools.stream()
                    .filter(t -> brokenMcpCodes.contains(t.getSourceMcpCode())
                            && (finalTarget.equals(t.getExposedToolName()) || finalTarget.equals(t.getOriginalToolName())))
                    .findFirst().orElse(null);
            if (isolatedMatch != null) {
                recordBundleAudit(bundle, isolatedMatch, callerLabel, "403 CONTRACT_DRIFT_BLOCKED", 4, targetArgs,
                        "运行时内容防护局部隔离：来源服务触发防 Rug-Pull 契约熔断");
                return Map.of("httpStatus", 200, "body", Map.of("jsonrpc", "2.0", "id", id, "result", Map.of(
                        "isError", true,
                        "content", List.of(Map.of("type", "text", "text",
                                "运行时内容防护局部隔离（CONTRACT_DRIFT_BLOCKED）：底层来源服务「" + isolatedMatch.getSourceMcpName()
                                        + "」检测到契约篡改或投毒风险已熔断，该工具已被自动屏蔽，岗位能力包内其他正常工具不受影响。"))
                )));
            }

            McpBundleTool matchedTool = enabledTools.stream()
                    .filter(t -> finalTarget.equals(t.getExposedToolName()) || finalTarget.equals(t.getOriginalToolName()))
                    .findFirst().orElse(null);
            if (matchedTool == null) {
                return Map.of("httpStatus", 200, "body", Map.of("jsonrpc", "2.0", "id", id, "result", Map.of(
                        "isError", true,
                        "content", List.of(Map.of("type", "text", "text", "安全裁剪拦截：工具「" + finalTarget + "」未包含在当前岗位能力包白名单中，禁止调用。"))
                )));
            }

            return Map.of("httpStatus", 200, "body", Map.of("jsonrpc", "2.0", "id", id,
                    "result", dispatchToUnderlyingTool(bundle, matchedTool, targetArgs, authUser, callerLabel)));
        }

        return Map.of("httpStatus", 200, "body", Map.of("jsonrpc", "2.0", "id", id, "result", Map.of()));
    }

    public List<Map<String, Object>> buildGatewayToolsList(McpBundle bundle, List<McpBundleTool> enabledTools) {
        if ("DYNAMIC_SEARCH".equalsIgnoreCase(bundle.getExposureMode())) {
            // Build live capability summary across all aggregated MCP domains so the LLM knows what lives in this vMCP!
            Map<String, List<McpBundleTool>> bySrc = enabledTools.stream()
                    .collect(Collectors.groupingBy(McpBundleTool::getSourceMcpName, LinkedHashMap::new, Collectors.toList()));
            List<String> domainTags = new ArrayList<>();
            int idx = 1;
            for (Map.Entry<String, List<McpBundleTool>> e : bySrc.entrySet()) {
                String prefix = e.getValue().get(0).getDomainPrefix();
                domainTags.add("【" + idx + ". " + e.getKey() + "(" + prefix + ")·" + e.getValue().size() + "工具】");
                idx++;
            }
            String summaryDesc = "搜索「" + bundle.getName() + "」内的企业授权工具。本岗位能力包已聚合 " + bySrc.size()
                    + " 个系统共 " + enabledTools.size() + " 个工具：" + String.join("", domainTags)
                    + "。需要执行上述领域操作时，请先调用本工具检索详细参数 Schema，再通过 " + META_CALL_TOOL + " 执行。";

            Map<String, Object> searchMeta = new LinkedHashMap<>();
            searchMeta.put("name", META_SEARCH_TOOL);
            searchMeta.put("description", summaryDesc);
            searchMeta.put("inputSchema", Map.of(
                    "type", "object",
                    "properties", Map.of(
                            "query", Map.of("type", "string", "description", "自然语言意图或工具关键词，例如：查订单、K8s日志、合同审查"),
                            "limit", Map.of("type", "integer", "description", "最大返回工具数（默认 8）")
                    ),
                    "required", List.of("query")
            ));

            Map<String, Object> callMeta = new LinkedHashMap<>();
            callMeta.put("name", META_CALL_TOOL);
            callMeta.put("description", "执行通过 " + META_SEARCH_TOOL + " 检索到的企业工具，由智枢零信任网关校验权限与安全护栏后透明路由至底层 MCP / API 代理 / CLI 沙箱。");
            callMeta.put("inputSchema", Map.of(
                    "type", "object",
                    "properties", Map.of(
                            "tool_name", Map.of("type", "string", "description", "从 " + META_SEARCH_TOOL + " 获取的完整工具名（如 order__order-business-query）"),
                            "arguments", Map.of("type", "object", "description", "该工具对应的 JSON 入参对象")
                    ),
                    "required", List.of("tool_name")
            ));
            return List.of(searchMeta, callMeta);
        }

        // DIRECT mode: return all allowlisted & prefixed tools directly
        List<Map<String, Object>> out = new ArrayList<>();
        for (McpBundleTool t : enabledTools) {
            Map<String, Object> schema = parseMap(t.getInputSchemaJson());
            if (!"object".equals(schema.get("type"))) schema.put("type", "object");
            if (!(schema.get("properties") instanceof Map<?, ?>)) schema.put("properties", Map.of());
            Map<String, Object> tool = new LinkedHashMap<>();
            tool.put("name", t.getExposedToolName());
            tool.put("description", "[" + t.getSourceMcpName() + "] " + safe(t.getToolDescription()));
            tool.put("inputSchema", schema);
            out.add(tool);
        }
        return out;
    }

    public List<Map<String, Object>> searchBundleTools(List<McpBundleTool> enabledTools, String query, int limit) {
        String q = safe(query).trim().toLowerCase(Locale.ROOT);
        String[] tokens = q.isBlank() ? new String[0] : q.split("[\\s,，、;；]+");

        List<Map.Entry<McpBundleTool, Integer>> scored = new ArrayList<>();
        for (McpBundleTool t : enabledTools) {
            String hay = (safe(t.getExposedToolName()) + " " + safe(t.getOriginalToolName()) + " "
                    + safe(t.getSourceMcpName()) + " " + safe(t.getDomainPrefix()) + " "
                    + safe(t.getToolDescription())).toLowerCase(Locale.ROOT);
            int score = 0;
            if (tokens.length == 0) {
                score = 1;
            } else {
                if (hay.contains(q)) score += 10;
                for (String tk : tokens) {
                    if (tk.isBlank()) continue;
                    if (hay.contains(tk)) score += 3;
                    else {
                        // CJK character-level overlap fallback for Chinese natural language queries
                        int charHits = 0;
                        for (int i = 0; i < tk.length(); i++) {
                            char c = tk.charAt(i);
                            if (c >= 0x4E00 && c <= 0x9FFF && hay.indexOf(c) >= 0) charHits++;
                        }
                        if (charHits >= 2) score += charHits;
                    }
                }
            }
            if (score > 0) scored.add(Map.entry(t, score));
        }

        scored.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map.Entry<McpBundleTool, Integer> e : scored.stream().limit(limit).toList()) {
            McpBundleTool t = e.getKey();
            Map<String, Object> schema = parseMap(t.getInputSchemaJson());
            if (!"object".equals(schema.get("type"))) schema.put("type", "object");
            if (!(schema.get("properties") instanceof Map<?, ?>)) schema.put("properties", Map.of());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", t.getExposedToolName());
            item.put("sourceMcpName", t.getSourceMcpName());
            item.put("sourceType", t.getSourceType());
            item.put("riskLevel", t.getRiskLevel());
            item.put("description", t.getToolDescription());
            item.put("inputSchema", schema);
            out.add(item);
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> dispatchToUnderlyingTool(McpBundle bundle, McpBundleTool tool, Map<String, Object> args,
                                                         Map<String, Object> authUser, String callerLabel) {
        McpService src = mcpMapper.selectById(tool.getSourceMcpCode());
        if (src == null || !"PUBLISHED".equals(src.getStatus()) || !"LISTED".equals(src.getMarketStatus())) {
            return Map.of("isError", true,
                    "content", List.of(Map.of("type", "text", "text", "底层来源服务已下架或不可用：" + tool.getSourceMcpName())));
        }

        // Enforce HITL on HIGH_RISK unless explicitly approved
        boolean hitlApproved = Boolean.TRUE.equals(args.get("_hitlApproved"));
        if ("HIGH_RISK".equalsIgnoreCase(tool.getRiskLevel()) && !hitlApproved) {
            recordBundleAudit(bundle, tool, callerLabel, "202 HITL_REQUIRED", 8, args, "高危工具触发人工二次确认（HITL）");
            return Map.of("isError", true,
                    "content", List.of(Map.of("type", "text", "text",
                            "高危工具安全拦截（HITL）：工具「" + tool.getExposedToolName() + "」涉及高敏操作，需人工二次确认后方可放行。")));
        }

        // 1. API_WRAPPER transparent HTTP proxy
        if ("API_WRAPPER".equalsIgnoreCase(src.getSourceType()) && apiProxyService != null) {
            Map<String, Object> wcfg = apiProxyService.parseJsonMap(src.getWrapperConfigJson());
            String defaultSrcId = safe(wcfg.get("sourceId"));
            if (wcfg.get("mappings") instanceof List<?> mappings) {
                for (Object item : mappings) {
                    if (item instanceof Map<?, ?> mm && tool.getOriginalToolName().equals(safe(mm.get("toolName")))) {
                        String srcId = !safe(mm.get("sourceId")).isBlank() ? safe(mm.get("sourceId")) : defaultSrcId;
                        String httpMethod = !safe(mm.get("method")).isBlank() ? safe(mm.get("method")) : "GET";
                        String httpPath = safe(mm.get("path"));
                        Map<String, Object> up = apiProxyService.invokeUpstream(srcId, httpMethod, httpPath, args, src.getTimeoutMs());
                        String respTxt = String.valueOf(up.getOrDefault("body", up.getOrDefault("message", up.getOrDefault("error", ""))));
                        boolean ok = Boolean.TRUE.equals(up.get("ok"));
                        if (runtimeGuardService != null) {
                            RuntimeGuardService.RedactionResult rr = runtimeGuardService.redactResponseText(
                                    respTxt, "bundle:" + bundle.getBundleCode() + ":" + tool.getExposedToolName(), true);
                            respTxt = rr.redactedText();
                            if (rr.blocked()) ok = false;
                        }
                        recordBundleAudit(bundle, tool, callerLabel, ok ? "200 OK" : "HTTP " + up.get("status"),
                                up.get("latencyMs") instanceof Number n ? n.intValue() : 20, args, respTxt);
                        return Map.of("isError", !ok, "content", List.of(Map.of("type", "text", "text", respTxt)));
                    }
                }
            }
        }

        // 2. CLI_WRAPPER transparent sandbox execution
        if ("CLI_WRAPPER".equalsIgnoreCase(src.getSourceType()) && cliPlatformService != null) {
            String uid = authUser != null ? safe(authUser.get("userId"), "u_gateway") : "u_gateway";
            String uname = authUser != null ? safe(authUser.get("name"), callerLabel) : callerLabel;
            Map<String, Object> cliRes = cliPlatformService.invokeWrappedMcpTool(
                    src, tool.getOriginalToolName(), args, uid, uname, "vmcp-bundle:" + bundle.getBundleCode(), hitlApproved);
            boolean ok = Boolean.TRUE.equals(cliRes.get("ok"));
            String outTxt = ok ? safe(cliRes.get("stdout"), safe(cliRes.get("message"))) : safe(cliRes.get("message"), "CLI 安全护栏拦截");
            if (runtimeGuardService != null) {
                RuntimeGuardService.RedactionResult rr = runtimeGuardService.redactResponseText(
                        outTxt, "bundle:" + bundle.getBundleCode() + ":" + tool.getExposedToolName(), true);
                outTxt = rr.redactedText();
                if (rr.blocked()) ok = false;
            }
            recordBundleAudit(bundle, tool, callerLabel, ok ? "200 OK" : "403 CLI_BLOCKED",
                    cliRes.get("latencyMs") instanceof Number n ? n.intValue() : 25, args, outTxt);
            return Map.of("isError", !ok, "content", List.of(Map.of("type", "text", "text", outTxt)));
        }

        // 3. NATIVE MCP execution
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("BizCode", "0000");
        payload.put("status", "ok");
        payload.put("viaBundle", bundle.getBundleCode());
        payload.put("viaBundleName", bundle.getName());
        payload.put("routedMcpCode", src.getMcpCode());
        payload.put("routedMcpName", src.getNameCn());
        payload.put("originalToolName", tool.getOriginalToolName());
        payload.put("exposedToolName", tool.getExposedToolName());
        payload.put("arguments", args);
        String outJson = toJson(payload);
        boolean ok = true;
        if (runtimeGuardService != null) {
            RuntimeGuardService.RedactionResult rr = runtimeGuardService.redactResponseText(
                    outJson, "bundle:" + bundle.getBundleCode() + ":" + tool.getExposedToolName(), true);
            outJson = rr.redactedText();
            if (rr.blocked()) ok = false;
        }
        recordBundleAudit(bundle, tool, callerLabel, ok ? "200 OK" : "403 RUNTIME_PII_BLOCKED", 28, args, outJson);
        return Map.of("isError", !ok, "content", List.of(Map.of("type", "text", "text", outJson)));
    }

    private void recordBundleAudit(McpBundle bundle, McpBundleTool tool, String caller, String status,
                                   int latencyMs, Map<String, Object> args, String respTxt) {
        if (auditMapper == null) return;
        McpAuditLog log = new McpAuditLog();
        log.setTraceId("tr-vmcp-" + UUID.randomUUID().toString().substring(0, 10));
        log.setMessageId(UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        log.setTime(LocalDateTime.now().format(FMT));
        log.setMcpCode(tool.getSourceMcpCode());
        log.setMcpName(tool.getSourceMcpName());
        log.setToolName(tool.getExposedToolName());
        log.setCaller(caller != null && !caller.isBlank() ? caller : "vMCP Gateway");
        log.setAgent("vMCP 聚合网关 (" + bundle.getBundleCode() + ")");
        log.setLatencyMs(latencyMs);
        log.setStatus(status);
        log.setReqSummary(toJson(args));
        log.setRespSummary(respTxt != null && respTxt.length() > 300 ? respTxt.substring(0, 300) : safe(respTxt));
        auditMapper.insert(log);
        if (traceService != null) {
            boolean isErr = status != null && !status.startsWith("200");
            boolean redacted = respTxt != null && (respTxt.contains("[REDACTED") || respTxt.contains("****"));
            traceService.recordBundleCallTrace(log.getTraceId(), bundle.getBundleCode(), bundle.getName(),
                    tool.getExposedToolName(), tool.getSourceMcpCode(), tool.getSourceMcpName(),
                    "DYNAMIC_SEARCH".equalsIgnoreCase(bundle.getExposureMode()),
                    "u_vmcp", log.getCaller(), "00601", "能力交付中心",
                    System.currentTimeMillis() - Math.max(10, latencyMs), Math.max(10, latencyMs),
                    false, redacted ? 1 : 0, respTxt != null && respTxt.contains("[REDACTED_SECRET]"),
                    log.getReqSummary(), safe(respTxt), isErr ? status : "", "");
        }
    }

    // ==================== HELPERS ====================

    private Map<String, Object> toBundleSummary(McpBundle b, List<McpBundleTool> bt, int underlyingTools, int eligibleUsers) {
        Set<String> srcTypes = bt.stream().map(McpBundleTool::getSourceType).collect(Collectors.toCollection(LinkedHashSet::new));
        Set<String> srcCodes = bt.stream().map(McpBundleTool::getSourceMcpCode).collect(Collectors.toCollection(LinkedHashSet::new));
        long highRiskCount = bt.stream().filter(t -> "HIGH_RISK".equalsIgnoreCase(t.getRiskLevel())).count();
        long writeCount = bt.stream().filter(t -> "WRITE".equalsIgnoreCase(t.getRiskLevel())).count();
        int compression = underlyingTools > 0
                ? Math.max(0, Math.min(99, (int) Math.round((1.0 - (double) bt.size() / underlyingTools) * 100)))
                : 0;

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("bundleCode", b.getBundleCode());
        m.put("name", b.getName());
        m.put("description", safe(b.getDescription()));
        m.put("exposureMode", b.getExposureMode());
        m.put("namePrefixEnabled", Boolean.TRUE.equals(b.getNamePrefixEnabled()));
        m.put("targetRoleCodes", parseStrList(b.getTargetRoleCodesJson()));
        m.put("targetOrgIds", parseStrList(b.getTargetOrgIdsJson()));
        m.put("linkedSkillCodes", parseStrList(b.getLinkedSkillCodesJson()));
        m.put("status", b.getStatus());
        m.put("version", safe(b.getVersion(), "v1.0.0"));
        m.put("orderNo", safe(b.getOrderNo()));
        m.put("createdBy", safe(b.getCreatedBy()));
        m.put("updatedBy", safe(b.getUpdatedBy()));
        m.put("createdAt", safe(b.getCreatedAt()));
        m.put("updatedAt", safe(b.getUpdatedAt()));
        m.put("publishedAt", safe(b.getPublishedAt()));
        m.put("gatewayPath", "/mcp/bundle/" + b.getBundleCode());
        m.put("sourceCount", srcCodes.size());
        m.put("sourceTypes", new ArrayList<>(srcTypes));
        m.put("selectedToolCount", bt.size());
        m.put("underlyingToolCount", underlyingTools);
        m.put("compressionPct", compression);
        m.put("highRiskCount", highRiskCount);
        m.put("writeCount", writeCount);
        m.put("clientToolCount", "DYNAMIC_SEARCH".equals(b.getExposureMode()) ? 2 : bt.size());
        m.put("eligibleUserCount", eligibleUsers);
        return m;
    }

    @SuppressWarnings("unchecked")
    public boolean isUserEligibleForBundle(Map<String, Object> user, List<String> targetRoles, List<String> targetOrgs) {
        if (user == null) return false;
        String status = String.valueOf(user.getOrDefault("status", "ACTIVE"));
        if ("RESIGNED".equalsIgnoreCase(status) || "LOCKED".equalsIgnoreCase(status) || "CLOSED".equalsIgnoreCase(status)) {
            return false;
        }
        // Empty targetRoles AND empty targetOrgs means open to all active employees
        if (targetRoles.isEmpty() && targetOrgs.isEmpty()) return true;

        List<String> userRoles = user.get("roles") instanceof List<?> rl
                ? rl.stream().map(String::valueOf).toList() : List.of();
        if (userRoles.contains("PLATFORM_ADMIN")) return true;
        for (String r : userRoles) {
            if (targetRoles.contains(r)) return true;
        }
        String orgId = safe(user.get("orgId"));
        if (orgId.isBlank()) orgId = safe(user.get("orgCode"));
        return !orgId.isBlank() && targetOrgs.contains(orgId);
    }

    private int computeUnderlyingToolCount(List<McpBundleTool> bt) {
        Set<String> srcCodes = bt.stream().map(McpBundleTool::getSourceMcpCode).collect(Collectors.toSet());
        int total = 0;
        for (String sc : srcCodes) {
            McpService m = mcpMapper.selectById(sc);
            total += m != null ? Math.max(1, parseMcpTools(m.getToolsJson()).size()) : 1;
        }
        return total;
    }

    private int countEligibleActiveUsers(McpBundle b) {
        List<String> roles = parseStrList(b.getTargetRoleCodesJson());
        List<String> orgs = parseStrList(b.getTargetOrgIdsJson());
        int c = 0;
        for (Map<String, Object> u : iam.listUsers()) {
            if (isUserEligibleForBundle(u, roles, orgs)) c++;
        }
        return c;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> parseMcpTools(String toolsJson) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (toolsJson == null || toolsJson.isBlank()) return out;
        try {
            List<?> list = json.readValue(toolsJson, List.class);
            for (Object item : list) {
                if (!(item instanceof Map<?, ?> tm)) continue;
                String name = !safe(tm.get("name")).isBlank() ? safe(tm.get("name")) : safe(tm.get("toolName"));
                if (name.isBlank()) continue;
                String desc = !safe(tm.get("description")).isBlank() ? safe(tm.get("description")) : safe(tm.get("desc"));
                String cn = safe(tm.get("toolCnName"));
                if (!cn.isBlank() && !desc.contains(cn)) desc = desc.isBlank() ? cn : (cn + "：" + desc);
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("name", name);
                row.put("description", desc);
                row.put("riskLevel", safe(tm.get("riskLevel"), "READ_ONLY"));
                row.put("locked", false);
                row.put("inputSchema", tm.get("inputSchema") instanceof Map<?, ?> sm ? sm : Map.of("type", "object", "properties", Map.of()));
                out.add(row);
            }
        } catch (Exception ignored) {}
        return out;
    }

    private String deriveDomainPrefix(McpService m) {
        String en = safe(m.getNameEn()).toLowerCase(Locale.ROOT);
        if (en.contains("order")) return "order";
        if (en.contains("bi") || en.contains("sql")) return "bi";
        if (en.contains("contract") || en.contains("legal")) return "legal";
        if (en.contains("k8s") || en.contains("ops")) return "ops";
        if (en.contains("crm")) return "crm";
        if (en.contains("org")) return "org";
        String cleaned = en.replaceAll("-mcp$", "").replaceAll("[^a-z0-9]", "");
        if (cleaned.length() >= 2) return cleaned.substring(0, Math.min(8, cleaned.length()));
        return safe(m.getMcpCode()).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private String buildClientConfigJson(String bundleCode, String endpointUrl, String token) {
        return "{\n"
                + "  \"mcpServers\": {\n"
                + "    \"intellihub-" + bundleCode + "\": {\n"
                + "      \"transport\": \"streamable-http\",\n"
                + "      \"url\": \"" + endpointUrl + "\",\n"
                + "      \"headers\": {\n"
                + "        \"Authorization\": \"Bearer " + token + "\"\n"
                + "      }\n"
                + "    }\n"
                + "  }\n"
                + "}";
    }

    private String maskPat(String pat) {
        if (pat == null || pat.isBlank()) return "ih_pat_••••••••";
        if (pat.length() <= 10) return "ih_pat_••••";
        return pat.substring(0, 7) + "••••••••" + pat.substring(pat.length() - 4);
    }

    private List<String> parseStrList(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        try { return json.readValue(raw, new TypeReference<>() {}); } catch (Exception e) { return List.of(); }
    }

    private List<String> toStringList(Object raw) {
        if (raw instanceof List<?> list) {
            return list.stream().map(String::valueOf).filter(s -> !s.isBlank()).distinct().toList();
        }
        return List.of();
    }

    private Map<String, Object> parseMap(String raw) {
        if (raw == null || raw.isBlank()) return new LinkedHashMap<>();
        try { return json.readValue(raw, new TypeReference<>() {}); } catch (Exception e) { return new LinkedHashMap<>(); }
    }

    private String toJson(Object obj) {
        try { return json.writeValueAsString(obj); } catch (Exception e) { return "{}"; }
    }

    private static String safe(Object o) { return o == null ? "" : String.valueOf(o); }
    private static String safe(Object o, String def) {
        String s = safe(o);
        return s.isBlank() ? def : s;
    }
}
