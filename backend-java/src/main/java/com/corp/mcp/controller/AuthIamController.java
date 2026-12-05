package com.corp.mcp.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.corp.mcp.entity.*;
import com.corp.mcp.mapper.*;
import com.corp.mcp.service.IamMemoryStore;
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

    public AuthIamController(IamMemoryStore iam, McpServiceMapper mcpMapper,
                             McpOrderMapper orderMapper, McpSubscriptionMapper subMapper) {
        this.iam = iam;
        this.mcpMapper = mcpMapper;
        this.orderMapper = orderMapper;
        this.subMapper = subMapper;
    }

    @GetMapping("/bootstrap")
    public Map<String, Object> bootstrap() {
        long listed = mcpMapper.selectCount(new LambdaQueryWrapper<McpService>().eq(McpService::getMarketStatus, "LISTED"));
        long featured = mcpMapper.selectCount(new LambdaQueryWrapper<McpService>().eq(McpService::getFeatured, true));
        long pending = orderMapper.selectCount(new LambdaQueryWrapper<McpOrder>().eq(McpOrder::getStatus, "PENDING"));
        long myServices = subMapper.selectCount(new LambdaQueryWrapper<McpSubscription>().eq(McpSubscription::getStatus, "ACTIVE"));
        long totalSkills = iam.skills.stream().filter(s -> "LISTED".equals(s.get("marketStatus"))).count();
        long officialSkills = iam.skills.stream().filter(s -> Boolean.TRUE.equals(s.get("official"))).count();
        long featuredSkills = iam.skills.stream().filter(s -> Boolean.TRUE.equals(s.get("featured"))).count();
        int totalSkillInstalls = iam.skills.stream().mapToInt(s -> ((Number) s.getOrDefault("installs", 0)).intValue()).sum();
        long withMcpSkills = iam.skills.stream().filter(s -> {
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
        counts.put("mySkills", iam.skillInstalls.size());
        counts.put("totalSkillInstalls", totalSkillInstalls);
        counts.put("withMcpSkills", withMcpSkills);

        return Map.of(
                "user", iam.currentUser,
                "categories", iam.categories,
                "skillCategories", iam.skillCategories,
                "counts", counts
        );
    }

    @PostMapping("/auth/login")
    public Map<String, Object> login(@RequestBody(required = false) Map<String, Object> body) {
        return Map.of(
                "sessionToken", "ses_java_" + UUID.randomUUID().toString().substring(0, 12),
                "user", iam.currentUser,
                "message", "欢迎回来，" + iam.currentUser.get("name") + "（Spring Boot 3 + MySQL）"
        );
    }

    @GetMapping("/auth/me")
    public Map<String, Object> me() {
        return Map.of("user", iam.currentUser);
    }

    @PostMapping("/auth/logout")
    public Map<String, Object> logout() {
        return Map.of("message", "已安全退出登录");
    }

    // ===================== I01 组织架构 =====================
    @GetMapping("/iam/orgs")
    public Map<String, Object> orgs() {
        return Map.of("orgUnits", iam.orgUnits, "serviceOrgs", iam.orgs);
    }

    @PostMapping("/iam/orgs")
    public ResponseEntity<?> addOrg(@RequestBody Map<String, Object> body) {
        String code = String.valueOf(body.getOrDefault("orgCode", "00604"));
        Map<String, Object> unit = new LinkedHashMap<>();
        unit.put("orgId", code);
        unit.put("parentId", body.getOrDefault("parentId", "006"));
        unit.put("orgCode", code);
        unit.put("orgName", body.getOrDefault("orgName", "新建研发子组织"));
        unit.put("orgPath", "/000/006/" + code + "/");
        unit.put("type", "TEAM");
        unit.put("leader", body.getOrDefault("leader", "周工"));
        unit.put("memberCount", 12);
        unit.put("source", "本地创建");
        unit.put("lastSync", LocalDateTime.now().format(DT_MIN));
        unit.put("linkedServiceOrgs", new ArrayList<>());
        iam.orgUnits.add(unit);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("org", unit, "message", "子组织「" + unit.get("orgName") + "」已创建"));
    }

    @PostMapping("/iam/orgs/sync-hr")
    public Map<String, Object> syncHr() {
        String now = LocalDateTime.now().format(DT_MIN);
        iam.orgUnits.forEach(o -> o.put("lastSync", now));
        return Map.of("summary", "OA / LDAP 增量同步完成：新增 1 个团队、更新 6 条员工组织归属");
    }

    @PostMapping("/iam/orgs/{orgId}/bind-service-org")
    public Map<String, Object> bindServiceOrg(@PathVariable String orgId, @RequestBody Map<String, Object> body) {
        String soCode = String.valueOf(body.getOrDefault("serviceOrgCode", "00602"));
        String soName = String.valueOf(body.getOrDefault("serviceOrgName", "一级能力运营中心"));
        iam.orgUnits.stream().filter(o -> orgId.equals(o.get("orgId"))).findFirst().ifPresent(o -> {
            @SuppressWarnings("unchecked")
            List<String> list = (List<String>) o.get("linkedServiceOrgs");
            if (!list.contains(soCode)) list.add(soCode);
        });
        if (iam.orgs.stream().noneMatch(o -> soCode.equals(o.get("orgCode")))) {
            iam.orgs.add(new LinkedHashMap<>(Map.of("orgCode", soCode, "orgName", soName, "deptCode", soCode.substring(0, 3), "deptName", "集团直属", "status", "ACTIVE")));
        }
        return Map.of("message", "已成功关联服务机构 " + soCode + " · " + soName);
    }

    // ===================== I02 账户生命周期 =====================
    @GetMapping("/iam/users")
    public Map<String, Object> users() {
        return Map.of("items", iam.users);
    }

    @PostMapping("/iam/users")
    public ResponseEntity<?> addUser(@RequestBody Map<String, Object> body) {
        String name = String.valueOf(body.getOrDefault("name", "新员工"));
        String m4a = String.valueOf(body.getOrDefault("master4aId", "user" + iam.users.size()));
        Map<String, Object> u = new LinkedHashMap<>();
        u.put("userId", "u_" + System.currentTimeMillis() % 100000);
        u.put("empNo", "E001" + (3100 + iam.users.size()));
        u.put("name", name);
        u.put("phoneMasked", "138****8899");
        u.put("email", m4a + "@corp.internal");
        u.put("orgId", "00601");
        u.put("orgName", "00601 · 信息技术中心");
        u.put("master4aId", m4a);
        u.put("subAccount", m4a + "_01");
        u.put("roles", new ArrayList<>(List.of("PROVIDER")));
        u.put("expireAt", LocalDate.now().plusYears(1).toString());
        u.put("daysLeft", 365);
        u.put("status", "ACTIVE");
        iam.users.add(0, u);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("user", u, "message", "账户「" + name + "」及 4A 从账号开户成功"));
    }

    @PostMapping("/iam/users/{uid}/{act}")
    public ResponseEntity<?> userAction(@PathVariable String uid, @PathVariable String act,
                                        @RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> u = iam.users.stream().filter(x -> uid.equals(x.get("userId"))).findFirst().orElse(null);
        if (u == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "用户不存在"));
        switch (act) {
            case "status" -> {
                String st = body != null ? String.valueOf(body.getOrDefault("status", "ACTIVE")) : "ACTIVE";
                u.put("status", st);
                return ResponseEntity.ok(Map.of("user", u, "message", "LOCKED".equals(st) ? "账户已冻结并强制下线" : "账户已解锁恢复正常"));
            }
            case "renew" -> {
                u.put("status", "ACTIVE");
                u.put("expireAt", LocalDate.now().plusYears(1).toString());
                u.put("daysLeft", 365);
                return ResponseEntity.ok(Map.of("user", u, "message", "账户及角色有效期已顺延 1 年"));
            }
            case "roles" -> {
                @SuppressWarnings("unchecked")
                List<String> nextRoles = body != null && body.get("roles") != null ? new ArrayList<>((List<String>) body.get("roles")) : new ArrayList<>();
                if (nextRoles.contains("SECURITY_AUDITOR") && (nextRoles.contains("PROVIDER") || nextRoles.contains("PLATFORM_ADMIN"))) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "SOD_003", "message", "触发 SOD-003 互斥拦截：安全审计员严禁兼任服务提供者或平台管理员"));
                }
                u.put("roles", nextRoles);
                return ResponseEntity.ok(Map.of("user", u, "message", "角色授权已更新（SoD 校验通过）"));
            }
            case "kick" -> {
                iam.sessions.stream().filter(s -> uid.equals(s.get("userId"))).forEach(s -> s.put("revoked", true));
                return ResponseEntity.ok(Map.of("message", "已强制踢出该用户全部在线会话"));
            }
            case "offboard" -> {
                String handover = body != null && body.get("handoverTo") != null ? String.valueOf(body.get("handoverTo")) : "";
                if ("u_zhangwei".equals(uid) && handover.isBlank()) {
                    return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", "KEY_ADMIN_HANDOVER_REQUIRED", "message", "该账号为「能力交付中心」唯一主密钥管理员，销户前请先指定交接人"));
                }
                u.put("status", "CLOSED");
                return ResponseEntity.ok(Map.of("user", u, "message", "离职交接与销户已完成，已同步回收个人试用凭证"));
            }
            default -> { return ResponseEntity.badRequest().body(Map.of("message", "未知操作")); }
        }
    }

    // ===================== I03 角色与 SoD =====================
    @GetMapping("/iam/roles")
    public Map<String, Object> roles() {
        return Map.of("roles", iam.roles, "sodRules", iam.sodRules);
    }

    @PostMapping("/iam/roles")
    public ResponseEntity<?> addRole(@RequestBody Map<String, Object> body) {
        String code = "CUSTOM_" + (iam.roles.size() + 1);
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("roleCode", code);
        r.put("roleName", body.getOrDefault("roleName", "新建自定义角色"));
        r.put("dataScope", body.getOrDefault("dataScope", "SERVICE_ORG"));
        r.put("builtin", false);
        r.put("desc", "管理员自定义角色");
        r.put("permissions", new ArrayList<>(List.of("P01", "P02")));
        iam.roles.add(r);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("role", r, "message", "已创建自定义角色 " + r.get("roleName")));
    }

    @PutMapping("/iam/roles/{roleCode}")
    public ResponseEntity<?> updateRole(@PathVariable String roleCode, @RequestBody Map<String, Object> body) {
        Map<String, Object> r = iam.roles.stream().filter(x -> roleCode.equals(x.get("roleCode"))).findFirst().orElse(null);
        if (r == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "角色不存在"));
        if ("SECURITY_AUDITOR".equals(roleCode)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "内置安全审计员强制锁定只读权限，不可修改"));
        }
        r.put("permissions", body.getOrDefault("permissions", List.of()));
        return ResponseEntity.ok(Map.of("role", r, "message", "角色权限矩阵已保存并实时下发"));
    }

    @PutMapping("/iam/sod-rules")
    public Map<String, Object> toggleSod(@RequestBody Map<String, Object> body) {
        String id = String.valueOf(body.get("id"));
        boolean enabled = Boolean.TRUE.equals(body.get("enabled"));
        iam.sodRules.stream().filter(x -> id.equals(x.get("id"))).findFirst().ifPresent(x -> x.put("enabled", enabled));
        return Map.of("message", "SoD 规则 " + id + " 已" + (enabled ? "开启" : "关闭"));
    }

    // ===================== I04 认证源与会话 =====================
    @GetMapping("/iam/auth-config")
    public Map<String, Object> authConfig() {
        return Map.of(
                "providers", iam.authProviders,
                "gatewayAuthConfig", iam.gatewayAuthConfig,
                "sessions", iam.sessions.stream().filter(s -> !Boolean.TRUE.equals(s.get("revoked"))).toList()
        );
    }

    @PutMapping("/iam/auth-config")
    public Map<String, Object> saveAuthConfig(@RequestBody Map<String, Object> body) {
        iam.gatewayAuthConfig.putAll(body);
        return Map.of("gatewayAuthConfig", iam.gatewayAuthConfig, "message", "MCP 网关 OAuth 2.1 与全局安全基线已保存并热更新");
    }

    @PostMapping("/iam/providers/{id}/{act}")
    public ResponseEntity<?> providerAct(@PathVariable String id, @PathVariable String act) {
        Map<String, Object> p = iam.authProviders.stream().filter(x -> id.equals(x.get("id"))).findFirst().orElse(null);
        if (p == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "身份源不存在"));
        if ("test".equals(act)) {
            p.put("lastTest", LocalDateTime.now().format(DT_MIN) + " · 正常 (18ms)");
            return ResponseEntity.ok(Map.of("provider", p, "message", "身份源「" + p.get("name") + "」连通性探测通过 (18ms)"));
        }
        boolean next = !Boolean.TRUE.equals(p.get("enabled"));
        p.put("enabled", next);
        return ResponseEntity.ok(Map.of("provider", p, "message", "身份源「" + p.get("name") + "」已" + (next ? "启用" : "停用")));
    }

    @DeleteMapping("/iam/sessions/{sessionId}")
    public Map<String, Object> kickSession(@PathVariable String sessionId) {
        iam.sessions.stream().filter(s -> sessionId.equals(s.get("sessionId"))).forEach(s -> s.put("revoked", true));
        return Map.of("message", "会话 " + sessionId + " 已强制踢出并加入 JTI 黑名单");
    }
}
