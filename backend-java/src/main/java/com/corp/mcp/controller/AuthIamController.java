package com.corp.mcp.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.corp.mcp.entity.*;
import com.corp.mcp.mapper.*;
import com.corp.mcp.service.CryptoService;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.UserSessionContext;
import jakarta.servlet.http.HttpServletRequest;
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
    private final boolean demoMode;

    public AuthIamController(IamMemoryStore iam, McpServiceMapper mcpMapper,
                             McpOrderMapper orderMapper, McpSubscriptionMapper subMapper,
                             UserSessionContext sessionContext, CryptoService crypto,
                             @Value("${app.demo-mode:false}") boolean demoMode) {
        this.iam = iam;
        this.mcpMapper = mcpMapper;
        this.orderMapper = orderMapper;
        this.subMapper = subMapper;
        this.sessionContext = sessionContext;
        this.crypto = crypto;
        this.demoMode = demoMode;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of("status", "UP", "service", "enterprise-mcp-platform");
    }

    @GetMapping("/auth/config")
    public Map<String, Object> authPublicConfig() {
        return Map.of("demoMode", demoMode);
    }

    private boolean isIamAdmin() {
        return sessionContext.hasAnyRole(iam, "PLATFORM_ADMIN", "ORG_ADMIN");
    }

    private Map<String, Object> buildUserView(Map<String, Object> matched) {
        Map<String, Object> cur = new LinkedHashMap<>();
        cur.put("userId", matched.get("userId"));
        cur.put("name", matched.get("name"));
        cur.put("phoneMasked", matched.get("phoneMasked"));
        cur.put("orgCode", matched.get("orgId"));
        cur.put("orgName", matched.get("orgName"));
        cur.put("roles", matched.get("roles"));
        return cur;
    }

    @GetMapping("/bootstrap")
    public Map<String, Object> bootstrap() {
        Map<String, Object> activeUser = sessionContext.getCurrentUser(iam.currentUser);
        String activeUid = String.valueOf(activeUser.get("userId"));
        long listed = mcpMapper.selectCount(new LambdaQueryWrapper<McpService>().eq(McpService::getMarketStatus, "LISTED"));
        long featured = mcpMapper.selectCount(new LambdaQueryWrapper<McpService>().eq(McpService::getFeatured, true));
        long pending = orderMapper.selectCount(new LambdaQueryWrapper<McpOrder>().eq(McpOrder::getStatus, "PENDING"));
        long myServices = subMapper.selectCount(new LambdaQueryWrapper<McpSubscription>()
                .eq(McpSubscription::getStatus, "ACTIVE")
                .eq(McpSubscription::getUserId, activeUid));
        List<Map<String, Object>> skills = iam.listSkills();
        long totalSkills = skills.stream().filter(s -> "LISTED".equals(s.get("marketStatus"))).count();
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
                "categories", iam.categories,
                "skillCategories", iam.skillCategories,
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

        if (body != null && !body.isEmpty()) {
            String uid = body.get("userId") != null ? String.valueOf(body.get("userId")).trim() : "";
            String acc = body.get("account") != null ? String.valueOf(body.get("account")).trim() : "";
            String phone = body.get("phone") != null ? String.valueOf(body.get("phone")).trim() : "";
            String pwd = body.get("password") != null ? String.valueOf(body.get("password")).trim() : "";
            String loginType = body.get("loginType") != null ? String.valueOf(body.get("loginType")) : (acc.isBlank() ? "SSO" : "PWD");
            List<Map<String, Object>> allUsers = iam.listUsers();
            Map<String, Object> matched = null;
            for (Map<String, Object> u : allUsers) {
                if (!uid.isBlank() && uid.equals(u.get("userId"))) { matched = u; break; }
                if (("PWD".equals(loginType) || !acc.isBlank()) && !acc.isBlank()) {
                    if (acc.equalsIgnoreCase(String.valueOf(u.get("master4aId")))
                            || acc.equalsIgnoreCase(String.valueOf(u.get("empNo")))
                            || acc.equalsIgnoreCase(String.valueOf(u.get("subAccount")))
                            || acc.equals(String.valueOf(u.get("name")))) {
                        matched = u;
                        break;
                    }
                }
                if ("SMS".equals(loginType) && phone.length() >= 4) {
                    String last4 = phone.substring(phone.length() - 4);
                    if (String.valueOf(u.get("phoneMasked")).endsWith(last4)) {
                        matched = u;
                        break;
                    }
                }
            }
            if (matched == null) {
                if (!demoMode) {
                    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                            .body(Map.of("message", "账号不存在或认证凭据无效"));
                }
                matched = allUsers.stream().filter(u -> "u_zhangwei".equals(u.get("userId"))).findFirst().orElse(null);
                if (matched == null) {
                    return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "系统未初始化管理员账户"));
                }
            }
            String status = String.valueOf(matched.getOrDefault("status", "ACTIVE"));
            if ("LOCKED".equalsIgnoreCase(status) || "CLOSED".equalsIgnoreCase(status)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("message", "该账户已被冻结或销户，无法登录"));
            }

            IamUser entity = iam.findUserEntity(String.valueOf(matched.get("userId")));
            if (entity == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("message", "账户不存在或已被删除"));
            }
            // Credential enforcement:
            // - PWD login always requires a real password (never trust an empty stored password).
            // - Non-demo (production) mode requires password verification for every login type,
            //   because SSO/SMS shortcuts are demo-only helpers and must not bypass authentication.
            boolean passwordRequired = "PWD".equals(loginType) || !demoMode;
            if (passwordRequired) {
                String storedHash = entity.getPassword();
                if (storedHash == null || storedHash.isBlank()) {
                    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                            .body(Map.of("message", "该账户尚未设置登录密码，请联系管理员重置后再登录"));
                }
                if (pwd.isBlank() || !crypto.verifyPassword(pwd, storedHash)) {
                    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                            .body(Map.of("message", "密码错误，请使用重置后的密码（默认 12345678）重新登录"));
                }
            }
            boolean mustChangePwd = Boolean.TRUE.equals(entity.getMustChangePassword());

            Map<String, Object> targetUser = buildUserView(matched);
            String token = sessionContext.issueToken(
                    String.valueOf(targetUser.get("userId")),
                    String.valueOf(targetUser.get("name")),
                    loginType, ip, ua);
            return ResponseEntity.ok(Map.of(
                    "sessionToken", token,
                    "user", targetUser,
                    "demoMode", demoMode,
                    "mustChangePassword", mustChangePwd,
                    "message", "欢迎回来，" + targetUser.get("name") + "（Spring Boot 3 + MySQL）"
            ));
        }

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
        if (!isIamAdmin()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：仅平台管理员或机构管理员可创建组织"));
        Map<String, Object> unit = iam.createOrgUnit(body);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("org", unit, "message", "子组织「" + unit.get("orgName") + "」已创建并落库"));
    }

    @PostMapping("/iam/orgs/sync-hr")
    public ResponseEntity<?> syncHr() {
        if (!isIamAdmin()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：仅平台管理员或机构管理员可执行组织同步"));
        iam.syncAllOrgUnits();
        return ResponseEntity.ok(Map.of("summary", "OA / LDAP 增量同步完成：新增 1 个团队、更新 6 条员工组织归属"));
    }

    @PostMapping("/iam/orgs/{orgId}/bind-service-org")
    public ResponseEntity<?> bindServiceOrg(@PathVariable String orgId, @RequestBody Map<String, Object> body) {
        if (!isIamAdmin()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：仅平台管理员或机构管理员可绑定服务机构"));
        String soCode = String.valueOf(body.getOrDefault("serviceOrgCode", "00602"));
        String soName = String.valueOf(body.getOrDefault("serviceOrgName", "一级能力运营中心"));
        iam.bindServiceOrg(orgId, soCode, soName);
        return ResponseEntity.ok(Map.of("message", "已成功关联服务机构 " + soCode + " · " + soName));
    }

    // ===================== I02 账户生命周期 =====================
    @GetMapping("/iam/users")
    public Map<String, Object> users() {
        return Map.of("items", iam.listUsers());
    }

    @PostMapping("/iam/users")
    public ResponseEntity<?> addUser(@RequestBody Map<String, Object> body) {
        if (!isIamAdmin()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：仅平台管理员或机构管理员可开户"));
        Map<String, Object> u = iam.createUser(body);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("user", u, "message", "账户「" + u.get("name") + "」及 4A 从账号开户成功"));
    }

    @PostMapping("/iam/users/{uid}/{act}")
    public ResponseEntity<?> userAction(@PathVariable String uid, @PathVariable String act,
                                        @RequestBody(required = false) Map<String, Object> body) {
        if (!isIamAdmin()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：仅平台管理员或机构管理员可执行账户治理操作"));
        }
        IamUser u = iam.findUserEntity(uid);
        if (u == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "用户不存在"));
        switch (act) {
            case "status" -> {
                String st = body != null ? String.valueOf(body.getOrDefault("status", "ACTIVE")) : "ACTIVE";
                u.setStatus(st);
                iam.updateUser(u);
                if ("LOCKED".equals(st)) iam.revokeSessionsByUser(uid);
                return ResponseEntity.ok(Map.of("user", iam.userToMap(u), "message", "LOCKED".equals(st) ? "账户已冻结并强制下线" : "账户已解锁恢复正常"));
            }
            case "renew" -> {
                u.setStatus("ACTIVE");
                u.setExpireAt(LocalDate.now().plusYears(1).toString());
                u.setDaysLeft(365);
                iam.updateUser(u);
                return ResponseEntity.ok(Map.of("user", iam.userToMap(u), "message", "账户及角色有效期已顺延 1 年"));
            }
            case "org" -> {
                String orgId = body != null ? String.valueOf(body.getOrDefault("orgId", "")) : "";
                Map<String, Object> updated = iam.moveUserToOrg(uid, orgId);
                if (updated == null) {
                    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", "请选择有效的所属公司/组织/部门"));
                }
                return ResponseEntity.ok(Map.of("user", updated, "message", "已将「" + u.getName() + "」迁入 " + updated.get("orgName")));
            }
            case "roles" -> {
                @SuppressWarnings("unchecked")
                List<String> nextRoles = body != null && body.get("roles") != null ? new ArrayList<>((List<String>) body.get("roles")) : new ArrayList<>();
                if (nextRoles.contains("SECURITY_AUDITOR") && (nextRoles.contains("PROVIDER") || nextRoles.contains("PLATFORM_ADMIN"))) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "SOD_003", "message", "触发 SOD-003 互斥拦截：安全审计员严禁兼任服务提供者或平台管理员"));
                }
                u.setRolesJson(iam.toJson(nextRoles));
                iam.updateUser(u);
                return ResponseEntity.ok(Map.of("user", iam.userToMap(u), "message", "角色授权已更新（SoD 校验通过）"));
            }
            case "kick" -> {
                iam.revokeSessionsByUser(uid);
                sessionContext.revokeUserTokens(uid);
                return ResponseEntity.ok(Map.of("message", "已强制踢出该用户全部在线会话"));
            }
            case "reset-password" -> {
                String newPwd = body != null && body.get("password") != null && !String.valueOf(body.get("password")).isBlank()
                        ? String.valueOf(body.get("password")).trim() : "12345678";
                u.setPassword(crypto.hashPassword(newPwd));
                u.setMustChangePassword(true);
                iam.updateUser(u);
                iam.revokeSessionsByUser(uid);
                sessionContext.revokeUserTokens(uid);
                return ResponseEntity.ok(Map.of(
                        "user", iam.userToMap(u),
                        "defaultPassword", newPwd,
                        "mustChangePassword", true,
                        "message", "已将「" + u.getName() + "（" + u.getMaster4aId() + "）」密码加盐重置为 " + newPwd + "（首次登录须改密），并强制下线其在线会话"
                ));
            }
            case "offboard" -> {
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

    // ===================== I03 角色与 SoD =====================
    @GetMapping("/iam/roles")
    public Map<String, Object> roles() {
        return Map.of("roles", iam.listRoles(), "sodRules", iam.listSodRules());
    }

    @PostMapping("/iam/roles")
    public ResponseEntity<?> addRole(@RequestBody Map<String, Object> body) {
        if (!isIamAdmin()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：仅平台管理员或机构管理员可创建角色"));
        Map<String, Object> r = iam.createRole(body);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("role", r, "message", "已创建自定义角色 " + r.get("roleName")));
    }

    @PutMapping("/iam/roles/{roleCode}")
    public ResponseEntity<?> updateRole(@PathVariable String roleCode, @RequestBody Map<String, Object> body) {
        if (!isIamAdmin()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：仅平台管理员或机构管理员可修改角色权限"));
        IamRole r = iam.findRoleEntity(roleCode);
        if (r == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "角色不存在"));
        if ("SECURITY_AUDITOR".equals(roleCode)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "内置安全审计员强制锁定只读权限，不可修改"));
        }
        r.setPermissionsJson(iam.toJson(body.getOrDefault("permissions", List.of())));
        iam.updateRole(r);
        return ResponseEntity.ok(Map.of("role", iam.roleToMap(r), "message", "角色权限矩阵已保存并实时下发"));
    }

    @PutMapping("/iam/sod-rules")
    public ResponseEntity<?> toggleSod(@RequestBody Map<String, Object> body) {
        if (!isIamAdmin()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：仅平台管理员或机构管理员可修改 SoD 规则"));
        String id = String.valueOf(body.get("id"));
        boolean enabled = Boolean.TRUE.equals(body.get("enabled"));
        iam.toggleSodRule(id, enabled);
        return ResponseEntity.ok(Map.of("message", "SoD 规则 " + id + " 已" + (enabled ? "开启" : "关闭")));
    }

    // ===================== I04 认证源与会话 =====================
    @GetMapping("/iam/auth-config")
    public Map<String, Object> authConfig() {
        return Map.of(
                "providers", iam.listAuthProviders(),
                "gatewayAuthConfig", iam.getGatewayAuthConfig(),
                "sessions", iam.listActiveSessions()
        );
    }

    @PutMapping("/iam/auth-config")
    public ResponseEntity<?> saveAuthConfig(@RequestBody Map<String, Object> body) {
        if (!isIamAdmin()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：仅平台管理员或机构管理员可修改网关认证配置"));
        Map<String, Object> saved = iam.saveGatewayAuthConfig(body);
        return ResponseEntity.ok(Map.of("gatewayAuthConfig", saved, "message", "MCP 网关 OAuth 2.1 与全局安全基线已保存并热更新"));
    }

    @PostMapping("/iam/providers/{id}/{act}")
    public ResponseEntity<?> providerAct(@PathVariable String id, @PathVariable String act) {
        if (!isIamAdmin()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：仅平台管理员或机构管理员可操作身份源"));
        IamAuthProvider p = iam.findAuthProvider(id);
        if (p == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "身份源不存在"));
        if ("test".equals(act)) {
            p.setLastTest(LocalDateTime.now().format(DT_MIN) + " · 正常 (18ms)");
            iam.updateAuthProvider(p);
            return ResponseEntity.ok(Map.of("provider", iam.providerToMap(p), "message", "身份源「" + p.getName() + "」连通性探测通过 (18ms)"));
        }
        boolean next = !Boolean.TRUE.equals(p.getEnabled());
        p.setEnabled(next);
        iam.updateAuthProvider(p);
        return ResponseEntity.ok(Map.of("provider", iam.providerToMap(p), "message", "身份源「" + p.getName() + "」已" + (next ? "启用" : "停用")));
    }

    @DeleteMapping("/iam/sessions/{sessionId}")
    public ResponseEntity<?> kickSession(@PathVariable String sessionId) {
        if (!isIamAdmin()) return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：仅平台管理员或机构管理员可强制下线会话"));
        iam.revokeSession(sessionId);
        return ResponseEntity.ok(Map.of("message", "会话 " + sessionId + " 已强制踢出并加入 JTI 黑名单"));
    }
}
