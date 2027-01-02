package com.corp.mcp.service.ha;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Pluggable distributed state & coordination provider for IntelliHub v5.0.0 HA.
 * - Supports zero-config single-node mode (STANDALONE_MEMORY) and multi-replica Redis mode (REDIS_CLUSTER).
 * - Covers atomic sliding-window QPS rate limiting, one-time anti-replay locks/tokens,
 *   Pub/Sub cache/policy invalidation broadcasts, and cluster replica heartbeat discovery.
 */
public interface DistributedStateProvider {

    String MODE_MEMORY = "STANDALONE_MEMORY";
    String MODE_REDIS = "REDIS_CLUSTER";
    String INVALIDATION_CHANNEL = "ih:cache:invalidate";

    record RateLimitResult(
            boolean allowed,
            long currentCount,
            int limit,
            int windowSeconds,
            long remaining,
            long retryAfterMs,
            String mode
    ) {}

    record InvalidationEvent(
            String id,
            String scope,
            String reason,
            String originInstanceId,
            String timestamp
    ) {}

    /** Active runtime mode: STANDALONE_MEMORY or REDIS_CLUSTER */
    String getActiveMode();

    /** Configured mode: AUTO, MEMORY, or REDIS */
    String getConfiguredMode();

    /** Unique identifier of this replica */
    String getInstanceId();

    /** Atomic sliding-window rate limit check (Redis Lua or synchronized per-bucket deque) */
    RateLimitResult checkRateLimit(String bucketKey, int maxRequests, int windowSeconds);

    /** Atomic SET NX EX one-time lock (e.g. CLI_HITL ephemeral credential single-claim guard) */
    boolean acquireOneTimeLock(String key, String value, long ttlSeconds);

    /** Store a short-lived one-time token (e.g. OIDC state/ticket) */
    void putOneTimeToken(String key, String value, long ttlSeconds);

    /** Atomic GETDEL one-time token consumption (prevents multi-replica replay) */
    String consumeOneTimeToken(String key);

    /** Publish cache/policy invalidation event across all cluster replicas */
    InvalidationEvent publishInvalidation(String scope, String reason);

    /** Register a local listener invoked whenever an invalidation event arrives */
    void registerInvalidationListener(Consumer<InvalidationEvent> listener);

    /** Publish this replica's live heartbeat snapshot */
    void publishHeartbeat(Map<String, Object> replicaInfo, long ttlSeconds);

    /** Remove this replica's heartbeat on graceful shutdown */
    void removeHeartbeat();

    /** List all active replicas currently heartbeating in the cluster */
    List<Map<String, Object>> listClusterReplicas();

    /** Ping backing state store and report latency & reachability */
    Map<String, Object> pingBackend();

    /** Recent Pub/Sub invalidation events (newest first, capped ring buffer) */
    List<Map<String, Object>> getRecentBroadcasts();

    /** Operational counters for observability */
    Map<String, Object> getStats();

    /** Release resources cleanly on shutdown */
    default void close() {}
}
