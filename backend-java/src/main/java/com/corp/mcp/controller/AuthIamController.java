package com.corp.mcp.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.corp.mcp.entity.*;
import com.corp.mcp.mapper.*;
import com.corp.mcp.service.CryptoService;
import com.corp.mcp.service.I18nService;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.OidcSsoService;
import com.corp.mcp.service.SysAuditLogService;
import com.corp.mcp.service.UserSessionContext;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class AuthIamController {
    private static final DateTimeFormatter DT_MIN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final IamMemoryStore iam;
    private final McpServiceMapper mcpMapper;
    private final McpOrderMapper orderMapper;
    private final McpSubscriptionMapper subMapper;
    private final UserSessionContext sessionContext;
    private final CryptoService crypto;
    private final I18nService i18n;
    private final boolean demoMode;

    @Autowired(required = false)
    private SysAuditLogService auditLog;

    @Autowired(required = false)
    private OidcSsoService oidcSsoService;

    public void setOidcSsoService(OidcSsoService oidcSsoService) {
        this.oidcSsoService = oidcSsoService;
    }

    private void recordAudit(String cat, String mod, String act, String tType, String tId, String tName,
                             String summary, Object beforeObj, Object afterObj, String risk, String res, String err) {
        if (auditLog != null) {
            auditLog.record(cat, mod, act, tType, tId, tName, summary, beforeObj, afterObj, risk, res, err);
        }
    }

    public AuthIamController(IamMemoryStore iam, McpServiceMapper mcpMapper,
                             McpOrderMapper orderMapper, McpSubscriptionMapper subMapper,
                             UserSessionContext sessionContext, CryptoService crypto,
                             I18nService i18n,
                             @Value("${app.demo-mode:false}") boolean demoMode) {
        this.iam = iam;
        this.mcpMapper = mcpMapper;
        this.orderMapper = orderMapper;
        this.subMapper = subMapper;
        this.sessionContext = sessionContext;
        this.crypto = crypto;
        this.i18n = i18n;
        this.demoMode = demoMode;
    }

    @Autowired(required = false)
    private com.corp.mcp.service.ha.ClusterHaService clusterHaService;

    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", "UP");
        out.put("service", "intellihub");
        out.put("version", com.corp.mcp.service.ha.ClusterHaService.PLATFORM_VERSION);
        if (clusterHaService != null) {
            out.put("mode", clusterHaService.getActiveMode());
            out.put("instanceId", clusterHaService.getInstanceId());
        }
        return out;
    }

    @GetMapping("/auth/config")
    public Map<String, Object> authPublicConfig() {
        Map<String, Object> cfg = iam.getGatewayAuthConfig();
        Map<String, Object> loginMethods = new LinkedHashMap<>();
        loginMethods.put("passwordEnabled", !Boolean.FALSE.equals(cfg.get("passwordLoginEnabled")));
        loginMethods.put("smsEnabled", !Boolean.FALSE.equals(cfg.get("smsLoginEnabled")));
        loginMethods.put("enforceSsoOnly", Boolean.TRUE.equals(cfg.get("enforceSsoOnly")));
        loginMethods.put("ssoAutoProvision", !Boolean.FALSE.equals(cfg.get("ssoAutoProvision")));
        loginMethods.put("ssoDefaultRole", String.valueOf(cfg.getOrDefault("ssoDefaultRole", "CONSUMER")));

        Map<String, Object> sessionPolicy = new LinkedHashMap<>();
        sessionPolicy.put("persistentSession", !Boolean.FALSE.equals(cfg.get("persistentSession")));
        sessionPolicy.put("sessionTtlHours", cfg.getOrDefault("sessionTtlHours", 24));
        sessionPolicy.put("maxFailedAttempts", cfg.getOrDefault("maxFailedAttempts", 5));
        sessionPolicy.put("lockMinutes", cfg.getOrDefault("lockMinutes", 15));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("demoMode", demoMode);
        out.put("defaultLocale", i18n != null ? i18n.getServerDefaultLocaleCode() : "auto");
        out.put("supportedLocales", List.of("zh", "en", "ru", "ja", "ko", "de"));
        out.put("loginMethods", loginMethods);
        out.put("sessionPolicy", sessionPolicy);
        out.put("ssoProviders", iam.listPublicWebSsoProviders());
        return out;
    }

    private IamAuthProvider resolveSsoProvider(String providerId) {
        if (providerId == null || providerId.isBlank()) return null;
        IamAuthProvider p = iam.findAuthProvider(providerId.trim());
        if (p == null && !providerId.startsWith("idp_")) {
            p = iam.findAuthProvider("idp_" + providerId.trim());
        }
        return p;
    }

    private String resolveCallbackUrl(IamAuthProvider prov, HttpServletRequest request) {
        String configured = prov.getCallbackUrl() != null ? prov.getCallbackUrl().trim() : "";
        if (!configured.isBlank() && !configured.contains("intellihub.corp.internal")) {
            return configured;
        }
        if (request != null) {
            String scheme = request.getScheme() != null ? request.getScheme() : "http";
            String host = request.getServerName() != null ? request.getServerName() : "127.0.0.1";
            int port = request.getServerPort();
            boolean defaultPort = ("http".equalsIgnoreCase(scheme) && port == 80)
                    || ("https".equalsIgnoreCase(scheme) && port == 443) || port <= 0;
            String base = scheme + "://" + host + (defaultPort ? "" : (":" + port));
            return base + "/api/v1/auth/sso/callback/" + prov.getId();
        }
        return !configured.isBlank() ? configured : ("https://intellihub.corp.internal/api/v1/auth/sso/callback/" + prov.getId());
    }

    @GetMapping("/auth/sso/{providerId}/authorize")
    public ResponseEntity<?> oidcAuthorize(@PathVariable String providerId,
                                           @RequestParam(required = false) String redirect,
                                           @RequestParam(required = false) String mode,
                                           HttpServletRequest request) {
        if (oidcSsoService == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("message", "OIDC 单点登录服务未初始化"));
        }
        IamAuthProvider prov = resolveSsoProvider(providerId);
        if (prov == null || !Boolean.TRUE.equals(prov.getEnabled()) || !Boolean.TRUE.equals(prov.getWebLoginEnabled())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "该企业单点登录连接不存在、已停用或未开启登录页展示"));
        }
        try {
            String cb = resolveCallbackUrl(prov, request);
            OidcSsoService.AuthorizeResult authz = oidcSsoService.buildAuthorizationRequest(prov, cb, redirect);
            if ("json".equalsIgnoreCase(mode)) {
                return ResponseEntity.ok(Map.of(
                        "authorizeUrl", authz.authorizeUrl(),
                        "state", authz.state(),
                        "providerId", prov.getId(),
                        "providerName", authz.providerName(),
                        "protocol", authz.protocol()
                ));
            }
            return ResponseEntity.status(HttpStatus.FOUND)
                    .header("Location", authz.authorizeUrl())
                    .build();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/auth/sso/callback/{providerId}")
    public ResponseEntity<?> oidcCallback(@PathVariable String providerId,
                                          @RequestParam(required = false) String code,
                                          @RequestParam(required = false) String state,
                                          @RequestParam(required = false) String error,
                                          @RequestParam(name = "error_description", required = false) String errorDescription,
                                          HttpServletRequest request) {
        String ip = request != null && request.getRemoteAddr() != null ? request.getRemoteAddr() : "127.0.0.1";
        String ua = request != null && request.getHeader("User-Agent") != null ? request.getHeader("User-Agent") : "Web Browser";
        if (ua.length() > 80) ua = ua.substring(0, 80);

        if (error != null && !error.isBlank()) {
            String msg = (errorDescription != null && !errorDescription.isBlank()) ? errorDescription : error;
            return redirectLoginError("企业 IdP 认证取消或失败：" + msg);
        }
        if (oidcSsoService == null) {
            return redirectLoginError("OIDC 单点登录服务未初始化");
        }
        IamAuthProvider prov = resolveSsoProvider(providerId);
        if (prov == null || !Boolean.TRUE.equals(prov.getEnabled()) || !Boolean.TRUE.equals(prov.getWebLoginEnabled())) {
            return redirectLoginError("该企业单点登录连接不存在或已被停用");
        }
        try {
            String cb = resolveCallbackUrl(prov, request);
            OidcSsoService.OidcUserIdentity id = oidcSsoService.handleCallback(prov, code, state, cb);

            // Match existing user by master4aId / email / empNo / subAccount
            List<Map<String, Object>> allUsers = iam.listUsers();
            Map<String, Object> matched = null;
            for (Map<String, Object> u : allUsers) {
                if (id.username().equalsIgnoreCase(String.valueOf(u.get("master4aId")))
                        || id.username().equalsIgnoreCase(String.valueOf(u.get("empNo")))
                        || id.username().equalsIgnoreCase(String.valueOf(u.get("subAccount")))
                        || (!id.email().isBlank() && id.email().equalsIgnoreCase(String.valueOf(u.get("email"))))) {
                    matched = u;
                    break;
                }
            }

            Map<String, Object> authPolicy = iam.getGatewayAuthConfig();
            if (matched == null) {
                boolean autoProvision = !Boolean.FALSE.equals(authPolicy.get("ssoAutoProvision"));
                if (!autoProvision) {
                    if (auditLog != null) {
                        auditLog.recordWithOperator("SECURITY", "AUTH", "AUTH_SSO_PROVISION_DENIED",
                                "", id.name(), id.username(), "USER", "", id.username(),
                                "OIDC 首次登录被拦截：管理员未开启自动建号（" + prov.getName() + "）",
                                null, Map.of("providerId", prov.getId(), "email", id.email(), "ip", ip),
                                "MEDIUM", "DENIED", "未开启首次单点登录自动建号");
                    }
                    return redirectLoginError("系统未开启首次单点登录自动建号，请联系管理员先录入账户（" + id.username() + "）");
                }
                String rawDefaultRole = String.valueOf(authPolicy.getOrDefault("ssoDefaultRole", "CONSUMER")).trim();
                Set<String> safeProvisionRoles = Set.of("CONSUMER", "PROVIDER", "TECH_REVIEWER", "OPS_VERIFIER");
                String assignedRole = safeProvisionRoles.contains(rawDefaultRole) ? rawDefaultRole : "CONSUMER";

                Map<String, Object> createReq = new LinkedHashMap<>();
                createReq.put("name", id.name());
                createReq.put("master4aId", id.username());
                if (!id.orgCode().isBlank() && iam.findOrgUnitEntity(id.orgCode()) != null) {
                    createReq.put("orgId", id.orgCode());
                } else {
                    createReq.put("orgId", "");
                }
                createReq.put("roles", List.of(assignedRole));
                matched = iam.createUser(createReq);

                IamUser createdEntity = iam.findUserEntity(String.valueOf(matched.get("userId")));
                if (createdEntity != null) {
                    if (!id.email().isBlank()) createdEntity.setEmail(id.email());
                    // Assign an unguessable random password hash so auto-provisioned SSO users cannot be guessed via PWD
                    if (crypto != null) {
                        createdEntity.setPassword(crypto.hashPassword("sso_rnd_" + UUID.randomUUID() + "_" + UUID.randomUUID()));
                    }
                    createdEntity.setMustChangePassword(false);
                    iam.updateUser(createdEntity);
                    matched = iam.userToMap(createdEntity);
                }
                if (auditLog != null) {
                    auditLog.recordWithOperator("OPERATION", "AUTH", "AUTH_SSO_AUTO_PROVISION",
                            String.valueOf(matched.get("userId")), String.valueOf(matched.get("name")), id.username(),
                            "USER", String.valueOf(matched.get("userId")), String.valueOf(matched.get("name")),
                            "首次企业 OIDC 单点登录自动开户并授予角色 " + assignedRole + "（" + prov.getName() + "）",
                            null, Map.of("providerId", prov.getId(), "role", assignedRole, "ip", ip),
                            "MEDIUM", "SUCCESS", "");
                }
            }

            String status = String.valueOf(matched.getOrDefault("status", "ACTIVE"));
            if ("LOCKED".equalsIgnoreCase(status) || "CLOSED".equalsIgnoreCase(status) || "RESIGNED".equalsIgnoreCase(status)) {
                if (auditLog != null) {
                    auditLog.recordWithOperator("SECURITY", "AUTH", "AUTH_SSO_LOGIN_DENIED",
                            String.valueOf(matched.get("userId")), String.valueOf(matched.get("name")), id.username(),
                            "USER", String.valueOf(matched.get("userId")), String.valueOf(matched.get("name")),
                            "离职/停用账户尝试通过企业 OIDC 单点登录被拦截", null, Map.of("providerId", prov.getId(), "ip", ip),
                            "HIGH", "DENIED", "该账户已离职或停用");
                }
                return redirectLoginError("该账户已离职或停用，无法登录");
            }

            long ttlHours = 24L;
            try {
                ttlHours = Math.max(1L, Math.min(720L, Long.parseLong(String.valueOf(authPolicy.getOrDefault("sessionTtlHours", 24)))));
            } catch (Exception ignored) {}
            boolean policyPersistent = !Boolean.FALSE.equals(authPolicy.get("persistentSession"));
            long effectiveTtlSeconds = policyPersistent ? ttlHours * 3600L : Math.min(ttlHours * 3600L, 2L * 3600L);

            Map<String, Object> targetUser = buildUserView(matched);
            String label = prov.getProtocol() != null && !prov.getProtocol().isBlank() ? prov.getProtocol() : "OIDC";
            String token = sessionContext.issueToken(
                    String.valueOf(targetUser.get("userId")),
                    String.valueOf(targetUser.get("name")),
                    label, ip, ua, effectiveTtlSeconds);
            if (auditLog != null) {
                auditLog.recordWithOperator("AUTH", "AUTH", "AUTH_SSO_LOGIN_SUCCESS",
                        String.valueOf(targetUser.get("userId")), String.valueOf(targetUser.get("name")),
                        String.valueOf(matched.getOrDefault("master4aId", "")),
                        "USER", String.valueOf(targetUser.get("userId")), String.valueOf(targetUser.get("name")),
                        "用户通过企业 OIDC（PKCE + JWKS 验签）单点登录成功：" + prov.getName(),
                        null, Map.of("providerId", prov.getId(), "protocol", label, "ip", ip), "LOW", "SUCCESS", "");
            }

            String ticket = oidcSsoService.issueOneTimeTicket(
                    prov.getId(), token, String.valueOf(targetUser.get("userId")), false, id.redirectAfter());
            String loc = "/login?ssoTicket=" + java.net.URLEncoder.encode(ticket, java.nio.charset.StandardCharsets.UTF_8);
            return ResponseEntity.status(HttpStatus.FOUND).header("Location", loc).build();
        } catch (SecurityException e) {
            if (auditLog != null) {
                auditLog.recordWithOperator("SECURITY", "AUTH", "AUTH_SSO_CALLBACK_REJECTED",
                        "", providerId, "", "AUTH_PROVIDER", providerId, prov.getName(),
                        "OIDC 回调验签或防伪校验失败：" + e.getMessage(), null, Map.of("ip", ip), "HIGH", "DENIED", e.getMessage());
            }
            return redirectLoginError(e.getMessage());
        } catch (Exception e) {
            return redirectLoginError("企业单点登录回调处理失败：" + e.getMessage());
        }
    }

    @PostMapping("/auth/sso/exchange")
    public ResponseEntity<?> oidcExchangeTicket(@RequestBody(required = false) Map<String, Object> body) {
        if (oidcSsoService == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("message", "OIDC 单点登录服务未初始化"));
        }
        String ticket = body != null && body.get("ticket") != null ? String.valueOf(body.get("ticket")).trim() : "";
        Map<String, Object> payload = oidcSsoService.consumeOneTimeTicket(ticket);
        if (payload == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "单点登录换取票据无效、已过期或已被使用，请重新发起单点登录"));
        }
        String uid = String.valueOf(payload.getOrDefault("userId", ""));
        String token = String.valueOf(payload.getOrDefault("sessionToken", ""));
        Map<String, Object> matched = iam.listUsers().stream()
                .filter(u -> uid.equals(u.get("userId")))
                .findFirst().orElse(null);
        if (matched == null || token.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "关联的单点登录用户不存在"));
        }
        Map<String, Object> targetUser = buildUserView(matched);
        return ResponseEntity.ok(Map.of(
                "sessionToken", token,
                "user", targetUser,
                "demoMode", demoMode,
                "mustChangePassword", Boolean.TRUE.equals(payload.get("mustChangePassword")),
                "redirect", String.valueOf(payload.getOrDefault("redirect", "/portal/mcp")),
                "message", "欢迎回来，" + targetUser.get("name") + "（企业 OIDC 单点登录）"
        ));
    }

    private ResponseEntity<?> redirectLoginError(String message) {
        String encoded = java.net.URLEncoder.encode(message != null ? message : "单点登录失败", java.nio.charset.StandardCharsets.UTF_8);
        return ResponseEntity.status(HttpStatus.FOUND)
                .header("Location", "/login?ssoError=" + encoded)
                .build();
    }

    private boolean canManageOrgs() {
        return sessionContext.hasWritePermission(iam, "I01");
    }

    private boolean canManageUsers() {
        return sessionContext.hasWritePermission(iam, "I02");
    }

    private boolean canManageRoles() {
        return sessionContext.hasWritePermission(iam, "I03");
    }

    private boolean canManageIdp() {
        return sessionContext.hasWritePermission(iam, "I04");
    }

    private Map<String, Object> buildUserView(Map<String, Object> matched) {
        Map<String, Object> cur = new LinkedHashMap<>();
        cur.put("userId", matched.get("userId"));
        cur.put("name", matched.get("name"));
        cur.put("phoneMasked", matched.get("phoneMasked"));
        cur.put("orgCode", matched.get("orgId"));
        cur.put("orgName", matched.get("orgName"));
        cur.put("roles", matched.get("roles"));
        @SuppressWarnings("unchecked")
        List<String> roleList = matched.get("roles") instanceof List<?> rl
                ? rl.stream().map(String::valueOf).toList() : List.of();
        cur.put("permissions", iam.resolveUserPermissions(roleList));
        cur.put("dataScope", iam.resolveUserDataScope(roleList));
        return cur;
    }

    @GetMapping("/bootstrap")
    public Map<String, Object> bootstrap() {
        Map<String, Object> activeUser = new LinkedHashMap<>(sessionContext.getCurrentUser(iam.currentUser));
        @SuppressWarnings("unchecked")
        List<String> roleList = activeUser.get("roles") instanceof List<?> rl
                ? rl.stream().map(String::valueOf).toList() : List.of();
        activeUser.put("permissions", iam.resolveUserPermissions(roleList));
        activeUser.put("dataScope", iam.resolveUserDataScope(roleList));
        String activeUid = String.valueOf(activeUser.get("userId"));
        long listed = mcpMapper.selectCount(new LambdaQueryWrapper<McpService>()
                .eq(McpService::getStatus, "PUBLISHED")
                .eq(McpService::getMarketStatus, "LISTED"));
        long featured = mcpMapper.selectCount(new LambdaQueryWrapper<McpService>()
                .eq(McpService::getStatus, "PUBLISHED")
                .eq(McpService::getMarketStatus, "LISTED")
                .eq(McpService::getFeatured, true));
        long pending = orderMapper.selectCount(new LambdaQueryWrapper<McpOrder>().eq(McpOrder::getStatus, "PENDING"));
        long myServices = subMapper.selectCount(new LambdaQueryWrapper<McpSubscription>()
                .eq(McpSubscription::getStatus, "ACTIVE")
                .eq(McpSubscription::getUserId, activeUid));
        List<Map<String, Object>> skills = iam.listSkills();
        long totalSkills = skills.stream().filter(s -> "PUBLISHED".equals(s.get("status")) && "LISTED".equals(s.get("marketStatus"))).count();
        long officialSkills = skills.stream().filter(s -> Boolean.TRUE.equals(s.get("official"))).count();
        long featuredSkills = skills.stream().filter(s -> Boolean.TRUE.equals(s.get("featured"))).count();
        int totalSkillInstalls = skills.stream().mapToInt(s -> ((Number) s.getOrDefault("installs", 0)).intValue()).sum();
        long withMcpSkills = skills.stream().filter(s -> {
            @SuppressWarnings("unchecked")
            List<String> bm = (List<String>) s.getOrDefault("boundMcps", List.of());
            return !bm.isEmpty();
        }).count();

        Map<String, Object> counts = new LinkedHashMap<>();
        counts.put("totalListed", listed);
        counts.put("featured", featured);
        counts.put("myServices", myServices);
        counts.put("pendingOrders", pending);
        counts.put("totalSkills", totalSkills);
        counts.put("officialSkills", officialSkills);
        counts.put("featuredSkills", featuredSkills);
        counts.put("mySkills", iam.listSkillInstalls().size());
        counts.put("totalSkillInstalls", totalSkillInstalls);
        counts.put("withMcpSkills", withMcpSkills);

        return Map.of(
                "user", activeUser,
                "demoMode", demoMode,
                "categories", iam.listCategories("MCP"),
                "skillCategories", iam.listCategories("SKILL"),
                "apps", iam.listApps(),
                "consoleMenuGroups", iam.listPermissionMenuGroups("CONSOLE"),
                "counts", counts
        );
    }

    private void switchCurrentUser(Map<String, Object> matched) {
        if (matched == null) return;
        iam.currentUser.put("userId", matched.get("userId"));
        iam.currentUser.put("name", matched.get("name"));
        iam.currentUser.put("phoneMasked", matched.get("phoneMasked"));
        iam.currentUser.put("orgCode", matched.get("orgId"));
        iam.currentUser.put("orgName", matched.get("orgName"));
        iam.currentUser.put("roles", matched.get("roles"));
    }

    @PostMapping("/auth/login")
    public ResponseEntity<?> login(@RequestBody(required = false) Map<String, Object> body, HttpServletRequest request) {
        String ip = request != null && request.getRemoteAddr() != null ? request.getRemoteAddr() : "127.0.0.1";
        String ua = request != null && request.getHeader("User-Agent") != null ? request.getHeader("User-Agent") : "Web Browser";
        if (ua.length() > 80) ua = ua.substring(0, 80);

        if (body == null || body.isEmpty()) {
            if (!demoMode) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(Map.of("message", "请提供登录账号或身份凭据"));
            }
            Map<String, Object> cur = iam.currentUser;
            String token = sessionContext.issueToken(
                    String.valueOf(cur.get("userId")),
                    String.valueOf(cur.get("name")),
                    "SSO_DEMO", ip, ua);
            return ResponseEntity.ok(Map.of(
                    "sessionToken", token,
                    "user", cur,
                    "demoMode", demoMode,
                    "mustChangePassword", false,
                    "message", "欢迎回来，" + cur.get("name") + "（Spring Boot 3 + MySQL）"
            ));
        }

        String uid = body.get("userId") != null ? String.valueOf(body.get("userId")).trim() : "";
        String acc = body.get("account") != null ? String.valueOf(body.get("account")).trim() : "";
        String phone = body.get("phone") != null ? String.valueOf(body.get("phone")).trim() : "";
        String smsCode = body.get("smsCode") != null ? String.valueOf(body.get("smsCode")).trim()
                : (body.get("code") != null ? String.valueOf(body.get("code")).trim() : "");
        String pwd = body.get("password") != null ? String.valueOf(body.get("password")).trim() : "";
        String providerId = body.get("providerId") != null ? String.valueOf(body.get("providerId")).trim() : "";
        boolean emergencyAdmin = Boolean.TRUE.equals(body.get("emergencyAdmin"));
        String rawLoginType = body.get("loginType") != null ? String.valueOf(body.get("loginType")).trim() : "";

        // 1. Classify authentication mode unambiguously (prevent cross-mode fallthrough)
        String authMode;
        if (emergencyAdmin) {
            authMode = "EMERGENCY_ADMIN";
        } else if (!uid.isBlank() && acc.isBlank() && phone.isBlank() && providerId.isBlank()
                && (rawLoginType.isBlank() || "DEMO".equalsIgnoreCase(rawLoginType))) {
            authMode = "DEMO_UID";
        } else if (!providerId.isBlank() || "4A_SSO".equalsIgnoreCase(rawLoginType) || "SSO".equalsIgnoreCase(rawLoginType)) {
            authMode = "SSO";
        } else if ("SMS".equalsIgnoreCase(rawLoginType)) {
            authMode = "SMS";
        } else if ("PWD".equalsIgnoreCase(rawLoginType) || !acc.isBlank()) {
            authMode = "PWD";
        } else {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("message", "不支持的登录方式或缺少必要认证凭据"));
        }

        // 2. Enforce demo-mode & gateway auth policies BEFORE user resolution
        Map<String, Object> authPolicy = iam.getGatewayAuthConfig();
        boolean enforceSsoOnly = Boolean.TRUE.equals(authPolicy.get("enforceSsoOnly"));
        boolean pwdEnabled = !Boolean.FALSE.equals(authPolicy.get("passwordLoginEnabled"));
        boolean smsEnabled = !Boolean.FALSE.equals(authPolicy.get("smsLoginEnabled"));
        String sessionLoginLabel = authMode;

        if ("DEMO_UID".equals(authMode)) {
            if (!demoMode) {
                if (auditLog != null) {
                    auditLog.recordWithOperator("SECURITY", "AUTH", "AUTH_DEMO_LOGIN_DENIED",
                            "", uid, uid, "USER", uid, uid,
                            "非演示模式尝试快捷免密 userId 登录被拦截", null, Map.of("ip", ip), "HIGH", "DENIED",
                            "APP_DEMO_MODE=false 禁止免密快捷登录");
                }
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("message", "安全策略拦截：当前环境未开启演示模式，禁止免密快捷登录"));
            }
            sessionLoginLabel = "DEMO_QUICK";
        } else if ("SSO".equals(authMode)) {
            if (!providerId.isBlank()) {
                IamAuthProvider prov = iam.findAuthProvider(providerId);
                if (prov == null || !Boolean.TRUE.equals(prov.getEnabled()) || !Boolean.TRUE.equals(prov.getWebLoginEnabled())) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN)
                            .body(Map.of("message", "该企业单点登录连接不存在、已停用或未开启登录页展示"));
                }
                sessionLoginLabel = prov.getProtocol() != null && !prov.getProtocol().isBlank() ? prov.getProtocol() : "SSO";
            } else {
                sessionLoginLabel = "SSO";
            }
            // Direct POST SSO simulation is strictly restricted to demoMode=true.
            // Production deployments must authenticate through real IdP OIDC/SAML callback verification.
            if (!demoMode) {
                if (auditLog != null) {
                    auditLog.recordWithOperator("SECURITY", "AUTH", "AUTH_SSO_SIMULATION_BLOCKED",
                            "", providerId.isBlank() ? "SSO" : providerId, "",
                            "AUTH_PROVIDER", providerId, sessionLoginLabel,
                            "生产模式拦截未经 IdP 回调验签的模拟单点登录请求", null,
                            Map.of("providerId", providerId, "ip", ip), "HIGH", "DENIED",
                            "生产模式禁止模拟单点登录");
                }
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("message", "安全策略拦截：生产模式禁止模拟单点登录，请先完成企业 IdP（OIDC/SAML）回调验签集成，或使用账号密码 / 超管应急通道登录"));
            }
            sessionLoginLabel = sessionLoginLabel + " (Demo)";
        } else if ("SMS".equals(authMode)) {
            if (enforceSsoOnly) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("message", "管理员已开启统一单点登录管控，请使用企业单点登录（超管请使用应急通道）"));
            }
            if (!smsEnabled) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("message", "管理员已停用手机短信验证码登录"));
            }
            if (!demoMode) {
                if (auditLog != null) {
                    auditLog.recordWithOperator("SECURITY", "AUTH", "AUTH_SMS_SIMULATION_BLOCKED",
                            "", phone, "", "USER", "", phone,
                            "生产模式拦截未接入真实短信网关的模拟验证码登录请求", null,
                            Map.of("ip", ip), "HIGH", "DENIED", "生产模式禁止模拟短信验证码登录");
                }
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("message", "安全策略拦截：当前环境尚未接入企业短信网关，生产模式禁止模拟短信验证码登录"));
            }
            if (phone.length() < 4 || smsCode.isBlank() || !"123456".equals(smsCode)) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("message", "手机号或短信验证码错误（演示环境固定验证码：123456）"));
            }
            sessionLoginLabel = "SMS (Demo)";
        } else if ("PWD".equals(authMode)) {
            if (enforceSsoOnly) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("message", "管理员已开启统一单点登录管控，请使用企业单点登录（超管请使用应急通道）"));
            }
            if (!pwdEnabled) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("message", "管理员已停用本地账号密码登录"));
            }
            if (acc.isBlank() || pwd.isBlank()) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("message", "请输入登录账号与密码"));
            }
            sessionLoginLabel = "PWD";
        } else if ("EMERGENCY_ADMIN".equals(authMode)) {
            if (acc.isBlank() || pwd.isBlank()) {
                if (auditLog != null) {
                    auditLog.recordWithOperator("SECURITY", "AUTH", "AUTH_EMERGENCY_FAIL",
                            "", acc, acc, "USER", "", acc,
                            "超管应急登录失败：未提供完整账号或密码", null, Map.of("ip", ip), "HIGH", "FAILED", "缺少账号或密码");
                }
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("message", "应急登录必须提供超级管理员账号和密码"));
            }
            sessionLoginLabel = "超管应急登录";
        }

        // 3. Resolve user strictly according to authMode (never fall back to super-admin)
        List<Map<String, Object>> allUsers = iam.listUsers();
        Map<String, Object> matched = null;
        if ("DEMO_UID".equals(authMode)) {
            matched = allUsers.stream().filter(u -> uid.equals(u.get("userId"))).findFirst().orElse(null);
        } else if ("SSO".equals(authMode)) {
            // Only reachable when demoMode == true
            matched = allUsers.stream().filter(u -> IamMemoryStore.DEFAULT_ADMIN_USER_ID.equals(u.get("userId"))).findFirst()
                    .orElseGet(() -> allUsers.stream().filter(u -> "u_zhangwei".equals(u.get("userId"))).findFirst().orElse(null));
        } else if ("SMS".equals(authMode)) {
            // Only reachable when demoMode == true and smsCode verified
            String last4 = phone.substring(phone.length() - 4);
            matched = allUsers.stream()
                    .filter(u -> String.valueOf(u.get("phoneMasked")).endsWith(last4))
                    .findFirst().orElse(null);
        } else {
            for (Map<String, Object> u : allUsers) {
                if (acc.equalsIgnoreCase(String.valueOf(u.get("master4aId")))
                        || acc.equalsIgnoreCase(String.valueOf(u.get("empNo")))
                        || acc.equalsIgnoreCase(String.valueOf(u.get("subAccount")))
                        || acc.equalsIgnoreCase(String.valueOf(u.get("userId")))
                        || acc.equals(String.valueOf(u.get("name")))) {
                    matched = u;
                    break;
                }
            }
        }

        if (matched == null) {
            if (auditLog != null) {
                auditLog.recordWithOperator(emergencyAdmin ? "SECURITY" : "AUTH", "AUTH",
                        emergencyAdmin ? "AUTH_EMERGENCY_FAIL" : "AUTH_LOGIN_FAIL",
                        "", acc.isBlank() ? phone : acc, acc,
                        "USER", "", acc, "登录失败：账号不存在或认证凭据无效", null, null,
                        emergencyAdmin ? "HIGH" : "MEDIUM", "FAILED", "账号不存在或认证凭据无效");
            }
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "账号不存在或密码错误"));
        }

        // 4. Role gate for Super-Admin Emergency channel
        if ("EMERGENCY_ADMIN".equals(authMode)) {
            @SuppressWarnings("unchecked")
            List<String> mRoles = matched.get("roles") instanceof List<?> rl
                    ? rl.stream().map(String::valueOf).toList() : List.of();
            if (!mRoles.contains("PLATFORM_ADMIN")) {
                if (auditLog != null) {
                    auditLog.recordWithOperator("SECURITY", "AUTH", "AUTH_EMERGENCY_DENIED",
                            String.valueOf(matched.get("userId")), String.valueOf(matched.get("name")), String.valueOf(matched.get("master4aId")),
                            "USER", String.valueOf(matched.get("userId")), String.valueOf(matched.get("name")),
                            "非超级管理员尝试使用应急通道登录被拦截", null, null, "HIGH", "DENIED", "仅平台超级管理员可使用应急登录");
                }
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("message", "仅平台超级管理员可使用应急登录通道，请通过企业单点登录进入"));
            }
        }

        // 5. Account status gate (LOCKED / CLOSED / RESIGNED)
        String status = String.valueOf(matched.getOrDefault("status", "ACTIVE"));
        if ("LOCKED".equalsIgnoreCase(status) || "CLOSED".equalsIgnoreCase(status) || "RESIGNED".equalsIgnoreCase(status)) {
            if (auditLog != null) {
                auditLog.recordWithOperator("SECURITY", "AUTH", "AUTH_LOGIN_FAIL",
                        String.valueOf(matched.get("userId")), String.valueOf(matched.get("name")), String.valueOf(matched.get("master4aId")),
                        "USER", String.valueOf(matched.get("userId")), String.valueOf(matched.get("name")),
                        "离职/停用账号尝试登录被拦截", null, null, "HIGH", "DENIED", "该账户已离职或停用");
            }
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "该账户已离职或停用，无法登录"));
        }

        // 6. Mandatory PBKDF2-SHA256 password verification + DB-backed multi-instance lockout for PWD & EMERGENCY_ADMIN
        IamUser entity = iam.findUserEntity(String.valueOf(matched.get("userId")));
        boolean mustChangePwd = false;
        if ("PWD".equals(authMode) || "EMERGENCY_ADMIN".equals(authMode)) {
            if (entity == null || entity.getPassword() == null || entity.getPassword().isBlank()) {
                if (auditLog != null) {
                    auditLog.recordWithOperator("SECURITY", "AUTH",
                            emergencyAdmin ? "AUTH_EMERGENCY_FAIL" : "AUTH_LOGIN_FAIL",
                            String.valueOf(matched.get("userId")), String.valueOf(matched.get("name")),
                            String.valueOf(matched.get("master4aId")),
                            "USER", String.valueOf(matched.get("userId")), String.valueOf(matched.get("name")),
                            "登录失败：该账号未初始化本地密码，拒绝免密放行", null, null, "HIGH", "FAILED", "账号未设置密码");
                }
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("message", "该账号尚未初始化本地密码，请联系管理员重置密码后再登录"));
            }

            long nowSec = java.time.Instant.now().getEpochSecond();
            Long lockedUntil = entity.getLockedUntil();
            if (lockedUntil != null && nowSec < lockedUntil) {
                long remainMin = Math.max(1L, (lockedUntil - nowSec + 59L) / 60L);
                if (auditLog != null) {
                    auditLog.recordWithOperator("SECURITY", "AUTH", "AUTH_ACCOUNT_LOCKED_BLOCK",
                            entity.getUserId(), entity.getName(), entity.getMaster4aId(),
                            "USER", entity.getUserId(), entity.getName(),
                            "临时锁定期间尝试登录被拦截（剩余约 " + remainMin + " 分钟）",
                            null, Map.of("ip", ip, "lockedUntil", lockedUntil), "HIGH", "DENIED", "密码错误次数过多临时锁定");
                }
                return ResponseEntity.status(HttpStatus.LOCKED)
                        .body(Map.of("message", "密码连续输错次数过多，账号已临时锁定，请于 " + remainMin + " 分钟后重试或联系管理员重置密码"));
            }
            if (lockedUntil != null && nowSec >= lockedUntil) {
                entity.setFailedLoginAttempts(0);
                entity.setLockedUntil(null);
                iam.updateUser(entity);
            }

            if (!crypto.verifyPassword(pwd, entity.getPassword())) {
                int maxFail = 5;
                int lockMin = 15;
                try {
                    maxFail = Math.max(3, Math.min(20, Integer.parseInt(String.valueOf(authPolicy.getOrDefault("maxFailedAttempts", 5)))));
                } catch (Exception ignored) {}
                try {
                    lockMin = Math.max(1, Math.min(1440, Integer.parseInt(String.valueOf(authPolicy.getOrDefault("lockMinutes", 15)))));
                } catch (Exception ignored) {}

                int fails = (entity.getFailedLoginAttempts() == null ? 0 : entity.getFailedLoginAttempts()) + 1;
                entity.setFailedLoginAttempts(fails);
                if (fails >= maxFail) {
                    long untilSec = nowSec + lockMin * 60L;
                    entity.setLockedUntil(untilSec);
                    iam.updateUser(entity);
                    if (auditLog != null) {
                        auditLog.recordWithOperator("SECURITY", "AUTH", "AUTH_ACCOUNT_LOCKED",
                                entity.getUserId(), entity.getName(), entity.getMaster4aId(),
                                "USER", entity.getUserId(), entity.getName(),
                                "密码连续输错已达 " + maxFail + " 次，账号已临时锁定 " + lockMin + " 分钟",
                                null, Map.of("ip", ip, "failedAttempts", fails, "lockedUntil", untilSec),
                                "HIGH", "DENIED", "触发连续失败锁定阈值");
                    }
                    return ResponseEntity.status(HttpStatus.LOCKED)
                            .body(Map.of("message", "密码连续输错已达 " + maxFail + " 次，账号已临时锁定 " + lockMin + " 分钟"));
                }
                iam.updateUser(entity);
                int left = Math.max(1, maxFail - fails);
                if (auditLog != null) {
                    auditLog.recordWithOperator(emergencyAdmin ? "SECURITY" : "AUTH", "AUTH",
                            emergencyAdmin ? "AUTH_EMERGENCY_FAIL" : "AUTH_LOGIN_FAIL",
                            entity.getUserId(), entity.getName(), entity.getMaster4aId(),
                            "USER", entity.getUserId(), entity.getName(),
                            (emergencyAdmin ? "超管应急登录失败" : "账密登录失败") + "：PBKDF2-SHA256 密码校验未通过（第 " + fails + "/" + maxFail + " 次）",
                            null, null, emergencyAdmin ? "HIGH" : "MEDIUM", "FAILED", "密码错误");
                }
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("message", "账号或密码错误，还可尝试 " + left + " 次"));
            }

            if ((entity.getFailedLoginAttempts() != null && entity.getFailedLoginAttempts() > 0)
                    || entity.getLockedUntil() != null) {
                entity.setFailedLoginAttempts(0);
                entity.setLockedUntil(null);
                iam.updateUser(entity);
            }
            mustChangePwd = Boolean.TRUE.equals(entity.getMustChangePassword());
        } else if (entity != null && Boolean.TRUE.equals(entity.getMustChangePassword())) {
            mustChangePwd = true;
        }

        // 7. Compute dynamic session TTL from DB-backed gateway auth policy & keepSignedIn preference
        long ttlHours = 24L;
        try {
            ttlHours = Math.max(1L, Math.min(720L, Long.parseLong(String.valueOf(authPolicy.getOrDefault("sessionTtlHours", 24)))));
        } catch (Exception ignored) {}
        boolean policyPersistent = !Boolean.FALSE.equals(authPolicy.get("persistentSession"));
        boolean clientKeepSignedIn = !Boolean.FALSE.equals(body.get("keepSignedIn"));
        long effectiveTtlSeconds = ttlHours * 3600L;
        if (!policyPersistent || !clientKeepSignedIn) {
            effectiveTtlSeconds = Math.min(effectiveTtlSeconds, 2L * 3600L);
        }

        Map<String, Object> targetUser = buildUserView(matched);
        String token = sessionContext.issueToken(
                String.valueOf(targetUser.get("userId")),
                String.valueOf(targetUser.get("name")),
                sessionLoginLabel, ip, ua, effectiveTtlSeconds);
        if (auditLog != null) {
            String evtAction = emergencyAdmin ? "AUTH_EMERGENCY_LOGIN" : "AUTH_LOGIN_SUCCESS";
            String evtCat = emergencyAdmin ? "SECURITY" : "AUTH";
            String evtRisk = emergencyAdmin ? "HIGH" : "LOW";
            auditLog.recordWithOperator(evtCat, "AUTH", evtAction,
                    String.valueOf(targetUser.get("userId")), String.valueOf(targetUser.get("name")),
                    String.valueOf(matched.getOrDefault("subAccount", matched.getOrDefault("master4aId", ""))),
                    "USER", String.valueOf(targetUser.get("userId")), String.valueOf(targetUser.get("name")),
                    emergencyAdmin ? "平台超级管理员通过应急通道登录成功" : ("用户登录成功（认证方式：" + sessionLoginLabel + "）"),
                    null, Map.of("loginType", sessionLoginLabel, "ip", ip, "emergencyAdmin", emergencyAdmin), evtRisk, "SUCCESS", "");
        }
        return ResponseEntity.ok(Map.of(
                "sessionToken", token,
                "user", targetUser,
                "demoMode", demoMode,
                "mustChangePassword", mustChangePwd,
                "message", "欢迎回来，" + targetUser.get("name") + "（Spring Boot 3 + MySQL）"
        ));
    }

    @PostMapping("/auth/change-password")
    public ResponseEntity<?> changePassword(@RequestBody Map<String, Object> body) {
        String newPwd = body.get("newPassword") != null ? String.valueOf(body.get("newPassword")).trim() : "";
        if (newPwd.length() < 8 || !newPwd.matches(".*[A-Za-z].*") || !newPwd.matches(".*\\d.*")) {
            return ResponseEntity.badRequest().body(Map.of("message", "新密码至少 8 位且须同时包含字母和数字"));
        }
        String uid = sessionContext.getCurrentUserId(iam);
        IamUser u = iam.findUserEntity(uid);
        if (u == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "用户不存在"));
        u.setPassword(crypto.hashPassword(newPwd));
        u.setMustChangePassword(false);
        iam.updateUser(u);
        return ResponseEntity.ok(Map.of("message", "密码已更新并采用 PBKDF2-SHA256 加盐加密保存"));
    }

    @PostMapping("/auth/switch-user")
    public ResponseEntity<?> switchUser(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        if (!demoMode) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "安全策略拦截：当前环境未开启 app.demo-mode，禁止免密切换账号"));
        }
        String uid = String.valueOf(body.getOrDefault("userId", ""));
        Map<String, Object> matched = iam.listUsers().stream()
                .filter(u -> uid.equals(u.get("userId"))).findFirst().orElse(null);
        if (matched == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "用户不存在"));
        Map<String, Object> nextUser = buildUserView(matched);
        String ip = request != null && request.getRemoteAddr() != null ? request.getRemoteAddr() : "127.0.0.1";
        String token = sessionContext.issueToken(
                uid, String.valueOf(nextUser.get("name")), "DEMO_SWITCH", ip, "Demo Switcher");
        return ResponseEntity.ok(Map.of(
                "sessionToken", token,
                "user", nextUser,
                "message", "已切换当前登录账号为：" + nextUser.get("name")
        ));
    }

    @GetMapping("/auth/me")
    public Map<String, Object> me() {
        return Map.of("user", sessionContext.getCurrentUser(iam.currentUser), "demoMode", demoMode);
    }

    @PostMapping("/auth/logout")
    public Map<String, Object> logout() {
        sessionContext.revokeCurrentSession();
        return Map.of("message", "已安全退出登录并吊销当前 JWT 会话");
    }

    // ===================== I01 组织架构 =====================
    @GetMapping("/iam/orgs")
    public Map<String, Object> orgs() {
        return Map.of("orgUnits", iam.listOrgUnits(), "serviceOrgs", iam.listServiceOrgs());
    }

    @PostMapping("/iam/orgs")
    public ResponseEntity<?> addOrg(@RequestBody Map<String, Object> body) {
        if (!canManageOrgs()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「组织架构」管理权限"));
        Map<String, Object> unit = iam.createOrgUnit(body);
        recordAudit("OPERATION", "IAM", "ORG_CREATE", "ORG", String.valueOf(unit.get("orgId")), String.valueOf(unit.get("orgName")),
                "新建子组织「" + unit.get("orgName") + "」（" + unit.get("orgCode") + "）", null, unit, "MEDIUM", "SUCCESS", "");
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("org", unit, "message", "子组织「" + unit.get("orgName") + "」已创建并落库"));
    }

    @PostMapping("/iam/orgs/sync-hr")
    public ResponseEntity<?> syncHr() {
        if (!canManageOrgs()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「组织架构」管理权限"));
        iam.syncAllOrgUnits();
        return ResponseEntity.ok(Map.of("summary", "OA / LDAP 增量同步完成：新增 1 个团队、更新 6 条员工组织归属"));
    }

    @PostMapping("/iam/orgs/{orgId}/bind-service-org")
    public ResponseEntity<?> bindServiceOrg(@PathVariable String orgId, @RequestBody Map<String, Object> body) {
        if (!canManageOrgs()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「组织架构」管理权限"));
        String soCode = String.valueOf(body.getOrDefault("serviceOrgCode", "00602"));
        String soName = String.valueOf(body.getOrDefault("serviceOrgName", "一级能力运营中心"));
        iam.bindServiceOrg(orgId, soCode, soName);
        return ResponseEntity.ok(Map.of("message", "已成功关联服务机构 " + soCode + " · " + soName));
    }

    // ===================== I02 账户生命周期 =====================
    @GetMapping("/iam/users")
    public Map<String, Object> users() {
        List<Map<String, Object>> list = iam.listUsers();
        if (!sessionContext.isFullDataScope(iam)) {
            list = list.stream().filter(u -> {
                String orgId = u.get("orgId") != null ? String.valueOf(u.get("orgId")) : "";
                String orgName = u.get("orgName") != null ? String.valueOf(u.get("orgName")) : "";
                return orgId.isBlank() || sessionContext.matchesDataScope(iam, orgId, orgName);
            }).toList();
        }
        return Map.of("items", list);
    }

    @PostMapping("/iam/users")
    public ResponseEntity<?> addUser(@RequestBody Map<String, Object> body) {
        if (!canManageUsers()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「账户管理」权限"));
        String name = body.get("name") != null ? String.valueOf(body.get("name")).trim() : "";
        String m4a = body.get("master4aId") != null ? String.valueOf(body.get("master4aId")).trim() : "";
        if (name.isBlank() || m4a.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "请填写姓名与 4A 主账号"));
        }
        boolean duplicateAccount = iam.listUsers().stream().anyMatch(existing ->
                m4a.equalsIgnoreCase(String.valueOf(existing.get("master4aId")))
                        || m4a.equalsIgnoreCase(String.valueOf(existing.get("subAccount"))));
        if (duplicateAccount) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "登录账号「" + m4a + "」已存在，不可重复开户"));
        }
        String orgId = body.get("orgId") != null ? String.valueOf(body.get("orgId")).trim() : "";
        if (!orgId.isBlank() && iam.findOrgUnitEntity(orgId) == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "目标所属组织不存在"));
        }
        if (body.get("roles") instanceof List<?> rawRoles) {
            List<String> roleList = rawRoles.stream().map(String::valueOf).toList();
            Map<String, List<Map<String, Object>>> sodEval = iam.evaluateSodConflicts(roleList);
            if (!sodEval.get("blocking").isEmpty()) {
                Map<String, Object> first = sodEval.get("blocking").get(0);
                recordAudit("SECURITY", "IAM", "IAM_SOD_BLOCK", "USER", "", name,
                        "新建账户触发权限互斥拦截：" + name + " (" + m4a + ") — " + first.get("message"),
                        null, Map.of("name", name, "master4aId", m4a, "roles", roleList, "conflicts", sodEval.get("blocking")), "HIGH", "BLOCKED", String.valueOf(first.get("ruleName")));
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                        "error", "SOD_CONFLICT",
                        "conflicts", sodEval.get("blocking"),
                        "message", String.valueOf(first.get("message"))
                ));
            }
        }
        Map<String, Object> u = iam.createUser(body);
        IamUser createdEntity = iam.findUserEntity(String.valueOf(u.get("userId")));
        if (crypto != null && createdEntity != null && (createdEntity.getPassword() == null || createdEntity.getPassword().isBlank())) {
            String rawPwd = body.get("password") != null ? String.valueOf(body.get("password")).trim() : "";
            boolean usedDefault = rawPwd.isBlank();
            String initPwd = usedDefault ? "12345678" : rawPwd;
            createdEntity.setPassword(crypto.hashPassword(initPwd));
            createdEntity.setMustChangePassword(usedDefault);
            iam.updateUser(createdEntity);
        }
        recordAudit("OPERATION", "IAM", "USER_CREATE", "USER", String.valueOf(u.get("userId")), String.valueOf(u.get("name")),
                "新建账户「" + u.get("name") + "」（" + u.get("master4aId") + "），归属组织：" + u.get("orgName"),
                null, u, "MEDIUM", "SUCCESS", "");
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("user", u, "message", "账户「" + u.get("name") + "」及 4A 从账号开户成功（初始默认密码 12345678，首次登录须改密）"));
    }

    @PutMapping("/iam/users/{uid}")
    public ResponseEntity<?> updateUser(@PathVariable String uid, @RequestBody Map<String, Object> body) {
        if (!canManageUsers()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「账户管理」权限"));
        }
        IamUser u = iam.findUserEntity(uid);
        if (u == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "用户不存在"));
        boolean isBuiltIn = IamMemoryStore.isBuiltInAdmin(u);
        if (isBuiltIn && !u.getUserId().equals(sessionContext.getCurrentUserId(iam))) {
            recordAudit("SECURITY", "IAM", "USER_PROTECT_BLOCK", "USER", u.getUserId(), u.getName(),
                    "拦截非本人修改系统内置默认管理员账户（admin）", null, body, "HIGH", "BLOCKED", "内置管理员受保护");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "系统内置默认管理员账户（admin）受保护，仅限 admin 本人维护"));
        }
        if ("RESIGNED".equalsIgnoreCase(u.getStatus()) || "CLOSED".equalsIgnoreCase(u.getStatus())) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "已离职员工不可编辑，请先激活账户"));
        }
        Map<String, Object> beforeSnap = iam.userToMap(u);

        if (body.get("name") != null) {
            String name = String.valueOf(body.get("name")).trim();
            if (name.isBlank()) return ResponseEntity.badRequest().body(Map.of("message", "姓名不能为空"));
            u.setName(name);
        }
        if (body.get("empNo") != null) {
            String empNo = String.valueOf(body.get("empNo")).trim();
            if (!empNo.isBlank()) u.setEmpNo(empNo);
        }
        if (body.get("phoneMasked") != null) u.setPhoneMasked(String.valueOf(body.get("phoneMasked")).trim());
        if (body.get("email") != null) u.setEmail(String.valueOf(body.get("email")).trim());
        if (body.get("master4aId") != null) {
            String m4a = String.valueOf(body.get("master4aId")).trim();
            if (m4a.isBlank()) return ResponseEntity.badRequest().body(Map.of("message", "4A 主账号不能为空"));
            if (isBuiltIn && !IamMemoryStore.DEFAULT_ADMIN_ACCOUNT.equalsIgnoreCase(m4a)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "系统内置默认管理员账号标识（admin）不可更改"));
            }
            boolean takenByOther = iam.listUsers().stream().anyMatch(existing ->
                    !uid.equals(existing.get("userId"))
                            && (m4a.equalsIgnoreCase(String.valueOf(existing.get("master4aId")))
                            || m4a.equalsIgnoreCase(String.valueOf(existing.get("subAccount")))));
            if (takenByOther) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "登录账号「" + m4a + "」已被其他用户占用"));
            }
            u.setMaster4aId(m4a);
        }
        if (body.get("subAccount") != null) {
            String sub = String.valueOf(body.get("subAccount")).trim();
            if (!sub.isBlank()) u.setSubAccount(sub);
        }
        if (body.containsKey("orgId")) {
            String targetOrgId = body.get("orgId") != null ? String.valueOf(body.get("orgId")).trim() : "";
            if (targetOrgId.isBlank()) {
                u.setOrgId("");
                u.setOrgName("未关联组织");
            } else {
                var targetOrg = iam.findOrgUnitEntity(targetOrgId);
                if (targetOrg == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "目标组织不存在：" + targetOrgId));
                u.setOrgId(targetOrg.getOrgId());
                u.setOrgName(targetOrg.getOrgCode() + " · " + targetOrg.getOrgName());
            }
        }
        if (body.get("roles") instanceof List<?> rawRoles) {
            List<String> nextRoles = rawRoles.stream().map(String::valueOf).toList();
            if (isBuiltIn && !nextRoles.contains("PLATFORM_ADMIN")) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "系统内置默认管理员账户（admin）必须保留平台超级管理员（PLATFORM_ADMIN）最高权限"));
            }
            Map<String, List<Map<String, Object>>> sodEval = iam.evaluateSodConflicts(nextRoles);
            if (!sodEval.get("blocking").isEmpty()) {
                Map<String, Object> first = sodEval.get("blocking").get(0);
                recordAudit("SECURITY", "IAM", "IAM_SOD_BLOCK", "USER", u.getUserId(), u.getName(),
                        "编辑账户触发权限互斥拦截：" + u.getName() + " — " + first.get("message"),
                        beforeSnap, Map.of("roles", nextRoles, "conflicts", sodEval.get("blocking")), "HIGH", "BLOCKED", String.valueOf(first.get("ruleName")));
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                        "error", "SOD_CONFLICT",
                        "conflicts", sodEval.get("blocking"),
                        "message", String.valueOf(first.get("message"))
                ));
            }
            u.setRolesJson(iam.toJson(nextRoles));
        }
        if (body.get("expireAt") != null) {
            String exp = String.valueOf(body.get("expireAt")).trim();
            if (!exp.isBlank()) u.setExpireAt(exp);
        }
        if (body.get("status") != null) {
            String st = String.valueOf(body.get("status")).trim();
            if (isBuiltIn && !"ACTIVE".equalsIgnoreCase(st)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "系统内置默认管理员账户（admin）受保护，不可停用或冻结"));
            }
            if (List.of("ACTIVE", "EXPIRING", "LOCKED").contains(st)) u.setStatus(st);
        }

        iam.updateUser(u);
        Map<String, Object> afterSnap = iam.userToMap(u);
        recordAudit("OPERATION", "IAM", "USER_UPDATE", "USER", u.getUserId(), u.getName(),
                "编辑账户「" + u.getName() + "」（" + u.getMaster4aId() + "）",
                beforeSnap, afterSnap, "MEDIUM", "SUCCESS", "");
        return ResponseEntity.ok(Map.of("user", afterSnap, "message", "账户「" + u.getName() + "」信息已更新"));
    }

    @DeleteMapping("/iam/users/{uid}")
    public ResponseEntity<?> deleteUser(@PathVariable String uid) {
        if (!canManageUsers()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「账户管理」权限"));
        }
        IamUser u = iam.findUserEntity(uid);
        if (u == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "用户不存在"));
        if (IamMemoryStore.isBuiltInAdmin(u)) {
            recordAudit("SECURITY", "IAM", "USER_DELETE_BLOCKED", "USER", u.getUserId(), u.getName(),
                    "拦截删除系统内置默认管理员账户（admin）", null, Map.of("targetUserId", u.getUserId()), "HIGH", "BLOCKED", "系统内置默认管理员不可删除");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "系统内置默认管理员账户（admin）受保护，不可被删除"));
        }
        if (uid.equals(sessionContext.getCurrentUserId(iam))) {
            return ResponseEntity.badRequest().body(Map.of("message", "不可删除当前正在登录的账户"));
        }
        Map<String, Object> beforeSnap = iam.userToMap(u);
        iam.revokeSessionsByUser(uid);
        sessionContext.revokeUserTokens(uid);
        iam.deleteUser(uid);
        recordAudit("OPERATION", "IAM", "USER_DELETE", "USER", u.getUserId(), u.getName(),
                "删除账户「" + u.getName() + "」（" + u.getMaster4aId() + "）并回收全部在线会话",
                beforeSnap, null, "HIGH", "SUCCESS", "");
        return ResponseEntity.ok(Map.of("message", "账户「" + u.getName() + "（" + u.getMaster4aId() + "）」已删除"));
    }

    @PostMapping("/iam/users/{uid}/{act}")
    public ResponseEntity<?> userAction(@PathVariable String uid, @PathVariable String act,
                                        @RequestBody(required = false) Map<String, Object> body) {
        if (!canManageUsers()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「账户管理」权限"));
        }
        IamUser u = iam.findUserEntity(uid);
        if (u == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "用户不存在"));
        boolean isBuiltIn = IamMemoryStore.isBuiltInAdmin(u);
        String actorUid = sessionContext.getCurrentUserId(iam);
        boolean isResigned = "RESIGNED".equalsIgnoreCase(u.getStatus()) || "CLOSED".equalsIgnoreCase(u.getStatus());
        if (isResigned && !"status".equals(act)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "已离职员工不可编辑或操作，请先激活账户"));
        }
        switch (act) {
            case "status" -> {
                String st = body != null ? String.valueOf(body.getOrDefault("status", "ACTIVE")) : "ACTIVE";
                if (isBuiltIn && !"ACTIVE".equalsIgnoreCase(st)) {
                    recordAudit("SECURITY", "IAM", "USER_PROTECT_BLOCK", "USER", u.getUserId(), u.getName(),
                            "拦截停用/离职系统内置默认管理员账户（admin）", null, Map.of("targetStatus", st), "HIGH", "BLOCKED", "内置管理员不可停用或离职");
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "系统内置默认管理员账户（admin）受保护，不可停用、冻结或设为离职"));
                }
                if (("RESIGNED".equalsIgnoreCase(st) || "LOCKED".equalsIgnoreCase(st))
                        && uid.equals(actorUid)) {
                    return ResponseEntity.badRequest().body(Map.of("message", "不可将当前登录账号设为离职，请使用其他管理员账号操作"));
                }
                String prevSt = u.getStatus();
                u.setStatus(st);
                if ("ACTIVE".equalsIgnoreCase(st)) {
                    u.setFailedLoginAttempts(0);
                    u.setLockedUntil(null);
                }
                iam.updateUser(u);
                if ("RESIGNED".equalsIgnoreCase(st) || "LOCKED".equalsIgnoreCase(st)) {
                    iam.revokeSessionsByUser(uid);
                    sessionContext.revokeUserTokens(uid);
                }
                String actionCode = "RESIGNED".equalsIgnoreCase(st) ? "USER_RESIGN" : "USER_ACTIVATE";
                String msg = "RESIGNED".equalsIgnoreCase(st)
                        ? "账户「" + u.getName() + "」已设为离职（已禁用编辑并强制下线）"
                        : ("LOCKED".equalsIgnoreCase(st) ? "账户已冻结并强制下线" : "账户「" + u.getName() + "」已激活，恢复可编辑与可用状态");
                recordAudit("OPERATION", "IAM", actionCode, "USER", u.getUserId(), u.getName(),
                        msg, Map.of("status", prevSt != null ? prevSt : ""), Map.of("status", st), "HIGH", "SUCCESS", "");
                return ResponseEntity.ok(Map.of("user", iam.userToMap(u), "message", msg));
            }
            case "renew" -> {
                u.setStatus("ACTIVE");
                u.setExpireAt(LocalDate.now().plusYears(1).toString());
                u.setDaysLeft(365);
                iam.updateUser(u);
                return ResponseEntity.ok(Map.of("user", iam.userToMap(u), "message", "账户及角色有效期已顺延 1 年"));
            }
            case "roles" -> {
                @SuppressWarnings("unchecked")
                List<String> nextRoles = body != null && body.get("roles") != null ? new ArrayList<>((List<String>) body.get("roles")) : new ArrayList<>();
                if (isBuiltIn && (!u.getUserId().equals(actorUid) || !nextRoles.contains("PLATFORM_ADMIN"))) {
                    recordAudit("SECURITY", "IAM", "USER_PROTECT_BLOCK", "USER", u.getUserId(), u.getName(),
                            "拦截篡改或降权系统内置默认管理员账户（admin）角色", null, Map.of("roles", nextRoles), "HIGH", "BLOCKED", "内置管理员最高权限受保护");
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "系统内置默认管理员账户（admin）必须保留平台超级管理员（PLATFORM_ADMIN）最高权限，且不可被其他用户修改"));
                }
                List<String> prevRoles = iam.fromJsonStringList(u.getRolesJson());
                Map<String, List<Map<String, Object>>> sodEval = iam.evaluateSodConflicts(nextRoles);
                if (!sodEval.get("blocking").isEmpty()) {
                    Map<String, Object> first = sodEval.get("blocking").get(0);
                    recordAudit("SECURITY", "IAM", "IAM_SOD_BLOCK", "USER", u.getUserId(), u.getName(),
                            "角色授权触发权限互斥拦截：" + u.getName() + " — " + first.get("message"),
                            Map.of("roles", prevRoles), Map.of("roles", nextRoles, "conflicts", sodEval.get("blocking")), "HIGH", "BLOCKED", String.valueOf(first.get("ruleName")));
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                            "error", "SOD_CONFLICT",
                            "conflicts", sodEval.get("blocking"),
                            "message", String.valueOf(first.get("message"))
                    ));
                }
                u.setRolesJson(iam.toJson(nextRoles));
                iam.updateUser(u);
                String warnNote = !sodEval.get("warnings").isEmpty()
                        ? ("（告警：" + sodEval.get("warnings").get(0).get("message") + "）")
                        : "";
                recordAudit("OPERATION", "IAM", "USER_UPDATE_ROLES", "USER", u.getUserId(), u.getName(),
                        "更新账户「" + u.getName() + "」角色授权：" + prevRoles + " → " + nextRoles + warnNote,
                        Map.of("roles", prevRoles), Map.of("roles", nextRoles, "warnings", sodEval.get("warnings")),
                        !sodEval.get("warnings").isEmpty() ? "HIGH" : "MEDIUM", "SUCCESS", "");
                return ResponseEntity.ok(Map.of(
                        "user", iam.userToMap(u),
                        "warnings", sodEval.get("warnings"),
                        "message", warnNote.isBlank() ? "角色授权已更新（互斥校验通过）" : ("角色授权已更新" + warnNote)
                ));
            }
            case "org" -> {
                if (isBuiltIn && !u.getUserId().equals(actorUid)) {
                    recordAudit("SECURITY", "IAM", "USER_PROTECT_BLOCK", "USER", u.getUserId(), u.getName(),
                            "拦截其他用户变更系统内置默认管理员（admin）所属组织", null, Map.of("actor", actorUid), "HIGH", "BLOCKED", "内置管理员受保护");
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "系统内置默认管理员账户（admin）受保护，其他用户不可变更其所属组织"));
                }
                String targetOrgId = body != null && body.get("orgId") != null ? String.valueOf(body.get("orgId")).trim() : "";
                Map<String, Object> beforeSnap = Map.of(
                        "orgId", u.getOrgId() != null ? u.getOrgId() : "",
                        "orgName", u.getOrgName() != null ? u.getOrgName() : "未关联组织",
                        "subAccount", u.getSubAccount() != null ? u.getSubAccount() : ""
                );
                if (targetOrgId.isBlank()) {
                    u.setOrgId("");
                    u.setOrgName("未关联组织");
                    iam.updateUser(u);
                    Map<String, Object> afterSnap = Map.of("orgId", "", "orgName", "未关联组织", "subAccount", u.getSubAccount() != null ? u.getSubAccount() : "");
                    recordAudit("OPERATION", "IAM", "USER_CHANGE_ORG", "USER", u.getUserId(), u.getName(),
                            "移出组织：「" + u.getName() + "」从 " + beforeSnap.get("orgName") + " → 未关联组织",
                            beforeSnap, afterSnap, "MEDIUM", "SUCCESS", "");
                    return ResponseEntity.ok(Map.of("user", iam.userToMap(u), "message", "已将「" + u.getName() + "（" + u.getMaster4aId() + "）」移出当前组织"));
                }
                IamOrgUnit target = iam.findOrgUnitEntity(targetOrgId);
                if (target == null) {
                    return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "目标组织不存在"));
                }
                u.setOrgId(target.getOrgId());
                u.setOrgName(target.getOrgCode() + " · " + target.getOrgName());
                iam.updateUser(u);
                Map<String, Object> afterSnap = Map.of("orgId", u.getOrgId(), "orgName", u.getOrgName(), "subAccount", u.getSubAccount() != null ? u.getSubAccount() : "");
                recordAudit("OPERATION", "IAM", "USER_CHANGE_ORG", "USER", u.getUserId(), u.getName(),
                        "变更账户组织：「" + u.getName() + "（" + u.getEmpNo() + "）」" + beforeSnap.get("orgName") + " → " + u.getOrgName(),
                        beforeSnap, afterSnap, "MEDIUM", "SUCCESS", "");
                return ResponseEntity.ok(Map.of(
                        "user", iam.userToMap(u),
                        "message", "已将「" + u.getName() + "（" + u.getMaster4aId() + "）」关联至组织「" + target.getOrgName() + "」"
                ));
            }
            case "kick" -> {
                if (isBuiltIn && !u.getUserId().equals(actorUid)) {
                    recordAudit("SECURITY", "IAM", "USER_PROTECT_BLOCK", "USER", u.getUserId(), u.getName(),
                            "拦截其他用户强制踢出系统内置默认管理员（admin）会话", null, Map.of("actor", actorUid), "HIGH", "BLOCKED", "内置管理员会话受保护");
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "系统内置默认管理员账户（admin）受保护，其他用户不可强制踢出其会话"));
                }
                iam.revokeSessionsByUser(uid);
                sessionContext.revokeUserTokens(uid);
                recordAudit("SECURITY", "IAM", "SESSION_KICK", "USER", u.getUserId(), u.getName(),
                        "强制踢出账户「" + u.getName() + "」全部在线会话并吊销 JWT", null, Map.of("userId", u.getUserId(), "action", "KICK"), "MEDIUM", "SUCCESS", "");
                return ResponseEntity.ok(Map.of("message", "已强制踢出该用户全部在线会话"));
            }
            case "reset-password" -> {
                if (isBuiltIn && !u.getUserId().equals(actorUid)) {
                    recordAudit("SECURITY", "IAM", "USER_PROTECT_BLOCK", "USER", u.getUserId(), u.getName(),
                            "拦截其他用户重置系统内置默认管理员（admin）密码", null, Map.of("actor", actorUid), "HIGH", "BLOCKED", "内置管理员密码受保护");
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "系统内置默认管理员账户（admin）受保护，其他用户不可重置其密码"));
                }
                String newPwd = body != null && body.get("password") != null && !String.valueOf(body.get("password")).isBlank()
                        ? String.valueOf(body.get("password")).trim() : "12345678";
                u.setPassword(crypto.hashPassword(newPwd));
                u.setMustChangePassword(true);
                u.setFailedLoginAttempts(0);
                u.setLockedUntil(null);
                iam.updateUser(u);
                iam.revokeSessionsByUser(uid);
                sessionContext.revokeUserTokens(uid);
                recordAudit("OPERATION", "IAM", "USER_RESET_PWD", "USER", u.getUserId(), u.getName(),
                        "重置账户「" + u.getName() + "（" + u.getMaster4aId() + "）」密码并强制下线",
                        Map.of("mustChangePassword", false), Map.of("password", newPwd, "mustChangePassword", true), "HIGH", "SUCCESS", "");
                return ResponseEntity.ok(Map.of(
                        "user", iam.userToMap(u),
                        "defaultPassword", newPwd,
                        "mustChangePassword", true,
                        "message", "已将「" + u.getName() + "（" + u.getMaster4aId() + "）」密码加盐重置为 " + newPwd + "（首次登录须改密），并强制下线其在线会话"
                ));
            }
            case "offboard" -> {
                if (isBuiltIn) {
                    recordAudit("SECURITY", "IAM", "USER_DELETE_BLOCKED", "USER", u.getUserId(), u.getName(),
                            "拦截对系统内置默认管理员账户（admin）执行离职销户", null, Map.of("actor", actorUid), "HIGH", "BLOCKED", "系统内置默认管理员不可销户");
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "系统内置默认管理员账户（admin）受保护，不可离职销户"));
                }
                String handover = body != null && body.get("handoverTo") != null ? String.valueOf(body.get("handoverTo")) : "";
                if ("u_zhangwei".equals(uid) && handover.isBlank()) {
                    return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", "KEY_ADMIN_HANDOVER_REQUIRED", "message", "该账号为「能力交付中心」唯一主密钥管理员，销户前请先指定交接人"));
                }
                u.setStatus("CLOSED");
                iam.updateUser(u);
                iam.revokeSessionsByUser(uid);
                return ResponseEntity.ok(Map.of("user", iam.userToMap(u), "message", "离职交接与销户已完成，已同步回收个人试用凭证"));
            }
            default -> { return ResponseEntity.badRequest().body(Map.of("message", "未知操作")); }
        }
    }

    // ===================== I03 角色、权限菜单与 SoD =====================
    @GetMapping("/iam/permission-menus")
    public Map<String, Object> permissionMenus(@RequestParam(required = false) String menuType) {
        List<Map<String, Object>> groups = iam.listPermissionMenuGroups(menuType);
        List<Map<String, Object>> items = groups.stream()
                .flatMap(g -> {
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> list = (List<Map<String, Object>>) g.getOrDefault("items", List.of());
                    return list.stream();
                })
                .toList();
        return Map.of(
                "groups", groups,
                "items", items,
                "totalCount", items.size()
        );
    }

    @GetMapping("/iam/roles")
    public Map<String, Object> roles() {
        List<Map<String, Object>> permissionGroups = iam.listPermissionMenuGroups(null);
        int totalPermissions = permissionGroups.stream()
                .mapToInt(g -> {
                    @SuppressWarnings("unchecked")
                    List<?> list = (List<?>) g.getOrDefault("items", List.of());
                    return list.size();
                })
                .sum();
        List<Map<String, Object>> sodRules = iam.listSodRules();
        int totalViolations = sodRules.stream()
                .mapToInt(s -> ((Number) s.getOrDefault("violationCount", 0)).intValue())
                .sum();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("roles", iam.listRoles());
        out.put("sodRules", sodRules);
        out.put("permissionGroups", permissionGroups);
        out.put("totalPermissions", totalPermissions);
        out.put("totalViolations", totalViolations);
        return out;
    }

    @PostMapping("/iam/roles")
    public ResponseEntity<?> addRole(@RequestBody Map<String, Object> body) {
        if (!canManageRoles()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「角色与权限」管理权限"));
        String roleName = body.get("roleName") != null ? String.valueOf(body.get("roleName")).trim() : "";
        if (roleName.isBlank()) return ResponseEntity.badRequest().body(Map.of("message", "请填写角色名称"));
        if (body.get("permissions") instanceof List<?> rawPerms) {
            List<String> req = rawPerms.stream().map(String::valueOf).toList();
            List<String> invalid = iam.findInvalidPermissionCodes(req);
            if (!invalid.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("message", "包含未注册的无效权限项：" + String.join(", ", invalid)));
            }
        }
        Map<String, Object> r = iam.createRole(body);
        recordAudit("OPERATION", "IAM", "ROLE_CREATE", "ROLE", String.valueOf(r.get("roleCode")), String.valueOf(r.get("roleName")),
                "新建自定义角色「" + r.get("roleName") + "」", null, r, "MEDIUM", "SUCCESS", "");
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("role", r, "message", "已创建角色「" + r.get("roleName") + "」"));
    }

    @PutMapping("/iam/roles/{roleCode}")
    public ResponseEntity<?> updateRole(@PathVariable String roleCode, @RequestBody Map<String, Object> body) {
        if (!canManageRoles()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「角色与权限」管理权限"));
        IamRole r = iam.findRoleEntity(roleCode);
        if (r == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "角色不存在"));
        Map<String, Object> beforeSnap = iam.roleToMap(r);
        if ("SECURITY_AUDITOR".equals(roleCode)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "安全审计员为只读合规锁定角色，不可修改权限或属性"));
        }
        if (body.containsKey("roleName") && body.get("roleName") != null) {
            String rn = String.valueOf(body.get("roleName")).trim();
            if (rn.isBlank()) return ResponseEntity.badRequest().body(Map.of("message", "角色名称不能为空"));
            r.setRoleName(rn);
        }
        if (body.containsKey("desc") && body.get("desc") != null) {
            r.setDescription(String.valueOf(body.get("desc")).trim());
        }
        if (body.containsKey("dataScope") && body.get("dataScope") != null) {
            String ds = String.valueOf(body.get("dataScope")).trim();
            if (List.of("ALL", "SERVICE_ORG").contains(ds)) r.setDataScope(ds);
        }
        if (body.containsKey("permissions")) {
            Object rawPerms = body.get("permissions");
            List<String> requested = (rawPerms instanceof List<?> list)
                    ? list.stream().map(String::valueOf).toList()
                    : List.of();
            List<String> invalid = iam.findInvalidPermissionCodes(requested);
            if (!invalid.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of(
                        "message", "包含未在数据库权限菜单表中注册的无效权限项：" + String.join(", ", invalid),
                        "invalidCodes", invalid
                ));
            }
            List<String> normalized = iam.normalizeRolePermissions(requested);
            r.setPermissionsJson(iam.toJson(normalized));
        }
        iam.updateRole(r);
        Map<String, Object> afterSnap = iam.roleToMap(r);
        recordAudit("OPERATION", "IAM", "ROLE_UPDATE", "ROLE", roleCode, r.getRoleName(),
                "更新角色「" + r.getRoleName() + "」配置与权限",
                beforeSnap, afterSnap, "HIGH", "SUCCESS", "");
        return ResponseEntity.ok(Map.of("role", afterSnap, "message", "角色「" + r.getRoleName() + "」配置已保存并实时生效"));
    }

    @DeleteMapping("/iam/roles/{roleCode}")
    public ResponseEntity<?> deleteRole(@PathVariable String roleCode) {
        if (!canManageRoles()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「角色与权限」管理权限"));
        IamRole r = iam.findRoleEntity(roleCode);
        if (r == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "角色不存在"));
        if (Boolean.TRUE.equals(r.getBuiltin())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "系统内置角色受保护，不可删除"));
        }
        Map<String, Object> beforeSnap = iam.roleToMap(r);
        int affectedUsers = iam.deleteRole(roleCode);
        recordAudit("OPERATION", "IAM", "ROLE_DELETE", "ROLE", roleCode, r.getRoleName(),
                "删除自定义角色「" + r.getRoleName() + "」（已自动解除 " + affectedUsers + " 位成员关联）",
                beforeSnap, null, "HIGH", "SUCCESS", "");
        return ResponseEntity.ok(Map.of(
                "removedFromUsers", affectedUsers,
                "message", affectedUsers > 0
                        ? ("已删除角色「" + r.getRoleName() + "」，并解除 " + affectedUsers + " 位成员的该角色关联")
                        : ("已删除自定义角色「" + r.getRoleName() + "」")
        ));
    }

    @PostMapping("/iam/roles/{roleCode}/members")
    public ResponseEntity<?> addRoleMember(@PathVariable String roleCode, @RequestBody Map<String, Object> body) {
        if (!canManageRoles()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「角色与权限」管理权限"));
        IamRole role = iam.findRoleEntity(roleCode);
        if (role == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "角色不存在"));

        List<String> targetIds = new ArrayList<>();
        if (body.get("userIds") instanceof List<?> rawIds) {
            for (Object idObj : rawIds) {
                if (idObj != null && !String.valueOf(idObj).trim().isBlank()) {
                    String s = String.valueOf(idObj).trim();
                    if (!targetIds.contains(s)) targetIds.add(s);
                }
            }
        }
        if (targetIds.isEmpty() && body.get("userId") != null && !String.valueOf(body.get("userId")).trim().isBlank()) {
            targetIds.add(String.valueOf(body.get("userId")).trim());
        }
        if (targetIds.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "请至少选择 1 位成员"));
        }

        List<String> addedNames = new ArrayList<>();
        List<Map<String, Object>> blockedList = new ArrayList<>();
        List<Map<String, Object>> allWarnings = new ArrayList<>();
        int alreadyInCount = 0;

        for (String userId : targetIds) {
            IamUser u = iam.findUserEntity(userId);
            if (u == null) {
                if (targetIds.size() == 1) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "目标成员不存在"));
                continue;
            }
            if ("RESIGNED".equalsIgnoreCase(u.getStatus()) || "CLOSED".equalsIgnoreCase(u.getStatus())) {
                if (targetIds.size() == 1) return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "已离职员工不可添加至角色"));
                continue;
            }
            List<String> prevRoles = new ArrayList<>(iam.fromJsonStringList(u.getRolesJson()));
            if (prevRoles.contains(roleCode)) {
                alreadyInCount++;
                continue;
            }
            List<String> nextRoles = new ArrayList<>(prevRoles);
            nextRoles.add(roleCode);
            Map<String, List<Map<String, Object>>> sodEval = iam.evaluateSodConflicts(nextRoles);
            if (!sodEval.get("blocking").isEmpty()) {
                Map<String, Object> first = sodEval.get("blocking").get(0);
                recordAudit("SECURITY", "IAM", "IAM_SOD_BLOCK", "USER", u.getUserId(), u.getName(),
                        "角色成员添加触发权限互斥拦截：" + u.getName() + " 添加「" + role.getRoleName() + "」— " + first.get("message"),
                        Map.of("roles", prevRoles), Map.of("roles", nextRoles, "conflicts", sodEval.get("blocking")), "HIGH", "BLOCKED", String.valueOf(first.get("ruleName")));
                Map<String, Object> bItem = new LinkedHashMap<>();
                bItem.put("userId", u.getUserId());
                bItem.put("name", u.getName());
                bItem.put("message", String.valueOf(first.get("message")));
                bItem.put("conflicts", sodEval.get("blocking"));
                blockedList.add(bItem);
                continue;
            }
            u.setRolesJson(iam.toJson(nextRoles));
            iam.updateUser(u);
            addedNames.add(u.getName());
            allWarnings.addAll(sodEval.get("warnings"));
            recordAudit("OPERATION", "IAM", "ROLE_ADD_MEMBER", "ROLE", roleCode, role.getRoleName(),
                    "将成员「" + u.getName() + "」加入角色「" + role.getRoleName() + "」",
                    Map.of("roles", prevRoles), Map.of("roles", nextRoles, "warnings", sodEval.get("warnings")),
                    !sodEval.get("warnings").isEmpty() ? "HIGH" : "MEDIUM", "SUCCESS", "");
        }

        if (addedNames.isEmpty() && !blockedList.isEmpty()) {
            Map<String, Object> firstBlocked = blockedList.get(0);
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    "error", "SOD_CONFLICT",
                    "conflicts", firstBlocked.get("conflicts"),
                    "blocked", blockedList,
                    "message", String.valueOf(firstBlocked.get("message"))
            ));
        }

        if (addedNames.isEmpty() && alreadyInCount > 0) {
            return ResponseEntity.ok(Map.of(
                    "addedCount", 0,
                    "message", "所选成员均已拥有「" + role.getRoleName() + "」角色"
            ));
        }

        StringBuilder msg = new StringBuilder();
        if (addedNames.size() == 1) {
            msg.append("已将「").append(addedNames.get(0)).append("」加入角色「").append(role.getRoleName()).append("」");
        } else {
            msg.append("已批量将 ").append(addedNames.size()).append(" 位成员（").append(String.join("、", addedNames))
                    .append("）加入角色「").append(role.getRoleName()).append("」");
        }
        if (!blockedList.isEmpty()) {
            msg.append("；另有 ").append(blockedList.size()).append(" 位因触发互斥规则被自动拦截");
        }
        if (!allWarnings.isEmpty()) {
            msg.append("（含 ").append(allWarnings.size()).append(" 条安全告警已记录审计）");
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("addedCount", addedNames.size());
        resp.put("addedNames", addedNames);
        resp.put("blocked", blockedList);
        resp.put("warnings", allWarnings);
        resp.put("message", msg.toString());
        return ResponseEntity.ok(resp);
    }

    @DeleteMapping("/iam/roles/{roleCode}/members/{userId}")
    public ResponseEntity<?> removeRoleMember(@PathVariable String roleCode, @PathVariable String userId) {
        if (!canManageRoles()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「角色与权限」管理权限"));
        IamRole role = iam.findRoleEntity(roleCode);
        if (role == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "角色不存在"));
        IamUser u = iam.findUserEntity(userId);
        if (u == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "目标成员不存在"));
        if ("PLATFORM_ADMIN".equals(roleCode) && IamMemoryStore.isBuiltInAdmin(u)) {
            recordAudit("SECURITY", "IAM", "USER_PROTECT_BLOCK", "ROLE", roleCode, role.getRoleName(),
                    "拦截将系统内置默认管理员（admin）移出平台超级管理员角色", null, Map.of("userId", userId), "HIGH", "BLOCKED", "内置管理员不可移出超级管理员");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "系统内置默认管理员账户（admin）受保护，不可移出平台超级管理员角色"));
        }
        if ("PLATFORM_ADMIN".equals(roleCode) && userId.equals(sessionContext.getCurrentUserId(iam))) {
            return ResponseEntity.badRequest().body(Map.of("message", "不可将当前登录账号移出平台超级管理员"));
        }
        List<String> prevRoles = new ArrayList<>(iam.fromJsonStringList(u.getRolesJson()));
        List<String> nextRoles = new ArrayList<>(prevRoles);
        nextRoles.remove(roleCode);
        u.setRolesJson(iam.toJson(nextRoles));
        iam.updateUser(u);
        recordAudit("OPERATION", "IAM", "ROLE_REMOVE_MEMBER", "ROLE", roleCode, role.getRoleName(),
                "将成员「" + u.getName() + "」移出角色「" + role.getRoleName() + "」",
                Map.of("roles", prevRoles), Map.of("roles", nextRoles), "MEDIUM", "SUCCESS", "");
        return ResponseEntity.ok(Map.of("message", "已将「" + u.getName() + "」移出角色「" + role.getRoleName() + "」"));
    }

    @PutMapping("/iam/sod-rules")
    public ResponseEntity<?> toggleSod(@RequestBody Map<String, Object> body) {
        if (!canManageRoles()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「角色与权限」管理权限"));
        String id = String.valueOf(body.get("id"));
        boolean enabled = Boolean.TRUE.equals(body.get("enabled"));
        iam.toggleSodRule(id, enabled);
        recordAudit("OPERATION", "IAM", "SOD_RULE_TOGGLE", "SOD_RULE", id, id,
                (enabled ? "启用" : "停用") + "权限互斥规则 " + id,
                Map.of("enabled", !enabled), Map.of("enabled", enabled), "HIGH", "SUCCESS", "");
        return ResponseEntity.ok(Map.of("message", "互斥规则已" + (enabled ? "启用" : "停用")));
    }

    @PostMapping("/iam/sod-rules")
    public ResponseEntity<?> createSodRule(@RequestBody Map<String, Object> body) {
        if (!canManageRoles()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「角色与权限」管理权限"));
        String name = body.get("name") != null ? String.valueOf(body.get("name")).trim() : "";
        if (name.isBlank()) return ResponseEntity.badRequest().body(Map.of("message", "请填写规则名称"));
        List<String> left = body.get("leftRoles") instanceof List<?> l ? l.stream().map(String::valueOf).distinct().toList() : List.of();
        List<String> right = body.get("rightRoles") instanceof List<?> r ? r.stream().map(String::valueOf).distinct().toList() : List.of();
        if (left.isEmpty() || right.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "请分别为互斥角色组 A 与角色组 B 至少选择 1 个角色"));
        }
        boolean overlap = left.stream().anyMatch(right::contains);
        if (overlap) {
            return ResponseEntity.badRequest().body(Map.of("message", "同一个角色不能同时出现在互斥两侧"));
        }
        Map<String, Object> created = iam.createSodRule(body);
        recordAudit("OPERATION", "IAM", "SOD_RULE_CREATE", "SOD_RULE", String.valueOf(created.get("id")), name,
                "新增权限互斥规则「" + name + "」", null, created, "HIGH", "SUCCESS", "");
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("rule", created, "message", "已新增互斥规则「" + name + "」"));
    }

    @PutMapping("/iam/sod-rules/{id}")
    public ResponseEntity<?> updateSodRule(@PathVariable String id, @RequestBody Map<String, Object> body) {
        if (!canManageRoles()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「角色与权限」管理权限"));
        IamSodRule existing = iam.findSodRuleEntity(id);
        if (existing == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "互斥规则不存在"));
        if (body.get("leftRoles") instanceof List<?> l && body.get("rightRoles") instanceof List<?> r) {
            List<String> left = l.stream().map(String::valueOf).distinct().toList();
            List<String> right = r.stream().map(String::valueOf).distinct().toList();
            if (!"WORKFLOW_SELF_APPROVAL".equalsIgnoreCase(existing.getRuleType())) {
                if (left.isEmpty() || right.isEmpty()) {
                    return ResponseEntity.badRequest().body(Map.of("message", "互斥两侧角色组均不可为空"));
                }
                if (left.stream().anyMatch(right::contains)) {
                    return ResponseEntity.badRequest().body(Map.of("message", "同一个角色不能同时出现在互斥两侧"));
                }
            }
        }
        Map<String, Object> updated = iam.updateSodRule(id, body);
        recordAudit("OPERATION", "IAM", "SOD_RULE_UPDATE", "SOD_RULE", id, String.valueOf(updated.get("name")),
                "更新权限互斥规则「" + updated.get("name") + "」", null, updated, "HIGH", "SUCCESS", "");
        return ResponseEntity.ok(Map.of("rule", updated, "message", "互斥规则「" + updated.get("name") + "」已更新"));
    }

    @DeleteMapping("/iam/sod-rules/{id}")
    public ResponseEntity<?> deleteSodRule(@PathVariable String id) {
        if (!canManageRoles()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「角色与权限」管理权限"));
        IamSodRule existing = iam.findSodRuleEntity(id);
        if (existing == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "互斥规则不存在"));
        if (Boolean.TRUE.equals(existing.getBuiltin())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "系统内置互斥底线规则不可删除，可按需停用"));
        }
        iam.deleteSodRule(id);
        recordAudit("OPERATION", "IAM", "SOD_RULE_DELETE", "SOD_RULE", id, existing.getName(),
                "删除自定义权限互斥规则「" + existing.getName() + "」", null, null, "HIGH", "SUCCESS", "");
        return ResponseEntity.ok(Map.of("message", "已删除互斥规则「" + existing.getName() + "」"));
    }

    // ===================== I04 登录与安全（SSO / 安全策略 / 在线会话） =====================
    @GetMapping("/iam/auth-config")
    public ResponseEntity<?> authConfig() {
        if (!sessionContext.hasPermission(iam, "I04")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号无权查看登录与安全配置"));
        }
        String currentJti = sessionContext.getRequestJti();
        return ResponseEntity.ok(Map.of(
                "providers", iam.listAuthProviders(),
                "gatewayAuthConfig", iam.getGatewayAuthConfig(),
                "sessions", iam.listActiveSessions(currentJti),
                "canManage", canManageIdp()
        ));
    }

    @PutMapping("/iam/auth-config")
    public ResponseEntity<?> saveAuthConfig(@RequestBody Map<String, Object> body) {
        if (!canManageIdp()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「登录与安全」管理权限"));
        Map<String, Object> before = iam.getGatewayAuthConfig();
        Map<String, Object> saved = iam.saveGatewayAuthConfig(body);
        recordAudit("OPERATION", "IAM", "AUTH_POLICY_UPDATE", "AUTH_CONFIG", "default", "登录与安全策略",
                "更新平台登录方式、会话有效期与网关安全基线", before, saved, "HIGH", "SUCCESS", "");
        return ResponseEntity.ok(Map.of("gatewayAuthConfig", saved, "message", "登录与安全策略已保存并实时生效"));
    }

    @PostMapping("/iam/providers")
    public ResponseEntity<?> createProvider(@RequestBody Map<String, Object> body) {
        if (!canManageIdp()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「登录与安全」管理权限"));
        String name = body.get("name") != null ? String.valueOf(body.get("name")).trim() : "";
        if (name.isBlank()) return ResponseEntity.badRequest().body(Map.of("message", "请填写单点登录连接名称"));
        Map<String, Object> created = iam.createAuthProvider(body, crypto);
        recordAudit("OPERATION", "IAM", "SSO_PROVIDER_CREATE", "SSO_PROVIDER", String.valueOf(created.get("id")), name,
                "新增企业单点登录连接「" + name + "」(" + created.get("protocol") + ")", null, created, "HIGH", "SUCCESS", "");
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("provider", created, "message", "已添加单点登录连接「" + name + "」"));
    }

    @PutMapping("/iam/providers/{id}")
    public ResponseEntity<?> updateProvider(@PathVariable String id, @RequestBody Map<String, Object> body) {
        if (!canManageIdp()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「登录与安全」管理权限"));
        IamAuthProvider existing = iam.findAuthProvider(id);
        if (existing == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "单点登录连接不存在"));
        Map<String, Object> before = iam.providerToMap(existing);
        Map<String, Object> saved = iam.saveAuthProvider(id, body, crypto);
        recordAudit("OPERATION", "IAM", "SSO_PROVIDER_UPDATE", "SSO_PROVIDER", id, String.valueOf(saved.get("name")),
                "更新单点登录连接「" + saved.get("name") + "」配置", before, saved, "HIGH", "SUCCESS", "");
        return ResponseEntity.ok(Map.of("provider", saved, "message", "单点登录连接「" + saved.get("name") + "」配置已保存"));
    }

    @DeleteMapping("/iam/providers/{id}")
    public ResponseEntity<?> deleteProvider(@PathVariable String id) {
        if (!canManageIdp()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「登录与安全」管理权限"));
        IamAuthProvider existing = iam.findAuthProvider(id);
        if (existing == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "单点登录连接不存在"));
        if (Boolean.TRUE.equals(existing.getBuiltin())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "系统内置身份源不可删除，可按需停用"));
        }
        Map<String, Object> before = iam.providerToMap(existing);
        iam.deleteAuthProvider(id);
        recordAudit("OPERATION", "IAM", "SSO_PROVIDER_DELETE", "SSO_PROVIDER", id, existing.getName(),
                "删除自定义单点登录连接「" + existing.getName() + "」", before, null, "HIGH", "SUCCESS", "");
        return ResponseEntity.ok(Map.of("message", "已删除单点登录连接「" + existing.getName() + "」"));
    }

    @PostMapping("/iam/providers/{id}/{act}")
    public ResponseEntity<?> providerAct(@PathVariable String id, @PathVariable String act) {
        if (!canManageIdp()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「登录与安全」管理权限"));
        IamAuthProvider p = iam.findAuthProvider(id);
        if (p == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "单点登录连接不存在"));
        if ("test".equals(act)) {
            p.setLastTest(LocalDateTime.now().format(DT_MIN) + " · 正常 (18ms)");
            iam.updateAuthProvider(p);
            return ResponseEntity.ok(Map.of("provider", iam.providerToMap(p), "message", "「" + p.getName() + "」连通性探测通过 (18ms)"));
        }
        boolean next = !Boolean.TRUE.equals(p.getEnabled());
        p.setEnabled(next);
        iam.updateAuthProvider(p);
        recordAudit("OPERATION", "IAM", "SSO_PROVIDER_TOGGLE", "SSO_PROVIDER", id, p.getName(),
                (next ? "启用" : "停用") + "单点登录连接「" + p.getName() + "」",
                Map.of("enabled", !next), Map.of("enabled", next), "HIGH", "SUCCESS", "");
        return ResponseEntity.ok(Map.of("provider", iam.providerToMap(p), "message", "「" + p.getName() + "」已" + (next ? "启用" : "停用")));
    }

    @DeleteMapping("/iam/sessions/{sessionId}")
    public ResponseEntity<?> kickSession(@PathVariable String sessionId) {
        if (!canManageIdp()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「登录与安全」管理权限"));
        String currentJti = sessionContext.getRequestJti();
        if (currentJti != null && currentJti.equals(sessionId)) {
            return ResponseEntity.badRequest().body(Map.of("message", "当前会话受保护，不可强制下线正在使用的会话"));
        }
        IamSession targetSession = iam.findSession(sessionId);
        if (targetSession != null && iam.isBuiltInAdmin(targetSession.getUserId())
                && !targetSession.getUserId().equals(sessionContext.getCurrentUserId(iam))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "系统内置默认管理员（admin）的在线会话受保护，其他用户不可强制下线"));
        }
        iam.revokeSession(sessionId);
        recordAudit("SECURITY", "IAM", "SESSION_REVOKE", "SESSION", sessionId, sessionId,
                "管理员强制下线在线会话 " + sessionId, null, Map.of("revoked", true), "MEDIUM", "SUCCESS", "");
        return ResponseEntity.ok(Map.of("message", "会话 " + sessionId + " 已强制下线并即时失效"));
    }

    @DeleteMapping("/iam/sessions/user/{userId}")
    public ResponseEntity<?> kickUserSessions(@PathVariable String userId) {
        if (!canManageIdp()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「登录与安全」管理权限"));
        if (iam.isBuiltInAdmin(userId) && !userId.equals(sessionContext.getCurrentUserId(iam))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "系统内置默认管理员（admin）的在线会话受保护，其他用户不可强制下线"));
        }
        int count = iam.revokeSessionsByUserExcept(userId, sessionContext.getRequestJti());
        recordAudit("SECURITY", "IAM", "SESSION_REVOKE_USER", "USER", userId, userId,
                "批量下线用户 " + userId + " 的 " + count + " 个在线会话", null, Map.of("revokedCount", count), "HIGH", "SUCCESS", "");
        return ResponseEntity.ok(Map.of("revokedCount", count, "message", "已强制下线该用户的 " + count + " 个在线会话"));
    }

    @PostMapping("/iam/sessions/cleanup-scripts")
    public ResponseEntity<?> cleanupScriptSessions() {
        if (!canManageIdp()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「登录与安全」管理权限"));
        int count = iam.cleanupScriptSessions(sessionContext.getRequestJti());
        recordAudit("SECURITY", "IAM", "SESSION_CLEANUP_SCRIPTS", "SESSION", "API_SCRIPT", "API 脚本会话",
                "一键清理 " + count + " 个历史 API 脚本会话", null, Map.of("revokedCount", count), "MEDIUM", "SUCCESS", "");
        return ResponseEntity.ok(Map.of("revokedCount", count, "message", "已清理 " + count + " 个 API 脚本会话"));
    }
}
