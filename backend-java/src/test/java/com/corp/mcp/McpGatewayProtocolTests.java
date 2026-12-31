package com.corp.mcp;

import com.corp.mcp.controller.PortalController;
import com.corp.mcp.entity.McpService;
import com.corp.mcp.entity.McpSubscription;
import com.corp.mcp.mapper.McpServiceMapper;
import com.corp.mcp.mapper.McpSubscriptionMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies strict MCP 2025-03-26 Streamable HTTP protocol compliance on /mcp/v1/{mcpCode}
 * for WorkBuddy / Cursor / Claude Code / @modelcontextprotocol/sdk clients.
 */
class McpGatewayProtocolTests {

    @SuppressWarnings("unchecked")
    @Test
    void mcpGatewayReturnsSpecCompliantInitializeNotificationToolsListAndToolsCall() {
        McpService svc = new McpService();
        svc.setMcpCode("M0060100021");
        svc.setNameEn("order-business-mcp");
        svc.setNameCn("综合业务查询办理 MCP");
        svc.setVersion("v1.0.0");
        svc.setToolsJson("""
                [
                  {
                    "toolName":"order-business-query","toolCnName":"已订购业务查询","riskLevel":"READ_ONLY",
                    "desc":"实时查询指定用户已办理的套餐、增值业务及活动状态。",
                    "inputSchema":{"type":"object","required":["ServiceNumber"],"properties":{
                      "ServiceNumber":{"type":"string","description":"11位业务号码"}
                    }}
                  }
                ]
                """);

        McpSubscription sub = new McpSubscription();
        sub.setMcpCode("M0060100021");
        sub.setStatus("ACTIVE");
        sub.setToken("mcp_trial_unit_test_123");

        McpServiceMapper mcpMapper = (McpServiceMapper) Proxy.newProxyInstance(
                McpServiceMapper.class.getClassLoader(),
                new Class<?>[]{McpServiceMapper.class},
                (p, m, a) -> "selectById".equals(m.getName()) ? svc : null
        );
        McpSubscriptionMapper subMapper = (McpSubscriptionMapper) Proxy.newProxyInstance(
                McpSubscriptionMapper.class.getClassLoader(),
                new Class<?>[]{McpSubscriptionMapper.class},
                (p, m, a) -> "selectList".equals(m.getName()) ? List.of(sub) : null
        );

        PortalController ctrl = new PortalController(mcpMapper, subMapper, null, null, null, null, null, null, null);
        String auth = "Bearer mcp_trial_unit_test_123";

        // 1. initialize MUST include capabilities object + protocolVersion + serverInfo
        ResponseEntity<?> initRes = ctrl.mcpGateway("M0060100021", auth, Map.of(
                "jsonrpc", "2.0", "id", 1, "method", "initialize",
                "params", Map.of("protocolVersion", "2025-03-26", "capabilities", Map.of())
        ));
        assertEquals(200, initRes.getStatusCode().value());
        Map<String, Object> initBody = (Map<String, Object>) initRes.getBody();
        assertNotNull(initBody);
        Map<String, Object> initResult = (Map<String, Object>) initBody.get("result");
        assertEquals("2025-03-26", initResult.get("protocolVersion"));
        assertInstanceOf(Map.class, initResult.get("capabilities"), "capabilities MUST be an object for MCP SDK Zod validation");
        assertInstanceOf(Map.class, initResult.get("serverInfo"));

        // 2. notifications/initialized (no id) MUST return HTTP 202 Accepted
        ResponseEntity<?> notifRes = ctrl.mcpGateway("M0060100021", auth, Map.of(
                "jsonrpc", "2.0", "method", "notifications/initialized"
        ));
        assertEquals(202, notifRes.getStatusCode().value());

        // 3. tools/list MUST normalize toolName/desc -> name/description/inputSchema
        ResponseEntity<?> listRes = ctrl.mcpGateway("M0060100021", auth, Map.of(
                "jsonrpc", "2.0", "id", 2, "method", "tools/list"
        ));
        assertEquals(200, listRes.getStatusCode().value());
        Map<String, Object> listResult = (Map<String, Object>) ((Map<String, Object>) listRes.getBody()).get("result");
        List<Map<String, Object>> tools = (List<Map<String, Object>>) listResult.get("tools");
        assertEquals(1, tools.size());
        assertEquals("order-business-query", tools.get(0).get("name"));
        assertTrue(String.valueOf(tools.get(0).get("description")).contains("已订购业务查询"));
        assertInstanceOf(Map.class, tools.get(0).get("inputSchema"));

        // 4. tools/call MUST return CallToolResult with content[] and isError
        ResponseEntity<?> callRes = ctrl.mcpGateway("M0060100021", auth, Map.of(
                "jsonrpc", "2.0", "id", 3, "method", "tools/call",
                "params", Map.of("name", "order-business-query", "arguments", Map.of("ServiceNumber", "13800138000"))
        ));
        assertEquals(200, callRes.getStatusCode().value());
        Map<String, Object> callResult = (Map<String, Object>) ((Map<String, Object>) callRes.getBody()).get("result");
        assertEquals(Boolean.FALSE, callResult.get("isError"));
        List<Map<String, Object>> content = (List<Map<String, Object>>) callResult.get("content");
        assertNotNull(content);
        assertEquals("text", content.get(0).get("type"));
        assertTrue(String.valueOf(content.get(0).get("text")).contains("order-business-query"));

        // 5. ping returns empty object result
        ResponseEntity<?> pingRes = ctrl.mcpGateway("M0060100021", auth, Map.of(
                "jsonrpc", "2.0", "id", 4, "method", "ping"
        ));
        assertEquals(200, pingRes.getStatusCode().value());
        assertEquals(Map.of(), ((Map<String, Object>) pingRes.getBody()).get("result"));
    }
}
