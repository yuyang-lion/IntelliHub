package com.corp.mcp.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.corp.mcp.entity.McpBundle;
import com.corp.mcp.entity.McpBundleTool;
import com.corp.mcp.entity.McpService;
import com.corp.mcp.mapper.McpBundleMapper;
import com.corp.mcp.mapper.McpBundleToolMapper;
import com.corp.mcp.mapper.McpServiceMapper;
import com.corp.mcp.service.AssetHealthService;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.RuntimeGuardService;
import com.corp.mcp.service.UserSessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.function.Function;

/**
 * Official MCP Registry Spec-Compatible Read-Only Discovery API (v4.8.0).
 * - Exposes ONLY PUBLISHED && LISTED MCPs (excluding runtime circuit-broken services)
 *   and PUBLISHED Virtual Aggregated MCP Role Bundles (vMCP).
 * - Strictly sanitized public metadata: NEVER leaks internal orgName, employee names (checks),
 *   or internal 7-day call/error counts.
 * - Real member-aggregated health scoring for vMCP bundles (zero hardcoded scores).
 * - Optional Bearer auth enforcement via APP_REGISTRY_REQUIRE_AUTH=true (supports JWT, PAT ih_pat_*, App Key).
 * - 30s snapshot cache keyed by origin + circuit-breaker state to prevent anonymous DB load amplification.
 */
@RestController
@RequestMapping("/v1/servers")
public class McpRegistryController {
    private static final String NAMESPACE = "com.intellihub";
    private static final long SNAPSHOT_TTL_MS = 30_000L;

    private final McpServiceMapper mcpMapper;
    private final McpBundleMapper bundleMapper;
    private final McpBundleToolMapper bundleToolMapper;
    private final AssetHealthService healthService;
    private final RuntimeGuardService runtimeGuardService;
    private final UserSessionContext sessionContext;
    private final IamMemoryStore iam;
    private final Function<String, String> envResolver;
    private final ObjectMapper json = new ObjectMapper();

    private volatile CachedRegistrySnapshot cachedSnapshot;

    @Autowired
    public McpRegistryController(McpServiceMapper mcpMapper,
                                 @Autowired(required = false) McpBundleMapper bundleMapper,
                                 @Autowired(required = false) McpBundleToolMapper bundleToolMapper,
                                 @Autowired(required = false) AssetHealthService healthService,
                                 @Autowired(required = false) RuntimeGuardService runtimeGuardService,
                                 @Autowired(required = false) UserSessionContext sessionContext,
                                 @Autowired(required = false) IamMemoryStore iam) {
        this(mcpMapper, bundleMapper, bundleToolMapper, healthService, runtimeGuardService, sessionContext, iam,
                key -> {
                    String prop = System.getProperty(key);
                    return prop != null ? prop : System.getenv(key);
                });
    }

    McpRegistryController(McpServiceMapper mcpMapper,
                          McpBundleMapper bundleMapper,
                          McpBundleToolMapper bundleToolMapper,
                          AssetHealthService healthService,
                          RuntimeGuardService runtimeGuardService,
                          UserSessionContext sessionContext,
                          IamMemoryStore iam,
                          Function<String, String> envResolver) {
        this.mcpMapper = mcpMapper;
        this.bundleMapper = bundleMapper;
        this.bundleToolMapper = bundleToolMapper;
        this.healthService = healthService;
        this.runtimeGuardService = runtimeGuardService;
        this.sessionContext = sessionContext;
        this.iam = iam;
        this.envResolver = envResolver != null ? envResolver : k -> "";
    }

    @GetMapping
    public ResponseEntity<?> listServers(@RequestParam(required = false) String search,
                                         @RequestParam(required = false, defaultValue = "ALL") String type,
                                         @RequestParam(required = false, defaultValue = "30") int limit,
                                         @RequestParam(required = false) String cursor,
                                         HttpServletRequest req) {
        ResponseEntity<?> authErr = enforceOptionalAuth(req);
        if (authErr != null) return authErr;

        String origin = resolveOrigin(req);
        int cappedLimit = Math.max(1, Math.min(100, limit));
        int offset = 0;
        if (cursor != null && !cursor.isBlank()) {
            try { offset = Math.max(0, Integer.parseInt(cursor.trim())); } catch (Exception ignored) {}
        }

        List<Map<String, Object>> all = filterServers(getOrBuildSnapshot(origin), search, type);
        int total = all.size();
        int from = Math.min(offset, total);
        int to = Math.min(from + cappedLimit, total);
        List<Map<String, Object>> page = all.subList(from, to);

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("count", page.size());
        metadata.put("total", total);
        if (to < total) metadata.put("next_cursor", String.valueOf(to));
        metadata.put("registry_spec", "mcp-registry/v0.1");
        metadata.put("platform", "IntelliHub");
        metadata.put("version", "4.8.0");
        metadata.put("auth_required", isAuthRequired());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("servers", page);
        out.put("metadata", metadata);
        return ResponseEntity.ok(out);
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getServerById(@PathVariable String id, HttpServletRequest req) {
        ResponseEntity<?> authErr = enforceOptionalAuth(req);
        if (authErr != null) return authErr;
        return findAndRespond(id, resolveOrigin(req));
    }

    @GetMapping("/{namespace}/{name}")
    public ResponseEntity<?> getServerByNamespacedName(@PathVariable String namespace,
                                                       @PathVariable String name,
                                                       HttpServletRequest req) {
        ResponseEntity<?> authErr = enforceOptionalAuth(req);
        if (authErr != null) return authErr;
        return findAndRespond(namespace + "/" + name, resolveOrigin(req));
    }

    public void invalidateCache() {
        this.cachedSnapshot = null;
    }

    private boolean isAuthRequired() {
        String raw = envResolver.apply("APP_REGISTRY_REQUIRE_AUTH");
        return raw != null && "true".equalsIgnoreCase(raw.trim());
    }

    private ResponseEntity<?> enforceOptionalAuth(HttpServletRequest req) {
        if (!isAuthRequired()) return null;
        String token = extractBearerToken(req);
        if (token == null || token.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                    "error", "REGISTRY_AUTH_REQUIRED",
                    "message", "Registry API 已开启鉴权模式，请携带有效的 Bearer Token（个人 PAT、应用 Key 或会话令牌）"
            ));
        }
        if (token.startsWith("ih_pat_") && iam != null) {
            Map<String, Object> patUser = iam.findUserByActivePat(token);
            if (patUser != null) {
                String st = safe(patUser.get("status"), "ACTIVE");
                if (!"LOCKED".equalsIgnoreCase(st) && !"CLOSED".equalsIgnoreCase(st) && !"RESIGNED".equalsIgnoreCase(st)) {
                    return null;
                }
            }
        }
        if ((token.startsWith("app_live_") || token.startsWith("mcp_live_")) && iam != null) {
            if (iam.findAppByApiKey(token) != null) return null;
        }
        if (sessionContext != null && sessionContext.verifyToken(token) != null) {
            return null;
        }
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                "error", "REGISTRY_AUTH_INVALID",
                "message", "Registry API Bearer Token 无效或已失效"
        ));
    }

    private ResponseEntity<?> findAndRespond(String key, String origin) {
        String needle = key != null ? key.trim().toLowerCase(Locale.ROOT) : "";
        for (Map<String, Object> entry : getOrBuildSnapshot(origin)) {
            @SuppressWarnings("unchecked")
            Map<String, Object> srv = (Map<String, Object>) entry.get("server");
            String fullName = String.valueOf(srv.getOrDefault("name", "")).toLowerCase(Locale.ROOT);
            @SuppressWarnings("unchecked")
            Map<String, Object> meta = (Map<String, Object>) ((Map<String, Object>) srv.get("_meta")).get("io.intellihub/registry");
            String code = String.valueOf(meta.getOrDefault("code", "")).toLowerCase(Locale.ROOT);
            String shortName = fullName.contains("/") ? fullName.substring(fullName.indexOf('/') + 1) : fullName;
            if (needle.equals(fullName) || needle.equals(code) || needle.equals(shortName)) {
                return ResponseEntity.ok(entry);
            }
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                "error", "SERVER_NOT_FOUND",
                "message", "未找到已上架且未熔断的 MCP Server：" + key
        ));
    }

    private List<Map<String, Object>> getOrBuildSnapshot(String origin) {
        Set<String> brokenCodes = runtimeGuardService != null ? runtimeGuardService.listCircuitBrokenMcpCodes() : Set.of();
        String brokenKey = String.join(",", brokenCodes.stream().sorted().toList());
        long now = System.currentTimeMillis();
        CachedRegistrySnapshot snap = cachedSnapshot;
        if (snap != null && snap.origin.equals(origin) && snap.brokenKey.equals(brokenKey) && (now - snap.loadedAtMs) < SNAPSHOT_TTL_MS) {
            return snap.entries;
        }
        synchronized (this) {
            snap = cachedSnapshot;
            if (snap != null && snap.origin.equals(origin) && snap.brokenKey.equals(brokenKey) && (now - snap.loadedAtMs) < SNAPSHOT_TTL_MS) {
                return snap.entries;
            }
            List<Map<String, Object>> built = buildAllEntries(origin, brokenCodes);
            cachedSnapshot = new CachedRegistrySnapshot(origin, brokenKey, now, built);
            return built;
        }
    }

    private List<Map<String, Object>> buildAllEntries(String origin, Set<String> brokenCodes) {
        List<Map<String, Object>> out = new ArrayList<>();
        Map<String, McpService> mcpByCode = new LinkedHashMap<>();

        List<McpService> mcps = mcpMapper.selectList(new LambdaQueryWrapper<McpService>()
                .eq(McpService::getStatus, "PUBLISHED")
                .eq(McpService::getMarketStatus, "LISTED")
                .orderByAsc(McpService::getMcpCode));
        for (McpService m : mcps) {
            mcpByCode.put(m.getMcpCode(), m);
            // Automatically exclude circuit-broken (Rug-Pull poisoned) MCPs from public registry discovery!
            if (brokenCodes.contains(m.getMcpCode())) continue;

            String slug = safe(m.getNameEn()).isBlank() ? m.getMcpCode().toLowerCase(Locale.ROOT) : m.getNameEn().toLowerCase(Locale.ROOT);
            String registryName = NAMESPACE + "/" + slug;

            int toolCount = countTools(m.getToolsJson());
            Map<String, Object> fullScore = healthService != null ? healthService.scoreMcp(m) : null;
            Map<String, Object> ihMeta = new LinkedHashMap<>();
            ihMeta.put("kind", "MCP");
            ihMeta.put("code", m.getMcpCode());
            ihMeta.put("category", safe(m.getCategoryName()));
            ihMeta.put("sourceType", safe(m.getSourceType(), "NATIVE"));
            ihMeta.put("toolCount", toolCount);
            ihMeta.put("authMode", safe(m.getAuthMode(), "OAUTH21_OR_BEARER"));
            // Sanitized public summary ONLY (zero employee names, zero internal orgName, zero internal call counts!)
            ihMeta.put("healthSummary", AssetHealthService.toPublicSummary(fullScore));

            Map<String, Object> server = new LinkedHashMap<>();
            server.put("name", registryName);
            server.put("title", safe(m.getNameCn(), registryName));
            server.put("description", safe(m.getSummary()));
            server.put("version", safe(m.getActiveVersion(), safe(m.getVersion(), "v1.0.0")));
            server.put("status", "active");
            server.put("remotes", List.of(Map.of(
                    "type", "streamable-http",
                    "url", origin + "/mcp/v1/" + m.getMcpCode()
            )));
            server.put("_meta", Map.of("io.intellihub/registry", ihMeta));

            out.add(Map.of("server", server));
        }

        if (bundleMapper != null) {
            List<McpBundle> bundles = bundleMapper.selectList(new LambdaQueryWrapper<McpBundle>()
                    .eq(McpBundle::getStatus, "PUBLISHED")
                    .orderByAsc(McpBundle::getBundleCode));
            Map<String, List<McpBundleTool>> toolsByBundle = new HashMap<>();
            if (bundleToolMapper != null && !bundles.isEmpty()) {
                List<McpBundleTool> allTools = bundleToolMapper.selectList(new LambdaQueryWrapper<McpBundleTool>()
                        .eq(McpBundleTool::getEnabled, true));
                if (allTools != null) {
                    for (McpBundleTool bt : allTools) {
                        toolsByBundle.computeIfAbsent(bt.getBundleCode(), k -> new ArrayList<>()).add(bt);
                    }
                }
            }

            for (McpBundle b : bundles) {
                String registryName = NAMESPACE + "/bundle-" + b.getBundleCode().toLowerCase(Locale.ROOT);
                List<McpBundleTool> bTools = toolsByBundle.getOrDefault(b.getBundleCode(), List.of());
                long activeToolCnt = bTools.stream()
                        .filter(t -> !brokenCodes.contains(safe(t.getSourceMcpCode())))
                        .count();
                Map<String, Object> bundleScore = healthService != null
                        ? healthService.scoreBundle(b, bTools, mcpByCode, brokenCodes)
                        : null;

                Map<String, Object> ihMeta = new LinkedHashMap<>();
                ihMeta.put("kind", "VMCP_BUNDLE");
                ihMeta.put("code", b.getBundleCode());
                ihMeta.put("exposureMode", safe(b.getExposureMode(), "DIRECT"));
                ihMeta.put("toolCount", activeToolCnt);
                ihMeta.put("clientToolCount", "DYNAMIC_SEARCH".equalsIgnoreCase(b.getExposureMode()) ? 2 : activeToolCnt);
                ihMeta.put("healthSummary", AssetHealthService.toPublicSummary(bundleScore));

                Map<String, Object> server = new LinkedHashMap<>();
                server.put("name", registryName);
                server.put("title", safe(b.getName(), registryName));
                server.put("description", safe(b.getDescription()));
                server.put("version", safe(b.getVersion(), "v1.0.0"));
                server.put("status", "active");
                server.put("remotes", List.of(Map.of(
                        "type", "streamable-http",
                        "url", origin + "/mcp/bundle/" + b.getBundleCode()
                )));
                server.put("_meta", Map.of("io.intellihub/registry", ihMeta));

                out.add(Map.of("server", server));
            }
        }
        return Collections.unmodifiableList(out);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> filterServers(List<Map<String, Object>> all, String search, String type) {
        String kw = search != null ? search.trim().toLowerCase(Locale.ROOT) : "";
        String tFilter = type != null ? type.trim().toUpperCase(Locale.ROOT) : "ALL";
        List<Map<String, Object>> filtered = new ArrayList<>();
        for (Map<String, Object> entry : all) {
            Map<String, Object> srv = (Map<String, Object>) entry.get("server");
            Map<String, Object> meta = (Map<String, Object>) ((Map<String, Object>) srv.get("_meta")).get("io.intellihub/registry");
            String kind = safe(meta.get("kind"));
            if ("MCP".equals(tFilter) && !"MCP".equals(kind)) continue;
            if ("BUNDLE".equals(tFilter) && !"VMCP_BUNDLE".equals(kind)) continue;
            if (!kw.isBlank()) {
                String hay = (safe(srv.get("name")) + " " + safe(srv.get("title")) + " "
                        + safe(srv.get("description")) + " " + safe(meta.get("code")) + " "
                        + safe(meta.get("category"))).toLowerCase(Locale.ROOT);
                if (!hay.contains(kw)) continue;
            }
            filtered.add(entry);
        }
        return filtered;
    }

    private int countTools(String toolsJson) {
        if (toolsJson == null || toolsJson.isBlank()) return 0;
        try { return json.readValue(toolsJson, List.class).size(); } catch (Exception e) { return 0; }
    }

    private static String extractBearerToken(HttpServletRequest req) {
        if (req == null) return null;
        String auth = req.getHeader("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) {
            return auth.substring(7).trim();
        }
        return null;
    }

    private String resolveOrigin(HttpServletRequest req) {
        if (req == null) return "http://127.0.0.1:8080";
        String scheme = req.getScheme() != null ? req.getScheme() : "http";
        String host = req.getServerName() != null ? req.getServerName() : "127.0.0.1";
        int port = req.getServerPort();
        boolean def = ("http".equalsIgnoreCase(scheme) && port == 80) || ("https".equalsIgnoreCase(scheme) && port == 443) || port <= 0;
        return scheme + "://" + host + (def ? "" : (":" + port));
    }

    private static String safe(Object o) { return o == null ? "" : String.valueOf(o); }
    private static String safe(Object o, String def) {
        String s = safe(o);
        return s.isBlank() ? def : s;
    }

    private static final class CachedRegistrySnapshot {
        final String origin;
        final String brokenKey;
        final long loadedAtMs;
        final List<Map<String, Object>> entries;

        CachedRegistrySnapshot(String origin, String brokenKey, long loadedAtMs, List<Map<String, Object>> entries) {
            this.origin = origin;
            this.brokenKey = brokenKey;
            this.loadedAtMs = loadedAtMs;
            this.entries = entries;
        }
    }
}
