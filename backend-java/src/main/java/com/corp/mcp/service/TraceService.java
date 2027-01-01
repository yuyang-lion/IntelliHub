package com.corp.mcp.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.corp.mcp.entity.TraceSpan;
import com.corp.mcp.mapper.TraceSpanMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Distributed Full-Chain Call Tracing, Waterfall & Risk/Latency Analytics Service (v4.8).
 * Collects spans across vMCP Role Bundles, MCP Gateway, API/Nacos Proxy, CLI Cloud Sandbox,
 * Anti-Rug-Pull Contract Guard, SSRF Outbound Guard, HITL Approval, and PII/Secret Redaction.
 */
@Service
public class TraceService {

    private static final DateTimeFormatter DT_SEC = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Set<String> GOVERNANCE_KINDS = Set.of(
            "GATEWAY_AUTH", "BUNDLE_DISPATCH", "CONTRACT_GUARD", "SSRF_GUARD", "PII_REDACT"
    );

    private static final List<Pattern> SECRET_PATTERNS = List.of(
            Pattern.compile("(?i)(Bearer\\s+)[A-Za-z0-9._\\-]{8,}"),
            Pattern.compile("(?i)(ih_pat_|app_live_|mcp_live_|mcp_trial_|sk-)[A-Za-z0-9._\\-]{6,}"),
            Pattern.compile("AKIA[0-9A-Z]{16}"),
            Pattern.compile("(?i)(\"(?:password|secret|apiKey|api_key|token|accessToken|privateKey)\"\\s*:\\s*\")([^\"]+)(\")")
    );

    private final TraceSpanMapper spanMapper;
    private RuntimeGuardService runtimeGuardService;

    public TraceService(@Autowired(required = false) TraceSpanMapper spanMapper) {
        this.spanMapper = spanMapper;
    }

    @Autowired(required = false)
    public void setRuntimeGuardService(RuntimeGuardService runtimeGuardService) {
        this.runtimeGuardService = runtimeGuardService;
    }

    // ===================== 1. Safe Span Recording (Never throws to break live traffic) =====================

    public String newTraceId(String prefix) {
        String p = (prefix == null || prefix.isBlank()) ? "tr" : prefix.toLowerCase(Locale.ROOT);
        return p + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    public String newSpanId() {
        return "sp_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    public String sanitizePreview(String raw) {
        if (raw == null || raw.isBlank()) return "";
        String s = raw;
        if (s.length() > 3000) s = s.substring(0, 3000) + "...(truncated)";
        // 1. Hardcoded secret redline scrubbing (always enforced even if RuntimeGuardService is null)
        s = SECRET_PATTERNS.get(0).matcher(s).replaceAll("$1[REDACTED_SECRET]");
        s = SECRET_PATTERNS.get(1).matcher(s).replaceAll("[REDACTED_SECRET]");
        s = SECRET_PATTERNS.get(2).matcher(s).replaceAll("[REDACTED_SECRET]");
        s = SECRET_PATTERNS.get(3).matcher(s).replaceAll("$1[REDACTED_SECRET]$3");
        // 2. Delegate to RuntimeGuardService PII/Secret redaction if available
        if (runtimeGuardService != null) {
            try {
                RuntimeGuardService.RedactionResult r = runtimeGuardService.redactResponseText(s, "trace_preview", false);
                if (r != null && r.redactedText() != null) s = r.redactedText();
            } catch (Exception ignored) {
            }
        }
        return s.length() > 1800 ? s.substring(0, 1800) + "..." : s;
    }

    public TraceSpan recordSpan(String traceId, String parentSpanId, String rootType, String spanKind,
                                String serviceCode, String serviceName, String operationName,
                                String actorId, String actorName, String orgCode, String orgName,
                                long startEpochMs, int durationMs, String status,
                                List<String> securityTags, String inputPreview, String outputPreview,
                                String errorCode, String errorMessage) {
        TraceSpan sp = new TraceSpan();
        sp.setSpanId(newSpanId());
        sp.setTraceId(safe(traceId, newTraceId("tr")));
        sp.setParentSpanId(safe(parentSpanId));
        sp.setRootType(safe(rootType, "MCP_CALL"));
        sp.setSpanKind(safe(spanKind, "UPSTREAM_PROXY"));
        sp.setServiceCode(safe(serviceCode));
        sp.setServiceName(safe(serviceName));
        sp.setOperationName(safe(operationName));
        sp.setActorId(safe(actorId));
        sp.setActorName(safe(actorName));
        sp.setOrgCode(safe(orgCode));
        sp.setOrgName(safe(orgName));
        sp.setStartEpochMs(startEpochMs > 0 ? startEpochMs : System.currentTimeMillis());
        sp.setDurationMs(Math.max(1, durationMs));
        sp.setStatus(safe(status, "OK"));
        sp.setSecurityTagsJson(toJsonSafe(securityTags != null ? securityTags : List.of()));
        sp.setInputPreview(sanitizePreview(inputPreview));
        sp.setOutputPreview(sanitizePreview(outputPreview));
        sp.setErrorCode(safe(errorCode));
        sp.setErrorMessage(safe(errorMessage));
        sp.setCreatedAt(LocalDateTime.now().format(DT_SEC));
        if (spanMapper != null) {
            try {
                spanMapper.insert(sp);
            } catch (Exception ignored) {
            }
        }
        return sp;
    }

    /**
     * Convenience recorder for single MCP Gateway / API Proxy calls.
     */
    public String recordMcpGatewayTrace(String traceId, String mcpCode, String mcpName, String toolName,
                                        String sourceType, String actorId, String actorName, String orgCode, String orgName,
                                        long startEpochMs, int totalLatencyMs, boolean contractBlocked, boolean ssrfBlocked,
                                        int piiHits, boolean secretHit, String inputPreview, String outputPreview,
                                        String errorCode, String errorMessage) {
        String tid = (traceId != null && !traceId.isBlank()) ? traceId : newTraceId("tr");
        String rootType = "API_WRAPPER".equalsIgnoreCase(sourceType) ? "API_PROXY" : "MCP_CALL";
        long cursor = startEpochMs > 0 ? startEpochMs : System.currentTimeMillis();
        int authMs = Math.max(2, Math.min(6, totalLatencyMs / 12 + 2));

        TraceSpan root = recordSpan(tid, "", rootType, "GATEWAY_AUTH", mcpCode, mcpName,
                "网关鉴权与上架状态核验 · " + toolName,
                actorId, actorName, orgCode, orgName, cursor, authMs, "OK",
                List.of("AUTH_OK"), inputPreview, "{\"mcpCode\":\"" + safe(mcpCode) + "\"}", "", "");
        cursor += authMs;

        if (contractBlocked) {
            recordSpan(tid, root.getSpanId(), rootType, "CONTRACT_GUARD", mcpCode, mcpName,
                    "防 Rug-Pull 契约熔断拦截 · " + toolName,
                    actorId, actorName, orgCode, orgName, cursor, Math.max(2, totalLatencyMs - authMs), "BLOCKED",
                    List.of("RUG_PULL_BLOCKED"), inputPreview, "{\"blocked\":true}",
                    safe(errorCode, "CONTRACT_DRIFT_BLOCKED"), safe(errorMessage, "契约校验失败已熔断"));
            return tid;
        }

        int cgMs = 2;
        recordSpan(tid, root.getSpanId(), rootType, "CONTRACT_GUARD", mcpCode, mcpName,
                "防 Rug-Pull 契约基线校验通过",
                actorId, actorName, orgCode, orgName, cursor, cgMs, "OK",
                List.of("CONTRACT_OK"), "{\"mcpCode\":\"" + safe(mcpCode) + "\"}", "{\"fingerprintMatch\":true}", "", "");
        cursor += cgMs;

        if (ssrfBlocked) {
            recordSpan(tid, root.getSpanId(), rootType, "SSRF_GUARD", mcpCode, mcpName,
                    "OutboundUrlGuard SSRF 出网拦截 · " + toolName,
                    actorId, actorName, orgCode, orgName, cursor, Math.max(3, totalLatencyMs - authMs - cgMs), "BLOCKED",
                    List.of("SSRF_BLOCKED"), inputPreview, "{\"blocked\":true}",
                    safe(errorCode, "SSRF_EGRESS_BLOCKED"), safe(errorMessage, "触发出网 SSRF 安全底线"));
            return tid;
        }

        int ssrfMs = "API_PROXY".equals(rootType) ? 3 : 0;
        if (ssrfMs > 0) {
            recordSpan(tid, root.getSpanId(), rootType, "SSRF_GUARD", mcpCode, mcpName,
                    "OutboundUrlGuard 出网白名单放行",
                    actorId, actorName, orgCode, orgName, cursor, ssrfMs, "OK",
                    List.of("SSRF_PASS"), "{\"sourceType\":\"API_WRAPPER\"}", "{\"decision\":\"ALLOW\"}", "", "");
            cursor += ssrfMs;
        }

        int piiMs = (piiHits > 0 || secretHit) ? 5 : 2;
        int execMs = Math.max(4, totalLatencyMs - authMs - cgMs - ssrfMs - piiMs);
        String execStatus = (errorCode != null && !errorCode.isBlank()) ? "ERROR" : "OK";
        List<String> execTags = execMs >= 500 ? List.of("SLOW_UPSTREAM") : List.of();
        recordSpan(tid, root.getSpanId(), rootType, "UPSTREAM_PROXY", mcpCode, mcpName,
                "执行工具 " + toolName,
                actorId, actorName, orgCode, orgName, cursor, execMs, execStatus,
                execTags, inputPreview, outputPreview, errorCode, errorMessage);
        cursor += execMs;

        List<String> piiTags = new ArrayList<>();
        if (piiHits > 0) piiTags.add("PII_REDACTED:" + piiHits);
        if (secretHit) piiTags.add("SECRET_REDLINE:1");
        if (piiTags.isEmpty()) piiTags.add("PII_CLEAN");
        recordSpan(tid, root.getSpanId(), rootType, "PII_REDACT", mcpCode, mcpName,
                (piiHits > 0 || secretHit) ? ("响应 PII/密钥脱敏（命中 " + Math.max(piiHits, 1) + " 处）") : "响应安全扫描（零敏感泄漏）",
                actorId, actorName, orgCode, orgName, cursor, piiMs, "OK",
                piiTags, "{\"tool\":\"" + safe(toolName) + "\"}", outputPreview, "", "");
        return tid;
    }

    /**
     * Convenience recorder for vMCP Role Bundle calls.
     */
    public String recordBundleCallTrace(String traceId, String bundleCode, String bundleName, String toolName,
                                        String targetMcpCode, String targetMcpName, boolean dynamicMode,
                                        String actorId, String actorName, String orgCode, String orgName,
                                        long startEpochMs, int totalLatencyMs, boolean isolated,
                                        int piiHits, boolean secretHit, String inputPreview, String outputPreview,
                                        String errorCode, String errorMessage) {
        String tid = (traceId != null && !traceId.isBlank()) ? traceId : newTraceId("tr");
        long cursor = startEpochMs > 0 ? startEpochMs : System.currentTimeMillis();
        int authMs = 3;
        TraceSpan root = recordSpan(tid, "", "VMCP_CALL", "GATEWAY_AUTH", bundleCode, bundleName,
                "岗位能力包 PAT 鉴权 · " + bundleCode,
                actorId, actorName, orgCode, orgName, cursor, authMs, "OK",
                List.of("PAT_AUTH_OK"), inputPreview, "{\"bundleCode\":\"" + safe(bundleCode) + "\"}", "", "");
        cursor += authMs;

        int dispMs = 5;
        List<String> dispTags = new ArrayList<>();
        if (dynamicMode) dispTags.add("DYNAMIC_SEARCH");
        if (isolated) dispTags.add("LOCAL_ISOLATION");
        TraceSpan disp = recordSpan(tid, root.getSpanId(), "VMCP_CALL", "BUNDLE_DISPATCH", bundleCode, bundleName,
                "vMCP 路由分发 → " + safe(toolName),
                actorId, actorName, orgCode, orgName, cursor, dispMs, isolated ? "BLOCKED" : "OK",
                dispTags, inputPreview, "{\"targetMcp\":\"" + safe(targetMcpCode) + "\"}",
                isolated ? "CONTRACT_DRIFT_BLOCKED" : "", isolated ? "源 MCP 已触发局部隔离" : "");
        cursor += dispMs;
        if (isolated) return tid;

        int piiMs = (piiHits > 0 || secretHit) ? 5 : 2;
        int execMs = Math.max(5, totalLatencyMs - authMs - dispMs - piiMs);
        String st = (errorCode != null && !errorCode.isBlank()) ? "ERROR" : "OK";
        recordSpan(tid, disp.getSpanId(), "VMCP_CALL", "UPSTREAM_PROXY",
                safe(targetMcpCode, bundleCode), safe(targetMcpName, bundleName),
                "底层能力执行 · " + safe(toolName),
                actorId, actorName, orgCode, orgName, cursor, execMs, st,
                execMs >= 500 ? List.of("SLOW_UPSTREAM") : List.of("CONTRACT_OK"),
                inputPreview, outputPreview, errorCode, errorMessage);
        cursor += execMs;

        List<String> piiTags = new ArrayList<>();
        if (piiHits > 0) piiTags.add("PII_REDACTED:" + piiHits);
        if (secretHit) piiTags.add("SECRET_REDLINE:1");
        if (piiTags.isEmpty()) piiTags.add("PII_CLEAN");
        recordSpan(tid, disp.getSpanId(), "VMCP_CALL", "PII_REDACT",
                safe(targetMcpCode, bundleCode), safe(targetMcpName, bundleName),
                (piiHits > 0 || secretHit) ? ("vMCP 响应脱敏（命中 " + Math.max(piiHits, 1) + " 处）") : "vMCP 响应安全放行",
                actorId, actorName, orgCode, orgName, cursor, piiMs, "OK",
                piiTags, "{\"tool\":\"" + safe(toolName) + "\"}", outputPreview, "", "");
        return tid;
    }

    /**
     * Convenience recorder for CLI Cloud Sandbox / HITL executions.
     */
    public String recordCliExecTrace(String traceId, String cliCode, String cliName, String subcommand, String riskLevel,
                                     String actorId, String actorName, String orgCode, String orgName,
                                     long startEpochMs, int durationMs, String status,
                                     boolean hitlRequired, boolean outputRedacted,
                                     String inputPreview, String outputPreview, String errorCode, String errorMessage) {
        String tid = (traceId != null && !traceId.isBlank()) ? traceId : newTraceId("tr");
        long cursor = startEpochMs > 0 ? startEpochMs : System.currentTimeMillis();
        int authMs = 3;
        TraceSpan root = recordSpan(tid, "", "CLI_EXEC", "GATEWAY_AUTH", cliCode, cliName,
                "CLI PAT 鉴权与护栏校验 · " + safe(subcommand),
                actorId, actorName, orgCode, orgName, cursor, authMs, "OK",
                List.of("PAT_AUTH_OK"), inputPreview, "{\"riskLevel\":\"" + safe(riskLevel) + "\"}", "", "");
        cursor += authMs;

        if (hitlRequired) {
            recordSpan(tid, root.getSpanId(), "CLI_EXEC", "HITL_WAIT", cliCode, cliName,
                    "高危子命令 HITL 挂起等待审批 · " + safe(subcommand),
                    actorId, actorName, orgCode, orgName, cursor, Math.max(5, durationMs), "HITL_PENDING",
                    List.of("HITL_PENDING"), inputPreview, outputPreview, errorCode, errorMessage);
            return tid;
        }

        if ("BLOCKED".equalsIgnoreCase(status)) {
            recordSpan(tid, root.getSpanId(), "CLI_EXEC", "CLI_SANDBOX", cliCode, cliName,
                    "子命令安全护栏拦截 · " + safe(subcommand),
                    actorId, actorName, orgCode, orgName, cursor, Math.max(3, durationMs), "BLOCKED",
                    List.of("CLI_GUARD_BLOCKED"), inputPreview, "{\"blocked\":true}", errorCode, errorMessage);
            return tid;
        }

        int redMs = outputRedacted ? 4 : 1;
        int runMs = Math.max(5, durationMs - authMs - redMs);
        recordSpan(tid, root.getSpanId(), "CLI_EXEC", "CLI_SANDBOX", cliCode, cliName,
                "云端沙箱隔离执行 · " + safe(subcommand),
                actorId, actorName, orgCode, orgName, cursor, runMs, safe(status, "OK"),
                List.of("SANDBOX_ISOLATED"), inputPreview, outputPreview, errorCode, errorMessage);
        cursor += runMs;

        recordSpan(tid, root.getSpanId(), "CLI_EXEC", "PII_REDACT", cliCode, cliName,
                outputRedacted ? "CLI 输出凭据与敏感信息脱敏" : "CLI 输出安全放行",
                actorId, actorName, orgCode, orgName, cursor, redMs, "OK",
                outputRedacted ? List.of("SECRET_REDLINE:1") : List.of("PII_CLEAN"),
                "{\"subcommand\":\"" + safe(subcommand) + "\"}", outputPreview, "", "");
        return tid;
    }

    // ===================== 2. Trace Listing, Filtering & Mini-Waterfall Aggregation =====================

    public Map<String, Object> listTraces(String q, String rootType, String status, boolean securityOnly,
                                          int hours, int page, int pageSize, Set<String> allowedOrgCodes) {
        List<TraceSpan> all = fetchSpans(hours, allowedOrgCodes);
        Map<String, List<TraceSpan>> byTrace = groupByTrace(all);

        String kw = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        String rt = rootType == null ? "" : rootType.trim().toUpperCase(Locale.ROOT);
        String stFilter = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);

        List<Map<String, Object>> summaries = new ArrayList<>();
        for (Map.Entry<String, List<TraceSpan>> e : byTrace.entrySet()) {
            Map<String, Object> sum = buildTraceSummary(e.getKey(), e.getValue());
            if (!rt.isEmpty() && !"ALL".equals(rt) && !rt.equalsIgnoreCase(String.valueOf(sum.get("rootType")))) continue;
            if (!stFilter.isEmpty() && !"ALL".equals(stFilter) && !stFilter.equalsIgnoreCase(String.valueOf(sum.get("status")))) continue;
            if (securityOnly && !Boolean.TRUE.equals(sum.get("hasSecurityEvent"))) continue;
            if (!kw.isEmpty()) {
                String hay = (sum.get("traceId") + " " + sum.get("serviceCode") + " " + sum.get("serviceName")
                        + " " + sum.get("operationName") + " " + sum.get("actorName") + " " + sum.get("orgName")
                        + " " + sum.get("securityTags")).toLowerCase(Locale.ROOT);
                if (!hay.contains(kw)) continue;
            }
            summaries.add(sum);
        }

        summaries.sort((a, b) -> Long.compare(
                ((Number) b.getOrDefault("startEpochMs", 0L)).longValue(),
                ((Number) a.getOrDefault("startEpochMs", 0L)).longValue()));

        // KPIs across matched traces
        List<Integer> durs = new ArrayList<>();
        long sumGovOverhead = 0;
        int secHitCount = 0;
        int abnormalCount = 0;
        Map<String, Integer> typeCounts = new LinkedHashMap<>();
        for (Map<String, Object> s : summaries) {
            durs.add(((Number) s.get("totalDurationMs")).intValue());
            sumGovOverhead += ((Number) s.get("gatewayOverheadMs")).longValue();
            if (Boolean.TRUE.equals(s.get("hasSecurityEvent"))) secHitCount++;
            String st = String.valueOf(s.get("status"));
            if ("BLOCKED".equals(st) || "ERROR".equals(st)) abnormalCount++;
            String rtype = String.valueOf(s.get("rootType"));
            typeCounts.merge(rtype, 1, Integer::sum);
        }
        int total = summaries.size();
        int p95 = percentile(durs, 95);
        int avgGov = total == 0 ? 0 : (int) Math.round(sumGovOverhead * 1.0 / total);
        double abnormalRate = total == 0 ? 0.0 : Math.round(abnormalCount * 10000.0 / total) / 100.0;

        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(100, pageSize));
        int from = Math.min((safePage - 1) * safeSize, total);
        int to = Math.min(from + safeSize, total);

        Map<String, Object> kpi = new LinkedHashMap<>();
        kpi.put("totalTraces", total);
        kpi.put("p95DurationMs", p95);
        kpi.put("avgGatewayOverheadMs", avgGov);
        kpi.put("securityHitTraces", secHitCount);
        kpi.put("abnormalTraces", abnormalCount);
        kpi.put("abnormalRatePct", abnormalRate);
        kpi.put("rootTypeBreakdown", typeCounts);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("kpi", kpi);
        out.put("items", summaries.subList(from, to));
        out.put("total", total);
        out.put("page", safePage);
        out.put("pageSize", safeSize);
        return out;
    }

    // ===================== 3. Full Waterfall Detail =====================

    public Map<String, Object> getTraceDetail(String traceId, Set<String> allowedOrgCodes) {
        if (traceId == null || traceId.isBlank()) throw new IllegalArgumentException("traceId 不能为空");
        List<TraceSpan> spans = spanMapper != null
                ? spanMapper.selectList(new QueryWrapper<TraceSpan>().eq("trace_id", traceId.trim()))
                : List.of();
        if (spans.isEmpty()) throw new NoSuchElementException("Trace 不存在：" + traceId);

        if (allowedOrgCodes != null && !allowedOrgCodes.isEmpty()) {
            boolean ok = spans.stream().anyMatch(s -> s.getOrgCode() == null || s.getOrgCode().isBlank() || allowedOrgCodes.contains(s.getOrgCode()));
            if (!ok) throw new SecurityException("当前角色数据范围无权查看该部门的 Trace 链路");
        }

        spans.sort(Comparator.comparingLong(s -> s.getStartEpochMs() != null ? s.getStartEpochMs() : 0L));
        Map<String, Object> summary = buildTraceSummary(traceId, spans);

        long minStart = spans.stream().mapToLong(s -> s.getStartEpochMs() != null ? s.getStartEpochMs() : 0L).min().orElse(0L);
        long maxEnd = spans.stream().mapToLong(s -> (s.getStartEpochMs() != null ? s.getStartEpochMs() : 0L)
                + (s.getDurationMs() != null ? s.getDurationMs() : 1)).max().orElse(minStart + 1);
        long spanWindow = Math.max(1L, maxEnd - minStart);

        // Compute depth map via parentSpanId
        Map<String, TraceSpan> byId = new HashMap<>();
        for (TraceSpan s : spans) byId.put(s.getSpanId(), s);

        String bottleneckId = null;
        int maxNonGovDur = -1;
        for (TraceSpan s : spans) {
            int d = s.getDurationMs() != null ? s.getDurationMs() : 0;
            if (!GOVERNANCE_KINDS.contains(s.getSpanKind()) && d > maxNonGovDur) {
                maxNonGovDur = d;
                bottleneckId = s.getSpanId();
            }
        }

        List<Map<String, Object>> spanViews = new ArrayList<>();
        for (TraceSpan s : spans) {
            int depth = 0;
            String cur = s.getParentSpanId();
            Set<String> seen = new HashSet<>();
            while (cur != null && !cur.isBlank() && byId.containsKey(cur) && seen.add(cur) && depth < 6) {
                depth++;
                cur = byId.get(cur).getParentSpanId();
            }
            long st = s.getStartEpochMs() != null ? s.getStartEpochMs() : minStart;
            int dur = Math.max(1, s.getDurationMs() != null ? s.getDurationMs() : 1);
            long offsetMs = Math.max(0L, st - minStart);
            double offsetPct = Math.round(offsetMs * 1000.0 / spanWindow) / 10.0;
            double widthPct = Math.max(1.5, Math.round(dur * 1000.0 / spanWindow) / 10.0);
            if (offsetPct + widthPct > 100.0) widthPct = Math.max(1.5, 100.0 - offsetPct);

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("spanId", s.getSpanId());
            m.put("parentSpanId", safe(s.getParentSpanId()));
            m.put("depth", depth);
            m.put("spanKind", safe(s.getSpanKind()));
            m.put("color", colorForKind(s.getSpanKind(), s.getStatus()));
            m.put("serviceCode", safe(s.getServiceCode()));
            m.put("serviceName", safe(s.getServiceName()));
            m.put("operationName", safe(s.getOperationName()));
            m.put("status", safe(s.getStatus(), "OK"));
            m.put("startEpochMs", st);
            m.put("offsetMs", offsetMs);
            m.put("durationMs", dur);
            m.put("offsetPct", offsetPct);
            m.put("widthPct", widthPct);
            m.put("isGovernanceOverhead", GOVERNANCE_KINDS.contains(s.getSpanKind()));
            m.put("isBottleneck", s.getSpanId().equals(bottleneckId));
            m.put("securityTags", parseTags(s.getSecurityTagsJson()));
            m.put("inputPreview", safe(s.getInputPreview()));
            m.put("outputPreview", safe(s.getOutputPreview()));
            m.put("errorCode", safe(s.getErrorCode()));
            m.put("errorMessage", safe(s.getErrorMessage()));
            m.put("createdAt", safe(s.getCreatedAt()));
            spanViews.add(m);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("summary", summary);
        out.put("totalWindowMs", spanWindow);
        out.put("bottleneckSpanId", bottleneckId);
        out.put("spans", spanViews);
        return out;
    }

    // ===================== 4. Latency & Security Risk Analytics =====================

    public Map<String, Object> getAnalytics(int hours, Set<String> allowedOrgCodes) {
        List<TraceSpan> all = fetchSpans(hours, allowedOrgCodes);

        List<Integer> govDurs = new ArrayList<>();
        Map<String, List<Integer>> opDurs = new LinkedHashMap<>();
        Map<String, String[]> opMeta = new HashMap<>(); // [serviceCode, serviceName, operationName]
        Map<String, int[]> svcRisk = new LinkedHashMap<>(); // [pii, secret, ssrf, rugPull, hitl]
        Map<String, String[]> svcMeta = new HashMap<>(); // [serviceName, orgName]
        Map<String, int[]> orgStats = new LinkedHashMap<>(); // [traces, securityHits, blocks]
        Map<String, String> orgNames = new HashMap<>();
        Map<String, List<Integer>> kindDurs = new LinkedHashMap<>();

        Set<String> seenOrgTrace = new HashSet<>();

        for (TraceSpan s : all) {
            int dur = Math.max(1, s.getDurationMs() != null ? s.getDurationMs() : 1);
            String kind = safe(s.getSpanKind());
            kindDurs.computeIfAbsent(kind, k -> new ArrayList<>()).add(dur);

            if (GOVERNANCE_KINDS.contains(kind)) {
                govDurs.add(dur);
            } else {
                String opKey = safe(s.getServiceCode()) + "|" + safe(s.getOperationName());
                opDurs.computeIfAbsent(opKey, k -> new ArrayList<>()).add(dur);
                opMeta.putIfAbsent(opKey, new String[]{safe(s.getServiceCode()), safe(s.getServiceName()), safe(s.getOperationName())});
            }

            List<String> tags = parseTags(s.getSecurityTagsJson());
            int pii = 0, sec = 0, ssrf = 0, rug = 0, hitl = 0;
            for (String tg : tags) {
                if (tg.startsWith("PII_REDACTED")) pii += parseCountSuffix(tg);
                else if (tg.startsWith("SECRET_REDLINE")) sec += parseCountSuffix(tg);
                else if ("SSRF_BLOCKED".equals(tg)) ssrf++;
                else if ("RUG_PULL_BLOCKED".equals(tg) || "LOCAL_ISOLATION".equals(tg)) rug++;
                else if (tg.startsWith("HITL_") || "CLI_GUARD_BLOCKED".equals(tg)) hitl++;
            }
            int secSum = pii + sec + ssrf + rug + hitl;
            String sc = safe(s.getServiceCode());
            if (!sc.isBlank() && secSum > 0) {
                int[] arr = svcRisk.computeIfAbsent(sc, k -> new int[5]);
                arr[0] += pii; arr[1] += sec; arr[2] += ssrf; arr[3] += rug; arr[4] += hitl;
                svcMeta.putIfAbsent(sc, new String[]{safe(s.getServiceName(), sc), safe(s.getOrgName(), "平台默认组织")});
            }

            String oc = safe(s.getOrgCode(), "DEFAULT");
            orgNames.putIfAbsent(oc, safe(s.getOrgName(), oc));
            int[] oa = orgStats.computeIfAbsent(oc, k -> new int[3]);
            if (seenOrgTrace.add(oc + "|" + s.getTraceId())) oa[0]++;
            oa[1] += secSum;
            if ("BLOCKED".equalsIgnoreCase(s.getStatus())) oa[2]++;
        }

        // Slow operations Top 8
        List<Map<String, Object>> slowTools = new ArrayList<>();
        for (Map.Entry<String, List<Integer>> e : opDurs.entrySet()) {
            String[] meta = opMeta.get(e.getKey());
            List<Integer> ds = e.getValue();
            int p95 = percentile(ds, 95);
            int p99 = percentile(ds, 99);
            int avg = (int) Math.round(ds.stream().mapToInt(Integer::intValue).average().orElse(0));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("serviceCode", meta[0]);
            m.put("serviceName", meta[1]);
            m.put("operationName", meta[2]);
            m.put("calls", ds.size());
            m.put("avgMs", avg);
            m.put("p95Ms", p95);
            m.put("p99Ms", p99);
            slowTools.add(m);
        }
        slowTools.sort((a, b) -> Integer.compare(((Number) b.get("p95Ms")).intValue(), ((Number) a.get("p95Ms")).intValue()));
        if (slowTools.size() > 8) slowTools = new ArrayList<>(slowTools.subList(0, 8));

        // Risk services Top 8
        List<Map<String, Object>> riskServices = new ArrayList<>();
        int totalBlocks = 0;
        for (Map.Entry<String, int[]> e : svcRisk.entrySet()) {
            int[] a = e.getValue();
            int tot = a[0] + a[1] + a[2] + a[3] + a[4];
            totalBlocks += a[2] + a[3] + a[4];
            String[] meta = svcMeta.get(e.getKey());
            String riskLvl = (a[3] > 0 || a[1] > 0 || a[2] > 0) ? "HIGH" : (tot >= 2 ? "MEDIUM" : "CONTROLLED");
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("serviceCode", e.getKey());
            m.put("serviceName", meta[0]);
            m.put("orgName", meta[1]);
            m.put("piiHits", a[0]);
            m.put("secretRedlineHits", a[1]);
            m.put("ssrfBlocks", a[2]);
            m.put("rugPullBlocks", a[3]);
            m.put("hitlOrGuardHits", a[4]);
            m.put("totalSecurityHits", tot);
            m.put("riskLevel", riskLvl);
            riskServices.add(m);
        }
        riskServices.sort((a, b) -> Integer.compare(((Number) b.get("totalSecurityHits")).intValue(), ((Number) a.get("totalSecurityHits")).intValue()));
        if (riskServices.size() > 8) riskServices = new ArrayList<>(riskServices.subList(0, 8));

        List<Map<String, Object>> orgList = new ArrayList<>();
        for (Map.Entry<String, int[]> e : orgStats.entrySet()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("orgCode", e.getKey());
            m.put("orgName", orgNames.get(e.getKey()));
            m.put("traceCount", e.getValue()[0]);
            m.put("securityHits", e.getValue()[1]);
            m.put("blockedCount", e.getValue()[2]);
            orgList.add(m);
        }
        orgList.sort((a, b) -> Integer.compare(((Number) b.get("securityHits")).intValue(), ((Number) a.get("securityHits")).intValue()));

        List<Map<String, Object>> stageBreakdown = new ArrayList<>();
        for (Map.Entry<String, List<Integer>> e : kindDurs.entrySet()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("spanKind", e.getKey());
            m.put("color", colorForKind(e.getKey(), "OK"));
            m.put("count", e.getValue().size());
            m.put("avgMs", (int) Math.round(e.getValue().stream().mapToInt(Integer::intValue).average().orElse(0)));
            m.put("p95Ms", percentile(e.getValue(), 95));
            stageBreakdown.add(m);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("gatewayGovernanceP99Ms", percentile(govDurs, 99));
        out.put("slowestToolP95Ms", slowTools.isEmpty() ? 0 : slowTools.get(0).get("p95Ms"));
        out.put("slowestToolName", slowTools.isEmpty() ? "-" : slowTools.get(0).get("operationName"));
        out.put("highRiskServiceCount", riskServices.size());
        out.put("blockedRiskCount", totalBlocks);
        out.put("slowTools", slowTools);
        out.put("riskServices", riskServices);
        out.put("orgRiskBreakdown", orgList);
        out.put("stageBreakdown", stageBreakdown);
        return out;
    }

    // ===================== Helpers =====================

    private List<TraceSpan> fetchSpans(int hours, Set<String> allowedOrgCodes) {
        if (spanMapper == null) return List.of();
        QueryWrapper<TraceSpan> qw = new QueryWrapper<>();
        if (hours > 0) {
            String cutoff = LocalDateTime.now().minusHours(hours).format(DT_SEC);
            qw.ge("created_at", cutoff);
        }
        qw.orderByDesc("start_epoch_ms");
        List<TraceSpan> list = spanMapper.selectList(qw);
        if (allowedOrgCodes == null || allowedOrgCodes.isEmpty()) return list;
        List<TraceSpan> filtered = new ArrayList<>();
        for (TraceSpan s : list) {
            if (s.getOrgCode() == null || s.getOrgCode().isBlank() || allowedOrgCodes.contains(s.getOrgCode())) {
                filtered.add(s);
            }
        }
        return filtered;
    }

    private Map<String, List<TraceSpan>> groupByTrace(List<TraceSpan> spans) {
        Map<String, List<TraceSpan>> map = new LinkedHashMap<>();
        for (TraceSpan s : spans) {
            map.computeIfAbsent(s.getTraceId(), k -> new ArrayList<>()).add(s);
        }
        return map;
    }

    private Map<String, Object> buildTraceSummary(String traceId, List<TraceSpan> spans) {
        List<TraceSpan> ordered = new ArrayList<>(spans);
        ordered.sort(Comparator.comparingLong(s -> s.getStartEpochMs() != null ? s.getStartEpochMs() : 0L));
        TraceSpan first = ordered.get(0);
        TraceSpan primaryOp = ordered.stream()
                .filter(s -> !GOVERNANCE_KINDS.contains(s.getSpanKind()))
                .findFirst().orElse(ordered.get(ordered.size() - 1));

        long minStart = ordered.stream().mapToLong(s -> s.getStartEpochMs() != null ? s.getStartEpochMs() : 0L).min().orElse(0L);
        long maxEnd = ordered.stream().mapToLong(s -> (s.getStartEpochMs() != null ? s.getStartEpochMs() : 0L)
                + (s.getDurationMs() != null ? s.getDurationMs() : 1)).max().orElse(minStart + 1);
        int totalDur = (int) Math.max(1L, maxEnd - minStart);

        int govOverhead = 0;
        String aggStatus = "OK";
        LinkedHashSet<String> tags = new LinkedHashSet<>();
        boolean hasSecEvent = false;
        int sumDurForBars = Math.max(1, ordered.stream().mapToInt(s -> Math.max(1, s.getDurationMs() != null ? s.getDurationMs() : 1)).sum());
        List<Map<String, Object>> stageBars = new ArrayList<>();

        for (TraceSpan s : ordered) {
            int d = Math.max(1, s.getDurationMs() != null ? s.getDurationMs() : 1);
            if (GOVERNANCE_KINDS.contains(s.getSpanKind())) govOverhead += d;
            String st = safe(s.getStatus(), "OK");
            if ("BLOCKED".equalsIgnoreCase(st)) { aggStatus = "BLOCKED"; hasSecEvent = true; }
            else if ("ERROR".equalsIgnoreCase(st) && !"BLOCKED".equals(aggStatus)) aggStatus = "ERROR";
            else if ("HITL_PENDING".equalsIgnoreCase(st) && "OK".equals(aggStatus)) { aggStatus = "HITL_PENDING"; hasSecEvent = true; }

            for (String tg : parseTags(s.getSecurityTagsJson())) {
                if (!"AUTH_OK".equals(tg) && !"PAT_AUTH_OK".equals(tg) && !"APP_KEY_OK".equals(tg) && !"PII_CLEAN".equals(tg)) {
                    tags.add(tg);
                }
                if (tg.startsWith("PII_REDACTED") || tg.startsWith("SECRET_REDLINE")
                        || tg.contains("BLOCKED") || tg.contains("HITL") || tg.contains("ISOLATION")) {
                    hasSecEvent = true;
                }
            }
            Map<String, Object> bar = new LinkedHashMap<>();
            bar.put("spanKind", safe(s.getSpanKind()));
            bar.put("color", colorForKind(s.getSpanKind(), st));
            bar.put("durationMs", d);
            bar.put("widthPct", Math.max(6.0, Math.round(d * 1000.0 / sumDurForBars) / 10.0));
            stageBars.add(bar);
        }

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("traceId", traceId);
        m.put("rootType", safe(first.getRootType(), "MCP_CALL"));
        m.put("serviceCode", safe(primaryOp.getServiceCode(), safe(first.getServiceCode())));
        m.put("serviceName", safe(primaryOp.getServiceName(), safe(first.getServiceName())));
        m.put("operationName", safe(primaryOp.getOperationName(), safe(first.getOperationName())));
        m.put("actorId", safe(first.getActorId()));
        m.put("actorName", safe(first.getActorName(), "匿名调用"));
        m.put("orgCode", safe(first.getOrgCode()));
        m.put("orgName", safe(first.getOrgName(), "平台默认组织"));
        m.put("startEpochMs", minStart);
        m.put("startedAt", safe(first.getCreatedAt()));
        m.put("totalDurationMs", totalDur);
        m.put("gatewayOverheadMs", govOverhead);
        m.put("gatewayOverheadPct", Math.min(100.0, Math.round(govOverhead * 1000.0 / Math.max(1, totalDur)) / 10.0));
        m.put("spanCount", ordered.size());
        m.put("status", aggStatus);
        m.put("hasSecurityEvent", hasSecEvent);
        m.put("securityTags", new ArrayList<>(tags));
        m.put("stageBars", stageBars);
        return m;
    }

    private static int percentile(List<Integer> values, int p) {
        if (values == null || values.isEmpty()) return 0;
        List<Integer> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int idx = (int) Math.ceil((p / 100.0) * sorted.size()) - 1;
        return sorted.get(Math.max(0, Math.min(sorted.size() - 1, idx)));
    }

    private static int parseCountSuffix(String tag) {
        int i = tag.lastIndexOf(':');
        if (i < 0) return 1;
        try { return Math.max(1, Integer.parseInt(tag.substring(i + 1).trim())); }
        catch (Exception e) { return 1; }
    }

    private static String colorForKind(String kind, String status) {
        if ("BLOCKED".equalsIgnoreCase(status) || "ERROR".equalsIgnoreCase(status)) return "#DC2626";
        return switch (safe(kind)) {
            case "GATEWAY_AUTH" -> "#2563EB";
            case "BUNDLE_DISPATCH" -> "#7C3AED";
            case "CONTRACT_GUARD" -> "#059669";
            case "SSRF_GUARD" -> "#0891B2";
            case "UPSTREAM_PROXY", "CLI_SANDBOX" -> "#10B981";
            case "HITL_WAIT" -> "#F59E0B";
            case "PII_REDACT" -> "#D97706";
            default -> "#64748B";
        };
    }

    private static List<String> parseTags(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return JSON.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private static String toJsonSafe(Object o) {
        try { return JSON.writeValueAsString(o); }
        catch (Exception e) { return "[]"; }
    }

    private static String safe(String v) { return v == null ? "" : v; }
    private static String safe(String v, String fb) { return (v == null || v.isBlank()) ? fb : v; }
}
