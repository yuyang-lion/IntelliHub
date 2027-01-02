package com.corp.mcp.service.ha;

import com.corp.mcp.service.AssetHealthService;
import com.corp.mcp.service.SiemExportService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.net.InetAddress;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Central HA & Runtime Cluster Coordinator for IntelliHub v5.0.0.
 * - Selects RedisStateProvider (when APP_REDIS_URL is configured and mode != MEMORY)
 *   or zero-config MemoryStateProvider (when running standalone).
 * - Maintains 10s replica heartbeats, fans out Pub/Sub cache/policy invalidations to local services,
 *   evaluates Kubernetes /health/live & /health/ready probes, handles graceful shutdown with SIEM drain,
 *   and generates ready-to-deploy Helm values.yaml & docker-compose.ha.yml manifests.
 */
@Service
public class ClusterHaService {
    public static final String PLATFORM_VERSION = "5.2.0";
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final ThreadLocal<Boolean> HANDLING_REMOTE_BROADCAST = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private final DistributedStateProvider provider;
    private final String instanceId;
    private final String hostName;
    private final int serverPort;
    private final String configuredMode;
    private final String redisUrl;
    private final int gatewayRateLimitQps;
    private final long heartbeatTtlSec;
    private final long startedAtEpochMs = System.currentTimeMillis();
    private final String startedAtStr = LocalDateTime.now().format(FMT);
    private final AtomicBoolean shuttingDown = new AtomicBoolean(false);

    private final DataSource dataSource;

    @Autowired(required = false)
    private ObjectProvider<AssetHealthService> assetHealthServiceProvider;

    @Autowired(required = false)
    private ObjectProvider<SiemExportService> siemExportServiceProvider;

    private ScheduledExecutorService heartbeatScheduler;

    @Autowired
    public ClusterHaService(
            @Autowired(required = false) DataSource dataSource,
            @Value("${app.ha.state-mode:AUTO}") String stateMode,
            @Value("${app.ha.redis-url:}") String redisUrl,
            @Value("${app.ha.instance-id:}") String configuredInstanceId,
            @Value("${server.port:8080}") int serverPort,
            @Value("${app.ha.rate-limit-qps:120}") int gatewayRateLimitQps,
            @Value("${app.ha.heartbeat-ttl-sec:30}") long heartbeatTtlSec) {
        this.dataSource = dataSource;
        this.serverPort = serverPort;
        this.configuredMode = stateMode != null && !stateMode.isBlank()
                ? stateMode.trim().toUpperCase(Locale.ROOT) : "AUTO";
        this.redisUrl = redisUrl != null ? redisUrl.trim() : "";
        this.gatewayRateLimitQps = Math.max(10, gatewayRateLimitQps);
        this.heartbeatTtlSec = Math.max(15L, heartbeatTtlSec);
        this.hostName = resolveHostName();
        this.instanceId = resolveInstanceId(configuredInstanceId, this.hostName);

        DistributedStateProvider chosen;
        if ("MEMORY".equals(this.configuredMode) || this.redisUrl.isBlank()) {
            chosen = new MemoryStateProvider(this.instanceId, this.configuredMode);
        } else {
            try {
                chosen = new RedisStateProvider(this.instanceId, this.configuredMode, this.redisUrl);
            } catch (Exception e) {
                chosen = new MemoryStateProvider(this.instanceId, this.configuredMode);
            }
        }
        this.provider = chosen;
        this.provider.registerInvalidationListener(this::onInvalidationReceived);
    }

    /** Test-friendly constructor with explicit provider */
    public ClusterHaService(DistributedStateProvider provider, DataSource dataSource, int gatewayRateLimitQps) {
        this.provider = provider;
        this.dataSource = dataSource;
        this.serverPort = 8080;
        this.configuredMode = provider.getConfiguredMode();
        this.redisUrl = "";
        this.gatewayRateLimitQps = Math.max(5, gatewayRateLimitQps);
        this.heartbeatTtlSec = 30L;
        this.hostName = "test-host";
        this.instanceId = provider.getInstanceId();
        this.provider.registerInvalidationListener(this::onInvalidationReceived);
    }

    @PostConstruct
    public void startHeartbeat() {
        heartbeatScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "intellihub-ha-heartbeat");
            t.setDaemon(true);
            return t;
        });
        heartbeatScheduler.scheduleAtFixedRate(this::publishCurrentHeartbeat, 1, 10, TimeUnit.SECONDS);
    }

    @PreDestroy
    public void onGracefulShutdown() {
        shuttingDown.set(true);
        if (heartbeatScheduler != null) {
            heartbeatScheduler.shutdownNow();
        }
        // Drain SIEM async queue up to 3s during graceful rolling update
        SiemExportService siemSvc = siemExportServiceProvider != null ? siemExportServiceProvider.getIfAvailable() : null;
        if (siemSvc != null) {
            long deadline = System.currentTimeMillis() + 3000L;
            while (System.currentTimeMillis() < deadline) {
                Map<String, Object> qs = siemSvc.getQueueStats();
                int qSize = ((Number) qs.getOrDefault("queueSize", 0)).intValue();
                int active = ((Number) qs.getOrDefault("activeWorkers", 0)).intValue();
                if (qSize == 0 && active == 0) break;
                try { Thread.sleep(100); } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        provider.removeHeartbeat();
        provider.close();
    }

    public DistributedStateProvider getProvider() {
        return provider;
    }

    public String getInstanceId() {
        return instanceId;
    }

    public String getActiveMode() {
        return provider.getActiveMode();
    }

    public int getGatewayRateLimitQps() {
        return gatewayRateLimitQps;
    }

    public void markShuttingDownForTest(boolean down) {
        shuttingDown.set(down);
    }

    // ==================== Distributed Primitives Facade ====================

    public DistributedStateProvider.RateLimitResult checkGatewayRateLimit(String subjectKey) {
        return provider.checkRateLimit("gw:" + (subjectKey != null ? subjectKey : "global"), gatewayRateLimitQps, 1);
    }

    public boolean acquireOneTimeLock(String key, String value, long ttlSeconds) {
        return provider.acquireOneTimeLock(key, value, ttlSeconds);
    }

    public void putOneTimeToken(String key, String value, long ttlSeconds) {
        provider.putOneTimeToken(key, value, ttlSeconds);
    }

    public String consumeOneTimeToken(String key) {
        return provider.consumeOneTimeToken(key);
    }

    /**
     * Broadcasts a cache/policy invalidation event across replicas.
     * Guarded against re-entrancy when handling an incoming Pub/Sub event.
     */
    public DistributedStateProvider.InvalidationEvent broadcastInvalidation(String scope, String reason) {
        if (Boolean.TRUE.equals(HANDLING_REMOTE_BROADCAST.get())) {
            return null;
        }
        return provider.publishInvalidation(scope, reason);
    }

    private void onInvalidationReceived(DistributedStateProvider.InvalidationEvent event) {
        if (event == null) return;
        HANDLING_REMOTE_BROADCAST.set(Boolean.TRUE);
        try {
            String scope = event.scope() != null ? event.scope().toUpperCase(Locale.ROOT) : "ALL";
            if ("ALL".equals(scope) || "HEALTH_CACHE".equals(scope) || "RUG_PULL_POLICY".equals(scope)) {
                AssetHealthService ah = assetHealthServiceProvider != null ? assetHealthServiceProvider.getIfAvailable() : null;
                if (ah != null) ah.invalidateCacheLocalOnly();
            }
            if ("ALL".equals(scope) || "SIEM_SINK".equals(scope)) {
                SiemExportService siemSvc = siemExportServiceProvider != null ? siemExportServiceProvider.getIfAvailable() : null;
                if (siemSvc != null) siemSvc.invalidateSinkCacheLocalOnly();
            }
        } finally {
            HANDLING_REMOTE_BROADCAST.set(Boolean.FALSE);
        }
    }

    // ==================== K8s Probes (/health/live & /health/ready) ====================

    public Map<String, Object> evaluateLiveness() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", "UP");
        out.put("service", "intellihub");
        out.put("version", PLATFORM_VERSION);
        out.put("instanceId", instanceId);
        out.put("uptimeSec", Math.max(0L, (System.currentTimeMillis() - startedAtEpochMs) / 1000L));
        out.put("timestamp", Instant.now().toString());
        return out;
    }

    public Map<String, Object> evaluateReadiness() {
        Map<String, Object> out = new LinkedHashMap<>();
        boolean isDown = shuttingDown.get();
        Map<String, Object> dbCheck = pingDatabase();
        Map<String, Object> stateCheck = provider.pingBackend();
        Map<String, Object> siemCheck = evaluateSiemQueue();

        boolean dbOk = Boolean.TRUE.equals(dbCheck.get("ok"));
        boolean redisStrictFail = "REDIS".equals(configuredMode)
                && Boolean.TRUE.equals(stateCheck.get("redisConfigured"))
                && !Boolean.TRUE.equals(stateCheck.get("redisReachable"));
        boolean siemOk = Boolean.TRUE.equals(siemCheck.get("ok"));

        boolean ready = !isDown && dbOk && !redisStrictFail && siemOk;
        out.put("status", ready ? "READY" : "NOT_READY");
        out.put("ready", ready);
        out.put("shuttingDown", isDown);
        out.put("service", "intellihub");
        out.put("version", PLATFORM_VERSION);
        out.put("instanceId", instanceId);
        out.put("mode", provider.getActiveMode());
        out.put("configuredMode", configuredMode);
        out.put("checks", Map.of(
                "database", dbCheck,
                "stateStore", stateCheck,
                "siemQueue", siemCheck
        ));
        out.put("timestamp", Instant.now().toString());
        return out;
    }

    // ==================== Console Overview & Diagnostics ====================

    public Map<String, Object> getClusterOverview() {
        publishCurrentHeartbeat();
        Map<String, Object> readiness = evaluateReadiness();
        List<Map<String, Object>> replicas = provider.listClusterReplicas();

        Map<String, Object> checks = (Map<String, Object>) readiness.get("checks");
        Map<String, Object> dbCheck = (Map<String, Object>) checks.get("database");
        Map<String, Object> stateCheck = (Map<String, Object>) checks.get("stateStore");
        Map<String, Object> siemCheck = (Map<String, Object>) checks.get("siemQueue");

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("version", PLATFORM_VERSION);
        summary.put("activeMode", provider.getActiveMode());
        summary.put("configuredMode", configuredMode);
        summary.put("instanceId", instanceId);
        summary.put("onlineReplicas", replicas.size());
        summary.put("ready", readiness.get("ready"));
        summary.put("gatewayRateLimitQps", gatewayRateLimitQps);
        summary.put("dbOk", dbCheck.get("ok"));
        summary.put("dbLatencyMs", dbCheck.get("latencyMs"));
        summary.put("stateStoreOk", stateCheck.get("ok"));
        summary.put("stateStoreLatencyMs", stateCheck.get("latencyMs"));
        summary.put("redisConfigured", stateCheck.get("redisConfigured"));
        summary.put("redisReachable", stateCheck.get("redisReachable"));
        summary.put("redisAddress", stateCheck.getOrDefault("redisAddress", ""));
        summary.put("siemQueueSize", siemCheck.get("queueSize"));
        summary.put("siemQueueCapacity", siemCheck.get("queueCapacity"));
        summary.put("siemDroppedCount", siemCheck.get("droppedCount"));

        List<Map<String, Object>> coordinationMatrix = buildCoordinationMatrix();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("summary", summary);
        out.put("replicas", replicas);
        out.put("coordinationMatrix", coordinationMatrix);
        out.put("recentBroadcasts", provider.getRecentBroadcasts());
        out.put("stats", provider.getStats());
        out.put("probes", Map.of(
                "liveness", evaluateLiveness(),
                "readiness", readiness
        ));
        return out;
    }

    public Map<String, Object> runRateLimitVerification(int burstCount, int limitPerSec) {
        int burst = Math.max(2, Math.min(50, burstCount));
        int limit = Math.max(1, Math.min(30, limitPerSec));
        String testBucket = "ha-verify-" + UUID.randomUUID().toString().substring(0, 8);
        long t0 = System.nanoTime();
        int allowed = 0;
        int rejected = 0;
        long lastRetryAfter = 0L;
        for (int i = 0; i < burst; i++) {
            DistributedStateProvider.RateLimitResult r = provider.checkRateLimit(testBucket, limit, 5);
            if (r.allowed()) allowed++;
            else {
                rejected++;
                lastRetryAfter = r.retryAfterMs();
            }
        }
        long elapsedMs = Math.max(1L, (System.nanoTime() - t0) / 1_000_000L);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", allowed == limit && rejected == (burst - limit));
        out.put("mode", provider.getActiveMode());
        out.put("burstCount", burst);
        out.put("limitPerWindow", limit);
        out.put("allowedCount", allowed);
        out.put("rejectedCount", rejected);
        out.put("retryAfterMs", lastRetryAfter);
        out.put("elapsedMs", elapsedMs);
        out.put("message", String.format("突发 %d 次请求（阈值 %d）：放行 %d 次，限流拦截 %d 次（%s，耗时 %dms）",
                burst, limit, allowed, rejected, provider.getActiveMode(), elapsedMs));
        return out;
    }

    public Map<String, Object> runBroadcastVerification(String scope) {
        String targetScope = (scope != null && !scope.isBlank()) ? scope.trim().toUpperCase(Locale.ROOT) : "HEALTH_CACHE";
        long t0 = System.nanoTime();
        DistributedStateProvider.InvalidationEvent evt = provider.publishInvalidation(targetScope, "CONSOLE_HA_SELF_TEST");
        long elapsedMs = Math.max(1L, (System.nanoTime() - t0) / 1_000_000L);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", evt != null);
        out.put("mode", provider.getActiveMode());
        out.put("channel", DistributedStateProvider.INVALIDATION_CHANNEL);
        out.put("event", evt != null ? Map.of(
                "id", evt.id(),
                "scope", evt.scope(),
                "reason", evt.reason(),
                "originInstanceId", evt.originInstanceId(),
                "timestamp", evt.timestamp()
        ) : Map.of());
        out.put("elapsedMs", elapsedMs);
        out.put("recentBroadcasts", provider.getRecentBroadcasts());
        out.put("message", "已向集群广播频道 " + DistributedStateProvider.INVALIDATION_CHANNEL
                + " 推送失效事件 [" + targetScope + "]（耗时 " + elapsedMs + "ms）");
        return out;
    }

    public Map<String, Object> generateDeploymentManifests(Map<String, Object> opts) {
        int replicas = parseInt(opts != null ? opts.get("replicas") : null, 2, 1, 16);
        int maxReplicas = Math.max(replicas, parseInt(opts != null ? opts.get("maxReplicas") : null, Math.max(replicas * 2, 6), 1, 32));
        int hpaCpu = parseInt(opts != null ? opts.get("hpaCpuPercent") : null, 70, 30, 95);
        int rateLimitQps = parseInt(opts != null ? opts.get("rateLimitQps") : null, gatewayRateLimitQps, 10, 10000);
        String domain = safeStr(opts != null ? opts.get("domain") : null, "intellihub.corp.internal");
        String image = safeStr(opts != null ? opts.get("image") : null, "ghcr.io/yuyang-lion/intellihub:5.2.0");
        String stateMode = safeStr(opts != null ? opts.get("stateMode") : null, "REDIS").toUpperCase(Locale.ROOT);
        if (!Set.of("AUTO", "REDIS", "MEMORY").contains(stateMode)) stateMode = "REDIS";

        String helmValues = """
                # IntelliHub v5.2.0 Production HA — Helm values.yaml
                replicaCount: %d

                image:
                  repository: %s
                  tag: "5.2.0"
                  pullPolicy: IfNotPresent

                ha:
                  stateMode: "%s"
                  gatewayRateLimitQps: %d
                  heartbeatTtlSec: 30
                  redisUrl: "redis://:CHANGE_ME_REDIS_PASS@intellihub-redis:6379/0"

                autoscaling:
                  enabled: true
                  minReplicas: %d
                  maxReplicas: %d
                  targetCPUUtilizationPercentage: %d

                podDisruptionBudget:
                  enabled: true
                  minAvailable: 1

                ingress:
                  enabled: true
                  className: nginx
                  hosts:
                    - host: %s
                      paths:
                        - path: /
                          pathType: Prefix

                probes:
                  livenessPath: /api/v1/health/live
                  readinessPath: /api/v1/health/ready
                  initialDelaySeconds: 20
                  periodSeconds: 10

                mysql:
                  host: "mysql.prod.svc.cluster.local"
                  port: 3306
                  database: "mcp_platform"
                  existingSecret: "intellihub-secrets"
                """.formatted(
                replicas,
                image.contains(":") ? image.substring(0, image.lastIndexOf(':')) : image,
                stateMode, rateLimitQps, replicas, maxReplicas, hpaCpu, domain
        );

        String helmCmd = "helm upgrade --install intellihub ./deploy/helm/intellihub \\\n"
                + "  --namespace intellihub --create-namespace \\\n"
                + "  -f values.yaml";

        String composeCmd = "cp .env.example .env && docker compose -f docker-compose.ha.yml up -d --build";

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("helmValuesYaml", helmValues);
        out.put("helmInstallCmd", helmCmd);
        out.put("dockerComposeHaCmd", composeCmd);
        out.put("chartPath", "deploy/helm/intellihub/");
        out.put("composeHaPath", "docker-compose.ha.yml");
        return out;
    }

    // ==================== Helpers ====================

    private void publishCurrentHeartbeat() {
        if (shuttingDown.get()) return;
        Runtime rt = Runtime.getRuntime();
        long usedMb = Math.max(1L, (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L));
        long maxMb = Math.max(usedMb, rt.maxMemory() / (1024L * 1024L));
        Map<String, Object> siem = evaluateSiemQueue();

        Map<String, Object> node = new LinkedHashMap<>();
        node.put("instanceId", instanceId);
        node.put("host", hostName);
        node.put("port", serverPort);
        node.put("version", PLATFORM_VERSION);
        node.put("mode", provider.getActiveMode());
        node.put("status", shuttingDown.get() ? "DRAINING" : "HEALTHY");
        node.put("startedAt", startedAtStr);
        node.put("uptimeSec", Math.max(0L, (System.currentTimeMillis() - startedAtEpochMs) / 1000L));
        node.put("jvmHeapUsedMb", usedMb);
        node.put("jvmHeapMaxMb", maxMb);
        node.put("siemQueueSize", siem.get("queueSize"));
        node.put("siemQueueCapacity", siem.get("queueCapacity"));
        node.put("siemDroppedCount", siem.get("droppedCount"));
        node.put("lastSeenAt", LocalDateTime.now().format(FMT));
        node.put("self", true);
        provider.publishHeartbeat(node, heartbeatTtlSec);
    }

    private Map<String, Object> pingDatabase() {
        Map<String, Object> m = new LinkedHashMap<>();
        if (dataSource == null) {
            m.put("ok", true);
            m.put("latencyMs", 0L);
            m.put("detail", "No DataSource injected (unit test mode)");
            return m;
        }
        long t0 = System.nanoTime();
        try (Connection c = dataSource.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT 1");
             ResultSet rs = ps.executeQuery()) {
            boolean ok = rs.next();
            long ms = Math.max(1L, (System.nanoTime() - t0) / 1_000_000L);
            m.put("ok", ok);
            m.put("latencyMs", ms);
            m.put("detail", ok ? "MySQL 连接池健康" : "MySQL 探活无返回");
        } catch (Exception e) {
            long ms = Math.max(1L, (System.nanoTime() - t0) / 1_000_000L);
            m.put("ok", false);
            m.put("latencyMs", ms);
            m.put("error", e.getMessage());
            m.put("detail", "MySQL 连接异常：" + e.getMessage());
        }
        return m;
    }

    private Map<String, Object> evaluateSiemQueue() {
        Map<String, Object> m = new LinkedHashMap<>();
        SiemExportService siemSvc = null;
        try {
            siemSvc = siemExportServiceProvider != null ? siemExportServiceProvider.getIfAvailable() : null;
        } catch (Exception ignored) {}
        if (siemSvc == null) {
            m.put("ok", true);
            m.put("queueSize", 0);
            m.put("queueCapacity", 256);
            m.put("activeWorkers", 0);
            m.put("droppedCount", 0L);
            m.put("retryCount", 0L);
            return m;
        }
        Map<String, Object> stats = siemSvc.getQueueStats();
        int size = ((Number) stats.getOrDefault("queueSize", 0)).intValue();
        int cap = Math.max(1, ((Number) stats.getOrDefault("queueCapacity", 256)).intValue());
        // Saturated (>95%) flags warning while still leaving headroom
        m.putAll(stats);
        m.put("ok", size < cap);
        m.put("utilizationPct", Math.round(size * 100.0 / cap));
        return m;
    }

    private List<Map<String, Object>> buildCoordinationMatrix() {
        boolean isRedis = DistributedStateProvider.MODE_REDIS.equals(provider.getActiveMode());
        List<Map<String, Object>> rows = new ArrayList<>();
        rows.add(coordRow("网关 QPS 限流", "Sliding Window (" + gatewayRateLimitQps + " QPS)",
                isRedis ? "Redis Lua 原子滑动窗口（全集群精确限流）" : "本机内存滑动窗口（单机精确限流）",
                isRedis ? "DISTRIBUTED" : "STANDALONE"));
        rows.add(coordRow("高频元数据缓存", "健康度 / Registry / SIEM 通道 (30s TTL)",
                isRedis ? "Redis Pub/Sub ih:cache:invalidate 全节点毫秒失效" : "进程内写后即时失效",
                isRedis ? "DISTRIBUTED" : "STANDALONE"));
        rows.add(coordRow("安全护栏与熔断规则", "防 Rug-Pull 契约熔断 / SSRF 白名单",
                isRedis ? "MySQL 持久化 + Pub/Sub 瞬时广播所有网关副本" : "MySQL 持久化 + 本机即时刷新",
                isRedis ? "DISTRIBUTED" : "STANDALONE"));
        rows.add(coordRow("一次性原子防重放锁", "CLI_HITL 60s 凭据领取 / OIDC Ticket",
                isRedis ? "Redis SET NX EX / Lua GETDEL 跨副本防并发重放" : "本机 CAS 原子锁 + MySQL 事务保护",
                isRedis ? "DISTRIBUTED" : "STANDALONE"));
        rows.add(coordRow("K8s 探针与优雅停机", "/health/live · /health/ready · Graceful 20s",
                "滚动发布前先切 NOT_READY(503) 并排空 SIEM 队列后退出",
                "READY"));
        return rows;
    }

    private Map<String, Object> coordRow(String module, String scope, String mechanism, String badge) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("module", module);
        m.put("scope", scope);
        m.put("mechanism", mechanism);
        m.put("badge", badge);
        return m;
    }

    private static String resolveHostName() {
        try {
            String envHost = System.getenv("HOSTNAME");
            if (envHost != null && !envHost.isBlank()) return envHost.trim();
            return InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            return "localhost";
        }
    }

    private static String resolveInstanceId(String configured, String host) {
        if (configured != null && !configured.isBlank()) return configured.trim();
        String shortId = UUID.randomUUID().toString().substring(0, 6);
        String safeHost = host != null ? host.replaceAll("[^a-zA-Z0-9._-]", "") : "node";
        if (safeHost.length() > 24) safeHost = safeHost.substring(0, 24);
        return "ih-" + safeHost + "-" + shortId;
    }

    private static int parseInt(Object raw, int def, int min, int max) {
        if (raw == null) return def;
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(String.valueOf(raw).trim())));
        } catch (Exception e) {
            return def;
        }
    }

    private static String safeStr(Object raw, String def) {
        if (raw == null) return def;
        String s = String.valueOf(raw).trim();
        return s.isBlank() ? def : s;
    }
}
