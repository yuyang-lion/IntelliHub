package com.corp.mcp.service;

import com.corp.mcp.entity.*;
import com.corp.mcp.mapper.McpContractBaselineMapper;
import com.corp.mcp.mapper.SiemExportSinkMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.net.InetAddress;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class SiemAndHealthTests {

    private final Map<String, SiemExportSink> sinkDb = new LinkedHashMap<>();
    private final Map<String, McpContractBaseline> baselineDb = new LinkedHashMap<>();
    private SiemExportService siemService;
    private RuntimeGuardService runtimeGuardService;
    private AssetHealthService healthService;

    @SuppressWarnings("unchecked")
    private <T, M> M fakeMapper(Class<M> iface, Map<String, T> store, java.util.function.Function<T, String> idFn) {
        return (M) Proxy.newProxyInstance(iface.getClassLoader(), new Class<?>[]{iface}, (proxy, method, args) -> {
            return switch (method.getName()) {
                case "selectById" -> store.get(String.valueOf(args[0]));
                case "selectList" -> new ArrayList<>(store.values());
                case "selectCount" -> (long) store.size();
                case "insert", "updateById" -> {
                    T e = (T) args[0];
                    store.put(idFn.apply(e), e);
                    yield 1;
                }
                case "deleteById" -> store.remove(String.valueOf(args[0])) != null ? 1 : 0;
                default -> null;
            };
        });
    }

    @BeforeEach
    void setup() {
        sinkDb.clear();
        baselineDb.clear();

        OutboundUrlGuard guard = new OutboundUrlGuard(null, null, null,
                host -> host.matches("^[0-9.]+$")
                        ? new InetAddress[]{InetAddress.getByName(host)}
                        : new InetAddress[]{InetAddress.getByName("93.184.216.34")},
                k -> "");
        siemService = new SiemExportService(
                fakeMapper(SiemExportSinkMapper.class, sinkDb, SiemExportSink::getId),
                null,
                guard
        );
        runtimeGuardService = new RuntimeGuardService(
                fakeMapper(McpContractBaselineMapper.class, baselineDb, McpContractBaseline::getMcpCode),
                null, null, null, null, null, null, null
        );
        healthService = new AssetHealthService(null, null, runtimeGuardService);
    }

    @Test
    void siemPayloadFormattersShouldSupportAllFourProtocols() {
        SysAuditLog log = new SysAuditLog();
        log.setTraceId("tr-test-01");
        log.setCategory("SECURITY");
        log.setModule("RUNTIME_GUARD");
        log.setAction("RUG_PULL_BLOCKED");
        log.setRiskLevel("HIGH");
        log.setResult("SUCCESS");
        log.setOperatorName("admin");
        log.setSummary("Rug-Pull blocked");

        SiemExportSink splunk = new SiemExportSink();
        splunk.setSinkType("SPLUNK_HEC");
        Map<String, Object> sp = siemService.buildPayload(splunk, log);
        assertEquals("_json", sp.get("sourcetype"));
        assertTrue(sp.containsKey("event"));

        SiemExportSink otlp = new SiemExportSink();
        otlp.setSinkType("OTLP_HTTP");
        Map<String, Object> op = siemService.buildPayload(otlp, log);
        assertTrue(op.containsKey("resourceLogs"));

        SiemExportSink syslog = new SiemExportSink();
        syslog.setSinkType("SYSLOG_HTTP");
        Map<String, Object> sl = siemService.buildPayload(syslog, log);
        assertTrue(String.valueOf(sl.get("rfc5424")).startsWith("<131>1 "));

        SiemExportSink wh = new SiemExportSink();
        wh.setSinkType("WEBHOOK_JSON");
        Map<String, Object> wp = siemService.buildPayload(wh, log);
        assertEquals("IntelliHub", wp.get("platform"));
    }

    @Test
    void siemSinkShouldEnforceSsrfAndFilterByCategoryAndRisk() {
        // SSRF loopback and cloud metadata must be rejected
        assertThrows(IllegalStateException.class, () -> siemService.saveSink(Map.of(
                "name", "Evil Local", "sinkType", "WEBHOOK_JSON", "endpointUrl", "http://127.0.0.1:9999/hook"
        ), "u_admin", "admin"));
        assertThrows(IllegalStateException.class, () -> siemService.saveSink(Map.of(
                "name", "Evil Meta", "sinkType", "WEBHOOK_JSON", "endpointUrl", "http://169.254.169.254/latest/meta-data"
        ), "u_admin", "admin"));

        // Valid external HTTPS endpoint saves cleanly
        Map<String, Object> saved = siemService.saveSink(Map.of(
                "name", "SOC Splunk", "sinkType", "SPLUNK_HEC",
                "endpointUrl", "https://siem.example.com/services/collector",
                "categories", List.of("SECURITY"), "minRiskLevel", "HIGH"
        ), "u_admin", "admin");
        assertNotNull(saved.get("id"));

        SiemExportSink sink = sinkDb.get(String.valueOf(saved.get("id")));
        SysAuditLog highSec = new SysAuditLog();
        highSec.setCategory("SECURITY");
        highSec.setRiskLevel("HIGH");
        assertTrue(siemService.matchesSink(sink, highSec));

        SysAuditLog lowOp = new SysAuditLog();
        lowOp.setCategory("OPERATION");
        lowOp.setRiskLevel("LOW");
        assertFalse(siemService.matchesSink(sink, lowOp));
    }

    @Test
    void assetHealthRatingShouldGradeAndDowngradeCircuitBrokenMcp() {
        McpService mcp = new McpService();
        mcp.setMcpCode("M0060100021");
        mcp.setNameCn("综合业务查询办理 MCP");
        mcp.setAuthMode("OAUTH21_OR_BEARER");
        mcp.setStatus("PUBLISHED");
        mcp.setMarketStatus("LISTED");
        mcp.setHealth("HEALTHY");
        mcp.setVersion("v1.0.0");
        mcp.setUsageMd("使用说明");
        mcp.setPublishedAt("2026-12-30");
        mcp.setUpdatedBy("admin");
        mcp.setFeatured(true);

        Map<String, Object> healthy = healthService.scoreMcp(mcp);
        assertEquals("A", healthy.get("overallGrade"));
        assertEquals(7, ((List<?>) healthy.get("trend7d")).size());
        assertEquals(7, ((List<?>) healthy.get("trendDays")).size());
        assertEquals(Boolean.FALSE, healthy.get("hasRealTrend"), "Zero real calls must not render synthetic trend");
        assertTrue(((List<?>) healthy.get("checks")).size() >= 6, "Checks must be transparently itemized");

        // Simulate circuit break -> grade must drop to C!
        McpContractBaseline broken = new McpContractBaseline();
        broken.setMcpCode("M0060100021");
        broken.setCircuitBroken(true);
        baselineDb.put(broken.getMcpCode(), broken);

        Map<String, Object> degraded = healthService.scoreMcp(mcp);
        assertEquals("C", degraded.get("overallGrade"));
        assertEquals("C", degraded.get("securityGrade"));

        // Skill & CLI scoring
        Map<String, Object> skScore = healthService.scoreSkill(Map.of(
                "skillCode", "S1", "status", "PUBLISHED", "version", "v2.0.0", "summary", "desc", "publishedAt", "2026-12-01",
                "createdBy", "admin", "installs", 50, "stars", 12, "featured", true, "securityScan", Map.of("status", "PASSED")
        ));
        assertEquals("A", skScore.get("overallGrade"));

        CliAsset cli = new CliAsset();
        cli.setCliCode("CLI1");
        cli.setStatus("PUBLISHED");
        cli.setExecMode("HYBRID");
        cli.setActiveVersion("v2.4.0");
        cli.setMinSupportedVersion("v2.3.0");
        cli.setPublishedAt("2026-12-30");
        cli.setSecurityScanJson("{\"status\":\"PASSED\"}");
        Map<String, Object> cliScore = healthService.scoreCli(cli, 5, 1);
        assertEquals("A", cliScore.get("overallGrade"));
        assertTrue(((Number) cliScore.get("reliabilityScore")).intValue() >= 90, "Guardrail blocks must not penalize CLI stability");
    }

    @Test
    void assetHealthBatchAggregationShouldAvoidNPlusOneAndSanitizePublicSummary() {
        java.util.concurrent.atomic.AtomicInteger sqlCalls = new java.util.concurrent.atomic.AtomicInteger(0);
        String todayStr = java.time.LocalDate.now().toString();
        com.corp.mcp.mapper.McpAuditLogMapper batchMapper = (com.corp.mcp.mapper.McpAuditLogMapper) Proxy.newProxyInstance(
                com.corp.mcp.mapper.McpAuditLogMapper.class.getClassLoader(),
                new Class<?>[]{com.corp.mcp.mapper.McpAuditLogMapper.class},
                (proxy, method, args) -> {
                    if ("aggregateRecentByMcp".equals(method.getName())) {
                        sqlCalls.incrementAndGet();
                        return List.of(
                                Map.of("assetCode", "M1", "day", todayStr, "status", "200 OK", "cnt", 12L),
                                Map.of("assetCode", "M1", "day", todayStr, "status", "403 BLOCKED", "cnt", 3L),
                                Map.of("assetCode", "M2", "day", todayStr, "status", "500 ERR", "cnt", 2L)
                        );
                    }
                    return null;
                }
        );
        AssetHealthService svc = new AssetHealthService(batchMapper, null, runtimeGuardService);

        for (int i = 1; i <= 25; i++) {
            McpService m = new McpService();
            m.setMcpCode("M" + i);
            m.setStatus("PUBLISHED");
            m.setMarketStatus("LISTED");
            m.setHealth("HEALTHY");
            m.setAuthMode("OAUTH21_OR_BEARER");
            m.setVersion("v1.0.0");
            m.setUsageMd("docs");
            m.setSummary("sum");
            m.setPublishedAt(todayStr);
            m.setUpdatedBy("张伟");
            Map<String, Object> score = svc.scoreMcp(m);
            if (i == 1) {
                assertEquals(15L, ((Number) score.get("calls7d")).longValue());
                assertEquals(3L, ((Number) score.get("blockedCalls7d")).longValue());
                assertEquals(0L, ((Number) score.get("errorCalls7d")).longValue());
                assertEquals(Boolean.TRUE, score.get("hasRealTrend"));
                Map<String, Object> pub = AssetHealthService.toPublicSummary(score);
                assertFalse(pub.containsKey("checks"));
                assertFalse(pub.containsKey("calls7d"));
                assertFalse(pub.containsKey("trendDays"));
                assertEquals("A", pub.get("overallGrade"));
            }
        }
        assertEquals(1, sqlCalls.get(), "Scoring 25 MCPs must invoke batched SQL GROUP BY exactly once (zero N+1)");
    }

    @Test
    void bundleHealthShouldAggregateMembersAndDegradeOnIsolation() {
        McpService m1 = new McpService();
        m1.setMcpCode("M1");
        m1.setStatus("PUBLISHED");
        m1.setMarketStatus("LISTED");
        m1.setHealth("HEALTHY");
        m1.setAuthMode("OAUTH21_OR_BEARER");
        m1.setVersion("v1.0.0");
        m1.setUsageMd("docs");
        m1.setSummary("sum");
        m1.setPublishedAt("2026-12-30");
        m1.setUpdatedBy("admin");

        McpService m2 = new McpService();
        m2.setMcpCode("M2");
        m2.setStatus("PUBLISHED");
        m2.setMarketStatus("LISTED");
        m2.setHealth("HEALTHY");
        m2.setAuthMode("OAUTH21_OR_BEARER");
        m2.setVersion("v1.0.0");
        m2.setUsageMd("docs");
        m2.setSummary("sum");
        m2.setPublishedAt("2026-12-30");
        m2.setUpdatedBy("admin");

        McpBundle b = new McpBundle();
        b.setBundleCode("B1");
        b.setStatus("PUBLISHED");
        b.setVersion("v1.0.0");
        b.setExposureMode("DYNAMIC_SEARCH");

        McpBundleTool t1 = new McpBundleTool();
        t1.setBundleCode("B1");
        t1.setSourceMcpCode("M1");
        t1.setEnabled(true);
        McpBundleTool t2 = new McpBundleTool();
        t2.setBundleCode("B1");
        t2.setSourceMcpCode("M2");
        t2.setEnabled(true);

        Map<String, McpService> mcpMap = Map.of("M1", m1, "M2", m2);
        Map<String, Object> clean = healthService.scoreBundle(b, List.of(t1, t2), mcpMap, Set.of());
        assertEquals("A", clean.get("overallGrade"));
        assertEquals(0, ((Number) clean.get("isolatedSources")).intValue());

        // Break M1 -> bundle health must degrade (isolatedSources=1, overallScore <= 82 -> B or C)
        McpContractBaseline broken = new McpContractBaseline();
        broken.setMcpCode("M1");
        broken.setCircuitBroken(true);
        baselineDb.put("M1", broken);

        Map<String, Object> degraded = healthService.scoreBundle(b, List.of(t1, t2), mcpMap, Set.of("M1"));
        assertEquals(1, ((Number) degraded.get("isolatedSources")).intValue());
        assertTrue(((Number) degraded.get("overallScore")).intValue() <= 82);
        assertNotEquals("A", degraded.get("overallGrade"));
    }

    @Test
    void siemAuthHeadersAndBoundedQueueStatsShouldBeValid() {
        SiemExportSink splunk = new SiemExportSink();
        splunk.setSinkType("SPLUNK_HEC");
        splunk.setAuthHeader("Authorization");
        assertEquals("Splunk my-hec-key", siemService.resolveAuthHeaderValue(splunk, "my-hec-key"));

        SiemExportSink otlp = new SiemExportSink();
        otlp.setSinkType("OTLP_HTTP");
        otlp.setAuthHeader("Authorization");
        assertEquals("Bearer my-otlp-key", siemService.resolveAuthHeaderValue(otlp, "my-otlp-key"));
        assertEquals("Basic abc123", siemService.resolveAuthHeaderValue(otlp, "Basic abc123"));

        Map<String, Object> stats = siemService.getQueueStats();
        assertEquals(256, ((Number) stats.get("queueCapacity")).intValue());
        assertEquals(0L, ((Number) stats.get("droppedCount")).longValue());
    }
}
