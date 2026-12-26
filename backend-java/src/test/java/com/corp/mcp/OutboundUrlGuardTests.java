package com.corp.mcp;

import com.corp.mcp.entity.ApiDataSource;
import com.corp.mcp.entity.NetEgressRule;
import com.corp.mcp.entity.SysAuditLog;
import com.corp.mcp.mapper.McpAuditLogMapper;
import com.corp.mcp.mapper.NetEgressRuleMapper;
import com.corp.mcp.mapper.SysAuditLogMapper;
import com.corp.mcp.service.ApiProxyService;
import com.corp.mcp.service.BpmnWorkflowEngine;
import com.corp.mcp.service.CryptoService;
import com.corp.mcp.service.OutboundUrlGuard;
import com.corp.mcp.service.SysAuditLogService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated security unit tests for Spec Section 18.7 (SSRF-T01 ~ SSRF-T10).
 */
class OutboundUrlGuardTests {

    private List<NetEgressRule> rules;
    private List<SysAuditLog> auditStore;
    private Map<String, InetAddress[]> dnsTable;
    private Map<String, String> envMap;
    private SysAuditLogService auditService;
    private OutboundUrlGuard guard;

    @BeforeEach
    void setUp() throws Exception {
        rules = new ArrayList<>();
        auditStore = new ArrayList<>();
        dnsTable = new HashMap<>();
        envMap = new HashMap<>();

        dnsTable.put("localhost", new InetAddress[]{InetAddress.getByAddress(new byte[]{127, 0, 0, 1})});
        dnsTable.put("metadata.google.internal", new InetAddress[]{InetAddress.getByAddress(new byte[]{(byte) 169, (byte) 254, (byte) 169, (byte) 254})});
        dnsTable.put("crm.corp.internal", new InetAddress[]{InetAddress.getByAddress(new byte[]{10, (byte) 248, 51, (byte) 129})});
        dnsTable.put("api.github.com", new InetAddress[]{InetAddress.getByAddress(new byte[]{(byte) 140, 82, 114, 6})});
        dnsTable.put("api.partner.com", new InetAddress[]{InetAddress.getByAddress(new byte[]{(byte) 203, 0, 113, 25})});
        dnsTable.put("rebind.evil.test", new InetAddress[]{
                InetAddress.getByAddress(new byte[]{93, (byte) 184, (byte) 216, 34}),
                InetAddress.getByAddress(new byte[]{10, 0, 0, 1})
        });
        dnsTable.put("rebind-meta.corp.internal", new InetAddress[]{
                InetAddress.getByAddress(new byte[]{10, (byte) 248, 51, 10}),
                InetAddress.getByAddress(new byte[]{(byte) 169, (byte) 254, (byte) 169, (byte) 254})
        });

        NetEgressRuleMapper ruleMapper = (NetEgressRuleMapper) Proxy.newProxyInstance(
                NetEgressRuleMapper.class.getClassLoader(),
                new Class<?>[]{NetEgressRuleMapper.class},
                (proxy, method, args) -> "selectList".equals(method.getName()) ? new ArrayList<>(rules) : null
        );
        SysAuditLogMapper sysMapper = (SysAuditLogMapper) Proxy.newProxyInstance(
                SysAuditLogMapper.class.getClassLoader(),
                new Class<?>[]{SysAuditLogMapper.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "insert" -> {
                        SysAuditLog log = (SysAuditLog) args[0];
                        log.setId((long) (auditStore.size() + 1));
                        auditStore.add(log);
                        yield 1;
                    }
                    case "selectList" -> new ArrayList<>(auditStore);
                    default -> null;
                }
        );
        McpAuditLogMapper mcpMapper = (McpAuditLogMapper) Proxy.newProxyInstance(
                McpAuditLogMapper.class.getClassLoader(),
                new Class<?>[]{McpAuditLogMapper.class},
                (proxy, method, args) -> List.of()
        );
        auditService = new SysAuditLogService(sysMapper, mcpMapper, null, null);

        OutboundUrlGuard.DnsResolver mockDns = host -> {
            if (dnsTable.containsKey(host)) return dnsTable.get(host);
            // Allow literal IP addresses to parse natively without real network DNS
            if (host.matches("^[0-9.:a-fA-F]+$")) {
                return InetAddress.getAllByName(host);
            }
            throw new UnknownHostException("Mock DNS unknown host: " + host);
        };

        guard = new OutboundUrlGuard(ruleMapper, null, auditService, mockDns, envMap::get);
    }

    private NetEgressRule rule(String id, String matchType, String pattern, String proto, String ports, String status) {
        NetEgressRule r = new NetEgressRule();
        r.setId(id);
        r.setRuleName(id);
        r.setMatchType(matchType);
        r.setTargetPattern(pattern);
        r.setProtocol(proto);
        r.setAllowedPorts(ports);
        r.setStatus(status);
        return r;
    }

    @Test
    void ssrfT01_blocksLoopbackIncludingIpv6AndMappedIpv4() {
        List<String> urls = List.of(
                "http://127.0.0.1:8080/api/v1/auth/users",
                "http://127.0.1.9/admin",
                "http://localhost:8080/api/v1/health",
                "http://[::1]:8080/api",
                "http://[::ffff:127.0.0.1]:8080/api"
        );
        for (String url : urls) {
            OutboundUrlGuard.GuardResult r = guard.check(url);
            assertFalse(r.isAllowed(), "Should block loopback: " + url);
            assertEquals("SSRF_EGRESS_BLOCKED", r.getErrorCode());
            assertEquals("LOOPBACK_DENIED", r.getBlockCategory());
        }
    }

    @Test
    void ssrfT02_hardDeniesCloudMetadataAndRejectsWhitelistingIt() {
        List<String> metaUrls = List.of(
                "http://169.254.169.254/latest/meta-data/",
                "http://100.100.100.200/latest/meta-data/",
                "http://metadata.google.internal/computeMetadata/v1/",
                "http://[fd00:ec2::254]/latest/meta-data/",
                "http://0.0.0.0:8080/"
        );
        for (String url : metaUrls) {
            OutboundUrlGuard.GuardResult r = guard.check(url);
            assertFalse(r.isAllowed(), "Should hard-deny metadata/reserved: " + url);
            assertEquals("METADATA_DENIED", r.getBlockCategory());
        }
        assertNotNull(guard.validateWhitelistPattern("EXACT_HOST", "169.254.169.254"));
        assertNotNull(guard.validateWhitelistPattern("EXACT_HOST", "100.100.100.200"));
        assertNotNull(guard.validateWhitelistPattern("EXACT_HOST", "metadata.google.internal"));
        assertNotNull(guard.validateWhitelistPattern("CIDR", "0.0.0.0/0"));
        assertNotNull(guard.validateWhitelistPattern("CIDR", "127.0.0.0/8"));
    }

    @Test
    void ssrfT03_blocksUnwhitelistedPrivateNetworksInStandardMode() {
        List<String> privUrls = List.of(
                "http://10.248.52.88:8443/api/health",
                "http://172.16.0.5:8080/internal",
                "http://192.168.1.10/status",
                "http://100.64.10.5/cgnat"
        );
        for (String url : privUrls) {
            OutboundUrlGuard.GuardResult r = guard.check(url);
            assertFalse(r.isAllowed(), "Should block unwhitelisted private IP: " + url);
            assertEquals("PRIVATE_NET_NOT_WHITELISTED", r.getBlockCategory());
        }
        // Standard Mode A allows normal public HTTPS
        assertTrue(guard.check("https://api.github.com/repos").isAllowed());
    }

    @Test
    void ssrfT04_allowsWhitelistedHostAndCidrWithPortAndReblocksOnDisable() {
        NetEgressRule r1 = rule("ER-001", "WILDCARD_HOST", "*.corp.internal", "HTTPS_ONLY", "443,8443", "ENABLED");
        NetEgressRule r2 = rule("ER-002", "CIDR", "10.248.51.0/24", "HTTPS_ONLY", "8443", "ENABLED");
        rules.add(r1);
        rules.add(r2);

        OutboundUrlGuard.GuardResult okHost = guard.check("https://crm.corp.internal:443/v3/api-docs");
        assertTrue(okHost.isAllowed());
        assertEquals("ER-001", okHost.getMatchedRuleId());

        OutboundUrlGuard.GuardResult okCidr = guard.check("https://10.248.51.129:8443/api/orders");
        assertTrue(okCidr.isAllowed());
        assertEquals("ER-002", okCidr.getMatchedRuleId());

        // Non-whitelisted dangerous port must still be blocked
        OutboundUrlGuard.GuardResult badPort = guard.check("https://10.248.51.129:3306/");
        assertFalse(badPort.isAllowed());
        assertEquals("SCHEME_OR_PORT_DENIED", badPort.getBlockCategory());

        // Disabling rule immediately re-blocks private target
        r1.setStatus("DISABLED");
        r2.setStatus("DISABLED");
        OutboundUrlGuard.GuardResult reblocked = guard.check("https://crm.corp.internal:443/v3/api-docs");
        assertFalse(reblocked.isAllowed());
        assertEquals("PRIVATE_NET_NOT_WHITELISTED", reblocked.getBlockCategory());
    }

    @Test
    void ssrfT05_strictModeBlocksUnregisteredPublicUntilWhitelisted() {
        envMap.put("MCP_EGRESS_MODE", OutboundUrlGuard.MODE_STRICT);

        OutboundUrlGuard.GuardResult blocked = guard.check("https://api.github.com/repos");
        assertFalse(blocked.isAllowed());
        assertEquals("STRICT_WHITELIST_MISS", blocked.getBlockCategory());

        rules.add(rule("ER-003", "EXACT_HOST", "api.github.com", "HTTPS_ONLY", "443", "ENABLED"));
        OutboundUrlGuard.GuardResult allowed = guard.check("https://api.github.com/repos");
        assertTrue(allowed.isAllowed());
        assertEquals("ER-003", allowed.getMatchedRuleId());
    }

    @Test
    void ssrfT06_blocksDnsRebindingMultiIpResponses() {
        // Mixed public + private IP -> blocked in Mode A
        OutboundUrlGuard.GuardResult r1 = guard.check("https://rebind.evil.test/data");
        assertFalse(r1.isAllowed());
        assertEquals("PRIVATE_NET_NOT_WHITELISTED", r1.getBlockCategory());

        // Even if wildcard *.corp.internal is whitelisted, a DNS response containing cloud metadata IP MUST still be hard-denied
        rules.add(rule("ER-001", "WILDCARD_HOST", "*.corp.internal", "HTTPS_ONLY", "443", "ENABLED"));
        OutboundUrlGuard.GuardResult r2 = guard.check("https://rebind-meta.corp.internal/data");
        assertFalse(r2.isAllowed());
        assertEquals("METADATA_DENIED", r2.getBlockCategory());
    }

    @Test
    void ssrfT07_blocksIllegalSchemesUserInfoAndDangerousPorts() {
        assertEquals("SCHEME_OR_PORT_DENIED", guard.check("file:///etc/passwd").getBlockCategory());
        assertEquals("SCHEME_OR_PORT_DENIED", guard.check("gopher://127.0.0.1:6379/_INFO").getBlockCategory());
        assertEquals("SCHEME_OR_PORT_DENIED", guard.check("http://user:pass@api.github.com/repos").getBlockCategory());
        assertEquals("SCHEME_OR_PORT_DENIED", guard.check("http://api.github.com:6379/").getBlockCategory());
    }

    @Test
    @SuppressWarnings("unchecked")
    void ssrfT08_blocks302RedirectBypassWithoutFollowing() {
        AtomicInteger callCount = new AtomicInteger(0);
        ApiProxyService.HttpSender mockSender = req -> {
            callCount.incrementAndGet();
            return (HttpResponse<InputStream>) Proxy.newProxyInstance(
                    HttpResponse.class.getClassLoader(),
                    new Class<?>[]{HttpResponse.class},
                    (p, m, a) -> switch (m.getName()) {
                        case "statusCode" -> 302;
                        case "headers" -> HttpHeaders.of(
                                Map.of("Location", List.of("http://169.254.169.254/latest/meta-data/")),
                                (k, v) -> true);
                        case "body" -> new ByteArrayInputStream(new byte[0]);
                        case "uri" -> URI.create("https://api.partner.com/redir");
                        default -> null;
                    }
            );
        };

        ApiProxyService proxy = new ApiProxyService(null, new CryptoService(), new ObjectMapper(), guard, mockSender);
        assertEquals(HttpClient.Redirect.NEVER, proxy.getFollowRedirectsPolicy());

        ApiDataSource src = new ApiDataSource();
        src.setSourceId("src_redir_test");
        src.setBaseUrl("https://api.partner.com");
        src.setAuthType("BEARER");
        src.setAuthSecretEnc("top-secret-upstream-token");

        Map<String, Object> res = proxy.invokeRaw(src, "GET", "/redir", Map.of(), 5000, "TEST_REDIRECT");
        assertEquals(false, res.get("ok"));
        assertEquals(403, res.get("status"));
        assertEquals("SSRF_EGRESS_BLOCKED", res.get("errorCode"));
        assertEquals("REDIRECT_BLOCKED", res.get("blockCategory"));
        assertEquals(1, callCount.get());
        assertEquals(1, auditStore.size());
        assertEquals("SSRF_EGRESS_BLOCKED", auditStore.get(0).getAction());
    }

    @Test
    void ssrfT09_blocksOpenApiRemoteUrlImportOnLoopback() {
        ApiProxyService proxy = new ApiProxyService(null, new CryptoService(), new ObjectMapper(), guard);
        ApiProxyService.EgressBlockedException ex = assertThrows(
                ApiProxyService.EgressBlockedException.class,
                () -> proxy.fetchTextUrl("http://127.0.0.1:8080/v3/api-docs", "src_openapi_test")
        );
        assertEquals("SSRF_EGRESS_BLOCKED", ex.getGuardResult().getErrorCode());
        assertEquals("LOOPBACK_DENIED", ex.getGuardResult().getBlockCategory());
    }

    @Test
    void ssrfT10_recordsHighRiskSecurityAuditLogOnBlockWithMatchingTraceId() {
        OutboundUrlGuard.GuardResult blocked = guard.checkAndAudit(
                "http://127.0.0.1:8080/api/v1/auth/users", "src_audit_test", "PROXY_INVOKE");
        assertFalse(blocked.isAllowed());
        assertNotNull(blocked.getTraceId());
        assertFalse(blocked.getTraceId().isBlank());

        assertEquals(1, auditStore.size());
        SysAuditLog log = auditStore.get(0);
        assertEquals(blocked.getTraceId(), log.getTraceId());
        assertEquals("SECURITY", log.getCategory());
        assertEquals("API_PROXY", log.getModule());
        assertEquals("SSRF_EGRESS_BLOCKED", log.getAction());
        assertEquals("HIGH", log.getRiskLevel());
        assertEquals("BLOCKED", log.getResult());
        assertTrue(log.getSummary().contains("LOOPBACK_DENIED"));
    }

    @Test
    void ssrfT11_observeModeLogsPrivateAndStrictMissButHardBlocksMetadataAndLoopback() {
        envMap.put("MCP_EGRESS_ENFORCEMENT", OutboundUrlGuard.OBSERVE);

        // 1. Unwhitelisted private IP -> allowed in OBSERVE mode, observed=true, writes SSRF_EGRESS_OBSERVED audit
        OutboundUrlGuard.GuardResult privObs = guard.checkAndAudit(
                "http://10.248.52.88:8443/api/health", "src_obs_1", "PROXY_INVOKE");
        assertTrue(privObs.isAllowed(), "Observe mode should allow unwhitelisted private IP with warning");
        assertTrue(privObs.isObserved());
        assertTrue(privObs.isCanWhitelist());
        assertEquals("PRIVATE_NET_NOT_WHITELISTED", privObs.getBlockCategory());
        assertEquals(OutboundUrlGuard.OBSERVE, privObs.getEnforcement());
        assertFalse(privObs.getSteps().isEmpty());
        assertEquals(1, auditStore.size());
        assertEquals("SSRF_EGRESS_OBSERVED", auditStore.get(0).getAction());
        assertEquals("OBSERVED", auditStore.get(0).getResult());
        assertEquals("HIGH", auditStore.get(0).getRiskLevel());

        // 2. Strict mode unregistered public URL -> allowed with observed=true in OBSERVE mode
        envMap.put("MCP_EGRESS_MODE", OutboundUrlGuard.MODE_STRICT);
        OutboundUrlGuard.GuardResult strictObs = guard.checkAndAudit(
                "https://api.github.com/repos", "src_obs_2", "PROXY_INVOKE");
        assertTrue(strictObs.isAllowed());
        assertTrue(strictObs.isObserved());
        assertTrue(strictObs.isCanWhitelist());
        assertEquals("STRICT_WHITELIST_MISS", strictObs.getBlockCategory());
        assertEquals(2, auditStore.size());
        assertEquals("SSRF_EGRESS_OBSERVED", auditStore.get(1).getAction());

        // 3. L0 cloud metadata & L1 loopback & illegal scheme MUST STILL BE HARD-BLOCKED even in OBSERVE mode!
        List<String> alwaysBlocked = List.of(
                "http://169.254.169.254/latest/meta-data/",
                "http://100.100.100.200/latest/meta-data/",
                "http://metadata.google.internal/computeMetadata/v1/",
                "http://127.0.0.1:8080/api/v1/auth/users",
                "http://localhost:8080/api/v1/health",
                "file:///etc/passwd"
        );
        for (String url : alwaysBlocked) {
            OutboundUrlGuard.GuardResult r = guard.check(url);
            assertFalse(r.isAllowed(), "Observe mode must NEVER bypass L0/L1/scheme redline: " + url);
            assertFalse(r.isObserved());
            assertFalse(r.isCanWhitelist());
        }
    }

    @Test
    void ssrfT12_ruleCoversUrlAndSmartUrlParsing() {
        NetEgressRule wildcard = rule("ER-001", "WILDCARD_HOST", "*.corp.internal", "HTTPS_ONLY", "443,8443", "ENABLED");
        NetEgressRule cidr = rule("ER-002", "CIDR", "10.248.51.0/24", "HTTPS_ONLY", "443,8443", "ENABLED");
        NetEgressRule exact = rule("ER-003", "EXACT_HOST", "api.partner.com", "HTTPS_ONLY", "443", "ENABLED");

        assertTrue(guard.ruleCoversUrl(wildcard, "https://crm.corp.internal"));
        assertTrue(guard.ruleCoversUrl(wildcard, "https://oa.corp.internal:8443/api/v1"));
        assertFalse(guard.ruleCoversUrl(wildcard, "http://crm.corp.internal")); // HTTPS_ONLY rejects HTTP
        assertTrue(guard.ruleCoversUrl(cidr, "https://10.248.51.129:8443/api/orders"));
        assertFalse(guard.ruleCoversUrl(cidr, "https://10.248.52.88:8443/api/orders"));
        assertTrue(guard.ruleCoversUrl(exact, "https://api.partner.com/v1/items"));
        assertFalse(guard.ruleCoversUrl(exact, "https://api.partner.com:8443/v1/items"));

        // Smart URL parsing -> ready-to-save allowlist suggestion
        Map<String, Object> hostSug = guard.parseUrlToSuggestedRule("https://erp.fin.internal:8443/api/v1/orders", "财务 ERP");
        assertNotNull(hostSug);
        assertEquals("财务 ERP", hostSug.get("ruleName"));
        assertEquals("EXACT_HOST", hostSug.get("matchType"));
        assertEquals("erp.fin.internal", hostSug.get("targetPattern"));
        assertEquals("HTTPS_ONLY", hostSug.get("protocol"));
        assertEquals("8443", hostSug.get("allowedPorts"));

        Map<String, Object> ipSug = guard.parseUrlToSuggestedRule("http://10.248.52.88:8443/api/health", "");
        assertNotNull(ipSug);
        assertEquals("CIDR", ipSug.get("matchType"));
        assertEquals("10.248.52.88/32", ipSug.get("targetPattern"));
        assertEquals("HTTP_AND_HTTPS", ipSug.get("protocol"));
        assertEquals("8443", ipSug.get("allowedPorts"));

        // L0 metadata & L1 loopback must return null (cannot be whitelisted)
        assertNull(guard.parseUrlToSuggestedRule("http://169.254.169.254/latest/meta-data/", "meta"));
        assertNull(guard.parseUrlToSuggestedRule("http://127.0.0.1:8080/api/v1/health", "local"));
        assertNull(guard.parseUrlToSuggestedRule("http://localhost:8080/", "local"));
    }

    @Test
    void ssrfT13_netPolicyBpmn20GraphHasTwoEnforcedSoDStages() {
        BpmnWorkflowEngine engine = new BpmnWorkflowEngine(null, null, null, null, null, null, new ObjectMapper());
        BpmnWorkflowEngine.BpmnGraph graph = engine.parseXml(BpmnWorkflowEngine.STANDARD_NET_POLICY_BPMN_XML);
        assertEquals(4, graph.nodes.size());
        BpmnWorkflowEngine.BpmnNode ops = graph.nodes.get("Task_OpsNetReview");
        BpmnWorkflowEngine.BpmnNode sec = graph.nodes.get("Task_SecNetReview");
        assertNotNull(ops);
        assertNotNull(sec);
        assertTrue(ops.enforceSoD);
        assertTrue(sec.enforceSoD);
        assertTrue(ops.assigneeValue.contains("OPS_VERIFIER"));
        assertTrue(sec.assigneeValue.contains("TECH_REVIEWER"));
        assertEquals(3, graph.flows.size());
    }
}
