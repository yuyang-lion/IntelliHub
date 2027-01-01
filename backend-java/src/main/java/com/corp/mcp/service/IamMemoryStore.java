package com.corp.mcp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.corp.mcp.entity.*;
import com.corp.mcp.mapper.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.PublicKey;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.interfaces.ECPublicKey;
import java.security.interfaces.RSAPublicKey;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * MySQL-backed store for IAM, Service Orgs, Apps, Legacy APIs, Network Governance, and Skills.
 */
@Service
public class IamMemoryStore {
    private static final DateTimeFormatter DT_MIN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final ObjectMapper mapper = new ObjectMapper();

    private final IamOrgUnitMapper orgUnitMapper;
    private final IamServiceOrgMapper serviceOrgMapper;
    private final IamAppMapper appMapper;
    private final IamUserMapper userMapper;
    private final IamRoleMapper roleMapper;
    private final IamSodRuleMapper sodRuleMapper;
    private final IamAuthProviderMapper authProviderMapper;
    private final IamGatewayAuthConfigMapper gatewayAuthConfigMapper;
    private final IamSessionMapper sessionMapper;
    private final LegacyApiMapper legacyApiMapper;
    private final NetDomainMapper netDomainMapper;
    private final NetPolicyMapper netPolicyMapper;
    private final SkillAssetMapper skillAssetMapper;
    private final SkillInstallMapper skillInstallMapper;
    private final SkillStarMapper skillStarMapper;

    @Autowired(required = false)
    private SysCategoryMapper categoryMapper;

    @Autowired(required = false)
    private IamPermissionMenuMapper permissionMenuMapper;

    @Autowired(required = false)
    private CryptoService cryptoService;

    public void setPermissionMenuMapper(IamPermissionMenuMapper permissionMenuMapper) {
        this.permissionMenuMapper = permissionMenuMapper;
    }

    public IamMemoryStore(IamOrgUnitMapper orgUnitMapper,
                          IamServiceOrgMapper serviceOrgMapper,
                          IamAppMapper appMapper,
                          IamUserMapper userMapper,
                          IamRoleMapper roleMapper,
                          IamSodRuleMapper sodRuleMapper,
                          IamAuthProviderMapper authProviderMapper,
                          IamGatewayAuthConfigMapper gatewayAuthConfigMapper,
                          IamSessionMapper sessionMapper,
                          LegacyApiMapper legacyApiMapper,
                          NetDomainMapper netDomainMapper,
                          NetPolicyMapper netPolicyMapper,
                          SkillAssetMapper skillAssetMapper,
                          SkillInstallMapper skillInstallMapper,
                          SkillStarMapper skillStarMapper) {
        this.orgUnitMapper = orgUnitMapper;
        this.serviceOrgMapper = serviceOrgMapper;
        this.appMapper = appMapper;
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.sodRuleMapper = sodRuleMapper;
        this.authProviderMapper = authProviderMapper;
        this.gatewayAuthConfigMapper = gatewayAuthConfigMapper;
        this.sessionMapper = sessionMapper;
        this.legacyApiMapper = legacyApiMapper;
        this.netDomainMapper = netDomainMapper;
        this.netPolicyMapper = netPolicyMapper;
        this.skillAssetMapper = skillAssetMapper;
        this.skillInstallMapper = skillInstallMapper;
        this.skillStarMapper = skillStarMapper;
    }

    public static final String DEFAULT_ADMIN_USER_ID = "u_admin";
    public static final String DEFAULT_ADMIN_ACCOUNT = "admin";

    public static boolean isBuiltInAdmin(IamUser u) {
        if (u == null) return false;
        return Boolean.TRUE.equals(u.getBuiltin())
                || DEFAULT_ADMIN_USER_ID.equalsIgnoreCase(u.getUserId())
                || DEFAULT_ADMIN_ACCOUNT.equalsIgnoreCase(u.getUserId())
                || DEFAULT_ADMIN_ACCOUNT.equalsIgnoreCase(u.getMaster4aId());
    }

    public boolean isBuiltInAdmin(String userId) {
        if (userId == null || userId.isBlank()) return false;
        if (DEFAULT_ADMIN_USER_ID.equalsIgnoreCase(userId) || DEFAULT_ADMIN_ACCOUNT.equalsIgnoreCase(userId)) {
            return true;
        }
        IamUser u = findUserEntity(userId);
        return isBuiltInAdmin(u);
    }

    public final Map<String, Object> currentUser = new LinkedHashMap<>(Map.of(
            "userId", DEFAULT_ADMIN_USER_ID,
            "name", "系统管理员",
            "phoneMasked", "138****0000",
            "orgCode", "000",
            "orgName", "000 · 集团总部",
            "roles", List.of("PLATFORM_ADMIN")
    ));

    public final List<Map<String, Object>> categories = List.of(
            Map.of("id", "ai", "name", "AI 智能与大模型", "code", "01"),
            Map.of("id", "security", "name", "安全与风控合规", "code", "02"),
            Map.of("id", "office", "name", "智慧办公协同", "code", "03"),
            Map.of("id", "bigdata", "name", "大数据与洞察", "code", "04"),
            Map.of("id", "marketing", "name", "业务与营销支撑", "code", "05"),
            Map.of("id", "ops", "name", "运维与可观测", "code", "16"),
            Map.of("id", "comm", "name", "通信与消息触达", "code", "10"),
            Map.of("id", "dev", "name", "研发与测试工具", "code", "15")
    );

    public final List<Map<String, Object>> skillCategories = List.of(
            Map.of("id", "dev", "name", "研发与编程辅助"),
            Map.of("id", "data", "name", "数据分析与可视化"),
            Map.of("id", "doc", "name", "文档与内容创作"),
            Map.of("id", "ops", "name", "云网运维与排障"),
            Map.of("id", "compliance", "name", "法务风控与合规"),
            Map.of("id", "office", "name", "智慧办公与 SOP")
    );

    // ===================== Categories (DB-backed) =====================

    public List<Map<String, Object>> listCategories(String scope) {
        String sc = (scope == null || scope.isBlank()) ? "MCP" : scope.toUpperCase(Locale.ROOT);
        if (categoryMapper == null) {
            return "SKILL".equals(sc) ? skillCategories : categories;
        }
        List<SysCategory> rows = categoryMapper.selectList(
                new LambdaQueryWrapper<SysCategory>()
                        .eq(SysCategory::getScope, sc)
                        .orderByAsc(SysCategory::getSortOrder, SysCategory::getId));
        if (rows.isEmpty()) {
            return "SKILL".equals(sc) ? skillCategories : categories;
        }
        return rows.stream().map(this::categoryToMap).toList();
    }

    public String findCategoryName(String scope, String id) {
        if (id == null || id.isBlank()) return "";
        for (Map<String, Object> c : listCategories(scope)) {
            if (id.equals(c.get("id"))) return String.valueOf(c.get("name"));
        }
        return id;
    }

    public Map<String, Object> createCategory(Map<String, Object> body) {
        String scope = String.valueOf(body.getOrDefault("scope", "MCP")).trim().toUpperCase(Locale.ROOT);
        String name = String.valueOf(body.getOrDefault("name", "")).trim();
        String rawId = body.get("id") != null ? String.valueOf(body.get("id")).trim().toLowerCase(Locale.ROOT) : "";
        String id = rawId.isBlank() ? ("cat_" + (System.currentTimeMillis() % 100000)) : rawId.replaceAll("[^a-z0-9_-]", "");
        if ("SKILL".equals(scope) && !id.startsWith("skill_")) id = "skill_" + id;
        String code = body.get("code") != null && !String.valueOf(body.get("code")).isBlank()
                ? String.valueOf(body.get("code")).trim()
                : String.format("%02d", listCategories(scope).size() + 1);
        int sortOrder = body.get("sortOrder") != null
                ? Integer.parseInt(String.valueOf(body.get("sortOrder")))
                : (listCategories(scope).size() + 1) * 10;

        SysCategory cat = new SysCategory();
        cat.setId(id);
        cat.setScope(scope);
        cat.setCode(code);
        cat.setName(name);
        cat.setSortOrder(sortOrder);
        cat.setEnabled(true);
        if (categoryMapper.selectById(id) != null) {
            categoryMapper.updateById(cat);
        } else {
            categoryMapper.insert(cat);
        }
        return categoryToMap(cat);
    }

    public Map<String, Object> updateCategory(String id, Map<String, Object> body) {
        SysCategory cat = categoryMapper.selectById(id);
        if (cat == null) return null;
        if (body.get("name") != null && !String.valueOf(body.get("name")).isBlank()) {
            cat.setName(String.valueOf(body.get("name")).trim());
        }
        if (body.get("code") != null) {
            cat.setCode(String.valueOf(body.get("code")).trim());
        }
        if (body.get("sortOrder") != null) {
            cat.setSortOrder(Integer.parseInt(String.valueOf(body.get("sortOrder"))));
        }
        if (body.get("enabled") != null) {
            cat.setEnabled(Boolean.parseBoolean(String.valueOf(body.get("enabled"))));
        }
        categoryMapper.updateById(cat);
        return categoryToMap(cat);
    }

    public boolean deleteCategory(String id) {
        return categoryMapper.deleteById(id) > 0;
    }

    private Map<String, Object> categoryToMap(SysCategory c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("scope", c.getScope());
        m.put("code", c.getCode() != null ? c.getCode() : "");
        m.put("name", c.getName());
        m.put("sortOrder", c.getSortOrder() != null ? c.getSortOrder() : 0);
        m.put("enabled", !Boolean.FALSE.equals(c.getEnabled()));
        return m;
    }

    // ===================== JSON Helpers =====================

    public String toJson(Object obj) {
        try {
            return mapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "null";
        }
    }

    public List<String> fromJsonStringList(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try {
            return mapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    public List<Map<String, Object>> fromJsonMapList(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try {
            return mapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    public Map<String, Object> fromJsonMap(String json) {
        if (json == null || json.isBlank()) return new LinkedHashMap<>();
        try {
            return mapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    // ===================== Org Units & Service Orgs =====================

    public List<Map<String, Object>> listOrgUnits() {
        List<IamOrgUnit> orgUnits = orgUnitMapper.selectList(null);
        List<IamUser> activeUsers = userMapper.selectList(null).stream()
                .filter(u -> u.getStatus() == null || !"CLOSED".equalsIgnoreCase(u.getStatus()))
                .toList();
        Map<String, String> orgPathById = new HashMap<>();
        for (IamOrgUnit o : orgUnits) {
            if (o.getOrgId() != null) {
                orgPathById.put(o.getOrgId(), o.getOrgPath() != null ? o.getOrgPath() : "");
            }
        }
        return orgUnits.stream().map(o -> {
            String oid = o.getOrgId() != null ? o.getOrgId() : "";
            String opath = o.getOrgPath() != null ? o.getOrgPath() : "";
            int direct = 0;
            int total = 0;
            for (IamUser u : activeUsers) {
                String uOrgId = u.getOrgId() != null ? u.getOrgId() : "";
                if (uOrgId.isBlank()) continue;
                if (uOrgId.equals(oid)) {
                    direct++;
                    total++;
                } else if (!opath.isBlank()) {
                    String uPath = orgPathById.getOrDefault(uOrgId, "");
                    if (!uPath.isBlank() && uPath.startsWith(opath)) {
                        total++;
                    }
                }
            }
            return orgUnitToMap(o, total, direct);
        }).toList();
    }

    public IamOrgUnit findOrgUnitEntity(String orgId) {
        if (orgId == null || orgId.isBlank()) return null;
        return orgUnitMapper.selectById(orgId);
    }

    private Map<String, Object> orgUnitToMap(IamOrgUnit o) {
        int cnt = o.getMemberCount() != null ? o.getMemberCount() : 0;
        return orgUnitToMap(o, cnt, cnt);
    }

    private Map<String, Object> orgUnitToMap(IamOrgUnit o, int realTotalCount, int directCount) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("orgId", o.getOrgId());
        m.put("parentId", o.getParentId() != null ? o.getParentId() : "");
        m.put("orgCode", o.getOrgCode());
        m.put("orgName", o.getOrgName());
        m.put("orgPath", o.getOrgPath());
        m.put("type", o.getType());
        m.put("leader", o.getLeader());
        m.put("memberCount", realTotalCount);
        m.put("directMemberCount", directCount);
        m.put("source", o.getSource());
        m.put("lastSync", o.getLastSync());
        m.put("linkedServiceOrgs", fromJsonStringList(o.getLinkedServiceOrgsJson()));
        return m;
    }

    public Map<String, Object> createOrgUnit(Map<String, Object> body) {
        String code = String.valueOf(body.getOrDefault("orgCode", "00604"));
        String parentId = String.valueOf(body.getOrDefault("parentId", "006"));
        IamOrgUnit parent = orgUnitMapper.selectById(parentId);
        String parentPath = parent != null ? parent.getOrgPath() : "/000/006/";
        IamOrgUnit u = new IamOrgUnit();
        u.setOrgId(code);
        u.setParentId(parentId);
        u.setOrgCode(code);
        u.setOrgName(String.valueOf(body.getOrDefault("orgName", "新建研发子组织")));
        u.setOrgPath(parentPath + code + "/");
        u.setType(String.valueOf(body.getOrDefault("type", "TEAM")));
        u.setLeader(String.valueOf(body.getOrDefault("leader", "周工")));
        u.setMemberCount(0);
        u.setSource("本地创建");
        u.setLastSync(LocalDateTime.now().format(DT_MIN));
        u.setLinkedServiceOrgsJson("[]");
        if (orgUnitMapper.selectById(code) != null) {
            orgUnitMapper.updateById(u);
        } else {
            orgUnitMapper.insert(u);
        }
        return orgUnitToMap(u, 0, 0);
    }

    public void syncAllOrgUnits() {
        String now = LocalDateTime.now().format(DT_MIN);
        for (IamOrgUnit o : orgUnitMapper.selectList(null)) {
            o.setLastSync(now);
            orgUnitMapper.updateById(o);
        }
    }

    public void bindServiceOrg(String orgId, String soCode, String soName) {
        IamOrgUnit o = orgUnitMapper.selectById(orgId);
        if (o != null) {
            List<String> list = fromJsonStringList(o.getLinkedServiceOrgsJson());
            if (!list.contains(soCode)) {
                list.add(soCode);
                o.setLinkedServiceOrgsJson(toJson(list));
                orgUnitMapper.updateById(o);
            }
        }
        if (serviceOrgMapper.selectById(soCode) == null) {
            IamServiceOrg so = new IamServiceOrg();
            so.setOrgCode(soCode);
            so.setOrgName(soName);
            so.setDeptCode(soCode.length() >= 3 ? soCode.substring(0, 3) : soCode);
            so.setDeptName("集团直属");
            so.setStatus("ACTIVE");
            serviceOrgMapper.insert(so);
        }
    }

    public List<Map<String, Object>> listServiceOrgs() {
        return serviceOrgMapper.selectList(null).stream().map(so -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("orgCode", so.getOrgCode());
            m.put("orgName", so.getOrgName());
            m.put("deptCode", so.getDeptCode());
            m.put("deptName", so.getDeptName());
            m.put("status", so.getStatus());
            return m;
        }).toList();
    }

    // ===================== Apps & App API Keys =====================

    private static final java.time.format.DateTimeFormatter DT_FMT = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public String maskSecret(String t) {
        if (t == null || t.isBlank()) return "";
        if (t.length() < 12) return "****";
        return t.substring(0, 10) + "****" + t.substring(t.length() - 4);
    }

    public boolean isGraceTimeActive(String expireAt) {
        if (expireAt == null || expireAt.isBlank()) return true;
        try {
            return java.time.LocalDateTime.now().isBefore(java.time.LocalDateTime.parse(expireAt, DT_FMT));
        } catch (Exception e) {
            return true;
        }
    }

    public int globalGraceHours() {
        Map<String, Object> cfg = getGatewayAuthConfig();
        if (!Boolean.TRUE.equals(cfg.getOrDefault("keyRotationEnabled", true))) return 0;
        try {
            return Math.max(0, Math.min(168, Integer.parseInt(String.valueOf(cfg.getOrDefault("keyRotationGraceHours", 24)))));
        } catch (Exception e) {
            return 24;
        }
    }

    public int effectiveAppGraceHours(IamApp a) {
        if (a != null && a.getCustomGraceHours() != null) {
            return Math.max(0, Math.min(168, a.getCustomGraceHours()));
        }
        return globalGraceHours();
    }

    public List<IamApp> listAppEntities() {
        return appMapper.selectList(null);
    }

    public List<IamUser> listUserEntities() {
        return userMapper.selectList(null);
    }

    public List<Map<String, Object>> listApps() {
        return appMapper.selectList(null).stream().map(this::appToMap).toList();
    }

    public Map<String, Object> appToMap(IamApp a) {
        boolean graceOk = a.getGraceOldKey() != null && !a.getGraceOldKey().isBlank() && isGraceTimeActive(a.getGraceExpireAt());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("appCode", a.getAppCode());
        m.put("orgCode", a.getOrgCode());
        m.put("appName", a.getAppName());
        m.put("gateway", a.getGateway());
        m.put("maxQps", a.getMaxQps());
        m.put("timeoutMs", a.getTimeoutMs());
        m.put("keyAdmin", a.getKeyAdmin());
        m.put("status", a.getStatus());
        m.put("hasApiKey", a.getApiKey() != null && !a.getApiKey().isBlank());
        m.put("apiKey", a.getApiKey());
        m.put("apiKeyMasked", maskSecret(a.getApiKey()));
        m.put("graceOldKey", graceOk ? a.getGraceOldKey() : null);
        m.put("graceOldKeyMasked", graceOk ? maskSecret(a.getGraceOldKey()) : null);
        m.put("graceExpireAt", graceOk ? a.getGraceExpireAt() : null);
        m.put("customGraceHours", a.getCustomGraceHours());
        m.put("effectiveGraceHours", effectiveAppGraceHours(a));
        return m;
    }

    public Map<String, Object> updateAppKeyPolicy(String appCode, Integer customGraceHours) {
        IamApp a = appMapper.selectById(appCode);
        if (a == null) return null;
        if (customGraceHours == null) {
            a.setCustomGraceHours(null);
        } else {
            a.setCustomGraceHours(Math.max(0, Math.min(168, customGraceHours)));
        }
        appMapper.updateById(a);
        return appToMap(a);
    }

    public Map<String, Object> rotateAppKey(String appCode) {
        IamApp a = appMapper.selectById(appCode);
        if (a == null) return null;
        int gh = effectiveAppGraceHours(a);
        String newKey = "app_live_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 20);
        String graceExp = null;
        if (gh > 0 && a.getApiKey() != null && !a.getApiKey().isBlank()) {
            a.setGraceOldKey(a.getApiKey());
            graceExp = java.time.LocalDateTime.now().plusHours(gh).format(DT_FMT);
            a.setGraceExpireAt(graceExp);
        } else {
            a.setGraceOldKey(null);
            a.setGraceExpireAt(null);
        }
        a.setApiKey(newKey);
        if ("PENDING".equalsIgnoreCase(a.getStatus())) a.setStatus("CREATED");
        appMapper.updateById(a);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("newKey", newKey);
        res.put("graceHours", gh);
        res.put("graceExpireAt", graceExp);
        res.put("app", appToMap(a));
        res.put("message", gh > 0
                ? ("应用 " + a.getAppName() + " 主 API Key 轮换成功，旧钥双活过渡 " + gh + " 小时（截止 " + graceExp + "）")
                : ("应用 " + a.getAppName() + " 主 API Key 轮换成功，旧钥已立即失效"));
        return res;
    }

    public Map<String, Object> revokeAppKey(String appCode) {
        IamApp a = appMapper.selectById(appCode);
        if (a == null) return null;
        a.setApiKey(null);
        a.setGraceOldKey(null);
        a.setGraceExpireAt(null);
        appMapper.updateById(a);
        return Map.of("app", appToMap(a), "message", "应用 " + a.getAppName() + " 的主 API Key 及过渡旧钥已全部立即吊销");
    }

    public Map<String, Object> getUserPatView(String userId) {
        IamUser u = userMapper.selectById(userId);
        int gh = globalGraceHours();
        if (u == null) return Map.of("status", "REVOKED", "keyRotationPolicy", Map.of("enabled", gh > 0, "graceHours", gh));
        if ((u.getPatToken() == null || u.getPatToken().isBlank()) && !"REVOKED".equalsIgnoreCase(u.getPatStatus())) {
            u.setPatToken("ih_pat_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 20));
            u.setPatStatus("ACTIVE");
            userMapper.updateById(u);
        }
        boolean graceOk = u.getPatGraceOldToken() != null && !u.getPatGraceOldToken().isBlank() && isGraceTimeActive(u.getPatGraceExpireAt());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", u.getPatStatus() != null ? u.getPatStatus() : "ACTIVE");
        out.put("patToken", u.getPatToken());
        out.put("patMasked", maskSecret(u.getPatToken()));
        out.put("graceOldToken", graceOk ? u.getPatGraceOldToken() : null);
        out.put("graceOldMasked", graceOk ? maskSecret(u.getPatGraceOldToken()) : null);
        out.put("graceExpireAt", graceOk ? u.getPatGraceExpireAt() : null);
        out.put("keyRotationPolicy", Map.of("enabled", gh > 0, "graceHours", gh));
        return out;
    }

    public Map<String, Object> rotateUserPat(String userId) {
        IamUser u = userMapper.selectById(userId);
        if (u == null) return null;
        int gh = globalGraceHours();
        String newPat = "ih_pat_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 20);
        String graceExp = null;
        if (gh > 0 && u.getPatToken() != null && !u.getPatToken().isBlank() && "ACTIVE".equalsIgnoreCase(u.getPatStatus())) {
            u.setPatGraceOldToken(u.getPatToken());
            graceExp = java.time.LocalDateTime.now().plusHours(gh).format(DT_FMT);
            u.setPatGraceExpireAt(graceExp);
        } else {
            u.setPatGraceOldToken(null);
            u.setPatGraceExpireAt(null);
        }
        u.setPatToken(newPat);
        u.setPatStatus("ACTIVE");
        userMapper.updateById(u);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("newToken", newPat);
        res.put("graceHours", gh);
        res.put("graceExpireAt", graceExp);
        res.put("pat", getUserPatView(userId));
        res.put("message", gh > 0
                ? ("个人 PAT 轮换成功，旧 PAT 双活过渡 " + gh + " 小时（截止 " + graceExp + "）")
                : "个人 PAT 已签发，旧 PAT 已立即失效");
        return res;
    }

    public Map<String, Object> revokeUserPat(String userId) {
        IamUser u = userMapper.selectById(userId);
        if (u == null) return null;
        u.setPatToken(null);
        u.setPatGraceOldToken(null);
        u.setPatGraceExpireAt(null);
        u.setPatStatus("REVOKED");
        userMapper.updateById(u);
        return Map.of("pat", getUserPatView(userId), "message", "个人 PAT 及过渡旧钥已立即吊销，可随时重新签发");
    }

    public Map<String, Object> findUserByActivePat(String pat) {
        if (pat == null || pat.isBlank() || userMapper == null) return null;
        String clean = pat.trim();
        List<IamUser> users = userMapper.selectList(null);
        if (users == null) return null;
        for (IamUser u : users) {
            if (!"ACTIVE".equalsIgnoreCase(u.getPatStatus())) continue;
            boolean matchPrimary = clean.equals(u.getPatToken());
            boolean matchGrace = clean.equals(u.getPatGraceOldToken()) && isGraceTimeActive(u.getPatGraceExpireAt());
            if (matchPrimary || matchGrace) {
                return userToMap(u);
            }
        }
        return null;
    }

    public Map<String, Object> findAppByApiKey(String apiKey) {
        if (apiKey == null || apiKey.isBlank() || appMapper == null) return null;
        String clean = apiKey.trim();
        List<IamApp> apps = appMapper.selectList(null);
        if (apps == null) return null;
        for (IamApp a : apps) {
            String st = a.getStatus() != null ? a.getStatus() : "";
            if ("DISABLED".equalsIgnoreCase(st) || "CLOSED".equalsIgnoreCase(st)) continue;
            boolean matchPrimary = clean.equals(a.getApiKey());
            boolean matchGrace = clean.equals(a.getGraceOldKey()) && isGraceTimeActive(a.getGraceExpireAt());
            if (matchPrimary || matchGrace) {
                return appToMap(a);
            }
        }
        return null;
    }

    public String findAppName(String appCode) {
        IamApp a = appMapper.selectById(appCode);
        return a != null ? a.getAppName() : appCode;
    }

    public Map<String, Object> createApp(Map<String, Object> body) {
        String orgCode = body.get("orgCode") != null ? String.valueOf(body.get("orgCode")) : "00601";
        long cnt = appMapper.selectCount(null);
        String appCode = orgCode + String.format("%03d", cnt + 1);
        IamApp app = new IamApp();
        app.setAppCode(appCode);
        app.setOrgCode(orgCode);
        app.setAppName(String.valueOf(body.getOrDefault("appName", "新建智能体应用")));
        app.setGateway(String.valueOf(body.getOrDefault("gateway", "集团AMG · 呼池双活")));
        app.setMaxQps(Integer.parseInt(String.valueOf(body.getOrDefault("maxQps", "300"))));
        app.setTimeoutMs(Integer.parseInt(String.valueOf(body.getOrDefault("timeoutMs", "15000"))));
        app.setKeyAdmin(String.valueOf(body.getOrDefault("keyAdmin", "张伟 (138****8001)")));
        app.setStatus("CREATED");
        app.setApiKey("app_live_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        appMapper.insert(app);
        return appToMap(app);
    }

    // ===================== Users =====================

    public List<Map<String, Object>> listUsers() {
        return userMapper.selectList(null).stream()
                .sorted(Comparator.comparing(u -> !isBuiltInAdmin(u)))
                .map(this::userToMap)
                .toList();
    }

    public IamUser findUserEntity(String userId) {
        if (userId == null || userId.isBlank() || userMapper == null) return null;
        return userMapper.selectById(userId);
    }

    public boolean deleteUser(String userId) {
        if (userId == null || userId.isBlank() || userMapper == null) return false;
        return userMapper.deleteById(userId) > 0;
    }

    public Map<String, Object> userToMap(IamUser u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", u.getUserId());
        m.put("empNo", u.getEmpNo());
        m.put("name", u.getName());
        m.put("phoneMasked", u.getPhoneMasked());
        m.put("email", u.getEmail());
        m.put("orgId", u.getOrgId());
        m.put("orgName", u.getOrgName());
        m.put("master4aId", u.getMaster4aId());
        m.put("subAccount", u.getSubAccount());
        m.put("roles", fromJsonStringList(u.getRolesJson()));
        m.put("expireAt", u.getExpireAt());
        m.put("daysLeft", u.getDaysLeft());
        m.put("status", u.getStatus());
        m.put("builtin", isBuiltInAdmin(u));
        return m;
    }

    public Map<String, Object> createUser(Map<String, Object> body) {
        long cnt = userMapper.selectCount(null);
        String name = String.valueOf(body.getOrDefault("name", "新员工")).trim();
        String m4a = String.valueOf(body.getOrDefault("master4aId", "user" + cnt)).trim();
        String rawEmpNo = body.get("empNo") != null ? String.valueOf(body.get("empNo")).trim() : "";
        String empNo = rawEmpNo.isBlank() ? ("E001" + (3100 + cnt)) : rawEmpNo;
        String orgId = body.containsKey("orgId") && body.get("orgId") != null
                ? String.valueOf(body.get("orgId")).trim() : "00601";
        String orgName;
        if (orgId.isBlank()) {
            orgName = "未关联组织";
        } else {
            IamOrgUnit ou = orgUnitMapper.selectById(orgId);
            orgName = ou != null ? (ou.getOrgCode() + " · " + ou.getOrgName()) : (orgId + " · 信息技术中心");
        }

        LocalDate maxExpire = LocalDate.now().plusYears(1);
        LocalDate expireDate = maxExpire;
        if (body.get("expireAt") != null && !String.valueOf(body.get("expireAt")).isBlank()) {
            try {
                LocalDate parsed = LocalDate.parse(String.valueOf(body.get("expireAt")).trim());
                expireDate = parsed.isAfter(maxExpire) ? maxExpire : parsed;
            } catch (Exception ignored) {}
        }
        int daysLeft = (int) Math.max(1, java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), expireDate));

        Object rawRoles = body.get("roles");
        Object rolesToSave = (rawRoles instanceof List<?> list && !list.isEmpty()) ? list : List.of("CONSUMER");

        IamUser u = new IamUser();
        u.setUserId("u_" + System.currentTimeMillis() % 100000);
        u.setEmpNo(empNo);
        u.setName(name);
        u.setPhoneMasked(String.valueOf(body.getOrDefault("phoneMasked", "138****8899")));
        u.setEmail(m4a + "@corp.internal");
        u.setOrgId(orgId);
        u.setOrgName(orgName);
        u.setMaster4aId(m4a);
        u.setSubAccount(m4a + "_01");
        u.setRolesJson(toJson(rolesToSave));
        u.setExpireAt(expireDate.toString());
        u.setDaysLeft(daysLeft);
        u.setStatus("ACTIVE");
        u.setBuiltin(false);
        userMapper.insert(u);
        return userToMap(u);
    }

    public void updateUser(IamUser u) {
        userMapper.updateById(u);
    }

    // ===================== Permission Menus (DB-backed) =====================

    public List<Map<String, Object>> listPermissionMenus(boolean includeDisabled) {
        if (permissionMenuMapper == null) return List.of();
        LambdaQueryWrapper<IamPermissionMenu> qw = new LambdaQueryWrapper<IamPermissionMenu>()
                .orderByAsc(IamPermissionMenu::getSortOrder, IamPermissionMenu::getPermCode);
        if (!includeDisabled) {
            qw.eq(IamPermissionMenu::getEnabled, true);
        }
        return permissionMenuMapper.selectList(qw).stream().map(this::permissionMenuToMap).toList();
    }

    public List<Map<String, Object>> listPermissionMenuGroups(String menuTypeFilter) {
        List<Map<String, Object>> flat = listPermissionMenus(false);
        String filter = menuTypeFilter == null ? "" : menuTypeFilter.trim().toUpperCase(Locale.ROOT);
        Map<String, Map<String, Object>> grouped = new LinkedHashMap<>();
        for (Map<String, Object> item : flat) {
            String mt = String.valueOf(item.getOrDefault("menuType", "CONSOLE")).toUpperCase(Locale.ROOT);
            if (!filter.isBlank() && !filter.equals(mt)) continue;
            String gCode = String.valueOf(item.getOrDefault("groupCode", "OTHER"));
            Map<String, Object> grp = grouped.computeIfAbsent(gCode, k -> {
                Map<String, Object> g = new LinkedHashMap<>();
                g.put("groupCode", gCode);
                g.put("groupName", item.getOrDefault("groupName", gCode));
                g.put("menuType", mt);
                g.put("dotColor", item.getOrDefault("dotColor", "#38bdf8"));
                g.put("items", new ArrayList<Map<String, Object>>());
                return g;
            });
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> items = (List<Map<String, Object>>) grp.get("items");
            items.add(item);
        }
        return new ArrayList<>(grouped.values());
    }

    public Set<String> getActivePermissionCodes() {
        Set<String> codes = new LinkedHashSet<>();
        for (Map<String, Object> m : listPermissionMenus(false)) {
            codes.add(String.valueOf(m.get("code")));
        }
        return codes;
    }

    public List<String> normalizeRolePermissions(List<String> rawPerms) {
        if (rawPerms == null) return new ArrayList<>();
        Set<String> active = getActivePermissionCodes();
        LinkedHashSet<String> cleaned = new LinkedHashSet<>();
        for (String p : rawPerms) {
            if (p == null) continue;
            String code = p.trim();
            if (code.isBlank()) continue;
            if ("C04".equals(code)) code = "P06";
            else if ("P02".equals(code) || "P03".equals(code)) code = "P01";
            if (active.isEmpty() || active.contains(code)) {
                cleaned.add(code);
            }
        }
        return new ArrayList<>(cleaned);
    }

    public List<String> findInvalidPermissionCodes(List<String> rawPerms) {
        if (rawPerms == null || rawPerms.isEmpty()) return List.of();
        Set<String> active = getActivePermissionCodes();
        if (active.isEmpty()) return List.of();
        List<String> invalid = new ArrayList<>();
        for (String p : rawPerms) {
            if (p == null) continue;
            String code = p.trim();
            if (code.isBlank()) continue;
            if ("C04".equals(code) || "P02".equals(code) || "P03".equals(code)) continue;
            if (!active.contains(code)) invalid.add(code);
        }
        return invalid;
    }

    public List<String> resolveUserPermissions(List<String> roleCodes) {
        Set<String> active = getActivePermissionCodes();
        if (roleCodes == null || roleCodes.isEmpty()) return List.of();
        if (roleCodes.contains("PLATFORM_ADMIN") && !active.isEmpty()) {
            return new ArrayList<>(active);
        }
        LinkedHashSet<String> merged = new LinkedHashSet<>();
        if (roleMapper != null) {
            for (String rc : roleCodes) {
                IamRole role = roleMapper.selectById(rc);
                if (role != null) {
                    merged.addAll(normalizeRolePermissions(fromJsonStringList(role.getPermissionsJson())));
                } else if ("CONSUMER".equals(rc)) {
                    for (String portalCode : List.of("P01", "S01", "P04", "P05", "P06")) {
                        if (active.isEmpty() || active.contains(portalCode)) merged.add(portalCode);
                    }
                }
            }
        }
        return new ArrayList<>(merged);
    }

    public String resolveUserDataScope(List<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) return "SERVICE_ORG";
        if (roleCodes.contains("PLATFORM_ADMIN")) return "ALL";
        if (roleMapper != null) {
            for (String rc : roleCodes) {
                IamRole role = roleMapper.selectById(rc);
                if (role != null && "ALL".equalsIgnoreCase(role.getDataScope())) {
                    return "ALL";
                }
            }
        }
        return "SERVICE_ORG";
    }

    public Set<String> resolveAllowedOrgIds(String userOrgId) {
        if (userOrgId == null || userOrgId.isBlank()) return Set.of();
        LinkedHashSet<String> allowed = new LinkedHashSet<>();
        allowed.add(userOrgId);
        if (orgUnitMapper != null) {
            List<IamOrgUnit> allOrgs = orgUnitMapper.selectList(null);
            String basePath = null;
            for (IamOrgUnit o : allOrgs) {
                if (userOrgId.equals(o.getOrgId()) || userOrgId.equals(o.getOrgCode())) {
                    if (o.getOrgId() != null) allowed.add(o.getOrgId());
                    if (o.getOrgCode() != null) allowed.add(o.getOrgCode());
                    basePath = o.getOrgPath();
                    break;
                }
            }
            if (basePath != null && !basePath.isBlank()) {
                for (IamOrgUnit o : allOrgs) {
                    if (o.getOrgPath() != null && o.getOrgPath().startsWith(basePath)) {
                        if (o.getOrgId() != null) allowed.add(o.getOrgId());
                        if (o.getOrgCode() != null) allowed.add(o.getOrgCode());
                        allowed.addAll(fromJsonStringList(o.getLinkedServiceOrgsJson()));
                    }
                }
            }
        }
        if (serviceOrgMapper != null) {
            for (IamServiceOrg so : serviceOrgMapper.selectList(null)) {
                if (so.getOrgCode() != null && (allowed.contains(so.getOrgCode())
                        || (so.getDeptCode() != null && allowed.contains(so.getDeptCode())))) {
                    allowed.add(so.getOrgCode());
                    if (so.getDeptCode() != null) allowed.add(so.getDeptCode());
                }
            }
        }
        return allowed;
    }

    private Map<String, Object> permissionMenuToMap(IamPermissionMenu m) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("code", m.getPermCode());
        out.put("name", m.getMenuName());
        out.put("groupCode", m.getGroupCode());
        out.put("groupName", m.getGroupName());
        out.put("menuType", m.getMenuType() != null ? m.getMenuType() : "CONSOLE");
        out.put("routePath", m.getRoutePath() != null ? m.getRoutePath() : "");
        out.put("icon", m.getIcon() != null ? m.getIcon() : "");
        out.put("dotColor", m.getDotColor() != null ? m.getDotColor() : "#38bdf8");
        out.put("sortOrder", m.getSortOrder() != null ? m.getSortOrder() : 0);
        out.put("enabled", !Boolean.FALSE.equals(m.getEnabled()));
        out.put("description", m.getDescription() != null ? m.getDescription() : "");
        return out;
    }

    // ===================== Roles & SoD =====================

    public List<Map<String, Object>> listRoles() {
        List<IamUser> activeUsers = userMapper == null ? List.of() : userMapper.selectList(null).stream()
                .filter(u -> u.getStatus() == null || (!"CLOSED".equalsIgnoreCase(u.getStatus()) && !"RESIGNED".equalsIgnoreCase(u.getStatus())))
                .toList();
        return roleMapper.selectList(null).stream().map(r -> {
            Map<String, Object> m = roleToMap(r);
            List<Map<String, Object>> members = new ArrayList<>();
            for (IamUser u : activeUsers) {
                List<String> uRoles = fromJsonStringList(u.getRolesJson());
                if (uRoles.contains(r.getRoleCode())) {
                    Map<String, Object> mu = new LinkedHashMap<>();
                    mu.put("userId", u.getUserId());
                    mu.put("name", u.getName());
                    mu.put("empNo", u.getEmpNo());
                    mu.put("orgName", u.getOrgName());
                    mu.put("status", u.getStatus());
                    members.add(mu);
                }
            }
            m.put("memberCount", members.size());
            m.put("members", members);
            return m;
        }).toList();
    }

    public IamRole findRoleEntity(String roleCode) {
        return roleMapper.selectById(roleCode);
    }

    public Map<String, Object> roleToMap(IamRole r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("roleCode", r.getRoleCode());
        m.put("roleName", r.getRoleName());
        m.put("dataScope", r.getDataScope());
        m.put("builtin", Boolean.TRUE.equals(r.getBuiltin()));
        m.put("desc", r.getDescription());
        m.put("permissions", normalizeRolePermissions(fromJsonStringList(r.getPermissionsJson())));
        return m;
    }

    public Map<String, Object> createRole(Map<String, Object> body) {
        String code = "CUSTOM_" + (System.currentTimeMillis() % 100000);
        if (roleMapper.selectById(code) != null) {
            code = "CUSTOM_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);
        }
        IamRole r = new IamRole();
        r.setRoleCode(code);
        r.setRoleName(String.valueOf(body.getOrDefault("roleName", "新建自定义角色")).trim());
        r.setDataScope(String.valueOf(body.getOrDefault("dataScope", "SERVICE_ORG")).trim());
        r.setBuiltin(false);
        r.setDescription(String.valueOf(body.getOrDefault("desc", "自定义业务岗位角色")).trim());
        List<String> defaultPerms = List.of("P01", "S01");
        Object rawPerms = body.get("permissions");
        List<String> inputPerms = (rawPerms instanceof List<?> list)
                ? list.stream().map(String::valueOf).toList()
                : defaultPerms;
        r.setPermissionsJson(toJson(normalizeRolePermissions(inputPerms)));
        roleMapper.insert(r);
        Map<String, Object> out = roleToMap(r);
        out.put("memberCount", 0);
        out.put("members", List.of());
        return out;
    }

    public void updateRole(IamRole r) {
        roleMapper.updateById(r);
    }

    public int deleteRole(String roleCode) {
        int removedFromUsers = 0;
        if (userMapper != null) {
            for (IamUser u : userMapper.selectList(null)) {
                List<String> uRoles = new ArrayList<>(fromJsonStringList(u.getRolesJson()));
                if (uRoles.remove(roleCode)) {
                    u.setRolesJson(toJson(uRoles));
                    userMapper.updateById(u);
                    removedFromUsers++;
                }
            }
        }
        roleMapper.deleteById(roleCode);
        return removedFromUsers;
    }

    public Map<String, String> roleNameLookup() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("KEY_ADMIN", "密钥管理员");
        map.put("CONSUMER", "普通消费者");
        if (roleMapper != null) {
            for (IamRole r : roleMapper.selectList(null)) {
                map.put(r.getRoleCode(), r.getRoleName());
            }
        }
        return map;
    }

    public List<Map<String, Object>> listSodRules() {
        if (sodRuleMapper == null) return List.of();
        List<IamUser> activeUsers = userMapper == null ? List.of() : userMapper.selectList(null).stream()
                .filter(u -> u.getStatus() == null || (!"CLOSED".equalsIgnoreCase(u.getStatus()) && !"RESIGNED".equalsIgnoreCase(u.getStatus())))
                .toList();
        Map<String, String> roleNames = roleNameLookup();
        return sodRuleMapper.selectList(null).stream().map(s -> sodRuleToMap(s, activeUsers, roleNames)).toList();
    }

    private Map<String, Object> sodRuleToMap(IamSodRule s, List<IamUser> activeUsers, Map<String, String> roleNames) {
        String rType = (s.getRuleType() == null || s.getRuleType().isBlank()) ? "ROLE_CONFLICT" : s.getRuleType();
        List<String> leftRoles = fromJsonStringList(s.getLeftRolesJson());
        List<String> rightRoles = fromJsonStringList(s.getRightRolesJson());
        List<Map<String, Object>> violations = new ArrayList<>();
        if (Boolean.TRUE.equals(s.getEnabled()) && "ROLE_CONFLICT".equalsIgnoreCase(rType) && !leftRoles.isEmpty() && !rightRoles.isEmpty()) {
            for (IamUser u : activeUsers) {
                List<String> uRoles = fromJsonStringList(u.getRolesJson());
                List<String> hitLeft = leftRoles.stream().filter(uRoles::contains).toList();
                List<String> hitRight = rightRoles.stream().filter(uRoles::contains).toList();
                if (!hitLeft.isEmpty() && !hitRight.isEmpty()) {
                    Map<String, Object> v = new LinkedHashMap<>();
                    v.put("userId", u.getUserId());
                    v.put("name", u.getName());
                    v.put("empNo", u.getEmpNo());
                    v.put("orgName", u.getOrgName());
                    v.put("leftMatched", hitLeft);
                    v.put("rightMatched", hitRight);
                    v.put("leftMatchedNames", hitLeft.stream().map(c -> roleNames.getOrDefault(c, c)).toList());
                    v.put("rightMatchedNames", hitRight.stream().map(c -> roleNames.getOrDefault(c, c)).toList());
                    violations.add(v);
                }
            }
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("name", s.getName());
        m.put("desc", s.getDescription());
        m.put("ruleType", rType);
        m.put("leftRoles", leftRoles);
        m.put("rightRoles", rightRoles);
        m.put("leftRoleNames", leftRoles.stream().map(c -> roleNames.getOrDefault(c, c)).toList());
        m.put("rightRoleNames", rightRoles.stream().map(c -> roleNames.getOrDefault(c, c)).toList());
        m.put("action", s.getAction() != null ? s.getAction() : "BLOCK");
        m.put("enabled", Boolean.TRUE.equals(s.getEnabled()));
        m.put("builtin", Boolean.TRUE.equals(s.getBuiltin()));
        m.put("violationCount", violations.size());
        m.put("violations", violations);
        return m;
    }

    public Map<String, List<Map<String, Object>>> evaluateSodConflicts(List<String> candidateRoles) {
        List<Map<String, Object>> blocking = new ArrayList<>();
        List<Map<String, Object>> warnings = new ArrayList<>();
        if (candidateRoles == null || candidateRoles.size() < 2) {
            return Map.of("blocking", blocking, "warnings", warnings);
        }
        Map<String, String> roleNames = roleNameLookup();
        List<IamSodRule> rules = sodRuleMapper == null ? List.of() : sodRuleMapper.selectList(null);
        boolean evaluatedFromDb = false;
        for (IamSodRule s : rules) {
            if (!Boolean.TRUE.equals(s.getEnabled())) continue;
            String rType = (s.getRuleType() == null || s.getRuleType().isBlank()) ? "ROLE_CONFLICT" : s.getRuleType();
            if (!"ROLE_CONFLICT".equalsIgnoreCase(rType)) continue;
            List<String> left = fromJsonStringList(s.getLeftRolesJson());
            List<String> right = fromJsonStringList(s.getRightRolesJson());
            if (left.isEmpty() || right.isEmpty()) continue;
            evaluatedFromDb = true;
            List<String> hitLeft = left.stream().filter(candidateRoles::contains).toList();
            List<String> hitRight = right.stream().filter(candidateRoles::contains).toList();
            if (!hitLeft.isEmpty() && !hitRight.isEmpty()) {
                List<String> ln = hitLeft.stream().map(c -> roleNames.getOrDefault(c, c)).toList();
                List<String> rn = hitRight.stream().map(c -> roleNames.getOrDefault(c, c)).toList();
                String act = s.getAction() != null ? s.getAction().toUpperCase(Locale.ROOT) : "BLOCK";
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("ruleId", s.getId());
                item.put("ruleName", s.getName());
                item.put("action", act);
                item.put("leftMatched", hitLeft);
                item.put("rightMatched", hitRight);
                item.put("leftMatchedNames", ln);
                item.put("rightMatchedNames", rn);
                item.put("message", "命中互斥规则「" + s.getName() + "」：「" + String.join("、", ln) + "」与「" + String.join("、", rn) + "」不可同时持有");
                if ("BLOCK".equals(act)) blocking.add(item);
                else warnings.add(item);
            }
        }
        // Fallback safety floor when running in minimal unit tests with empty sodRuleMapper
        if (!evaluatedFromDb && candidateRoles.contains("SECURITY_AUDITOR")
                && (candidateRoles.contains("PROVIDER") || candidateRoles.contains("PLATFORM_ADMIN"))) {
            blocking.add(Map.of(
                    "ruleId", "SOD-003",
                    "ruleName", "安全审计员独立只读互斥",
                    "action", "BLOCK",
                    "leftMatched", List.of("SECURITY_AUDITOR"),
                    "rightMatched", candidateRoles.stream().filter(r -> "PROVIDER".equals(r) || "PLATFORM_ADMIN".equals(r)).toList(),
                    "message", "触发互斥拦截：安全审计员严禁兼任能力提供者或平台超级管理员"
            ));
        }
        return Map.of("blocking", blocking, "warnings", warnings);
    }

    public IamSodRule findSodRuleEntity(String id) {
        return sodRuleMapper == null ? null : sodRuleMapper.selectById(id);
    }

    public Map<String, Object> createSodRule(Map<String, Object> body) {
        String id = "SOD-" + (100 + (System.currentTimeMillis() % 900));
        while (sodRuleMapper.selectById(id) != null) {
            id = "SOD-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase(Locale.ROOT);
        }
        IamSodRule r = new IamSodRule();
        r.setId(id);
        r.setName(String.valueOf(body.getOrDefault("name", "自定义权限互斥规则")).trim());
        r.setDescription(String.valueOf(body.getOrDefault("desc", "")).trim());
        r.setRuleType("ROLE_CONFLICT");
        r.setLeftRolesJson(toJson(body.getOrDefault("leftRoles", List.of())));
        r.setRightRolesJson(toJson(body.getOrDefault("rightRoles", List.of())));
        String act = String.valueOf(body.getOrDefault("action", "BLOCK")).trim().toUpperCase(Locale.ROOT);
        if (!List.of("BLOCK", "WARN", "APPROVAL").contains(act)) act = "BLOCK";
        r.setAction(act);
        r.setEnabled(body.get("enabled") == null || Boolean.TRUE.equals(body.get("enabled")));
        r.setBuiltin(false);
        sodRuleMapper.insert(r);
        List<IamUser> activeUsers = userMapper == null ? List.of() : userMapper.selectList(null).stream()
                .filter(u -> u.getStatus() == null || (!"CLOSED".equalsIgnoreCase(u.getStatus()) && !"RESIGNED".equalsIgnoreCase(u.getStatus())))
                .toList();
        return sodRuleToMap(r, activeUsers, roleNameLookup());
    }

    public Map<String, Object> updateSodRule(String id, Map<String, Object> body) {
        IamSodRule r = sodRuleMapper.selectById(id);
        if (r == null) return null;
        if (body.get("name") != null && !String.valueOf(body.get("name")).isBlank()) {
            r.setName(String.valueOf(body.get("name")).trim());
        }
        if (body.get("desc") != null) {
            r.setDescription(String.valueOf(body.get("desc")).trim());
        }
        if (body.get("action") != null) {
            String act = String.valueOf(body.get("action")).trim().toUpperCase(Locale.ROOT);
            if (List.of("BLOCK", "WARN", "APPROVAL").contains(act)) r.setAction(act);
        }
        if (body.get("enabled") != null) {
            r.setEnabled(Boolean.TRUE.equals(body.get("enabled")));
        }
        if (body.get("leftRoles") instanceof List<?> left) {
            r.setLeftRolesJson(toJson(left.stream().map(String::valueOf).distinct().toList()));
        }
        if (body.get("rightRoles") instanceof List<?> right) {
            r.setRightRolesJson(toJson(right.stream().map(String::valueOf).distinct().toList()));
        }
        sodRuleMapper.updateById(r);
        List<IamUser> activeUsers = userMapper == null ? List.of() : userMapper.selectList(null).stream()
                .filter(u -> u.getStatus() == null || (!"CLOSED".equalsIgnoreCase(u.getStatus()) && !"RESIGNED".equalsIgnoreCase(u.getStatus())))
                .toList();
        return sodRuleToMap(r, activeUsers, roleNameLookup());
    }

    public boolean deleteSodRule(String id) {
        return sodRuleMapper != null && sodRuleMapper.deleteById(id) > 0;
    }

    public void toggleSodRule(String id, boolean enabled) {
        IamSodRule r = sodRuleMapper.selectById(id);
        if (r != null) {
            r.setEnabled(enabled);
            sodRuleMapper.updateById(r);
        }
    }

    // ===================== Auth Providers, Gateway Config, Sessions =====================

    public List<Map<String, Object>> listAuthProviders() {
        if (authProviderMapper == null) return List.of();
        return authProviderMapper.selectList(null).stream()
                .sorted((a, b) -> {
                    int pa = Boolean.TRUE.equals(a.getIsPrimary()) ? 0 : 1;
                    int pb = Boolean.TRUE.equals(b.getIsPrimary()) ? 0 : 1;
                    if (pa != pb) return Integer.compare(pa, pb);
                    return String.valueOf(a.getId()).compareTo(String.valueOf(b.getId()));
                })
                .map(this::providerToMap).toList();
    }

    public List<Map<String, Object>> listPublicWebSsoProviders() {
        return listAuthProviders().stream()
                .filter(p -> Boolean.TRUE.equals(p.get("enabled")) && Boolean.TRUE.equals(p.get("webLoginEnabled")))
                .map(p -> {
                    Map<String, Object> pub = new LinkedHashMap<>();
                    pub.put("id", p.get("id"));
                    pub.put("name", p.get("name"));
                    pub.put("protocol", p.get("protocol"));
                    pub.put("isPrimary", p.get("isPrimary"));
                    return pub;
                }).toList();
    }

    public IamAuthProvider findAuthProvider(String id) {
        return authProviderMapper == null ? null : authProviderMapper.selectById(id);
    }

    public Map<String, Object> providerToMap(IamAuthProvider p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("name", p.getName());
        m.put("protocol", p.getProtocol());
        m.put("issuerUrl", p.getIssuerUrl() != null ? p.getIssuerUrl() : "");
        m.put("clientId", p.getClientId() != null ? p.getClientId() : "");
        m.put("hasClientSecret", p.getClientSecretEnc() != null && !p.getClientSecretEnc().isBlank());
        String cb = p.getCallbackUrl();
        if ((cb == null || cb.isBlank()) && !Boolean.FALSE.equals(p.getWebLoginEnabled())) {
            cb = "https://intellihub.corp.internal/api/v1/auth/sso/callback/" + p.getId();
        }
        m.put("callbackUrl", cb != null ? cb : "");
        Map<String, Object> attr = (p.getAttrMappingJson() != null && !p.getAttrMappingJson().isBlank())
                ? fromJsonMap(p.getAttrMappingJson()) : new LinkedHashMap<>();
        if (attr.isEmpty()) {
            attr.put("username", "preferred_username");
            attr.put("name", "name");
            attr.put("email", "email");
            attr.put("orgCode", "dept_code");
        }
        m.put("attrMapping", attr);
        m.put("webLoginEnabled", !Boolean.FALSE.equals(p.getWebLoginEnabled()));
        m.put("builtin", Boolean.TRUE.equals(p.getBuiltin()));
        m.put("enabled", Boolean.TRUE.equals(p.getEnabled()));
        m.put("isPrimary", Boolean.TRUE.equals(p.getIsPrimary()));
        m.put("lastTest", p.getLastTest() != null ? p.getLastTest() : "尚未测试");
        return m;
    }

    public Map<String, Object> createAuthProvider(Map<String, Object> body, CryptoService crypto) {
        String id = "idp_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        IamAuthProvider p = new IamAuthProvider();
        p.setId(id);
        p.setBuiltin(false);
        p.setEnabled(body.get("enabled") == null || Boolean.TRUE.equals(body.get("enabled")));
        p.setIsPrimary(Boolean.TRUE.equals(body.get("isPrimary")));
        p.setLastTest("尚未测试");
        applyProviderFields(p, body, crypto);
        if (Boolean.TRUE.equals(p.getIsPrimary())) clearOtherPrimaryProviders(id);
        authProviderMapper.insert(p);
        return providerToMap(p);
    }

    public Map<String, Object> saveAuthProvider(String id, Map<String, Object> body, CryptoService crypto) {
        IamAuthProvider p = authProviderMapper.selectById(id);
        if (p == null) return null;
        applyProviderFields(p, body, crypto);
        if (body.containsKey("enabled")) p.setEnabled(Boolean.TRUE.equals(body.get("enabled")));
        if (body.containsKey("isPrimary")) {
            boolean prim = Boolean.TRUE.equals(body.get("isPrimary"));
            p.setIsPrimary(prim);
            if (prim) clearOtherPrimaryProviders(id);
        }
        authProviderMapper.updateById(p);
        return providerToMap(p);
    }

    private void clearOtherPrimaryProviders(String keepId) {
        for (IamAuthProvider other : authProviderMapper.selectList(null)) {
            if (!keepId.equals(other.getId()) && Boolean.TRUE.equals(other.getIsPrimary())) {
                other.setIsPrimary(false);
                authProviderMapper.updateById(other);
            }
        }
    }

    private void applyProviderFields(IamAuthProvider p, Map<String, Object> body, CryptoService crypto) {
        if (body.get("name") != null) p.setName(String.valueOf(body.get("name")).trim());
        if (body.get("protocol") != null) p.setProtocol(String.valueOf(body.get("protocol")).trim());
        if (body.get("issuerUrl") != null) p.setIssuerUrl(String.valueOf(body.get("issuerUrl")).trim());
        if (body.get("clientId") != null) p.setClientId(String.valueOf(body.get("clientId")).trim());
        if (body.containsKey("webLoginEnabled")) {
            p.setWebLoginEnabled(Boolean.TRUE.equals(body.get("webLoginEnabled")));
        } else if (p.getWebLoginEnabled() == null) {
            String proto = String.valueOf(p.getProtocol() != null ? p.getProtocol() : "").toUpperCase();
            p.setWebLoginEnabled(!proto.contains("LDAP"));
        }
        if (body.get("callbackUrl") != null && !String.valueOf(body.get("callbackUrl")).isBlank()) {
            p.setCallbackUrl(String.valueOf(body.get("callbackUrl")).trim());
        } else if (p.getCallbackUrl() == null || p.getCallbackUrl().isBlank()) {
            p.setCallbackUrl(Boolean.TRUE.equals(p.getWebLoginEnabled())
                    ? "https://intellihub.corp.internal/api/v1/auth/sso/callback/" + p.getId() : "");
        }
        if (body.get("clientSecret") != null && !String.valueOf(body.get("clientSecret")).trim().isBlank()) {
            String rawSec = String.valueOf(body.get("clientSecret")).trim();
            p.setClientSecretEnc(crypto != null ? crypto.encryptSecret(rawSec) : rawSec);
        }
        if (body.get("attrMapping") instanceof Map<?, ?> am) {
            p.setAttrMappingJson(toJson(am));
        }
    }

    public boolean deleteAuthProvider(String id) {
        IamAuthProvider p = authProviderMapper.selectById(id);
        if (p == null) return false;
        authProviderMapper.deleteById(id);
        return true;
    }

    public void updateAuthProvider(IamAuthProvider p) {
        authProviderMapper.updateById(p);
    }

    public Map<String, Object> getGatewayAuthConfig() {
        IamGatewayAuthConfig cfg = gatewayAuthConfigMapper == null ? null : gatewayAuthConfigMapper.selectById("default");
        Map<String, Object> map = cfg == null ? new LinkedHashMap<>() : new LinkedHashMap<>(fromJsonMap(cfg.getConfigJson()));
        map.putIfAbsent("passwordLoginEnabled", true);
        map.putIfAbsent("smsLoginEnabled", true);
        map.putIfAbsent("enforceSsoOnly", false);
        map.putIfAbsent("ssoAutoProvision", true);
        map.putIfAbsent("ssoDefaultRole", "CONSUMER");
        map.putIfAbsent("persistentSession", true);
        map.putIfAbsent("sessionTtlHours", 24);
        map.putIfAbsent("jwtTtlMin", 15);
        map.putIfAbsent("maxFailedAttempts", 5);
        map.putIfAbsent("lockMinutes", 15);
        map.putIfAbsent("keyRotationEnabled", true);
        map.putIfAbsent("keyRotationGraceHours", 24);
        map.putIfAbsent("requireMfaHighRisk", true);
        map.putIfAbsent("enforcePkce", true);
        map.putIfAbsent("defaultObo", true);
        map.putIfAbsent("rfc9728Endpoint", "https://mcp.corp.internal/.well-known/oauth-protected-resource");
        return map;
    }

    public Map<String, Object> saveGatewayAuthConfig(Map<String, Object> updates) {
        Map<String, Object> current = getGatewayAuthConfig();
        current.putAll(updates);
        int graceHours = 24;
        try {
            graceHours = Integer.parseInt(String.valueOf(current.getOrDefault("keyRotationGraceHours", 24)));
        } catch (Exception ignored) {}
        graceHours = Math.max(0, Math.min(168, graceHours));
        current.put("keyRotationGraceHours", graceHours);
        current.put("keyRotationEnabled", Boolean.TRUE.equals(current.get("keyRotationEnabled")) && graceHours > 0);
        int ttlHours = 24;
        try {
            ttlHours = Integer.parseInt(String.valueOf(current.getOrDefault("sessionTtlHours", 24)));
        } catch (Exception ignored) {}
        ttlHours = Math.max(1, Math.min(720, ttlHours));
        current.put("sessionTtlHours", ttlHours);
        int maxFail = 5;
        try {
            maxFail = Integer.parseInt(String.valueOf(current.getOrDefault("maxFailedAttempts", 5)));
        } catch (Exception ignored) {}
        current.put("maxFailedAttempts", Math.max(3, Math.min(20, maxFail)));
        int lockMin = 15;
        try {
            lockMin = Integer.parseInt(String.valueOf(current.getOrDefault("lockMinutes", 15)));
        } catch (Exception ignored) {}
        current.put("lockMinutes", Math.max(1, Math.min(1440, lockMin)));
        IamGatewayAuthConfig cfg = new IamGatewayAuthConfig();
        cfg.setConfigKey("default");
        cfg.setConfigJson(toJson(current));
        if (gatewayAuthConfigMapper.selectById("default") != null) {
            gatewayAuthConfigMapper.updateById(cfg);
        } else {
            gatewayAuthConfigMapper.insert(cfg);
        }
        return current;
    }

    public IamSession findSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank() || sessionMapper == null) return null;
        return sessionMapper.selectById(sessionId);
    }

    public List<Map<String, Object>> listActiveSessions() {
        return listActiveSessions(null);
    }

    public List<Map<String, Object>> listActiveSessions(String currentJti) {
        if (sessionMapper == null) return List.of();
        Map<String, IamUser> userMap = new HashMap<>();
        if (userMapper != null) {
            for (IamUser u : userMapper.selectList(null)) userMap.put(u.getUserId(), u);
        }
        long nowSec = java.time.Instant.now().getEpochSecond();
        return sessionMapper.selectList(new LambdaQueryWrapper<IamSession>().eq(IamSession::getRevoked, false))
                .stream()
                .filter(s -> s.getExpiresAt() == null || s.getExpiresAt() > nowSec)
                .map(s -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    boolean isCur = currentJti != null && currentJti.equals(s.getSessionId());
                    IamUser u = userMap.get(s.getUserId());
                    String dev = s.getDevice() != null ? s.getDevice() : "";
                    String[] parsed = classifyDevice(dev);
                    m.put("sessionId", s.getSessionId());
                    m.put("userId", s.getUserId());
                    m.put("userName", s.getUserName());
                    m.put("empNo", u != null && u.getEmpNo() != null ? u.getEmpNo() : "");
                    m.put("orgName", u != null && u.getOrgName() != null ? u.getOrgName() : "");
                    m.put("roles", u != null ? fromJsonStringList(u.getRolesJson()) : List.of());
                    m.put("loginType", s.getLoginType() != null ? s.getLoginType() : "SSO");
                    m.put("ip", s.getIp() != null ? s.getIp() : "127.0.0.1");
                    m.put("device", dev);
                    m.put("clientCategory", parsed[0]);
                    m.put("clientDisplay", parsed[1]);
                    m.put("lastActiveAt", s.getLastActiveAt() != null ? s.getLastActiveAt() : "");
                    m.put("expiresAt", s.getExpiresAt());
                    m.put("isCurrent", isCur);
                    m.put("revoked", Boolean.TRUE.equals(s.getRevoked()));
                    return m;
                })
                .sorted((a, b) -> {
                    boolean ca = Boolean.TRUE.equals(a.get("isCurrent"));
                    boolean cb = Boolean.TRUE.equals(b.get("isCurrent"));
                    if (ca != cb) return ca ? -1 : 1;
                    return String.valueOf(b.get("lastActiveAt")).compareTo(String.valueOf(a.get("lastActiveAt")));
                })
                .toList();
    }

    private String[] classifyDevice(String ua) {
        String low = ua == null ? "" : ua.toLowerCase();
        if (low.contains("python") || low.contains("urllib") || low.contains("curl") || low.contains("postman") || low.contains("httpclient") || low.contains("java/")) {
            String tool = low.contains("python") || low.contains("urllib") ? "Python"
                    : low.contains("curl") ? "curl"
                    : low.contains("postman") ? "Postman" : "HTTP";
            return new String[]{"API_SCRIPT", "API 客户端 · " + tool};
        }
        if (low.contains("cursor") || low.contains("claude") || low.contains("mcp")) {
            return new String[]{"MCP_CLIENT", ua.isBlank() ? "MCP 客户端" : ua};
        }
        String browser = low.contains("edg") ? "Edge"
                : low.contains("chrome") ? "Chrome"
                : low.contains("firefox") ? "Firefox"
                : low.contains("safari") ? "Safari" : "桌面浏览器";
        String os = low.contains("mac") ? "macOS"
                : low.contains("win") ? "Windows"
                : low.contains("linux") ? "Linux"
                : low.contains("iphone") || low.contains("ipad") ? "iOS"
                : low.contains("android") ? "Android" : "";
        return new String[]{"BROWSER", os.isBlank() ? browser : (browser + " · " + os)};
    }

    public int revokeSessionsByUserExcept(String userId, String keepJti) {
        if (sessionMapper == null) return 0;
        int cnt = 0;
        List<IamSession> list = sessionMapper.selectList(
                new LambdaQueryWrapper<IamSession>().eq(IamSession::getUserId, userId).eq(IamSession::getRevoked, false));
        for (IamSession s : list) {
            if (keepJti != null && keepJti.equals(s.getSessionId())) continue;
            s.setRevoked(true);
            sessionMapper.updateById(s);
            cnt++;
        }
        return cnt;
    }

    public int cleanupScriptSessions(String keepJti) {
        if (sessionMapper == null) return 0;
        int cnt = 0;
        List<IamSession> list = sessionMapper.selectList(
                new LambdaQueryWrapper<IamSession>().eq(IamSession::getRevoked, false));
        for (IamSession s : list) {
            if (keepJti != null && keepJti.equals(s.getSessionId())) continue;
            if ("API_SCRIPT".equals(classifyDevice(s.getDevice())[0])) {
                s.setRevoked(true);
                sessionMapper.updateById(s);
                cnt++;
            }
        }
        return cnt;
    }

    public void revokeSessionsByUser(String userId) {
        if (sessionMapper == null || userId == null || userId.isBlank()) return;
        List<IamSession> list = sessionMapper.selectList(new LambdaQueryWrapper<IamSession>().eq(IamSession::getUserId, userId));
        if (list == null) return;
        for (IamSession s : list) {
            s.setRevoked(true);
            sessionMapper.updateById(s);
        }
    }

    public void revokeSession(String sessionId) {
        if (sessionMapper == null || sessionId == null || sessionId.isBlank()) return;
        IamSession s = sessionMapper.selectById(sessionId);
        if (s != null) {
            s.setRevoked(true);
            sessionMapper.updateById(s);
        }
    }

    // ===================== Legacy APIs & Network =====================

    public List<Map<String, Object>> listLegacyApis() {
        return legacyApiMapper.selectList(null).stream().map(a -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("apiCode", a.getApiCode());
            m.put("version", a.getVersion());
            m.put("method", a.getMethod());
            m.put("path", a.getPath());
            m.put("cnName", a.getCnName());
            m.put("desc", a.getDescription());
            m.put("defaultTool", a.getDefaultTool());
            m.put("risk", a.getRisk());
            return m;
        }).toList();
    }

    public List<Map<String, Object>> listDomains() {
        return netDomainMapper.selectList(null).stream().map(this::domainToMap).toList();
    }

    private Map<String, Object> domainToMap(NetDomain d) {
        int daysLeft = d.getDaysLeft() != null ? d.getDaysLeft() : 0;
        if (d.getExpireAt() != null && d.getExpireAt().matches("^\\d{4}-\\d{2}-\\d{2}$")) {
            try {
                daysLeft = (int) ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(d.getExpireAt()));
            } catch (Exception ignored) {}
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("domain", d.getDomain());
        m.put("appCode", d.getAppCode());
        m.put("appName", d.getAppName());
        m.put("ip", d.getIp());
        m.put("certType", d.getCertType());
        m.put("algo", d.getAlgo());
        m.put("daysLeft", daysLeft);
        m.put("expireAt", d.getExpireAt());
        m.put("certMode", d.getCertMode() != null && !d.getCertMode().isBlank() ? d.getCertMode() : "PLATFORM_WILDCARD");
        m.put("issuer", d.getIssuer() != null ? d.getIssuer() : "");
        m.put("hasCertPem", d.getCertPem() != null && !d.getCertPem().isBlank());
        m.put("hasPrivateKey", d.getPrivateKeyEnc() != null && !d.getPrivateKeyEnc().isBlank());
        m.put("updatedAt", d.getUpdatedAt() != null ? d.getUpdatedAt() : "");
        return m;
    }

    public Map<String, Object> parseX509Certificate(String pem) {
        if (pem == null || pem.isBlank()) {
            throw new IllegalArgumentException("请上传或粘贴 PEM/CRT 格式的证书内容");
        }
        String trimmed = pem.trim();
        try {
            CertificateFactory cf = CertificateFactory.getInstance("X.509");
            X509Certificate cert = (X509Certificate) cf.generateCertificate(
                    new ByteArrayInputStream(trimmed.getBytes(StandardCharsets.UTF_8)));
            String subject = cert.getSubjectX500Principal().getName();
            String issuerDn = cert.getIssuerX500Principal().getName();
            String cn = extractCn(subject);
            String issuerCn = extractCn(issuerDn);
            List<String> sans = new ArrayList<>();
            try {
                Collection<List<?>> altNames = cert.getSubjectAlternativeNames();
                if (altNames != null) {
                    for (List<?> item : altNames) {
                        if (item.size() >= 2 && Integer.valueOf(2).equals(item.get(0))) {
                            sans.add(String.valueOf(item.get(1)));
                        }
                    }
                }
            } catch (Exception ignored) {}

            PublicKey pk = cert.getPublicKey();
            String algo = pk.getAlgorithm();
            if (pk instanceof RSAPublicKey rsa) {
                algo = "RSA-" + rsa.getModulus().bitLength();
            } else if (pk instanceof ECPublicKey ec) {
                algo = "EC-" + ec.getParams().getOrder().bitLength();
            }

            LocalDate expDate = cert.getNotAfter().toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
            int daysLeft = (int) ChronoUnit.DAYS.between(LocalDate.now(), expDate);
            String detectedDomain = !sans.isEmpty() ? sans.get(0) : cn;

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("domain", detectedDomain);
            out.put("cn", cn);
            out.put("sans", sans);
            out.put("issuer", issuerCn.isBlank() ? issuerDn : issuerCn);
            out.put("algo", algo);
            out.put("expireAt", expDate.toString());
            out.put("daysLeft", daysLeft);
            return out;
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("无法解析证书文件，请确认是有效的 X.509 PEM/CRT 格式（包含 -----BEGIN CERTIFICATE-----）");
        }
    }

    private String extractCn(String dn) {
        if (dn == null) return "";
        for (String part : dn.split(",")) {
            String p = part.trim();
            if (p.toUpperCase(Locale.ROOT).startsWith("CN=")) {
                return p.substring(3).trim();
            }
        }
        return "";
    }

    public Map<String, Object> saveDomain(String existingId, Map<String, Object> body) {
        NetDomain d = existingId != null ? netDomainMapper.selectById(existingId) : null;
        boolean isNew = (d == null);
        if (isNew) {
            d = new NetDomain();
            d.setId("DOM" + (System.currentTimeMillis() % 1000000));
        }
        String certMode = String.valueOf(body.getOrDefault("certMode",
                d.getCertMode() != null ? d.getCertMode() : "PLATFORM_WILDCARD")).trim().toUpperCase(Locale.ROOT);
        if (!List.of("PLATFORM_WILDCARD", "CUSTOM_PEM").contains(certMode)) certMode = "PLATFORM_WILDCARD";

        String domain = body.get("domain") != null ? String.valueOf(body.get("domain")).trim().toLowerCase(Locale.ROOT) : (d.getDomain() != null ? d.getDomain() : "");
        String appCode = body.get("appCode") != null ? String.valueOf(body.get("appCode")).trim() : (d.getAppCode() != null ? d.getAppCode() : "00601001");
        String appName = body.get("appName") != null && !String.valueOf(body.get("appName")).isBlank()
                ? String.valueOf(body.get("appName")).trim()
                : findAppName(appCode);
        String ip = body.get("ip") != null ? String.valueOf(body.get("ip")).trim() : (d.getIp() != null ? d.getIp() : "");

        String certPem = body.get("certPem") != null ? String.valueOf(body.get("certPem")).trim() : "";
        String privateKeyPem = body.get("privateKeyPem") != null ? String.valueOf(body.get("privateKeyPem")).trim() : "";

        if ("CUSTOM_PEM".equals(certMode)) {
            if (!certPem.isBlank()) {
                Map<String, Object> parsed = parseX509Certificate(certPem);
                if (domain.isBlank()) domain = String.valueOf(parsed.getOrDefault("domain", ""));
                d.setCertPem(certPem);
                d.setAlgo(String.valueOf(parsed.getOrDefault("algo", "RSA-2048")));
                d.setExpireAt(String.valueOf(parsed.getOrDefault("expireAt", LocalDate.now().plusYears(1).toString())));
                d.setDaysLeft(((Number) parsed.getOrDefault("daysLeft", 365)).intValue());
                d.setIssuer(String.valueOf(parsed.getOrDefault("issuer", "自有 CA 证书")));
                d.setCertType("自有 CA 证书 (PEM)");
            } else if (isNew) {
                String exp = body.get("expireAt") != null && !String.valueOf(body.get("expireAt")).isBlank()
                        ? String.valueOf(body.get("expireAt")).trim() : LocalDate.now().plusYears(1).toString();
                d.setAlgo(String.valueOf(body.getOrDefault("algo", "RSA-2048")));
                d.setExpireAt(exp);
                try {
                    d.setDaysLeft((int) ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(exp)));
                } catch (Exception e) { d.setDaysLeft(365); }
                d.setIssuer(String.valueOf(body.getOrDefault("issuer", "自有 CA 证书")));
                d.setCertType("自有 CA 证书 (PEM)");
            }
            if (!privateKeyPem.isBlank()) {
                CryptoService cs = cryptoService != null ? cryptoService : new CryptoService();
                d.setPrivateKeyEnc(cs.encryptSecret(privateKeyPem));
            }
        } else {
            d.setCertType("平台标准泛域名 (*.app.corp.internal)");
            d.setAlgo("RSA-2048");
            d.setExpireAt("2027-08-19");
            d.setDaysLeft((int) ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse("2027-08-19")));
            d.setIssuer("集团统一可信 CA");
        }

        if (domain.isBlank()) throw new IllegalArgumentException("域名不能为空");
        if (ip.isBlank()) throw new IllegalArgumentException("后端服务器地址不能为空");

        d.setDomain(domain);
        d.setAppCode(appCode);
        d.setAppName(appName);
        d.setIp(ip);
        d.setCertMode(certMode);
        d.setUpdatedAt(LocalDateTime.now().format(DT_MIN));

        if (isNew) netDomainMapper.insert(d);
        else netDomainMapper.updateById(d);
        return domainToMap(d);
    }

    public NetDomain findDomain(String id) {
        return netDomainMapper.selectById(id);
    }

    public boolean deleteDomain(String id) {
        return netDomainMapper.deleteById(id) > 0;
    }

    public List<Map<String, Object>> listNetPolicies() {
        return netPolicyMapper.selectList(new LambdaQueryWrapper<NetPolicy>().orderByDesc(NetPolicy::getCreatedAt))
                .stream().map(this::netPolicyToMap).toList();
    }

    public NetPolicy findNetPolicy(String policyNo) {
        return policyNo != null ? netPolicyMapper.selectById(policyNo) : null;
    }

    public Map<String, Object> netPolicyToMap(NetPolicy p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("policyNo", p.getPolicyNo());
        m.put("orgName", p.getOrgName());
        m.put("route", p.getRoute());
        m.put("port", p.getPort());
        m.put("status", p.getStatus());
        m.put("createdAt", p.getCreatedAt());
        m.put("systemName", p.getSystemName() != null ? p.getSystemName() : "");
        m.put("targetPattern", p.getTargetPattern() != null ? p.getTargetPattern() : "");
        m.put("matchType", p.getMatchType() != null ? p.getMatchType() : "CIDR");
        m.put("protocol", p.getProtocol() != null ? p.getProtocol() : "HTTPS_ONLY");
        m.put("allowedPorts", p.getAllowedPorts() != null ? p.getAllowedPorts() : "");
        m.put("plane", p.getPlane() != null ? p.getPlane() : "内网");
        m.put("reason", p.getReason() != null ? p.getReason() : "");
        m.put("orderNo", p.getOrderNo() != null ? p.getOrderNo() : "");
        m.put("egressRuleId", p.getEgressRuleId() != null ? p.getEgressRuleId() : "");
        m.put("applicantName", p.getApplicantName() != null ? p.getApplicantName() : "");
        return m;
    }

    public NetPolicy createNetPolicyEntity(Map<String, Object> body, String applicantName, String orgName) {
        String rawTarget = String.valueOf(body.getOrDefault("targetPattern",
                body.getOrDefault("targetIp", ""))).trim();
        String matchType = String.valueOf(body.getOrDefault("matchType", "")).trim().toUpperCase(Locale.ROOT);
        if (matchType.isBlank()) {
            if (rawTarget.startsWith("*.")) matchType = "WILDCARD_HOST";
            else if (rawTarget.matches("^\\d{1,3}(\\.\\d{1,3}){3}(/\\d{1,2})?$")) {
                matchType = "CIDR";
                if (!rawTarget.contains("/")) rawTarget = rawTarget + "/32";
            } else {
                matchType = "EXACT_HOST";
            }
        } else if ("CIDR".equals(matchType) && rawTarget.matches("^\\d{1,3}(\\.\\d{1,3}){3}$")) {
            rawTarget = rawTarget + "/32";
        }
        String protocol = String.valueOf(body.getOrDefault("protocol", "HTTPS_ONLY")).trim().toUpperCase(Locale.ROOT);
        if (!List.of("HTTPS_ONLY", "HTTP_AND_HTTPS").contains(protocol)) protocol = "HTTPS_ONLY";
        String ports = String.valueOf(body.getOrDefault("allowedPorts", body.getOrDefault("port", "8443"))).trim();
        if (ports.isBlank()) ports = "443";
        String plane = String.valueOf(body.getOrDefault("plane", "内网")).trim();
        String sysName = String.valueOf(body.getOrDefault("systemName", "")).trim();
        if (sysName.isBlank()) sysName = rawTarget;
        String reason = String.valueOf(body.getOrDefault("reason", "")).trim();

        NetPolicy np = new NetPolicy();
        np.setPolicyNo("NET" + System.currentTimeMillis() % 100000000);
        np.setOrgName(orgName != null && !orgName.isBlank() ? orgName : "00601 · 信息技术中心");
        np.setSystemName(sysName);
        np.setTargetPattern(rawTarget);
        np.setMatchType(matchType);
        np.setProtocol(protocol);
        np.setAllowedPorts(ports);
        np.setPlane(plane);
        np.setReason(reason);
        np.setRoute("平台网关 → " + rawTarget + " (" + plane + ")");
        np.setPort(("HTTP_AND_HTTPS".equals(protocol) ? "HTTP/HTTPS" : "HTTPS") + " : " + ports);
        np.setStatus("PENDING");
        np.setApplicantName(applicantName != null ? applicantName : "");
        np.setCreatedAt(LocalDate.now().toString());
        netPolicyMapper.insert(np);
        return np;
    }

    public void updateNetPolicyOrderNo(NetPolicy np, String orderNo) {
        np.setOrderNo(orderNo);
        netPolicyMapper.updateById(np);
    }

    public Map<String, Object> createNetPolicy(Map<String, Object> body) {
        return netPolicyToMap(createNetPolicyEntity(body, "", "00601 · 信息技术中心"));
    }

    // ===================== Skills =====================

    public List<Map<String, Object>> listSkills() {
        Map<String, SkillInstall> installMap = new HashMap<>();
        Map<String, Integer> installCounts = new HashMap<>();
        for (SkillInstall si : skillInstallMapper.selectList(null)) {
            installMap.put(si.getSkillCode(), si);
            installCounts.merge(si.getSkillCode(), 1, Integer::sum);
        }
        Set<String> stars = new HashSet<>();
        Map<String, Integer> starCounts = new HashMap<>();
        for (SkillStar st : skillStarMapper.selectList(null)) {
            stars.add(st.getSkillCode());
            starCounts.merge(st.getSkillCode(), 1, Integer::sum);
        }
        return skillAssetMapper.selectList(null).stream()
                .map(s -> skillToMap(
                        s,
                        installMap.get(s.getSkillCode()),
                        stars.contains(s.getSkillCode()),
                        installCounts.getOrDefault(s.getSkillCode(), 0),
                        starCounts.getOrDefault(s.getSkillCode(), 0)))
                .toList();
    }

    public Map<String, Object> findSkillMap(String code) {
        SkillAsset s = skillAssetMapper.selectById(code);
        if (s == null) return null;
        SkillInstall inst = skillInstallMapper.selectById(code);
        int installCnt = Math.toIntExact(skillInstallMapper.selectCount(
                new LambdaQueryWrapper<SkillInstall>().eq(SkillInstall::getSkillCode, code)));
        int starCnt = Math.toIntExact(skillStarMapper.selectCount(
                new LambdaQueryWrapper<SkillStar>().eq(SkillStar::getSkillCode, code)));
        return skillToMap(s, inst, starCnt > 0, installCnt, starCnt);
    }

    public SkillAsset findSkillEntity(String code) {
        return skillAssetMapper.selectById(code);
    }

    public void updateSkill(SkillAsset s) {
        skillAssetMapper.updateById(s);
    }

    public Map<String, Object> skillToMap(SkillAsset s, SkillInstall inst, boolean starred, int realInstalls, int realStars) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("skillCode", s.getSkillCode());
        m.put("slug", s.getSlug());
        m.put("nameCn", s.getNameCn());
        m.put("orgName", s.getOrgName());
        m.put("author", s.getAuthor());
        m.put("categoryId", s.getCategoryId());
        m.put("categoryName", s.getCategoryName());
        m.put("version", s.getVersion());
        m.put("license", s.getLicense());
        m.put("official", Boolean.TRUE.equals(s.getOfficial()));
        m.put("featured", Boolean.TRUE.equals(s.getFeatured()));
        m.put("status", s.getStatus());
        m.put("marketStatus", s.getMarketStatus());
        m.put("installs", realInstalls);
        m.put("stars", realStars);
        m.put("iconText", s.getIconText());
        m.put("iconBg", s.getIconBg());
        m.put("iconColor", s.getIconColor());
        m.put("summary", s.getSummary());
        m.put("triggerDesc", s.getTriggerDesc());
        m.put("tags", fromJsonStringList(s.getTagsJson()));
        m.put("compatibleAgents", fromJsonStringList(s.getCompatibleAgentsJson()));
        m.put("boundMcps", fromJsonStringList(s.getBoundMcpsJson()));
        m.put("securityScan", fromJsonMap(s.getSecurityScanJson()));
        m.put("versions", fromJsonMapList(s.getVersionsJson()));
        m.put("files", fromJsonMapList(s.getFilesJson()));
        m.put("createdAt", s.getCreatedAt() != null ? s.getCreatedAt() : "");
        m.put("updatedAt", s.getUpdatedAt() != null ? s.getUpdatedAt() : "");
        m.put("createdBy", s.getCreatedBy() != null && !s.getCreatedBy().isBlank() ? s.getCreatedBy() : (s.getAuthor() != null ? s.getAuthor() : ""));
        m.put("updatedBy", s.getUpdatedBy() != null && !s.getUpdatedBy().isBlank() ? s.getUpdatedBy() : (s.getAuthor() != null ? s.getAuthor() : ""));
        m.put("publishedAt", s.getPublishedAt() != null ? s.getPublishedAt() : "");
        m.put("installed", inst != null);
        m.put("installRecord", inst != null ? skillInstallToMap(inst) : null);
        m.put("starred", starred);
        return m;
    }

    public Map<String, Object> createSkill(Map<String, Object> body) {
        int maxNum = 100000;
        for (SkillAsset existing : skillAssetMapper.selectList(null)) {
            if (existing.getSkillCode() != null && existing.getSkillCode().startsWith("SK")) {
                try {
                    maxNum = Math.max(maxNum, Integer.parseInt(existing.getSkillCode().substring(2)));
                } catch (NumberFormatException ignored) {}
            }
        }
        String code = "SK" + (maxNum + 1);
        boolean isDraft = Boolean.TRUE.equals(body.get("saveAsDraft"));
        SkillAsset sk = new SkillAsset();
        sk.setSkillCode(code);
        sk.setSlug(String.valueOf(body.getOrDefault("slug", "@corp/custom-skill-" + (maxNum + 1))));
        sk.setNameCn(String.valueOf(body.getOrDefault("nameCn", "新发布企业 Skill")));
        sk.setOrgName("信息技术中心 · 能力运营");
        String actorName = body.get("_actorName") != null ? String.valueOf(body.get("_actorName")) : String.valueOf(currentUser.get("name"));
        String nowStr = LocalDateTime.now().format(DT_MIN);
        sk.setAuthor(actorName);
        sk.setCreatedBy(actorName);
        sk.setUpdatedBy(actorName);
        sk.setCreatedAt(nowStr);
        sk.setUpdatedAt(nowStr);
        sk.setPublishedAt("");
        String catId = String.valueOf(body.getOrDefault("categoryId", "dev"));
        sk.setCategoryId(catId);
        String catName = skillCategories.stream().filter(c -> catId.equals(c.get("id")))
                .map(c -> String.valueOf(c.get("name"))).findFirst().orElse("研发与编程辅助");
        sk.setCategoryName(catName);
        sk.setVersion(String.valueOf(body.getOrDefault("version", "v1.0.0")));
        sk.setLicense("Enterprise Internal");
        sk.setOfficial(false);
        sk.setFeatured(false);
        sk.setStatus(isDraft ? "DRAFT" : "PUBLISHING");
        sk.setMarketStatus("UNLISTED");
        sk.setInstalls(0);
        sk.setStars(0);
        sk.setIconText("技");
        sk.setIconBg("#EDE9FE");
        sk.setIconColor("#6D28D9");
        sk.setSummary(String.valueOf(body.getOrDefault("summary", "企业标准 SKILL.md 技能包")));
        sk.setTriggerDesc("当用户在智能体中提及相关任务规范时自动触发。");
        sk.setTagsJson("[\"企业规范\",\"SKILL.md\"]");
        sk.setCompatibleAgentsJson("[\"Cursor\",\"Claude Code\",\"Antigravity\",\"Gemini CLI\"]");
        sk.setBoundMcpsJson(toJson(body.getOrDefault("boundMcps", List.of())));
        sk.setSecurityScanJson("{\"status\":\"PASSED\",\"engine\":\"Skill 安全扫描引擎 v3.2\",\"promptInjectionRisk\":\"0 高危\",\"scriptRisk\":\"0 越权命令\",\"sha256\":\"e712a9c4...44f0\"}");
        sk.setVersionsJson(toJson(List.of(Map.of("version", sk.getVersion(), "date", LocalDate.now().toString(), "notes", "首次发布"))));
        sk.setFilesJson(toJson(List.of(Map.of(
                "path", "SKILL.md",
                "type", "markdown",
                "size", "1.1 KB",
                "content", String.valueOf(body.getOrDefault("skillMd", "---\nname: custom-skill\n---\n# 技能说明"))
        ))));
        skillAssetMapper.insert(sk);
        return findSkillMap(code);
    }

    public List<Map<String, Object>> listSkillInstalls() {
        return skillInstallMapper.selectList(null).stream().map(this::skillInstallToMap).toList();
    }

    private Map<String, Object> skillInstallToMap(SkillInstall si) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("skillCode", si.getSkillCode());
        m.put("slug", si.getSlug());
        m.put("nameCn", si.getNameCn());
        m.put("version", si.getVersion());
        m.put("targetAgent", si.getTargetAgent());
        m.put("installMode", si.getInstallMode());
        m.put("installPath", si.getInstallPath());
        m.put("installedAt", si.getInstalledAt());
        return m;
    }

    public Map<String, Object> installSkill(String code, String targetAgent, String installMode) {
        return installSkill(code, targetAgent, installMode, null);
    }

    public Map<String, Object> installSkill(String code, String targetAgent, String installMode, String customInstallPath) {
        SkillAsset s = skillAssetMapper.selectById(code);
        if (s == null) return null;
        SkillInstall rec = new SkillInstall();
        rec.setSkillCode(code);
        rec.setSlug(s.getSlug());
        rec.setNameCn(s.getNameCn());
        rec.setVersion(s.getVersion());
        rec.setTargetAgent(targetAgent);
        rec.setInstallMode(installMode);
        String resolvedPath = (customInstallPath != null && !customInstallPath.isBlank())
                ? customInstallPath.trim()
                : ("PROJECT".equals(installMode) ? ".cursor/skills/" + code : "~/.agents/skills/" + code);
        rec.setInstallPath(resolvedPath);
        rec.setInstalledAt(LocalDateTime.now().format(DT_MIN));
        if (skillInstallMapper.selectById(code) != null) {
            skillInstallMapper.updateById(rec);
        } else {
            skillInstallMapper.insert(rec);
        }
        syncSkillRealCounts(s);
        return skillInstallToMap(rec);
    }

    public void uninstallSkill(String code) {
        skillInstallMapper.deleteById(code);
        SkillAsset s = skillAssetMapper.selectById(code);
        if (s != null) syncSkillRealCounts(s);
    }

    public Map<String, Object> toggleSkillStar(String code) {
        SkillAsset s = skillAssetMapper.selectById(code);
        if (s == null) return null;
        LambdaQueryWrapper<SkillStar> qw = new LambdaQueryWrapper<SkillStar>().eq(SkillStar::getSkillCode, code);
        boolean exists = skillStarMapper.selectCount(qw) > 0;
        boolean starred;
        if (exists) {
            skillStarMapper.delete(qw);
            starred = false;
        } else {
            SkillStar st = new SkillStar();
            st.setSkillCode(code);
            st.setUserId(String.valueOf(currentUser.get("userId")));
            st.setCreatedAt(LocalDateTime.now().format(DT_MIN));
            skillStarMapper.insert(st);
            starred = true;
        }
        syncSkillRealCounts(s);
        return Map.of("starred", starred, "stars", s.getStars(), "message", starred ? "已收藏该 Skill" : "已取消收藏");
    }

    private void syncSkillRealCounts(SkillAsset s) {
        int installCnt = Math.toIntExact(skillInstallMapper.selectCount(
                new LambdaQueryWrapper<SkillInstall>().eq(SkillInstall::getSkillCode, s.getSkillCode())));
        int starCnt = Math.toIntExact(skillStarMapper.selectCount(
                new LambdaQueryWrapper<SkillStar>().eq(SkillStar::getSkillCode, s.getSkillCode())));
        s.setInstalls(installCnt);
        s.setStars(starCnt);
        skillAssetMapper.updateById(s);
    }

    public Map<String, Object> publishSkillVersion(String code, String version, String notes, String skillMd, String actorName) {
        SkillAsset s = skillAssetMapper.selectById(code);
        if (s == null) return null;
        String ver = version.startsWith("v") ? version : ("v" + version);
        List<Map<String, Object>> versions = new ArrayList<>(fromJsonMapList(s.getVersionsJson()));
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("version", ver);
        entry.put("date", LocalDate.now().toString());
        entry.put("notes", notes != null && !notes.isBlank() ? notes.trim() : "版本迭代更新");
        versions.add(0, entry);
        s.setVersion(ver);
        s.setVersionsJson(toJson(versions));
        if (skillMd != null && !skillMd.isBlank()) {
            List<Map<String, Object>> files = new ArrayList<>(fromJsonMapList(s.getFilesJson()));
            boolean updated = false;
            for (Map<String, Object> f : files) {
                if ("SKILL.md".equals(f.get("path"))) {
                    f.put("content", skillMd);
                    f.put("size", String.format("%.1f KB", Math.max(0.1, skillMd.getBytes().length / 1024.0)));
                    updated = true;
                    break;
                }
            }
            if (!updated) {
                files.add(0, Map.of("path", "SKILL.md", "type", "markdown", "size", String.format("%.1f KB", Math.max(0.1, skillMd.getBytes().length / 1024.0)), "content", skillMd));
            }
            s.setFilesJson(toJson(files));
        }
        String nowStr = LocalDateTime.now().format(DT_MIN);
        s.setUpdatedAt(nowStr);
        s.setUpdatedBy(actorName != null && !actorName.isBlank() ? actorName : String.valueOf(currentUser.get("name")));
        if ("PUBLISHED".equals(s.getStatus())) s.setPublishedAt(nowStr);
        skillAssetMapper.updateById(s);
        return findSkillMap(code);
    }
}
