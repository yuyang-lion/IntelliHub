package com.corp.mcp.controller;

import com.corp.mcp.entity.McpService;
import com.corp.mcp.mapper.McpServiceMapper;
import com.corp.mcp.service.AssetHealthService;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.lang.reflect.Proxy;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class McpRegistryControllerTests {

    @SuppressWarnings("unchecked")
    private McpServiceMapper fakeMcpMapper(List<McpService> rows) {
        return (McpServiceMapper) Proxy.newProxyInstance(
                McpServiceMapper.class.getClassLoader(),
                new Class<?>[]{McpServiceMapper.class},
                (proxy, method, args) -> "selectList".equals(method.getName()) ? rows : null
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void publicRegistryShouldSanitizeInternalFieldsAndEnforceOptionalAuth() {
        McpService m = new McpService();
        m.setMcpCode("M0060100021");
        m.setNameEn("order-business-mcp");
        m.setNameCn("综合业务查询办理 MCP");
        m.setOrgName("政企事业部机密组织");
        m.setStatus("PUBLISHED");
        m.setMarketStatus("LISTED");
        m.setHealth("HEALTHY");
        m.setAuthMode("OAUTH21_OR_BEARER");
        m.setVersion("v1.0.0");
        m.setSummary("desc");
        m.setUsageMd("usage");
        m.setPublishedAt("2026-12-30");
        m.setUpdatedBy("张伟");

        AssetHealthService health = new AssetHealthService(null, null, null);

        // 1. Public mode: returns sanitized healthSummary, NEVER leaks orgName or checks/employee names
        McpRegistryController pubCtrl = new McpRegistryController(
                fakeMcpMapper(List.of(m)), null, null, health, null, null, null, k -> "false"
        );
        ResponseEntity<?> pubResp = pubCtrl.listServers(null, "ALL", 20, null, null);
        assertEquals(200, pubResp.getStatusCode().value());
        Map<String, Object> body = (Map<String, Object>) pubResp.getBody();
        List<Map<String, Object>> servers = (List<Map<String, Object>>) body.get("servers");
        assertEquals(1, servers.size());
        Map<String, Object> srv = (Map<String, Object>) servers.get(0).get("server");
        Map<String, Object> ihMeta = (Map<String, Object>) ((Map<String, Object>) srv.get("_meta")).get("io.intellihub/registry");

        assertFalse(ihMeta.containsKey("orgName"), "Public registry must not leak internal orgName");
        assertFalse(ihMeta.containsKey("healthScore"), "Public registry must not expose raw healthScore with checks");
        Map<String, Object> hs = (Map<String, Object>) ihMeta.get("healthSummary");
        assertNotNull(hs);
        assertEquals("A", hs.get("overallGrade"));
        assertFalse(hs.containsKey("checks"));
        assertFalse(hs.containsKey("calls7d"));
        assertFalse(String.valueOf(body).contains("张伟"), "Employee name must never appear in public registry response");
        assertFalse(String.valueOf(body).contains("政企事业部机密组织"), "Internal orgName must never appear in public registry response");

        // 2. Auth-required mode: rejects anonymous requests with 401 REGISTRY_AUTH_REQUIRED
        McpRegistryController authCtrl = new McpRegistryController(
                fakeMcpMapper(List.of(m)), null, null, health, null, null, null,
                k -> "APP_REGISTRY_REQUIRE_AUTH".equals(k) ? "true" : ""
        );
        ResponseEntity<?> unauthResp = authCtrl.listServers(null, "ALL", 20, null, null);
        assertEquals(401, unauthResp.getStatusCode().value());
        Map<String, Object> errBody = (Map<String, Object>) unauthResp.getBody();
        assertEquals("REGISTRY_AUTH_REQUIRED", errBody.get("error"));
    }
}
