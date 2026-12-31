package com.corp.mcp.controller;

import com.corp.mcp.entity.SysTargetClient;
import com.corp.mcp.mapper.SysTargetClientMapper;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.SysAuditLogService;
import com.corp.mcp.service.UserSessionContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Target client registry controller (Skill & MCP target clients).
 * Public read endpoint serves enabled clients to Portal / Skill Marketplace;
 * Console endpoints provide RBAC-protected CRUD and toggle with full audit logging.
 */
@RestController
public class TargetClientController {
    private static final DateTimeFormatter DT_MIN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final Pattern CODE_PATTERN = Pattern.compile("^[a-z0-9][a-z0-9_-]{0,63}$");
    private static final Set<String> ALLOWED_TYPES = Set.of("IDE", "DESKTOP", "CLI", "PLATFORM");

    private final SysTargetClientMapper clientMapper;
    private final IamMemoryStore iam;
    private final UserSessionContext sessionContext;

    @Autowired(required = false)
    private SysAuditLogService auditLog;

    public TargetClientController(SysTargetClientMapper clientMapper,
                                  IamMemoryStore iam,
                                  UserSessionContext sessionContext) {
        this.clientMapper = clientMapper;
        this.iam = iam;
        this.sessionContext = sessionContext;
    }

    public void setAuditLog(SysAuditLogService auditLog) {
        this.auditLog = auditLog;
    }

    private boolean canReadConsole() {
        return sessionContext.hasPermission(iam, "C10");
    }

    private boolean canManageConsole() {
        return sessionContext.hasWritePermission(iam, "C10");
    }

    private void recordAudit(String action, String code, String name,
                             String summary, Object beforeObj, Object afterObj) {
        if (auditLog != null) {
            auditLog.record("OPERATION", "CLIENT", action, "TARGET_CLIENT", code, name,
                    summary, beforeObj, afterObj, "MEDIUM", "SUCCESS", "");
        }
    }

    private List<SysTargetClient> listSorted() {
        List<SysTargetClient> all = clientMapper.selectList(null);
        if (all == null) return List.of();
        return all.stream()
                .sorted(Comparator
                        .comparingInt((SysTargetClient c) -> c.getSortOrder() != null ? c.getSortOrder() : 100)
                        .thenComparing(c -> c.getClientCode() != null ? c.getClientCode() : ""))
                .toList();
    }

    private Map<String, Object> toMap(SysTargetClient c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("clientCode", c.getClientCode());
        m.put("name", c.getName());
        m.put("clientType", c.getClientType() != null && !c.getClientType().isBlank() ? c.getClientType() : "IDE");
        m.put("supportsSkill", !Boolean.FALSE.equals(c.getSupportsSkill()));
        m.put("supportsMcp", !Boolean.FALSE.equals(c.getSupportsMcp()));
        m.put("globalPath", c.getGlobalPath() != null ? c.getGlobalPath() : "");
        m.put("projectPath", c.getProjectPath() != null ? c.getProjectPath() : "");
        m.put("mcpConfigHint", c.getMcpConfigHint() != null ? c.getMcpConfigHint() : "");
        m.put("cliTemplate", c.getCliTemplate() != null ? c.getCliTemplate() : "");
        m.put("recommended", Boolean.TRUE.equals(c.getRecommended()));
        m.put("builtin", Boolean.TRUE.equals(c.getBuiltin()));
        m.put("enabled", !Boolean.FALSE.equals(c.getEnabled()));
        m.put("sortOrder", c.getSortOrder() != null ? c.getSortOrder() : 100);
        m.put("updatedBy", c.getUpdatedBy() != null ? c.getUpdatedBy() : "");
        m.put("updatedAt", c.getUpdatedAt() != null ? c.getUpdatedAt() : "");
        return m;
    }

    private long countEnabledSkillClients(String excludeCode) {
        return listSorted().stream()
                .filter(c -> excludeCode == null || !excludeCode.equals(c.getClientCode()))
                .filter(c -> !Boolean.FALSE.equals(c.getEnabled()) && !Boolean.FALSE.equals(c.getSupportsSkill()))
                .count();
    }

    private String normalizeType(Object raw) {
        String t = raw != null ? String.valueOf(raw).trim().toUpperCase(Locale.ROOT) : "IDE";
        return ALLOWED_TYPES.contains(t) ? t : "IDE";
    }

    private String trimStr(Object raw) {
        return raw != null ? String.valueOf(raw).trim() : "";
    }

    private int parseSortOrder(Object raw, int fallback) {
        if (raw == null || String.valueOf(raw).isBlank()) return fallback;
        try {
            return Math.max(0, Math.min(9999, Integer.parseInt(String.valueOf(raw).trim())));
        } catch (Exception e) {
            return fallback;
        }
    }

    @GetMapping("/api/v1/clients")
    public Map<String, Object> listPublicEnabled(@RequestParam(required = false) String capability) {
        String cap = capability != null ? capability.trim().toUpperCase(Locale.ROOT) : "";
        List<Map<String, Object>> items = listSorted().stream()
                .filter(c -> !Boolean.FALSE.equals(c.getEnabled()))
                .filter(c -> {
                    if ("SKILL".equals(cap)) return !Boolean.FALSE.equals(c.getSupportsSkill());
                    if ("MCP".equals(cap)) return !Boolean.FALSE.equals(c.getSupportsMcp());
                    return true;
                })
                .map(this::toMap)
                .toList();
        return Map.of("items", items, "canManage", canManageConsole());
    }

    @GetMapping("/api/v1/console/clients")
    public ResponseEntity<?> listConsole() {
        if (!canReadConsole()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「接入客户端管理」查看权限"));
        }
        List<SysTargetClient> all = listSorted();
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("ALL", (long) all.size());
        counts.put("IDE", all.stream().filter(c -> "IDE".equalsIgnoreCase(c.getClientType())).count());
        counts.put("DESKTOP", all.stream().filter(c -> "DESKTOP".equalsIgnoreCase(c.getClientType())).count());
        counts.put("CLI", all.stream().filter(c -> "CLI".equalsIgnoreCase(c.getClientType())).count());
        counts.put("PLATFORM", all.stream().filter(c -> "PLATFORM".equalsIgnoreCase(c.getClientType())).count());
        return ResponseEntity.ok(Map.of(
                "items", all.stream().map(this::toMap).toList(),
                "counts", counts,
                "canManage", canManageConsole()
        ));
    }

    @PostMapping("/api/v1/console/clients")
    public ResponseEntity<?> create(@RequestBody Map<String, Object> body) {
        if (!canManageConsole()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「接入客户端管理」编辑权限"));
        }
        String code = trimStr(body.get("clientCode")).toLowerCase(Locale.ROOT);
        String name = trimStr(body.get("name"));
        String globalPath = trimStr(body.get("globalPath"));
        if (code.isBlank() || !CODE_PATTERN.matcher(code).matches()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "客户端标识须以小写字母或数字开头，仅允许小写字母、数字、连字符(-)与下划线(_)"));
        }
        if (name.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "请填写客户端名称"));
        }
        boolean supportsSkill = !Boolean.FALSE.equals(body.get("supportsSkill"));
        boolean supportsMcp = !Boolean.FALSE.equals(body.get("supportsMcp"));
        if (!supportsSkill && !supportsMcp) {
            return ResponseEntity.badRequest().body(Map.of("message", "至少需勾选一种适用能力（Skill 安装 或 MCP 接入）"));
        }
        if (supportsSkill && globalPath.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "支持 Skill 安装时，请填写全局安装目录"));
        }
        if (clientMapper.selectById(code) != null) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "客户端标识「" + code + "」已存在，请更换标识"));
        }

        SysTargetClient c = new SysTargetClient();
        c.setClientCode(code);
        c.setName(name);
        c.setClientType(normalizeType(body.get("clientType")));
        c.setSupportsSkill(supportsSkill);
        c.setSupportsMcp(supportsMcp);
        c.setGlobalPath(globalPath);
        c.setProjectPath(trimStr(body.get("projectPath")));
        c.setMcpConfigHint(trimStr(body.get("mcpConfigHint")));
        c.setCliTemplate(body.get("cliTemplate") != null ? String.valueOf(body.get("cliTemplate")).trim() : "");
        c.setRecommended(Boolean.TRUE.equals(body.get("recommended")));
        c.setBuiltin(false);
        c.setEnabled(!Boolean.FALSE.equals(body.get("enabled")));
        c.setSortOrder(parseSortOrder(body.get("sortOrder"), 100));
        c.setUpdatedBy(sessionContext.getCurrentUserName(iam));
        c.setUpdatedAt(LocalDateTime.now().format(DT_MIN));
        clientMapper.insert(c);

        Map<String, Object> saved = toMap(c);
        recordAudit("CLIENT_CREATE", code, name, "新增自定义接入客户端「" + name + "」(" + code + ")", null, saved);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "client", saved,
                "message", "已新增接入客户端「" + name + "」，门户广场已实时生效"
        ));
    }

    @PutMapping("/api/v1/console/clients/{code}")
    public ResponseEntity<?> update(@PathVariable String code, @RequestBody Map<String, Object> body) {
        if (!canManageConsole()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「接入客户端管理」编辑权限"));
        }
        SysTargetClient existing = clientMapper.selectById(code);
        if (existing == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "接入客户端不存在"));
        }
        Map<String, Object> before = toMap(existing);

        String name = body.containsKey("name") ? trimStr(body.get("name")) : existing.getName();
        if (name.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "客户端名称不可为空"));
        }
        boolean supportsSkill = body.containsKey("supportsSkill")
                ? !Boolean.FALSE.equals(body.get("supportsSkill"))
                : !Boolean.FALSE.equals(existing.getSupportsSkill());
        boolean supportsMcp = body.containsKey("supportsMcp")
                ? !Boolean.FALSE.equals(body.get("supportsMcp"))
                : !Boolean.FALSE.equals(existing.getSupportsMcp());
        if (!supportsSkill && !supportsMcp) {
            return ResponseEntity.badRequest().body(Map.of("message", "至少需保留一种适用能力（Skill 安装 或 MCP 接入）"));
        }
        boolean enabled = body.containsKey("enabled")
                ? !Boolean.FALSE.equals(body.get("enabled"))
                : !Boolean.FALSE.equals(existing.getEnabled());
        String globalPath = body.containsKey("globalPath") ? trimStr(body.get("globalPath")) : existing.getGlobalPath();
        if (supportsSkill && (globalPath == null || globalPath.isBlank())) {
            return ResponseEntity.badRequest().body(Map.of("message", "支持 Skill 安装时，全局安装目录不可为空"));
        }

        // Prevent disabling or turning off Skill support on the last active Skill client
        boolean wasActiveSkill = !Boolean.FALSE.equals(existing.getEnabled()) && !Boolean.FALSE.equals(existing.getSupportsSkill());
        boolean willBeActiveSkill = enabled && supportsSkill;
        if (wasActiveSkill && !willBeActiveSkill && countEnabledSkillClients(code) == 0) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "至少须保留 1 个启用且支持 Skill 安装的目标客户端，防止门户安装面板无可选客户端"));
        }

        existing.setName(name);
        if (body.containsKey("clientType")) existing.setClientType(normalizeType(body.get("clientType")));
        existing.setSupportsSkill(supportsSkill);
        existing.setSupportsMcp(supportsMcp);
        existing.setGlobalPath(globalPath);
        if (body.containsKey("projectPath")) existing.setProjectPath(trimStr(body.get("projectPath")));
        if (body.containsKey("mcpConfigHint")) existing.setMcpConfigHint(trimStr(body.get("mcpConfigHint")));
        if (body.containsKey("cliTemplate")) {
            existing.setCliTemplate(body.get("cliTemplate") != null ? String.valueOf(body.get("cliTemplate")).trim() : "");
        }
        if (body.containsKey("recommended")) existing.setRecommended(Boolean.TRUE.equals(body.get("recommended")));
        existing.setEnabled(enabled);
        if (body.containsKey("sortOrder")) existing.setSortOrder(parseSortOrder(body.get("sortOrder"), existing.getSortOrder() != null ? existing.getSortOrder() : 100));
        existing.setUpdatedBy(sessionContext.getCurrentUserName(iam));
        existing.setUpdatedAt(LocalDateTime.now().format(DT_MIN));
        clientMapper.updateById(existing);

        Map<String, Object> after = toMap(existing);
        recordAudit("CLIENT_UPDATE", code, name, "更新接入客户端「" + name + "」配置", before, after);
        return ResponseEntity.ok(Map.of(
                "client", after,
                "message", "接入客户端「" + name + "」已保存并实时生效"
        ));
    }

    @PostMapping("/api/v1/console/clients/{code}/toggle")
    public ResponseEntity<?> toggle(@PathVariable String code) {
        if (!canManageConsole()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「接入客户端管理」编辑权限"));
        }
        SysTargetClient existing = clientMapper.selectById(code);
        if (existing == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "接入客户端不存在"));
        }
        boolean next = Boolean.FALSE.equals(existing.getEnabled());
        if (!next && !Boolean.FALSE.equals(existing.getSupportsSkill()) && countEnabledSkillClients(code) == 0) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "至少须保留 1 个启用且支持 Skill 安装的目标客户端，不可停用最后一个"));
        }
        Map<String, Object> before = toMap(existing);
        existing.setEnabled(next);
        existing.setUpdatedBy(sessionContext.getCurrentUserName(iam));
        existing.setUpdatedAt(LocalDateTime.now().format(DT_MIN));
        clientMapper.updateById(existing);

        Map<String, Object> after = toMap(existing);
        recordAudit("CLIENT_TOGGLE", code, existing.getName(),
                (next ? "启用" : "停用") + "接入客户端「" + existing.getName() + "」", before, after);
        return ResponseEntity.ok(Map.of(
                "client", after,
                "message", "「" + existing.getName() + "」已" + (next ? "启用" : "停用")
        ));
    }

    @DeleteMapping("/api/v1/console/clients/{code}")
    public ResponseEntity<?> delete(@PathVariable String code) {
        if (!canManageConsole()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「接入客户端管理」编辑权限"));
        }
        SysTargetClient existing = clientMapper.selectById(code);
        if (existing == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "接入客户端不存在"));
        }
        if (Boolean.TRUE.equals(existing.getBuiltin())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "系统内置客户端不可删除，可按需编辑或停用"));
        }
        boolean isActiveSkill = !Boolean.FALSE.equals(existing.getEnabled()) && !Boolean.FALSE.equals(existing.getSupportsSkill());
        if (isActiveSkill && countEnabledSkillClients(code) == 0) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "至少须保留 1 个启用且支持 Skill 安装的目标客户端"));
        }
        Map<String, Object> before = toMap(existing);
        clientMapper.deleteById(code);
        recordAudit("CLIENT_DELETE", code, existing.getName(),
                "删除自定义接入客户端「" + existing.getName() + "」(" + code + ")", before, null);
        return ResponseEntity.ok(Map.of("message", "已删除自定义接入客户端「" + existing.getName() + "」"));
    }
}
