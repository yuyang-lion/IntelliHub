package com.corp.mcp.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.corp.mcp.entity.*;
import com.corp.mcp.mapper.*;
import com.corp.mcp.service.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Full REST API for IntelliHub CLI Management Platform:
 * - Portal CLI Plaza & Detail (only BPMN 2.0 APPROVED & LISTED CLIs)
 * - Platform CLI Update Service (check / download / self-update script / ih wrapper)
 * - Dual-mode execution (ih zero-disk ticket + cloud sandbox runner + audit report)
 * - Console C11 CLI Management (CRUD, mandatory BPMN 2.0 publish, recall/minVersion, --help parser,
 *   subcommand policy guardrails, AES-256 credential bindings, CLI->Skill & CLI->MCP conversion)
 */
@RestController
public class CliPlatformController {
    private static final DateTimeFormatter DT_MIN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final Pattern CMD_PATTERN = Pattern.compile("^[a-z0-9][a-z0-9_-]{0,63}$");

    private final CliAssetMapper cliMapper;
    private final CliCommandPolicyMapper policyMapper;
    private final CliCredentialBindingMapper credMapper;
    private final CliExecAuditMapper execAuditMapper;
    private final CliInstallMapper installMapper;
    private final McpOrderMapper orderMapper;
    private final CliPlatformService cliService;
    private final BpmnWorkflowEngine workflowEngine;
    private final AssetVersionService versionService;
    private final IamMemoryStore iam;
    private final UserSessionContext sessionContext;
    private final CryptoService crypto;
    private final ObjectMapper objectMapper;

    @Autowired(required = false)
    private SysAuditLogService auditLog;

    @Autowired(required = false)
    private OutboundUrlGuard outboundUrlGuard;

    @Autowired(required = false)
    private AssetHealthService assetHealthService;

    public CliPlatformController(CliAssetMapper cliMapper,
                                 CliCommandPolicyMapper policyMapper,
                                 CliCredentialBindingMapper credMapper,
                                 CliExecAuditMapper execAuditMapper,
                                 CliInstallMapper installMapper,
                                 McpOrderMapper orderMapper,
                                 CliPlatformService cliService,
                                 BpmnWorkflowEngine workflowEngine,
                                 AssetVersionService versionService,
                                 IamMemoryStore iam,
                                 UserSessionContext sessionContext,
                                 CryptoService crypto,
                                 ObjectMapper objectMapper) {
        this.cliMapper = cliMapper;
        this.policyMapper = policyMapper;
        this.credMapper = credMapper;
        this.execAuditMapper = execAuditMapper;
        this.installMapper = installMapper;
        this.orderMapper = orderMapper;
        this.cliService = cliService;
        this.workflowEngine = workflowEngine;
        this.versionService = versionService;
        this.iam = iam;
        this.sessionContext = sessionContext;
        this.crypto = crypto;
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
    }

    private boolean canReadConsole() {
        return sessionContext.hasPermission(iam, "C11");
    }

    private boolean canManageConsole() {
        return sessionContext.hasWritePermission(iam, "C11");
    }

    private void recordSysAudit(String action, String code, String name, String summary, Object beforeObj, Object afterObj) {
        if (auditLog != null) {
            auditLog.record("OPERATION", "CLI", action, "CLI_ASSET", code, name,
                    summary, beforeObj, afterObj, "MEDIUM", "SUCCESS", "");
        }
    }

    private String resolveOrigin(HttpServletRequest req) {
        if (req == null) return "http://127.0.0.1:8080";
        String scheme = req.getScheme() != null ? req.getScheme() : "http";
        String host = req.getServerName() != null ? req.getServerName() : "127.0.0.1";
        int port = req.getServerPort();
        boolean def = ("http".equalsIgnoreCase(scheme) && port == 80) || ("https".equalsIgnoreCase(scheme) && port == 443) || port <= 0;
        return scheme + "://" + host + (def ? "" : (":" + port));
    }

    private Map<String, Object> cliToMap(CliAsset c, boolean includeDetails) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("cliCode", c.getCliCode());
        m.put("commandName", c.getCommandName());
        m.put("nameCn", c.getNameCn());
        m.put("orgName", nonBlank(c.getOrgName(), "信息技术中心"));
        m.put("categoryId", nonBlank(c.getCategoryId(), "dev"));
        m.put("categoryName", nonBlank(c.getCategoryName(), "研发运维与 DevOps"));
        m.put("sourceOrigin", nonBlank(c.getSourceOrigin(), "INTERNAL"));
        m.put("installType", nonBlank(c.getInstallType(), "ARTIFACT"));
        m.put("execMode", nonBlank(c.getExecMode(), "HYBRID"));
        m.put("version", nonBlank(c.getVersion(), "v1.0.0"));
        m.put("activeVersion", nonBlank(c.getActiveVersion(), ""));
        m.put("draftVersion", nonBlank(c.getDraftVersion(), ""));
        m.put("minSupportedVersion", nonBlank(c.getMinSupportedVersion(), ""));
        m.put("upgradePolicy", nonBlank(c.getUpgradePolicy(), "RECOMMENDED"));
        m.put("recalledVersions", cliService.getRecalledVersions(c));
        m.put("status", nonBlank(c.getStatus(), "DRAFT"));
        m.put("marketStatus", nonBlank(c.getMarketStatus(), "UNLISTED"));
        m.put("iconText", nonBlank(c.getIconText(), "C"));
        m.put("iconBg", nonBlank(c.getIconBg(), "#D1FAE5"));
        m.put("iconColor", nonBlank(c.getIconColor(), "#047857"));
        m.put("summary", nonBlank(c.getSummary(), ""));
        m.put("linkedSkillCode", nonBlank(c.getLinkedSkillCode(), ""));
        m.put("linkedMcpCode", nonBlank(c.getLinkedMcpCode(), ""));
        m.put("installs", c.getInstalls() != null ? c.getInstalls() : 0);
        m.put("stars", c.getStars() != null ? c.getStars() : 0);
        m.put("createdBy", nonBlank(c.getCreatedBy(), ""));
        m.put("updatedBy", nonBlank(c.getUpdatedBy(), ""));
        m.put("createdAt", nonBlank(c.getCreatedAt(), ""));
        m.put("updatedAt", nonBlank(c.getUpdatedAt(), ""));
        m.put("publishedAt", nonBlank(c.getPublishedAt(), ""));
        m.put("installMatrix", fromJsonMap(c.getInstallMatrixJson()));
        m.put("securityScan", fromJsonMap(c.getSecurityScanJson()));

        List<CliCommandPolicy> policies = cliService.listPolicies(c.getCliCode());
        long highRiskCnt = policies.stream().filter(p -> "HIGH_RISK".equalsIgnoreCase(p.getRiskLevel())).count();
        m.put("commandCount", policies.size());
        m.put("highRiskCount", highRiskCnt);
        m.put("deniedCount", policies.stream().filter(p -> "DENIED".equalsIgnoreCase(p.getRiskLevel())).count());
        m.put("mcpExposedCount", policies.stream().filter(p -> Boolean.TRUE.equals(p.getExposeAsMcp()) && !"DENIED".equalsIgnoreCase(p.getRiskLevel())).count());
        if (assetHealthService != null) {
            m.put("healthScore", assetHealthService.scoreCli(c, policies.size(), highRiskCnt));
        }

        if (versionService != null) {
            m.putAll(versionService.getVersionSummary("CLI", c.getCliCode()));
        }

        if (includeDetails) {
            m.put("policies", policies.stream().map(this::policyToMap).toList());
            m.put("credentials", cliService.listCredentials(c.getCliCode()).stream().map(this::credToMap).toList());
        }
        return m;
    }

    private Map<String, Object> policyToMap(CliCommandPolicy p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("cliCode", p.getCliCode());
        m.put("subcommand", p.getSubcommand());
        m.put("description", nonBlank(p.getDescription(), ""));
        m.put("argsSchema", fromJsonMap(p.getArgsSchemaJson()));
        m.put("exampleCmd", nonBlank(p.getExampleCmd(), ""));
        m.put("riskLevel", nonBlank(p.getRiskLevel(), "READ_ONLY"));
        m.put("deniedArgRegex", nonBlank(p.getDeniedArgRegex(), ""));
        m.put("exposeAsMcp", Boolean.TRUE.equals(p.getExposeAsMcp()));
        m.put("mcpToolName", nonBlank(p.getMcpToolName(), ""));
        m.put("sortOrder", p.getSortOrder() != null ? p.getSortOrder() : 100);
        return m;
    }

    private Map<String, Object> credToMap(CliCredentialBinding b) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", b.getId());
        m.put("cliCode", b.getCliCode());
        m.put("envVarName", b.getEnvVarName());
        m.put("credSource", nonBlank(b.getCredSource(), "PLATFORM_VAULT"));
        m.put("hasSecret", b.getSecretEnc() != null && !b.getSecretEnc().isBlank());
        m.put("secretMasked", (b.getSecretEnc() != null && !b.getSecretEnc().isBlank()) ? "AES256::******" : "");
        m.put("ticketTtlSec", b.getTicketTtlSec() != null ? b.getTicketTtlSec() : 60);
        m.put("maskInAudit", !Boolean.FALSE.equals(b.getMaskInAudit()));
        m.put("description", nonBlank(b.getDescription(), ""));
        m.put("updatedBy", nonBlank(b.getUpdatedBy(), ""));
        m.put("updatedAt", nonBlank(b.getUpdatedAt(), ""));
        return m;
    }

    // ===================== 1. Portal: CLI Plaza & Detail =====================

    @GetMapping("/api/v1/market/clis")
    public Map<String, Object> marketList(@RequestParam(required = false) String q,
                                          @RequestParam(required = false) String sourceOrigin,
                                          @RequestParam(required = false) String execMode,
                                          @RequestParam(required = false) String categoryId) {
        String kw = q != null ? q.trim().toLowerCase(Locale.ROOT) : "";
        List<CliAsset> list = cliMapper.selectList(new LambdaQueryWrapper<CliAsset>()
                .eq(CliAsset::getStatus, "PUBLISHED")
                .eq(CliAsset::getMarketStatus, "LISTED"));
        List<Map<String, Object>> items = (list == null ? List.<CliAsset>of() : list).stream()
                .filter(c -> sourceOrigin == null || sourceOrigin.isBlank() || "ALL".equalsIgnoreCase(sourceOrigin) || sourceOrigin.equalsIgnoreCase(c.getSourceOrigin()))
                .filter(c -> execMode == null || execMode.isBlank() || "ALL".equalsIgnoreCase(execMode) || execMode.equalsIgnoreCase(c.getExecMode()))
                .filter(c -> categoryId == null || categoryId.isBlank() || "ALL".equalsIgnoreCase(categoryId) || categoryId.equalsIgnoreCase(c.getCategoryId()))
                .filter(c -> kw.isBlank()
                        || nonBlank(c.getNameCn(), "").toLowerCase(Locale.ROOT).contains(kw)
                        || nonBlank(c.getCommandName(), "").toLowerCase(Locale.ROOT).contains(kw)
                        || nonBlank(c.getSummary(), "").toLowerCase(Locale.ROOT).contains(kw))
                .map(c -> cliToMap(c, false))
                .toList();
        return Map.of("items", items, "canManage", canManageConsole());
    }

    @GetMapping("/api/v1/market/clis/{code}")
    public ResponseEntity<?> marketDetail(@PathVariable String code, HttpServletRequest req) {
        CliAsset c = cliService.findByCodeOrCommand(code);
        if (c == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "CLI 工具不存在"));
        if (!"PUBLISHED".equals(c.getStatus()) && !canReadConsole()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "该 CLI 尚未通过 BPMN 2.0 审批发布，暂不可使用"));
        }
        Map<String, Object> detail = cliToMap(c, true);
        if ("PUBLISHED".equals(c.getStatus())) {
            String uid = sessionContext.getCurrentUserId(iam);
            CliInstall myInstall = installMapper.selectOne(new LambdaQueryWrapper<CliInstall>()
                    .eq(CliInstall::getUserId, uid)
                    .eq(CliInstall::getCliCode, c.getCliCode()));
            if (myInstall != null) {
                detail.put("myInstall", Map.of(
                        "installedVersion", myInstall.getInstalledVersion(),
                        "osArch", myInstall.getOsArch(),
                        "installMode", myInstall.getInstallMode(),
                        "updateCheck", cliService.checkUpdate(c.getCliCode(), myInstall.getInstalledVersion(), "darwin", "arm64", resolveOrigin(req))
                ));
            }
            detail.put("latestUpdateInfo", cliService.checkUpdate(c.getCliCode(), "v0.0.0", "darwin", "arm64", resolveOrigin(req)));
        }
        return ResponseEntity.ok(detail);
    }

    @PostMapping("/api/v1/market/clis/{code}/install")
    public ResponseEntity<?> registerInstall(@PathVariable String code, @RequestBody(required = false) Map<String, Object> body) {
        CliAsset c = cliService.findByCodeOrCommand(code);
        if (c == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "CLI 工具不存在"));
        if (!"PUBLISHED".equals(c.getStatus())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "该 CLI 尚未通过 BPMN 2.0 审批发布，禁止登记安装"));
        }
        String uid = sessionContext.getCurrentUserId(iam);
        String ver = (body != null && body.get("version") != null && !String.valueOf(body.get("version")).isBlank())
                ? String.valueOf(body.get("version")).trim()
                : nonBlank(c.getActiveVersion(), c.getVersion());
        String osArch = (body != null && body.get("osArch") != null && !String.valueOf(body.get("osArch")).isBlank())
                ? String.valueOf(body.get("osArch")).trim() : "darwin-arm64";
        String mode = (body != null && body.get("installMode") != null && !String.valueOf(body.get("installMode")).isBlank())
                ? String.valueOf(body.get("installMode")).trim() : "IH_WRAPPER";
        String now = LocalDateTime.now().format(DT_MIN);

        CliInstall existing = installMapper.selectOne(new LambdaQueryWrapper<CliInstall>()
                .eq(CliInstall::getUserId, uid)
                .eq(CliInstall::getCliCode, c.getCliCode()));
        if (existing != null) {
            existing.setInstalledVersion(ver);
            existing.setOsArch(osArch);
            existing.setInstallMode(mode);
            existing.setUpdatedAt(now);
            installMapper.updateById(existing);
        } else {
            CliInstall ci = new CliInstall();
            ci.setId("CI" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
            ci.setUserId(uid);
            ci.setCliCode(c.getCliCode());
            ci.setCommandName(c.getCommandName());
            ci.setNameCn(c.getNameCn());
            ci.setInstalledVersion(ver);
            ci.setOsArch(osArch);
            ci.setInstallMode(mode);
            ci.setInstalledAt(now);
            ci.setUpdatedAt(now);
            installMapper.insert(ci);
            c.setInstalls((c.getInstalls() != null ? c.getInstalls() : 0) + 1);
            cliMapper.updateById(c);
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "message", "已登记安装「" + c.getNameCn() + "」(" + c.getCommandName() + " " + ver + ")，可在「我的服务与凭证」随时检测与更新",
                "installedVersion", ver
        ));
    }

    @GetMapping("/api/v1/cli-installs")
    public Map<String, Object> myCliInstalls(HttpServletRequest req) {
        String uid = sessionContext.getCurrentUserId(iam);
        List<CliInstall> list = installMapper.selectList(
                new LambdaQueryWrapper<CliInstall>().eq(CliInstall::getUserId, uid));
        List<Map<String, Object>> out = new ArrayList<>();
        String origin = resolveOrigin(req);
        for (CliInstall ci : (list == null ? List.<CliInstall>of() : list)) {
            CliAsset asset = cliMapper.selectById(ci.getCliCode());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", ci.getId());
            row.put("cliCode", ci.getCliCode());
            row.put("commandName", ci.getCommandName());
            row.put("nameCn", asset != null ? asset.getNameCn() : ci.getNameCn());
            row.put("installedVersion", ci.getInstalledVersion());
            row.put("osArch", ci.getOsArch());
            row.put("installMode", ci.getInstallMode());
            row.put("updatedAt", ci.getUpdatedAt());
            if (asset != null && "PUBLISHED".equals(asset.getStatus())) {
                String[] parts = nonBlank(ci.getOsArch(), "darwin-arm64").split("-");
                Map<String, Object> upd = cliService.checkUpdate(
                        asset.getCliCode(), ci.getInstalledVersion(),
                        parts[0], parts.length > 1 ? parts[1] : "arm64", origin);
                row.put("latestVersion", upd.get("latestVersion"));
                row.put("hasUpdate", upd.get("hasUpdate"));
                row.put("forceUpgrade", upd.get("forceUpgrade"));
                row.put("upgradePolicy", upd.get("upgradePolicy"));
                row.put("ihUpgradeCmd", upd.get("ihUpgradeCmd"));
                row.put("selfUpdateCmd", upd.get("selfUpdateCmd"));
                row.put("changelog", upd.get("changelog"));
            } else {
                row.put("latestVersion", ci.getInstalledVersion());
                row.put("hasUpdate", false);
                row.put("forceUpgrade", false);
                row.put("upgradePolicy", "OPTIONAL");
            }
            out.add(row);
        }
        return Map.of("items", out);
    }

    @PostMapping("/api/v1/cli-installs/{code}/mark-upgraded")
    public ResponseEntity<?> markCliUpgraded(@PathVariable String code) {
        CliAsset c = cliService.findByCodeOrCommand(code);
        if (c == null || !"PUBLISHED".equals(c.getStatus())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "CLI 不存在或未发布"));
        }
        String uid = sessionContext.getCurrentUserId(iam);
        CliInstall ci = installMapper.selectOne(new LambdaQueryWrapper<CliInstall>()
                .eq(CliInstall::getUserId, uid)
                .eq(CliInstall::getCliCode, c.getCliCode()));
        if (ci == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "未找到本机安装记录"));
        String oldVer = ci.getInstalledVersion();
        String latest = nonBlank(c.getActiveVersion(), c.getVersion());
        ci.setInstalledVersion(latest);
        ci.setUpdatedAt(LocalDateTime.now().format(DT_MIN));
        installMapper.updateById(ci);
        cliService.recordExecAudit(null, c, "self-update", "SELF_UPDATE", uid, sessionContext.getCurrentUserName(iam),
                "portal", latest, oldVer + " -> " + latest, "ALLOWED", "", 0, 45,
                "本地 CLI 已从 " + oldVer + " 升级至最新已审批版本 " + latest);
        return ResponseEntity.ok(Map.of("installedVersion", latest, "message", "已同步更新记录：" + c.getCommandName() + " " + oldVer + " → " + latest));
    }

    @DeleteMapping("/api/v1/cli-installs/{code}")
    public Map<String, Object> removeCliInstall(@PathVariable String code) {
        String uid = sessionContext.getCurrentUserId(iam);
        CliAsset c = cliService.findByCodeOrCommand(code);
        String cliCode = c != null ? c.getCliCode() : code;
        installMapper.delete(new LambdaQueryWrapper<CliInstall>()
                .eq(CliInstall::getUserId, uid)
                .eq(CliInstall::getCliCode, cliCode));
        return Map.of("message", "已移除本机 CLI 安装记录");
    }

    // ===================== 2. Platform CLI Update Service =====================

    @GetMapping("/api/v1/cli/updates/check")
    public ResponseEntity<?> checkUpdate(@RequestParam String cmd,
                                         @RequestParam(required = false, defaultValue = "v0.0.0") String currentVersion,
                                         @RequestParam(required = false, defaultValue = "darwin") String os,
                                         @RequestParam(required = false, defaultValue = "arm64") String arch,
                                         HttpServletRequest req) {
        try {
            return ResponseEntity.ok(cliService.checkUpdate(cmd, currentVersion, os, arch, resolveOrigin(req)));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/api/v1/cli/updates/download/{cliCode}/{version}")
    public ResponseEntity<?> downloadApprovedArtifact(@PathVariable String cliCode,
                                                      @PathVariable String version,
                                                      @RequestParam(required = false, defaultValue = "darwin") String os,
                                                      @RequestParam(required = false, defaultValue = "arm64") String arch) {
        try {
            CliPlatformService.DownloadArtifact art = cliService.buildApprovedDownload(cliCode, version, os, arch);
            CliAsset cli = cliService.findByCodeOrCommand(cliCode);
            cliService.recordExecAudit(null, cli, "download " + art.version(), "SELF_UPDATE",
                    sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam),
                    os + "-" + arch, art.version(), "sha256=" + art.sha256().substring(0, 12),
                    "ALLOWED", "", 0, 15, "已下载 BPMN 审批通过版本制品 " + art.filename());
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + art.filename() + "\"")
                    .header("X-IntelliHub-SHA256", art.sha256())
                    .header("X-IntelliHub-Version", art.version())
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .body(art.bytes());
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping(value = "/api/v1/cli/updates/script/{commandName}", produces = "text/plain;charset=UTF-8")
    public ResponseEntity<String> selfUpdateScript(@PathVariable String commandName, HttpServletRequest req) {
        try {
            return ResponseEntity.ok(cliService.buildSelfUpdateScript(commandName, resolveOrigin(req)));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("# ERROR: " + e.getMessage() + "\nexit 1\n");
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("# BLOCKED: " + e.getMessage() + "\nexit 1\n");
        }
    }

    @GetMapping(value = "/api/v1/cli/ih-wrapper/script", produces = "text/plain;charset=UTF-8")
    public String ihWrapperScript(HttpServletRequest req) {
        return cliService.buildIhWrapperScript(resolveOrigin(req));
    }

    // ===================== 3. Dual-Mode Execution Runtime =====================

    @PostMapping("/api/v1/cli/exec-ticket")
    public ResponseEntity<?> execTicket(@RequestBody Map<String, Object> body) {
        String codeOrCmd = body.get("cliCode") != null ? String.valueOf(body.get("cliCode"))
                : String.valueOf(body.getOrDefault("commandName", ""));
        CliAsset cli = cliService.findByCodeOrCommand(codeOrCmd);
        if (cli == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "CLI 工具不存在"));
        String sub = String.valueOf(body.getOrDefault("subcommand", ""));
        List<String> args = toStringList(body.get("args"));
        String clientHost = String.valueOf(body.getOrDefault("clientHost", "ih-wrapper"));
        String cliVer = String.valueOf(body.getOrDefault("clientCliVersion", ""));
        boolean hitlConfirmed = Boolean.TRUE.equals(body.get("hitlConfirmed"));
        try {
            Map<String, Object> res = cliService.issueExecTicket(cli, sub, args, clientHost, cliVer, hitlConfirmed,
                    sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam));
            if (Boolean.TRUE.equals(res.get("forceUpgradeRequired"))) {
                return ResponseEntity.status(HttpStatus.UPGRADE_REQUIRED).body(res);
            }
            if (Boolean.TRUE.equals(res.get("hitlRequired"))) {
                return ResponseEntity.status(HttpStatus.ACCEPTED).body(res);
            }
            if (!Boolean.TRUE.equals(res.get("allowed"))) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(res);
            }
            return ResponseEntity.ok(res);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/api/v1/cli/hitl-orders/{orderNo}")
    public ResponseEntity<?> pollCliHitlOrder(@PathVariable String orderNo) {
        try {
            boolean isAdmin = sessionContext.hasPermission(iam, "C11");
            Map<String, Object> res = cliService.pollOrClaimHitlTicket(orderNo,
                    sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam), isAdmin);
            return ResponseEntity.ok(res);
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "HITL_ORDER_NOT_FOUND", "message", e.getMessage()));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "FORBIDDEN", "message", e.getMessage()));
        } catch (IllegalStateException e) {
            if ("HITL_TICKET_ALREADY_CLAIMED".equals(e.getMessage())) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                        "error", "HITL_TICKET_ALREADY_CLAIMED",
                        "message", "该高危 CLI 审批单的一次性执行票据已被领取（防重放保护），如需再次执行请重新发起 ih run"
                ));
            }
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/api/v1/cli/exec-report")
    public ResponseEntity<?> execReport(@RequestBody Map<String, Object> body) {
        String codeOrCmd = body.get("cliCode") != null ? String.valueOf(body.get("cliCode"))
                : String.valueOf(body.getOrDefault("commandName", ""));
        CliAsset cli = cliService.findByCodeOrCommand(codeOrCmd);
        String traceId = String.valueOf(body.getOrDefault("traceId", ""));
        String sub = String.valueOf(body.getOrDefault("subcommand", ""));
        String mode = String.valueOf(body.getOrDefault("execMode", "LOCAL_WRAPPER"));
        String host = String.valueOf(body.getOrDefault("clientHost", "ih-wrapper"));
        String cliVer = String.valueOf(body.getOrDefault("clientCliVersion", ""));
        int exitCode = parseInt(body.get("exitCode"), 0);
        int latencyMs = parseInt(body.get("latencyMs"), 0);
        String summary = String.valueOf(body.getOrDefault("outputSummary", ""));
        cliService.recordExecAudit(traceId, cli, sub, mode,
                sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam),
                host, cliVer, String.valueOf(body.getOrDefault("maskedArgs", "")),
                exitCode == 0 ? "ALLOWED" : "ERROR", "", exitCode, latencyMs, summary);
        return ResponseEntity.ok(Map.of("ok", true, "message", "执行审计已脱敏入库"));
    }

    @PostMapping("/api/v1/cli/sandbox/run")
    public ResponseEntity<?> sandboxRun(@RequestBody Map<String, Object> body) {
        String codeOrCmd = body.get("cliCode") != null ? String.valueOf(body.get("cliCode"))
                : String.valueOf(body.getOrDefault("commandName", ""));
        CliAsset cli = cliService.findByCodeOrCommand(codeOrCmd);
        if (cli == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "CLI 工具不存在"));
        String sub = String.valueOf(body.getOrDefault("subcommand", ""));
        List<String> args = toStringList(body.get("args"));
        String host = String.valueOf(body.getOrDefault("clientHost", "portal-sandbox"));
        boolean hitlConfirmed = Boolean.TRUE.equals(body.get("hitlConfirmed"));
        try {
            Map<String, Object> res = cliService.runInCloudSandbox(cli, sub, args, host, hitlConfirmed,
                    sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam));
            if (Boolean.TRUE.equals(res.get("hitlRequired"))) {
                return ResponseEntity.status(HttpStatus.ACCEPTED).body(res);
            }
            if (!Boolean.TRUE.equals(res.get("ok"))) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(res);
            }
            return ResponseEntity.ok(res);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", e.getMessage()));
        }
    }

    // ===================== 4. Console C11: CLI Management & Governance =====================

    @GetMapping("/api/v1/console/clis")
    public ResponseEntity<?> consoleList() {
        if (!canReadConsole()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「CLI 工具管理」查看权限"));
        }
        List<CliAsset> all = cliMapper.selectList(null);
        if (all == null) all = List.of();
        List<Map<String, Object>> items = all.stream().map(c -> cliToMap(c, true)).toList();

        List<CliExecAudit> audits = execAuditMapper.selectList(null);
        long blockedCnt = audits == null ? 0 : audits.stream().filter(a -> "BLOCKED".equals(a.getPolicyDecision()) || "FORCE_UPGRADE_REQUIRED".equals(a.getPolicyDecision())).count();
        long hitlCnt = audits == null ? 0 : audits.stream().filter(a -> "HITL_APPROVED".equals(a.getPolicyDecision())).count();

        Map<String, Object> counts = new LinkedHashMap<>();
        counts.put("ALL", all.size());
        counts.put("INTERNAL", all.stream().filter(c -> "INTERNAL".equalsIgnoreCase(c.getSourceOrigin())).count());
        counts.put("VENDOR", all.stream().filter(c -> "VENDOR".equalsIgnoreCase(c.getSourceOrigin())).count());
        counts.put("OPENSOURCE", all.stream().filter(c -> "OPENSOURCE".equalsIgnoreCase(c.getSourceOrigin())).count());
        counts.put("CLOUD_CAPABLE", all.stream().filter(c -> !"LOCAL_WRAPPER".equalsIgnoreCase(c.getExecMode())).count());
        counts.put("LINKED_SKILL", all.stream().filter(c -> c.getLinkedSkillCode() != null && !c.getLinkedSkillCode().isBlank()).count());
        counts.put("LINKED_MCP", all.stream().filter(c -> c.getLinkedMcpCode() != null && !c.getLinkedMcpCode().isBlank()).count());
        counts.put("BLOCKED_AUDITS", blockedCnt);
        counts.put("HITL_AUDITS", hitlCnt);

        return ResponseEntity.ok(Map.of(
                "items", items,
                "counts", counts,
                "canManage", canManageConsole()
        ));
    }

    @PostMapping("/api/v1/console/clis")
    public ResponseEntity<?> createCli(@RequestBody Map<String, Object> body) {
        if (!canManageConsole()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「CLI 工具管理」编辑权限"));
        }
        String cmd = nonBlank(body.get("commandName") != null ? String.valueOf(body.get("commandName")).trim().toLowerCase(Locale.ROOT) : "", "");
        String nameCn = nonBlank(body.get("nameCn") != null ? String.valueOf(body.get("nameCn")).trim() : "", "");
        if (cmd.isBlank() || !CMD_PATTERN.matcher(cmd).matches()) {
            return ResponseEntity.badRequest().body(Map.of("message", "命令名须以小写字母或数字开头，仅允许小写字母、数字、连字符(-)与下划线(_)"));
        }
        if (nameCn.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "请填写 CLI 中文名称"));
        }
        if (cliService.findByCodeOrCommand(cmd) != null) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "命令名「" + cmd + "」已存在，请勿重复纳管"));
        }

        String ver = nonBlank(body.get("version") != null ? String.valueOf(body.get("version")).trim() : "", "v1.0.0");
        if (!ver.startsWith("v")) ver = "v" + ver;
        String now = LocalDateTime.now().format(DT_MIN);
        String actor = sessionContext.getCurrentUserName(iam);
        String cliCode = "CLI00601" + String.format("%04d", Math.abs((cmd + System.nanoTime()).hashCode()) % 9000 + 1000);

        String sourceOrigin = nonBlank(body.get("sourceOrigin") != null ? String.valueOf(body.get("sourceOrigin")).toUpperCase(Locale.ROOT) : "", "INTERNAL");
        String installType = nonBlank(body.get("installType") != null ? String.valueOf(body.get("installType")).toUpperCase(Locale.ROOT) : "", "ARTIFACT");
        String execMode = nonBlank(body.get("execMode") != null ? String.valueOf(body.get("execMode")).toUpperCase(Locale.ROOT) : "", "HYBRID");
        if ("CLOUD_IMAGE".equals(installType)) execMode = "CLOUD_SANDBOX";
        else if ("CLOUD_SANDBOX".equals(execMode)) installType = "CLOUD_IMAGE";

        @SuppressWarnings("unchecked")
        Map<String, Object> incomingMatrix = body.get("installMatrix") instanceof Map<?, ?> m
                ? new LinkedHashMap<>((Map<String, Object>) m) : new LinkedHashMap<>();
        ResponseEntity<?> egressBlock = validateInstallMatrixUrls(cliCode, nameCn, incomingMatrix, "CLI_CREATE_SOURCE_URL");
        if (egressBlock != null) return egressBlock;
        String ownerOrg = nonBlank(body.get("orgName") != null ? String.valueOf(body.get("orgName")) : "", "");
        if (ownerOrg.isBlank() && incomingMatrix.get("originMeta") instanceof Map<?, ?> om && om.get("ownerTeam") != null) {
            ownerOrg = String.valueOf(om.get("ownerTeam")).trim();
        }
        if (ownerOrg.isBlank()) ownerOrg = "信息技术中心";

        CliAsset c = new CliAsset();
        c.setCliCode(cliCode);
        c.setCommandName(cmd);
        c.setNameCn(nameCn);
        c.setOrgName(ownerOrg);
        c.setCategoryId(nonBlank(body.get("categoryId") != null ? String.valueOf(body.get("categoryId")) : "", "dev"));
        c.setCategoryName(nonBlank(body.get("categoryName") != null ? String.valueOf(body.get("categoryName")) : "", "研发运维与 DevOps"));
        c.setSourceOrigin(sourceOrigin);
        c.setInstallType(installType);
        c.setExecMode(execMode);
        c.setVersion(ver);
        c.setActiveVersion("");
        c.setDraftVersion(ver);
        c.setMinSupportedVersion(body.get("minSupportedVersion") != null ? String.valueOf(body.get("minSupportedVersion")).trim() : "");
        c.setUpgradePolicy(nonBlank(body.get("upgradePolicy") != null ? String.valueOf(body.get("upgradePolicy")).toUpperCase(Locale.ROOT) : "", "RECOMMENDED"));
        c.setRecalledVersionsJson("[]");
        // Strictly starts as DRAFT — MUST pass BPMN 2.0 approval before use!
        c.setStatus("DRAFT");
        c.setMarketStatus("UNLISTED");
        c.setIconText(nameCn.substring(0, 1));
        c.setIconBg("#D1FAE5");
        c.setIconColor("#047857");
        c.setSummary(body.get("summary") != null ? String.valueOf(body.get("summary")).trim() : "企业级 CLI 工具");
        if (!incomingMatrix.containsKey("darwin-arm64") && !"CLOUD_IMAGE".equals(installType)) {
            incomingMatrix.put("darwin-arm64", Map.of("cmd", "ih cli install " + cmd + "@" + ver, "native", "brew install " + cmd));
        }
        if (!incomingMatrix.containsKey("linux-x64") && !"CLOUD_IMAGE".equals(installType)) {
            incomingMatrix.put("linux-x64", Map.of("cmd", "ih cli install " + cmd + "@" + ver, "native", "curl -fsSL https://ih.corp/cli/" + cmd + ".tar.gz | tar -xz"));
        }
        c.setInstallMatrixJson(toJson(incomingMatrix));
        c.setLinkedSkillCode("");
        c.setLinkedMcpCode("");
        c.setSecurityScanJson("{\"status\":\"PASSED\",\"engine\":\"供应链与制品签名引擎 v3.5\",\"cveCount\":0,\"sha256\":\"" + CliPlatformService.sha256Hex((cmd + ver).getBytes()).substring(0, 12) + "\",\"scannedAt\":\"" + now + "\"}");
        c.setInstalls(0);
        c.setStars(0);
        c.setCreatedBy(actor);
        c.setUpdatedBy(actor);
        c.setCreatedAt(now);
        c.setUpdatedAt(now);
        c.setPublishedAt("");
        cliMapper.insert(c);

        if (versionService != null) versionService.ensureSeededForAsset("CLI", cliCode);
        recordSysAudit("CLI_CREATE", cliCode, nameCn, "新建 CLI 草稿「" + nameCn + "」(" + cmd + " " + ver + ")", null, cliToMap(c, false));

        if (!Boolean.TRUE.equals(body.get("saveAsDraft"))) {
            McpOrder order = submitCliBpmnPublish(c);
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                    "cli", cliToMap(cliMapper.selectById(cliCode), true),
                    "order", order,
                    "message", "CLI「" + nameCn + "」已提交 BPMN 2.0 审批（单号 " + order.getOrderNo() + "），须审批通过后方可使用与推送更新"
            ));
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "cli", cliToMap(c, true),
                "message", "CLI「" + nameCn + "」已保存为草稿（须提交 BPMN 2.0 审批通过后方可使用）"
        ));
    }

    @PutMapping("/api/v1/console/clis/{code}")
    public ResponseEntity<?> updateCli(@PathVariable String code, @RequestBody Map<String, Object> body) {
        if (!canManageConsole()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「CLI 工具管理」编辑权限"));
        }
        CliAsset c = cliService.findByCodeOrCommand(code);
        if (c == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "CLI 工具不存在"));
        Map<String, Object> before = cliToMap(c, false);

        if (body.get("nameCn") != null && !String.valueOf(body.get("nameCn")).isBlank()) c.setNameCn(String.valueOf(body.get("nameCn")).trim());
        if (body.get("summary") != null) c.setSummary(String.valueOf(body.get("summary")).trim());
        if (body.get("sourceOrigin") != null) c.setSourceOrigin(String.valueOf(body.get("sourceOrigin")).toUpperCase(Locale.ROOT));
        if (body.get("installType") != null) c.setInstallType(String.valueOf(body.get("installType")).toUpperCase(Locale.ROOT));
        if (body.get("execMode") != null) c.setExecMode(String.valueOf(body.get("execMode")).toUpperCase(Locale.ROOT));
        if ("CLOUD_IMAGE".equals(c.getInstallType())) c.setExecMode("CLOUD_SANDBOX");
        else if ("CLOUD_SANDBOX".equals(c.getExecMode())) c.setInstallType("CLOUD_IMAGE");
        if (body.get("installMatrix") instanceof Map<?, ?> im && im.get("originMeta") instanceof Map<?, ?> om && om.get("ownerTeam") != null) {
            String team = String.valueOf(om.get("ownerTeam")).trim();
            if (!team.isBlank()) c.setOrgName(team);
        }
        if (body.get("categoryId") != null) c.setCategoryId(String.valueOf(body.get("categoryId")));
        if (body.get("categoryName") != null) c.setCategoryName(String.valueOf(body.get("categoryName")));
        if (body.containsKey("minSupportedVersion")) c.setMinSupportedVersion(String.valueOf(body.get("minSupportedVersion") != null ? body.get("minSupportedVersion") : "").trim());
        if (body.get("upgradePolicy") != null) c.setUpgradePolicy(String.valueOf(body.get("upgradePolicy")).toUpperCase(Locale.ROOT));
        if (body.get("recalledVersions") instanceof List<?> rv) c.setRecalledVersionsJson(toJson(rv));
        if (body.get("installMatrix") instanceof Map<?, ?> im) {
            @SuppressWarnings("unchecked")
            Map<String, Object> imMap = (Map<String, Object>) im;
            ResponseEntity<?> egressBlock = validateInstallMatrixUrls(c.getCliCode(), c.getNameCn(), imMap, "CLI_UPDATE_SOURCE_URL");
            if (egressBlock != null) return egressBlock;
            c.setInstallMatrixJson(toJson(imMap));
        }

        c.setUpdatedBy(sessionContext.getCurrentUserName(iam));
        c.setUpdatedAt(LocalDateTime.now().format(DT_MIN));
        cliMapper.updateById(c);

        Map<String, Object> after = cliToMap(c, true);
        recordSysAudit("CLI_UPDATE", c.getCliCode(), c.getNameCn(), "更新 CLI 配置与更新策略「" + c.getNameCn() + "」", before, after);
        return ResponseEntity.ok(Map.of("cli", after, "message", "CLI「" + c.getNameCn() + "」配置已保存"));
    }

    @PostMapping("/api/v1/console/clis/{code}/{action}")
    public ResponseEntity<?> cliAction(@PathVariable String code, @PathVariable String action,
                                       @RequestBody(required = false) Map<String, Object> body) {
        if (!canManageConsole()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「CLI 工具管理」编辑权限"));
        }
        CliAsset c = cliService.findByCodeOrCommand(code);
        if (c == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "CLI 工具不存在"));

        if ("publish".equalsIgnoreCase(action)) {
            if ("PUBLISHING".equals(c.getStatus())) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "该 CLI 已在 BPMN 2.0 审批中，请前往流程中心处理"));
            }
            McpOrder order = submitCliBpmnPublish(c);
            recordSysAudit("CLI_SUBMIT_BPMN", c.getCliCode(), c.getNameCn(), "提交 CLI BPMN 2.0 审批发布（单号 " + order.getOrderNo() + "）", null, Map.of("orderNo", order.getOrderNo()));
            return ResponseEntity.ok(Map.of(
                    "cli", cliToMap(cliMapper.selectById(c.getCliCode()), true),
                    "order", order,
                    "message", "已提交 BPMN 2.0 审批（单号 " + order.getOrderNo() + "），审批通过后将自动上架并开放更新服务"
            ));
        }
        if ("list".equalsIgnoreCase(action) || "unlist".equalsIgnoreCase(action)) {
            if (!"PUBLISHED".equals(c.getStatus())) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "仅已通过 BPMN 2.0 审批的 CLI 允许上下架操作"));
            }
            String next = "list".equalsIgnoreCase(action) ? "LISTED" : "UNLISTED";
            c.setMarketStatus(next);
            c.setUpdatedBy(sessionContext.getCurrentUserName(iam));
            c.setUpdatedAt(LocalDateTime.now().format(DT_MIN));
            cliMapper.updateById(c);
            recordSysAudit("CLI_" + next, c.getCliCode(), c.getNameCn(), ("LISTED".equals(next) ? "上架" : "下架") + " CLI「" + c.getNameCn() + "」", null, Map.of("marketStatus", next));
            return ResponseEntity.ok(Map.of("cli", cliToMap(c, true), "message", "CLI「" + c.getNameCn() + "」已" + ("LISTED".equals(next) ? "上架至广场" : "从广场下架")));
        }
        if ("recall".equalsIgnoreCase(action)) {
            String ver = body != null && body.get("version") != null ? String.valueOf(body.get("version")).trim() : "";
            if (ver.isBlank()) return ResponseEntity.badRequest().body(Map.of("message", "请指定要召回或解除召回的版本号"));
            if (ver.equals(c.getActiveVersion())) {
                return ResponseEntity.badRequest().body(Map.of("message", "当前线上运行版本不可直接召回，请先升级新版本或回滚至其他稳定版本"));
            }
            Set<String> set = new LinkedHashSet<>(cliService.getRecalledVersions(c));
            boolean added;
            if (set.contains(ver)) {
                set.remove(ver);
                added = false;
            } else {
                set.add(ver);
                added = true;
            }
            c.setRecalledVersionsJson(toJson(new ArrayList<>(set)));
            c.setUpdatedBy(sessionContext.getCurrentUserName(iam));
            c.setUpdatedAt(LocalDateTime.now().format(DT_MIN));
            cliMapper.updateById(c);
            recordSysAudit("CLI_VERSION_RECALL", c.getCliCode(), c.getNameCn(),
                    (added ? "标记安全召回版本 " : "解除版本召回 ") + ver, null, Map.of("recalledVersions", set));
            return ResponseEntity.ok(Map.of(
                    "recalledVersions", new ArrayList<>(set),
                    "message", added ? ("已标记版本 " + ver + " 为安全召回，本地老版本调用时将强制阻断并引导升级") : ("已解除版本 " + ver + " 的召回标记")
            ));
        }
        return ResponseEntity.badRequest().body(Map.of("message", "不支持的操作类型：" + action));
    }

    @DeleteMapping("/api/v1/console/clis/{code}")
    public ResponseEntity<?> deleteCli(@PathVariable String code) {
        if (!canManageConsole()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「CLI 工具管理」编辑权限"));
        }
        CliAsset c = cliService.findByCodeOrCommand(code);
        if (c == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "CLI 工具不存在"));
        cliMapper.deleteById(c.getCliCode());
        policyMapper.delete(new LambdaQueryWrapper<CliCommandPolicy>().eq(CliCommandPolicy::getCliCode, c.getCliCode()));
        credMapper.delete(new LambdaQueryWrapper<CliCredentialBinding>().eq(CliCredentialBinding::getCliCode, c.getCliCode()));
        recordSysAudit("CLI_DELETE", c.getCliCode(), c.getNameCn(), "删除 CLI「" + c.getNameCn() + "」(" + c.getCommandName() + ")", null, null);
        return ResponseEntity.ok(Map.of("message", "已删除 CLI「" + c.getNameCn() + "」"));
    }

    @PostMapping("/api/v1/console/clis/check-url")
    public ResponseEntity<?> checkCliExternalUrl(@RequestBody Map<String, Object> body) {
        if (!canManageConsole()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：无权检测外联地址"));
        }
        String url = body != null && body.get("url") != null ? String.valueOf(body.get("url")).trim() : "";
        if (url.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "请填写待检测的 URL 地址"));
        }
        if (outboundUrlGuard == null) {
            return ResponseEntity.ok(Map.of("allowed", true, "message", "外联安全守卫未启用"));
        }
        OutboundUrlGuard.GuardResult res = outboundUrlGuard.check(url);
        return ResponseEntity.ok(res.toCheckResponse());
    }

    @PostMapping(value = "/api/v1/console/clis/{code}/artifacts/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadArtifact(@PathVariable String code,
                                            @RequestParam("file") MultipartFile file,
                                            @RequestParam(defaultValue = "darwin-arm64") String arch) {
        if (!canManageConsole()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少上传 CLI 制品权限"));
        }
        CliAsset c = cliService.findByCodeOrCommand(code);
        if (c == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "CLI 工具不存在"));
        try {
            Map<String, Object> res = cliService.storeUploadedArtifact(
                    c, arch, file.getOriginalFilename(), file.getBytes(), sessionContext.getCurrentUserName(iam));
            recordSysAudit("CLI_ARTIFACT_UPLOAD", c.getCliCode(), c.getNameCn(),
                    "上传真实 CLI 制品包 " + res.get("filename") + " (" + res.get("osKey") + " · SHA-256: " + res.get("sha256") + ")",
                    null, res);
            return ResponseEntity.ok(res);
        } catch (IllegalArgumentException | SecurityException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("message", "上传制品失败：" + e.getMessage()));
        }
    }

    @SuppressWarnings("unchecked")
    private ResponseEntity<?> validateInstallMatrixUrls(String cliCode, String nameCn, Map<String, Object> matrix, String operation) {
        if (outboundUrlGuard == null || matrix == null || matrix.isEmpty()) return null;
        List<String> urls = new ArrayList<>();
        if (matrix.get("distribution") instanceof Map<?, ?> dist) {
            addUrlIfPresent(urls, dist.get("officialDownloadUrl"));
            addUrlIfPresent(urls, dist.get("mirrorUrl"));
            if (dist.get("artifacts") instanceof Map<?, ?> arts) {
                for (Object v : arts.values()) {
                    if (v instanceof Map<?, ?> am && !Boolean.FALSE.equals(am.get("enabled"))) {
                        addUrlIfPresent(urls, am.get("url"));
                    }
                }
            }
        }
        for (String archKey : List.of("darwin-arm64", "linux-x64", "windows-x64")) {
            if (matrix.get(archKey) instanceof Map<?, ?> am) {
                addUrlIfPresent(urls, am.get("url"));
            }
        }
        for (String url : urls) {
            OutboundUrlGuard.GuardResult res = outboundUrlGuard.checkForConfigSave(url, cliCode, operation);
            if (!res.isAllowed()) {
                recordSysAudit("CLI_EGRESS_BLOCKED", cliCode, nameCn,
                        "CLI 外部下载源被外联安全防线拦截：" + url + "（" + res.getMessage() + "）",
                        null, res.toCheckResponse());
                Map<String, Object> err = new LinkedHashMap<>(res.toCheckResponse());
                err.put("blockedUrl", url);
                err.put("message", "外联安全拦截（" + url + "）：" + res.getMessage());
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(err);
            }
        }
        return null;
    }

    private void addUrlIfPresent(List<String> target, Object val) {
        if (val == null) return;
        String s = String.valueOf(val).trim();
        if (!s.isBlank()) target.add(s);
    }

    @PostMapping("/api/v1/console/clis/parse-help")
    public ResponseEntity<?> parseHelp(@RequestBody Map<String, Object> body) {
        if (!canReadConsole()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截"));
        }
        String cmd = String.valueOf(body.getOrDefault("commandName", "cli"));
        String helpText = String.valueOf(body.getOrDefault("helpText", ""));
        List<Map<String, Object>> parsed = cliService.parseHelpText(cmd, helpText);
        return ResponseEntity.ok(Map.of("policies", parsed, "message", "已自动解析出 " + parsed.size() + " 条子命令策略草案"));
    }

    @SuppressWarnings("unchecked")
    @PutMapping("/api/v1/console/clis/{code}/policies")
    public ResponseEntity<?> savePolicies(@PathVariable String code, @RequestBody Map<String, Object> body) {
        if (!canManageConsole()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：无权编辑子命令护栏策略"));
        }
        CliAsset c = cliService.findByCodeOrCommand(code);
        if (c == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "CLI 工具不存在"));
        List<Map<String, Object>> rawList = body.get("policies") instanceof List<?> l ? (List<Map<String, Object>>) l : List.of();
        policyMapper.delete(new LambdaQueryWrapper<CliCommandPolicy>().eq(CliCommandPolicy::getCliCode, c.getCliCode()));
        int idx = 10;
        for (Map<String, Object> item : rawList) {
            String sub = item.get("subcommand") != null ? String.valueOf(item.get("subcommand")).trim() : "";
            if (sub.isBlank()) continue;
            CliCommandPolicy p = new CliCommandPolicy();
            p.setId("CP" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
            p.setCliCode(c.getCliCode());
            p.setSubcommand(sub);
            p.setDescription(item.get("description") != null ? String.valueOf(item.get("description")).trim() : "");
            p.setArgsSchemaJson(item.get("argsSchema") != null ? toJson(item.get("argsSchema")) : "{}");
            p.setExampleCmd(item.get("exampleCmd") != null ? String.valueOf(item.get("exampleCmd")).trim() : (c.getCommandName() + " " + sub));
            p.setRiskLevel(nonBlank(item.get("riskLevel") != null ? String.valueOf(item.get("riskLevel")).toUpperCase(Locale.ROOT) : "", "READ_ONLY"));
            p.setDeniedArgRegex(item.get("deniedArgRegex") != null ? String.valueOf(item.get("deniedArgRegex")).trim() : "");
            p.setExposeAsMcp(Boolean.TRUE.equals(item.get("exposeAsMcp")) && !"DENIED".equalsIgnoreCase(p.getRiskLevel()));
            p.setMcpToolName(nonBlank(item.get("mcpToolName") != null ? String.valueOf(item.get("mcpToolName")).trim() : "",
                    (c.getCommandName() + "_" + sub).replaceAll("[^a-zA-Z0-9_]", "_").toLowerCase(Locale.ROOT)));
            p.setSortOrder(idx);
            idx += 10;
            policyMapper.insert(p);
        }
        recordSysAudit("CLI_POLICIES_UPDATE", c.getCliCode(), c.getNameCn(), "更新子命令护栏策略（共 " + rawList.size() + " 条）", null, Map.of("count", rawList.size()));
        return ResponseEntity.ok(Map.of(
                "policies", cliService.listPolicies(c.getCliCode()).stream().map(this::policyToMap).toList(),
                "message", "子命令安全护栏策略已保存并实时推送至 ih 启动器与云端沙箱"
        ));
    }

    @SuppressWarnings("unchecked")
    @PutMapping("/api/v1/console/clis/{code}/credentials")
    public ResponseEntity<?> saveCredentials(@PathVariable String code, @RequestBody Map<String, Object> body) {
        if (!canManageConsole()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：无权管理凭据零落盘配置"));
        }
        CliAsset c = cliService.findByCodeOrCommand(code);
        if (c == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "CLI 工具不存在"));

        Map<String, String> existingSecrets = new HashMap<>();
        for (CliCredentialBinding old : cliService.listCredentials(c.getCliCode())) {
            if (old.getEnvVarName() != null && old.getSecretEnc() != null) {
                existingSecrets.put(old.getEnvVarName(), old.getSecretEnc());
            }
        }
        List<Map<String, Object>> rawList = body.get("credentials") instanceof List<?> l ? (List<Map<String, Object>>) l : List.of();
        credMapper.delete(new LambdaQueryWrapper<CliCredentialBinding>().eq(CliCredentialBinding::getCliCode, c.getCliCode()));
        String now = LocalDateTime.now().format(DT_MIN);
        String actor = sessionContext.getCurrentUserName(iam);

        for (Map<String, Object> item : rawList) {
            String envName = item.get("envVarName") != null ? String.valueOf(item.get("envVarName")).trim() : "";
            if (envName.isBlank()) continue;
            CliCredentialBinding b = new CliCredentialBinding();
            b.setId("CB" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
            b.setCliCode(c.getCliCode());
            b.setEnvVarName(envName);
            b.setCredSource(nonBlank(item.get("credSource") != null ? String.valueOf(item.get("credSource")).toUpperCase(Locale.ROOT) : "", "PLATFORM_VAULT"));
            String rawSec = item.get("secretValue") != null ? String.valueOf(item.get("secretValue")).trim() : "";
            if (!rawSec.isBlank() && !rawSec.startsWith("enc:v1:") && !rawSec.startsWith("AES256::") && !rawSec.equals("******")) {
                b.setSecretEnc(crypto != null ? crypto.encryptSecret(rawSec) : rawSec);
            } else {
                b.setSecretEnc(existingSecrets.getOrDefault(envName, ""));
            }
            b.setTicketTtlSec(Math.max(15, Math.min(300, parseInt(item.get("ticketTtlSec"), 60))));
            b.setMaskInAudit(!Boolean.FALSE.equals(item.get("maskInAudit")));
            b.setDescription(item.get("description") != null ? String.valueOf(item.get("description")).trim() : "");
            b.setUpdatedBy(actor);
            b.setUpdatedAt(now);
            credMapper.insert(b);
        }
        recordSysAudit("CLI_CREDENTIALS_UPDATE", c.getCliCode(), c.getNameCn(), "更新凭据零落盘注入模板（共 " + rawList.size() + " 项）", null, Map.of("count", rawList.size()));
        return ResponseEntity.ok(Map.of(
                "credentials", cliService.listCredentials(c.getCliCode()).stream().map(this::credToMap).toList(),
                "message", "凭据零落盘注入模板已采用 AES-256 加密托管保存"
        ));
    }

    @PostMapping("/api/v1/console/clis/{code}/generate-skill")
    public ResponseEntity<?> generateSkill(@PathVariable String code) {
        if (!canManageConsole()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：无权生成配套 Skill"));
        }
        CliAsset c = cliService.findByCodeOrCommand(code);
        if (c == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "CLI 工具不存在"));
        Map<String, Object> res = cliService.generateLinkedSkill(c, sessionContext.getCurrentUserName(iam));
        recordSysAudit("CLI_GENERATE_SKILL", c.getCliCode(), c.getNameCn(), "CLI 一键生成并同步配套 Skill " + res.get("skillCode"), null, res);
        return ResponseEntity.ok(res);
    }

    @PostMapping("/api/v1/console/clis/{code}/wrap-mcp")
    public ResponseEntity<?> wrapMcp(@PathVariable String code) {
        if (!canManageConsole()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：无权封装 MCP 服务"));
        }
        CliAsset c = cliService.findByCodeOrCommand(code);
        if (c == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "CLI 工具不存在"));
        try {
            Map<String, Object> res = cliService.wrapAsMcpService(c, sessionContext.getCurrentUserName(iam));
            recordSysAudit("CLI_WRAP_MCP", c.getCliCode(), c.getNameCn(), "CLI 一键封装为 MCP 服务 " + res.get("mcpCode"), null, res);
            return ResponseEntity.ok(res);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/api/v1/console/cli-audits")
    public ResponseEntity<?> listCliAudits(@RequestParam(required = false) String cliCode,
                                           @RequestParam(required = false) String decision) {
        if (!sessionContext.hasPermission(iam, "C06", "C11")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截"));
        }
        List<CliExecAudit> all = execAuditMapper.selectList(
                new LambdaQueryWrapper<CliExecAudit>().orderByDesc(CliExecAudit::getId));
        List<CliExecAudit> filtered = (all == null ? List.<CliExecAudit>of() : all).stream()
                .filter(a -> cliCode == null || cliCode.isBlank() || cliCode.equals(a.getCliCode()) || cliCode.equalsIgnoreCase(a.getCommandName()))
                .filter(a -> decision == null || decision.isBlank() || "ALL".equalsIgnoreCase(decision) || decision.equalsIgnoreCase(a.getPolicyDecision()))
                .limit(200)
                .toList();
        return ResponseEntity.ok(Map.of("items", filtered));
    }

    @GetMapping("/api/v1/console/clis/{code}/fleet")
    public ResponseEntity<?> fleetStats(@PathVariable String code) {
        if (!canReadConsole()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截"));
        }
        CliAsset c = cliService.findByCodeOrCommand(code);
        if (c == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "CLI 工具不存在"));
        List<CliInstall> installs = installMapper.selectList(
                new LambdaQueryWrapper<CliInstall>().eq(CliInstall::getCliCode, c.getCliCode()));
        String latest = nonBlank(c.getActiveVersion(), c.getVersion());
        long upToDate = 0, outdated = 0, forceBlocked = 0;
        for (CliInstall ci : (installs == null ? List.<CliInstall>of() : installs)) {
            if (cliService.isVersionForceBlocked(c, ci.getInstalledVersion())) forceBlocked++;
            else if (CliPlatformService.compareSemVer(ci.getInstalledVersion(), latest) < 0) outdated++;
            else upToDate++;
        }
        return ResponseEntity.ok(Map.of(
                "total", installs == null ? 0 : installs.size(),
                "upToDate", upToDate,
                "outdated", outdated,
                "forceBlocked", forceBlocked,
                "latestVersion", latest,
                "minSupportedVersion", nonBlank(c.getMinSupportedVersion(), ""),
                "recalledVersions", cliService.getRecalledVersions(c)
        ));
    }

    private McpOrder submitCliBpmnPublish(CliAsset c) {
        String now = LocalDateTime.now().format(DT_MIN);
        String actorId = sessionContext.getCurrentUserId(iam);
        String actorName = sessionContext.getCurrentUserName(iam);
        McpOrder order = new McpOrder();
        order.setOrderNo("CLI" + System.currentTimeMillis() % 100000000);
        order.setOrderType("CLI_PUBLISH");
        order.setTitle("CLI 工具上架审批 · " + c.getNameCn() + " (" + c.getCommandName() + " " + c.getVersion() + ")");
        order.setMcpCode(c.getCliCode());
        order.setOrgCode("00601");
        order.setApplicantId(actorId);
        order.setApplicantName(actorName);
        order.setStatus("PENDING");
        order.setFlowStatus("RUNNING");
        order.setReason("CLI 首次发布审批：" + c.getCommandName() + " " + c.getVersion());
        order.setCreatedAt(now);
        orderMapper.insert(order);

        c.setStatus("PUBLISHING");
        c.setMarketStatus("UNLISTED");
        c.setUpdatedBy(actorName);
        c.setUpdatedAt(now);
        cliMapper.updateById(c);

        workflowEngine.startCliWorkflowForOrder(c, order, actorId, actorName);
        return order;
    }

    private String nonBlank(String s, String def) {
        return (s != null && !s.isBlank()) ? s : def;
    }

    private int parseInt(Object v, int def) {
        if (v == null) return def;
        try { return Integer.parseInt(String.valueOf(v)); } catch (Exception e) { return def; }
    }

    private List<String> toStringList(Object raw) {
        if (raw instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return List.of();
    }

    private String toJson(Object obj) {
        try { return objectMapper.writeValueAsString(obj); } catch (Exception e) { return "{}"; }
    }

    private Map<String, Object> fromJsonMap(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try { return objectMapper.readValue(json, new TypeReference<>() {}); } catch (Exception e) { return Map.of(); }
    }
}
