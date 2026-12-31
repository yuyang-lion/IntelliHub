package com.corp.mcp.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.corp.mcp.entity.McpBundle;
import com.corp.mcp.entity.McpBundleTool;
import com.corp.mcp.entity.McpService;
import com.corp.mcp.mapper.McpBundleMapper;
import com.corp.mcp.mapper.McpBundleToolMapper;
import com.corp.mcp.mapper.McpServiceMapper;
import com.corp.mcp.service.AssetHealthService;
import com.corp.mcp.service.RuntimeGuardService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * Official MCP Registry Spec-Compatible Read-Only Discovery API (v4.6).
 * Exposes ONLY PUBLISHED && LISTED MCPs (excluding runtime circuit-broken services)
 * and PUBLISHED Virtual Aggregated MCP Role Bundles (vMCP).
 */
@RestController
@RequestMapping("/v1/servers")
public class McpRegistryController {
    private static final String NAMESPACE = "com.intellihub";

    private final McpServiceMapper mcpMapper;
    private final McpBundleMapper bundleMapper;
    private final McpBundleToolMapper bundleToolMapper;
    private final AssetHealthService healthService;
    private final RuntimeGuardService runtimeGuardService;
    private final ObjectMapper json = new ObjectMapper();

    public McpRegistryController(McpServiceMapper mcpMapper,
                                 @Autowired(required = false) McpBundleMapper bundleMapper,
                                 @Autowired(required = false) McpBundleToolMapper bundleToolMapper,
                                 @Autowired(required = false) AssetHealthService healthService,
                                 @Autowired(required = false) RuntimeGuardService runtimeGuardService) {
        this.mcpMapper = mcpMapper;
        this.bundleMapper = bundleMapper;
        this.bundleToolMapper = bundleToolMapper;
        this.healthService = healthService;
        this.runtimeGuardService = runtimeGuardService;
    }

    @GetMapping
    public Map<String, Object> listServers(@RequestParam(required = false) String search,
                                           @RequestParam(required = false, defaultValue = "ALL") String type,
                                           @RequestParam(required = false, defaultValue = "30") int limit,
                                           @RequestParam(required = false) String cursor,
                                           HttpServletRequest req) {
        String origin = resolveOrigin(req);
        int cappedLimit = Math.max(1, Math.min(100, limit));
        int offset = 0;
        if (cursor != null && !cursor.isBlank()) {
            try { offset = Math.max(0, Integer.parseInt(cursor.trim())); } catch (Exception ignored) {}
        }

        List<Map<String, Object>> all = collectActiveServers(origin, search, type);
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
        metadata.put("version", "4.6.0");

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("servers", page);
        out.put("metadata", metadata);
        return out;
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getServerById(@PathVariable String id, HttpServletRequest req) {
        return findAndRespond(id, resolveOrigin(req));
    }

    @GetMapping("/{namespace}/{name}")
    public ResponseEntity<?> getServerByNamespacedName(@PathVariable String namespace,
                                                       @PathVariable String name,
                                                       HttpServletRequest req) {
        return findAndRespond(namespace + "/" + name, resolveOrigin(req));
    }

    private ResponseEntity<?> findAndRespond(String key, String origin) {
        String needle = key != null ? key.trim().toLowerCase(Locale.ROOT) : "";
        for (Map<String, Object> entry : collectActiveServers(origin, null, "ALL")) {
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

    private List<Map<String, Object>> collectActiveServers(String origin, String search, String type) {
        String kw = search != null ? search.trim().toLowerCase(Locale.ROOT) : "";
        String tFilter = type != null ? type.trim().toUpperCase(Locale.ROOT) : "ALL";
        Set<String> brokenCodes = runtimeGuardService != null ? runtimeGuardService.listCircuitBrokenMcpCodes() : Set.of();

        List<Map<String, Object>> out = new ArrayList<>();

        if ("ALL".equals(tFilter) || "MCP".equals(tFilter)) {
            List<McpService> mcps = mcpMapper.selectList(new LambdaQueryWrapper<McpService>()
                    .eq(McpService::getStatus, "PUBLISHED")
                    .eq(McpService::getMarketStatus, "LISTED")
                    .orderByAsc(McpService::getMcpCode));
            for (McpService m : mcps) {
                // Automatically exclude circuit-broken (Rug-Pull poisoned) MCPs from public registry discovery!
                if (brokenCodes.contains(m.getMcpCode())) continue;

                String slug = safe(m.getNameEn()).isBlank() ? m.getMcpCode().toLowerCase(Locale.ROOT) : m.getNameEn().toLowerCase(Locale.ROOT);
                String registryName = NAMESPACE + "/" + slug;
                if (!kw.isBlank()) {
                    String hay = (registryName + " " + safe(m.getMcpCode()) + " " + safe(m.getNameCn()) + " " + safe(m.getSummary()) + " " + safe(m.getCategoryName())).toLowerCase(Locale.ROOT);
                    if (!hay.contains(kw)) continue;
                }

                int toolCount = countTools(m.getToolsJson());
                Map<String, Object> ihMeta = new LinkedHashMap<>();
                ihMeta.put("kind", "MCP");
                ihMeta.put("code", m.getMcpCode());
                ihMeta.put("category", safe(m.getCategoryName()));
                ihMeta.put("orgName", safe(m.getOrgName()));
                ihMeta.put("sourceType", safe(m.getSourceType(), "NATIVE"));
                ihMeta.put("toolCount", toolCount);
                ihMeta.put("authMode", safe(m.getAuthMode(), "OAUTH21_OR_BEARER"));
                ihMeta.put("healthScore", healthService != null ? healthService.scoreMcp(m) : Map.of("overallGrade", "A"));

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
        }

        if (("ALL".equals(tFilter) || "BUNDLE".equals(tFilter)) && bundleMapper != null) {
            List<McpBundle> bundles = bundleMapper.selectList(new LambdaQueryWrapper<McpBundle>()
                    .eq(McpBundle::getStatus, "PUBLISHED")
                    .orderByAsc(McpBundle::getBundleCode));
            for (McpBundle b : bundles) {
                String registryName = NAMESPACE + "/bundle-" + b.getBundleCode().toLowerCase(Locale.ROOT);
                if (!kw.isBlank()) {
                    String hay = (registryName + " " + safe(b.getBundleCode()) + " " + safe(b.getName()) + " " + safe(b.getDescription())).toLowerCase(Locale.ROOT);
                    if (!hay.contains(kw)) continue;
                }
                long toolCnt = bundleToolMapper != null
                        ? bundleToolMapper.selectCount(new LambdaQueryWrapper<McpBundleTool>()
                                .eq(McpBundleTool::getBundleCode, b.getBundleCode())
                                .eq(McpBundleTool::getEnabled, true))
                        : 0;
                Map<String, Object> ihMeta = new LinkedHashMap<>();
                ihMeta.put("kind", "VMCP_BUNDLE");
                ihMeta.put("code", b.getBundleCode());
                ihMeta.put("exposureMode", safe(b.getExposureMode(), "DIRECT"));
                ihMeta.put("toolCount", toolCnt);
                ihMeta.put("clientToolCount", "DYNAMIC_SEARCH".equalsIgnoreCase(b.getExposureMode()) ? 2 : toolCnt);
                ihMeta.put("healthScore", Map.of("overallScore", 94, "overallGrade", "A", "securityGrade", "A", "reliabilityGrade", "A", "maintenanceGrade", "A"));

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
        return out;
    }

    private int countTools(String toolsJson) {
        if (toolsJson == null || toolsJson.isBlank()) return 0;
        try { return json.readValue(toolsJson, List.class).size(); } catch (Exception e) { return 0; }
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
}
