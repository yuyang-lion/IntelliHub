package com.corp.mcp.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.corp.mcp.entity.*;
import com.corp.mcp.mapper.*;
import com.corp.mcp.service.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Unified Employee Workbench Aggregation Controller (v5.1.0).
 * Aggregates current authenticated employee's profile, PAT status, 7-day real call analytics,
 * BPMN pending approvals (strict SoD-001 enforcement), authorized capabilities
 * (vMCP bundles / MCP subscriptions / installed Skills / local CLIs), and smart recommendations
 * into a single low-latency endpoint: GET /api/v1/portal/workbench.
 */
@RestController
@RequestMapping("/api/v1/portal")
public class WorkbenchController {
    private static final DateTimeFormatter DT_SEC = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DT_MIN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter LABEL_FMT = DateTimeFormatter.ofPattern("MM/dd");

    private static final Map<String, String> ROLE_LABEL_MAP = Map.of(
            "PLATFORM_ADMIN", "平台超管",
            "ORG_ADMIN", "机构管理员",
            "TECH_REVIEWER", "技术审核员",
            "OPS_VERIFIER", "运维验证员",
            "PROVIDER", "能力提供者",
            "SECURITY_AUDITOR", "安全审计员",
            "KEY_ADMIN", "密钥管理员",
            "CONSUMER", "研发 / 业务员工"
    );

    private static final Set<String> CONSOLE_PERM_SET = Set.of(
            "I01", "I02", "I03", "I04",
            "C01", "C02", "C03", "C05", "C06", "C07", "C08", "C09", "C10", "C11", "C12", "C13", "C14", "C15"
    );

    private final IamMemoryStore iam;
    private final UserSessionContext sessionContext;
    private final McpSubscriptionMapper subMapper;
    private final McpServiceMapper mcpMapper;
    private final McpOrderMapper orderMapper;
    private final McpAuditLogMapper auditLogMapper;
    private final CliInstallMapper cliInstallMapper;
    private final CliAssetMapper cliAssetMapper;
    private final CliExecAuditMapper cliExecAuditMapper;
    private final SkillAssetMapper skillAssetMapper;
    private final WfApprovalDelegationMapper delegationMapper;
    private final SysNotificationMapper notificationMapper;
    private final BpmnWorkflowEngine workflowEngine;
    private final McpBundleService bundleService;
    private final CliPlatformService cliPlatformService;
    private final ImWebhookService imWebhookService;

    @Autowired
    public WorkbenchController(IamMemoryStore iam,
                               UserSessionContext sessionContext,
                               McpSubscriptionMapper subMapper,
                               McpServiceMapper mcpMapper,
                               McpOrderMapper orderMapper,
                               McpAuditLogMapper auditLogMapper,
                               CliInstallMapper cliInstallMapper,
                               CliAssetMapper cliAssetMapper,
                               CliExecAuditMapper cliExecAuditMapper,
                               SkillAssetMapper skillAssetMapper,
                               WfApprovalDelegationMapper delegationMapper,
                               SysNotificationMapper notificationMapper,
                               BpmnWorkflowEngine workflowEngine,
                               @Autowired(required = false) McpBundleService bundleService,
                               @Autowired(required = false) CliPlatformService cliPlatformService,
                               @Autowired(required = false) ImWebhookService imWebhookService) {
        this.iam = iam;
        this.sessionContext = sessionContext;
        this.subMapper = subMapper;
        this.mcpMapper = mcpMapper;
        this.orderMapper = orderMapper;
        this.auditLogMapper = auditLogMapper;
        this.cliInstallMapper = cliInstallMapper;
        this.cliAssetMapper = cliAssetMapper;
        this.cliExecAuditMapper = cliExecAuditMapper;
        this.skillAssetMapper = skillAssetMapper;
        this.delegationMapper = delegationMapper;
        this.notificationMapper = notificationMapper;
        this.workflowEngine = workflowEngine;
        this.bundleService = bundleService;
        this.cliPlatformService = cliPlatformService;
        this.imWebhookService = imWebhookService;
    }

    @GetMapping("/workbench")
    public Map<String, Object> workbench(HttpServletRequest req) {
        String uid = sessionContext.getCurrentUserId(iam);
        String uname = sessionContext.getCurrentUserName(iam);
        Set<String> roles = sessionContext.getCurrentUserRoles(iam);
        Map<String, Object> fullUser = findUserMap(uid);
        String origin = resolveOrigin(req);

        String email = fullUser != null ? str(fullUser.get("email"), "") : "";
        String username = fullUser != null ? str(fullUser.get("username"), str(fullUser.get("empNo"), uid)) : uid;
        String orgCode = fullUser != null ? str(fullUser.get("orgCode"), "000") : "000";
        String orgName = fullUser != null ? str(fullUser.get("orgName"), "集团总部") : "集团总部";

        List<String> roleList = new ArrayList<>(roles);
        List<String> roleLabels = roleList.stream()
                .map(r -> ROLE_LABEL_MAP.getOrDefault(r, r))
                .toList();

        boolean canAccessConsole = roles.contains("PLATFORM_ADMIN")
                || CONSOLE_PERM_SET.stream().anyMatch(p -> sessionContext.hasPermission(iam, p));

        Map<String, Object> patView = iam.getUserPatView(uid);
        if (patView == null) {
            patView = Map.of("status", "REVOKED", "patMasked", "", "patToken", "");
        }

        Map<String, Object> imPref = imWebhookService != null
                ? imWebhookService.getUserPref(uid, email)
                : Map.of("enabled", false, "mentionIdentity", email);

        int activeDelegations = countActiveDelegations(uid);

        // 1. Real 7-day personal usage analytics (MCP audit logs + CLI execution logs)
        CallStats7d callStats = computePersonal7dStats(uid, uname, username);

        // 2. Authorized Capabilities
        // 2a. vMCP Bundles
        List<Map<String, Object>> bundles = bundleService != null
                ? bundleService.listPortalBundlesForUser(fullUser, origin)
                : List.of();

        // 2b. MCP Subscriptions (strictly isolated to current user)
        List<McpSubscription> rawSubs = subMapper != null
                ? safeList(subMapper.selectList(new LambdaQueryWrapper<McpSubscription>().eq(McpSubscription::getUserId, uid)))
                : List.of();
        Set<String> ownedMcpCodes = new HashSet<>();
        int expiringTrialCount = 0;
        LocalDateTime now = LocalDateTime.now();
        List<Map<String, Object>> mcpItems = new ArrayList<>();
        for (McpSubscription s : rawSubs) {
            if ("ACTIVE".equalsIgnoreCase(s.getStatus())) {
                ownedMcpCodes.add(s.getMcpCode());
            }
            if ("ACTIVE".equalsIgnoreCase(s.getStatus()) && "TRIAL".equalsIgnoreCase(s.getGrantType())) {
                LocalDateTime exp = parseDateTime(s.getExpireAt());
                if (exp != null && exp.isAfter(now) && exp.isBefore(now.plusHours(24))) {
                    expiringTrialCount++;
                }
            }
            McpService svc = mcpMapper != null ? mcpMapper.selectById(s.getMcpCode()) : null;
            Map<String, Object> sm = new LinkedHashMap<>();
            sm.put("id", s.getId());
            sm.put("mcpCode", s.getMcpCode());
            sm.put("mcpName", svc != null && svc.getNameCn() != null ? svc.getNameCn() : s.getMcpCode());
            sm.put("grantType", s.getGrantType());
            sm.put("appCode", s.getAppCode());
            sm.put("appName", s.getAppName());
            sm.put("token", s.getToken());
            sm.put("tokenMasked", maskToken(s.getToken()));
            sm.put("expireAt", s.getExpireAt());
            sm.put("status", s.getStatus());
            sm.put("calls7d", callStats.mcpCalls7d.getOrDefault(s.getMcpCode(), 0));
            mcpItems.add(sm);
        }
        // Sort active subscriptions first, then by 7d calls descending
        mcpItems.sort(Comparator
                .comparing((Map<String, Object> m) -> !"ACTIVE".equalsIgnoreCase(String.valueOf(m.get("status"))))
                .thenComparingInt(m -> -((Integer) m.getOrDefault("calls7d", 0))));
        long activeMcpCount = rawSubs.stream().filter(s -> "ACTIVE".equalsIgnoreCase(s.getStatus())).count();

        // 2c. Installed Skills
        List<Map<String, Object>> skillItems = iam.listSkillInstalls();
        Set<String> ownedSkillCodes = new HashSet<>();
        for (Map<String, Object> sk : skillItems) {
            if (sk.get("skillCode") != null) ownedSkillCodes.add(String.valueOf(sk.get("skillCode")));
        }

        // 2d. Installed CLIs (with real latest approved version comparison)
        List<CliInstall> rawClis = cliInstallMapper != null
                ? safeList(cliInstallMapper.selectList(new LambdaQueryWrapper<CliInstall>().eq(CliInstall::getUserId, uid)))
                : List.of();
        Set<String> ownedCliCodes = new HashSet<>();
        List<Map<String, Object>> cliItems = new ArrayList<>();
        int cliUpdateCount = 0;
        for (CliInstall ci : rawClis) {
            ownedCliCodes.add(ci.getCliCode());
            CliAsset asset = cliAssetMapper != null ? cliAssetMapper.selectById(ci.getCliCode()) : null;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", ci.getId());
            row.put("cliCode", ci.getCliCode());
            row.put("commandName", ci.getCommandName());
            row.put("nameCn", asset != null && asset.getNameCn() != null ? asset.getNameCn() : ci.getNameCn());
            row.put("installedVersion", ci.getInstalledVersion());
            row.put("osArch", ci.getOsArch());
            row.put("installMode", ci.getInstallMode());
            if (asset != null && "PUBLISHED".equalsIgnoreCase(asset.getStatus()) && cliPlatformService != null) {
                String[] parts = str(ci.getOsArch(), "darwin-arm64").split("-");
                Map<String, Object> upd = cliPlatformService.checkUpdate(
                        asset.getCliCode(), ci.getInstalledVersion(),
                        parts[0], parts.length > 1 ? parts[1] : "arm64", origin);
                boolean hasUpd = Boolean.TRUE.equals(upd.get("hasUpdate"));
                boolean forceUpd = Boolean.TRUE.equals(upd.get("forceUpgrade"));
                if (hasUpd || forceUpd) cliUpdateCount++;
                row.put("latestVersion", upd.get("latestVersion"));
                row.put("hasUpdate", hasUpd);
                row.put("forceUpgrade", forceUpd);
                row.put("ihUpgradeCmd", upd.get("ihUpgradeCmd"));
            } else {
                row.put("latestVersion", ci.getInstalledVersion());
                row.put("hasUpdate", false);
                row.put("forceUpgrade", false);
                row.put("ihUpgradeCmd", "ih cli upgrade " + ci.getCommandName());
            }
            cliItems.add(row);
        }
        // Sort updatable CLIs first
        cliItems.sort(Comparator
                .comparing((Map<String, Object> c) -> !Boolean.TRUE.equals(c.get("forceUpgrade")))
                .thenComparing(c -> !Boolean.TRUE.equals(c.get("hasUpdate"))));

        // 3. Pending Approvals (strict SoD-001 + BPMN assignee) & My Submitted Orders
        List<McpOrder> allOrders = orderMapper != null
                ? safeList(orderMapper.selectList(new LambdaQueryWrapper<McpOrder>().orderByDesc(McpOrder::getCreatedAt)))
                : List.of();
        List<Map<String, Object>> todoAll = new ArrayList<>();
        List<Map<String, Object>> submittedAll = new ArrayList<>();
        for (McpOrder o : allOrders) {
            if (isMyTodo(o, uid, uname, roles)) {
                todoAll.add(toOrderSummary(o));
            }
            if (isInitiatedByMe(o, uid, uname) && "PENDING".equalsIgnoreCase(o.getStatus())) {
                String fs = effectiveFlowStatus(o);
                if (!"WITHDRAWN".equals(fs) && !"VOIDED".equals(fs) && !"DRAFT".equals(fs)) {
                    submittedAll.add(toOrderSummary(o));
                }
            }
        }

        // 4. Unread in-app notifications count
        int unreadNotif = 0;
        if (notificationMapper != null) {
            Long cnt = notificationMapper.selectCount(new LambdaQueryWrapper<SysNotification>()
                    .eq(SysNotification::getUserId, uid)
                    .eq(SysNotification::getIsRead, false));
            unreadNotif = cnt != null ? cnt.intValue() : 0;
        }

        // 5. Smart Recommendations (published assets the user does NOT yet own)
        List<Map<String, Object>> recommendations = buildRecommendations(ownedSkillCodes, ownedMcpCodes, ownedCliCodes);

        // Key rotation policy
        int graceHours = configuredGraceHours();

        // Assemble clean response
        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("userId", uid);
        profile.put("username", username);
        profile.put("name", uname);
        profile.put("email", email);
        profile.put("orgCode", orgCode);
        profile.put("orgName", orgName);
        profile.put("roles", roleList);
        profile.put("roleLabels", roleLabels);
        profile.put("canAccessConsole", canAccessConsole);
        profile.put("pat", patView);
        profile.put("imPref", imPref);
        profile.put("activeDelegationCount", activeDelegations);

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("bundleCount", bundles.size());
        stats.put("mcpCount", activeMcpCount);
        stats.put("skillCount", skillItems.size());
        stats.put("cliCount", cliItems.size());
        stats.put("cliUpdateCount", cliUpdateCount);
        stats.put("expiringTrialCount", expiringTrialCount);
        stats.put("todoApprovalCount", todoAll.size());
        stats.put("mySubmittedCount", submittedAll.size());
        stats.put("unreadNotifications", unreadNotif);
        stats.put("calls7d", callStats.totalCalls);
        stats.put("successRate7d", callStats.successRate);
        stats.put("avgLatencyMs7d", callStats.avgLatencyMs);
        stats.put("dailyCalls7d", callStats.dailySeries);

        Map<String, Object> capabilities = new LinkedHashMap<>();
        capabilities.put("bundles", bundles);
        capabilities.put("mcps", mcpItems);
        capabilities.put("skills", skillItems);
        capabilities.put("clis", cliItems);

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("profile", profile);
        resp.put("stats", stats);
        resp.put("todoApprovals", todoAll.stream().limit(5).toList());
        resp.put("mySubmitted", submittedAll.stream().limit(5).toList());
        resp.put("capabilities", capabilities);
        resp.put("recommendations", recommendations);
        resp.put("keyRotationPolicy", Map.of("enabled", graceHours > 0, "graceHours", graceHours));
        return resp;
    }

    // ==================== 7-Day Real Call Analytics ====================

    private static class CallStats7d {
        int totalCalls = 0;
        double successRate = 100.0;
        int avgLatencyMs = 0;
        List<Map<String, Object>> dailySeries = new ArrayList<>();
        Map<String, Integer> mcpCalls7d = new HashMap<>();
    }

    private CallStats7d computePersonal7dStats(String uid, String uname, String username) {
        CallStats7d out = new CallStats7d();
        LocalDate today = LocalDate.now();
        LocalDate startDay = today.minusDays(6);
        String startPrefix = startDay.format(DAY_FMT);

        Map<String, Integer> dayBuckets = new LinkedHashMap<>();
        for (int i = 6; i >= 0; i--) {
            dayBuckets.put(today.minusDays(i).format(DAY_FMT), 0);
        }

        int successCalls = 0;
        long totalLatency = 0;
        int latencySamples = 0;

        // MCP gateway / playground audit logs
        if (auditLogMapper != null) {
            List<McpAuditLog> logs = safeList(auditLogMapper.selectList(
                    new LambdaQueryWrapper<McpAuditLog>().ge(McpAuditLog::getTime, startPrefix)));
            for (McpAuditLog log : logs) {
                if (!matchesUser(log.getCaller(), uid, uname, username)) continue;
                String day = extractDay(log.getTime());
                if (day == null || !dayBuckets.containsKey(day)) continue;
                out.totalCalls++;
                dayBuckets.merge(day, 1, Integer::sum);
                if (log.getMcpCode() != null && !log.getMcpCode().isBlank()) {
                    out.mcpCalls7d.merge(log.getMcpCode(), 1, Integer::sum);
                }
                if (isSuccessStatus(log.getStatus())) successCalls++;
                if (log.getLatencyMs() != null && log.getLatencyMs() > 0) {
                    totalLatency += log.getLatencyMs();
                    latencySamples++;
                }
            }
        }

        // CLI execution audit logs
        if (cliExecAuditMapper != null) {
            List<CliExecAudit> cliLogs = safeList(cliExecAuditMapper.selectList(
                    new LambdaQueryWrapper<CliExecAudit>()
                            .eq(CliExecAudit::getCallerUserId, uid)
                            .ge(CliExecAudit::getCreatedAt, startPrefix)));
            for (CliExecAudit cl : cliLogs) {
                String day = extractDay(cl.getCreatedAt());
                if (day == null || !dayBuckets.containsKey(day)) continue;
                out.totalCalls++;
                dayBuckets.merge(day, 1, Integer::sum);
                if (isSuccessStatus(cl.getPolicyDecision()) && (cl.getExitCode() == null || cl.getExitCode() == 0)) {
                    successCalls++;
                }
                if (cl.getLatencyMs() != null && cl.getLatencyMs() > 0) {
                    totalLatency += cl.getLatencyMs();
                    latencySamples++;
                }
            }
        }

        out.successRate = out.totalCalls == 0 ? 100.0
                : Math.round((successCalls * 1000.0) / out.totalCalls) / 10.0;
        out.avgLatencyMs = latencySamples == 0 ? 0 : (int) Math.round((double) totalLatency / latencySamples);

        for (Map.Entry<String, Integer> e : dayBuckets.entrySet()) {
            LocalDate d = LocalDate.parse(e.getKey(), DAY_FMT);
            Map<String, Object> pt = new LinkedHashMap<>();
            pt.put("date", e.getKey());
            pt.put("label", d.format(LABEL_FMT));
            pt.put("count", e.getValue());
            out.dailySeries.add(pt);
        }
        return out;
    }

    private boolean matchesUser(String caller, String uid, String uname, String username) {
        if (caller == null || caller.isBlank()) return false;
        String c = caller.trim();
        if (c.equalsIgnoreCase(uid) || c.equalsIgnoreCase(username)) return true;
        if (uname != null && !uname.isBlank() && (c.equals(uname) || c.contains(uname))) return true;
        return false;
    }

    private boolean isSuccessStatus(String status) {
        if (status == null) return false;
        String up = status.trim().toUpperCase(Locale.ROOT);
        return up.startsWith("200")
                || up.contains("SUCCESS")
                || up.contains("OK")
                || up.contains("ALLOW")
                || "APPROVED".equals(up);
    }

    private String extractDay(String ts) {
        if (ts == null || ts.length() < 10) return null;
        String norm = ts.substring(0, 10).replace('/', '-');
        return norm.matches("\\d{4}-\\d{2}-\\d{2}") ? norm : null;
    }

    // ==================== Smart Recommendations ====================

    private List<Map<String, Object>> buildRecommendations(Set<String> ownedSkills,
                                                           Set<String> ownedMcps,
                                                           Set<String> ownedClis) {
        List<Map<String, Object>> skillRecs = new ArrayList<>();
        if (skillAssetMapper != null) {
            List<SkillAsset> skills = safeList(skillAssetMapper.selectList(
                    new LambdaQueryWrapper<SkillAsset>().eq(SkillAsset::getStatus, "PUBLISHED")));
            skills.stream()
                    .filter(s -> !ownedSkills.contains(s.getSkillCode()))
                    .sorted(Comparator.comparingInt((SkillAsset s) -> s.getInstalls() != null ? s.getInstalls() : 0).reversed())
                    .limit(3)
                    .forEach(s -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("assetType", "SKILL");
                        m.put("code", s.getSkillCode());
                        m.put("name", s.getNameCn());
                        m.put("description", str(s.getSummary(), "企业标准 AI 技能包，支持一键安装至本地 IDE"));
                        m.put("meta", (s.getInstalls() != null ? s.getInstalls() : 0) + " 次安装");
                        m.put("actionLabel", "安装");
                        m.put("trialEnabled", false);
                        m.put("route", "/portal/skills?code=" + s.getSkillCode());
                        skillRecs.add(m);
                    });
        }

        List<Map<String, Object>> mcpRecs = new ArrayList<>();
        if (mcpMapper != null) {
            List<McpService> mcps = safeList(mcpMapper.selectList(
                    new LambdaQueryWrapper<McpService>().eq(McpService::getStatus, "PUBLISHED")));
            mcps.stream()
                    .filter(m -> !"UNLISTED".equalsIgnoreCase(m.getMarketStatus()))
                    .filter(m -> !ownedMcps.contains(m.getMcpCode()))
                    .sorted(Comparator.comparing((McpService m) -> !Boolean.TRUE.equals(m.getFeatured())))
                    .limit(3)
                    .forEach(m -> {
                        boolean trial = Boolean.TRUE.equals(m.getTrialEnabled());
                        Map<String, Object> r = new LinkedHashMap<>();
                        r.put("assetType", "MCP");
                        r.put("code", m.getMcpCode());
                        r.put("name", m.getNameCn());
                        r.put("description", str(m.getSummary(), "企业级受控 MCP 能力服务"));
                        r.put("meta", trial ? "免审批即刻试用" : "支持在线申请授权");
                        r.put("actionLabel", trial ? "试用" : "查看");
                        r.put("trialEnabled", trial);
                        r.put("route", "/portal/mcp/" + m.getMcpCode());
                        mcpRecs.add(r);
                    });
        }

        List<Map<String, Object>> cliRecs = new ArrayList<>();
        if (cliAssetMapper != null) {
            List<CliAsset> clis = safeList(cliAssetMapper.selectList(
                    new LambdaQueryWrapper<CliAsset>().eq(CliAsset::getStatus, "PUBLISHED")));
            clis.stream()
                    .filter(c -> !"UNLISTED".equalsIgnoreCase(c.getMarketStatus()))
                    .filter(c -> !ownedClis.contains(c.getCliCode()))
                    .sorted(Comparator.comparingInt((CliAsset c) -> c.getInstalls() != null ? c.getInstalls() : 0).reversed())
                    .limit(3)
                    .forEach(c -> {
                        Map<String, Object> r = new LinkedHashMap<>();
                        r.put("assetType", "CLI");
                        r.put("code", c.getCliCode());
                        r.put("name", c.getNameCn());
                        r.put("description", str(c.getSummary(), "受控分发与零落盘凭据注入 CLI"));
                        r.put("meta", str(c.getCommandName(), "cli") + " · " + str(c.getActiveVersion(), c.getVersion()));
                        r.put("actionLabel", "接入");
                        r.put("trialEnabled", false);
                        r.put("route", "/portal/cli?code=" + c.getCliCode());
                        cliRecs.add(r);
                    });
        }

        // Round-robin pick 1 Skill + 1 MCP + 1 CLI for balanced discovery, filling up to 3 items
        List<Map<String, Object>> picked = new ArrayList<>();
        List<Iterator<Map<String, Object>>> iters = List.of(skillRecs.iterator(), mcpRecs.iterator(), cliRecs.iterator());
        while (picked.size() < 3) {
            boolean progressed = false;
            for (Iterator<Map<String, Object>> it : iters) {
                if (picked.size() < 3 && it.hasNext()) {
                    picked.add(it.next());
                    progressed = true;
                }
            }
            if (!progressed) break;
        }
        return picked;
    }

    // ==================== BPMN / SoD-001 Approval Matching ====================

    private boolean isMyTodo(McpOrder o, String uid, String uname, Set<String> myRoles) {
        if (!"PENDING".equalsIgnoreCase(o.getStatus())) return false;
        String fs = effectiveFlowStatus(o);
        if ("WITHDRAWN".equals(fs) || "VOIDED".equals(fs) || "DRAFT".equals(fs)) return false;
        if (isInitiatedByMe(o, uid, uname)) return false; // Strict SOD-001
        return isAssignedToMe(o, uid, myRoles);
    }

    private boolean isInitiatedByMe(McpOrder o, String uid, String uname) {
        if (uid != null && uid.equals(o.getApplicantId())) return true;
        return uname != null && !uname.isBlank() && o.getApplicantName() != null && o.getApplicantName().startsWith(uname);
    }

    private boolean isAssignedToMe(McpOrder o, String uid, Set<String> myRoles) {
        Set<String> effectiveUserIds = new HashSet<>();
        effectiveUserIds.add(uid);
        if (delegationMapper != null) {
            List<WfApprovalDelegation> received = safeList(delegationMapper.selectList(
                    new LambdaQueryWrapper<WfApprovalDelegation>()
                            .eq(WfApprovalDelegation::getDelegateeId, uid)
                            .eq(WfApprovalDelegation::getEnabled, true)));
            for (WfApprovalDelegation d : received) {
                if (isDelegationActiveToday(d)) effectiveUserIds.add(d.getDelegatorId());
            }
        }
        if (o.getTransferredToId() != null && !o.getTransferredToId().isBlank()) {
            return effectiveUserIds.contains(o.getTransferredToId());
        }
        if (workflowEngine != null) {
            Map<String, Object> trace = workflowEngine.getTrace(o.getOrderNo());
            if (trace != null) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> cn = (List<Map<String, Object>>) trace.get("currentNodes");
                if (cn != null && !cn.isEmpty()) {
                    for (Map<String, Object> node : cn) {
                        String aType = String.valueOf(node.getOrDefault("assigneeType", "ROLE"));
                        String aVal = String.valueOf(node.getOrDefault("assigneeValue", ""));
                        List<String> targets = Arrays.stream(aVal.split(",")).map(String::trim).filter(s -> !s.isBlank()).toList();
                        if ("USER".equalsIgnoreCase(aType)) {
                            for (String t : targets) if (effectiveUserIds.contains(t)) return true;
                        } else {
                            if (IamMemoryStore.DEFAULT_ADMIN_USER_ID.equals(uid) || myRoles.contains("PLATFORM_ADMIN")) return true;
                            for (String t : targets) if (myRoles.contains(t)) return true;
                        }
                    }
                    return false;
                }
            }
        }
        return myRoles.contains("ORG_ADMIN") || myRoles.contains("TECH_REVIEWER") || myRoles.contains("PLATFORM_ADMIN");
    }

    private int countActiveDelegations(String uid) {
        if (delegationMapper == null) return 0;
        List<WfApprovalDelegation> list = safeList(delegationMapper.selectList(
                new LambdaQueryWrapper<WfApprovalDelegation>()
                        .eq(WfApprovalDelegation::getDelegatorId, uid)
                        .eq(WfApprovalDelegation::getEnabled, true)));
        int count = 0;
        for (WfApprovalDelegation d : list) {
            if (isDelegationActiveToday(d)) count++;
        }
        return count;
    }

    private boolean isDelegationActiveToday(WfApprovalDelegation d) {
        if (!Boolean.TRUE.equals(d.getEnabled())) return false;
        String today = LocalDate.now().toString();
        if (d.getStartAt() != null && !d.getStartAt().isBlank() && today.compareTo(d.getStartAt()) < 0) return false;
        if (d.getEndAt() != null && !d.getEndAt().isBlank() && today.compareTo(d.getEndAt()) > 0) return false;
        return true;
    }

    private Map<String, Object> toOrderSummary(McpOrder o) {
        String currentNode = "";
        if (workflowEngine != null) {
            Map<String, Object> trace = workflowEngine.getTrace(o.getOrderNo());
            if (trace != null) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> cn = (List<Map<String, Object>>) trace.get("currentNodes");
                if (cn != null && !cn.isEmpty()) {
                    currentNode = String.valueOf(cn.get(0).getOrDefault("name", ""));
                }
            }
        }
        String type = str(o.getOrderType(), "SUBSCRIBE");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("orderNo", o.getOrderNo());
        m.put("orderType", type);
        m.put("orderTypeLabel", orderTypeLabel(type));
        m.put("title", buildOrderTitle(o, type));
        m.put("applicantName", str(o.getApplicantName(), "员工"));
        m.put("currentNodeName", currentNode.isBlank() ? "审批复核" : currentNode);
        m.put("createdAt", str(o.getCreatedAt(), ""));
        m.put("status", str(o.getStatus(), "PENDING"));
        m.put("highRisk", "CLI_HITL".equalsIgnoreCase(type) || "NET_EGRESS".equalsIgnoreCase(type));
        return m;
    }

    private String orderTypeLabel(String type) {
        return switch (type.toUpperCase(Locale.ROOT)) {
            case "SUBSCRIBE" -> "正式授权";
            case "CLI_HITL" -> "高危 HITL";
            case "CLI_PUBLISH" -> "CLI 上架";
            case "SKILL_PUBLISH" -> "Skill 上架";
            case "PUBLISH_VERIFY" -> "MCP 发布";
            case "APP_REGISTER" -> "应用接入";
            case "NET_EGRESS" -> "出网白名单";
            default -> "流程审批";
        };
    }

    private String buildOrderTitle(McpOrder o, String type) {
        if (o.getTitle() != null && !o.getTitle().isBlank()) {
            return o.getTitle();
        }
        String mcpName = str(o.getMcpCode(), "");
        if (!mcpName.isBlank() && mcpMapper != null) {
            McpService svc = mcpMapper.selectById(mcpName);
            if (svc != null && svc.getNameCn() != null && !svc.getNameCn().isBlank()) {
                mcpName = svc.getNameCn();
            }
        }
        if (!mcpName.isBlank()) return mcpName;
        if (o.getReason() != null && !o.getReason().isBlank()) {
            return o.getReason().length() > 48 ? o.getReason().substring(0, 48) + "…" : o.getReason();
        }
        return orderTypeLabel(type) + " · " + o.getOrderNo();
    }

    private String effectiveFlowStatus(McpOrder o) {
        if (o.getFlowStatus() != null && !o.getFlowStatus().isBlank()) return o.getFlowStatus();
        if ("APPROVED".equals(o.getStatus()) || "REJECTED".equals(o.getStatus())) return "COMPLETED";
        return "RUNNING";
    }

    // ==================== Utilities ====================

    private Map<String, Object> findUserMap(String uid) {
        return iam.listUsers().stream()
                .filter(u -> uid.equals(String.valueOf(u.get("userId"))))
                .findFirst()
                .orElse(null);
    }

    private int configuredGraceHours() {
        try {
            Map<String, Object> cfg = iam.getGatewayAuthConfig();
            if (cfg != null && cfg.get("keyRotationGraceHours") != null) {
                return Integer.parseInt(String.valueOf(cfg.get("keyRotationGraceHours")));
            }
        } catch (Exception ignored) {}
        return 24;
    }

    private String resolveOrigin(HttpServletRequest req) {
        if (req == null) return "http://127.0.0.1:8080";
        int port = req.getServerPort();
        boolean def = ("http".equalsIgnoreCase(req.getScheme()) && port == 80)
                || ("https".equalsIgnoreCase(req.getScheme()) && port == 443);
        return req.getScheme() + "://" + req.getServerName() + (def ? "" : ":" + port);
    }

    private String maskToken(String token) {
        if (token == null || token.isBlank()) return "";
        if (token.length() <= 10) return "••••";
        return token.substring(0, Math.min(9, token.length() - 4)) + "••••" + token.substring(token.length() - 4);
    }

    private LocalDateTime parseDateTime(String s) {
        if (s == null || s.isBlank()) return null;
        String norm = s.trim().replace('/', '-');
        try {
            if (norm.length() >= 19) return LocalDateTime.parse(norm.substring(0, 19), DT_SEC);
            if (norm.length() >= 16) return LocalDateTime.parse(norm.substring(0, 16), DT_MIN);
        } catch (Exception ignored) {}
        return null;
    }

    private String str(Object v, String fallback) {
        if (v == null) return fallback;
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? fallback : s;
    }

    private <T> List<T> safeList(List<T> list) {
        return list != null ? list : List.of();
    }
}
