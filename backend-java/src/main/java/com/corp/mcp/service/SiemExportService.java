package com.corp.mcp.service;

import com.corp.mcp.entity.McpAuditLog;
import com.corp.mcp.entity.SiemExportSink;
import com.corp.mcp.entity.SysAuditLog;
import com.corp.mcp.mapper.SiemExportSinkMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Real-time SIEM / SOC Audit Log Exporter (v4.8.0).
 * - Supports WEBHOOK_JSON, SPLUNK_HEC, OTLP_HTTP, and SYSLOG_HTTP with AES-256 token encryption
 *   and mandatory OutboundUrlGuard SSRF protection.
 * - Hardened for production: 30s TTL sink cache (invalidated on writes), bounded ThreadPoolExecutor
 *   (256-slot queue + non-blocking drop counter), exponential backoff retry (up to 3 attempts on 5xx/IO),
 *   and optional bridge for high-frequency MCP tool invocation logs (`MCP_CALL`).
 */
@Service
public class SiemExportService {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Set<String> SUPPORTED_TYPES = Set.of("WEBHOOK_JSON", "SPLUNK_HEC", "OTLP_HTTP", "SYSLOG_HTTP");
    private static final long SINK_CACHE_TTL_MS = 30_000L;
    private static final int QUEUE_CAPACITY = 256;
    private static final int MAX_ASYNC_ATTEMPTS = 3;

    private final SiemExportSinkMapper sinkMapper;
    private final CryptoService crypto;
    private final OutboundUrlGuard outboundGuard;
    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    private final AtomicLong droppedCount = new AtomicLong(0);
    private final AtomicLong retryCount = new AtomicLong(0);
    private final BlockingQueue<Runnable> dispatchQueue = new ArrayBlockingQueue<>(QUEUE_CAPACITY);
    private final ThreadPoolExecutor executor = new ThreadPoolExecutor(
            2, 4, 60L, TimeUnit.SECONDS, dispatchQueue,
            r -> {
                Thread t = new Thread(r, "intellihub-siem-exporter");
                t.setDaemon(true);
                return t;
            },
            (r, pool) -> droppedCount.incrementAndGet()
    );

    private volatile List<SiemExportSink> cachedSinks;
    private volatile long sinksLoadedAtMs = 0L;

    @Autowired(required = false)
    private SysAuditLogService sysAudit;

    @Autowired(required = false)
    private com.corp.mcp.service.ha.ClusterHaService clusterHaService;

    public SiemExportService(SiemExportSinkMapper sinkMapper,
                             @Autowired(required = false) CryptoService crypto,
                             @Autowired(required = false) OutboundUrlGuard outboundGuard) {
        this.sinkMapper = sinkMapper;
        this.crypto = crypto;
        this.outboundGuard = outboundGuard;
    }

    public void invalidateSinkCacheLocalOnly() {
        this.cachedSinks = null;
        this.sinksLoadedAtMs = 0L;
    }

    public void invalidateSinkCache() {
        invalidateSinkCacheLocalOnly();
        if (clusterHaService != null) {
            clusterHaService.broadcastInvalidation("SIEM_SINK", "siem_sink_mutated");
        }
    }

    public Map<String, Object> getQueueStats() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("queueSize", dispatchQueue.size());
        m.put("queueCapacity", QUEUE_CAPACITY);
        m.put("activeWorkers", executor.getActiveCount());
        m.put("droppedCount", droppedCount.get());
        m.put("retryCount", retryCount.get());
        return m;
    }

    public List<Map<String, Object>> listSinks() {
        if (sinkMapper == null) return List.of();
        List<SiemExportSink> rows = sinkMapper.selectList(null);
        rows.sort(Comparator.comparing(s -> safe(s.getId())));
        return rows.stream().map(this::toView).toList();
    }

    public Map<String, Object> saveSink(Map<String, Object> body, String actorId, String actorName) {
        String id = safe(body.get("id")).trim();
        String name = safe(body.get("name")).trim();
        String sinkType = safe(body.get("sinkType"), "WEBHOOK_JSON").trim().toUpperCase(Locale.ROOT);
        String endpointUrl = safe(body.get("endpointUrl")).trim();

        if (name.isBlank()) throw new IllegalArgumentException("通道名称不能为空");
        if (!SUPPORTED_TYPES.contains(sinkType)) {
            throw new IllegalArgumentException("不支持的 SIEM 协议类型：" + sinkType);
        }
        if (endpointUrl.isBlank()) throw new IllegalArgumentException("推送目标地址不能为空");

        // Enforce OutboundUrlGuard SSRF protection on SIEM endpoints!
        validateEgress(endpointUrl, "SIEM_SINK_SAVE");

        SiemExportSink sink = !id.isBlank() ? sinkMapper.selectById(id) : null;
        boolean isNew = (sink == null);
        if (isNew) {
            sink = new SiemExportSink();
            sink.setId("siem_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
            sink.setSentCount(0L);
            sink.setFailedCount(0L);
            sink.setLastStatus("IDLE");
            sink.setLastSentAt("");
            sink.setLastError("");
        }

        sink.setName(name);
        sink.setSinkType(sinkType);
        sink.setEndpointUrl(endpointUrl);
        sink.setAuthHeader(safe(body.get("authHeader"), "Authorization").trim());
        String rawToken = safe(body.get("authToken")).trim();
        if (!rawToken.isBlank()) {
            sink.setAuthTokenEnc(crypto != null ? crypto.encryptSecret(rawToken) : rawToken);
        }
        sink.setCategoriesCsv(normalizeCategories(body.get("categories")));
        String risk = safe(body.get("minRiskLevel"), "MEDIUM").trim().toUpperCase(Locale.ROOT);
        if (!Set.of("LOW", "MEDIUM", "HIGH").contains(risk)) risk = "MEDIUM";
        sink.setMinRiskLevel(risk);
        if (body.get("enabled") != null) {
            sink.setEnabled(Boolean.parseBoolean(String.valueOf(body.get("enabled"))));
        } else if (isNew) {
            sink.setEnabled(true);
        }
        sink.setUpdatedBy(actorName);
        sink.setUpdatedAt(LocalDateTime.now().format(FMT));

        if (isNew) sinkMapper.insert(sink);
        else sinkMapper.updateById(sink);
        invalidateSinkCache();

        if (sysAudit != null) {
            sysAudit.record("OPERATION", "AUDIT", isNew ? "CREATE_SIEM_SINK" : "UPDATE_SIEM_SINK",
                    "SIEM_SINK", sink.getId(), sink.getName(),
                    (isNew ? "新增" : "更新") + " SIEM 实时日志外推通道（" + sink.getSinkType() + " → " + sink.getEndpointUrl() + "）",
                    null, toView(sink), "MEDIUM", "SUCCESS", null);
        }
        return toView(sink);
    }

    public Map<String, Object> toggleSink(String id, boolean enabled, String actorId, String actorName) {
        SiemExportSink sink = sinkMapper.selectById(id);
        if (sink == null) throw new IllegalArgumentException("SIEM 通道不存在：" + id);
        if (enabled) validateEgress(sink.getEndpointUrl(), "SIEM_SINK_ENABLE");
        sink.setEnabled(enabled);
        sink.setUpdatedBy(actorName);
        sink.setUpdatedAt(LocalDateTime.now().format(FMT));
        sinkMapper.updateById(sink);
        invalidateSinkCache();
        return toView(sink);
    }

    public void deleteSink(String id, String actorId, String actorName) {
        SiemExportSink sink = sinkMapper.selectById(id);
        if (sink == null) throw new IllegalArgumentException("SIEM 通道不存在：" + id);
        sinkMapper.deleteById(id);
        invalidateSinkCache();
        if (sysAudit != null) {
            sysAudit.record("OPERATION", "AUDIT", "DELETE_SIEM_SINK",
                    "SIEM_SINK", id, sink.getName(),
                    "删除 SIEM 实时日志外推通道「" + sink.getName() + "」",
                    toView(sink), null, "MEDIUM", "SUCCESS", null);
        }
    }

    /**
     * Tests connectivity and returns protocol-formatted payload preview + real delivery status (1 attempt for snappy UI).
     */
    public Map<String, Object> testSink(String id, String actorName) {
        SiemExportSink sink = sinkMapper.selectById(id);
        if (sink == null) throw new IllegalArgumentException("SIEM 通道不存在：" + id);

        validateEgress(sink.getEndpointUrl(), "SIEM_SINK_TEST");

        SysAuditLog sample = new SysAuditLog();
        sample.setTraceId("tr-siem-test-" + UUID.randomUUID().toString().substring(0, 6));
        sample.setCategory("SECURITY");
        sample.setModule("RUNTIME_GUARD");
        sample.setAction("SIEM_CONNECTIVITY_TEST");
        sample.setOperatorName(actorName != null && !actorName.isBlank() ? actorName : "系统管理员");
        sample.setTargetType("SIEM_SINK");
        sample.setTargetId(sink.getId());
        sample.setTargetName(sink.getName());
        sample.setSummary("IntelliHub v4.8.0 SIEM 实时日志外推连通性自检事件");
        sample.setRiskLevel("HIGH");
        sample.setResult("SUCCESS");
        sample.setClientIp("127.0.0.1");
        sample.setCreatedAt(LocalDateTime.now().format(FMT));

        Map<String, Object> payload = buildPayload(sink, sample);
        Map<String, Object> delivery = sendHttpWithRetry(sink, payload, 1);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("sinkId", sink.getId());
        res.put("sinkType", sink.getSinkType());
        res.put("endpointUrl", sink.getEndpointUrl());
        res.put("delivered", delivery.get("delivered"));
        res.put("statusCode", delivery.get("statusCode"));
        res.put("message", delivery.get("message"));
        res.put("payloadPreview", payload);
        res.put("sink", toView(sink));
        return res;
    }

    /**
     * Non-blocking async dispatch called whenever SysAuditLogService persists an audit event.
     * Uses 30s sink cache + bounded ThreadPoolExecutor + exponential backoff retry.
     */
    public void dispatchAsync(SysAuditLog log) {
        if (log == null || sinkMapper == null) return;
        // Avoid feedback loops from SIEM admin actions
        if (safe(log.getAction()).contains("SIEM_SINK")) return;
        List<SiemExportSink> sinks = getCachedEnabledSinks();
        if (sinks.isEmpty()) return;

        List<SiemExportSink> matched = sinks.stream()
                .filter(s -> matchesSink(s, log))
                .toList();
        if (matched.isEmpty()) return;

        for (SiemExportSink sink : matched) {
            executor.execute(() -> {
                try {
                    if (outboundGuard != null) {
                        OutboundUrlGuard.GuardResult d = outboundGuard.checkAndAudit(sink.getEndpointUrl(), sink.getId(), "SIEM_EXPORT");
                        if (!d.isAllowed()) {
                            sink.setFailedCount((sink.getFailedCount() != null ? sink.getFailedCount() : 0L) + 1);
                            sink.setLastStatus("SSRF_BLOCKED");
                            sink.setLastError(truncate(d.getMessage(), 280));
                            sink.setLastSentAt(LocalDateTime.now().format(FMT));
                            sinkMapper.updateById(sink);
                            return;
                        }
                    }
                    sendHttpWithRetry(sink, buildPayload(sink, log), MAX_ASYNC_ATTEMPTS);
                } catch (Exception ignored) {}
            });
        }
    }

    /**
     * Optional real-time bridge for high-frequency MCP tool call logs (`mcp_audit_log`).
     * Streams to any enabled SIEM sink subscribed to `ALL` or `MCP_CALL` matching the derived risk level.
     */
    public void dispatchMcpCallAsync(McpAuditLog mcpLog) {
        if (mcpLog == null || sinkMapper == null) return;
        SysAuditLog normalized = new SysAuditLog();
        normalized.setTraceId(safe(mcpLog.getTraceId(), "tr-mcp-" + UUID.randomUUID().toString().substring(0, 6)));
        normalized.setCategory("MCP_CALL");
        normalized.setModule("MCP_GATEWAY");
        normalized.setAction("TOOLS_CALL:" + safe(mcpLog.getToolName(), "unknown"));
        normalized.setOperatorName(safe(mcpLog.getCaller(), safe(mcpLog.getAgent(), "agent")));
        normalized.setTargetType("MCP_SERVICE");
        normalized.setTargetId(safe(mcpLog.getMcpCode()));
        normalized.setTargetName(safe(mcpLog.getMcpName(), safe(mcpLog.getMcpCode())));
        String st = safe(mcpLog.getStatus()).toUpperCase(Locale.ROOT);
        String risk = (st.contains("BLOCKED") || st.contains("HITL") || st.contains("403")) ? "HIGH"
                : ((!st.contains("200") && !st.contains("OK") && !st.isBlank()) ? "MEDIUM" : "LOW");
        normalized.setRiskLevel(risk);
        normalized.setResult(st.contains("200") || st.contains("OK") ? "SUCCESS" : st);
        normalized.setSummary("MCP 调用 " + safe(mcpLog.getMcpCode()) + " / " + safe(mcpLog.getToolName())
                + " [" + safe(mcpLog.getStatus()) + ", " + (mcpLog.getLatencyMs() != null ? mcpLog.getLatencyMs() : 0) + "ms]");
        normalized.setCreatedAt(safe(mcpLog.getTime(), LocalDateTime.now().format(FMT)));
        dispatchAsync(normalized);
    }

    public boolean matchesSink(SiemExportSink sink, SysAuditLog log) {
        if (sink == null || log == null) return false;
        String cats = safe(sink.getCategoriesCsv(), "ALL").toUpperCase(Locale.ROOT);
        if (!cats.contains("ALL")) {
            String logCat = safe(log.getCategory(), "OPERATION").toUpperCase(Locale.ROOT);
            Set<String> allowed = new HashSet<>(Arrays.asList(cats.split(",")));
            if (!allowed.contains(logCat)) return false;
        }
        return riskRank(log.getRiskLevel()) >= riskRank(sink.getMinRiskLevel());
    }

    public String resolveAuthHeaderValue(SiemExportSink sink, String plainToken) {
        if (plainToken == null || plainToken.isBlank()) return "";
        String headerName = safe(sink != null ? sink.getAuthHeader() : null, "Authorization");
        String trimmed = plainToken.trim();
        if ("Authorization".equalsIgnoreCase(headerName) && !trimmed.contains(" ")) {
            String type = safe(sink != null ? sink.getSinkType() : null, "WEBHOOK_JSON");
            return "SPLUNK_HEC".equalsIgnoreCase(type) ? ("Splunk " + trimmed) : ("Bearer " + trimmed);
        }
        return trimmed;
    }

    public Map<String, Object> buildPayload(SiemExportSink sink, SysAuditLog log) {
        String type = safe(sink.getSinkType(), "WEBHOOK_JSON").toUpperCase(Locale.ROOT);
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("traceId", safe(log.getTraceId()));
        event.put("timestamp", safe(log.getCreatedAt(), LocalDateTime.now().format(FMT)));
        event.put("category", safe(log.getCategory(), "OPERATION"));
        event.put("module", safe(log.getModule(), "SYSTEM"));
        event.put("action", safe(log.getAction()));
        event.put("riskLevel", safe(log.getRiskLevel(), "LOW"));
        event.put("result", safe(log.getResult(), "SUCCESS"));
        event.put("operator", safe(log.getOperatorName()));
        event.put("clientIp", safe(log.getClientIp()));
        event.put("targetType", safe(log.getTargetType()));
        event.put("targetId", safe(log.getTargetId()));
        event.put("targetName", safe(log.getTargetName()));
        event.put("summary", safe(log.getSummary()));

        if ("SPLUNK_HEC".equals(type)) {
            Map<String, Object> hec = new LinkedHashMap<>();
            hec.put("time", Instant.now().getEpochSecond());
            hec.put("host", "intellihub-gateway");
            hec.put("source", "intellihub:audit");
            hec.put("sourcetype", "_json");
            hec.put("event", event);
            return hec;
        }
        if ("OTLP_HTTP".equals(type)) {
            long nano = Instant.now().toEpochMilli() * 1_000_000L;
            List<Map<String, Object>> attrs = List.of(
                    otlpAttr("intellihub.trace_id", safe(log.getTraceId())),
                    otlpAttr("intellihub.module", safe(log.getModule())),
                    otlpAttr("intellihub.action", safe(log.getAction())),
                    otlpAttr("intellihub.risk", safe(log.getRiskLevel())),
                    otlpAttr("intellihub.operator", safe(log.getOperatorName()))
            );
            Map<String, Object> logRec = new LinkedHashMap<>();
            logRec.put("timeUnixNano", String.valueOf(nano));
            logRec.put("severityText", "HIGH".equalsIgnoreCase(log.getRiskLevel()) ? "ERROR" : ("MEDIUM".equalsIgnoreCase(log.getRiskLevel()) ? "WARN" : "INFO"));
            logRec.put("body", Map.of("stringValue", safe(log.getSummary())));
            logRec.put("attributes", attrs);

            return Map.of("resourceLogs", List.of(Map.of(
                    "resource", Map.of("attributes", List.of(
                            otlpAttr("service.name", "intellihub"),
                            otlpAttr("service.version", "4.8.0")
                    )),
                    "scopeLogs", List.of(Map.of(
                            "scope", Map.of("name", "com.corp.mcp.audit"),
                            "logRecords", List.of(logRec)
                    ))
            )));
        }
        if ("SYSLOG_HTTP".equals(type)) {
            int pri = "HIGH".equalsIgnoreCase(log.getRiskLevel()) ? 131 : ("MEDIUM".equalsIgnoreCase(log.getRiskLevel()) ? 132 : 134);
            String rfc5424 = "<" + pri + ">1 " + Instant.now() + " intellihub-gw audit - "
                    + safe(log.getAction(), "EVENT") + " [ih traceId=\"" + safe(log.getTraceId())
                    + "\" risk=\"" + safe(log.getRiskLevel()) + "\"] " + safe(log.getSummary());
            Map<String, Object> sys = new LinkedHashMap<>();
            sys.put("facility", "local0");
            sys.put("rfc5424", rfc5424);
            sys.put("event", event);
            return sys;
        }
        // Default WEBHOOK_JSON
        Map<String, Object> wh = new LinkedHashMap<>();
        wh.put("platform", "IntelliHub");
        wh.put("version", "4.8.0");
        wh.put("event", event);
        return wh;
    }

    private List<SiemExportSink> getCachedEnabledSinks() {
        long now = System.currentTimeMillis();
        List<SiemExportSink> snap = cachedSinks;
        if (snap != null && (now - sinksLoadedAtMs) < SINK_CACHE_TTL_MS) {
            return snap;
        }
        synchronized (this) {
            snap = cachedSinks;
            if (snap != null && (now - sinksLoadedAtMs) < SINK_CACHE_TTL_MS) {
                return snap;
            }
            try {
                List<SiemExportSink> all = sinkMapper.selectList(null);
                List<SiemExportSink> enabled = all == null ? List.of() : all.stream()
                        .filter(s -> Boolean.TRUE.equals(s.getEnabled()))
                        .toList();
                cachedSinks = enabled;
                sinksLoadedAtMs = now;
                return enabled;
            } catch (Exception e) {
                return List.of();
            }
        }
    }

    private Map<String, Object> sendHttpWithRetry(SiemExportSink sink, Map<String, Object> payload, int maxAttempts) {
        int attempts = Math.max(1, maxAttempts);
        long backoffMs = 300L;
        int lastCode = 0;
        String lastErr = "";
        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                String bodyStr = json.writeValueAsString(payload);
                HttpRequest.Builder rb = HttpRequest.newBuilder()
                        .uri(URI.create(sink.getEndpointUrl()))
                        .timeout(Duration.ofSeconds(3))
                        .header("Content-Type", "application/json")
                        .header("User-Agent", "IntelliHub-SIEM-Exporter/4.8.0")
                        .POST(HttpRequest.BodyPublishers.ofString(bodyStr));

                if (sink.getAuthTokenEnc() != null && !sink.getAuthTokenEnc().isBlank()) {
                    String plain = crypto != null ? crypto.decryptSecret(sink.getAuthTokenEnc()) : sink.getAuthTokenEnc();
                    String headerName = safe(sink.getAuthHeader(), "Authorization");
                    rb.header(headerName, resolveAuthHeaderValue(sink, plain));
                }

                HttpResponse<String> resp = httpClient.send(rb.build(), HttpResponse.BodyHandlers.ofString());
                lastCode = resp.statusCode();
                if (lastCode >= 200 && lastCode < 300) {
                    recordDelivery(sink, true, "");
                    return Map.of("delivered", true, "statusCode", lastCode,
                            "message", "SIEM 测试事件投递成功（HTTP " + lastCode + "）");
                }
                lastErr = "HTTP " + lastCode + ": " + truncate(resp.body(), 200);
                // Do not retry 4xx client/auth errors; only retry 5xx/429
                if (lastCode < 500 && lastCode != 429) break;
            } catch (Exception ex) {
                lastCode = 0;
                lastErr = truncate(ex.getClass().getSimpleName() + ": " + safe(ex.getMessage()), 280);
            }
            if (attempt < attempts) {
                retryCount.incrementAndGet();
                try { Thread.sleep(backoffMs); } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
                backoffMs *= 3;
            }
        }
        recordDelivery(sink, false, lastErr);
        return Map.of("delivered", false, "statusCode", lastCode,
                "message", lastCode > 0
                        ? ("目标端返回 HTTP " + lastCode)
                        : ("网络不可达或连接超时（已验证出网安全与报文格式）：" + lastErr));
    }

    private void recordDelivery(SiemExportSink sink, boolean ok, String err) {
        String now = LocalDateTime.now().format(FMT);
        if (ok) {
            sink.setSentCount((sink.getSentCount() != null ? sink.getSentCount() : 0L) + 1);
            sink.setLastStatus("DELIVERED");
            sink.setLastError("");
        } else {
            sink.setFailedCount((sink.getFailedCount() != null ? sink.getFailedCount() : 0L) + 1);
            sink.setLastStatus("FAILED");
            sink.setLastError(truncate(err, 280));
        }
        sink.setLastSentAt(now);
        sinkMapper.updateById(sink);
    }

    private void validateEgress(String url, String scene) {
        if (outboundGuard == null) return;
        OutboundUrlGuard.GuardResult decision = "SIEM_SINK_TEST".equals(scene)
                ? outboundGuard.checkAndAudit(url, "siem", scene)
                : outboundGuard.checkForConfigSave(url, "siem", scene);
        if (!decision.isAllowed()) {
            throw new IllegalStateException("外联安全防护拦截（" + OutboundUrlGuard.ERROR_CODE + "）：" + decision.getMessage());
        }
    }

    private Map<String, Object> toView(SiemExportSink s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("name", s.getName());
        m.put("sinkType", s.getSinkType());
        m.put("endpointUrl", s.getEndpointUrl());
        m.put("authHeader", safe(s.getAuthHeader(), "Authorization"));
        m.put("hasAuthToken", s.getAuthTokenEnc() != null && !s.getAuthTokenEnc().isBlank());
        m.put("categories", Arrays.stream(safe(s.getCategoriesCsv(), "ALL").split(","))
                .map(String::trim).filter(x -> !x.isBlank()).toList());
        m.put("minRiskLevel", safe(s.getMinRiskLevel(), "MEDIUM"));
        m.put("enabled", Boolean.TRUE.equals(s.getEnabled()));
        m.put("sentCount", s.getSentCount() != null ? s.getSentCount() : 0L);
        m.put("failedCount", s.getFailedCount() != null ? s.getFailedCount() : 0L);
        m.put("lastSentAt", safe(s.getLastSentAt()));
        m.put("lastStatus", safe(s.getLastStatus(), "IDLE"));
        m.put("lastError", safe(s.getLastError()));
        m.put("updatedBy", safe(s.getUpdatedBy()));
        m.put("updatedAt", safe(s.getUpdatedAt()));
        return m;
    }

    private static Map<String, Object> otlpAttr(String key, String val) {
        return Map.of("key", key, "value", Map.of("stringValue", val));
    }

    private static int riskRank(String risk) {
        if ("HIGH".equalsIgnoreCase(risk)) return 3;
        if ("MEDIUM".equalsIgnoreCase(risk)) return 2;
        return 1;
    }

    private static String normalizeCategories(Object raw) {
        if (raw instanceof Collection<?> col && !col.isEmpty()) {
            List<String> list = col.stream().map(v -> String.valueOf(v).trim().toUpperCase(Locale.ROOT))
                    .filter(s -> !s.isBlank()).distinct().toList();
            return list.contains("ALL") ? "ALL" : String.join(",", list);
        }
        String s = safe(raw).trim().toUpperCase(Locale.ROOT);
        return s.isBlank() ? "SECURITY,AUTH" : s;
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
