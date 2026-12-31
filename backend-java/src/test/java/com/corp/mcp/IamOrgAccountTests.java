package com.corp.mcp;

import com.corp.mcp.controller.AuthIamController;
import com.corp.mcp.entity.IamOrgUnit;
import com.corp.mcp.entity.IamPermissionMenu;
import com.corp.mcp.entity.IamRole;
import com.corp.mcp.entity.IamSodRule;
import com.corp.mcp.entity.IamUser;
import com.corp.mcp.mapper.*;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.UserSessionContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.lang.reflect.Proxy;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class IamOrgAccountTests {

    private IamMemoryStore iam;
    private AuthIamController controller;
    private List<IamOrgUnit> orgStore;
    private List<IamUser> userStore;
    private List<IamRole> roleStore;
    private List<IamPermissionMenu> menuStore;
    private List<IamSodRule> sodStore;

    @BeforeEach
    void setUp() {
        orgStore = new ArrayList<>(List.of(
                org("000", "", "000", "集团总部", "/000/"),
                org("006", "000", "006", "集团数智化部", "/000/006/"),
                org("00601", "006", "00601", "信息技术中心", "/000/006/00601/"),
                org("00602", "006", "00602", "数据中台研发部", "/000/006/00602/"),
                org("571", "000", "571", "浙江分公司", "/000/571/")
        ));
        userStore = new ArrayList<>(List.of(
                user("u_zhangwei", "E0013001", "张伟", "00601", "00601 · 信息技术中心", "zhangwei", "ACTIVE"),
                user("u_lina", "E0013042", "李娜", "00601", "00601 · 信息技术中心", "lina", "EXPIRING"),
                user("u_chengong", "E5710088", "陈工", "571", "571 · 浙江分公司", "chengong", "ACTIVE"),
                user("u_wangqiang", "E0013099", "王强", "00602", "00602 · 数据中台研发部", "wangqiang", "ACTIVE"),
                user("u_auditor", "E0010009", "林审计", "000", "000 · 集团总部", "linaudit", "ACTIVE"),
                user("u_closed", "E0019999", "已离职", "00601", "00601 · 信息技术中心", "closed01", "CLOSED")
        ));

        IamOrgUnitMapper orgUnitMapper = (IamOrgUnitMapper) Proxy.newProxyInstance(
                IamOrgUnitMapper.class.getClassLoader(),
                new Class<?>[]{IamOrgUnitMapper.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "selectList" -> new ArrayList<>(orgStore);
                    case "selectById" -> {
                        String id = String.valueOf(args[0]);
                        yield orgStore.stream().filter(o -> id.equals(o.getOrgId())).findFirst().orElse(null);
                    }
                    case "insert" -> {
                        orgStore.add((IamOrgUnit) args[0]);
                        yield 1;
                    }
                    case "updateById" -> {
                        IamOrgUnit u = (IamOrgUnit) args[0];
                        orgStore.removeIf(o -> u.getOrgId().equals(o.getOrgId()));
                        orgStore.add(u);
                        yield 1;
                    }
                    default -> null;
                }
        );

        IamUserMapper userMapper = (IamUserMapper) Proxy.newProxyInstance(
                IamUserMapper.class.getClassLoader(),
                new Class<?>[]{IamUserMapper.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "selectList" -> new ArrayList<>(userStore);
                    case "selectCount" -> (long) userStore.size();
                    case "selectById" -> {
                        String id = String.valueOf(args[0]);
                        yield userStore.stream().filter(u -> id.equals(u.getUserId())).findFirst().orElse(null);
                    }
                    case "insert" -> {
                        userStore.add((IamUser) args[0]);
                        yield 1;
                    }
                    case "updateById" -> {
                        IamUser updated = (IamUser) args[0];
                        userStore.removeIf(u -> updated.getUserId().equals(u.getUserId()));
                        userStore.add(updated);
                        yield 1;
                    }
                    case "deleteById" -> {
                        String id = String.valueOf(args[0]);
                        yield userStore.removeIf(u -> id.equals(u.getUserId())) ? 1 : 0;
                    }
                    default -> null;
                }
        );

        roleStore = new ArrayList<>(List.of(
                role("PLATFORM_ADMIN", "平台超级管理员", true, "[\"P01\",\"S01\",\"P06\",\"C02\",\"C08\",\"C09\",\"C05\"]"),
                role("PROVIDER", "能力提供者", true, "[\"P01\",\"P02\",\"C04\",\"C02\"]"),
                role("TECH_REVIEWER", "技术审核员", true, "[\"P01\",\"C02\",\"C06\"]"),
                role("SECURITY_AUDITOR", "安全审计员", true, "[\"C06\"]")
        ));
        sodStore = new ArrayList<>(List.of(
                sod("SOD-003", "安全审计员独立只读互斥", "ROLE_CONFLICT", "[\"SECURITY_AUDITOR\"]", "[\"PLATFORM_ADMIN\",\"PROVIDER\"]", "BLOCK", true, true)
        ));
        menuStore = new ArrayList<>(List.of(
                menu("P01", "MCP 广场", "PORTAL", "门户广场", "PORTAL", "/portal/mcp", 10, true),
                menu("S01", "Skill 广场", "PORTAL", "门户广场", "PORTAL", "/portal/skills", 20, true),
                menu("P06", "流程中心", "PORTAL", "门户广场", "PORTAL", "/portal/process-center", 50, true),
                menu("C02", "MCP 服务管理", "ASSETS", "AI 能力与资产中心", "CONSOLE", "/console/c02", 210, true),
                menu("C08", "Skill 连接器管理", "ASSETS", "AI 能力与资产中心", "CONSOLE", "/console/c08", 230, true),
                menu("C09", "模型管理", "ASSETS", "AI 能力与资产中心", "CONSOLE", "/console/c09", 240, true),
                menu("C05", "网络与外联安全", "SECOPS", "安全、网络与可观测", "CONSOLE", "/console/c05", 410, true),
                menu("C06", "监控与全链路审计", "SECOPS", "安全、网络与可观测", "CONSOLE", "/console/c06", 420, true),
                menu("X99", "已停用旧菜单", "SECOPS", "安全、网络与可观测", "CONSOLE", "/console/x99", 999, false)
        ));

        IamRoleMapper roleMapper = (IamRoleMapper) Proxy.newProxyInstance(
                IamRoleMapper.class.getClassLoader(),
                new Class<?>[]{IamRoleMapper.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "selectList" -> new ArrayList<>(roleStore);
                    case "selectCount" -> (long) roleStore.size();
                    case "selectById" -> {
                        String id = String.valueOf(args[0]);
                        yield roleStore.stream().filter(r -> id.equals(r.getRoleCode())).findFirst().orElse(null);
                    }
                    case "insert" -> {
                        roleStore.add((IamRole) args[0]);
                        yield 1;
                    }
                    case "updateById" -> {
                        IamRole updated = (IamRole) args[0];
                        roleStore.removeIf(r -> updated.getRoleCode().equals(r.getRoleCode()));
                        roleStore.add(updated);
                        yield 1;
                    }
                    case "deleteById" -> {
                        String id = String.valueOf(args[0]);
                        yield roleStore.removeIf(r -> id.equals(r.getRoleCode())) ? 1 : 0;
                    }
                    default -> null;
                }
        );

        IamSodRuleMapper sodRuleMapper = (IamSodRuleMapper) Proxy.newProxyInstance(
                IamSodRuleMapper.class.getClassLoader(),
                new Class<?>[]{IamSodRuleMapper.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "selectList" -> new ArrayList<>(sodStore);
                    case "selectById" -> {
                        String id = String.valueOf(args[0]);
                        yield sodStore.stream().filter(s -> id.equals(s.getId())).findFirst().orElse(null);
                    }
                    case "insert" -> {
                        sodStore.add((IamSodRule) args[0]);
                        yield 1;
                    }
                    case "updateById" -> {
                        IamSodRule updated = (IamSodRule) args[0];
                        sodStore.removeIf(s -> updated.getId().equals(s.getId()));
                        sodStore.add(updated);
                        yield 1;
                    }
                    case "deleteById" -> {
                        String id = String.valueOf(args[0]);
                        yield sodStore.removeIf(s -> id.equals(s.getId())) ? 1 : 0;
                    }
                    default -> null;
                }
        );

        IamPermissionMenuMapper permissionMenuMapper = (IamPermissionMenuMapper) Proxy.newProxyInstance(
                IamPermissionMenuMapper.class.getClassLoader(),
                new Class<?>[]{IamPermissionMenuMapper.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "selectList" -> menuStore.stream()
                            .filter(m -> Boolean.TRUE.equals(m.getEnabled()))
                            .sorted(Comparator.comparingInt(m -> m.getSortOrder() == null ? 0 : m.getSortOrder()))
                            .toList();
                    case "selectById" -> {
                        String id = String.valueOf(args[0]);
                        yield menuStore.stream().filter(m -> id.equals(m.getPermCode())).findFirst().orElse(null);
                    }
                    default -> null;
                }
        );

        iam = new IamMemoryStore(
                orgUnitMapper, null, null, userMapper,
                roleMapper, sodRuleMapper, null, null, null,
                null, null, null, null, null, null
        );
        iam.setPermissionMenuMapper(permissionMenuMapper);

        UserSessionContext adminSession = new UserSessionContext(null, "test-jwt-secret-32-chars-minimum-key", 60L) {
            @Override
            public boolean hasAnyRole(IamMemoryStore store, String... allowedRoles) {
                return true;
            }
        };

        controller = new AuthIamController(iam, null, null, null, adminSession, null, null, true);
    }

    @Test
    void orgUnitsComputeRealMemberCountsExcludingClosedUsers() {
        List<Map<String, Object>> units = iam.listOrgUnits();
        Map<String, Map<String, Object>> byId = new HashMap<>();
        units.forEach(u -> byId.put(String.valueOf(u.get("orgId")), u));

        assertEquals(5, byId.get("000").get("memberCount"));
        assertEquals(1, byId.get("000").get("directMemberCount"));
        assertEquals(3, byId.get("006").get("memberCount"));
        assertEquals(0, byId.get("006").get("directMemberCount"));
        assertEquals(2, byId.get("00601").get("memberCount"));
        assertEquals(2, byId.get("00601").get("directMemberCount"));
        assertEquals(1, byId.get("00602").get("memberCount"));
        assertEquals(1, byId.get("571").get("memberCount"));
    }

    @Test
    void createUserUnderOrgUpdatesRealCountsAndEnforcesSod003() {
        ResponseEntity<?> sodResp = controller.addUser(Map.of(
                "name", "冲突用户",
                "master4aId", "conflict01",
                "orgId", "00601",
                "roles", List.of("SECURITY_AUDITOR", "PLATFORM_ADMIN")
        ));
        assertEquals(HttpStatus.FORBIDDEN, sodResp.getStatusCode());

        ResponseEntity<?> okResp = controller.addUser(Map.of(
                "name", "刘洋",
                "empNo", "E0013108",
                "master4aId", "liuyang",
                "orgId", "00601",
                "roles", List.of("CONSUMER")
        ));
        assertEquals(HttpStatus.CREATED, okResp.getStatusCode());

        Map<String, Object> org00601 = iam.listOrgUnits().stream()
                .filter(o -> "00601".equals(o.get("orgId"))).findFirst().orElseThrow();
        Map<String, Object> org000 = iam.listOrgUnits().stream()
                .filter(o -> "000".equals(o.get("orgId"))).findFirst().orElseThrow();
        assertEquals(3, org00601.get("memberCount"));
        assertEquals(6, org000.get("memberCount"));
    }

    @Test
    void reassignAndUnlinkUserOrgUpdatesCountsAndRejectsInvalidOrg() {
        ResponseEntity<?> badResp = controller.userAction("u_lina", "org", Map.of("orgId", "99999"));
        assertEquals(HttpStatus.NOT_FOUND, badResp.getStatusCode());

        ResponseEntity<?> moveResp = controller.userAction("u_lina", "org", Map.of("orgId", "00602"));
        assertEquals(HttpStatus.OK, moveResp.getStatusCode());

        Map<String, Map<String, Object>> byId = new HashMap<>();
        iam.listOrgUnits().forEach(o -> byId.put(String.valueOf(o.get("orgId")), o));
        assertEquals(1, byId.get("00601").get("memberCount"));
        assertEquals(2, byId.get("00602").get("memberCount"));
        assertEquals(3, byId.get("006").get("memberCount"));

        ResponseEntity<?> unlinkResp = controller.userAction("u_lina", "org", Map.of("orgId", ""));
        assertEquals(HttpStatus.OK, unlinkResp.getStatusCode());
        assertEquals("", iam.findUserEntity("u_lina").getOrgId());
        assertEquals("未关联组织", iam.findUserEntity("u_lina").getOrgName());
    }

    @Test
    @SuppressWarnings("unchecked")
    void dynamicPermissionMenusGroupFromDbAndValidateRoleUpdates() {
        Map<String, Object> rolesResp = controller.roles();
        List<Map<String, Object>> groups = (List<Map<String, Object>>) rolesResp.get("permissionGroups");
        assertEquals(3, groups.size());
        assertEquals(8, rolesResp.get("totalPermissions"));
        assertEquals("PORTAL", groups.get(0).get("groupCode"));

        // Legacy deprecated codes (P02 -> P01, C04 -> P06) are normalized cleanly
        List<Map<String, Object>> roles = (List<Map<String, Object>>) rolesResp.get("roles");
        Map<String, Object> provider = roles.stream().filter(r -> "PROVIDER".equals(r.get("roleCode"))).findFirst().orElseThrow();
        List<String> providerPerms = (List<String>) provider.get("permissions");
        assertTrue(providerPerms.contains("P01"));
        assertTrue(providerPerms.contains("P06"));
        assertTrue(providerPerms.contains("C02"));
        assertFalse(providerPerms.contains("C04"));
        assertFalse(providerPerms.contains("P02"));

        // Reject unregistered / disabled permission codes
        ResponseEntity<?> invalidResp = controller.updateRole("PROVIDER", Map.of("permissions", List.of("P01", "X99", "NO_SUCH_MENU")));
        assertEquals(HttpStatus.BAD_REQUEST, invalidResp.getStatusCode());

        // Accept valid DB menu codes including newly added S01, C08, C09
        ResponseEntity<?> okResp = controller.updateRole("PROVIDER", Map.of("permissions", List.of("P01", "S01", "C08", "C09")));
        assertEquals(HttpStatus.OK, okResp.getStatusCode());
        List<String> resolved = iam.resolveUserPermissions(List.of("PROVIDER"));
        assertEquals(List.of("P01", "S01", "C08", "C09"), resolved);

        // Console-only menu query filters out PORTAL items
        Map<String, Object> consoleOnly = controller.permissionMenus("CONSOLE");
        assertEquals(5, consoleOnly.get("totalCount"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void roleCrudMembersAndDynamicSodConflictEnforcement() {
        // 1. Create custom role & edit name/desc/scope/permissions
        ResponseEntity<?> createResp = controller.addRole(Map.of(
                "roleName", "省分运营专员",
                "desc", "负责本省能力运营",
                "dataScope", "SERVICE_ORG",
                "permissions", List.of("P01", "S01")
        ));
        assertEquals(HttpStatus.CREATED, createResp.getStatusCode());
        Map<String, Object> createdRole = (Map<String, Object>) ((Map<String, Object>) createResp.getBody()).get("role");
        String code = String.valueOf(createdRole.get("roleCode"));

        ResponseEntity<?> updResp = controller.updateRole(code, Map.of(
                "roleName", "省分高级运营专员",
                "dataScope", "ALL",
                "permissions", List.of("P01", "S01", "C02")
        ));
        assertEquals(HttpStatus.OK, updResp.getStatusCode());
        assertEquals("省分高级运营专员", iam.findRoleEntity(code).getRoleName());
        assertEquals("ALL", iam.findRoleEntity(code).getDataScope());

        // 2. Add member to custom role, then delete custom role (auto-unlinks member)
        assertEquals(HttpStatus.OK, controller.addRoleMember(code, Map.of("userId", "u_wangqiang")).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, controller.deleteRole("PLATFORM_ADMIN").getStatusCode());
        ResponseEntity<?> delResp = controller.deleteRole(code);
        assertEquals(HttpStatus.OK, delResp.getStatusCode());
        assertEquals(1, ((Map<String, Object>) delResp.getBody()).get("removedFromUsers"));

        // 3. Create custom dynamic SoD rule (PROVIDER x TECH_REVIEWER -> BLOCK)
        ResponseEntity<?> overlapResp = controller.createSodRule(Map.of(
                "name", "非法重叠",
                "leftRoles", List.of("PROVIDER"),
                "rightRoles", List.of("PROVIDER", "TECH_REVIEWER"),
                "action", "BLOCK"
        ));
        assertEquals(HttpStatus.BAD_REQUEST, overlapResp.getStatusCode());

        ResponseEntity<?> sodCreate = controller.createSodRule(Map.of(
                "name", "提供者与审核员互斥",
                "desc", "同一账号不可兼任能力提供者与技术审核员",
                "leftRoles", List.of("PROVIDER"),
                "rightRoles", List.of("TECH_REVIEWER"),
                "action", "BLOCK"
        ));
        assertEquals(HttpStatus.CREATED, sodCreate.getStatusCode());
        String sodId = String.valueOf(((Map<String, Object>) ((Map<String, Object>) sodCreate.getBody()).get("rule")).get("id"));

        // Assign PROVIDER to u_lina, then adding TECH_REVIEWER must be blocked dynamically!
        assertEquals(HttpStatus.OK, controller.addRoleMember("PROVIDER", Map.of("userId", "u_lina")).getStatusCode());
        ResponseEntity<?> blocked = controller.addRoleMember("TECH_REVIEWER", Map.of("userId", "u_lina"));
        assertEquals(HttpStatus.FORBIDDEN, blocked.getStatusCode());
        assertEquals("SOD_CONFLICT", ((Map<String, Object>) blocked.getBody()).get("error"));

        // Protect built-in SoD rule from deletion, allow deleting custom rule
        assertEquals(HttpStatus.FORBIDDEN, controller.deleteSodRule("SOD-003").getStatusCode());
        assertEquals(HttpStatus.OK, controller.deleteSodRule(sodId).getStatusCode());

        // 4. Batch add members via org-tree picker (u_wangqiang succeeds, u_auditor blocked by SOD-003)
        IamUser auditor = iam.findUserEntity("u_auditor");
        auditor.setRolesJson("[\"SECURITY_AUDITOR\"]");
        iam.updateUser(auditor);
        ResponseEntity<?> batchResp = controller.addRoleMember("PROVIDER", Map.of(
                "userIds", List.of("u_wangqiang", "u_auditor")
        ));
        assertEquals(HttpStatus.OK, batchResp.getStatusCode());
        Map<String, Object> batchBody = (Map<String, Object>) batchResp.getBody();
        assertEquals(1, batchBody.get("addedCount"));
        assertEquals(1, ((List<?>) batchBody.get("blocked")).size());
    }

    @Test
    @SuppressWarnings("unchecked")
    void customRoleDynamicPermissionAndDataScopeEnforcement() {
        menuStore.add(menu("I01", "组织架构", "IAM", "组织与身份治理", "CONSOLE", "/console/i01", 110, true));
        menuStore.add(menu("I02", "账户管理", "IAM", "组织与身份治理", "CONSOLE", "/console/i02", 120, true));
        menuStore.add(menu("I03", "角色与权限", "IAM", "组织与身份治理", "CONSOLE", "/console/i03", 130, true));
        menuStore.add(menu("I04", "认证体系", "IAM", "组织与身份治理", "CONSOLE", "/console/i04", 140, true));

        // 1. Create a SERVICE_ORG custom role with ONLY C05 + I02 permissions
        ResponseEntity<?> createdResp = controller.addRole(Map.of(
                "roleName", "网安与账户专员",
                "dataScope", "SERVICE_ORG",
                "permissions", List.of("P01", "C05", "I02")
        ));
        assertEquals(HttpStatus.CREATED, createdResp.getStatusCode());
        String customCode = String.valueOf(((Map<String, Object>) ((Map<String, Object>) createdResp.getBody()).get("role")).get("roleCode"));

        // Use a real UserSessionContext (no overrides) to test true dynamic RBAC & DataScope
        UserSessionContext realCtx = new UserSessionContext(null, "test-jwt-secret-32-chars-minimum-key", 60L);
        AuthIamController realCtrl = new AuthIamController(iam, null, null, null, realCtx, null, null, true);

        try {
            // 2. Act as u_wangqiang (org 00602) holding ONLY CONSUMER + customCode
            realCtx.setRequestContext("tok", Map.of(
                    "userId", "u_wangqiang",
                    "name", "王强",
                    "orgCode", "00602",
                    "roles", List.of("CONSUMER", customCode)
            ));
            assertTrue(realCtx.hasPermission(iam, "C05"));
            assertTrue(realCtx.hasWritePermission(iam, "C05"));
            assertTrue(realCtx.hasWritePermission(iam, "I02"));
            assertFalse(realCtx.hasPermission(iam, "I03"));
            assertFalse(realCtx.hasWritePermission(iam, "I01"));
            assertFalse(realCtx.isFullDataScope(iam));

            // Real controller endpoint enforcement: I03 role creation must be 403, I04 auth-config must be 403
            assertEquals(HttpStatus.FORBIDDEN, realCtrl.addRole(Map.of("roleName", "越权角色")).getStatusCode());
            assertEquals(HttpStatus.FORBIDDEN, realCtrl.authConfig().getStatusCode());

            // SERVICE_ORG DataScope: u_wangqiang (00602) only sees 00602 users, NOT 571 Zhejiang or 00601 users
            List<Map<String, Object>> scopedUsers = (List<Map<String, Object>>) realCtrl.users().get("items");
            assertTrue(scopedUsers.stream().anyMatch(u -> "u_wangqiang".equals(u.get("userId"))));
            assertFalse(scopedUsers.stream().anyMatch(u -> "u_chengong".equals(u.get("userId"))));

            // 3. Read-only SECURITY_AUDITOR can read C06/I03 if granted, but NEVER mutate (hasWritePermission = false)
            IamRole auditorRole = iam.findRoleEntity("SECURITY_AUDITOR");
            auditorRole.setPermissionsJson("[\"I03\",\"C06\"]");
            iam.updateRole(auditorRole);
            realCtx.setRequestContext("tok2", Map.of(
                    "userId", "u_auditor",
                    "name", "林审计",
                    "orgCode", "000",
                    "roles", List.of("SECURITY_AUDITOR")
            ));
            assertTrue(realCtx.hasPermission(iam, "I03"));
            assertFalse(realCtx.hasWritePermission(iam, "I03"));
            assertEquals(HttpStatus.FORBIDDEN, realCtrl.addRole(Map.of("roleName", "审计员越权")).getStatusCode());
        } finally {
            realCtx.clear();
        }
    }

    @Test
    void builtInAdminCannotBeDeletedDisabledDemotedOrTamperedByOtherAdmins() {
        // Add built-in default system administrator `admin`
        IamUser builtInAdmin = user("u_admin", "ADMIN001", "系统管理员", "000", "000 · 集团总部", "admin", "ACTIVE");
        builtInAdmin.setRolesJson("[\"PLATFORM_ADMIN\"]");
        builtInAdmin.setBuiltin(true);
        userStore.add(builtInAdmin);

        // Another PLATFORM_ADMIN (u_zhangwei) attempts destructive/tampering actions on u_admin
        UserSessionContext otherAdminCtx = new UserSessionContext(null, "test-jwt-secret-32-chars-minimum-key", 60L);
        AuthIamController ctrl = new AuthIamController(iam, null, null, null, otherAdminCtx, null, null, true);

        try {
            otherAdminCtx.setRequestContext("tok_zw", Map.of(
                    "userId", "u_zhangwei",
                    "name", "张伟",
                    "orgCode", "00601",
                    "roles", List.of("PLATFORM_ADMIN")
            ));

            // 1. Built-in admin cannot be deleted by another admin -> 403
            assertEquals(HttpStatus.FORBIDDEN, ctrl.deleteUser("u_admin").getStatusCode());
            assertNotNull(iam.findUserEntity("u_admin"), "u_admin must remain in store");

            // 2. Built-in admin cannot be resigned, locked, or offboarded -> 403
            assertEquals(HttpStatus.FORBIDDEN, ctrl.userAction("u_admin", "status", Map.of("status", "RESIGNED")).getStatusCode());
            assertEquals(HttpStatus.FORBIDDEN, ctrl.userAction("u_admin", "status", Map.of("status", "LOCKED")).getStatusCode());
            assertEquals(HttpStatus.FORBIDDEN, ctrl.userAction("u_admin", "offboard", Map.of()).getStatusCode());

            // 3. Built-in admin cannot be stripped of PLATFORM_ADMIN, kicked, reset-password, edited, or moved org by another admin -> 403
            assertEquals(HttpStatus.FORBIDDEN, ctrl.userAction("u_admin", "roles", Map.of("roles", List.of("CONSUMER"))).getStatusCode());
            assertEquals(HttpStatus.FORBIDDEN, ctrl.removeRoleMember("PLATFORM_ADMIN", "u_admin").getStatusCode());
            assertEquals(HttpStatus.FORBIDDEN, ctrl.userAction("u_admin", "kick", Map.of()).getStatusCode());
            assertEquals(HttpStatus.FORBIDDEN, ctrl.userAction("u_admin", "reset-password", Map.of("password", "Hack1234")).getStatusCode());
            assertEquals(HttpStatus.FORBIDDEN, ctrl.userAction("u_admin", "org", Map.of("orgId", "00602")).getStatusCode());
            assertEquals(HttpStatus.FORBIDDEN, ctrl.updateUser("u_admin", Map.of("name", "被篡改")).getStatusCode());

            // 4. Duplicate account shadowing `admin` is blocked -> 409
            assertEquals(HttpStatus.CONFLICT, ctrl.addUser(Map.of(
                    "name", "伪装管理员",
                    "master4aId", "admin",
                    "orgId", "00601",
                    "roles", List.of("CONSUMER")
            )).getStatusCode());

            // 5. Ordinary non-builtin user CAN be deleted (200), while self-deletion is blocked (400)
            assertEquals(HttpStatus.BAD_REQUEST, ctrl.deleteUser("u_zhangwei").getStatusCode());
            assertEquals(HttpStatus.OK, ctrl.deleteUser("u_closed").getStatusCode());
            assertNull(iam.findUserEntity("u_closed"));

            // 6. Even admin itself cannot delete itself, strip its own PLATFORM_ADMIN, or rename master4aId away from admin
            otherAdminCtx.setRequestContext("tok_admin", Map.of(
                    "userId", "u_admin",
                    "name", "系统管理员",
                    "orgCode", "000",
                    "roles", List.of("PLATFORM_ADMIN")
            ));
            assertEquals(HttpStatus.FORBIDDEN, ctrl.deleteUser("u_admin").getStatusCode());
            assertEquals(HttpStatus.FORBIDDEN, ctrl.updateUser("u_admin", Map.of("master4aId", "other")).getStatusCode());
            assertEquals(HttpStatus.FORBIDDEN, ctrl.updateUser("u_admin", Map.of("roles", List.of("CONSUMER"))).getStatusCode());
            assertEquals(HttpStatus.FORBIDDEN, ctrl.updateUser("u_admin", Map.of("status", "LOCKED")).getStatusCode());
            assertEquals(HttpStatus.OK, ctrl.updateUser("u_admin", Map.of("email", "root-admin@corp.internal")).getStatusCode());
            assertEquals("root-admin@corp.internal", iam.findUserEntity("u_admin").getEmail());
        } finally {
            otherAdminCtx.clear();
        }
    }

    private static IamSodRule sod(String id, String name, String type, String left, String right,
                                  String action, boolean enabled, boolean builtin) {
        IamSodRule s = new IamSodRule();
        s.setId(id);
        s.setName(name);
        s.setRuleType(type);
        s.setLeftRolesJson(left);
        s.setRightRolesJson(right);
        s.setAction(action);
        s.setEnabled(enabled);
        s.setBuiltin(builtin);
        return s;
    }

    private static IamRole role(String code, String name, boolean builtin, String permsJson) {
        IamRole r = new IamRole();
        r.setRoleCode(code);
        r.setRoleName(name);
        r.setDataScope("ALL");
        r.setBuiltin(builtin);
        r.setPermissionsJson(permsJson);
        return r;
    }

    private static IamPermissionMenu menu(String code, String name, String groupCode, String groupName,
                                          String menuType, String path, int sort, boolean enabled) {
        IamPermissionMenu m = new IamPermissionMenu();
        m.setPermCode(code);
        m.setMenuName(name);
        m.setGroupCode(groupCode);
        m.setGroupName(groupName);
        m.setMenuType(menuType);
        m.setRoutePath(path);
        m.setSortOrder(sort);
        m.setEnabled(enabled);
        return m;
    }

    private static IamOrgUnit org(String id, String parentId, String code, String name, String path) {
        IamOrgUnit o = new IamOrgUnit();
        o.setOrgId(id);
        o.setParentId(parentId);
        o.setOrgCode(code);
        o.setOrgName(name);
        o.setOrgPath(path);
        o.setMemberCount(999);
        o.setLinkedServiceOrgsJson("[]");
        return o;
    }

    private static IamUser user(String uid, String empNo, String name, String orgId, String orgName, String m4a, String status) {
        IamUser u = new IamUser();
        u.setUserId(uid);
        u.setEmpNo(empNo);
        u.setName(name);
        u.setOrgId(orgId);
        u.setOrgName(orgName);
        u.setMaster4aId(m4a);
        u.setSubAccount(m4a + "_01");
        u.setRolesJson("[\"CONSUMER\"]");
        u.setStatus(status);
        return u;
    }
}
