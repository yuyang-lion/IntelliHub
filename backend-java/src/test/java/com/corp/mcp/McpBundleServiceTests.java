package com.corp.mcp;

import com.corp.mcp.entity.*;
import com.corp.mcp.mapper.*;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.McpBundleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for McpBundleService (v4.4 Virtual Aggregated MCP / Role Bundles + Dynamic Tool Discovery):
 * 1. DIRECT mode tools/list returns only curated allowlisted tools with domain prefixes
 * 2. DYNAMIC_SEARCH mode tools/list returns exactly 2 meta-tools with dynamic aggregated domain summary
 * 3. intellihub_search_tools matches Chinese/English intents across heterogeneous sources
 * 4. intellihub_call_tool blocks unapproved/cropped tools & enforces HIGH_RISK HITL, routes allowed tools
 * 5. Preview as User enforces resigned/role boundaries and reports hidden high-risk tools + visual topology
 * 6. Save rejects FORBIDDEN tools; publish fast-tracks pure READ_ONLY and triggers BPMN for WRITE/HIGH_RISK
 */
class McpBundleServiceTests {

    private Map<String, McpBundle> bundleDb;
    private List<McpBundleTool> toolDb;
    private Map<String, McpService> mcpDb;
    private List<McpOrder> orderDb;
    private List<McpAuditLog> auditDb;
    private McpBundleService service;

    @BeforeEach
    void setUp() {
        bundleDb = new LinkedHashMap<>();
        toolDb = new ArrayList<>();
        mcpDb = new LinkedHashMap<>();
        orderDb = new ArrayList<>();
        auditDb = new ArrayList<>();

        McpService orderMcp = new McpService();
        orderMcp.setMcpCode("M0060100021");
        orderMcp.setNameCn("综合业务查询办理 MCP");
        orderMcp.setNameEn("order-business-mcp");
        orderMcp.setSourceType("NATIVE");
        orderMcp.setStatus("PUBLISHED");
        orderMcp.setMarketStatus("LISTED");
        orderMcp.setToolsJson("[{\"toolName\":\"order-business-query\",\"toolCnName\":\"已订购业务查询\",\"desc\":\"查询套餐\",\"riskLevel\":\"READ_ONLY\"},{\"toolName\":\"account-balance-adjust\",\"toolCnName\":\"账户调账\",\"desc\":\"资金调账\",\"riskLevel\":\"HIGH_RISK\"}]");
        mcpDb.put(orderMcp.getMcpCode(), orderMcp);

        McpService biMcp = new McpService();
        biMcp.setMcpCode("M0060100045");
        biMcp.setNameCn("企业数据 BI 洞察 MCP");
        biMcp.setNameEn("bi-insight-mcp");
        biMcp.setSourceType("NATIVE");
        biMcp.setStatus("PUBLISHED");
        biMcp.setMarketStatus("LISTED");
        biMcp.setToolsJson("[{\"toolName\":\"bi-sql-query\",\"toolCnName\":\"BI SQL 洞察\",\"desc\":\"经营分析 SQL\",\"riskLevel\":\"READ_ONLY\"}]");
        mcpDb.put(biMcp.getMcpCode(), biMcp);

        McpBundle dyn = new McpBundle();
        dyn.setBundleCode("vmcp-dev-test");
        dyn.setName("研发全栈测试包");
        dyn.setDescription("聚合订单与 BI");
        dyn.setExposureMode("DYNAMIC_SEARCH");
        dyn.setNamePrefixEnabled(true);
        dyn.setTargetRoleCodesJson("[\"PROVIDER\",\"CONSUMER\"]");
        dyn.setTargetOrgIdsJson("[]");
        dyn.setLinkedSkillCodesJson("[]");
        dyn.setStatus("PUBLISHED");
        dyn.setVersion("v1.0.0");
        bundleDb.put(dyn.getBundleCode(), dyn);

        McpBundleTool t1 = new McpBundleTool();
        t1.setId("bt1"); t1.setBundleCode("vmcp-dev-test"); t1.setSourceMcpCode("M0060100021");
        t1.setSourceMcpName("综合业务查询办理 MCP"); t1.setSourceType("NATIVE"); t1.setDomainPrefix("order");
        t1.setOriginalToolName("order-business-query"); t1.setExposedToolName("order__order-business-query");
        t1.setToolDescription("实时查询客户已订购套餐与业务状态"); t1.setRiskLevel("READ_ONLY"); t1.setEnabled(true);

        McpBundleTool t2 = new McpBundleTool();
        t2.setId("bt2"); t2.setBundleCode("vmcp-dev-test"); t2.setSourceMcpCode("M0060100045");
        t2.setSourceMcpName("企业数据 BI 洞察 MCP"); t2.setSourceType("NATIVE"); t2.setDomainPrefix("bi");
        t2.setOriginalToolName("bi-sql-query"); t2.setExposedToolName("bi__bi-sql-query");
        t2.setToolDescription("执行只读企业经营分析 SQL"); t2.setRiskLevel("READ_ONLY"); t2.setEnabled(true);

        McpBundleTool t3 = new McpBundleTool();
        t3.setId("bt3"); t3.setBundleCode("vmcp-dev-test"); t3.setSourceMcpCode("M0060100021");
        t3.setSourceMcpName("综合业务查询办理 MCP"); t3.setSourceType("NATIVE"); t3.setDomainPrefix("order");
        t3.setOriginalToolName("account-balance-adjust"); t3.setExposedToolName("order__account-balance-adjust");
        t3.setToolDescription("账户资金调账"); t3.setRiskLevel("HIGH_RISK"); t3.setEnabled(true);
        toolDb.addAll(List.of(t1, t2, t3));

        McpBundleMapper bMapper = proxyMapper(McpBundleMapper.class, (m, args) -> switch (m.getName()) {
            case "selectById" -> bundleDb.get(String.valueOf(args[0]));
            case "selectList" -> new ArrayList<>(bundleDb.values());
            case "insert" -> { McpBundle b = (McpBundle) args[0]; bundleDb.put(b.getBundleCode(), b); yield 1; }
            case "updateById" -> { McpBundle b = (McpBundle) args[0]; bundleDb.put(b.getBundleCode(), b); yield 1; }
            case "deleteById" -> { bundleDb.remove(String.valueOf(args[0])); yield 1; }
            default -> null;
        });

        McpBundleToolMapper btMapper = proxyMapper(McpBundleToolMapper.class, (m, args) -> switch (m.getName()) {
            case "selectList" -> new ArrayList<>(toolDb);
            case "insert" -> { toolDb.add((McpBundleTool) args[0]); yield 1; }
            case "delete" -> { toolDb.clear(); yield 1; }
            default -> null;
        });

        McpServiceMapper mMapper = proxyMapper(McpServiceMapper.class, (m, args) -> switch (m.getName()) {
            case "selectById" -> mcpDb.get(String.valueOf(args[0]));
            case "selectList" -> new ArrayList<>(mcpDb.values());
            default -> null;
        });

        McpOrderMapper oMapper = proxyMapper(McpOrderMapper.class, (m, args) -> switch (m.getName()) {
            case "insert" -> { orderDb.add((McpOrder) args[0]); yield 1; }
            default -> null;
        });

        McpAuditLogMapper aMapper = proxyMapper(McpAuditLogMapper.class, (m, args) -> switch (m.getName()) {
            case "insert" -> { auditDb.add((McpAuditLog) args[0]); yield 1; }
            default -> null;
        });

        IamMemoryStore fakeIam = new IamMemoryStore(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null) {
            @Override
            public List<Map<String, Object>> listUsers() {
                return List.of(
                        Map.of("userId", "u_wangqiang", "name", "王强", "orgId", "00601", "orgName", "信息技术中心", "status", "ACTIVE", "roles", List.of("CONSUMER")),
                        Map.of("userId", "u_resigned", "name", "离职员工", "orgId", "00601", "orgName", "信息技术中心", "status", "RESIGNED", "roles", List.of("CONSUMER")),
                        Map.of("userId", "u_auditor", "name", "林审计", "orgId", "000", "orgName", "审计部", "status", "ACTIVE", "roles", List.of("SECURITY_AUDITOR"))
                );
            }
            @Override public List<Map<String, Object>> listRoles() { return List.of(); }
            @Override public List<Map<String, Object>> listOrgUnits() { return List.of(); }
        };

        service = new McpBundleService(bMapper, btMapper, mMapper, null, oMapper, aMapper, fakeIam, null, null);
    }

    @Test
    @SuppressWarnings("unchecked")
    void dynamicSearchModeExposesOnlyTwoMetaToolsWithDomainSummary() {
        Map<String, Object> user = Map.of("userId", "u_wangqiang", "name", "王强", "status", "ACTIVE", "roles", List.of("CONSUMER"));
        Map<String, Object> res = service.handleGatewayRpc("vmcp-dev-test",
                Map.of("jsonrpc", "2.0", "id", 1, "method", "tools/list"), user, "王强");
        assertEquals(200, res.get("httpStatus"));
        Map<String, Object> body = (Map<String, Object>) res.get("body");
        List<Map<String, Object>> tools = (List<Map<String, Object>>) ((Map<String, Object>) body.get("result")).get("tools");
        assertEquals(2, tools.size(), "DYNAMIC_SEARCH must expose exactly 2 meta-tools");
        assertEquals(McpBundleService.META_SEARCH_TOOL, tools.get(0).get("name"));
        assertEquals(McpBundleService.META_CALL_TOOL, tools.get(1).get("name"));
        String desc = String.valueOf(tools.get(0).get("description"));
        assertTrue(desc.contains("综合业务查询办理 MCP"), "Dynamic summary must tell LLM which MCPs live inside the vMCP");
        assertTrue(desc.contains("企业数据 BI 洞察 MCP"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void dynamicSearchFindsToolsAndDispatchesWhileBlockingCroppedAndHighRisk() {
        Map<String, Object> user = Map.of("userId", "u_wangqiang", "name", "王强", "status", "ACTIVE", "roles", List.of("CONSUMER"));

        // 1. Search via meta-tool
        Map<String, Object> searchRes = service.handleGatewayRpc("vmcp-dev-test",
                Map.of("jsonrpc", "2.0", "id", 2, "method", "tools/call",
                        "params", Map.of("name", McpBundleService.META_SEARCH_TOOL, "arguments", Map.of("query", "套餐 订单"))),
                user, "王强");
        String searchText = extractText(searchRes);
        assertTrue(searchText.contains("order__order-business-query"));

        // 2. Call allowed READ_ONLY tool via intellihub_call_tool
        Map<String, Object> callOk = service.handleGatewayRpc("vmcp-dev-test",
                Map.of("jsonrpc", "2.0", "id", 3, "method", "tools/call",
                        "params", Map.of("name", McpBundleService.META_CALL_TOOL,
                                "arguments", Map.of("tool_name", "order__order-business-query", "arguments", Map.of("phone", "13800000000")))),
                user, "王强");
        assertFalse(extractIsError(callOk));
        assertTrue(extractText(callOk).contains("M0060100021"));
        assertFalse(auditDb.isEmpty(), "Gateway call must record audit log");

        // 3. Call unapproved/cropped tool -> blocked
        Map<String, Object> callBlocked = service.handleGatewayRpc("vmcp-dev-test",
                Map.of("jsonrpc", "2.0", "id", 4, "method", "tools/call",
                        "params", Map.of("name", McpBundleService.META_CALL_TOOL,
                                "arguments", Map.of("tool_name", "secret__drop_table", "arguments", Map.of()))),
                user, "王强");
        assertTrue(extractIsError(callBlocked));
        assertTrue(extractText(callBlocked).contains("安全裁剪拦截"));

        // 4. Call HIGH_RISK tool without HITL -> blocked
        Map<String, Object> callHitl = service.handleGatewayRpc("vmcp-dev-test",
                Map.of("jsonrpc", "2.0", "id", 5, "method", "tools/call",
                        "params", Map.of("name", McpBundleService.META_CALL_TOOL,
                                "arguments", Map.of("tool_name", "order__account-balance-adjust", "arguments", Map.of("amount", 999)))),
                user, "王强");
        assertTrue(extractIsError(callHitl));
        assertTrue(extractText(callHitl).contains("HITL"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void directModeExposesCuratedPrefixedToolsDirectly() {
        bundleDb.get("vmcp-dev-test").setExposureMode("DIRECT");
        Map<String, Object> user = Map.of("userId", "u_wangqiang", "name", "王强", "status", "ACTIVE", "roles", List.of("CONSUMER"));
        Map<String, Object> res = service.handleGatewayRpc("vmcp-dev-test",
                Map.of("jsonrpc", "2.0", "id", 6, "method", "tools/list"), user, "王强");
        List<Map<String, Object>> tools = (List<Map<String, Object>>) ((Map<String, Object>) ((Map<String, Object>) res.get("body")).get("result")).get("tools");
        assertEquals(3, tools.size());
        assertEquals("order__order-business-query", tools.get(0).get("name"));
    }

    @Test
    void previewAsUserBlocksResignedAndOutOfScopeRoles() {
        Map<String, Object> okPrev = service.previewAsUser("vmcp-dev-test", "u_wangqiang", "订单");
        assertEquals(true, okPrev.get("eligible"));
        assertEquals(2, okPrev.get("clientToolCount"));

        Map<String, Object> resignedPrev = service.previewAsUser("vmcp-dev-test", "u_resigned", "订单");
        assertEquals(false, resignedPrev.get("eligible"));
        assertEquals(0, resignedPrev.get("clientToolCount"));

        Map<String, Object> outOfScope = service.previewAsUser("vmcp-dev-test", "u_auditor", "订单");
        assertEquals(false, outOfScope.get("eligible"));
    }

    @Test
    void forbiddenToolsRejectedAndConditionalBpmnApprovalEnforced() {
        assertThrows(IllegalArgumentException.class, () -> service.saveBundle(Map.of(
                "bundleCode", "vmcp-bad",
                "name", "违规测试包",
                "tools", List.of(Map.of("sourceMcpCode", "M0060100021", "originalToolName", "rm-rf", "riskLevel", "FORBIDDEN"))
        ), false, null, "u_zhangwei", "张伟"));

        // Publish bundle containing HIGH_RISK -> must trigger BPMN approval
        Map<String, Object> wfRes = service.publishBundle("vmcp-dev-test", false, "u_zhangwei", "张伟", "00601");
        assertEquals("BPMN_APPROVAL", wfRes.get("mode"));
        assertEquals("PENDING_APPROVAL", wfRes.get("status"));
        assertEquals(1, orderDb.size());
        assertEquals("BUNDLE_PUBLISH", orderDb.get(0).getOrderType());

        // Remove HIGH_RISK so only READ_ONLY remains -> direct fast-track publish
        toolDb.removeIf(t -> "HIGH_RISK".equals(t.getRiskLevel()));
        Map<String, Object> directRes = service.publishBundle("vmcp-dev-test", false, "u_zhangwei", "张伟", "00601");
        assertEquals("DIRECT_PUBLISH", directRes.get("mode"));
        assertEquals("PUBLISHED", directRes.get("status"));
    }

    @Test
    void gatewayBlocksResignedEmployeeWith403() {
        Map<String, Object> resigned = Map.of("userId", "u_resigned", "name", "离职员工", "status", "RESIGNED", "roles", List.of("CONSUMER"));
        Map<String, Object> res = service.handleGatewayRpc("vmcp-dev-test",
                Map.of("jsonrpc", "2.0", "id", 9, "method", "tools/list"), resigned, "离职员工");
        assertEquals(403, res.get("httpStatus"));
    }

    @SuppressWarnings("unchecked")
    private String extractText(Map<String, Object> res) {
        Map<String, Object> body = (Map<String, Object>) res.get("body");
        Map<String, Object> result = (Map<String, Object>) body.get("result");
        List<Map<String, Object>> content = (List<Map<String, Object>>) result.get("content");
        return String.valueOf(content.get(0).get("text"));
    }

    @SuppressWarnings("unchecked")
    private boolean extractIsError(Map<String, Object> res) {
        Map<String, Object> body = (Map<String, Object>) res.get("body");
        Map<String, Object> result = (Map<String, Object>) body.get("result");
        return Boolean.TRUE.equals(result.get("isError"));
    }

    @FunctionalInterface
    interface Invoker { Object invoke(java.lang.reflect.Method method, Object[] args) throws Throwable; }

    @SuppressWarnings("unchecked")
    private <T> T proxyMapper(Class<T> iface, Invoker invoker) {
        return (T) Proxy.newProxyInstance(iface.getClassLoader(), new Class<?>[]{iface}, (proxy, method, args) -> {
            if ("toString".equals(method.getName())) return iface.getSimpleName() + "Proxy";
            if ("hashCode".equals(method.getName())) return System.identityHashCode(proxy);
            if ("equals".equals(method.getName())) return proxy == args[0];
            return invoker.invoke(method, args);
        });
    }
}
