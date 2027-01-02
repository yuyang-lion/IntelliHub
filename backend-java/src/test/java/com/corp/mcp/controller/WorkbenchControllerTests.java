package com.corp.mcp.controller;

import com.corp.mcp.entity.*;
import com.corp.mcp.mapper.*;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.UserSessionContext;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.lang.reflect.Proxy;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class WorkbenchControllerTests {

    @SuppressWarnings("unchecked")
    private <T> T listProxy(Class<T> iface, List<?> rows, Map<String, Object> byId, Long countVal) {
        return (T) Proxy.newProxyInstance(
                iface.getClassLoader(),
                new Class<?>[]{iface},
                (proxy, method, args) -> switch (method.getName()) {
                    case "selectList" -> rows;
                    case "selectById" -> (byId != null && args != null && args.length > 0) ? byId.get(String.valueOf(args[0])) : null;
                    case "selectCount" -> countVal != null ? countVal : (long) rows.size();
                    default -> null;
                }
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void workbenchShouldAggregateReal7dStatsEnforceSodAndExcludeOwnedRecommendations() {
        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));

        IamMemoryStore fakeIam = new IamMemoryStore(
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null) {
            @Override
            public List<Map<String, Object>> listUsers() {
                return List.of(Map.of(
                        "userId", "u_zhangwei",
                        "username", "zhangwei",
                        "name", "张伟",
                        "email", "zhangwei@corp.internal",
                        "orgCode", "001",
                        "orgName", "研发中心",
                        "roles", List.of("TECH_REVIEWER")
                ));
            }

            @Override
            public Map<String, Object> getUserPatView(String userId) {
                return Map.of("status", "ACTIVE", "patMasked", "ih_pat_abc••••1234", "patToken", "ih_pat_abc99991234");
            }

            @Override
            public List<Map<String, Object>> listSkillInstalls() {
                return List.of(Map.of(
                        "skillCode", "S001",
                        "nameCn", "合同审查 Skill",
                        "slug", "@corp/contract-audit",
                        "targetAgent", "Cursor",
                        "installPath", "~/.agents/skills/S001"
                ));
            }

            @Override
            public Map<String, Object> getGatewayAuthConfig() {
                return Map.of("keyRotationGraceHours", 24);
            }
        };

        UserSessionContext fakeSession = new UserSessionContext(null, "test-jwt-secret-key", 3600L) {
            @Override
            public String getCurrentUserId(IamMemoryStore store) { return "u_zhangwei"; }

            @Override
            public String getCurrentUserName(IamMemoryStore store) { return "张伟"; }

            @Override
            public Set<String> getCurrentUserRoles(IamMemoryStore store) { return Set.of("TECH_REVIEWER"); }

            @Override
            public boolean hasPermission(IamMemoryStore store, String... permCodes) {
                return permCodes != null && Arrays.asList(permCodes).contains("C02");
            }
        };

        McpSubscription sub = new McpSubscription();
        sub.setId("SUB1");
        sub.setMcpCode("M001");
        sub.setGrantType("FORMAL");
        sub.setAppName("研发助手");
        sub.setToken("mcp_live_abcdef123456");
        sub.setExpireAt("2028-01-01 00:00:00");
        sub.setStatus("ACTIVE");

        McpService m1 = new McpService();
        m1.setMcpCode("M001");
        m1.setNameCn("综合业务查询 MCP");
        m1.setStatus("PUBLISHED");
        m1.setTrialEnabled(true);
        McpService m2 = new McpService();
        m2.setMcpCode("M002");
        m2.setNameCn("工单归因分析 MCP");
        m2.setStatus("PUBLISHED");
        m2.setTrialEnabled(true);

        SkillAsset s1 = new SkillAsset();
        s1.setSkillCode("S001");
        s1.setNameCn("合同审查 Skill");
        s1.setStatus("PUBLISHED");
        s1.setInstalls(99);
        SkillAsset s2 = new SkillAsset();
        s2.setSkillCode("S002");
        s2.setNameCn("代码合规巡检 Skill");
        s2.setStatus("PUBLISHED");
        s2.setInstalls(42);

        McpOrder ownOrder = new McpOrder();
        ownOrder.setOrderNo("ORD_OWN");
        ownOrder.setOrderType("SUBSCRIBE");
        ownOrder.setApplicantId("u_zhangwei");
        ownOrder.setApplicantName("张伟");
        ownOrder.setTitle("自提服务");
        ownOrder.setStatus("PENDING");
        ownOrder.setCreatedAt(today + " 09:00");

        McpOrder otherOrder = new McpOrder();
        otherOrder.setOrderNo("ORD_OTHER");
        otherOrder.setOrderType("SUBSCRIBE");
        otherOrder.setApplicantId("u_lina");
        otherOrder.setApplicantName("李娜");
        otherOrder.setTitle("合同合规 MCP → 法务助手");
        otherOrder.setStatus("PENDING");
        otherOrder.setCreatedAt(today + " 09:10");

        McpAuditLog l1 = new McpAuditLog();
        l1.setCaller("张伟");
        l1.setMcpCode("M001");
        l1.setTime(today + " 08:30:00");
        l1.setStatus("SUCCESS");
        l1.setLatencyMs(100);
        McpAuditLog l2 = new McpAuditLog();
        l2.setCaller("u_zhangwei");
        l2.setMcpCode("M001");
        l2.setTime(today + " 08:40:00");
        l2.setStatus("ERROR");
        l2.setLatencyMs(200);
        McpAuditLog lOther = new McpAuditLog();
        lOther.setCaller("李娜");
        lOther.setMcpCode("M001");
        lOther.setTime(today + " 08:50:00");
        lOther.setStatus("SUCCESS");
        lOther.setLatencyMs(50);

        WorkbenchController controller = new WorkbenchController(
                fakeIam,
                fakeSession,
                listProxy(McpSubscriptionMapper.class, List.of(sub), null, 1L),
                listProxy(McpServiceMapper.class, List.of(m1, m2), Map.of("M001", m1, "M002", m2), 2L),
                listProxy(McpOrderMapper.class, List.of(ownOrder, otherOrder), null, 2L),
                listProxy(McpAuditLogMapper.class, List.of(l1, l2, lOther), null, 3L),
                listProxy(CliInstallMapper.class, List.of(), null, 0L),
                listProxy(CliAssetMapper.class, List.of(), null, 0L),
                listProxy(CliExecAuditMapper.class, List.of(), null, 0L),
                listProxy(SkillAssetMapper.class, List.of(s1, s2), null, 2L),
                listProxy(WfApprovalDelegationMapper.class, List.of(), null, 0L),
                listProxy(SysNotificationMapper.class, List.of(), null, 2L),
                null,
                null,
                null,
                null
        );

        Map<String, Object> res = controller.workbench(new MockHttpServletRequest());

        Map<String, Object> stats = (Map<String, Object>) res.get("stats");
        assertEquals(2, stats.get("calls7d"));
        assertEquals(50.0, stats.get("successRate7d"));
        assertEquals(150, stats.get("avgLatencyMs7d"));
        assertEquals(1, stats.get("todoApprovalCount"));
        assertEquals(1, stats.get("mySubmittedCount"));
        assertEquals(7, ((List<?>) stats.get("dailyCalls7d")).size());

        List<Map<String, Object>> todos = (List<Map<String, Object>>) res.get("todoApprovals");
        assertEquals(1, todos.size());
        assertEquals("ORD_OTHER", todos.get(0).get("orderNo"));

        List<Map<String, Object>> recs = (List<Map<String, Object>>) res.get("recommendations");
        assertEquals(2, recs.size());
        Set<String> recCodes = new HashSet<>();
        for (Map<String, Object> r : recs) recCodes.add(String.valueOf(r.get("code")));
        assertTrue(recCodes.contains("S002"));
        assertTrue(recCodes.contains("M002"));
        assertFalse(recCodes.contains("S001"), "Already installed skill S001 must not be recommended");
        assertFalse(recCodes.contains("M001"), "Already owned MCP M001 must not be recommended");
    }
}
