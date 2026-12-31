package com.corp.mcp;

import com.corp.mcp.controller.TargetClientController;
import com.corp.mcp.entity.SysTargetClient;
import com.corp.mcp.mapper.SysTargetClientMapper;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.SysAuditLogService;
import com.corp.mcp.service.UserSessionContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.lang.reflect.Proxy;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for TargetClientController:
 * - Public enabled-client filtering & sort order (SKILL vs MCP)
 * - Console RBAC (C10 read/write, read-only auditor & consumer 403)
 * - Custom client creation validation (code regex, duplicate 409, globalPath required)
 * - Last active Skill client guard (block disabling / unchecking supportsSkill / deleting sole Skill client)
 * - Built-in client delete protection (403) + custom client deletion (200)
 */
class TargetClientControllerTests {

    private Map<String, SysTargetClient> db;
    private UserSessionContext sessionContext;
    private IamMemoryStore iam;
    private TargetClientController controller;
    private List<String> recordedAudits;

    private static SysTargetClient mkClient(String code, String name, String type,
                                            boolean skill, boolean mcp, String globalPath,
                                            String projectPath, boolean builtin, boolean enabled, int sort) {
        SysTargetClient c = new SysTargetClient();
        c.setClientCode(code);
        c.setName(name);
        c.setClientType(type);
        c.setSupportsSkill(skill);
        c.setSupportsMcp(mcp);
        c.setGlobalPath(globalPath);
        c.setProjectPath(projectPath);
        c.setBuiltin(builtin);
        c.setEnabled(enabled);
        c.setSortOrder(sort);
        return c;
    }

    @BeforeEach
    void setUp() {
        db = new LinkedHashMap<>();
        db.put("cursor", mkClient("cursor", "Cursor", "IDE", true, true, "~/.agents/skills", ".cursor/skills", true, true, 10));
        db.put("workbuddy", mkClient("workbuddy", "WorkBuddy", "DESKTOP", true, true, "~/.workbuddy/skills", ".workbuddy/skills", true, true, 20));
        db.put("disabled-ide", mkClient("disabled-ide", "Disabled IDE", "IDE", true, true, "~/.disabled", "", false, false, 5));
        db.put("mcp-only", mkClient("mcp-only", "MCP Only Hub", "PLATFORM", false, true, "", "", false, true, 15));

        SysTargetClientMapper mapper = (SysTargetClientMapper) Proxy.newProxyInstance(
                SysTargetClientMapper.class.getClassLoader(),
                new Class<?>[]{SysTargetClientMapper.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "selectList" -> new ArrayList<>(db.values());
                    case "selectById" -> db.get(String.valueOf(args[0]));
                    case "insert" -> {
                        SysTargetClient c = (SysTargetClient) args[0];
                        db.put(c.getClientCode(), c);
                        yield 1;
                    }
                    case "updateById" -> {
                        SysTargetClient c = (SysTargetClient) args[0];
                        db.put(c.getClientCode(), c);
                        yield 1;
                    }
                    case "deleteById" -> {
                        db.remove(String.valueOf(args[0]));
                        yield 1;
                    }
                    default -> null;
                }
        );

        sessionContext = new UserSessionContext(null, "unit-test-secret", 3600);
        iam = new IamMemoryStore(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null) {
            @Override
            public List<String> resolveUserPermissions(List<String> roleCodes) {
                if (roleCodes.contains("PLATFORM_ADMIN") || roleCodes.contains("ORG_ADMIN")) {
                    return List.of("C10", "C08");
                }
                if (roleCodes.contains("SECURITY_AUDITOR")) {
                    return List.of("C10", "C06");
                }
                return List.of("P01", "S01");
            }
        };

        recordedAudits = new ArrayList<>();
        SysAuditLogService auditStub = new SysAuditLogService(null, null, sessionContext, iam) {
            @Override
            public String recordWithOperatorAndReturnTraceId(String category, String module, String action,
                                                             String opId, String opName, String op4a,
                                                             String targetType, String targetId, String targetName,
                                                             String summary, Object beforeObj, Object afterObj,
                                                             String riskLevel, String result, String errorMsg) {
                recordedAudits.add(action + ":" + targetId);
                return "tr-test";
            }
        };

        controller = new TargetClientController(mapper, iam, sessionContext);
        controller.setAuditLog(auditStub);
    }

    @AfterEach
    void tearDown() {
        sessionContext.clear();
    }

    private void loginAs(String userId, String name, List<String> roles) {
        sessionContext.setRequestContext("tok", Map.of("userId", userId, "name", name, "roles", roles));
    }

    @SuppressWarnings("unchecked")
    @Test
    void publicEndpointFiltersEnabledByCapabilityAndSortsByWeight() {
        loginAs("u_wangqiang", "王强", List.of("CONSUMER"));

        Map<String, Object> skillRes = controller.listPublicEnabled("SKILL");
        List<Map<String, Object>> skillItems = (List<Map<String, Object>>) skillRes.get("items");
        assertEquals(List.of("cursor", "workbuddy"), skillItems.stream().map(m -> m.get("clientCode")).toList());
        assertEquals(Boolean.FALSE, skillRes.get("canManage"));

        Map<String, Object> mcpRes = controller.listPublicEnabled("MCP");
        List<Map<String, Object>> mcpItems = (List<Map<String, Object>>) mcpRes.get("items");
        assertEquals(List.of("cursor", "mcp-only", "workbuddy"), mcpItems.stream().map(m -> m.get("clientCode")).toList());
    }

    @Test
    void consoleRbacBlocksConsumerAndReadOnlyAuditorWrites() {
        loginAs("u_wangqiang", "王强", List.of("CONSUMER"));
        assertEquals(403, controller.listConsole().getStatusCode().value());
        assertEquals(403, controller.create(Map.of("clientCode", "trae", "name", "Trae", "globalPath", "~/.trae/skills")).getStatusCode().value());

        loginAs("u_auditor", "林审计", List.of("SECURITY_AUDITOR"));
        assertEquals(200, controller.listConsole().getStatusCode().value());
        assertEquals(403, controller.create(Map.of("clientCode", "trae", "name", "Trae", "globalPath", "~/.trae/skills")).getStatusCode().value());
        assertEquals(403, controller.toggle("cursor").getStatusCode().value());
        assertEquals(403, controller.delete("disabled-ide").getStatusCode().value());
    }

    @SuppressWarnings("unchecked")
    @Test
    void adminCrudValidationAndAuditLogging() {
        loginAs("u_admin", "系统管理员", List.of("PLATFORM_ADMIN"));

        // Invalid code
        assertEquals(400, controller.create(Map.of("clientCode", "Bad Code!", "name", "Bad", "globalPath", "~/.bad")).getStatusCode().value());
        // Duplicate code
        assertEquals(409, controller.create(Map.of("clientCode", "cursor", "name", "Dup", "globalPath", "~/.dup")).getStatusCode().value());
        // Missing globalPath when supportsSkill=true
        assertEquals(400, controller.create(Map.of("clientCode", "corp-coder", "name", "企业自研编码助手", "supportsSkill", true, "globalPath", "")).getStatusCode().value());

        // Valid create
        ResponseEntity<?> created = controller.create(Map.of(
                "clientCode", "corp-coder",
                "name", "企业自研编码助手",
                "clientType", "IDE",
                "supportsSkill", true,
                "supportsMcp", true,
                "globalPath", "~/.corp-coder/skills",
                "projectPath", ".corp/skills",
                "sortOrder", 15
        ));
        assertEquals(201, created.getStatusCode().value());
        Map<String, Object> body = (Map<String, Object>) created.getBody();
        Map<String, Object> saved = (Map<String, Object>) body.get("client");
        assertEquals("corp-coder", saved.get("clientCode"));
        assertEquals(Boolean.FALSE, saved.get("builtin"));
        assertTrue(recordedAudits.contains("CLIENT_CREATE:corp-coder"));

        // Update custom client
        ResponseEntity<?> updated = controller.update("corp-coder", Map.of(
                "name", "企业自研助手 v2",
                "cliTemplate", "corp-cli add {slug} --dir {dir}"
        ));
        assertEquals(200, updated.getStatusCode().value());
        assertEquals("企业自研助手 v2", db.get("corp-coder").getName());
        assertTrue(recordedAudits.contains("CLIENT_UPDATE:corp-coder"));

        // Built-in client cannot be deleted (403)
        assertEquals(403, controller.delete("workbuddy").getStatusCode().value());

        // Custom client can be deleted (200)
        assertEquals(200, controller.delete("corp-coder").getStatusCode().value());
        assertNull(db.get("corp-coder"));
        assertTrue(recordedAudits.contains("CLIENT_DELETE:corp-coder"));
    }

    @Test
    void blocksDisablingOrRemovingLastActiveSkillClient() {
        loginAs("u_admin", "系统管理员", List.of("PLATFORM_ADMIN"));

        // Disable workbuddy (cursor still active -> OK)
        assertEquals(200, controller.toggle("workbuddy").getStatusCode().value());
        assertEquals(Boolean.FALSE, db.get("workbuddy").getEnabled());

        // Now cursor is the sole active Skill client -> toggle MUST fail 400
        assertEquals(400, controller.toggle("cursor").getStatusCode().value());
        assertEquals(Boolean.TRUE, db.get("cursor").getEnabled());

        // Turning off supportsSkill on cursor via PUT MUST also fail 400
        assertEquals(400, controller.update("cursor", Map.of("supportsSkill", false)).getStatusCode().value());
        assertEquals(Boolean.TRUE, db.get("cursor").getSupportsSkill());
    }
}
