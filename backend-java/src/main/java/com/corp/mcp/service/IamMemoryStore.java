package com.corp.mcp.service;

import org.springframework.stereotype.Component;
import java.util.*;

@Component
public class IamMemoryStore {
    public final Map<String, Object> currentUser = new LinkedHashMap<>(Map.of(
            "userId", "u_zhangwei",
            "name", "张伟",
            "phoneMasked", "138****8001",
            "orgCode", "00601",
            "orgName", "信息技术中心能力运营中心",
            "roles", List.of("PLATFORM_ADMIN", "TECH_REVIEWER", "OPS_VERIFIER", "ORG_ADMIN", "PROVIDER", "KEY_ADMIN")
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
            Map.of("id", "dev", "name", "研发与工程规范"),
            Map.of("id", "ops", "name", "运维与故障排障"),
            Map.of("id", "security", "name", "安全合规与审计"),
            Map.of("id", "data", "name", "数据分析与报表"),
            Map.of("id", "office", "name", "文档与办公协同")
    );

    public final List<Map<String, Object>> skills = new ArrayList<>(List.of(
            new LinkedHashMap<>(Map.ofEntries(
                    Map.entry("skillCode", "SK00601001"),
                    Map.entry("slug", "@corp/java-code-review"),
                    Map.entry("nameCn", "企业级 Java / Spring Boot 安全审计 Skill"),
                    Map.entry("orgName", "信息技术中心 · 研发效能组"),
                    Map.entry("categoryId", "dev"),
                    Map.entry("categoryName", "研发与工程规范"),
                    Map.entry("version", "v2.3.1"),
                    Map.entry("official", true),
                    Map.entry("featured", true),
                    Map.entry("status", "PUBLISHED"),
                    Map.entry("marketStatus", "LISTED"),
                    Map.entry("installs", 1842),
                    Map.entry("stars", 326),
                    Map.entry("iconText", "审"),
                    Map.entry("iconBg", "#EDE9FE"),
                    Map.entry("iconColor", "#6D28D9"),
                    Map.entry("summary", "内置集团安全编码红线与 SQL 注入/越权检测清单，自动审查 Pull Request 并生成可落地修复补丁。"),
                    Map.entry("compatibleAgents", List.of("Cursor", "Claude Code", "Antigravity", "Gemini CLI")),
                    Map.entry("boundMcps", List.of("M0060100021")),
                    Map.entry("securityScan", Map.of("engine", "磐舟 Skill 安全引擎", "promptInjectionRisk", "0 高危 · 通过", "sha256", "a9f2d8c4...77b1")),
                    Map.entry("files", List.of(Map.of("path", "SKILL.md", "content", "---\nname: java-code-review\ndescription: 企业级 Java 与 Spring Boot 安全代码审查专家\n---\n# 审查红线\n1. 严禁字符串拼接 SQL，强制 MyBatis #{} 预编译。\n2. 接口必须校验租户隔离与 SoD 职责分离。"))),
                    Map.entry("updatedAt", "2026-12-02")
            )),
            new LinkedHashMap<>(Map.ofEntries(
                    Map.entry("skillCode", "SK00601002"),
                    Map.entry("slug", "@ops/aiops-incident-triage"),
                    Map.entry("nameCn", "云网告警根因定位与排障 Skill"),
                    Map.entry("orgName", "云网运维中心 · AIOps 团队"),
                    Map.entry("categoryId", "ops"),
                    Map.entry("categoryName", "运维与故障排障"),
                    Map.entry("version", "v1.8.0"),
                    Map.entry("official", true),
                    Map.entry("featured", true),
                    Map.entry("status", "PUBLISHED"),
                    Map.entry("marketStatus", "LISTED"),
                    Map.entry("installs", 1290),
                    Map.entry("stars", 214),
                    Map.entry("iconText", "障"),
                    Map.entry("iconBg", "#E0F2FE"),
                    Map.entry("iconColor", "#0369A1"),
                    Map.entry("summary", "联动「运维告警与排障 MCP」，按标准 SOP 自动拉取核心网/集群日志并输出分钟级根因定位报告。"),
                    Map.entry("compatibleAgents", List.of("Cursor", "Antigravity", "Dify")),
                    Map.entry("boundMcps", List.of("M0060100062")),
                    Map.entry("securityScan", Map.of("engine", "磐舟 Skill 安全引擎", "promptInjectionRisk", "0 高危 · 通过", "sha256", "b81e30c1...42e9")),
                    Map.entry("files", List.of(Map.of("path", "SKILL.md", "content", "---\nname: aiops-incident-triage\n---\n# 告警排障 SOP\n1. 调用 aiops-alarm-mcp 查询近 30 分钟活跃告警。\n2. 关联指标峰值并输出止损建议。"))),
                    Map.entry("updatedAt", "2026-12-01")
            )),
            new LinkedHashMap<>(Map.ofEntries(
                    Map.entry("skillCode", "SK00601003"),
                    Map.entry("slug", "@data/bi-chart-storyteller"),
                    Map.entry("nameCn", "经营分析图表与周报生成 Skill"),
                    Map.entry("orgName", "数据中台 · 可视化团队"),
                    Map.entry("categoryId", "data"),
                    Map.entry("categoryName", "数据分析与报表"),
                    Map.entry("version", "v1.4.2"),
                    Map.entry("official", true),
                    Map.entry("featured", false),
                    Map.entry("status", "PUBLISHED"),
                    Map.entry("marketStatus", "LISTED"),
                    Map.entry("installs", 965),
                    Map.entry("stars", 148),
                    Map.entry("iconText", "报"),
                    Map.entry("iconBg", "#D1FAE5"),
                    Map.entry("iconColor", "#047857"),
                    Map.entry("summary", "自动清洗业务指标表，调用「智能图表处理 MCP」生成高管周报柱状图、折线图与异常归因摘要。"),
                    Map.entry("compatibleAgents", List.of("Claude Code", "Antigravity", "Dify")),
                    Map.entry("boundMcps", List.of("M0060100045")),
                    Map.entry("securityScan", Map.of("engine", "磐舟 Skill 安全引擎", "promptInjectionRisk", "0 高危 · 通过", "sha256", "c449a7f0...11a3")),
                    Map.entry("files", List.of(Map.of("path", "SKILL.md", "content", "---\nname: bi-chart-storyteller\n---\n# 经营周报生成规范\n自动汇总各业务线调用量并生成柱状图。"))),
                    Map.entry("updatedAt", "2026-11-29")
            ))
    ));

    public final List<Map<String, Object>> skillInstalls = new ArrayList<>(List.of(
            new LinkedHashMap<>(Map.of("skillCode", "SK00601001", "slug", "@corp/java-code-review", "nameCn", "企业级 Java / Spring Boot 安全审计 Skill", "version", "v2.3.1", "targetAgent", "Cursor", "installMode", "GLOBAL", "installPath", "~/.agents/skills/java-code-review", "installedAt", "2026-12-03 14:20"))
    ));

    public final List<String> skillStars = new ArrayList<>(List.of("SK00601001"));

    public final List<Map<String, Object>> orgs = new ArrayList<>(List.of(
            new LinkedHashMap<>(Map.of("orgCode", "00601", "orgName", "信息技术中心能力运营中心", "deptCode", "006", "deptName", "集团数智化部", "status", "ACTIVE")),
            new LinkedHashMap<>(Map.of("orgCode", "57101", "orgName", "浙江中台能力运营中心", "deptCode", "571", "deptName", "浙江分公司", "status", "ACTIVE"))
    ));

    public final List<Map<String, Object>> apps = new ArrayList<>(List.of(
            new LinkedHashMap<>(Map.of("appCode", "00601001", "orgCode", "00601", "appName", "能力交付中心", "gateway", "集团AMG · 呼池/哈池双活", "maxQps", 500, "timeoutMs", 15000, "keyAdmin", "张伟 (138****8001)", "status", "CREATED")),
            new LinkedHashMap<>(Map.of("appCode", "00601002", "orgCode", "00601", "appName", "法务合规智能体应用", "gateway", "集团AMG · 郑州节点", "maxQps", 200, "timeoutMs", 10000, "keyAdmin", "李娜 (139****2014)", "status", "CREATED")),
            new LinkedHashMap<>(Map.of("appCode", "00601003", "orgCode", "00601", "appName", "全渠道营销助手", "gateway", "集团AMG · 宁波节点", "maxQps", 800, "timeoutMs", 15000, "keyAdmin", "王强 (137****9920)", "status", "PENDING")),
            new LinkedHashMap<>(Map.of("appCode", "57101004", "orgCode", "57101", "appName", "数字化内容运营平台", "gateway", "省分AMG · 杭州节点", "maxQps", 300, "timeoutMs", 12000, "keyAdmin", "陈工 (135****6102)", "status", "CREATED"))
    ));

    public final List<Map<String, Object>> legacyApis = List.of(
            Map.of("apiCode", "S10060105227", "version", "V1", "method", "POST", "path", "/api/crm/order/query", "cnName", "客户订单查询接口", "desc", "根据客户编号查询近半年订单明细", "defaultTool", "query_customer_orders", "risk", "READ_ONLY"),
            Map.of("apiCode", "S10060105277", "version", "V1", "method", "GET", "path", "/api/crm/profile/basic", "cnName", "客户基础画像查询", "desc", "获取脱敏后的客户星级、在网时长与标签", "defaultTool", "get_customer_profile", "risk", "READ_ONLY"),
            Map.of("apiCode", "S10060105279", "version", "V2", "method", "POST", "path", "/api/crm/ticket/create", "cnName", "客服工单创建接口", "desc", "自动创建并派发标准化客户服务工单", "defaultTool", "create_service_ticket", "risk", "WRITE"),
            Map.of("apiCode", "S10060105301", "version", "V1", "method", "POST", "path", "/api/oa/meeting/book", "cnName", "智慧会议室预定接口", "desc", "按时间与参会人数自动检索并预定空闲会议室", "defaultTool", "book_meeting_room", "risk", "WRITE")
    );

    public final List<Map<String, Object>> domains = new ArrayList<>(List.of(
            new LinkedHashMap<>(Map.of("id", "DOM1", "domain", "order-00601001.app.corp.internal", "appCode", "00601001", "appName", "能力交付中心", "ip", "10.248.51.129:8443", "certType", "平台标准泛域名 (*.app.corp.internal)", "algo", "RSA-2048", "daysLeft", 258, "expireAt", "2027-08-19")),
            new LinkedHashMap<>(Map.of("id", "DOM2", "domain", "zj-seal.internal.cmcc.cn", "appCode", "57101004", "appName", "数字化内容运营平台", "ip", "10.212.18.44:443", "certType", "自有 CA 证书 (PEM)", "algo", "RSA-2048", "daysLeft", 21, "expireAt", "2026-12-25"))
    ));

    public final List<Map<String, Object>> netPolicies = new ArrayList<>(List.of(
            new LinkedHashMap<>(Map.of("policyNo", "NET20261204001", "orgName", "57101 · 浙江中台", "route", "集团MCP网关 → 10.212.18.44 (承载网)", "port", "HTTPS : 443", "status", "APPROVED", "createdAt", "2026-12-01")),
            new LinkedHashMap<>(Map.of("policyNo", "NET20261204005", "orgName", "00601 · 信息技术中心", "route", "集团MCP网关 → 10.248.52.88 (内网)", "port", "HTTPS : 8443", "status", "PENDING", "createdAt", "2026-12-04"))
    ));

    public final List<Map<String, Object>> orgUnits = new ArrayList<>(List.of(
            new LinkedHashMap<>(Map.ofEntries(Map.entry("orgId", "000"), Map.entry("parentId", ""), Map.entry("orgCode", "000"), Map.entry("orgName", "集团总部"), Map.entry("orgPath", "/000/"), Map.entry("type", "GROUP"), Map.entry("leader", "集团CTO"), Map.entry("memberCount", 1420), Map.entry("source", "OA主数据"), Map.entry("lastSync", "2026-12-04 02:00"), Map.entry("linkedServiceOrgs", new ArrayList<>()))),
            new LinkedHashMap<>(Map.ofEntries(Map.entry("orgId", "006"), Map.entry("parentId", "000"), Map.entry("orgCode", "006"), Map.entry("orgName", "集团数智化部"), Map.entry("orgPath", "/000/006/"), Map.entry("type", "DEPT"), Map.entry("leader", "周主任"), Map.entry("memberCount", 286), Map.entry("source", "OA主数据"), Map.entry("lastSync", "2026-12-04 02:00"), Map.entry("linkedServiceOrgs", new ArrayList<>(List.of("00601"))))),
            new LinkedHashMap<>(Map.ofEntries(Map.entry("orgId", "00601"), Map.entry("parentId", "006"), Map.entry("orgCode", "00601"), Map.entry("orgName", "信息技术中心"), Map.entry("orgPath", "/000/006/00601/"), Map.entry("type", "TEAM"), Map.entry("leader", "张伟"), Map.entry("memberCount", 142), Map.entry("source", "OA主数据"), Map.entry("lastSync", "2026-12-04 02:00"), Map.entry("linkedServiceOrgs", new ArrayList<>(List.of("00601"))))),
            new LinkedHashMap<>(Map.ofEntries(Map.entry("orgId", "00602"), Map.entry("parentId", "006"), Map.entry("orgCode", "00602"), Map.entry("orgName", "数据中台研发部"), Map.entry("orgPath", "/000/006/00602/"), Map.entry("type", "TEAM"), Map.entry("leader", "李明"), Map.entry("memberCount", 88), Map.entry("source", "OA主数据"), Map.entry("lastSync", "2026-12-04 02:00"), Map.entry("linkedServiceOrgs", new ArrayList<>(List.of("00601"))))),
            new LinkedHashMap<>(Map.ofEntries(Map.entry("orgId", "571"), Map.entry("parentId", "000"), Map.entry("orgCode", "571"), Map.entry("orgName", "浙江分公司"), Map.entry("orgPath", "/000/571/"), Map.entry("type", "PROVINCE"), Map.entry("leader", "陈总"), Map.entry("memberCount", 410), Map.entry("source", "OA主数据"), Map.entry("lastSync", "2026-12-04 02:00"), Map.entry("linkedServiceOrgs", new ArrayList<>(List.of("57101")))))
    ));

    public final List<Map<String, Object>> users = new ArrayList<>(List.of(
            new LinkedHashMap<>(Map.ofEntries(Map.entry("userId", "u_zhangwei"), Map.entry("empNo", "E0013001"), Map.entry("name", "张伟"), Map.entry("phoneMasked", "138****8001"), Map.entry("email", "zhangwei@corp.internal"), Map.entry("orgId", "00601"), Map.entry("orgName", "00601 · 信息技术中心"), Map.entry("master4aId", "zhangwei"), Map.entry("subAccount", "zhangwei_01"), Map.entry("roles", new ArrayList<>(List.of("PLATFORM_ADMIN", "ORG_ADMIN", "KEY_ADMIN"))), Map.entry("expireAt", "2027-10-01"), Map.entry("daysLeft", 301), Map.entry("status", "ACTIVE"))),
            new LinkedHashMap<>(Map.ofEntries(Map.entry("userId", "u_lina"), Map.entry("empNo", "E0013042"), Map.entry("name", "李娜"), Map.entry("phoneMasked", "139****2014"), Map.entry("email", "lina@corp.internal"), Map.entry("orgId", "00601"), Map.entry("orgName", "00601 · 法务合规组"), Map.entry("master4aId", "lina"), Map.entry("subAccount", "lina_02"), Map.entry("roles", new ArrayList<>(List.of("PROVIDER"))), Map.entry("expireAt", "2026-12-18"), Map.entry("daysLeft", 14), Map.entry("status", "EXPIRING"))),
            new LinkedHashMap<>(Map.ofEntries(Map.entry("userId", "u_chengong"), Map.entry("empNo", "E5710088"), Map.entry("name", "陈工"), Map.entry("phoneMasked", "135****6102"), Map.entry("email", "chengong@corp.internal"), Map.entry("orgId", "571"), Map.entry("orgName", "57101 · 浙江中台"), Map.entry("master4aId", "chengong"), Map.entry("subAccount", "chengong_01"), Map.entry("roles", new ArrayList<>(List.of("TECH_REVIEWER", "OPS_VERIFIER"))), Map.entry("expireAt", "2027-08-15"), Map.entry("daysLeft", 254), Map.entry("status", "ACTIVE"))),
            new LinkedHashMap<>(Map.ofEntries(Map.entry("userId", "u_wangqiang"), Map.entry("empNo", "E0013099"), Map.entry("name", "王强"), Map.entry("phoneMasked", "137****9920"), Map.entry("email", "wangqiang@corp.internal"), Map.entry("orgId", "00602"), Map.entry("orgName", "00602 · 营销支撑"), Map.entry("master4aId", "wangqiang"), Map.entry("subAccount", "wangqiang_03"), Map.entry("roles", new ArrayList<>(List.of("CONSUMER"))), Map.entry("expireAt", "2027-06-01"), Map.entry("daysLeft", 179), Map.entry("status", "LOCKED"))),
            new LinkedHashMap<>(Map.ofEntries(Map.entry("userId", "u_auditor"), Map.entry("empNo", "E0010009"), Map.entry("name", "林审计"), Map.entry("phoneMasked", "136****0009"), Map.entry("email", "audit@corp.internal"), Map.entry("orgId", "000"), Map.entry("orgName", "000 · 集团安全审计部"), Map.entry("master4aId", "linaudit"), Map.entry("subAccount", "audit_01"), Map.entry("roles", new ArrayList<>(List.of("SECURITY_AUDITOR"))), Map.entry("expireAt", "2027-11-30"), Map.entry("daysLeft", 361), Map.entry("status", "ACTIVE")))
    ));

    public final List<Map<String, Object>> roles = new ArrayList<>(List.of(
            new LinkedHashMap<>(Map.of("roleCode", "PLATFORM_ADMIN", "roleName", "平台超级管理员", "dataScope", "ALL", "builtin", true, "desc", "全局配置、组织/账户/IdP 管理与角色授权", "permissions", new ArrayList<>(List.of("P01", "P02", "P03", "P04", "P05", "C01", "C02", "C03", "C04", "C05", "C06", "C07", "I01", "I02", "I03", "I04")))),
            new LinkedHashMap<>(Map.of("roleCode", "TECH_REVIEWER", "roleName", "技术/安全审核员", "dataScope", "ALL", "builtin", true, "desc", "审核 MCP 发布/变更/上下架与精选标记", "permissions", new ArrayList<>(List.of("P01", "P02", "P03", "P04", "C02", "C04", "C06", "C07")))),
            new LinkedHashMap<>(Map.of("roleCode", "ORG_ADMIN", "roleName", "双平面机构管理员 (244)", "dataScope", "SERVICE_ORG", "builtin", true, "desc", "审批本机构应用申请、管理本机构成员与审批流", "permissions", new ArrayList<>(List.of("P01", "P02", "P03", "P04", "P05", "C01", "C04", "C06", "C07", "I02")))),
            new LinkedHashMap<>(Map.of("roleCode", "PROVIDER", "roleName", "双平面服务提供者 (219)", "dataScope", "SERVICE_ORG", "builtin", true, "desc", "注册/封装/变更本机构 MCP 服务与个人审批流", "permissions", new ArrayList<>(List.of("P01", "P02", "P03", "P04", "P05", "C01", "C02", "C03", "C05", "C07")))),
            new LinkedHashMap<>(Map.of("roleCode", "OPS_VERIFIER", "roleName", "平台运维/验证人员", "dataScope", "ALL", "builtin", true, "desc", "网关连通性验证、域名证书与网络策略审批", "permissions", new ArrayList<>(List.of("C04", "C05", "C06")))),
            new LinkedHashMap<>(Map.of("roleCode", "SECURITY_AUDITOR", "roleName", "独立安全审计员 (只读)", "dataScope", "ALL", "builtin", true, "desc", "独立只读查阅与导出全链路审计日志，与业务角色互斥", "permissions", new ArrayList<>(List.of("C06"))))
    ));

    public final List<Map<String, Object>> sodRules = new ArrayList<>(List.of(
            new LinkedHashMap<>(Map.of("id", "SOD-001", "name", "申请与审批强分离", "desc", "同一账号不可同时提交并审批同一工单（应用/MCP发布/正式授权）", "action", "BLOCK", "enabled", true)),
            new LinkedHashMap<>(Map.of("id", "SOD-002", "name", "密钥管理员与研发提供者分离", "desc", "生产高敏机构分配冲突角色时触发安全告警并记录审计", "action", "WARN", "enabled", true)),
            new LinkedHashMap<>(Map.of("id", "SOD-003", "name", "安全审计员独立只读互斥", "desc", "安全审计员严禁兼任服务提供者或平台管理员，保障审计独立性", "action", "BLOCK", "enabled", true))
    ));

    public final List<Map<String, Object>> authProviders = new ArrayList<>(List.of(
            new LinkedHashMap<>(Map.of("id", "idp_4a", "name", "集团 4A 统一账号平台", "protocol", "4A SSO + 主从同步", "issuerUrl", "https://4a.corp.internal/oauth", "clientId", "mcp-platform-prod", "enabled", true, "isPrimary", true, "lastTest", "2026-12-04 09:00 · 正常 (22ms)")),
            new LinkedHashMap<>(Map.of("id", "idp_oidc", "name", "企业 OIDC (Keycloak)", "protocol", "OAuth 2.1 / OIDC", "issuerUrl", "https://sso.corp.internal/realms/mcp", "clientId", "mcp-gateway-as", "enabled", true, "isPrimary", false, "lastTest", "2026-12-04 09:00 · 正常 (15ms)")),
            new LinkedHashMap<>(Map.of("id", "idp_ldap", "name", "企业 LDAP / AD 目录", "protocol", "LDAPS 组织同步", "issuerUrl", "ldaps://ad.corp.internal:636", "clientId", "cn=mcp-sync,dc=corp", "enabled", true, "isPrimary", false, "lastTest", "今日 02:00 同步成功"))
    ));

    public final Map<String, Object> gatewayAuthConfig = new LinkedHashMap<>(Map.of(
            "rfc9728Endpoint", "https://mcp.corp.internal/.well-known/oauth-protected-resource",
            "enforcePkce", true,
            "defaultObo", true,
            "jwtTtlMin", 15,
            "maxFailedAttempts", 5,
            "lockMinutes", 15,
            "maxAccountDays", 365,
            "requireMfaHighRisk", true
    ));

    public final List<Map<String, Object>> sessions = new ArrayList<>(List.of(
            new LinkedHashMap<>(Map.of("sessionId", "SES-9001", "userId", "u_zhangwei", "userName", "张伟 (E0013001)", "loginType", "4A SSO 单点登录", "ip", "10.248.12.88", "device", "Chrome 131 · macOS", "lastActiveAt", "刚刚活跃", "revoked", false)),
            new LinkedHashMap<>(Map.of("sessionId", "SES-9002", "userId", "u_lina", "userName", "李娜 (E0013042)", "loginType", "短信验证码登录", "ip", "10.248.18.41", "device", "Edge 131 · Windows", "lastActiveAt", "3 分钟前", "revoked", false)),
            new LinkedHashMap<>(Map.of("sessionId", "SES-9003", "userId", "u_chengong", "userName", "Cursor-Client (00601001)", "loginType", "OAuth 2.1 PKCE", "ip", "10.248.33.19", "device", "Cursor MCP Client", "lastActiveAt", "1 分钟前", "revoked", false))
    ));
}
