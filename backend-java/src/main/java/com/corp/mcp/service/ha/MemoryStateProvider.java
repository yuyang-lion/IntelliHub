package com.corp.mcp.service.ha;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Zero-configuration in-memory DistributedStateProvider (STANDALONE_MEMORY).
 * Provides exact sliding-window rate limiting, atomic CAS locks/tokens,
 * local event bus delivery, and single-node heartbeat tracking with zero external dependencies.
 */
public class MemoryStateProvider implements DistributedStateProvider {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int MAX_BROADCAST_HISTORY = 30;

    private record ExpiringEntry(String value, long expireAtMs) {}
    private record ReplicaEntry(Map<String, Object> data, long expireAtMs) {}

    private final String instanceId;
    private final String configuredMode;
    private final ConcurrentHashMap<String, ArrayDeque<Long>> rateWindows = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, ExpiringEntry> locks = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, ExpiringEntry> tokens = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, ReplicaEntry> replicas = new ConcurrentHashMap<>();
    private final List<Consumer<InvalidationEvent>> listeners = new CopyOnWriteArrayList<>();
    private final ArrayDeque<Map<String, Object>> recentBroadcasts = new ArrayDeque<>();

    private final AtomicLong rateAllowed = new AtomicLong(0);
    private final AtomicLong rateRejected = new AtomicLong(0);
    private final AtomicLong locksAcquired = new AtomicLong(0);
    private final AtomicLong locksBlocked = new AtomicLong(0);
    private final AtomicLong tokensConsumed = new AtomicLong(0);
    private final AtomicLong broadcastsSent = new AtomicLong(0);
    private final AtomicLong broadcastsReceived = new AtomicLong(0);

    public MemoryStateProvider(String instanceId, String configuredMode) {
        this.instanceId = instanceId;
        this.configuredMode = configuredMode != null ? configuredMode : "AUTO";
    }

    @Override
    public String getActiveMode() {
        return MODE_MEMORY;
    }

    @Override
    public String getConfiguredMode() {
        return configuredMode;
    }

    @Override
    public String getInstanceId() {
        return instanceId;
    }

    @Override
    public RateLimitResult checkRateLimit(String bucketKey, int maxRequests, int windowSeconds) {
        int safeMax = Math.max(1, maxRequests);
        int safeWin = Math.max(1, windowSeconds);
        long windowMs = safeWin * 1000L;
        long now = System.currentTimeMillis();
        long cutoff = now - windowMs;

        ArrayDeque<Long> q = rateWindows.computeIfAbsent(bucketKey, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && q.peekFirst() <= cutoff) {
                q.pollFirst();
            }
            if (q.size() < safeMax) {
                q.addLast(now);
                rateAllowed.incrementAndGet();
                long remaining = Math.max(0, safeMax - q.size());
                return new RateLimitResult(true, q.size(), safeMax, safeWin, remaining, 0L, MODE_MEMORY);
            } else {
                rateRejected.incrementAndGet();
                long oldest = q.peekFirst() != null ? q.peekFirst() : now;
                long retryAfter = Math.max(50L, (oldest + windowMs) - now);
                return new RateLimitResult(false, q.size(), safeMax, safeWin, 0L, retryAfter, MODE_MEMORY);
            }
        }
    }

    @Override
    public boolean acquireOneTimeLock(String key, String value, long ttlSeconds) {
        if (key == null || key.isBlank()) return false;
        long now = System.currentTimeMillis();
        long exp = now + Math.max(1L, ttlSeconds) * 1000L;
        final boolean[] acquired = {false};
        locks.compute(key, (k, existing) -> {
            if (existing == null || existing.expireAtMs <= now) {
                acquired[0] = true;
                return new ExpiringEntry(value != null ? value : "1", exp);
            }
            return existing;
        });
        if (acquired[0]) {
            locksAcquired.incrementAndGet();
        } else {
            locksBlocked.incrementAndGet();
        }
        return acquired[0];
    }

    @Override
    public void putOneTimeToken(String key, String value, long ttlSeconds) {
        if (key == null || key.isBlank()) return;
        long exp = System.currentTimeMillis() + Math.max(1L, ttlSeconds) * 1000L;
        tokens.put(key, new ExpiringEntry(value != null ? value : "", exp));
    }

    @Override
    public String consumeOneTimeToken(String key) {
        if (key == null || key.isBlank()) return null;
        ExpiringEntry entry = tokens.remove(key);
        if (entry == null) return null;
        if (entry.expireAtMs <= System.currentTimeMillis()) return null;
        tokensConsumed.incrementAndGet();
        return entry.value;
    }

    @Override
    public InvalidationEvent publishInvalidation(String scope, String reason) {
        String id = "evt_" + Long.toHexString(Instant.now().toEpochMilli()) + "_" + (broadcastsSent.incrementAndGet());
        InvalidationEvent event = new InvalidationEvent(
                id,
                scope != null ? scope : "ALL",
                reason != null ? reason : "manual",
                instanceId,
                LocalDateTime.now().format(FMT)
        );
        recordBroadcast(event, "LOCAL");
        broadcastsReceived.incrementAndGet();
        for (Consumer<InvalidationEvent> l : listeners) {
            try {
                l.accept(event);
            } catch (Exception ignored) {}
        }
        return event;
    }

    public void recordBroadcast(InvalidationEvent event, String transport) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", event.id());
        row.put("scope", event.scope());
        row.put("reason", event.reason());
        row.put("originInstanceId", event.originInstanceId());
        row.put("timestamp", event.timestamp());
        row.put("transport", transport);
        synchronized (recentBroadcasts) {
            recentBroadcasts.addFirst(row);
            while (recentBroadcasts.size() > MAX_BROADCAST_HISTORY) {
                recentBroadcasts.removeLast();
            }
        }
    }

    @Override
    public void registerInvalidationListener(Consumer<InvalidationEvent> listener) {
        if (listener != null) listeners.add(listener);
    }

    @Override
    public void publishHeartbeat(Map<String, Object> replicaInfo, long ttlSeconds) {
        long exp = System.currentTimeMillis() + Math.max(5L, ttlSeconds) * 1000L;
        replicas.put(instanceId, new ReplicaEntry(new LinkedHashMap<>(replicaInfo), exp));
    }

    @Override
    public void removeHeartbeat() {
        replicas.remove(instanceId);
    }

    @Override
    public List<Map<String, Object>> listClusterReplicas() {
        long now = System.currentTimeMillis();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map.Entry<String, ReplicaEntry> e : replicas.entrySet()) {
            if (e.getValue().expireAtMs > now) {
                out.add(new LinkedHashMap<>(e.getValue().data));
            } else {
                replicas.remove(e.getKey(), e.getValue());
            }
        }
        out.sort(Comparator.comparing(m -> String.valueOf(m.getOrDefault("instanceId", ""))));
        return out;
    }

    @Override
    public Map<String, Object> pingBackend() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("latencyMs", 0L);
        m.put("mode", MODE_MEMORY);
        m.put("redisConfigured", false);
        m.put("redisReachable", false);
        m.put("detail", "单机零配置内存态运行中（配置 APP_REDIS_URL 即可无缝切换 Redis 多副本协同）");
        return m;
    }

    @Override
    public List<Map<String, Object>> getRecentBroadcasts() {
        synchronized (recentBroadcasts) {
            return new ArrayList<>(recentBroadcasts);
        }
    }

    @Override
    public Map<String, Object> getStats() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("rateLimitAllowed", rateAllowed.get());
        m.put("rateLimitRejected", rateRejected.get());
        m.put("atomicLocksAcquired", locksAcquired.get());
        m.put("atomicLocksBlocked", locksBlocked.get());
        m.put("oneTimeTokensConsumed", tokensConsumed.get());
        m.put("broadcastsSent", broadcastsSent.get());
        m.put("broadcastsReceived", broadcastsReceived.get());
        m.put("activeRateBuckets", rateWindows.size());
        return m;
    }
}
