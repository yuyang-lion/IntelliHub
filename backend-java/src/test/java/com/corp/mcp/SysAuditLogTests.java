package com.corp.mcp;

import com.corp.mcp.entity.McpAuditLog;
import com.corp.mcp.entity.SysAuditLog;
import com.corp.mcp.mapper.McpAuditLogMapper;
import com.corp.mcp.mapper.SysAuditLogMapper;
import com.corp.mcp.service.SysAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class SysAuditLogTests {

    private List<SysAuditLog> store;
    private SysAuditLogService service;

    @BeforeEach
    void setUp() {
        store = new ArrayList<>();
        SysAuditLogMapper sysMapper = (SysAuditLogMapper) Proxy.newProxyInstance(
                SysAuditLogMapper.class.getClassLoader(),
                new Class<?>[]{SysAuditLogMapper.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "insert" -> {
                        SysAuditLog log = (SysAuditLog) args[0];
                        log.setId((long) (store.size() + 1));
                        store.add(log);
                        yield 1;
                    }
                    case "selectList" -> {
                        List<SysAuditLog> copy = new ArrayList<>(store);
                        Collections.reverse(copy);
                        yield copy;
                    }
                    default -> null;
                }
        );
        McpAuditLogMapper mcpMapper = (McpAuditLogMapper) Proxy.newProxyInstance(
                McpAuditLogMapper.class.getClassLoader(),
                new Class<?>[]{McpAuditLogMapper.class},
                (proxy, method, args) -> List.of()
        );
        service = new SysAuditLogService(sysMapper, mcpMapper, null, null);
    }

    @Test
    void masksSensitiveFieldsRecursivelyBeforePersistence() {
        Map<String, Object> payload = Map.of(
                "user", "zhangwei",
                "password", "SuperSecret123",
                "nested", Map.of("apiKey", "sk-live-99999", "token", "jwt-abc", "safe", "ok")
        );
        String json = service.toMaskedJson(payload);
        assertFalse(json.contains("SuperSecret123"));
        assertFalse(json.contains("sk-live-99999"));
        assertFalse(json.contains("jwt-abc"));
        assertTrue(json.contains("******"));
        assertTrue(json.contains("\"safe\" : \"ok\""));
    }

    @Test
    void recordsDiffAndFiltersByTabModuleRiskAndKeyword() {
        service.recordWithOperator("OPERATION", "IAM", "USER_CHANGE_ORG",
                "u_zhangwei", "张伟", "zhangwei_01",
                "USER", "u_lina", "李娜", "变更账户组织：00601 → 00602",
                Map.of("orgId", "00601"), Map.of("orgId", "00602"), "MEDIUM", "SUCCESS", "");

        service.recordWithOperator("SECURITY", "IAM", "IAM_SOD_BLOCK",
                "u_zhangwei", "张伟", "zhangwei_01",
                "USER", "u_lina", "李娜", "SoD-003 互斥拦截",
                null, null, "HIGH", "BLOCKED", "SOD_003");

        service.recordWithOperator("AUTH", "AUTH", "AUTH_LOGIN_FAIL",
                "u_lina", "李娜", "lina",
                "USER", "u_lina", "李娜", "密码校验失败",
                null, null, "MEDIUM", "FAILED", "密码错误");

        Map<String, Object> opRes = service.querySysLogs("OPERATION", "IAM", "MEDIUM", "00602");
        @SuppressWarnings("unchecked")
        List<SysAuditLog> opItems = (List<SysAuditLog>) opRes.get("items");
        assertEquals(1, opItems.size());
        assertTrue(opItems.get(0).getBeforeSnapshot().contains("00601"));
        assertTrue(opItems.get(0).getAfterSnapshot().contains("00602"));

        Map<String, Object> secRes = service.querySysLogs("SECURITY", "", "", "");
        @SuppressWarnings("unchecked")
        List<SysAuditLog> secItems = (List<SysAuditLog>) secRes.get("items");
        assertEquals(2, secItems.size());
        @SuppressWarnings("unchecked")
        Map<String, Object> stats = (Map<String, Object>) secRes.get("stats");
        assertEquals(1L, stats.get("loginFailed"));
        assertEquals(1L, stats.get("securityBlocked"));
    }

    @Test
    void computesRealDbKpiWithoutFakeOffsets() {
        service.recordWithOperator("OPERATION", "IAM", "USER_CREATE",
                "u_zhangwei", "张伟", "zhangwei_01", "USER", "u_1", "刘洋", "新建账户",
                null, null, "MEDIUM", "SUCCESS", "");
        service.recordWithOperator("SECURITY", "IAM", "AUTH_FORBIDDEN",
                "u_wangqiang", "王强", "wangqiang_03", "ENDPOINT", "/api/v1/iam/users", "/api/v1/iam/users", "403",
                null, null, "HIGH", "DENIED", "403");

        McpAuditLog m1 = new McpAuditLog(); m1.setLatencyMs(20);
        McpAuditLog m2 = new McpAuditLog(); m2.setLatencyMs(45);
        McpAuditLog m3 = new McpAuditLog(); m3.setLatencyMs(120);

        Map<String, Object> kpi = service.computeRealKpi(List.of(m1, m2, m3));
        assertEquals(3, kpi.get("totalCalls"));
        assertEquals(120.0, kpi.get("p99LatencyMs"));
        assertEquals(1L, kpi.get("opAuditCount"));
        assertEquals(1L, kpi.get("securityAlertCount"));
    }
}
