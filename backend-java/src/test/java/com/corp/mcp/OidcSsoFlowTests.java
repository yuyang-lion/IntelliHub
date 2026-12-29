package com.corp.mcp;

import com.corp.mcp.config.I18nConfig;
import com.corp.mcp.controller.AuthIamController;
import com.corp.mcp.entity.IamAuthProvider;
import com.corp.mcp.entity.IamOrgUnit;
import com.corp.mcp.entity.IamSession;
import com.corp.mcp.entity.IamUser;
import com.corp.mcp.mapper.IamSessionMapper;
import com.corp.mcp.service.CryptoService;
import com.corp.mcp.service.I18nService;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.OidcSsoService;
import com.corp.mcp.service.UserSessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import java.lang.reflect.Proxy;
import java.math.BigInteger;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Full end-to-end OIDC Authorization Code + PKCE (S256) + JWKS RS256 verification tests
 * using a real RSA-2048 keypair and zero-socket in-process IdP transport.
 */
class OidcSsoFlowTests {
    private static final ObjectMapper JSON = new ObjectMapper();
    private String issuerBase;
    private RSAPublicKey idpPub;
    private RSAPrivateKey idpPriv;
    private RSAPrivateKey roguePriv;

    private final AtomicReference<Map<String, Object>> nextIdTokenClaims = new AtomicReference<>(Map.of());
    private final AtomicReference<String> nextSigningMode = new AtomicReference<>("RS256");
    private final AtomicReference<String> expectedPkceChallenge = new AtomicReference<>("");

    private CryptoService crypto;
    private UserSessionContext sessionContext;
    private OidcSsoService oidcSsoService;
    private Map<String, Object> authConfig;
    private Map<String, IamAuthProvider> providers;
    private Map<String, IamUser> userEntities;
    private List<Map<String, Object>> userViews;

    @BeforeEach
    void setUp() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);
        KeyPair kp = kpg.generateKeyPair();
        idpPub = (RSAPublicKey) kp.getPublic();
        idpPriv = (RSAPrivateKey) kp.getPrivate();
        roguePriv = (RSAPrivateKey) kpg.generateKeyPair().getPrivate();

        issuerBase = "https://idp.example.test/realms/corp";

        OidcSsoService.HttpTransport mockTransport = (method, url, headers, body) -> {
            if (url.equals(issuerBase + "/.well-known/openid-configuration")) {
                Map<String, Object> doc = Map.of(
                        "issuer", issuerBase,
                        "authorization_endpoint", issuerBase + "/authorize",
                        "token_endpoint", issuerBase + "/token",
                        "jwks_uri", issuerBase + "/jwks",
                        "userinfo_endpoint", issuerBase + "/userinfo"
                );
                return new OidcSsoService.SimpleHttpResponse(200, JSON.writeValueAsString(doc));
            }
            if (url.equals(issuerBase + "/jwks")) {
                Map<String, Object> jwk = Map.of(
                        "kty", "RSA",
                        "kid", "test-rsa-1",
                        "use", "sig",
                        "alg", "RS256",
                        "n", b64UrlUnsigned(idpPub.getModulus()),
                        "e", b64UrlUnsigned(idpPub.getPublicExponent())
                );
                return new OidcSsoService.SimpleHttpResponse(200, JSON.writeValueAsString(Map.of("keys", List.of(jwk))));
            }
            if (url.equals(issuerBase + "/token")) {
                Map<String, String> params = parseQuery(body);
                String verifier = params.getOrDefault("code_verifier", "");
                String computedChallenge = OidcSsoService.computeS256Challenge(verifier);
                if (!expectedPkceChallenge.get().equals(computedChallenge)
                        || !"secret_oidc_2026".equals(params.get("client_secret"))) {
                    return new OidcSsoService.SimpleHttpResponse(400, "{\"error\":\"invalid_grant\"}");
                }
                String idToken = signIdToken(nextIdTokenClaims.get(), nextSigningMode.get());
                return new OidcSsoService.SimpleHttpResponse(200, JSON.writeValueAsString(Map.of(
                        "access_token", "mock_access_tok",
                        "token_type", "Bearer",
                        "id_token", idToken
                )));
            }
            if (url.equals(issuerBase + "/userinfo")) {
                return new OidcSsoService.SimpleHttpResponse(200, "{}");
            }
            return new OidcSsoService.SimpleHttpResponse(404, "{\"error\":\"not_found\"}");
        };

        crypto = new CryptoService();
        Map<String, IamSession> sessionStore = new ConcurrentHashMap<>();
        IamSessionMapper sessionMapper = (IamSessionMapper) Proxy.newProxyInstance(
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
        sessionContext = new UserSessionContext(sessionMapper, "oidc-test-jwt-secret-2026", 3600);
        oidcSsoService = new OidcSsoService(null, crypto, null, mockTransport);

        authConfig = new LinkedHashMap<>();
        authConfig.put("ssoAutoProvision", true);
        authConfig.put("ssoDefaultRole", "PROVIDER");
        authConfig.put("sessionTtlHours", 12);
        authConfig.put("persistentSession", true);

        providers = new LinkedHashMap<>();
        IamAuthProvider idp = new IamAuthProvider();
        idp.setId("idp_oidc");
        idp.setName("企业 OIDC (Keycloak)");
        idp.setProtocol("OIDC");
        idp.setIssuerUrl(issuerBase);
        idp.setClientId("intellihub-web");
        idp.setClientSecretEnc(crypto.encryptSecret("secret_oidc_2026"));
        idp.setCallbackUrl("http://127.0.0.1:8080/api/v1/auth/sso/callback/idp_oidc");
        idp.setAttrMappingJson("{\"username\":\"account_4a\",\"name\":\"display_name\",\"email\":\"email\",\"orgCode\":\"dept_code\"}");
        idp.setWebLoginEnabled(true);
        idp.setEnabled(true);
        providers.put(idp.getId(), idp);

        userEntities = new LinkedHashMap<>();
        userViews = new ArrayList<>();
        registerUser("u_zhangwei", "E0013001", "张伟", "zhangwei", "zhangwei@corp.internal", List.of("PLATFORM_ADMIN"), "ACTIVE");
        registerUser("u_resigned", "E0013099", "离职人员", "resigned_emp", "resigned@corp.internal", List.of("CONSUMER"), "RESIGNED");
    }

    private void registerUser(String uid, String empNo, String name, String m4a, String email, List<String> roles, String status) {
        IamUser u = new IamUser();
        u.setUserId(uid);
        u.setEmpNo(empNo);
        u.setName(name);
        u.setMaster4aId(m4a);
        u.setSubAccount(m4a + "_01");
        u.setEmail(email);
        u.setOrgId("00601");
        u.setOrgName("00601 · 信息技术中心");
        u.setStatus(status);
        u.setRolesJson("[\"" + String.join("\",\"", roles) + "\"]");
        userEntities.put(uid, u);

        Map<String, Object> v = new LinkedHashMap<>();
        v.put("userId", uid);
        v.put("empNo", empNo);
        v.put("name", name);
        v.put("master4aId", m4a);
        v.put("subAccount", m4a + "_01");
        v.put("email", email);
        v.put("orgId", "00601");
        v.put("orgName", "00601 · 信息技术中心");
        v.put("roles", roles);
        v.put("status", status);
        userViews.add(v);
    }

    private AuthIamController controller() {
        IamMemoryStore stubIam = new IamMemoryStore(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null) {
            @Override public Map<String, Object> getGatewayAuthConfig() { return authConfig; }
            @Override public IamAuthProvider findAuthProvider(String id) { return providers.get(id); }
            @Override public List<Map<String, Object>> listUsers() { return userViews; }
            @Override public IamUser findUserEntity(String uid) { return userEntities.get(uid); }
            @Override public IamOrgUnit findOrgUnitEntity(String orgId) {
                if ("00601".equals(orgId)) {
                    IamOrgUnit o = new IamOrgUnit();
                    o.setOrgId("00601"); o.setOrgCode("00601"); o.setOrgName("信息技术中心");
                    return o;
                }
                return null;
            }
            @Override public Map<String, Object> createUser(Map<String, Object> body) {
                String uid = "u_auto_" + (userViews.size() + 1);
                @SuppressWarnings("unchecked")
                List<String> roles = body.get("roles") instanceof List<?> l
                        ? l.stream().map(String::valueOf).toList() : List.of("CONSUMER");
                registerUser(uid, "E900" + (userViews.size() + 1),
                        String.valueOf(body.get("name")),
                        String.valueOf(body.get("master4aId")),
                        String.valueOf(body.get("master4aId")) + "@corp.internal",
                        roles, "ACTIVE");
                return userViews.get(userViews.size() - 1);
            }
            @Override public void updateUser(IamUser u) { userEntities.put(u.getUserId(), u); }
            @Override public Map<String, Object> userToMap(IamUser u) {
                return userViews.stream().filter(v -> u.getUserId().equals(v.get("userId"))).findFirst().orElse(Map.of());
            }
            @Override public List<String> resolveUserPermissions(List<String> roles) {
                return roles.contains("PLATFORM_ADMIN") ? List.of("P01", "I04") : List.of("P01", "C02");
            }
            @Override public String resolveUserDataScope(List<String> roles) {
                return roles.contains("PLATFORM_ADMIN") ? "ALL" : "SERVICE_ORG";
            }
        };
        AuthIamController ctrl = new AuthIamController(stubIam, null, null, null, sessionContext, crypto,
                new I18nService(new I18nConfig().messageSource()), false);
        ctrl.setOidcSsoService(oidcSsoService);
        return ctrl;
    }

    private MockHttpServletRequest mockReq() {
        MockHttpServletRequest r = new MockHttpServletRequest("GET", "/api/v1/auth/sso/idp_oidc/authorize");
        r.setScheme("http");
        r.setServerName("127.0.0.1");
        r.setServerPort(8080);
        r.setRemoteAddr("127.0.0.1");
        r.addHeader("User-Agent", "Chrome/131");
        return r;
    }

    private Map<String, String> startAuthAndCaptureParams(AuthIamController ctrl, String redirectAfter) {
        ResponseEntity<?> res = ctrl.oidcAuthorize("idp_oidc", redirectAfter, "json", mockReq());
        assertEquals(200, res.getStatusCode().value());
        @SuppressWarnings("unchecked")
        Map<String, Object> body = (Map<String, Object>) res.getBody();
        assertNotNull(body);
        String authUrl = String.valueOf(body.get("authorizeUrl"));
        assertTrue(authUrl.startsWith(issuerBase + "/authorize?"));
        Map<String, String> qp = parseQuery(authUrl.substring(authUrl.indexOf('?') + 1));
        assertEquals("S256", qp.get("code_challenge_method"));
        assertEquals("intellihub-web", qp.get("client_id"));
        expectedPkceChallenge.set(qp.get("code_challenge"));
        return qp;
    }

    @Test
    void fullOidcPkceFlowVerifiesRs256AndExchangesOneTimeTicketOnce() {
        AuthIamController ctrl = controller();
        Map<String, String> qp = startAuthAndCaptureParams(ctrl, "/console/c02");

        nextSigningMode.set("RS256");
        nextIdTokenClaims.set(Map.of(
                "iss", issuerBase,
                "aud", "intellihub-web",
                "sub", "sub_zw_001",
                "nonce", qp.get("nonce"),
                "exp", Instant.now().getEpochSecond() + 300,
                "account_4a", "zhangwei",
                "display_name", "张伟",
                "email", "zhangwei@corp.internal"
        ));

        ResponseEntity<?> cbRes = ctrl.oidcCallback("oidc", "auth_code_123", qp.get("state"), null, null, mockReq());
        assertEquals(302, cbRes.getStatusCode().value());
        String loc = cbRes.getHeaders().getFirst("Location");
        assertNotNull(loc);
        assertTrue(loc.startsWith("/login?ssoTicket=tk_"), "Must redirect with one-time ticket, got: " + loc);
        String ticket = URLDecoder.decode(loc.substring(loc.indexOf('=') + 1), StandardCharsets.UTF_8);

        // First exchange succeeds and yields real IntelliHub JWT with 12h dynamic TTL
        ResponseEntity<?> ex1 = ctrl.oidcExchangeTicket(Map.of("ticket", ticket));
        assertEquals(200, ex1.getStatusCode().value());
        @SuppressWarnings("unchecked")
        Map<String, Object> exBody = (Map<String, Object>) ex1.getBody();
        assertNotNull(exBody);
        assertEquals("/console/c02", exBody.get("redirect"));
        UserSessionContext.VerifiedToken vt = sessionContext.verifyToken(String.valueOf(exBody.get("sessionToken")));
        assertNotNull(vt);
        assertEquals("u_zhangwei", vt.userId());
        assertEquals(12L * 3600L, vt.exp() - vt.iat());

        // Second exchange replay MUST be rejected (401)
        assertEquals(401, ctrl.oidcExchangeTicket(Map.of("ticket", ticket)).getStatusCode().value());
        // State replay on callback MUST also be rejected
        ResponseEntity<?> replay = ctrl.oidcCallback("oidc", "auth_code_123", qp.get("state"), null, null, mockReq());
        assertTrue(Objects.requireNonNull(replay.getHeaders().getFirst("Location")).startsWith("/login?ssoError="));
    }

    @Test
    void oidcAutoProvisioningHonorsConfigFlagAndAttrMapping() {
        AuthIamController ctrl = controller();

        // 1. Auto-provisioning disabled -> rejects unknown user without creating account
        authConfig.put("ssoAutoProvision", false);
        Map<String, String> qp1 = startAuthAndCaptureParams(ctrl, "/portal/mcp");
        nextSigningMode.set("RS256");
        nextIdTokenClaims.set(Map.of(
                "iss", issuerBase, "aud", "intellihub-web", "sub", "sub_new_1",
                "nonce", qp1.get("nonce"), "exp", Instant.now().getEpochSecond() + 300,
                "account_4a", "zhao_new", "display_name", "赵新员工", "email", "zhao@corp.internal", "dept_code", "00601"
        ));
        ResponseEntity<?> denied = ctrl.oidcCallback("idp_oidc", "code_1", qp1.get("state"), null, null, mockReq());
        assertTrue(Objects.requireNonNull(denied.getHeaders().getFirst("Location")).startsWith("/login?ssoError="));
        assertTrue(userViews.stream().noneMatch(u -> "zhao_new".equals(u.get("master4aId"))));

        // 2. Auto-provisioning enabled -> creates user with ssoDefaultRole=PROVIDER and unguessable PBKDF2 password
        authConfig.put("ssoAutoProvision", true);
        authConfig.put("ssoDefaultRole", "PROVIDER");
        Map<String, String> qp2 = startAuthAndCaptureParams(ctrl, "/portal/mcp");
        nextIdTokenClaims.set(Map.of(
                "iss", issuerBase, "aud", "intellihub-web", "sub", "sub_new_1",
                "nonce", qp2.get("nonce"), "exp", Instant.now().getEpochSecond() + 300,
                "account_4a", "zhao_new", "display_name", "赵新员工", "email", "zhao@corp.internal", "dept_code", "00601"
        ));
        ResponseEntity<?> ok = ctrl.oidcCallback("idp_oidc", "code_2", qp2.get("state"), null, null, mockReq());
        String loc = ok.getHeaders().getFirst("Location");
        assertNotNull(loc);
        assertTrue(loc.startsWith("/login?ssoTicket=tk_"));
        Map<String, Object> created = userViews.stream().filter(u -> "zhao_new".equals(u.get("master4aId"))).findFirst().orElse(null);
        assertNotNull(created);
        assertEquals(List.of("PROVIDER"), created.get("roles"));
        IamUser ent = userEntities.get(String.valueOf(created.get("userId")));
        assertTrue(crypto.isHashedPassword(ent.getPassword()), "Auto-provisioned user must have random PBKDF2 hash");
    }

    @Test
    void oidcRejectsRogueSignatureAlgNoneWrongNonceAndResignedUser() {
        AuthIamController ctrl = controller();

        // 1. Rogue RSA key signature -> rejected
        Map<String, String> qp1 = startAuthAndCaptureParams(ctrl, "/portal/mcp");
        nextSigningMode.set("ROGUE_RS256");
        nextIdTokenClaims.set(Map.of(
                "iss", issuerBase, "aud", "intellihub-web", "sub", "sub_zw",
                "nonce", qp1.get("nonce"), "exp", Instant.now().getEpochSecond() + 300,
                "account_4a", "zhangwei"
        ));
        assertTrue(Objects.requireNonNull(ctrl.oidcCallback("idp_oidc", "c1", qp1.get("state"), null, null, mockReq())
                .getHeaders().getFirst("Location")).startsWith("/login?ssoError="));

        // 2. alg=none downgrade attack -> rejected
        Map<String, String> qp2 = startAuthAndCaptureParams(ctrl, "/portal/mcp");
        nextSigningMode.set("NONE");
        nextIdTokenClaims.set(Map.of(
                "iss", issuerBase, "aud", "intellihub-web", "sub", "sub_zw",
                "nonce", qp2.get("nonce"), "exp", Instant.now().getEpochSecond() + 300,
                "account_4a", "zhangwei"
        ));
        assertTrue(Objects.requireNonNull(ctrl.oidcCallback("idp_oidc", "c2", qp2.get("state"), null, null, mockReq())
                .getHeaders().getFirst("Location")).startsWith("/login?ssoError="));

        // 3. Wrong nonce -> rejected
        Map<String, String> qp3 = startAuthAndCaptureParams(ctrl, "/portal/mcp");
        nextSigningMode.set("RS256");
        nextIdTokenClaims.set(Map.of(
                "iss", issuerBase, "aud", "intellihub-web", "sub", "sub_zw",
                "nonce", "wrong_nonce", "exp", Instant.now().getEpochSecond() + 300,
                "account_4a", "zhangwei"
        ));
        assertTrue(Objects.requireNonNull(ctrl.oidcCallback("idp_oidc", "c3", qp3.get("state"), null, null, mockReq())
                .getHeaders().getFirst("Location")).startsWith("/login?ssoError="));

        // 4. Resigned user blocked even with valid RS256 token
        Map<String, String> qp4 = startAuthAndCaptureParams(ctrl, "/portal/mcp");
        nextSigningMode.set("RS256");
        nextIdTokenClaims.set(Map.of(
                "iss", issuerBase, "aud", "intellihub-web", "sub", "sub_resigned",
                "nonce", qp4.get("nonce"), "exp", Instant.now().getEpochSecond() + 300,
                "account_4a", "resigned_emp"
        ));
        assertTrue(Objects.requireNonNull(ctrl.oidcCallback("idp_oidc", "c4", qp4.get("state"), null, null, mockReq())
                .getHeaders().getFirst("Location")).startsWith("/login?ssoError="));
    }

    private String signIdToken(Map<String, Object> claims, String mode) throws Exception {
        String alg = "NONE".equals(mode) ? "none" : "RS256";
        Map<String, Object> hdr = Map.of("alg", alg, "typ", "JWT", "kid", "test-rsa-1");
        String h64 = Base64.getUrlEncoder().withoutPadding().encodeToString(JSON.writeValueAsBytes(hdr));
        String p64 = Base64.getUrlEncoder().withoutPadding().encodeToString(JSON.writeValueAsBytes(claims));
        String input = h64 + "." + p64;
        if ("NONE".equals(mode)) {
            return input + ".";
        }
        Signature sig = Signature.getInstance("SHA256withRSA");
        sig.initSign("ROGUE_RS256".equals(mode) ? roguePriv : idpPriv);
        sig.update(input.getBytes(StandardCharsets.US_ASCII));
        String s64 = Base64.getUrlEncoder().withoutPadding().encodeToString(sig.sign());
        return input + "." + s64;
    }

    private static String b64UrlUnsigned(BigInteger bi) {
        byte[] raw = bi.toByteArray();
        if (raw.length > 1 && raw[0] == 0) {
            raw = Arrays.copyOfRange(raw, 1, raw.length);
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
    }

    private static Map<String, String> parseQuery(String qs) {
        Map<String, String> out = new LinkedHashMap<>();
        if (qs == null || qs.isBlank()) return out;
        for (String pair : qs.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                out.put(URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8),
                        URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8));
            }
        }
        return out;
    }
}
