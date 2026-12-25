package com.corp.mcp;

import com.corp.mcp.controller.AuthIamController;
import com.corp.mcp.entity.IamOrgUnit;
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
                    default -> null;
                }
        );

        iam = new IamMemoryStore(
                orgUnitMapper, null, null, userMapper,
                null, null, null, null, null,
                null, null, null, null, null, null
        );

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
