package com.corp.mcp.service;

import com.corp.mcp.entity.IamAuthProvider;
import com.corp.mcp.entity.IamOidcState;
import com.corp.mcp.mapper.IamOidcStateMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigInteger;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.RSAPublicKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Zero-dependency OIDC Authorization Code + PKCE (S256) + JWKS RS256 verification engine.
 * State and one-time exchange tickets are persisted in MySQL (iam_oidc_state) for multi-instance consistency.
 */
@Service
public class OidcSsoService {
    public static final String TYPE_OIDC_STATE = "OIDC_STATE";
    public static final String TYPE_SSO_TICKET = "SSO_TICKET";
    private static final long STATE_TTL_SECONDS = 600L;
    private static final long TICKET_TTL_SECONDS = 60L;

    @FunctionalInterface
    public interface HttpTransport {
        SimpleHttpResponse send(String method, String url, Map<String, String> headers, String body) throws Exception;
    }

    public record SimpleHttpResponse(int statusCode, String body) {}

    private final IamOidcStateMapper stateMapper;
    private final CryptoService crypto;
    private final OutboundUrlGuard outboundUrlGuard;
    private final ObjectMapper objectMapper;
    private final HttpTransport httpTransport;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, IamOidcState> memoryFallbackStore = new ConcurrentHashMap<>();

    @Autowired
    public OidcSsoService(
            @Autowired(required = false) IamOidcStateMapper stateMapper,
            CryptoService crypto,
            @Autowired(required = false) OutboundUrlGuard outboundUrlGuard) {
        this(stateMapper, crypto, outboundUrlGuard, defaultHttpTransport());
    }

    public OidcSsoService(IamOidcStateMapper stateMapper,
                          CryptoService crypto,
                          OutboundUrlGuard outboundUrlGuard,
                          HttpTransport httpTransport) {
        this.stateMapper = stateMapper;
        this.crypto = crypto;
        this.outboundUrlGuard = outboundUrlGuard;
        this.objectMapper = new ObjectMapper();
        this.httpTransport = httpTransport != null ? httpTransport : defaultHttpTransport();
    }

    private static HttpTransport defaultHttpTransport() {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        return (method, url, headers, body) -> {
            HttpRequest.Builder rb = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(10));
            if (headers != null) {
                headers.forEach(rb::header);
            }
            if ("POST".equalsIgnoreCase(method)) {
                rb.POST(HttpRequest.BodyPublishers.ofString(body != null ? body : "", StandardCharsets.UTF_8));
            } else {
                rb.GET();
            }
            HttpResponse<String> resp = client.send(rb.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new SimpleHttpResponse(resp.statusCode(), resp.body());
        };
    }

    public record DiscoveryMetadata(
            String issuer,
            String authorizationEndpoint,
            String tokenEndpoint,
            String jwksUri,
            String userinfoEndpoint) {}

    public record AuthorizeResult(
            String authorizeUrl,
            String state,
            String nonce,
            String codeChallenge,
            String providerName,
            String protocol) {}

    public record OidcUserIdentity(
            String username,
            String name,
            String email,
            String orgCode,
            String subject,
            String redirectAfter) {}

    public static String computeS256Challenge(String codeVerifier) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] digest = sha256.digest(codeVerifier.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public DiscoveryMetadata discoverMetadata(String issuerUrl) {
        if (issuerUrl == null || issuerUrl.isBlank()) {
            throw new IllegalArgumentException("企业身份提供方缺少 Issuer / 发现地址");
        }
        String base = issuerUrl.trim();
        while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        String discoveryUrl = base.endsWith("/.well-known/openid-configuration")
                ? base : (base + "/.well-known/openid-configuration");
        guardUrl(discoveryUrl, "OIDC_DISCOVERY");

        try {
            SimpleHttpResponse resp = httpTransport.send("GET", discoveryUrl, Map.of("Accept", "application/json"), null);
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                throw new IllegalStateException("IdP 发现端点返回 HTTP " + resp.statusCode() + "（" + discoveryUrl + "）");
            }
            Map<String, Object> doc = objectMapper.readValue(resp.body(), new TypeReference<>() {});
            String issuer = str(doc.get("issuer"));
            String authz = str(doc.get("authorization_endpoint"));
            String token = str(doc.get("token_endpoint"));
            String jwks = str(doc.get("jwks_uri"));
            String userinfo = str(doc.get("userinfo_endpoint"));
            if (authz.isBlank() || token.isBlank() || jwks.isBlank()) {
                throw new IllegalStateException("IdP 发现文档缺少必要端点（authorization_endpoint / token_endpoint / jwks_uri）");
            }
            return new DiscoveryMetadata(issuer.isBlank() ? base : issuer, authz, token, jwks, userinfo);
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("无法连接企业 IdP 发现端点（" + discoveryUrl + "）：" + e.getMessage(), e);
        }
    }

    public AuthorizeResult buildAuthorizationRequest(IamAuthProvider provider,
                                                     String effectiveCallbackUrl,
                                                     String redirectAfter) {
        if (provider == null) throw new IllegalArgumentException("单点登录提供方不存在");
        if (provider.getClientId() == null || provider.getClientId().isBlank()) {
            throw new IllegalArgumentException("该单点登录连接尚未配置 Client ID");
        }
        if (effectiveCallbackUrl == null || effectiveCallbackUrl.isBlank()) {
            throw new IllegalArgumentException("该单点登录连接尚未配置回调地址（Redirect URI）");
        }
        DiscoveryMetadata meta = discoverMetadata(provider.getIssuerUrl());

        String state = "st_" + randomB64Url(24);
        String nonce = randomB64Url(20);
        String codeVerifier = randomB64Url(36);
        String codeChallenge = computeS256Challenge(codeVerifier);
        String safeRedirect = sanitizeRedirectPath(redirectAfter);

        IamOidcState st = new IamOidcState();
        st.setStateId(state);
        st.setRecordType(TYPE_OIDC_STATE);
        st.setProviderId(provider.getId());
        st.setCodeVerifier(codeVerifier);
        st.setNonce(nonce);
        st.setRedirectAfter(safeRedirect);
        st.setPayloadJson(effectiveCallbackUrl);
        st.setExpiresAt(Instant.now().getEpochSecond() + STATE_TTL_SECONDS);
        st.setConsumed(false);
        saveState(st);

        String sep = meta.authorizationEndpoint().contains("?") ? "&" : "?";
        String url = meta.authorizationEndpoint() + sep
                + "response_type=code"
                + "&client_id=" + enc(provider.getClientId().trim())
                + "&redirect_uri=" + enc(effectiveCallbackUrl)
                + "&scope=" + enc("openid profile email")
                + "&state=" + enc(state)
                + "&nonce=" + enc(nonce)
                + "&code_challenge=" + enc(codeChallenge)
                + "&code_challenge_method=S256";

        return new AuthorizeResult(url, state, nonce, codeChallenge, provider.getName(), provider.getProtocol());
    }

    public OidcUserIdentity handleCallback(IamAuthProvider provider,
                                           String code,
                                           String state,
                                           String fallbackCallbackUrl) {
        if (provider == null) throw new IllegalArgumentException("单点登录提供方不存在");
        if (code == null || code.isBlank() || state == null || state.isBlank()) {
            throw new IllegalArgumentException("OIDC 回调缺少授权码（code）或防伪状态（state）");
        }
        IamOidcState st = loadState(state);
        long nowSec = Instant.now().getEpochSecond();
        if (st == null || !TYPE_OIDC_STATE.equals(st.getRecordType())
                || Boolean.TRUE.equals(st.getConsumed())
                || st.getExpiresAt() == null || nowSec >= st.getExpiresAt()
                || !provider.getId().equals(st.getProviderId())) {
            throw new SecurityException("OIDC state 无效、已过期或已被重复使用（防 CSRF / 重放拦截）");
        }
        // Atomically consume state before calling upstream IdP
        st.setConsumed(true);
        updateState(st);

        String redirectUri = (st.getPayloadJson() != null && !st.getPayloadJson().isBlank())
                ? st.getPayloadJson() : fallbackCallbackUrl;
        DiscoveryMetadata meta = discoverMetadata(provider.getIssuerUrl());

        // Exchange authorization code + PKCE verifier at token_endpoint
        Map<String, Object> tokenResp = exchangeCodeForToken(meta.tokenEndpoint(), provider, code, redirectUri, st.getCodeVerifier());
        String idToken = str(tokenResp.get("id_token"));
        if (idToken.isBlank()) {
            throw new SecurityException("IdP 令牌响应缺少 id_token，无法完成身份验签");
        }
        String accessToken = str(tokenResp.get("access_token"));

        // Cryptographically verify RS256/384/512 signature via JWKS + iss/aud/exp/nonce claims
        Map<String, Object> claims = verifyIdToken(idToken, meta, provider.getClientId().trim(), st.getNonce());

        // Optionally enrich missing profile attributes from userinfo_endpoint
        if (!accessToken.isBlank() && !meta.userinfoEndpoint().isBlank()) {
            Map<String, Object> ui = fetchUserInfoBestEffort(meta.userinfoEndpoint(), accessToken);
            for (Map.Entry<String, Object> e : ui.entrySet()) {
                claims.putIfAbsent(e.getKey(), e.getValue());
            }
        }

        // Apply configured attribute mapping (username / name / email / orgCode)
        Map<String, String> mapping = parseAttrMapping(provider.getAttrMappingJson());
        String subject = str(claims.get("sub"));
        String username = firstNonBlank(
                str(claims.get(mapping.getOrDefault("username", "preferred_username"))),
                str(claims.get("preferred_username")),
                str(claims.get("email")),
                subject);
        String name = firstNonBlank(
                str(claims.get(mapping.getOrDefault("name", "name"))),
                str(claims.get("name")),
                username);
        String email = firstNonBlank(
                str(claims.get(mapping.getOrDefault("email", "email"))),
                str(claims.get("email")),
                "");
        String orgCode = firstNonBlank(
                str(claims.get(mapping.getOrDefault("orgCode", "dept_code"))),
                str(claims.get("dept_code")),
                "");

        if (username.isBlank()) {
            throw new SecurityException("无法从 IdP 令牌声明中解析用户账号标识");
        }
        return new OidcUserIdentity(username, name, email, orgCode, subject, sanitizeRedirectPath(st.getRedirectAfter()));
    }

    public String issueOneTimeTicket(String providerId, String sessionToken, String userId,
                                     boolean mustChangePassword, String redirectAfter) {
        String ticket = "tk_" + randomB64Url(24);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sessionToken", sessionToken);
        payload.put("userId", userId);
        payload.put("mustChangePassword", mustChangePassword);
        payload.put("redirect", sanitizeRedirectPath(redirectAfter));

        IamOidcState rec = new IamOidcState();
        rec.setStateId(ticket);
        rec.setRecordType(TYPE_SSO_TICKET);
        rec.setProviderId(providerId != null ? providerId : "");
        rec.setCodeVerifier("");
        rec.setNonce("");
        rec.setRedirectAfter(sanitizeRedirectPath(redirectAfter));
        try {
            rec.setPayloadJson(objectMapper.writeValueAsString(payload));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize SSO ticket payload", e);
        }
        rec.setExpiresAt(Instant.now().getEpochSecond() + TICKET_TTL_SECONDS);
        rec.setConsumed(false);
        saveState(rec);
        return ticket;
    }

    public Map<String, Object> consumeOneTimeTicket(String ticket) {
        if (ticket == null || ticket.isBlank()) return null;
        IamOidcState rec = loadState(ticket.trim());
        long nowSec = Instant.now().getEpochSecond();
        if (rec == null || !TYPE_SSO_TICKET.equals(rec.getRecordType())
                || Boolean.TRUE.equals(rec.getConsumed())
                || rec.getExpiresAt() == null || nowSec >= rec.getExpiresAt()) {
            return null;
        }
        rec.setConsumed(true);
        updateState(rec);
        try {
            return objectMapper.readValue(rec.getPayloadJson(), new TypeReference<>() {});
        } catch (Exception e) {
            return null;
        }
    }

    private Map<String, Object> exchangeCodeForToken(String tokenEndpoint, IamAuthProvider provider,
                                                     String code, String redirectUri, String codeVerifier) {
        guardUrl(tokenEndpoint, "OIDC_TOKEN");
        StringBuilder form = new StringBuilder();
        form.append("grant_type=authorization_code");
        form.append("&code=").append(enc(code));
        form.append("&redirect_uri=").append(enc(redirectUri));
        form.append("&client_id=").append(enc(provider.getClientId().trim()));
        form.append("&code_verifier=").append(enc(codeVerifier));
        if (provider.getClientSecretEnc() != null && !provider.getClientSecretEnc().isBlank()) {
            String plainSecret = crypto != null ? crypto.decryptSecret(provider.getClientSecretEnc()) : provider.getClientSecretEnc();
            if (plainSecret != null && !plainSecret.isBlank()) {
                form.append("&client_secret=").append(enc(plainSecret));
            }
        }
        try {
            SimpleHttpResponse resp = httpTransport.send("POST", tokenEndpoint,
                    Map.of("Content-Type", "application/x-www-form-urlencoded", "Accept", "application/json"),
                    form.toString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                throw new SecurityException("IdP 令牌换取失败（HTTP " + resp.statusCode() + "）");
            }
            return objectMapper.readValue(resp.body(), new TypeReference<>() {});
        } catch (SecurityException | IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new SecurityException("调用 IdP 令牌端点异常：" + e.getMessage(), e);
        }
    }

    private Map<String, Object> verifyIdToken(String idToken, DiscoveryMetadata meta,
                                              String expectedClientId, String expectedNonce) {
        String[] parts = idToken.split("\\.");
        if (parts.length != 3) {
            throw new SecurityException("无效的 OIDC id_token 格式");
        }
        try {
            Map<String, Object> header = objectMapper.readValue(
                    Base64.getUrlDecoder().decode(parts[0]), new TypeReference<>() {});
            Map<String, Object> claims = objectMapper.readValue(
                    Base64.getUrlDecoder().decode(parts[1]), new TypeReference<>() {});

            String alg = str(header.get("alg"));
            String jcaAlg = switch (alg) {
                case "RS256" -> "SHA256withRSA";
                case "RS384" -> "SHA384withRSA";
                case "RS512" -> "SHA512withRSA";
                default -> throw new SecurityException("不支持或存在安全风险的 id_token 签名算法：" + alg);
            };
            String kid = str(header.get("kid"));

            // Verify RSA signature against IdP JWKS public key
            PublicKey pubKey = resolveRsaKeyFromJwks(meta.jwksUri(), kid);
            Signature verifier = Signature.getInstance(jcaAlg);
            verifier.initVerify(pubKey);
            verifier.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
            byte[] sigBytes = Base64.getUrlDecoder().decode(parts[2]);
            if (!verifier.verify(sigBytes)) {
                throw new SecurityException("OIDC id_token JWKS 数字签名校验未通过");
            }

            // Verify exp (30s clock skew tolerance)
            long nowSec = Instant.now().getEpochSecond();
            long exp = claims.get("exp") instanceof Number n ? n.longValue() : 0L;
            if (exp <= 0L || nowSec > exp + 30L) {
                throw new SecurityException("OIDC id_token 已过期");
            }

            // Verify issuer
            String iss = trimTrailingSlash(str(claims.get("iss")));
            String expectedIss = trimTrailingSlash(meta.issuer());
            if (!expectedIss.equals(iss)) {
                throw new SecurityException("OIDC id_token 签发者（iss）不匹配");
            }

            // Verify audience contains clientId
            Object rawAud = claims.get("aud");
            boolean audOk = false;
            if (rawAud instanceof String s) {
                audOk = expectedClientId.equals(s);
            } else if (rawAud instanceof Collection<?> col) {
                for (Object item : col) {
                    if (expectedClientId.equals(String.valueOf(item))) { audOk = true; break; }
                }
            }
            if (!audOk) {
                throw new SecurityException("OIDC id_token 受众（aud）与当前 Client ID 不匹配");
            }

            // Verify nonce
            String tokenNonce = str(claims.get("nonce"));
            if (expectedNonce != null && !expectedNonce.isBlank() && !expectedNonce.equals(tokenNonce)) {
                throw new SecurityException("OIDC id_token nonce 不匹配（防重放拦截）");
            }
            return new LinkedHashMap<>(claims);
        } catch (SecurityException e) {
            throw e;
        } catch (Exception e) {
            throw new SecurityException("OIDC id_token 验签失败：" + e.getMessage(), e);
        }
    }

    private PublicKey resolveRsaKeyFromJwks(String jwksUri, String kid) {
        guardUrl(jwksUri, "OIDC_JWKS");
        try {
            SimpleHttpResponse resp = httpTransport.send("GET", jwksUri, Map.of("Accept", "application/json"), null);
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                throw new SecurityException("获取 IdP JWKS 公钥失败（HTTP " + resp.statusCode() + "）");
            }
            Map<String, Object> doc = objectMapper.readValue(resp.body(), new TypeReference<>() {});
            Object keysObj = doc.get("keys");
            if (!(keysObj instanceof List<?> keys) || keys.isEmpty()) {
                throw new SecurityException("IdP JWKS 未返回任何签名公钥");
            }
            Map<?, ?> matched = null;
            for (Object item : keys) {
                if (!(item instanceof Map<?, ?> k)) continue;
                if (!"RSA".equalsIgnoreCase(str(k.get("kty")))) continue;
                if (!kid.isBlank() && kid.equals(str(k.get("kid")))) {
                    matched = k;
                    break;
                }
                if (kid.isBlank() && matched == null) {
                    matched = k;
                }
            }
            if (matched == null) {
                throw new SecurityException("IdP JWKS 中未找到匹配的 RSA 公钥（kid=" + kid + "）");
            }
            byte[] nBytes = Base64.getUrlDecoder().decode(str(matched.get("n")));
            byte[] eBytes = Base64.getUrlDecoder().decode(str(matched.get("e")));
            RSAPublicKeySpec spec = new RSAPublicKeySpec(new BigInteger(1, nBytes), new BigInteger(1, eBytes));
            return KeyFactory.getInstance("RSA").generatePublic(spec);
        } catch (SecurityException e) {
            throw e;
        } catch (Exception e) {
            throw new SecurityException("解析 IdP JWKS 公钥异常：" + e.getMessage(), e);
        }
    }

    private Map<String, Object> fetchUserInfoBestEffort(String userinfoEndpoint, String accessToken) {
        try {
            guardUrl(userinfoEndpoint, "OIDC_USERINFO");
            SimpleHttpResponse resp = httpTransport.send("GET", userinfoEndpoint,
                    Map.of("Authorization", "Bearer " + accessToken, "Accept", "application/json"), null);
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                return objectMapper.readValue(resp.body(), new TypeReference<>() {});
            }
        } catch (Exception ignored) {}
        return Map.of();
    }

    private void guardUrl(String url, String opTag) {
        if (outboundUrlGuard != null) {
            OutboundUrlGuard.GuardResult gr = outboundUrlGuard.checkAndAudit(url, "oidc_sso", opTag);
            if (!gr.isAllowed()) {
                throw new SecurityException("出网安全拦截（" + gr.getBlockCategory() + "）：" + gr.getMessage());
            }
        }
    }

    private void saveState(IamOidcState st) {
        if (stateMapper != null) stateMapper.insert(st);
        else memoryFallbackStore.put(st.getStateId(), st);
    }

    private IamOidcState loadState(String stateId) {
        if (stateMapper != null) return stateMapper.selectById(stateId);
        return memoryFallbackStore.get(stateId);
    }

    private void updateState(IamOidcState st) {
        if (stateMapper != null) stateMapper.updateById(st);
        else memoryFallbackStore.put(st.getStateId(), st);
    }

    private Map<String, String> parseAttrMapping(String json) {
        Map<String, String> out = new LinkedHashMap<>();
        if (json != null && !json.isBlank()) {
            try {
                Map<String, Object> parsed = objectMapper.readValue(json, new TypeReference<>() {});
                for (Map.Entry<String, Object> e : parsed.entrySet()) {
                    if (e.getValue() != null && !String.valueOf(e.getValue()).isBlank()) {
                        out.put(e.getKey(), String.valueOf(e.getValue()).trim());
                    }
                }
            } catch (Exception ignored) {}
        }
        return out;
    }

    public static String sanitizeRedirectPath(String path) {
        if (path == null || path.isBlank()) return "/portal/mcp";
        String p = path.trim();
        if (p.startsWith("/") && !p.startsWith("//") && !p.startsWith("/login")) {
            return p.length() > 260 ? p.substring(0, 260) : p;
        }
        return "/portal/mcp";
    }

    private String randomB64Url(int numBytes) {
        byte[] b = new byte[numBytes];
        random.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    private static String enc(String v) {
        return URLEncoder.encode(v == null ? "" : v, StandardCharsets.UTF_8);
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    private static String trimTrailingSlash(String s) {
        String r = s == null ? "" : s.trim();
        while (r.endsWith("/")) r = r.substring(0, r.length() - 1);
        return r;
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return v;
        }
        return "";
    }
}
