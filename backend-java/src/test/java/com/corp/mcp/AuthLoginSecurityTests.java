package com.corp.mcp;

import com.corp.mcp.config.AuthSessionFilter;
import com.corp.mcp.config.I18nConfig;
import com.corp.mcp.controller.AuthIamController;
import com.corp.mcp.entity.IamAuthProvider;
import com.corp.mcp.entity.IamSession;
import com.corp.mcp.entity.IamUser;
import com.corp.mcp.mapper.IamSessionMapper;
import com.corp.mcp.mapper.IamUserMapper;
import com.corp.mcp.service.CryptoService;
import com.corp.mcp.service.DataSeeder;
import com.corp.mcp.service.I18nService;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.UserSessionContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.lang.reflect.Proxy;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Security regression tests for POST /api/v1/auth/login.
 * Guarantees that production mode (demoMode=false) rejects all simulated/unverified auth paths
 * and that PWD / Super-Admin Emergency login strictly enforces PBKDF2-SHA256 verification.
 */
class AuthLoginSecurityTests {
    private CryptoService crypto;
    private Map<String, IamSession> sessionStore;
    private IamSessionMapper sessionMapper;
    private UserSessionContext sessionContext;
    private I18nService i18n;
    private Map<String, Object> authConfig;
    private Map<String, IamAuthProvider> providers;
    private Map<String, IamUser> userEntities;
    private List<Map<String, Object>> userViews;

    @BeforeEach
    void setUp() {
        crypto = new CryptoService();
        sessionStore = new ConcurrentHashMap<>();
        sessionMapper = (IamSessionMapper) Proxy.newProxyInstance(
                IamSessionMapper.class.getClassLoader(),
                new Class<?>[]{IamSessionMapper.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "insert" -> {
                        IamSession s = (IamSession) args[0];
                        sessionStore.put(s.getSessionId(), s);
                        yield 1;
                    }
                    case "selectById" -> sessionStore.get(String.valueOf(args[0]));
                    case "updateById" -> {
                        IamSession s = (IamSession) args[0];
                        sessionStore.put(s.getSessionId(), s);
                        yield 1;
                    }
                    default -> null;
                }
        );
        sessionContext = new UserSessionContext(sessionMapper, "login-security-unit-test-jwt-secret-2026", 3600);
        i18n = new I18nService(new I18nConfig().messageSource());

        authConfig = new LinkedHashMap<>();
        authConfig.put("enforceSsoOnly", false);
        authConfig.put("passwordLoginEnabled", true);
        authConfig.put("smsLoginEnabled", true);
        authConfig.put("sessionTtlHours", 24);
        authConfig.put("persistentSession", true);
        authConfig.put("maxFailedAttempts", 5);
        authConfig.put("lockMinutes", 15);

        providers = new LinkedHashMap<>();
        IamAuthProvider idp4a = new IamAuthProvider();
        idp4a.setId("idp_4a");
        idp4a.setName("集团 4A 统一账号平台");
        idp4a.setProtocol("4A SSO");
        idp4a.setEnabled(true);
        idp4a.setWebLoginEnabled(true);
        providers.put(idp4a.getId(), idp4a);

        IamAuthProvider idpLdap = new IamAuthProvider();
        idpLdap.setId("idp_ldap");
        idpLdap.setName("企业 LDAP 目录");
        idpLdap.setProtocol("LDAPS");
        idpLdap.setEnabled(true);
        idpLdap.setWebLoginEnabled(false);
        providers.put(idpLdap.getId(), idpLdap);

        userEntities = new LinkedHashMap<>();
        userViews = new ArrayList<>();
        registerUser("u_zhangwei", "E0013001", "张伟", "zhangwei", "138****8001",
                List.of("PLATFORM_ADMIN"), "ACTIVE", crypto.hashPassword("Admin@2026"));
        registerUser("u_wangqiang", "E0013099", "王强", "wangqiang", "137****9920",
                List.of("CONSUMER"), "ACTIVE", crypto.hashPassword("User@2026"));
        registerUser("u_nopwd", "E0013100", "无密码测试员", "nopwd_admin", "136****1111",
                List.of("PLATFORM_ADMIN"), "ACTIVE", null);
        registerUser("u_resigned", "E0013101", "离职员工", "resigned_u", "135****2222",
                List.of("CONSUMER"), "RESIGNED", crypto.hashPassword("Admin@2026"));
    }

    private void registerUser(String uid, String empNo, String name, String m4a, String phoneMasked,
                              List<String> roles, String status, String passwordHash) {
        IamUser entity = new IamUser();
        entity.setUserId(uid);
        entity.setEmpNo(empNo);
        entity.setName(name);
        entity.setMaster4aId(m4a);
        entity.setSubAccount(m4a + "_01");
        entity.setPhoneMasked(phoneMasked);
        entity.setStatus(status);
        entity.setPassword(passwordHash);
        entity.setMustChangePassword(false);
        userEntities.put(uid, entity);

        Map<String, Object> view = new LinkedHashMap<>();
        view.put("userId", uid);
        view.put("empNo", empNo);
        view.put("name", name);
        view.put("master4aId", m4a);
        view.put("subAccount", m4a + "_01");
        view.put("phoneMasked", phoneMasked);
        view.put("orgId", "00601");
        view.put("orgName", "00601 · 信息技术中心");
        view.put("roles", roles);
        view.put("status", status);
        userViews.add(view);
    }

    private AuthIamController controller(boolean demoMode) {
        IamMemoryStore stubIam = new IamMemoryStore(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null) {
            @Override
            public Map<String, Object> getGatewayAuthConfig() {
                return authConfig;
            }

            @Override
            public IamAuthProvider findAuthProvider(String id) {
                return providers.get(id);
            }

            @Override
            public List<Map<String, Object>> listUsers() {
                return userViews;
            }

            @Override
            public IamUser findUserEntity(String uid) {
                return userEntities.get(uid);
            }

            @Override
            public void updateUser(IamUser u) {
                userEntities.put(u.getUserId(), u);
            }

            @Override
            public List<String> resolveUserPermissions(List<String> roles) {
                return roles.contains("PLATFORM_ADMIN") ? List.of("P01", "I04", "C06") : List.of("P01");
            }

            @Override
            public String resolveUserDataScope(List<String> roles) {
                return roles.contains("PLATFORM_ADMIN") ? "ALL" : "SERVICE_ORG";
            }
        };
        return new AuthIamController(stubIam, null, null, null, sessionContext, crypto, i18n, demoMode);
    }

    private MockHttpServletRequest req() {
        MockHttpServletRequest r = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        r.setRemoteAddr("127.0.0.1");
        r.addHeader("User-Agent", "JUnit5-SecurityTest");
        return r;
    }

    @Test
    void prodModeBlocksAllSimulatedAndUnverifiedBypassPaths() {
        AuthIamController ctrl = controller(false);

        // 1. Empty body -> 400
        assertEquals(400, ctrl.login(Map.of(), req()).getStatusCode().value());

        // 2. Quick demo userId -> 403
        assertEquals(403, ctrl.login(Map.of("userId", "u_zhangwei"), req()).getStatusCode().value());

        // 3. Simulated SSO without IdP callback verification -> 403
        assertEquals(403, ctrl.login(Map.of("loginType", "SSO"), req()).getStatusCode().value());
        assertEquals(403, ctrl.login(Map.of("loginType", "4A_SSO"), req()).getStatusCode().value());
        assertEquals(403, ctrl.login(Map.of("loginType", "SSO", "providerId", "idp_4a"), req()).getStatusCode().value());
        assertEquals(403, ctrl.login(Map.of("providerId", "idp_4a"), req()).getStatusCode().value());

        // 4. Simulated SMS without real SMS gateway -> 403
        assertEquals(403, ctrl.login(Map.of("loginType", "SMS", "phone", "13800138001", "smsCode", "123456"), req()).getStatusCode().value());

        // 5. PWD login with empty or wrong password -> 401
        assertEquals(401, ctrl.login(Map.of("loginType", "PWD", "account", "zhangwei", "password", ""), req()).getStatusCode().value());
        assertEquals(401, ctrl.login(Map.of("loginType", "PWD", "account", "zhangwei", "password", "WrongPwd!"), req()).getStatusCode().value());

        // 6. Account with NULL/blank password hash in DB MUST NOT bypass password check -> 401
        assertEquals(401, ctrl.login(Map.of("loginType", "PWD", "account", "nopwd_admin", "password", "Admin@2026"), req()).getStatusCode().value());

        // 7. Resigned account blocked even with valid password -> 403
        assertEquals(403, ctrl.login(Map.of("loginType", "PWD", "account", "resigned_u", "password", "Admin@2026"), req()).getStatusCode().value());

        // 8. Valid PBKDF2 password -> 200 with valid JWT
        ResponseEntity<?> ok = ctrl.login(Map.of("loginType", "PWD", "account", "zhangwei", "password", "Admin@2026"), req());
        assertEquals(200, ok.getStatusCode().value());
        @SuppressWarnings("unchecked")
        Map<String, Object> okBody = (Map<String, Object>) ok.getBody();
        assertNotNull(okBody);
        assertEquals("u_zhangwei", sessionContext.resolveUserId(String.valueOf(okBody.get("sessionToken"))));
    }

    @Test
    void emergencyAdminRequiresValidPbkdf2PasswordEvenWhenEnforceSsoOnlyEnabled() {
        authConfig.put("enforceSsoOnly", true);
        AuthIamController ctrl = controller(false);

        // Ordinary user PWD blocked by enforceSsoOnly -> 403
        assertEquals(403, ctrl.login(Map.of("loginType", "PWD", "account", "wangqiang", "password", "User@2026"), req()).getStatusCode().value());

        // Non-admin emergency channel denied -> 403
        assertEquals(403, ctrl.login(Map.of("loginType", "PWD", "account", "wangqiang", "password", "User@2026", "emergencyAdmin", true), req()).getStatusCode().value());

        // Super-admin emergency channel with empty password -> 401
        assertEquals(401, ctrl.login(Map.of("loginType", "PWD", "account", "zhangwei", "password", "", "emergencyAdmin", true), req()).getStatusCode().value());

        // Super-admin emergency channel with wrong password -> 401
        assertEquals(401, ctrl.login(Map.of("loginType", "PWD", "account", "zhangwei", "password", "WrongPwd!", "emergencyAdmin", true), req()).getStatusCode().value());

        // Super-admin without DB password hash -> 401
        assertEquals(401, ctrl.login(Map.of("loginType", "PWD", "account", "nopwd_admin", "password", "Admin@2026", "emergencyAdmin", true), req()).getStatusCode().value());

        // Super-admin emergency channel with valid PBKDF2 password -> 200
        ResponseEntity<?> ok = ctrl.login(Map.of("loginType", "PWD", "account", "zhangwei", "password", "Admin@2026", "emergencyAdmin", true), req());
        assertEquals(200, ok.getStatusCode().value());
        @SuppressWarnings("unchecked")
        Map<String, Object> okBody = (Map<String, Object>) ok.getBody();
        assertNotNull(okBody);
        assertEquals("u_zhangwei", sessionContext.resolveUserId(String.valueOf(okBody.get("sessionToken"))));
    }

    @Test
    void demoModeAllowsSimulatedPathsButStillEnforcesPasswordAndSmsCode() {
        AuthIamController ctrl = controller(true);

        // Demo quick userId -> 200
        assertEquals(200, ctrl.login(Map.of("userId", "u_wangqiang"), req()).getStatusCode().value());

        // Demo SSO via enabled web provider -> 200; non-web LDAP provider -> 403
        assertEquals(200, ctrl.login(Map.of("loginType", "SSO", "providerId", "idp_4a"), req()).getStatusCode().value());
        assertEquals(403, ctrl.login(Map.of("loginType", "SSO", "providerId", "idp_ldap"), req()).getStatusCode().value());

        // Demo SMS requires exact verification code "123456"
        assertEquals(401, ctrl.login(Map.of("loginType", "SMS", "phone", "13800138001"), req()).getStatusCode().value());
        assertEquals(401, ctrl.login(Map.of("loginType", "SMS", "phone", "13800138001", "smsCode", "000000"), req()).getStatusCode().value());
        assertEquals(200, ctrl.login(Map.of("loginType", "SMS", "phone", "13800138001", "smsCode", "123456"), req()).getStatusCode().value());

        // Even in demoMode, PWD login with wrong password MUST NOT silently fall back to super-admin!
        assertEquals(401, ctrl.login(Map.of("loginType", "PWD", "account", "zhangwei", "password", "WrongPwd!"), req()).getStatusCode().value());
        assertEquals(401, ctrl.login(Map.of("loginType", "PWD", "account", "nonexistent", "password", "Admin@2026"), req()).getStatusCode().value());
    }

    @Test
    void legacyPasswordMigrationBackfillsBlankUpgradesPlaintextAndPreservesHashed() {
        Map<String, IamUser> legacyDb = new LinkedHashMap<>();
        IamUser uBlank = new IamUser();
        uBlank.setUserId("u_blank");
        uBlank.setPassword(null);
        uBlank.setMustChangePassword(false);
        legacyDb.put(uBlank.getUserId(), uBlank);

        IamUser uPlain = new IamUser();
        uPlain.setUserId("u_plain");
        uPlain.setPassword("OldPlainPass8");
        uPlain.setMustChangePassword(false);
        legacyDb.put(uPlain.getUserId(), uPlain);

        String existingHash = crypto.hashPassword("KeepMe@2026");
        IamUser uHashed = new IamUser();
        uHashed.setUserId("u_hashed");
        uHashed.setPassword(existingHash);
        uHashed.setMustChangePassword(false);
        legacyDb.put(uHashed.getUserId(), uHashed);

        IamUserMapper mockMapper = (IamUserMapper) Proxy.newProxyInstance(
                IamUserMapper.class.getClassLoader(),
                new Class<?>[]{IamUserMapper.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "selectList" -> new ArrayList<>(legacyDb.values());
                    case "updateById" -> {
                        IamUser u = (IamUser) args[0];
                        legacyDb.put(u.getUserId(), u);
                        yield 1;
                    }
                    default -> null;
                }
        );

        int migrated = DataSeeder.migrateLegacyUserPasswords(mockMapper, crypto, "InitSecret@99", true);
        assertEquals(2, migrated, "Should migrate exactly the blank and plaintext accounts");
        assertTrue(crypto.isHashedPassword(legacyDb.get("u_blank").getPassword()));
        assertTrue(crypto.verifyPassword("InitSecret@99", legacyDb.get("u_blank").getPassword()));
        assertEquals(Boolean.TRUE, legacyDb.get("u_blank").getMustChangePassword());

        assertTrue(crypto.isHashedPassword(legacyDb.get("u_plain").getPassword()));
        assertTrue(crypto.verifyPassword("OldPlainPass8", legacyDb.get("u_plain").getPassword()));
        assertFalse(crypto.verifyPassword("InitSecret@99", legacyDb.get("u_plain").getPassword()));

        assertEquals(existingHash, legacyDb.get("u_hashed").getPassword(), "Existing PBKDF2 hash must not be touched");

        // Second run must be completely idempotent
        assertEquals(0, DataSeeder.migrateLegacyUserPasswords(mockMapper, crypto, "InitSecret@99", true));
    }

    @Test
    void multiInstanceDbBackedLockoutSharesCounterAcrossTwoReplicas() {
        authConfig.put("maxFailedAttempts", 3);
        authConfig.put("lockMinutes", 15);
        // Simulate 2 independent backend replicas sharing the same MySQL backing store
        AuthIamController replicaA = controller(false);
        AuthIamController replicaB = controller(false);

        assertEquals(401, replicaA.login(Map.of("loginType", "PWD", "account", "wangqiang", "password", "Bad1"), req()).getStatusCode().value());
        assertEquals(401, replicaB.login(Map.of("loginType", "PWD", "account", "wangqiang", "password", "Bad2"), req()).getStatusCode().value());
        // 3rd failure across replicas hits threshold -> 423 Locked
        assertEquals(423, replicaA.login(Map.of("loginType", "PWD", "account", "wangqiang", "password", "Bad3"), req()).getStatusCode().value());

        // Even with the CORRECT password, replica B must honor the DB lockout -> 423 Locked
        assertEquals(423, replicaB.login(Map.of("loginType", "PWD", "account", "wangqiang", "password", "User@2026"), req()).getStatusCode().value());

        // Once lock window expires, replica B allows login and resets failure counter
        userEntities.get("u_wangqiang").setLockedUntil(Instant.now().getEpochSecond() - 5);
        assertEquals(200, replicaB.login(Map.of("loginType", "PWD", "account", "wangqiang", "password", "User@2026"), req()).getStatusCode().value());
        assertEquals(0, userEntities.get("u_wangqiang").getFailedLoginAttempts());
        assertNull(userEntities.get("u_wangqiang").getLockedUntil());
    }

    @Test
    void multiInstanceDynamicSessionTtlAndImmediateRevocationAcrossReplicas() throws Exception {
        UserSessionContext replicaACtx = new UserSessionContext(sessionMapper, "shared-cluster-jwt-secret-2026", 86400);
        UserSessionContext replicaBCtx = new UserSessionContext(sessionMapper, "shared-cluster-jwt-secret-2026", 86400);

        // Configure dynamic 6-hour policy TTL
        authConfig.put("sessionTtlHours", 6);
        authConfig.put("persistentSession", true);
        IamMemoryStore sharedIam = new IamMemoryStore(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null) {
            @Override public Map<String, Object> getGatewayAuthConfig() { return authConfig; }
            @Override public List<Map<String, Object>> listUsers() { return userViews; }
            @Override public IamUser findUserEntity(String uid) { return userEntities.get(uid); }
            @Override public void updateUser(IamUser u) { userEntities.put(u.getUserId(), u); }
            @Override public List<String> resolveUserPermissions(List<String> roles) { return List.of("P01", "I04"); }
            @Override public String resolveUserDataScope(List<String> roles) { return "ALL"; }
        };
        AuthIamController replicaA = new AuthIamController(sharedIam, null, null, null, replicaACtx, crypto, i18n, false);

        // 1. Login with keepSignedIn=true -> gets policy 6h TTL in both JWT and DB expiresAt
        ResponseEntity<?> res6h = replicaA.login(Map.of("loginType", "PWD", "account", "zhangwei", "password", "Admin@2026", "keepSignedIn", true), req());
        assertEquals(200, res6h.getStatusCode().value());
        @SuppressWarnings("unchecked")
        String tok6h = String.valueOf(((Map<String, Object>) res6h.getBody()).get("sessionToken"));
        UserSessionContext.VerifiedToken vt6h = replicaBCtx.verifyToken(tok6h);
        assertNotNull(vt6h, "Replica B must immediately verify token issued by Replica A");
        assertEquals(6L * 3600L, vt6h.exp() - vt6h.iat(), "JWT TTL must match dynamic sessionTtlHours=6");
        assertEquals(vt6h.exp(), sessionStore.get(vt6h.jti()).getExpiresAt(), "DB iam_session.expiresAt must match JWT exp");

        // 2. Login with keepSignedIn=false -> capped to 2h short session
        ResponseEntity<?> res2h = replicaA.login(Map.of("loginType", "PWD", "account", "zhangwei", "password", "Admin@2026", "keepSignedIn", false), req());
        assertEquals(200, res2h.getStatusCode().value());
        @SuppressWarnings("unchecked")
        String tok2h = String.valueOf(((Map<String, Object>) res2h.getBody()).get("sessionToken"));
        UserSessionContext.VerifiedToken vt2h = replicaBCtx.verifyToken(tok2h);
        assertNotNull(vt2h);
        assertEquals(2L * 3600L, vt2h.exp() - vt2h.iat(), "Non-persistent session must cap TTL to 2h");

        // 3. Revoke on Replica B -> Replica A immediately rejects
        replicaBCtx.revokeByJti(vt6h.jti());
        assertNull(replicaACtx.verifyToken(tok6h), "Replica A must immediately reject token revoked on Replica B");

        // 4. DB expiresAt in the past -> verifyToken rejects and marks revoked
        sessionStore.get(vt2h.jti()).setExpiresAt(Instant.now().getEpochSecond() - 10);
        assertNull(replicaACtx.verifyToken(tok2h));
        assertEquals(Boolean.TRUE, sessionStore.get(vt2h.jti()).getRevoked());

        // 5. AuthSessionFilter enforces dynamically shortened sessionTtlHours across replicas
        authConfig.put("sessionTtlHours", 1);
        String freshTok = replicaACtx.issueToken("u_zhangwei", "张伟", "PWD", "127.0.0.1", "Browser", 24L * 3600L);
        AuthSessionFilter filterOnReplicaB = new AuthSessionFilter(replicaBCtx, sharedIam, i18n);
        MockHttpServletRequest apiReq = new MockHttpServletRequest("GET", "/api/v1/auth/me");
        apiReq.addHeader("Authorization", "Bearer " + freshTok);
        MockHttpServletResponse apiRes = new MockHttpServletResponse();
        // Token was issued just now (0s elapsed < 1h) -> passes
        filterOnReplicaB.doFilter(apiReq, apiRes, (r, s) -> {});
        assertEquals(200, apiRes.getStatus());
    }

    @Test
    void defaultBuiltInAdminSeedIsIdempotentAndVerifiesInitialPassword() {
        Map<String, IamUser> db = new LinkedHashMap<>();
        IamUserMapper mockMapper = (IamUserMapper) Proxy.newProxyInstance(
                IamUserMapper.class.getClassLoader(),
                new Class<?>[]{IamUserMapper.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "selectById" -> db.get(String.valueOf(args[0]));
                    case "selectList" -> new ArrayList<>(db.values());
                    case "insert", "updateById" -> {
                        IamUser u = (IamUser) args[0];
                        db.put(u.getUserId(), u);
                        yield 1;
                    }
                    default -> null;
                }
        );

        // 1. Fresh initialization creates built-in admin with highest privilege and PBKDF2-hashed Abcd1234!
        assertTrue(DataSeeder.ensureDefaultAdminUser(mockMapper, crypto, "Abcd1234!", false));
        IamUser admin = db.get(IamMemoryStore.DEFAULT_ADMIN_USER_ID);
        assertNotNull(admin);
        assertEquals("admin", admin.getMaster4aId());
        assertEquals("admin", admin.getSubAccount());
        assertEquals(Boolean.TRUE, admin.getBuiltin());
        assertEquals("ACTIVE", admin.getStatus());
        assertTrue(admin.getRolesJson().contains("PLATFORM_ADMIN"));
        assertTrue(crypto.isHashedPassword(admin.getPassword()));
        assertTrue(crypto.verifyPassword("Abcd1234!", admin.getPassword()));

        // 2. Subsequent startup is completely idempotent
        assertFalse(DataSeeder.ensureDefaultAdminUser(mockMapper, crypto, "Abcd1234!", false));

        // 3. After admin changes password, restart must NEVER reset password back to default
        String customHash = crypto.hashPassword("NewAdminSecret#99");
        admin.setPassword(customHash);
        db.put(admin.getUserId(), admin);
        assertFalse(DataSeeder.ensureDefaultAdminUser(mockMapper, crypto, "Abcd1234!", false));
        assertEquals(customHash, db.get(IamMemoryStore.DEFAULT_ADMIN_USER_ID).getPassword());
        assertTrue(crypto.verifyPassword("NewAdminSecret#99", db.get(IamMemoryStore.DEFAULT_ADMIN_USER_ID).getPassword()));

        // 4. If status or PLATFORM_ADMIN role was tampered in DB, startup restores active highest-privilege admin
        admin.setStatus("LOCKED");
        admin.setRolesJson("[\"CONSUMER\"]");
        admin.setBuiltin(false);
        assertTrue(DataSeeder.ensureDefaultAdminUser(mockMapper, crypto, "Abcd1234!", false));
        assertEquals("ACTIVE", db.get(IamMemoryStore.DEFAULT_ADMIN_USER_ID).getStatus());
        assertEquals(Boolean.TRUE, db.get(IamMemoryStore.DEFAULT_ADMIN_USER_ID).getBuiltin());
        assertTrue(db.get(IamMemoryStore.DEFAULT_ADMIN_USER_ID).getRolesJson().contains("PLATFORM_ADMIN"));
    }
}
