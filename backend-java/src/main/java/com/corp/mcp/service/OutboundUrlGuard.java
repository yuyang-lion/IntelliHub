package com.corp.mcp.service;

import com.corp.mcp.entity.NetEgressRule;
import com.corp.mcp.mapper.NetEgressRuleMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.*;
import java.util.function.Function;

/**
 * Defense-in-depth SSRF & Outbound Egress Guard (v2.1).
 * Supports orthogonal policy scope (Standard vs Strict Allowlist) and enforcement mode (ENFORCE vs OBSERVE / Dry-Run).
 * Hard security floor: L0 cloud metadata/reserved ranges, L1 loopback, bad schemes/ports, and 3xx redirects are ALWAYS
 * strictly blocked even in OBSERVE mode.
 */
@Service
public class OutboundUrlGuard {
    public static final String MODE_STANDARD = "BLOCK_PRIVATE_ALLOW_WHITELIST";
    public static final String MODE_STRICT = "STRICT_WHITELIST_ONLY";
    public static final String ENFORCE = "ENFORCE";
    public static final String OBSERVE = "OBSERVE";
    public static final String ERROR_CODE = "SSRF_EGRESS_BLOCKED";
    public static final String OBSERVED_CODE = "SSRF_EGRESS_OBSERVED";

    public static final int DEFAULT_MAX_PROXY_BYTES = 2 * 1024 * 1024;    // 2 MB
    public static final int DEFAULT_MAX_OPENAPI_BYTES = 5 * 1024 * 1024;  // 5 MB

    private static final Set<Integer> DANGEROUS_PORTS = Set.of(
            22, 23, 25, 110, 143, 445, 1433, 1521, 3306, 5432, 6379, 9200, 9300, 11211, 27017
    );

    private static final Set<String> METADATA_HOSTS = Set.of(
            "metadata.google.internal",
            "metadata.goog",
            "metadata",
            "instance-data",
            "169.254.169.254",
            "100.100.100.200",
            "fd00:ec2::254"
    );

    @FunctionalInterface
    public interface DnsResolver {
        InetAddress[] resolve(String host) throws UnknownHostException;
    }

    public static final class GuardResult {
        private final boolean allowed;
        private final boolean observed;
        private final String errorCode;
        private final String blockCategory;
        private final String targetUrl;
        private final List<String> resolvedIps;
        private final String matchedRuleId;
        private final String matchedRuleName;
        private final String mode;
        private final String enforcement;
        private final String message;
        private final List<String> steps;
        private final boolean canWhitelist;
        private String traceId;

        private GuardResult(boolean allowed, boolean observed, String errorCode, String blockCategory,
                            String targetUrl, List<String> resolvedIps,
                            String matchedRuleId, String matchedRuleName,
                            String mode, String enforcement, String message,
                            List<String> steps, boolean canWhitelist) {
            this.allowed = allowed;
            this.observed = observed;
            this.errorCode = errorCode != null ? errorCode : "";
            this.blockCategory = blockCategory != null ? blockCategory : "";
            this.targetUrl = targetUrl != null ? targetUrl : "";
            this.resolvedIps = resolvedIps != null ? resolvedIps : List.of();
            this.matchedRuleId = matchedRuleId != null ? matchedRuleId : "";
            this.matchedRuleName = matchedRuleName != null ? matchedRuleName : "";
            this.mode = mode;
            this.enforcement = enforcement;
            this.message = message;
            this.steps = steps != null ? steps : List.of();
            this.canWhitelist = canWhitelist;
            this.traceId = "";
        }

        public static GuardResult allow(String code, String targetUrl, List<String> ips,
                                        String ruleId, String ruleName, String mode, String enforcement,
                                        String msg, List<String> steps) {
            return new GuardResult(true, false, code, "", targetUrl, ips, ruleId, ruleName, mode, enforcement, msg, steps, false);
        }

        public static GuardResult observe(String blockCategory, String targetUrl, List<String> ips,
                                          String mode, String msg, List<String> steps) {
            return new GuardResult(true, true, OBSERVED_CODE, blockCategory, targetUrl, ips, "", "", mode, OBSERVE, msg, steps, true);
        }

        public static GuardResult block(String blockCategory, String targetUrl, List<String> ips,
                                        String mode, String enforcement, String msg,
                                        List<String> steps, boolean canWhitelist) {
            return new GuardResult(false, false, ERROR_CODE, blockCategory, targetUrl, ips, "", "", mode, enforcement, msg, steps, canWhitelist);
        }

        public static GuardResult block(String blockCategory, String targetUrl, List<String> ips,
                                        String mode, String msg) {
            return block(blockCategory, targetUrl, ips, mode, ENFORCE, msg, List.of(), false);
        }

        public boolean isAllowed() { return allowed; }
        public boolean isObserved() { return observed; }
        public String getErrorCode() { return errorCode; }
        public String getBlockCategory() { return blockCategory; }
        public String getTargetUrl() { return targetUrl; }
        public List<String> getResolvedIps() { return resolvedIps; }
        public String getMatchedRuleId() { return matchedRuleId; }
        public String getMatchedRuleName() { return matchedRuleName; }
        public String getMode() { return mode; }
        public String getEnforcement() { return enforcement; }
        public String getMessage() { return message; }
        public List<String> getSteps() { return steps; }
        public boolean isCanWhitelist() { return canWhitelist; }
        public String getTraceId() { return traceId; }
        public void setTraceId(String traceId) { this.traceId = traceId != null ? traceId : ""; }

        public Map<String, Object> toCheckResponse() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("allowed", allowed);
            m.put("observed", observed);
            m.put("ok", allowed);
            m.put("status", allowed ? 200 : 403);
            m.put("errorCode", allowed ? (observed ? OBSERVED_CODE : "") : errorCode);
            m.put("code", allowed && !observed ? errorCode : blockCategory);
            m.put("blockCategory", blockCategory);
            m.put("targetUrl", targetUrl);
            m.put("resolvedIps", resolvedIps);
            m.put("matchedRuleId", matchedRuleId);
            m.put("matchedRuleName", matchedRuleName);
            m.put("mode", mode);
            m.put("enforcement", enforcement);
            m.put("message", message);
            m.put("error", allowed ? "" : message);
            m.put("steps", steps);
            m.put("canWhitelist", canWhitelist);
            if (!traceId.isBlank()) m.put("traceId", traceId);
            return m;
        }
    }

    private final NetEgressRuleMapper ruleMapper;
    private final IamMemoryStore iam;
    private final SysAuditLogService auditService;
    private final DnsResolver dnsResolver;
    private final Function<String, String> envProvider;

    @Autowired
    public OutboundUrlGuard(NetEgressRuleMapper ruleMapper,
                            IamMemoryStore iam,
                            SysAuditLogService auditService) {
        this(ruleMapper, iam, auditService, InetAddress::getAllByName, System::getenv);
    }

    public OutboundUrlGuard(NetEgressRuleMapper ruleMapper,
                            IamMemoryStore iam,
                            SysAuditLogService auditService,
                            DnsResolver dnsResolver,
                            Function<String, String> envProvider) {
        this.ruleMapper = ruleMapper;
        this.iam = iam;
        this.auditService = auditService;
        this.dnsResolver = dnsResolver != null ? dnsResolver : InetAddress::getAllByName;
        this.envProvider = envProvider != null ? envProvider : System::getenv;
    }

    public String getEffectiveMode() {
        if (iam != null) {
            try {
                Map<String, Object> cfg = iam.getGatewayAuthConfig();
                Object v = cfg.get("egressMode");
                if (v != null && !String.valueOf(v).isBlank()) {
                    String m = String.valueOf(v).trim().toUpperCase(Locale.ROOT);
                    if (MODE_STRICT.equals(m) || MODE_STANDARD.equals(m)) return m;
                }
            } catch (Exception ignored) {}
        }
        String envMode = env("MCP_EGRESS_MODE");
        if (MODE_STRICT.equalsIgnoreCase(envMode)) return MODE_STRICT;
        return MODE_STANDARD;
    }

    public String getEffectiveEnforcement() {
        if (iam != null) {
            try {
                Map<String, Object> cfg = iam.getGatewayAuthConfig();
                Object v = cfg.get("egressEnforcement");
                if (v != null && !String.valueOf(v).isBlank()) {
                    String e = String.valueOf(v).trim().toUpperCase(Locale.ROOT);
                    if (OBSERVE.equals(e) || ENFORCE.equals(e)) return e;
                }
            } catch (Exception ignored) {}
        }
        String envEnf = env("MCP_EGRESS_ENFORCEMENT");
        if (OBSERVE.equalsIgnoreCase(envEnf)) return OBSERVE;
        return ENFORCE;
    }

    public boolean isLoopbackAllowedByEnv() {
        return "true".equalsIgnoreCase(env("MCP_EGRESS_ALLOW_LOOPBACK"));
    }

    public int maxResponseBytes(boolean openApiImport) {
        String raw = env("MCP_EGRESS_MAX_RESPONSE_BYTES");
        if (!raw.isBlank()) {
            try {
                int parsed = Integer.parseInt(raw);
                if (parsed >= 65536 && parsed <= 50 * 1024 * 1024) {
                    return openApiImport ? Math.max(parsed, DEFAULT_MAX_OPENAPI_BYTES) : parsed;
                }
            } catch (Exception ignored) {}
        }
        return openApiImport ? DEFAULT_MAX_OPENAPI_BYTES : DEFAULT_MAX_PROXY_BYTES;
    }

    public Map<String, Object> getEnvBaselineSummary() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("envMode", env("MCP_EGRESS_MODE").isBlank() ? MODE_STANDARD : env("MCP_EGRESS_MODE"));
        m.put("envEnforcement", env("MCP_EGRESS_ENFORCEMENT").isBlank() ? ENFORCE : env("MCP_EGRESS_ENFORCEMENT"));
        m.put("allowedHosts", splitCsv(env("MCP_EGRESS_ALLOWED_HOSTS")));
        m.put("allowedCidrs", splitCsv(env("MCP_EGRESS_ALLOWED_CIDRS")));
        m.put("allowLoopback", isLoopbackAllowedByEnv());
        m.put("maxProxyBytes", maxResponseBytes(false));
        m.put("maxOpenApiBytes", maxResponseBytes(true));
        m.put("redirectPolicy", "NEVER");
        return m;
    }

    /**
     * Checks whether a whitelist pattern attempts to whitelist an L0 hard-denied target
     * (cloud metadata, link-local, unspecified/multicast, or loopback when disallowed).
     */
    public String validateWhitelistPattern(String matchType, String pattern) {
        if (pattern == null || pattern.isBlank()) return "允许访问的域名或网段不能为空";
        String p = pattern.trim().toLowerCase(Locale.ROOT);
        if (p.contains("://") || (p.contains("/") && !"CIDR".equalsIgnoreCase(matchType))) {
            return "请仅填写域名或泛域名（如 crm.corp.internal 或 *.corp.internal），不要包含协议或路径";
        }
        if (METADATA_HOSTS.contains(p) || p.startsWith("169.254.") || p.equals("0.0.0.0") || p.startsWith("0.")
                || p.contains("169.254.169.254") || p.contains("100.100.100.200") || p.startsWith("fe80:")) {
            return "安全底线限制：云平台元数据地址（169.254.169.254 / 100.100.100.200）及保留地址不可加入允许名单";
        }
        if ("127.0.0.1".equals(p) || p.startsWith("127.") || "localhost".equals(p) || p.endsWith(".localhost") || "::1".equals(p)) {
            if (!isLoopbackAllowedByEnv()) {
                return "安全底线限制：本机回环地址（127.0.0.1 / localhost）不可加入允许名单";
            }
        }
        if ("CIDR".equalsIgnoreCase(matchType)) {
            String[] parts = p.split("/");
            if (parts.length > 2) return "IP 或网段格式不正确，示例：10.248.51.0/24";
            try {
                InetAddress base = InetAddress.getByName(parts[0]);
                int maxBits = base.getAddress().length * 8;
                int prefix = parts.length == 2 ? Integer.parseInt(parts[1]) : maxBits;
                if (prefix < 0 || prefix > maxBits) return "网段掩码位数超出范围（0-" + maxBits + "）";
                if (prefix == 0) return "禁止添加 0.0.0.0/0 放行全部地址";
                if (isHardDeniedAddress(base)) return "安全底线限制：该网段命中云元数据或保留地址，不可加入允许名单";
                if (isLoopbackAddress(base) && !isLoopbackAllowedByEnv()) return "安全底线限制：本机回环网段不可加入允许名单";
            } catch (Exception e) {
                return "IP 或网段格式无效：" + pattern;
            }
        } else if ("WILDCARD_HOST".equalsIgnoreCase(matchType)) {
            if (!p.startsWith("*.") || p.length() < 4 || p.equals("*.*")) {
                return "泛域名格式应为 *.example.com（至少包含二级域名后缀）";
            }
        }
        return null;
    }

    /**
     * Evaluates whether a given rule covers a configured source baseUrl (for dependency/impact & unmanaged source discovery).
     * Works both for literal IP URLs and offline internal hostnames without requiring external DNS.
     */
    public boolean ruleCoversUrl(NetEgressRule rule, String rawUrl) {
        if (rule == null || rawUrl == null || rawUrl.isBlank()) return false;
        try {
            URI uri = URI.create(rawUrl.trim());
            String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
            String host = uri.getHost();
            if (host == null || host.isBlank()) return false;
            String normHost = stripBrackets(host).toLowerCase(Locale.ROOT);
            int port = uri.getPort() > 0 ? uri.getPort() : ("https".equals(scheme) ? 443 : 80);
            if (!protocolAllowed(rule.getProtocol(), scheme)) return false;
            if (!portAllowed(rule.getAllowedPorts(), port)) return false;
            String mt = rule.getMatchType() != null ? rule.getMatchType().toUpperCase(Locale.ROOT) : "EXACT_HOST";
            String pat = rule.getTargetPattern() != null ? rule.getTargetPattern().trim().toLowerCase(Locale.ROOT) : "";
            if ("EXACT_HOST".equals(mt)) return normHost.equals(pat);
            if ("WILDCARD_HOST".equals(mt)) return matchesWildcard(normHost, pat);
            if ("CIDR".equals(mt)) {
                if (normHost.matches("^[0-9.:a-fA-F]+$")) {
                    return ipMatchesCidr(normalizeAddress(InetAddress.getByName(normHost)), pat);
                }
                try {
                    InetAddress[] resolved = dnsResolver.resolve(normHost);
                    if (resolved != null && resolved.length > 0) {
                        for (InetAddress a : resolved) {
                            if (!ipMatchesCidr(normalizeAddress(a), pat)) return false;
                        }
                        return true;
                    }
                } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {}
        return false;
    }

    /**
     * Parses a user-pasted URL into a ready-to-save allowlist rule suggestion (returns null if invalid or hits L0/L1 redline).
     */
    public Map<String, Object> parseUrlToSuggestedRule(String rawUrl, String defaultName) {
        if (rawUrl == null || rawUrl.isBlank()) return null;
        try {
            String trimmed = rawUrl.trim();
            if (!trimmed.contains("://")) trimmed = "https://" + trimmed;
            URI uri = URI.create(trimmed);
            String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "https";
            if (!"http".equals(scheme) && !"https".equals(scheme)) return null;
            String host = uri.getHost();
            if (host == null || host.isBlank()) return null;
            String normHost = stripBrackets(host).toLowerCase(Locale.ROOT);
            int port = uri.getPort() > 0 ? uri.getPort() : ("https".equals(scheme) ? 443 : 80);
            boolean isIp = normHost.matches("^\\d{1,3}(\\.\\d{1,3}){3}$") || normHost.contains(":");
            String matchType = isIp ? "CIDR" : (normHost.startsWith("*.") ? "WILDCARD_HOST" : "EXACT_HOST");
            String pattern = isIp ? (normHost.contains(":") ? normHost + "/128" : normHost + "/32") : normHost;
            if (validateWhitelistPattern(matchType, pattern) != null) return null;

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("ruleName", (defaultName != null && !defaultName.isBlank()) ? defaultName : normHost);
            out.put("matchType", matchType);
            out.put("targetPattern", pattern);
            out.put("protocol", "http".equals(scheme) ? "HTTP_AND_HTTPS" : "HTTPS_ONLY");
            out.put("allowedPorts", String.valueOf(port));
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    public GuardResult check(String rawUrl) {
        return evaluate(rawUrl, false, false, "", "");
    }

    public GuardResult checkAndAudit(String rawUrl, String sourceId, String operation) {
        return evaluate(rawUrl, true, false, sourceId, operation);
    }

    public GuardResult checkForConfigSave(String rawUrl, String sourceId, String operation) {
        return evaluate(rawUrl, true, true, sourceId, operation);
    }

    public GuardResult recordRedirectBlocked(String targetUrl, String location, int httpStatus, String sourceId, String operation) {
        String mode = getEffectiveMode();
        String enforcement = getEffectiveEnforcement();
        String msg = "安全拦截：上游服务返回了 HTTP " + httpStatus + " 自动跳转"
                + (location != null && !location.isBlank() ? "（目标 " + location + "）" : "")
                + "，为防止跳转探测内网及密钥外泄，平台已禁止自动跟随重定向";
        List<String> steps = List.of("❌ 重定向防护：上游返回 HTTP " + httpStatus + " 跳转，系统已拦截且未向外发送任何凭据");
        GuardResult res = GuardResult.block("REDIRECT_BLOCKED", targetUrl, List.of(), mode, enforcement, msg, steps, false);
        return finish(res, true, sourceId, operation);
    }

    private GuardResult evaluate(String rawUrl, boolean recordAudit, boolean allowUnresolvableHost,
                                 String sourceId, String operation) {
        String mode = getEffectiveMode();
        String enforcement = getEffectiveEnforcement();
        List<String> steps = new ArrayList<>();

        if (rawUrl == null || rawUrl.isBlank()) {
            steps.add("❌ 网址校验：目标网址不能为空");
            return finish(GuardResult.block("SCHEME_OR_PORT_DENIED", "", List.of(), mode, enforcement,
                    "目标网址不能为空", steps, false), recordAudit, sourceId, operation);
        }
        String trimmed = rawUrl.trim();
        for (int i = 0; i < trimmed.length(); i++) {
            char ch = trimmed.charAt(i);
            if (ch <= 0x1F || ch == 0x7F) {
                steps.add("❌ 网址校验：包含非法控制字符");
                return finish(GuardResult.block("SCHEME_OR_PORT_DENIED", trimmed, List.of(), mode, enforcement,
                        "网址包含非法字符，已被拦截", steps, false), recordAudit, sourceId, operation);
            }
        }

        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (Exception e) {
            steps.add("❌ 网址校验：格式不合法");
            return finish(GuardResult.block("SCHEME_OR_PORT_DENIED", trimmed, List.of(), mode, enforcement,
                    "网址格式不合法，请检查是否包含 http:// 或 https://", steps, false), recordAudit, sourceId, operation);
        }

        String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
        if (!"http".equals(scheme) && !"https".equals(scheme)) {
            steps.add("❌ 步骤 1 · 协议校验：仅支持 HTTP / HTTPS，已拒绝 " + (scheme.isBlank() ? "未知协议" : scheme));
            return finish(GuardResult.block("SCHEME_OR_PORT_DENIED", trimmed, List.of(), mode, enforcement,
                    "仅允许访问 HTTP 或 HTTPS 协议地址，已拒绝 " + (scheme.isBlank() ? "未知协议" : scheme),
                    steps, false), recordAudit, sourceId, operation);
        }

        if (uri.getRawUserInfo() != null && !uri.getRawUserInfo().isBlank()) {
            steps.add("❌ 步骤 1 · 网址校验：拒绝携带账号密码前缀的网址");
            return finish(GuardResult.block("SCHEME_OR_PORT_DENIED", trimmed, List.of(), mode, enforcement,
                    "禁止在网址中直接写入用户名/密码前缀，请在数据源认证区配置凭据",
                    steps, false), recordAudit, sourceId, operation);
        }

        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            steps.add("❌ 步骤 1 · 网址校验：无法识别有效的域名或 IP");
            return finish(GuardResult.block("SCHEME_OR_PORT_DENIED", trimmed, List.of(), mode, enforcement,
                    "无法识别有效的目标域名或 IP 地址", steps, false), recordAudit, sourceId, operation);
        }
        String normHost = stripBrackets(host).toLowerCase(Locale.ROOT);
        while (normHost.endsWith(".")) normHost = normHost.substring(0, normHost.length() - 1);

        int port = uri.getPort() > 0 ? uri.getPort() : ("https".equals(scheme) ? 443 : 80);
        steps.add("✓ 步骤 1 · 协议与端口：" + scheme.toUpperCase(Locale.ROOT) + " · 端口 " + port);

        // L0 Hostname Hard-Deny (Cloud metadata) - ALWAYS blocked even in OBSERVE mode!
        if (METADATA_HOSTS.contains(normHost) || normHost.endsWith(".metadata.google.internal")) {
            steps.add("❌ 步骤 2 · 安全底线：命中云平台元数据地址（" + normHost + "），任何模式下均强制拦截");
            return finish(GuardResult.block("METADATA_DENIED", trimmed, List.of(normHost), mode, enforcement,
                    "安全底线拦截：禁止访问云平台元数据地址（" + normHost + "），该限制不可豁免",
                    steps, false), recordAudit, sourceId, operation);
        }

        // L1 Hostname Loopback check - ALWAYS blocked even in OBSERVE mode (unless env loopback explicitly enabled)
        if (("localhost".equals(normHost) || normHost.endsWith(".localhost")) && !isLoopbackAllowedByEnv()) {
            steps.add("❌ 步骤 2 · 安全底线：禁止访问本机回环地址（" + normHost + "），任何模式下均强制拦截");
            return finish(GuardResult.block("LOOPBACK_DENIED", trimmed, List.of("127.0.0.1"), mode, enforcement,
                    "安全底线拦截：禁止代理访问本机回环地址（" + normHost + "），防止探测自身管理端口",
                    steps, false), recordAudit, sourceId, operation);
        }

        // Resolve ALL A/AAAA DNS records
        InetAddress[] addresses;
        try {
            addresses = dnsResolver.resolve(normHost);
        } catch (UnknownHostException e) {
            if (allowUnresolvableHost) {
                if (DANGEROUS_PORTS.contains(port)) {
                    steps.add("❌ 端口安全：禁止访问高危基础设施端口 :" + port);
                    return finish(GuardResult.block("SCHEME_OR_PORT_DENIED", trimmed, List.of(), mode, enforcement,
                            "禁止连接数据库/运维高危端口（:" + port + "）", steps, false), recordAudit, sourceId, operation);
                }
                List<NetEgressRule> enabledRules = loadEnabledRules();
                NetEgressRule hostRule = findHostOnlyRule(enabledRules, normHost, scheme, port);
                if (hostRule != null) {
                    steps.add("✓ 已命中允许名单「" + hostRule.getRuleName() + "」（运行时将实时校验地址解析）");
                    return GuardResult.allow("ALLOWED_BY_WHITELIST", trimmed, List.of(),
                            hostRule.getId(), hostRule.getRuleName(), mode, enforcement,
                            "已匹配允许名单「" + hostRule.getRuleName() + "」（实际调用时将实时校验解析结果）", steps);
                }
                if (MODE_STRICT.equals(mode)) {
                    if (OBSERVE.equals(enforcement)) {
                        steps.add("⚠ 灰度试跑：未在允许名单中，当前为「先记录提醒，不阻断业务」，已放行并记录告警");
                        return finish(GuardResult.observe("STRICT_WHITELIST_MISS", trimmed, List.of(), mode,
                                "灰度试跑提醒：目标 " + normHost + ":" + port + " 尚未加入允许名单，已放行并记入安全告警日志", steps),
                                recordAudit, sourceId, operation);
                    }
                    steps.add("❌ 名单校验：当前为「仅限名单内地址」模式，该地址尚未加入允许名单");
                    return finish(GuardResult.block("STRICT_WHITELIST_MISS", trimmed, List.of(), mode, enforcement,
                            "当前处于「仅限名单内地址」高安全模式，" + normHost + ":" + port + " 尚未加入允许名单",
                            steps, true), recordAudit, sourceId, operation);
                }
                steps.add("✓ 预检通过（当前网络暂未解析该内网域名，实际调用时将实时校验）");
                return GuardResult.allow("ALLOWED_PENDING_RUNTIME_DNS", trimmed, List.of(),
                        "", "", mode, enforcement,
                        "配置已保存（实际发起连接时将实时校验域名解析与外联规则）", steps);
            }
            steps.add("❌ 步骤 2 · 地址解析：无法解析域名 " + normHost);
            return finish(GuardResult.block("DNS_UNRESOLVABLE", trimmed, List.of(), mode, enforcement,
                    "无法解析目标域名 " + normHost + "，请检查网址是否拼写正确或网络是否可达",
                    steps, false), recordAudit, sourceId, operation);
        }

        if (addresses == null || addresses.length == 0) {
            steps.add("❌ 步骤 2 · 地址解析：未返回有效 IP 地址");
            return finish(GuardResult.block("DNS_UNRESOLVABLE", trimmed, List.of(), mode, enforcement,
                    "目标域名 " + normHost + " 未解析到有效地址", steps, false), recordAudit, sourceId, operation);
        }

        List<String> resolvedIpStrings = new ArrayList<>(addresses.length);
        boolean anyPrivateOrControlled = false;
        for (InetAddress rawAddr : addresses) {
            InetAddress addr = normalizeAddress(rawAddr);
            String ipStr = addr.getHostAddress();
            resolvedIpStrings.add(ipStr);

            // L0 Hard Deny - ALWAYS blocked even in OBSERVE mode!
            if (isHardDeniedAddress(addr)) {
                steps.add("❌ 步骤 2 · 安全底线：解析到云平台元数据或保留地址（" + ipStr + "），任何模式下均强制拦截");
                return finish(GuardResult.block("METADATA_DENIED", trimmed, resolvedIpStrings, mode, enforcement,
                        "安全底线拦截：目标指向云平台元数据或保留地址（" + ipStr + "），任何模式下均禁止访问",
                        steps, false), recordAudit, sourceId, operation);
            }

            // L1 Loopback Deny - ALWAYS blocked even in OBSERVE mode!
            if (isLoopbackAddress(addr) && !isLoopbackAllowedByEnv()) {
                steps.add("❌ 步骤 2 · 安全底线：解析到本机回环地址（" + ipStr + "），任何模式下均强制拦截");
                return finish(GuardResult.block("LOOPBACK_DENIED", trimmed, resolvedIpStrings, mode, enforcement,
                        "安全底线拦截：禁止访问本机回环地址（" + ipStr + "），任何模式下均禁止访问",
                        steps, false), recordAudit, sourceId, operation);
            }

            if (isPrivateOrCgnatAddress(addr)) {
                anyPrivateOrControlled = true;
            }
        }

        steps.add("✓ 步骤 2 · 地址解析：" + String.join(", ", resolvedIpStrings) + (anyPrivateOrControlled ? "（公司内网地址）" : "（互联网公开地址）"));
        steps.add("✓ 步骤 3 · 安全底线：未命中云元数据与本机回环红线");

        List<NetEgressRule> enabledRules = loadEnabledRules();
        NetEgressRule matchedRule = findMatchingRule(enabledRules, normHost, scheme, port, addresses);
        boolean matchedEnv = matchedRule == null && matchesEnvWhitelist(normHost, addresses);

        if (matchedRule != null) {
            steps.add("✓ 步骤 4 · 名单匹配：已匹配允许名单「" + matchedRule.getRuleName() + "（" + matchedRule.getTargetPattern() + "）」→ 放行");
            return GuardResult.allow("ALLOWED_BY_WHITELIST", trimmed, resolvedIpStrings,
                    matchedRule.getId(), matchedRule.getRuleName(), mode, enforcement,
                    "可以访问：已匹配允许名单「" + matchedRule.getRuleName() + "（" + matchedRule.getTargetPattern() + "）」", steps);
        }

        if (DANGEROUS_PORTS.contains(port)) {
            steps.add("❌ 步骤 4 · 端口检查：禁止连接数据库/运维高危端口（:" + port + "）");
            return finish(GuardResult.block("SCHEME_OR_PORT_DENIED", trimmed, resolvedIpStrings, mode, enforcement,
                    "禁止连接数据库或运维高危端口（:" + port + "），如确需访问请在允许名单中显式指定该端口",
                    steps, false), recordAudit, sourceId, operation);
        }

        if (matchedEnv) {
            steps.add("✓ 步骤 4 · 名单匹配：命中系统环境变量白名单 → 放行");
            return GuardResult.allow("ALLOWED_BY_ENV", trimmed, resolvedIpStrings,
                    "ENV_WHITELIST", "系统环境变量白名单", mode, enforcement,
                    "可以访问：已命中系统预置白名单", steps);
        }

        // Mode B: Strict Allowlist Only
        if (MODE_STRICT.equals(mode)) {
            if (OBSERVE.equals(enforcement)) {
                steps.add("⚠ 步骤 4 · 名单匹配：未在允许名单中 → 当前为「先记录提醒，不阻断业务」，已放行并记入安全告警");
                return finish(GuardResult.observe("STRICT_WHITELIST_MISS", trimmed, resolvedIpStrings, mode,
                        "灰度试跑提醒：当前处于「仅限名单内地址」模式，" + normHost + ":" + port + " 尚未加入允许名单，本次先放行并已记录告警",
                        steps), recordAudit, sourceId, operation);
            }
            steps.add("❌ 步骤 4 · 名单匹配：未在允许名单中 → 强制拦截");
            return finish(GuardResult.block("STRICT_WHITELIST_MISS", trimmed, resolvedIpStrings, mode, enforcement,
                    "当前处于「仅限名单内地址」高安全模式，" + normHost + ":" + port + " 尚未加入允许名单，请先添加放行",
                    steps, true), recordAudit, sourceId, operation);
        }

        // Mode A: Standard (Private networks require allowlist)
        if (anyPrivateOrControlled) {
            if (OBSERVE.equals(enforcement)) {
                steps.add("⚠ 步骤 4 · 名单匹配：属于公司内网且未加入名单 → 当前为「先记录提醒，不阻断业务」，已放行并记入安全告警");
                return finish(GuardResult.observe("PRIVATE_NET_NOT_WHITELISTED", trimmed, resolvedIpStrings, mode,
                        "灰度试跑提醒：该地址属于公司内网（" + String.join(", ", resolvedIpStrings) + "）且尚未加入允许名单，本次先放行并已记录告警",
                        steps), recordAudit, sourceId, operation);
            }
            steps.add("❌ 步骤 4 · 名单匹配：属于公司内网且尚未加入允许名单 → 强制拦截");
            return finish(GuardResult.block("PRIVATE_NET_NOT_WHITELISTED", trimmed, resolvedIpStrings, mode, enforcement,
                    "该地址属于公司内网（" + String.join(", ", resolvedIpStrings) + "），尚未加入「外联允许名单」。为防止敏感凭据外泄，系统已提前拦截",
                    steps, true), recordAudit, sourceId, operation);
        }

        steps.add("✓ 步骤 4 · 策略判定：当前为「默认安全」模式，允许访问正常的互联网公开接口");
        return GuardResult.allow("ALLOWED_PUBLIC", trimmed, resolvedIpStrings,
                "", "", mode, enforcement,
                "可以访问：当前为「默认安全」模式，允许访问正常的互联网公开接口", steps);
    }

    private GuardResult finish(GuardResult res, boolean recordAudit, String sourceId, String operation) {
        if ((!res.isAllowed() || res.isObserved()) && recordAudit && auditService != null) {
            String opTag = (operation != null && !operation.isBlank()) ? operation : "PROXY_EGRESS";
            String action = res.isObserved() ? OBSERVED_CODE : ERROR_CODE;
            String resultTag = res.isObserved() ? "OBSERVED" : "BLOCKED";
            String tid = auditService.recordAndReturnTraceId(
                    "SECURITY",
                    "API_PROXY",
                    action,
                    "EGRESS_URL",
                    sourceId != null && !sourceId.isBlank() ? sourceId : res.getTargetUrl(),
                    res.getTargetUrl(),
                    "[" + opTag + "] " + res.getBlockCategory() + " · " + res.getTargetUrl()
                            + (res.getResolvedIps().isEmpty() ? "" : " -> " + res.getResolvedIps()),
                    null,
                    Map.of(
                            "errorCode", action,
                            "blockCategory", res.getBlockCategory(),
                            "targetUrl", res.getTargetUrl(),
                            "resolvedIps", res.getResolvedIps(),
                            "mode", res.getMode(),
                            "enforcement", res.getEnforcement(),
                            "operation", opTag
                    ),
                    "HIGH",
                    resultTag,
                    res.getMessage()
            );
            res.setTraceId(tid);
        }
        return res;
    }

    private List<NetEgressRule> loadEnabledRules() {
        if (ruleMapper == null) return List.of();
        try {
            List<NetEgressRule> all = ruleMapper.selectList(null);
            if (all == null) return List.of();
            return all.stream()
                    .filter(r -> "ENABLED".equalsIgnoreCase(r.getStatus()))
                    .toList();
        } catch (Exception e) {
            return List.of();
        }
    }

    private NetEgressRule findHostOnlyRule(List<NetEgressRule> rules, String host, String scheme, int port) {
        for (NetEgressRule r : rules) {
            if (!protocolAllowed(r.getProtocol(), scheme)) continue;
            if (!portAllowed(r.getAllowedPorts(), port)) continue;
            String mt = r.getMatchType() != null ? r.getMatchType().toUpperCase(Locale.ROOT) : "EXACT_HOST";
            String pat = r.getTargetPattern() != null ? r.getTargetPattern().trim().toLowerCase(Locale.ROOT) : "";
            if ("EXACT_HOST".equals(mt) && host.equals(pat)) return r;
            if ("WILDCARD_HOST".equals(mt) && matchesWildcard(host, pat)) return r;
        }
        return null;
    }

    private NetEgressRule findMatchingRule(List<NetEgressRule> rules, String host, String scheme, int port, InetAddress[] addrs) {
        for (NetEgressRule r : rules) {
            if (!protocolAllowed(r.getProtocol(), scheme)) continue;
            if (!portAllowed(r.getAllowedPorts(), port)) continue;
            String mt = r.getMatchType() != null ? r.getMatchType().toUpperCase(Locale.ROOT) : "EXACT_HOST";
            String pat = r.getTargetPattern() != null ? r.getTargetPattern().trim().toLowerCase(Locale.ROOT) : "";
            if (pat.isBlank()) continue;

            if ("EXACT_HOST".equals(mt)) {
                if (host.equals(pat)) return r;
            } else if ("WILDCARD_HOST".equals(mt)) {
                if (matchesWildcard(host, pat)) return r;
            } else if ("CIDR".equals(mt)) {
                boolean allMatch = true;
                for (InetAddress a : addrs) {
                    if (!ipMatchesCidr(normalizeAddress(a), pat)) {
                        allMatch = false;
                        break;
                    }
                }
                if (allMatch) return r;
            }
        }
        return null;
    }

    private boolean matchesEnvWhitelist(String host, InetAddress[] addrs) {
        for (String h : splitCsv(env("MCP_EGRESS_ALLOWED_HOSTS"))) {
            String pat = h.toLowerCase(Locale.ROOT);
            if (pat.startsWith("*.")) {
                if (matchesWildcard(host, pat)) return true;
            } else if (host.equals(pat)) {
                return true;
            }
        }
        List<String> cidrs = splitCsv(env("MCP_EGRESS_ALLOWED_CIDRS"));
        if (!cidrs.isEmpty()) {
            boolean allMatch = true;
            for (InetAddress a : addrs) {
                InetAddress norm = normalizeAddress(a);
                boolean matchedAny = false;
                for (String cidr : cidrs) {
                    if (ipMatchesCidr(norm, cidr)) {
                        matchedAny = true;
                        break;
                    }
                }
                if (!matchedAny) {
                    allMatch = false;
                    break;
                }
            }
            if (allMatch) return true;
        }
        return false;
    }

    private boolean protocolAllowed(String ruleProto, String scheme) {
        if ("HTTP_AND_HTTPS".equalsIgnoreCase(ruleProto)) return "http".equals(scheme) || "https".equals(scheme);
        return "https".equals(scheme);
    }

    private boolean portAllowed(String allowedPorts, int port) {
        if (allowedPorts == null || allowedPorts.isBlank()) return port == 443;
        String t = allowedPorts.trim();
        if ("*".equals(t)) return true;
        for (String part : t.split(",")) {
            String p = part.trim();
            if (p.isEmpty()) continue;
            try {
                if (Integer.parseInt(p) == port) return true;
            } catch (NumberFormatException ignored) {}
        }
        return false;
    }

    private boolean matchesWildcard(String host, String pattern) {
        if (!pattern.startsWith("*.")) return false;
        String suffix = pattern.substring(1);
        return host.endsWith(suffix) && host.length() > suffix.length();
    }

    static InetAddress normalizeAddress(InetAddress addr) {
        byte[] bytes = addr.getAddress();
        if (bytes.length == 16) {
            boolean v4Mapped = true;
            for (int i = 0; i < 10; i++) {
                if (bytes[i] != 0) { v4Mapped = false; break; }
            }
            if (v4Mapped && (bytes[10] & 0xFF) == 0xFF && (bytes[11] & 0xFF) == 0xFF) {
                byte[] v4 = new byte[4];
                System.arraycopy(bytes, 12, v4, 0, 4);
                try { return InetAddress.getByAddress(v4); } catch (Exception ignored) {}
            }
        }
        return addr;
    }

    static boolean isLoopbackAddress(InetAddress addr) {
        if (addr.isLoopbackAddress()) return true;
        byte[] b = addr.getAddress();
        return b.length == 4 && (b[0] & 0xFF) == 127;
    }

    static boolean isHardDeniedAddress(InetAddress addr) {
        if (addr.isAnyLocalAddress() || addr.isLinkLocalAddress() || addr.isMulticastAddress()) return true;
        byte[] b = addr.getAddress();
        if (b.length == 4) {
            int b0 = b[0] & 0xFF;
            int b1 = b[1] & 0xFF;
            int b2 = b[2] & 0xFF;
            int b3 = b[3] & 0xFF;
            if (b0 == 0) return true;
            if (b0 == 169 && b1 == 254) return true;
            if (b0 == 100 && b1 == 100 && b2 == 100 && b3 == 200) return true;
            if (b0 >= 224) return true;
        } else if (b.length == 16) {
            int b0 = b[0] & 0xFF;
            int b1 = b[1] & 0xFF;
            if (b0 == 0xFD && b1 == 0x00 && (b[2] & 0xFF) == 0x0E && (b[3] & 0xFF) == 0xC2 && (b[15] & 0xFF) == 0xFE) {
                return true;
            }
            if (b0 == 0xFE && (b1 & 0xC0) == 0x80) return true;
        }
        return false;
    }

    static boolean isPrivateOrCgnatAddress(InetAddress addr) {
        if (addr.isSiteLocalAddress()) return true;
        byte[] b = addr.getAddress();
        if (b.length == 4) {
            int b0 = b[0] & 0xFF;
            int b1 = b[1] & 0xFF;
            if (b0 == 10) return true;
            if (b0 == 172 && b1 >= 16 && b1 <= 31) return true;
            if (b0 == 192 && b1 == 168) return true;
            if (b0 == 100 && b1 >= 64 && b1 <= 127) return true;
        } else if (b.length == 16) {
            int b0 = b[0] & 0xFF;
            if ((b0 & 0xFE) == 0xFC) return true;
        }
        return false;
    }

    static boolean ipMatchesCidr(InetAddress target, String cidr) {
        try {
            String[] parts = cidr.trim().split("/");
            InetAddress net = normalizeAddress(InetAddress.getByName(parts[0]));
            byte[] tBytes = target.getAddress();
            byte[] nBytes = net.getAddress();
            if (tBytes.length != nBytes.length) return false;
            int maxBits = tBytes.length * 8;
            int prefix = parts.length == 2 ? Integer.parseInt(parts[1]) : maxBits;
            if (prefix < 0 || prefix > maxBits) return false;
            int fullBytes = prefix / 8;
            int remBits = prefix % 8;
            for (int i = 0; i < fullBytes; i++) {
                if (tBytes[i] != nBytes[i]) return false;
            }
            if (remBits > 0) {
                int mask = (0xFF << (8 - remBits)) & 0xFF;
                if ((tBytes[fullBytes] & mask) != (nBytes[fullBytes] & mask)) return false;
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private String stripBrackets(String host) {
        if (host.startsWith("[") && host.endsWith("]")) return host.substring(1, host.length() - 1);
        return host;
    }

    private String env(String key) {
        String v = envProvider.apply(key);
        return v != null ? v.trim() : "";
    }

    private List<String> splitCsv(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        List<String> out = new ArrayList<>();
        for (String p : raw.split(",")) {
            String s = p.trim();
            if (!s.isEmpty()) out.add(s);
        }
        return out;
    }
}
