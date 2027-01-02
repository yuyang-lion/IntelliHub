package com.corp.mcp.service.ha;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class DistributedStateTests {

    @Test
    void memoryProviderEnforcesExactSlidingWindowRateLimit() {
        MemoryStateProvider provider = new MemoryStateProvider("ih-test-1", "AUTO");
        for (int i = 1; i <= 5; i++) {
            var r = provider.checkRateLimit("bucket-a", 5, 10);
            assertTrue(r.allowed(), "Request " + i + " should be allowed");
            assertEquals(i, r.currentCount());
            assertEquals(5 - i, r.remaining());
        }
        var blocked = provider.checkRateLimit("bucket-a", 5, 10);
        assertFalse(blocked.allowed(), "6th request must be rate limited");
        assertEquals(0L, blocked.remaining());
        assertTrue(blocked.retryAfterMs() > 0);
        assertEquals(5L, provider.getStats().get("rateLimitAllowed"));
        assertEquals(1L, provider.getStats().get("rateLimitRejected"));
    }

    @Test
    void atomicOneTimeLockPreventsConcurrentMultiThreadReplay() throws Exception {
        MemoryStateProvider provider = new MemoryStateProvider("ih-test-lock", "AUTO");
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch startGate = new CountDownLatch(1);
        AtomicInteger winners = new AtomicInteger(0);
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> {
                try {
                    startGate.await();
                    if (provider.acquireOneTimeLock("cli-hitl-claim:ORD999", "worker-" + idx, 60)) {
                        winners.incrementAndGet();
                    }
                } catch (InterruptedException ignored) {}
            }));
        }
        startGate.countDown();
        for (Future<?> f : futures) f.get(5, TimeUnit.SECONDS);
        pool.shutdownNow();

        assertEquals(1, winners.get(), "Exactly one concurrent caller may acquire the one-time HITL lock");
        assertEquals(1L, provider.getStats().get("atomicLocksAcquired"));
        assertEquals(15L, provider.getStats().get("atomicLocksBlocked"));
    }

    @Test
    void atomicGetDelOneTimeTokenConsumesExactlyOnce() {
        MemoryStateProvider provider = new MemoryStateProvider("ih-test-tok", "AUTO");
        provider.putOneTimeToken("oidc:ticket:abc", "user_admin_1", 60);
        assertEquals("user_admin_1", provider.consumeOneTimeToken("oidc:ticket:abc"));
        assertNull(provider.consumeOneTimeToken("oidc:ticket:abc"), "Second consume must return null");
    }

    @Test
    void pubSubInvalidationBroadcastNotifiesListenersAndRecordsHistory() {
        MemoryStateProvider provider = new MemoryStateProvider("ih-node-a", "AUTO");
        List<DistributedStateProvider.InvalidationEvent> received = new ArrayList<>();
        provider.registerInvalidationListener(received::add);

        var evt = provider.publishInvalidation("RUG_PULL_POLICY", "contract_drift_trip");
        assertNotNull(evt);
        assertEquals("RUG_PULL_POLICY", evt.scope());
        assertEquals("ih-node-a", evt.originInstanceId());
        assertEquals(1, received.size());
        assertEquals(1, provider.getRecentBroadcasts().size());
    }

    @Test
    void respRedisClientParsesStandardAndAuthenticatedUris() {
        var ep1 = RespRedisClient.parseUrl("redis://:s3cr3t@redis.prod.svc:6380/2");
        assertEquals("redis.prod.svc", ep1.host());
        assertEquals(6380, ep1.port());
        assertNull(ep1.username());
        assertEquals("s3cr3t", ep1.password());
        assertEquals(2, ep1.database());
        assertFalse(ep1.tls());

        var ep2 = RespRedisClient.parseUrl("rediss://acluser:aclpass@cache.internal/0");
        assertEquals("cache.internal", ep2.host());
        assertEquals(6379, ep2.port());
        assertEquals("acluser", ep2.username());
        assertEquals("aclpass", ep2.password());
        assertTrue(ep2.tls());

        assertThrows(IllegalArgumentException.class, () -> RespRedisClient.parseUrl("http://not-redis:8080"));
    }

    @Test
    void redisProviderGracefullyDegradesToMemoryWhenRedisUnreachable() {
        // Unreachable local port (1) fails fast and safely degrades to memory fallback
        RedisStateProvider provider = new RedisStateProvider("ih-degrade-1", "AUTO", "redis://127.0.0.1:1/0");
        try {
            assertEquals(DistributedStateProvider.MODE_MEMORY, provider.getActiveMode());
            assertFalse(provider.isRedisReachable());

            var ping = provider.pingBackend();
            assertEquals(Boolean.TRUE, ping.get("redisConfigured"));
            assertEquals(Boolean.FALSE, ping.get("redisReachable"));

            // Rate limit and atomic lock must continue functioning via fallback
            assertTrue(provider.checkRateLimit("fallback-bucket", 2, 10).allowed());
            assertTrue(provider.acquireOneTimeLock("fallback-lock", "v1", 30));
            assertFalse(provider.acquireOneTimeLock("fallback-lock", "v2", 30));
        } finally {
            provider.close();
        }
    }

    @Test
    void clusterHaServiceReadinessDropsToNotReadyOnGracefulShutdown() {
        MemoryStateProvider provider = new MemoryStateProvider("ih-probe-1", "AUTO");
        ClusterHaService ha = new ClusterHaService(provider, null, 100);

        Map<String, Object> live = ha.evaluateLiveness();
        assertEquals("UP", live.get("status"));
        assertEquals(ClusterHaService.PLATFORM_VERSION, live.get("version"));

        Map<String, Object> readyBefore = ha.evaluateReadiness();
        assertEquals(Boolean.TRUE, readyBefore.get("ready"));
        assertEquals("READY", readyBefore.get("status"));

        ha.markShuttingDownForTest(true);
        Map<String, Object> readyDuringShutdown = ha.evaluateReadiness();
        assertEquals(Boolean.FALSE, readyDuringShutdown.get("ready"));
        assertEquals("NOT_READY", readyDuringShutdown.get("status"));
    }

    @Test
    void clusterHaServiceVerificationAndManifestGeneratorWorkEndToEnd() {
        MemoryStateProvider provider = new MemoryStateProvider("ih-verify-1", "AUTO");
        ClusterHaService ha = new ClusterHaService(provider, null, 120);

        Map<String, Object> rl = ha.runRateLimitVerification(12, 8);
        assertEquals(Boolean.TRUE, rl.get("ok"));
        assertEquals(8, rl.get("allowedCount"));
        assertEquals(4, rl.get("rejectedCount"));

        Map<String, Object> bc = ha.runBroadcastVerification("SIEM_SINK");
        assertEquals(Boolean.TRUE, bc.get("ok"));

        Map<String, Object> manifests = ha.generateDeploymentManifests(Map.of(
                "replicas", 3,
                "maxReplicas", 9,
                "stateMode", "REDIS",
                "domain", "ai-hub.corp.internal"
        ));
        String yaml = String.valueOf(manifests.get("helmValuesYaml"));
        assertTrue(yaml.contains("replicaCount: 3"));
        assertTrue(yaml.contains("maxReplicas: 9"));
        assertTrue(yaml.contains("ai-hub.corp.internal"));
        assertTrue(yaml.contains("/api/v1/health/ready"));
    }
}
