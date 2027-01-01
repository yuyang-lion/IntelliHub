package com.corp.mcp.service;

import com.corp.mcp.entity.*;
import com.corp.mcp.mapper.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.net.InetAddress;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class NacosSyncServiceTests {

    private final Map<String, NacosRegistryConfig> regDb = new LinkedHashMap<>();
    private final Map<String, NacosSyncRecord> recDb = new LinkedHashMap<>();
    private final Map<String, ApiDataSource> srcDb = new LinkedHashMap<>();
    private final Map<String, LegacyApi> apiDb = new LinkedHashMap<>();
    private final Map<String, McpService> mcpDb = new LinkedHashMap<>();
    private final Map<String, SkillAsset> skillDb = new LinkedHashMap<>();
    private final Map<String, McpContractBaseline> baselineDb = new LinkedHashMap<>();

    private NacosSyncService nacosService;
    private RuntimeGuardService runtimeGuard;

    @SuppressWarnings("unchecked")
    private <T, M> M fakeMapper(Class<M> iface, Map<String, T> store, java.util.function.Function<T, String> idFn) {
        return (M) Proxy.newProxyInstance(iface.getClassLoader(), new Class<?>[]{iface}, (proxy, method, args) -> {
            return switch (method.getName()) {
                case "selectById" -> store.get(String.valueOf(args[0]));
                case "selectList" -> new ArrayList<>(store.values());
                case "selectCount" -> (long) store.size();
                case "insert", "updateById" -> {
                    T e = (T) args[0];
                    store.put(idFn.apply(e), e);
                    yield 1;
                }
                case "deleteById" -> store.remove(String.valueOf(args[0])) != null ? 1 : 0;
                case "delete" -> {
                    int n = store.size();
                    store.clear();
                    yield n;
                }
                default -> null;
            };
        });
    }

    @BeforeEach
    void setup() {
        regDb.clear();
        recDb.clear();
        srcDb.clear();
        apiDb.clear();
        mcpDb.clear();
        skillDb.clear();
        baselineDb.clear();

        OutboundUrlGuard guard = new OutboundUrlGuard(null, null, null,
                host -> host.matches("^[0-9.]+$")
                        ? new InetAddress[]{InetAddress.getByName(host)}
                        : new InetAddress[]{InetAddress.getByName("93.184.216.34")},
                k -> "");
        CryptoService crypto = new CryptoService();
        runtimeGuard = new RuntimeGuardService(
                fakeMapper(McpContractBaselineMapper.class, baselineDb, McpContractBaseline::getMcpCode),
                null, null, null, null, null, null, null
        );

        nacosService = new NacosSyncService(
                fakeMapper(NacosRegistryConfigMapper.class, regDb, NacosRegistryConfig::getId),
                fakeMapper(NacosSyncRecordMapper.class, recDb, NacosSyncRecord::getId),
                fakeMapper(ApiDataSourceMapper.class, srcDb, ApiDataSource::getSourceId),
                fakeMapper(LegacyApiMapper.class, apiDb, LegacyApi::getApiCode),
                fakeMapper(McpServiceMapper.class, mcpDb, McpService::getMcpCode),
                fakeMapper(SkillAssetMapper.class, skillDb, SkillAsset::getSkillCode),
                null, null, null, guard, crypto, null
        );
        nacosService.setRuntimeGuardService(runtimeGuard);
        nacosService.setAssetHealthService(new AssetHealthService(null, null, runtimeGuard));
    }

    @Test
    void nacosRegistryShouldEnforceSsrfAndEncryptCredentials() {
        assertThrows(IllegalStateException.class, () -> nacosService.saveRegistry(Map.of(
                "name", "Bad Loopback", "serverAddr", "http://127.0.0.1:8848"
        ), "u_admin", "admin"));
        assertThrows(IllegalStateException.class, () -> nacosService.saveRegistry(Map.of(
                "name", "Bad Meta", "serverAddr", "http://169.254.169.254:8848"
        ), "u_admin", "admin"));

        Map<String, Object> saved = nacosService.saveRegistry(Map.of(
                "name", "Prod Nacos",
                "serverAddr", "https://nacos.example.com:8848/",
                "namespaceId", "prod-ns",
                "groupName", "DEFAULT_GROUP",
                "authMode", "USER_PASS",
                "username", "nacos_sync",
                "secret", "super-secret-nacos-pwd"
        ), "u_admin", "admin");

        assertNotNull(saved.get("id"));
        assertEquals("https://nacos.example.com:8848", saved.get("serverAddr"));
        assertEquals(Boolean.TRUE, saved.get("hasSecret"));
        assertFalse(String.valueOf(saved).contains("super-secret-nacos-pwd"), "Plaintext Nacos secret must never leak");
    }

    @Test
    void openApiExtractionAndForwardWrapShouldCreateNacosSourceAndControlledMcp() {
        String sampleOpenApi = """
                {
                  "openapi": "3.0.1",
                  "paths": {
                    "/api/v1/orders": {
                      "get": { "summary": "Query orders", "operationId": "listOrders" },
                      "post": { "summary": "Create order", "operationId": "createOrder" }
                    },
                    "/api/v1/orders/{id}": {
                      "delete": { "summary": "Delete order", "operationId": "deleteOrder" }
                    }
                  }
                }
                """;
        List<Map<String, Object>> apis = nacosService.extractApisFromOpenApi(sampleOpenApi, "order-svc");
        assertEquals(3, apis.size());
        assertEquals("READ_ONLY", apis.get(0).get("riskLevel"));
        assertEquals("WRITE", apis.get(1).get("riskLevel"));
        assertEquals("HIGH_RISK", apis.get(2).get("riskLevel"));

        Map<String, Object> reg = nacosService.saveRegistry(Map.of(
                "name", "Prod Nacos", "serverAddr", "https://nacos.example.com:8848", "namespaceId", "prod"
        ), "u_admin", "admin");
        String regId = String.valueOf(reg.get("id"));

        Map<String, Object> disc = nacosService.discoverServices(regId, true, "admin");
        assertEquals(3, ((Number) disc.get("discoveredCount")).intValue());
        NacosSyncRecord pulled = recDb.values().iterator().next();

        Map<String, Object> wrapped = nacosService.wrapServiceToMcp(regId, Map.of(
                "recordId", pulled.getId(),
                "action", "DRAFT",
                "appCode", "00601001",
                "categoryId", "business"
        ), "u_admin", "admin");

        String mcpCode = String.valueOf(wrapped.get("mcpCode"));
        assertEquals("DRAFT", wrapped.get("status"));
        assertTrue(mcpDb.containsKey(mcpCode));
        assertEquals("API_WRAPPER", mcpDb.get(mcpCode).getSourceType());
        assertEquals("NACOS_SYNC", srcDb.get(String.valueOf(wrapped.get("sourceId"))).getSourceType());
        assertTrue(apiDb.size() >= 2);
    }

    @Test
    void reverseAiRegistryPayloadShouldEnforcePublishedAndBlockCircuitBrokenMcps() {
        McpService draft = new McpService();
        draft.setMcpCode("M_DRAFT");
        draft.setStatus("DRAFT");
        draft.setMarketStatus("UNLISTED");
        mcpDb.put(draft.getMcpCode(), draft);
        assertThrows(SecurityException.class, () ->
                nacosService.buildAiRegistryPayload("MCP", "M_DRAFT", "INTELLIHUB_AI_REGISTRY", "public", "http://127.0.0.1:8080"));

        McpService pub = new McpService();
        pub.setMcpCode("M_PUB");
        pub.setNameEn("order-mcp");
        pub.setNameCn("订单查询 MCP");
        pub.setStatus("PUBLISHED");
        pub.setMarketStatus("LISTED");
        pub.setHealth("HEALTHY");
        pub.setVersion("v1.2.0");
        pub.setToolsJson("[{\"toolName\":\"query_order\",\"desc\":\"查询订单\",\"riskLevel\":\"READ_ONLY\"}]");
        mcpDb.put(pub.getMcpCode(), pub);

        Map<String, Object> payload = nacosService.buildAiRegistryPayload("MCP", "M_PUB", "INTELLIHUB_AI_REGISTRY", "prod", "https://ih.corp.internal");
        assertEquals("nacos-ai-registry/v1", payload.get("specVersion"));
        assertEquals("MCPServer", payload.get("kind"));
        assertEquals("intellihub-mcp-m_pub.json", payload.get("dataId"));
        assertEquals("https://ih.corp.internal/mcp/v1/M_PUB", payload.get("endpoint"));
        assertTrue(payload.get("healthSummary") instanceof Map<?, ?>);

        // Circuit-broken Rug-Pull MCP MUST be blocked from reverse Nacos registration!
        McpContractBaseline broken = new McpContractBaseline();
        broken.setMcpCode("M_PUB");
        broken.setCircuitBroken(true);
        baselineDb.put("M_PUB", broken);
        assertThrows(SecurityException.class, () ->
                nacosService.buildAiRegistryPayload("MCP", "M_PUB", "INTELLIHUB_AI_REGISTRY", "prod", "https://ih.corp.internal"));

        // Published Skill payload
        SkillAsset sk = new SkillAsset();
        sk.setSkillCode("S_PUB");
        sk.setSlug("@corp/sql-analyst");
        sk.setNameCn("SQL 分析技能");
        sk.setStatus("PUBLISHED");
        sk.setMarketStatus("LISTED");
        sk.setVersion("v2.0.0");
        sk.setBoundMcpsJson("[\"M_PUB\"]");
        skillDb.put("S_PUB", sk);
        Map<String, Object> skPayload = nacosService.buildAiRegistryPayload("SKILL", "S_PUB", "INTELLIHUB_AI_REGISTRY", "prod", "https://ih.corp.internal");
        assertEquals("AISkill", skPayload.get("kind"));
        assertEquals("intellihub-skill-s_pub.json", skPayload.get("dataId"));
    }
}
