package com.corp.mcp;

import com.corp.mcp.entity.IamApp;
import com.corp.mcp.entity.NetDomain;
import com.corp.mcp.mapper.IamAppMapper;
import com.corp.mcp.mapper.NetDomainMapper;
import com.corp.mcp.service.IamMemoryStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for Platform Domain & X.509 TLS Certificate parsing, AES-256 key custody, and CRUD.
 */
class NetDomainCertTests {

    private static final String TEST_CERT_PEM = """
            -----BEGIN CERTIFICATE-----
            MIIDPzCCAiegAwIBAgIJAJCsNO6kSx1jMA0GCSqGSIb3DQEBCwUAMD8xIDAeBgNV
            BAMMF2NlcnQtdGVzdC5jb3JwLmludGVybmFsMRswGQYDVQQKDBJJbnRlbGxpSHVi
            IFRlc3QgQ0EwHhcNMjYxMjI2MDEwMjEzWhcNMjcxMjI2MDEwMjEzWjA/MSAwHgYD
            VQQDDBdjZXJ0LXRlc3QuY29ycC5pbnRlcm5hbDEbMBkGA1UECgwSSW50ZWxsaUh1
            YiBUZXN0IENBMIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAr8EM1OOA
            22v4/7NJjL4yQN//JMrZy/AZXvoQDJ6RuVZPqU65LtAraaygxSVN/JIpdilA/NdW
            B0iSTeaC+OBSBUr4CIomD/2HivJXcKH55Yh3fLEAq9k+caXI4EHVclxdB3G53qZ8
            6m8sr2XVY9NzU0aSsyE1BdTqS4dW6aSfSTDYXHiYv+MIzGPqASvjtEYuZEAYSVQn
            F+PL8vKoEovZXOyfI2HSjRsjBVgmEK3c+qPSswfhFNPN3SXGb09wVkn66+K0Ge7I
            r9MVgM0exBWrNWDjEqLY4n+B6VObhPuFoJtyT+bk1pwqMNIYQ7KlW1ba8IP8IIgf
            Jk3UmFaMa+ZQfwIDAQABoz4wPDA6BgNVHREEMzAxghZhcGktdGVzdC5jb3JwLmlu
            dGVybmFsghdjZXJ0LXRlc3QuY29ycC5pbnRlcm5hbDANBgkqhkiG9w0BAQsFAAOC
            AQEAIR2ngT6nhwFR+CWgCkWsWt/9XVa065A6b3NNLhWgO0z/XSvEmIMyYCd2ZCPA
            aiuyWoNeKy1Q/m9zSLeAc/sFCrtWggMBhYAFEbYHlgS4qIL6dhDM5Hsy1oo1lzXg
            88NYEMJao2YLTSHGcjmFXulG0jm2AvR74ES0XUIKKamEyfMdD+9UWEfuUyR8N9ma
            vd7psFrMqGAWbE1peyBkeuMQ5GU9p+OGKDFt960Pu929FvcqTbmmwjh/Z5jkqPOt
            uU2YIPx1DVL2DEp/jlqNZ/5vznCAnw9L77kOS+RKaV5BQAjn9XQ/BIb+a60p8KrL
            TIEFba4O3Ggekk2VzoI8u8mt2g==
            -----END CERTIFICATE-----
            """;

    private Map<String, NetDomain> domainStore;
    private IamMemoryStore store;

    @BeforeEach
    void setUp() {
        domainStore = new LinkedHashMap<>();
        NetDomainMapper domainMapper = (NetDomainMapper) Proxy.newProxyInstance(
                NetDomainMapper.class.getClassLoader(),
                new Class<?>[]{NetDomainMapper.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "selectList" -> new ArrayList<>(domainStore.values());
                    case "selectById" -> domainStore.get(String.valueOf(args[0]));
                    case "insert" -> {
                        NetDomain d = (NetDomain) args[0];
                        domainStore.put(d.getId(), d);
                        yield 1;
                    }
                    case "updateById" -> {
                        NetDomain d = (NetDomain) args[0];
                        domainStore.put(d.getId(), d);
                        yield 1;
                    }
                    case "deleteById" -> domainStore.remove(String.valueOf(args[0])) != null ? 1 : 0;
                    default -> null;
                }
        );
        IamAppMapper appMapper = (IamAppMapper) Proxy.newProxyInstance(
                IamAppMapper.class.getClassLoader(),
                new Class<?>[]{IamAppMapper.class},
                (proxy, method, args) -> {
                    if ("selectById".equals(method.getName())) {
                        IamApp a = new IamApp();
                        a.setAppCode("00601001");
                        a.setAppName("能力交付中心");
                        return a;
                    }
                    return List.of();
                }
        );
        store = new IamMemoryStore(
                null, null, appMapper, null, null, null, null, null, null, null,
                domainMapper, null, null, null, null
        );
    }

    @Test
    void parsesValidX509CertificateWithSanAlgoAndExpiry() {
        Map<String, Object> parsed = store.parseX509Certificate(TEST_CERT_PEM);
        assertEquals("api-test.corp.internal", parsed.get("domain"));
        assertEquals("cert-test.corp.internal", parsed.get("cn"));
        assertEquals("RSA-2048", parsed.get("algo"));
        assertEquals("2027-12-26", parsed.get("expireAt"));
        assertEquals("cert-test.corp.internal", parsed.get("issuer"));
        assertTrue(((Number) parsed.get("daysLeft")).intValue() > 300);
    }

    @Test
    void rejectsInvalidOrBlankCertificatePem() {
        assertThrows(IllegalArgumentException.class, () -> store.parseX509Certificate(""));
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> store.parseX509Certificate("NOT A CERTIFICATE"));
        assertTrue(ex.getMessage().contains("无法解析证书文件"));
    }

    @Test
    void savesCustomPemDomainEncryptsPrivateKeyAndNeverLeaksPlaintext() {
        String rawSecretKey = "-----BEGIN PRIVATE KEY-----\nDUMMY-TEST-PRIVATE-KEY-CONTENT\n-----END PRIVATE KEY-----";
        Map<String, Object> saved = store.saveDomain(null, Map.of(
                "certMode", "CUSTOM_PEM",
                "certPem", TEST_CERT_PEM,
                "privateKeyPem", rawSecretKey,
                "appCode", "00601001",
                "ip", "10.248.51.200:8443"
        ));

        assertEquals("api-test.corp.internal", saved.get("domain"));
        assertEquals("RSA-2048", saved.get("algo"));
        assertEquals("2027-12-26", saved.get("expireAt"));
        assertEquals(true, saved.get("hasCertPem"));
        assertEquals(true, saved.get("hasPrivateKey"));
        assertFalse(saved.containsKey("privateKeyEnc"));
        assertFalse(saved.containsKey("privateKeyPem"));
        assertFalse(saved.toString().contains("DUMMY-TEST-PRIVATE-KEY-CONTENT"));

        // Verify stored entity has encrypted private key, not plaintext
        NetDomain stored = store.findDomain(String.valueOf(saved.get("id")));
        assertNotNull(stored);
        assertNotNull(stored.getPrivateKeyEnc());
        assertNotEquals(rawSecretKey, stored.getPrivateKeyEnc());
        assertFalse(stored.getPrivateKeyEnc().contains("DUMMY-TEST-PRIVATE-KEY-CONTENT"));

        // Verify platform wildcard mode & delete
        Map<String, Object> wc = store.saveDomain(null, Map.of(
                "certMode", "PLATFORM_WILDCARD",
                "domain", "crm-00601001.app.corp.internal",
                "appCode", "00601001",
                "ip", "10.248.51.129:8443"
        ));
        assertEquals("PLATFORM_WILDCARD", wc.get("certMode"));
        assertEquals(false, wc.get("hasPrivateKey"));
        assertTrue(store.deleteDomain(String.valueOf(saved.get("id"))));
        assertNull(store.findDomain(String.valueOf(saved.get("id"))));
    }
}
