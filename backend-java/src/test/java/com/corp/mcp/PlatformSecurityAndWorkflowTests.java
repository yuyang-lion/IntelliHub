package com.corp.mcp;

import com.corp.mcp.entity.IamSession;
import com.corp.mcp.mapper.IamSessionMapper;
import com.corp.mcp.service.BpmnWorkflowEngine;
import com.corp.mcp.service.CryptoService;
import com.corp.mcp.service.UserSessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;

class PlatformSecurityAndWorkflowTests {

    @Test
    void cryptoServiceHashesAndVerifiesPasswordsWithRandomSalt() {
        CryptoService crypto = new CryptoService();
        String hash1 = crypto.hashPassword("Corp@2026");
        String hash2 = crypto.hashPassword("Corp@2026");

        assertNotNull(hash1);
        assertTrue(crypto.isHashedPassword(hash1));
        assertNotEquals(hash1, hash2, "Random salt should produce different hashes");
        assertTrue(crypto.verifyPassword("Corp@2026", hash1));
        assertFalse(crypto.verifyPassword("WrongPwd123", hash1));
    }

    @Test
    void cryptoServiceEncryptsAndDecryptsApiKeysWithAesGcm() {
        CryptoService crypto = new CryptoService();
        String plain = "sk-live-secret-api-key-9876543210";
        String enc1 = crypto.encryptSecret(plain);
        String enc2 = crypto.encryptSecret(plain);

        assertTrue(crypto.isEncryptedSecret(enc1));
        assertNotEquals(enc1, enc2, "Random 12-byte IV should produce unique ciphertexts");
        assertEquals(plain, crypto.decryptSecret(enc1));
        assertEquals(enc1, crypto.encryptSecret(enc1), "Already encrypted secret should not be double-encrypted");
    }

    @Test
    void jwtSessionIssueVerifyTamperAndRevokeLifecycle() {
        Map<String, IamSession> store = new ConcurrentHashMap<>();
        IamSessionMapper mapper = (IamSessionMapper) Proxy.newProxyInstance(
                IamSessionMapper.class.getClassLoader(),
                new Class<?>[]{IamSessionMapper.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "insert" -> {
                        IamSession s = (IamSession) args[0];
                        store.put(s.getSessionId(), s);
                        yield 1;
                    }
                    case "selectById" -> store.get(String.valueOf(args[0]));
                    case "updateById" -> {
                        IamSession s = (IamSession) args[0];
                        store.put(s.getSessionId(), s);
                        yield 1;
                    }
                    default -> null;
                }
        );

        UserSessionContext ctx = new UserSessionContext(mapper, "unit-test-jwt-secret-key-2026", 3600);
        String jwt = ctx.issueToken("u_wangqiang", "王强", "PWD", "127.0.0.1", "JUnit5");
        assertNotNull(jwt);
        assertEquals(3, jwt.split("\\.").length, "Token must be standard 3-part JWT");

        assertEquals("u_wangqiang", ctx.resolveUserId(jwt));

        // Tampered signature must fail
        String tampered = jwt.substring(0, jwt.length() - 3) + "AAA";
        assertNull(ctx.resolveUserId(tampered));

        // Revoked token must immediately fail
        ctx.revokeToken(jwt);
        assertNull(ctx.resolveUserId(jwt));
    }

    @Test
    void standardSubscribeBpmnXmlContainsTwoApprovalStages() {
        String xml = BpmnWorkflowEngine.STANDARD_SUBSCRIBE_BPMN_XML;
        assertNotNull(xml);
        assertTrue(xml.contains("ORG_ADMIN"), "Stage 1 should route to ORG_ADMIN");
        assertTrue(xml.contains("TECH_REVIEWER"), "Stage 2 should route to TECH_REVIEWER");
    }

    @Test
    void bpmnEngineValidatesStandardXmlAndRejectsMalformedXml() {
        BpmnWorkflowEngine engine = new BpmnWorkflowEngine(
                null, null, null, null, null, null, new ObjectMapper());

        Map<String, Object> ok = engine.validateXml(BpmnWorkflowEngine.STANDARD_SUBSCRIBE_BPMN_XML, "GLOBAL");
        assertEquals(Boolean.TRUE, ok.get("valid"), "Standard BPMN XML should pass validation");

        Map<String, Object> bad = engine.validateXml("<definitions><process id=\"empty\"/></definitions>", "GLOBAL");
        assertEquals(Boolean.FALSE, bad.get("valid"), "Empty BPMN process without Start/End/UserTask must fail");
        assertFalse(((List<?>) bad.get("errors")).isEmpty());
    }

    @Test
    void cryptoServiceHandlesEmptyAndPlaintextSafely() {
        CryptoService crypto = new CryptoService();
        assertEquals("", crypto.encryptSecret(""));
        assertEquals("plain-unencrypted", crypto.decryptSecret("plain-unencrypted"));
        assertFalse(crypto.isHashedPassword("12345678"));
    }
}
