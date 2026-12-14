package com.corp.mcp;

import com.corp.mcp.config.AuthSessionFilter;
import com.corp.mcp.config.I18nConfig;
import com.corp.mcp.entity.IamSession;
import com.corp.mcp.mapper.IamSessionMapper;
import com.corp.mcp.service.I18nService;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.UserSessionContext;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class AuthSessionFilterTests {
    private Map<String, IamSession> sessionStore;
    private UserSessionContext sessionContext;
    private I18nService i18n;

    @BeforeEach
    void setUp() {
        sessionStore = new ConcurrentHashMap<>();
        IamSessionMapper mapper = (IamSessionMapper) Proxy.newProxyInstance(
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
        sessionContext = new UserSessionContext(mapper, "filter-unit-test-jwt-secret-2026", 3600);
        i18n = new I18nService(new I18nConfig().messageSource());
    }

    @Test
    void allowsPublicAndGatewayPathsWithoutJwt() throws Exception {
        AuthSessionFilter filter = new AuthSessionFilter(sessionContext, stubIam(List.of()), i18n);
        for (String uri : List.of("/api/v1/health", "/api/v1/auth/login", "/mcp/v1/M0060100021", "/portal/mcp")) {
            MockHttpServletRequest req = new MockHttpServletRequest("GET", uri);
            MockHttpServletResponse res = new MockHttpServletResponse();
            AtomicBoolean passed = new AtomicBoolean(false);
            FilterChain chain = (r, s) -> passed.set(true);
            filter.doFilter(req, res, chain);
            assertTrue(passed.get(), "Public path should pass through: " + uri);
        }
    }

    @Test
    void rejectsUnauthenticatedApiWithLocalized401() throws Exception {
        AuthSessionFilter filter = new AuthSessionFilter(sessionContext, stubIam(List.of()), i18n);
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/bootstrap");
        req.addHeader("Accept-Language", "de-DE");
        MockHttpServletResponse res = new MockHttpServletResponse();
        AtomicBoolean passed = new AtomicBoolean(false);

        filter.doFilter(req, res, (r, s) -> passed.set(true));

        assertFalse(passed.get());
        assertEquals(401, res.getStatus());
        assertTrue(res.getContentAsString().contains("Sitzung abgelaufen"), "Should localize 401 message in German");
    }

    @Test
    void lockedAccountIsBlockedAndSessionRevokedImmediately() throws Exception {
        Map<String, Object> lockedUser = Map.of(
                "userId", "u_locked",
                "name", "Locked User",
                "status", "LOCKED",
                "roles", List.of("CONSUMER")
        );
        AuthSessionFilter filter = new AuthSessionFilter(sessionContext, stubIam(List.of(lockedUser)), i18n);
        String jwt = sessionContext.issueToken("u_locked", "Locked User", "PWD", "127.0.0.1", "JUnit5");
        assertNotNull(sessionContext.resolveUserId(jwt));

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/auth/me");
        req.addHeader("Authorization", "Bearer " + jwt);
        req.addHeader("Accept-Language", "en-US");
        MockHttpServletResponse res = new MockHttpServletResponse();

        filter.doFilter(req, res, (r, s) -> fail("Locked user must not reach controller"));

        assertEquals(401, res.getStatus());
        assertTrue(res.getContentAsString().contains("locked or closed"));
        assertNull(sessionContext.resolveUserId(jwt), "Locked user's JWT session must be revoked");
    }

    private IamMemoryStore stubIam(List<Map<String, Object>> users) {
        return new IamMemoryStore(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null) {
            @Override
            public List<Map<String, Object>> listUsers() {
                return users;
            }
        };
    }
}
