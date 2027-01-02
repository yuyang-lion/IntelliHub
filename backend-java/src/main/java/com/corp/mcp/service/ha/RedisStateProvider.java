package com.corp.mcp.service.ha;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Redis-backed multi-replica DistributedStateProvider (REDIS_CLUSTER).
 * - Executes atomic Lua sliding-window rate limits, SET NX EX claim locks, atomic GETDEL one-time tokens,
 *   replica heartbeats (ih:ha:node:*), and Pub/Sub invalidation broadcasts (ih:cache:invalidate).
 * - Automatically degrades safely to an internal MemoryStateProvider fallback on transient Redis failure
 *   while exposing real reachability status to /api/v1/health/ready and the Cluster HA console.
 */
public class RedisStateProvider implements DistributedStateProvider {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String NODE_KEY_PREFIX = "ih:ha:node:";
    private static final String RL_KEY_PREFIX = "ih:rl:";
    private static final String LOCK_KEY_PREFIX = "ih:lock:";
    private static final String TOK_KEY_PREFIX = "ih:tok:";

    private final String instanceId;
    private final String configuredMode;
    private final RespRedisClient redis;
    private final MemoryStateProvider fallback;
    private final ObjectMapper json = new ObjectMapper();
    private final List<Consumer<InvalidationEvent>> listeners = new CopyOnWriteArrayList<>();

    private final AtomicLong rateAllowed = new AtomicLong(0);
    private final AtomicLong rateRejected = new AtomicLong(0);
    private final AtomicLong locksAcquired = new AtomicLong(0);
    private final AtomicLong locksBlocked = new AtomicLong(0);
    private final AtomicLong tokensConsumed = new AtomicLong(0);
    private final AtomicLong broadcastsSent = new AtomicLong(0);
    private final AtomicLong broadcastsReceived = new AtomicLong(0);
    private final AtomicLong fallbackCount = new AtomicLong(0);
    private volatile boolean lastRedisReachable = false;
    private volatile String lastRedisError = "";

    public RedisStateProvider(String instanceId, String configuredMode, String redisUrl) {
        this.instanceId = instanceId;
        this.configuredMode = configuredMode != null ? configuredMode : "AUTO";
        this.redis = new RespRedisClient(redisUrl);
        this.fallback = new MemoryStateProvider(instanceId, this.configuredMode);
        // Probe once at startup and launch Pub/Sub subscriber thread
        pingBackend();
        this.redis.startSubscriber(INVALIDATION_CHANNEL, this::handlePubSubMessage);
    }

    private void handlePubSubMessage(String channel, String payload) {
        try {
            Map<String, Object> map = json.readValue(payload, new TypeReference<>() {});
            InvalidationEvent evt = new InvalidationEvent(
                    String.valueOf(map.getOrDefault("id", "evt_remote")),
                    String.valueOf(map.getOrDefault("scope", "ALL")),
                    String.valueOf(map.getOrDefault("reason", "remote")),
                    String.valueOf(map.getOrDefault("originInstanceId", "unknown")),
                    String.valueOf(map.getOrDefault("timestamp", LocalDateTime.now().format(FMT)))
            );
            broadcastsReceived.incrementAndGet();
            fallback.recordBroadcast(evt, "REDIS_PUBSUB");
            for (Consumer<InvalidationEvent> l : listeners) {
                try {
                    l.accept(evt);
                } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {}
    }

    @Override
    public String getActiveMode() {
        return lastRedisReachable ? MODE_REDIS : MODE_MEMORY;
    }

    @Override
    public String getConfiguredMode() {
        return configuredMode;
    }

    @Override
    public String getInstanceId() {
        return instanceId;
    }

    public boolean isRedisReachable() {
        return lastRedisReachable;
    }

    public String getSanitizedAddress() {
        return redis.getSanitizedAddress();
    }

    @Override
    public RateLimitResult checkRateLimit(String bucketKey, int maxRequests, int windowSeconds) {
        int safeMax = Math.max(1, maxRequests);
        int safeWin = Math.max(1, windowSeconds);
        long now = System.currentTimeMillis();
        String member = now + "-" + UUID.randomUUID().toString().substring(0, 8);
        try {
            long[] res = redis.evalSlidingWindowRateLimit(
                    RL_KEY_PREFIX + bucketKey, now, safeWin * 1000L, safeMax, member);
            lastRedisReachable = true;
            lastRedisError = "";
            boolean allowed = res[0] == 1L;
            if (allowed) rateAllowed.incrementAndGet();
            else rateRejected.incrementAndGet();
            long remaining = allowed ? Math.max(0, safeMax - res[1]) : 0L;
            return new RateLimitResult(allowed, res[1], safeMax, safeWin, remaining, res[2], MODE_REDIS);
        } catch (Exception e) {
            markDegraded(e);
            return fallback.checkRateLimit(bucketKey, safeMax, safeWin);
        }
    }

    @Override
    public boolean acquireOneTimeLock(String key, String value, long ttlSeconds) {
        if (key == null || key.isBlank()) return false;
        try {
            boolean ok = redis.setNxEx(LOCK_KEY_PREFIX + key, value != null ? value : instanceId, ttlSeconds);
            lastRedisReachable = true;
            lastRedisError = "";
            if (ok) locksAcquired.incrementAndGet();
            else locksBlocked.incrementAndGet();
            return ok;
        } catch (Exception e) {
            markDegraded(e);
            return fallback.acquireOneTimeLock(key, value, ttlSeconds);
        }
    }

    @Override
    public void putOneTimeToken(String key, String value, long ttlSeconds) {
        if (key == null || key.isBlank()) return;
        try {
            redis.setEx(TOK_KEY_PREFIX + key, value != null ? value : "", ttlSeconds);
            lastRedisReachable = true;
            lastRedisError = "";
        } catch (Exception e) {
            markDegraded(e);
            fallback.putOneTimeToken(key, value, ttlSeconds);
        }
    }

    @Override
    public String consumeOneTimeToken(String key) {
        if (key == null || key.isBlank()) return null;
        try {
            String val = redis.getDelAtomic(TOK_KEY_PREFIX + key);
            lastRedisReachable = true;
            lastRedisError = "";
            if (val != null) tokensConsumed.incrementAndGet();
            return val;
        } catch (Exception e) {
            markDegraded(e);
            return fallback.consumeOneTimeToken(key);
        }
    }

    @Override
    public InvalidationEvent publishInvalidation(String scope, String reason) {
        String id = "evt_" + Long.toHexString(Instant.now().toEpochMilli()) + "_" + broadcastsSent.incrementAndGet();
        InvalidationEvent evt = new InvalidationEvent(
                id,
                scope != null ? scope : "ALL",
                reason != null ? reason : "manual",
                instanceId,
                LocalDateTime.now().format(FMT)
        );
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("id", evt.id());
            body.put("scope", evt.scope());
            body.put("reason", evt.reason());
            body.put("originInstanceId", evt.originInstanceId());
            body.put("timestamp", evt.timestamp());
            redis.publish(INVALIDATION_CHANNEL, json.writeValueAsString(body));
            lastRedisReachable = true;
            lastRedisError = "";
            return evt;
        } catch (Exception e) {
            markDegraded(e);
            return fallback.publishInvalidation(scope, reason);
        }
    }

    @Override
    public void registerInvalidationListener(Consumer<InvalidationEvent> listener) {
        if (listener != null) {
            listeners.add(listener);
            fallback.registerInvalidationListener(listener);
        }
    }

    @Override
    public void publishHeartbeat(Map<String, Object> replicaInfo, long ttlSeconds) {
        fallback.publishHeartbeat(replicaInfo, ttlSeconds);
        try {
            redis.setEx(NODE_KEY_PREFIX + instanceId, json.writeValueAsString(replicaInfo), ttlSeconds);
            lastRedisReachable = true;
            lastRedisError = "";
        } catch (Exception e) {
            markDegraded(e);
        }
    }

    @Override
    public void removeHeartbeat() {
        fallback.removeHeartbeat();
        try {
            redis.del(NODE_KEY_PREFIX + instanceId);
        } catch (Exception ignored) {}
    }

    @Override
    public List<Map<String, Object>> listClusterReplicas() {
        try {
            List<String> keys = redis.scanKeys(NODE_KEY_PREFIX + "*");
            List<Map<String, Object>> out = new ArrayList<>();
            for (String k : keys) {
                String raw = redis.get(k);
                if (raw != null && !raw.isBlank()) {
                    try {
                        out.add(json.readValue(raw, new TypeReference<>() {}));
                    } catch (Exception ignored) {}
                }
            }
            lastRedisReachable = true;
            lastRedisError = "";
            out.sort(Comparator.comparing(m -> String.valueOf(m.getOrDefault("instanceId", ""))));
            return out.isEmpty() ? fallback.listClusterReplicas() : out;
        } catch (Exception e) {
            markDegraded(e);
            return fallback.listClusterReplicas();
        }
    }

    @Override
    public Map<String, Object> pingBackend() {
        long t0 = System.nanoTime();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("redisConfigured", true);
        m.put("redisAddress", redis.getSanitizedAddress());
        try {
            String pong = redis.ping();
            long ms = Math.max(1L, (System.nanoTime() - t0) / 1_000_000L);
            boolean ok = "PONG".equalsIgnoreCase(pong);
            lastRedisReachable = ok;
            lastRedisError = ok ? "" : ("Unexpected reply: " + pong);
            m.put("ok", ok);
            m.put("latencyMs", ms);
            m.put("mode", ok ? MODE_REDIS : MODE_MEMORY);
            m.put("redisReachable", ok);
            m.put("detail", ok ? ("Redis 连通正常 (" + redis.getSanitizedAddress() + ")") : lastRedisError);
        } catch (Exception e) {
            long ms = Math.max(1L, (System.nanoTime() - t0) / 1_000_000L);
            markDegraded(e);
            m.put("ok", false);
            m.put("latencyMs", ms);
            m.put("mode", MODE_MEMORY);
            m.put("redisReachable", false);
            m.put("error", e.getMessage());
            m.put("detail", "Redis 不可达，已自动降级为单机内存态：" + e.getMessage());
        }
        return m;
    }

    @Override
    public List<Map<String, Object>> getRecentBroadcasts() {
        return fallback.getRecentBroadcasts();
    }

    @Override
    public Map<String, Object> getStats() {
        Map<String, Object> fb = fallback.getStats();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("rateLimitAllowed", rateAllowed.get() + ((Number) fb.getOrDefault("rateLimitAllowed", 0)).longValue());
        m.put("rateLimitRejected", rateRejected.get() + ((Number) fb.getOrDefault("rateLimitRejected", 0)).longValue());
        m.put("atomicLocksAcquired", locksAcquired.get() + ((Number) fb.getOrDefault("atomicLocksAcquired", 0)).longValue());
        m.put("atomicLocksBlocked", locksBlocked.get() + ((Number) fb.getOrDefault("atomicLocksBlocked", 0)).longValue());
        m.put("oneTimeTokensConsumed", tokensConsumed.get() + ((Number) fb.getOrDefault("oneTimeTokensConsumed", 0)).longValue());
        m.put("broadcastsSent", broadcastsSent.get());
        m.put("broadcastsReceived", broadcastsReceived.get());
        m.put("fallbackCount", fallbackCount.get());
        m.put("lastRedisError", lastRedisError);
        return m;
    }

    @Override
    public void close() {
        redis.close();
        fallback.close();
    }

    private void markDegraded(Exception e) {
        lastRedisReachable = false;
        lastRedisError = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
        fallbackCount.incrementAndGet();
    }
}
