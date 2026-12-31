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
}
