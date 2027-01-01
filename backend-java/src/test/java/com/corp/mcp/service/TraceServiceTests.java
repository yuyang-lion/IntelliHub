package com.corp.mcp.service;

import com.corp.mcp.entity.TraceSpan;
import com.corp.mcp.mapper.TraceSpanMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class TraceServiceTests {

    private final Map<String, TraceSpan> db = new LinkedHashMap<>();
    private TraceService traceService;

    @SuppressWarnings("unchecked")
    private TraceSpanMapper fakeMapper() {
        return (TraceSpanMapper) Proxy.newProxyInstance(
                TraceSpanMapper.class.getClassLoader(),
                new Class<?>[]{TraceSpanMapper.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "insert" -> {
                        TraceSpan s = (TraceSpan) args[0];
                        db.put(s.getSpanId(), s);
                        yield 1;
                    }
                    case "selectById" -> db.get(String.valueOf(args[0]));
                    case "selectList" -> {
                        // Supports eq("trace_id", ...) filtering in getTraceDetail while returning all for list/analytics
                        Object qw = args != null && args.length > 0 ? args[0] : null;
                        if (qw instanceof com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<?> wrapper) {
                            Map<String, Object> pairs = wrapper.getParamNameValuePairs();
                            String targetTid = null;
                            if (pairs != null) {
                                for (Object v : pairs.values()) {
                                    String sv = String.valueOf(v);
                                    if (sv.startsWith("tr_") || sv.startsWith("tr-")) targetTid = sv;
                                }
                            }
                            if (targetTid != null) {
                                String f = targetTid;
                                yield db.values().stream().filter(s -> f.equals(s.getTraceId())).toList();
                            }
                        }
                        yield new ArrayList<>(db.values());
                    }
                    default -> null;
                }
        );
    }

    @BeforeEach
    void setUp() {
        db.clear();
        traceService = new TraceService(fakeMapper());
    }

    @Test
    void sanitizePreviewShouldAlwaysRedactSecretsAndTokens() {
        String raw = "{\"authorization\":\"Bearer ih_pat_live_9988776655\",\"apiKey\":\"sk-proj-secret1234567890\",\"aws\":\"AKIAIOSFODNN7EXAMPLE\",\"password\":\"SuperSecret!123\"}";
        String clean = traceService.sanitizePreview(raw);
        assertFalse(clean.contains("ih_pat_live_9988776655"));
        assertFalse(clean.contains("sk-proj-secret1234567890"));
        assertFalse(clean.contains("AKIAIOSFODNN7EXAMPLE"));
        assertFalse(clean.contains("SuperSecret!123"));
        assertTrue(clean.contains("[REDACTED_SECRET]"));
    }

    @Test
    void waterfallDetailShouldComputeDepthOffsetsBottleneckAndOverhead() {
        long base = System.currentTimeMillis() - 10_000L;
        String tid = traceService.recordMcpGatewayTrace(
                "tr_unit_001", "M0060100021", "订单查询 MCP", "order_query", "API_WRAPPER",
                "u_wangqiang", "王强", "00601", "能力交付中心",
                base, 220, false, false, 2, true,
                "{\"token\":\"ih_pat_leak_test_123456\"}", "{\"bill\":\"ok\"}", "", "");

        Map<String, Object> detail = traceService.getTraceDetail(tid, Set.of());
        assertNotNull(detail.get("summary"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> spans = (List<Map<String, Object>>) detail.get("spans");
        assertEquals(5, spans.size(), "API_WRAPPER trace should emit AUTH, CONTRACT, SSRF, UPSTREAM, PII_REDACT");
        assertEquals(0, spans.get(0).get("depth"));
        assertEquals(1, spans.get(1).get("depth"));
        assertNotNull(detail.get("bottleneckSpanId"));
        // Verify secret was scrubbed before persistence
        assertFalse(String.valueOf(spans.get(0).get("inputPreview")).contains("ih_pat_leak_test_123456"));
    }

    @Test
    void dataScopeShouldRestrictCrossOrgTraceVisibility() {
        long base = System.currentTimeMillis() - 5_000L;
        String tid = traceService.recordCliExecTrace(
                "tr_unit_org", "CLI001", "ops-k8s-cli", "rollout", "HIGH_RISK",
                "u_chengong", "陈工", "00602", "云网运维中心",
                base, 120, "OK", false, true, "{}", "token=******", "", "");

        // Same org succeeds
        assertNotNull(traceService.getTraceDetail(tid, Set.of("00602")));
        // Different org throws SecurityException
        assertThrows(SecurityException.class, () -> traceService.getTraceDetail(tid, Set.of("00601")));
    }

    @Test
    void analyticsShouldAggregateSlowToolsAndRiskServices() {
        long base = System.currentTimeMillis() - 2_000L;
        traceService.recordMcpGatewayTrace("tr_a1", "M_SLOW", "财务结算 MCP", "invoice_export", "API_WRAPPER",
                "u_1", "赵敏", "00601", "财务中心", base, 950, false, false, 3, true, "{}", "{}", "", "");
        traceService.recordMcpGatewayTrace("tr_a2", "M_RUG", "代码检索 MCP", "search_code", "NATIVE",
                "u_2", "李娜", "00601", "研发中心", base + 50, 22, true, false, 0, false, "{}", "{}", "CONTRACT_DRIFT_BLOCKED", "poison");

        Map<String, Object> an = traceService.getAnalytics(168, Set.of());
        assertTrue(((Number) an.get("slowestToolP95Ms")).intValue() >= 800);
        assertTrue(((Number) an.get("highRiskServiceCount")).intValue() >= 2);
        assertTrue(((Number) an.get("blockedRiskCount")).intValue() >= 1);
    }
}
