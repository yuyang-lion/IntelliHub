package com.corp.mcp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.corp.mcp.entity.IamSession;
import com.corp.mcp.mapper.IamSessionMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Stateless HS256 JWT + MySQL iam_session revocation/persistence context.
 * Survives backend restarts and immediately honors session revocation/logout/kick.
 */
@Service
public class UserSessionContext {
    private static final DateTimeFormatter DT_MIN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String JWT_HEADER_B64 = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));

    private static final ThreadLocal<Map<String, Object>> CURRENT_USER = new ThreadLocal<>();
    private static final ThreadLocal<String> CURRENT_TOKEN = new ThreadLocal<>();
    private static final ThreadLocal<String> CURRENT_JTI = new ThreadLocal<>();

    private final IamSessionMapper sessionMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final byte[] hmacSecret;
    private final long jwtTtlSeconds;

    public UserSessionContext(
            IamSessionMapper sessionMapper,
            @Value("${app.jwt-secret:mcp-platform-local-dev-jwt-hs256-secret-key-v1}") String jwtSecret,
            @Value("${app.jwt-ttl-seconds:86400}") long jwtTtlSeconds) {
        this.sessionMapper = sessionMapper;
        this.hmacSecret = jwtSecret.getBytes(StandardCharsets.UTF_8);
        this.jwtTtlSeconds = jwtTtlSeconds > 0 ? jwtTtlSeconds : 86400;
    }

    public String issueToken(String userId) {
        return issueToken(userId, userId, "JWT", "127.0.0.1", "Web Client");
    }

    public String issueToken(String userId, String userName, String loginType, String ip, String device) {
        return issueToken(userId, userName, loginType, ip, device, this.jwtTtlSeconds);
    }

    public String issueToken(String userId, String userName, String loginType, String ip, String device, long ttlSeconds) {
        String jti = "ses_jwt_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        long effectiveTtl = ttlSeconds > 0 ? ttlSeconds : this.jwtTtlSeconds;
        long nowSec = Instant.now().getEpochSecond();
        long expSec = nowSec + effectiveTtl;

        IamSession session = new IamSession();
        session.setSessionId(jti);
        session.setUserId(userId);
        session.setUserName(userName != null && !userName.isBlank() ? userName : userId);
        session.setLoginType(loginType != null && !loginType.isBlank() ? loginType : "JWT");
        session.setIp(ip != null && !ip.isBlank() ? ip : "127.0.0.1");
        session.setDevice(device != null && !device.isBlank() ? device : "Web Browser");
        session.setLastActiveAt(LocalDateTime.now().format(DT_MIN));
        session.setExpiresAt(expSec);
        session.setRevoked(false);
        sessionMapper.insert(session);

        return signJwt(userId, jti, nowSec, expSec);
    }

    private String signJwt(String sub, String jti, long iat, long exp) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("sub", sub);
            payload.put("jti", jti);
            payload.put("iat", iat);
            payload.put("exp", exp);
            String payloadB64 = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(objectMapper.writeValueAsBytes(payload));
            String signingInput = JWT_HEADER_B64 + "." + payloadB64;
            String sigB64 = hmacSha256B64Url(signingInput);
            return signingInput + "." + sigB64;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to sign JWT", e);
        }
    }

    public record VerifiedToken(String userId, String jti, long iat, long exp) {}

    public VerifiedToken verifyToken(String token) {
        if (token == null || token.isBlank()) return null;
        String[] parts = token.split("\\.");
        if (parts.length != 3) return null;
        try {
            String signingInput = parts[0] + "." + parts[1];
            String expectedSig = hmacSha256B64Url(signingInput);
            if (!MessageDigest.isEqual(
                    expectedSig.getBytes(StandardCharsets.UTF_8),
                    parts[2].getBytes(StandardCharsets.UTF_8))) {
                return null;
            }
            byte[] payloadBytes = Base64.getUrlDecoder().decode(parts[1]);
            Map<String, Object> claims = objectMapper.readValue(payloadBytes, new TypeReference<>() {});
            String sub = claims.get("sub") != null ? String.valueOf(claims.get("sub")) : null;
            String jti = claims.get("jti") != null ? String.valueOf(claims.get("jti")) : null;
            long iat = claims.get("iat") instanceof Number n ? n.longValue() : 0L;
            long exp = claims.get("exp") instanceof Number n ? n.longValue() : 0L;
            long nowSec = Instant.now().getEpochSecond();
            if (sub == null || sub.isBlank() || jti == null || jti.isBlank()) return null;
            if (nowSec >= exp) return null;

            IamSession session = sessionMapper.selectById(jti);
            if (session == null || Boolean.TRUE.equals(session.getRevoked())) {
                return null;
            }
            if (session.getExpiresAt() != null && nowSec >= session.getExpiresAt()) {
                session.setRevoked(true);
                sessionMapper.updateById(session);
                return null;
            }
            return new VerifiedToken(sub, jti, iat, exp);
        } catch (Exception e) {
            return null;
        }
    }

    public String resolveUserId(String token) {
        VerifiedToken vt = verifyToken(token);
        return vt != null ? vt.userId() : null;
    }

    public void revokeToken(String token) {
        VerifiedToken vt = verifyToken(token);
        if (vt != null) {
            revokeByJti(vt.jti());
        }
    }

    public void revokeCurrentSession() {
        String jti = CURRENT_JTI.get();
        if (jti != null && !jti.isBlank()) {
            revokeByJti(jti);
        }
    }

    public void revokeByJti(String jti) {
        if (jti == null || jti.isBlank()) return;
        IamSession s = sessionMapper.selectById(jti);
        if (s != null && !Boolean.TRUE.equals(s.getRevoked())) {
            s.setRevoked(true);
            sessionMapper.updateById(s);
        }
    }

    public void revokeUserTokens(String userId) {
        if (userId == null || userId.isBlank() || sessionMapper == null) return;
        List<IamSession> list = sessionMapper.selectList(
                new LambdaQueryWrapper<IamSession>()
                        .eq(IamSession::getUserId, userId)
                        .eq(IamSession::getRevoked, false));
        if (list == null) return;
        for (IamSession s : list) {
            s.setRevoked(true);
            sessionMapper.updateById(s);
        }
    }

    public void setRequestContext(String token, String jti, Map<String, Object> user) {
        CURRENT_TOKEN.set(token);
        CURRENT_JTI.set(jti);
        CURRENT_USER.set(user);
    }

    public void setRequestContext(String token, Map<String, Object> user) {
        setRequestContext(token, null, user);
    }

    public String getRequestToken() {
        return CURRENT_TOKEN.get();
    }

    public String getRequestJti() {
        return CURRENT_JTI.get();
    }

    public Map<String, Object> getCurrentUser(Map<String, Object> fallback) {
        Map<String, Object> u = CURRENT_USER.get();
        return u != null ? u : fallback;
    }

    public void clear() {
        CURRENT_USER.remove();
        CURRENT_TOKEN.remove();
        CURRENT_JTI.remove();
    }

    public String getCurrentUserId(IamMemoryStore iam) {
        return String.valueOf(getCurrentUser(iam.currentUser).get("userId"));
    }

    public String getCurrentUserName(IamMemoryStore iam) {
        return String.valueOf(getCurrentUser(iam.currentUser).get("name"));
    }

    @SuppressWarnings("unchecked")
    public Set<String> getCurrentUserRoles(IamMemoryStore iam) {
        Object r = getCurrentUser(iam.currentUser).get("roles");
        if (r instanceof Collection<?> col) {
            Set<String> s = new HashSet<>();
            for (Object item : col) s.add(String.valueOf(item));
            return s;
        }
        return Set.of();
    }

    public boolean hasAnyRole(IamMemoryStore iam, String... allowedRoles) {
        Set<String> roles = getCurrentUserRoles(iam);
        for (String r : allowedRoles) {
            if (roles.contains(r)) return true;
        }
        return false;
    }

    public boolean isReadOnlyAuditorOnly(IamMemoryStore iam) {
        Set<String> roles = getCurrentUserRoles(iam);
        if (!roles.contains("SECURITY_AUDITOR")) return false;
        for (String r : roles) {
            if (!"SECURITY_AUDITOR".equals(r) && !"CONSUMER".equals(r)) {
                return false;
            }
        }
        return true;
    }

    public boolean hasPermission(IamMemoryStore iam, String... requiredPermCodes) {
        Set<String> roles = getCurrentUserRoles(iam);
        if (roles.contains("PLATFORM_ADMIN")) return true;
        if (requiredPermCodes == null || requiredPermCodes.length == 0) return false;
        List<String> resolved = iam.resolveUserPermissions(new ArrayList<>(roles));
        for (String req : requiredPermCodes) {
            if (resolved.contains(req)) return true;
        }
        return false;
    }

    public boolean hasWritePermission(IamMemoryStore iam, String... requiredPermCodes) {
        if (isReadOnlyAuditorOnly(iam)) return false;
        return hasPermission(iam, requiredPermCodes);
    }

    public boolean hasAnyConsolePermission(IamMemoryStore iam) {
        return hasPermission(iam, "I01", "I02", "I03", "I04", "C01", "C02", "C03", "C05", "C06", "C07", "C08", "C09", "C10", "C11", "C12", "C13");
    }

    public boolean isFullDataScope(IamMemoryStore iam) {
        Set<String> roles = getCurrentUserRoles(iam);
        return "ALL".equalsIgnoreCase(iam.resolveUserDataScope(new ArrayList<>(roles)));
    }

    public Set<String> getAllowedOrgCodes(IamMemoryStore iam) {
        if (isFullDataScope(iam)) return Set.of();
        Map<String, Object> u = getCurrentUser(iam.currentUser);
        String orgCode = u.get("orgCode") != null ? String.valueOf(u.get("orgCode")) : "";
        if (orgCode.isBlank() && u.get("orgId") != null) {
            orgCode = String.valueOf(u.get("orgId"));
        }
        return iam.resolveAllowedOrgIds(orgCode);
    }

    public boolean matchesDataScope(IamMemoryStore iam, String orgIdOrCode, String orgName) {
        if (isFullDataScope(iam)) return true;
        Set<String> allowed = getAllowedOrgCodes(iam);
        if (allowed.isEmpty()) return true;
        if (orgIdOrCode != null && !orgIdOrCode.isBlank() && allowed.contains(orgIdOrCode)) {
            return true;
        }
        if (orgName != null && !orgName.isBlank()) {
            for (String code : allowed) {
                if (!code.isBlank() && orgName.startsWith(code)) return true;
            }
        }
        return false;
    }

    private String hmacSha256B64Url(String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(hmacSecret, "HmacSHA256"));
        byte[] raw = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
    }
}
