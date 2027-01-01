package com.corp.mcp;

import com.corp.mcp.entity.*;
import com.corp.mcp.mapper.*;
import com.corp.mcp.service.CliPlatformService;
import com.corp.mcp.service.CryptoService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for CliPlatformService:
 * - Mandatory BPMN 2.0 release gate (unapproved DRAFT/PUBLISHING CLI blocked for updates, downloads & execution)
 * - SemVer update check, recalled version force upgrade, SHA-256 verified artifact download & self-update script
 * - Anti-shell-injection, DENIED subcommand block, arg regex block, HIGH_RISK HITL confirmation
 * - Zero-disk credential ticket issuance (AES-256 decrypt to ephemeral memory env) & cloud sandbox execution
 * - --help auto-parser, CLI -> Skill generation & CLI -> MCP wrapping
 */
class CliPlatformTests {

    private Map<String, CliAsset> cliDb;
    private List<CliCommandPolicy> policyDb;
    private List<CliCredentialBinding> credDb;
    private List<CliExecAudit> auditDb;
    private Map<String, AssetVersion> verDb;
    private Map<String, SkillAsset> skillDb;
    private Map<String, McpService> mcpDb;
    private CliPlatformService service;
    private CryptoService crypto;

    @BeforeEach
    void setUp() {
        cliDb = new LinkedHashMap<>();
        policyDb = new ArrayList<>();
        credDb = new ArrayList<>();
        auditDb = new ArrayList<>();
        verDb = new LinkedHashMap<>();
        skillDb = new LinkedHashMap<>();
        mcpDb = new LinkedHashMap<>();
        crypto = new CryptoService();

        CliAsset crm = new CliAsset();
        crm.setCliCode("CLI006010001");
        crm.setCommandName("crm-cli");
        crm.setNameCn("企业客户中心业务 CLI");
        crm.setExecMode("HYBRID");
        crm.setVersion("v2.4.0");
        crm.setActiveVersion("v2.4.0");
        crm.setMinSupportedVersion("v2.3.0");
        crm.setUpgradePolicy("RECOMMENDED");
        crm.setRecalledVersionsJson("[\"v2.1.0\"]");
        crm.setStatus("PUBLISHED");
        crm.setMarketStatus("LISTED");
        crm.setPublishedAt("2026-12-30 10:15");
        cliDb.put(crm.getCliCode(), crm);

        CliAsset draftCli = new CliAsset();
        draftCli.setCliCode("CLI006019999");
        draftCli.setCommandName("unapproved-cli");
        draftCli.setNameCn("未审批草稿 CLI");
        draftCli.setExecMode("HYBRID");
        draftCli.setVersion("v1.0.0");
        draftCli.setStatus("DRAFT");
        draftCli.setMarketStatus("UNLISTED");
        cliDb.put(draftCli.getCliCode(), draftCli);

        CliCommandPolicy p1 = new CliCommandPolicy();
        p1.setId("P1"); p1.setCliCode("CLI006010001"); p1.setSubcommand("customer get");
        p1.setDescription("查询客户档案"); p1.setRiskLevel("READ_ONLY"); p1.setExposeAsMcp(true); p1.setMcpToolName("crm_customer_get");
        CliCommandPolicy p2 = new CliCommandPolicy();
        p2.setId("P2"); p2.setCliCode("CLI006010001"); p2.setSubcommand("order refund");
        p2.setDescription("订单退费"); p2.setRiskLevel("HIGH_RISK"); p2.setDeniedArgRegex("--skip-audit|--force"); p2.setExposeAsMcp(true); p2.setMcpToolName("crm_order_refund");
        CliCommandPolicy p3 = new CliCommandPolicy();
        p3.setId("P3"); p3.setCliCode("CLI006010001"); p3.setSubcommand("customer purge");
        p3.setDescription("清空客户数据"); p3.setRiskLevel("DENIED"); p3.setDeniedArgRegex(".*"); p3.setExposeAsMcp(false);
        policyDb.addAll(List.of(p1, p2, p3));

        CliCredentialBinding cb = new CliCredentialBinding();
        cb.setId("CB1"); cb.setCliCode("CLI006010001"); cb.setEnvVarName("CRM_API_TOKEN");
        cb.setCredSource("PLATFORM_VAULT"); cb.setSecretEnc(crypto.encryptSecret("super_secret_crm_token")); cb.setTicketTtlSec(60);
        credDb.add(cb);

        AssetVersion vDraft = new AssetVersion();
        vDraft.setId("V250"); vDraft.setAssetType("CLI"); vDraft.setAssetCode("CLI006010001");
        vDraft.setVersion("v2.5.0"); vDraft.setStatus("PUBLISHING");
        verDb.put("v2.5.0", vDraft);

        CliAssetMapper cliMapper = proxy(CliAssetMapper.class, (m, a) -> switch (m) {
            case "selectById" -> cliDb.get(String.valueOf(a[0]));
            case "selectList" -> new ArrayList<>(cliDb.values());
            case "updateById", "insert" -> { CliAsset c = (CliAsset) a[0]; cliDb.put(c.getCliCode(), c); yield 1; }
            default -> null;
        });
        CliCommandPolicyMapper policyMapper = proxy(CliCommandPolicyMapper.class, (m, a) -> "selectList".equals(m) ? new ArrayList<>(policyDb) : 1);
        CliCredentialBindingMapper credMapper = proxy(CliCredentialBindingMapper.class, (m, a) -> "selectList".equals(m) ? new ArrayList<>(credDb) : 1);
        CliExecAuditMapper auditMapper = proxy(CliExecAuditMapper.class, (m, a) -> {
            if ("insert".equals(m)) { auditDb.add((CliExecAudit) a[0]); return 1; }
            return auditDb;
        });
        AssetVersionMapper verMapper = proxy(AssetVersionMapper.class, (m, a) -> {
            if ("selectOne".equals(m)) {
                // Return publishing draft only when checking v2.5.0 in test
                return null;
            }
            return new ArrayList<>(verDb.values());
        });
        SkillAssetMapper skillMapper = proxy(SkillAssetMapper.class, (m, a) -> switch (m) {
            case "selectById" -> skillDb.get(String.valueOf(a[0]));
            case "insert", "updateById" -> { SkillAsset s = (SkillAsset) a[0]; skillDb.put(s.getSkillCode(), s); yield 1; }
            default -> null;
        });
        McpServiceMapper mcpMapper = proxy(McpServiceMapper.class, (m, a) -> switch (m) {
            case "selectById" -> mcpDb.get(String.valueOf(a[0]));
            case "insert", "updateById" -> { McpService ms = (McpService) a[0]; mcpDb.put(ms.getMcpCode(), ms); yield 1; }
            default -> null;
        });

        service = new CliPlatformService(cliMapper, policyMapper, credMapper, auditMapper, null, verMapper, skillMapper, mcpMapper, crypto, new ObjectMapper());
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> iface, java.util.function.BiFunction<String, Object[], Object> fn) {
        return (T) Proxy.newProxyInstance(iface.getClassLoader(), new Class<?>[]{iface}, (p, m, a) -> fn.apply(m.getName(), a));
    }

    @Test
    void enforcesBpmnApprovalBeforeUpdateDownloadAndExecution() {
        assertThrows(SecurityException.class, () -> service.checkUpdate("unapproved-cli", "v0.9.0", "darwin", "arm64", "http://127.0.0.1:8080"));
        assertThrows(SecurityException.class, () -> service.buildApprovedDownload("unapproved-cli", "v1.0.0", "darwin", "arm64"));
        assertThrows(SecurityException.class, () -> service.buildSelfUpdateScript("unapproved-cli", "http://127.0.0.1:8080"));

        CliAsset draft = cliDb.get("CLI006019999");
        Map<String, Object> ticket = service.issueExecTicket(draft, "status", List.of(), "workbuddy", "v1.0.0", false, "u_admin", "管理员");
        assertEquals(Boolean.FALSE, ticket.get("allowed"));
        assertTrue(String.valueOf(ticket.get("message")).contains("BPMN 2.0"));
    }

    @Test
    void updateServiceDetectsOutdatedAndRecalledVersionsAndGeneratesVerifiedScript() {
        Map<String, Object> oldCheck = service.checkUpdate("crm-cli", "v2.3.0", "darwin", "arm64", "http://127.0.0.1:8080");
        assertEquals(Boolean.TRUE, oldCheck.get("hasUpdate"));
        assertEquals(Boolean.FALSE, oldCheck.get("forceUpgrade"));
        assertEquals("v2.4.0", oldCheck.get("latestVersion"));

        Map<String, Object> recalledCheck = service.checkUpdate("crm-cli", "v2.1.0", "darwin", "arm64", "http://127.0.0.1:8080");
        assertEquals(Boolean.TRUE, recalledCheck.get("hasUpdate"));
        assertEquals(Boolean.TRUE, recalledCheck.get("forceUpgrade"));
        assertEquals("FORCE", recalledCheck.get("upgradePolicy"));

        Map<String, Object> latestCheck = service.checkUpdate("crm-cli", "v2.4.0", "darwin", "arm64", "http://127.0.0.1:8080");
        assertEquals(Boolean.FALSE, latestCheck.get("hasUpdate"));

        // Recalled version download is strictly blocked
        assertThrows(SecurityException.class, () -> service.buildApprovedDownload("crm-cli", "v2.1.0", "darwin", "arm64"));

        // Approved v2.4.0 download succeeds with SHA-256
        CliPlatformService.DownloadArtifact dl = service.buildApprovedDownload("crm-cli", "v2.4.0", "darwin", "arm64");
        assertEquals("v2.4.0", dl.version());
        assertEquals(64, dl.sha256().length());

        String script = service.buildSelfUpdateScript("crm-cli", "http://127.0.0.1:8080");
        assertTrue(script.contains("X-IntelliHub-SHA256"));
        assertTrue(script.contains("rolling back previous version"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void guardrailsBlockShellInjectionDeniedRegexAndForceUpgradeAndRequireHitl() {
        CliAsset crm = cliDb.get("CLI006010001");

        // 1. Shell injection blocked
        Map<String, Object> inj = service.runInCloudSandbox(crm, "customer get", List.of("--phone", "138;rm -rf /"), "playground", false, "u_admin", "管理员");
        assertEquals(Boolean.FALSE, inj.get("ok"));
        assertTrue(String.valueOf(inj.get("message")).contains("防注入"));

        // 2. DENIED subcommand blocked
        Map<String, Object> denied = service.runInCloudSandbox(crm, "customer purge", List.of("--all"), "playground", false, "u_admin", "管理员");
        assertEquals(Boolean.FALSE, denied.get("ok"));
        assertTrue(String.valueOf(denied.get("message")).contains("红线"));

        // 3. Regex arg block
        Map<String, Object> regex = service.runInCloudSandbox(crm, "order refund", List.of("--force"), "playground", true, "u_admin", "管理员");
        assertEquals(Boolean.FALSE, regex.get("ok"));
        assertTrue(String.valueOf(regex.get("message")).contains("参数防线"));

        // 4. HIGH_RISK requires HITL before execution, succeeds after confirmation
        Map<String, Object> hitlChallenge = service.runInCloudSandbox(crm, "order refund", List.of("--orderId", "ORD1"), "playground", false, "u_admin", "管理员");
        assertEquals(Boolean.FALSE, hitlChallenge.get("ok"));
        assertEquals(Boolean.TRUE, hitlChallenge.get("hitlRequired"));

        Map<String, Object> hitlOk = service.runInCloudSandbox(crm, "order refund", List.of("--orderId", "ORD1"), "playground", true, "u_admin", "管理员");
        assertEquals(Boolean.TRUE, hitlOk.get("ok"));
        assertEquals("HITL_APPROVED", hitlOk.get("decision"));

        // 5. Local recalled v2.1.0 blocked with forceUpgradeRequired
        Map<String, Object> forceBlk = service.issueExecTicket(crm, "customer get", List.of("--phone", "138"), "workbuddy", "v2.1.0", false, "u_admin", "管理员");
        assertEquals(Boolean.FALSE, forceBlk.get("allowed"));
        assertEquals(Boolean.TRUE, forceBlk.get("forceUpgradeRequired"));

        // 6. Valid local ticket decrypts AES-256 vault secret into ephemeral memory env
        Map<String, Object> okTicket = service.issueExecTicket(crm, "customer get", List.of("--phone", "138"), "workbuddy", "v2.4.0", false, "u_admin", "管理员");
        assertEquals(Boolean.TRUE, okTicket.get("allowed"));
        Map<String, String> env = (Map<String, String>) okTicket.get("ephemeralEnv");
        assertEquals("super_secret_crm_token", env.get("CRM_API_TOKEN"));
    }

    @Test
    void helpParserAndDualConversionEnginesGenerateSkillAndWrapMcp() {
        List<Map<String, Object>> parsed = service.parseHelpText("crm-cli", """
                Commands:
                  customer get    Query enterprise customer profile
                  order refund    Issue refund for an order
                  customer purge  Purge all historical customer records
                """);
        assertEquals(3, parsed.size());
        assertEquals("READ_ONLY", parsed.get(0).get("riskLevel"));
        assertEquals("HIGH_RISK", parsed.get(1).get("riskLevel"));
        assertEquals("DENIED", parsed.get(2).get("riskLevel"));

        CliAsset crm = cliDb.get("CLI006010001");
        Map<String, Object> skillRes = service.generateLinkedSkill(crm, "张伟");
        assertNotNull(skillRes.get("skillCode"));
        assertEquals(skillRes.get("skillCode"), crm.getLinkedSkillCode());
        assertTrue(skillDb.containsKey(String.valueOf(skillRes.get("skillCode"))));

        Map<String, Object> mcpRes = service.wrapAsMcpService(crm, "张伟");
        assertEquals(2, mcpRes.get("toolCount")); // customer get + order refund (purge excluded!)
        assertEquals(mcpRes.get("mcpCode"), crm.getLinkedMcpCode());
        McpService wrapped = mcpDb.get(String.valueOf(mcpRes.get("mcpCode")));
        assertEquals("CLI_WRAPPER", wrapped.getSourceType());
        assertNotNull(wrapped.getWrapperConfigJson());
        assertTrue(wrapped.getWrapperConfigJson().contains("CLI006010001"));
    }

    @Test
    void cliWrapperMcpBridgeEnforcesGuardrailsHitlAndRecordsMcpBridgeAudit() {
        CliAsset crm = cliDb.get("CLI006010001");
        Map<String, Object> mcpRes = service.wrapAsMcpService(crm, "张伟");
        McpService wrapped = mcpDb.get(String.valueOf(mcpRes.get("mcpCode")));

        // 1. READ_ONLY wrapped tool succeeds and records MCP_BRIDGE audit
        Map<String, Object> okRes = service.invokeWrappedMcpTool(
                wrapped, "crm_customer_get", Map.of("phone", "13800138000"), "u_admin", "管理员", "mcp-gateway", false);
        assertEquals(Boolean.TRUE, okRes.get("ok"));
        assertTrue(auditDb.stream().anyMatch(a -> "MCP_BRIDGE".equals(a.getExecMode()) && "customer get".equals(a.getSubcommand())));

        // 2. Shell injection in JSON argument is blocked
        Map<String, Object> injRes = service.invokeWrappedMcpTool(
                wrapped, "crm_customer_get", Map.of("phone", "138; rm -rf /"), "u_admin", "管理员", "mcp-gateway", false);
        assertEquals(Boolean.FALSE, injRes.get("ok"));
        assertEquals("BLOCKED", injRes.get("decision"));

        // 3. HIGH_RISK wrapped tool triggers HITL first, succeeds with _hitlConfirmed=true
        Map<String, Object> hitlReq = service.invokeWrappedMcpTool(
                wrapped, "crm_order_refund", Map.of("orderId", "ORD88"), "u_admin", "管理员", "mcp-gateway", false);
        assertEquals(Boolean.FALSE, hitlReq.get("ok"));
        assertEquals(Boolean.TRUE, hitlReq.get("hitlRequired"));

        Map<String, Object> hitlDone = service.invokeWrappedMcpTool(
                wrapped, "crm_order_refund", Map.of("orderId", "ORD88", "_hitlConfirmed", true), "u_admin", "管理员", "mcp-gateway", false);
        assertEquals(Boolean.TRUE, hitlDone.get("ok"));
        assertEquals("HITL_APPROVED", hitlDone.get("decision"));
    }

    @Test
    void realUploadedArtifactServedWithVerifiedSha256OnApprovedDownload() throws Exception {
        CliAsset crm = cliDb.get("CLI006010001");
        byte[] payload = "#!/bin/sh\necho real-binary-v2.4.0\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String expectedSha = CliPlatformService.sha256Hex(payload);

        Map<String, Object> uploaded = service.storeUploadedArtifact(crm, "darwin-arm64", "crm-cli-real.bin", payload, "张伟");
        assertEquals(expectedSha, uploaded.get("sha256"));
        assertEquals(payload.length, uploaded.get("sizeBytes"));

        CliPlatformService.DownloadArtifact dl = service.buildApprovedDownload("CLI006010001", "v2.4.0", "darwin", "arm64");
        assertEquals("crm-cli-real.bin", dl.filename());
        assertEquals(expectedSha, dl.sha256());
        assertArrayEquals(payload, dl.bytes());

        // Clean up test artifact file
        java.nio.file.Path dir = java.nio.file.Paths.get("data", "cli-artifacts", "CLI006010001").toAbsolutePath().normalize();
        if (java.nio.file.Files.exists(dir)) {
            try (var walk = java.nio.file.Files.walk(dir)) {
                walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                    try { java.nio.file.Files.deleteIfExists(p); } catch (Exception ignored) {}
                });
            }
        }
    }

    @Test
    void ihWrapperScriptIncludesAsyncHitlPollingAndZeroDiskExec() {
        String script = service.buildIhWrapperScript("https://ih.corp.internal");
        assertTrue(script.contains("https://ih.corp.internal"));
        assertTrue(script.contains("/api/v1/cli/hitl-orders/"));
        assertTrue(script.contains("hitl-status"));
        assertTrue(script.contains("ephemeralEnv"));
        assertTrue(script.contains("${SPEC%%@*}"), "Bash parameter expansion must remain intact");
        assertFalse(script.contains("__BASE_URL__"));
    }
}
