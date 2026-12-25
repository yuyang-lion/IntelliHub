package com.corp.mcp.service;

import com.corp.mcp.entity.NetEgressRule;
import com.corp.mcp.mapper.NetEgressRuleMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.*;
import java.util.function.Function;

/**
 * Defense-in-depth SSRF & Outbound Egress Guard for C03 API Proxy and OpenAPI URL fetching.
 * Enforces scheme/port validation, DNS resolution of all A/AAAA records, L0 hard-denied metadata/reserved ranges,
 * L1 loopback blocking, L2 private-network protection with C05 whitelist & env overrides, and C06 security auditing.
 */
@Service
public class OutboundUrlGuard {
    public static final String MODE_STANDARD = "BLOCK_PRIVATE_ALLOW_WHITELIST";
    public static final String MODE_STRICT = "STRICT_WHITELIST_ONLY";
    public static final String ERROR_CODE = "SSRF_EGRESS_BLOCKED";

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
        private final String errorCode;
        private final String blockCategory;
        private final String targetUrl;
        private final List<String> resolvedIps;
        private final String matchedRuleId;
        private final String matchedRuleName;
        private final String mode;
        private final String message;
        private String traceId;

        private GuardResult(boolean allowed, String errorCode, String blockCategory,
                            String targetUrl, List<String> resolvedIps,
                            String matchedRuleId, String matchedRuleName,
                            String mode, String message) {
            this.allowed = allowed;
            this.errorCode = errorCode;
            this.blockCategory = blockCategory;
            this.targetUrl = targetUrl;
            this.resolvedIps = resolvedIps != null ? resolvedIps : List.of();
            this.matchedRuleId = matchedRuleId != null ? matchedRuleId : "";
            this.matchedRuleName = matchedRuleName != null ? matchedRuleName : "";
            this.mode = mode;
            this.message = message;
            this.traceId = "";
        }

        public static GuardResult allow(String code, String targetUrl, List<String> ips,
                                        String ruleId, String ruleName, String mode, String msg) {
            return new GuardResult(true, code, "", targetUrl, ips, ruleId, ruleName, mode, msg);
        }

        public static GuardResult block(String blockCategory, String targetUrl, List<String> ips,
                                        String mode, String msg) {
            return new GuardResult(false, ERROR_CODE, blockCategory, targetUrl, ips, "", "", mode, msg);
        }

        public boolean isAllowed() { return allowed; }
        public String getErrorCode() { return errorCode; }
        public String getBlockCategory() { return blockCategory; }
        public String getTargetUrl() { return targetUrl; }
        public List<String> getResolvedIps() { return resolvedIps; }
        public String getMatchedRuleId() { return matchedRuleId; }
        public String getMatchedRuleName() { return matchedRuleName; }
        public String getMode() { return mode; }
        public String getMessage() { return message; }
        public String getTraceId() { return traceId; }
        public void setTraceId(String traceId) { this.traceId = traceId != null ? traceId : ""; }

        public Map<String, Object> toCheckResponse() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("allowed", allowed);
            m.put("ok", allowed);
            m.put("status", allowed ? 200 : 403);
            m.put("errorCode", allowed ? "" : errorCode);
            m.put("code", allowed ? errorCode : blockCategory);
            m.put("blockCategory", blockCategory);
            m.put("targetUrl", targetUrl);
            m.put("resolvedIps", resolvedIps);
            m.put("matchedRuleId", matchedRuleId);
            m.put("matchedRuleName", matchedRuleName);
            m.put("mode", mode);
            m.put("message", message);
            m.put("error", allowed ? "" : message);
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
        m.put("allowedHosts", splitCsv(env("MCP_EGRESS_ALLOWED_HOSTS")));
        m.put("allowedCidrs", splitCsv(env("MCP_EGRESS_ALLOWED_CIDRS")));
        m.put("allowLoopback", isLoopbackAllowedByEnv());
        m.put("maxProxyBytes", maxResponseBytes(false));
        m.put("maxOpenApiBytes", maxResponseBytes(true));
        m.put("redirectPolicy", "NEVER");
        return m;
    }

    /**
     * Checks whether a C05 whitelist pattern attempts to whitelist an L0 hard-denied target
     * (cloud metadata, link-local, unspecified/multicast, or loopback when disallowed).
     */
    public String validateWhitelistPattern(String matchType, String pattern) {
        if (pattern == null || pattern.isBlank()) return "目标域名或 CIDR 不能为空";
        String p = pattern.trim().toLowerCase(Locale.ROOT);
        if (p.contains("://") || p.contains("/") && !"CIDR".equalsIgnoreCase(matchType)) {
            return "域名规则请仅填写主机名或泛域名（如 crm.corp.internal 或 *.corp.internal），不要包含协议或路径";
        }
        if (METADATA_HOSTS.contains(p) || p.startsWith("169.254.") || p.equals("0.0.0.0") || p.startsWith("0.")
                || p.contains("169.254.169.254") || p.contains("100.100.100.200") || p.startsWith("fe80:")) {
            return "安全红线拦截：禁止将云厂商元数据（169.254.169.254 / 100.100.100.200 / metadata.google.internal）、链路本地或 0.0.0.0 加入出网白名单";
        }
        if ("127.0.0.1".equals(p) || p.startsWith("127.") || "localhost".equals(p) || p.endsWith(".localhost") || "::1".equals(p)) {
            if (!isLoopbackAllowedByEnv()) {
                return "安全红线拦截：禁止将本机回环地址（127.0.0.0/8 / localhost / ::1）加入出网白名单";
            }
        }
        if ("CIDR".equalsIgnoreCase(matchType)) {
            String[] parts = p.split("/");
            if (parts.length > 2) return "CIDR 格式非法，示例：10.248.51.0/24";
            try {
                InetAddress base = InetAddress.getByName(parts[0]);
                int maxBits = base.getAddress().length * 8;
                int prefix = parts.length == 2 ? Integer.parseInt(parts[1]) : maxBits;
                if (prefix < 0 || prefix > maxBits) return "CIDR 掩码位数超出范围（0-" + maxBits + "）";
                if (prefix == 0) return "禁止配置 0.0.0.0/0 或 ::/0 放行全网地址";
                if (isHardDeniedAddress(base)) return "安全红线拦截：该网段命中云元数据或保留地址，禁止加白";
                if (isLoopbackAddress(base) && !isLoopbackAllowedByEnv()) return "安全红线拦截：禁止将回环网段加入白名单";
            } catch (Exception e) {
                return "CIDR 或 IP 地址格式无效：" + pattern;
            }
        } else if ("WILDCARD_HOST".equalsIgnoreCase(matchType)) {
            if (!p.startsWith("*.") || p.length() < 4 || p.equals("*.*")) {
                return "泛域名格式必须为 *.example.com（至少包含二级后缀）";
            }
        }
        return null;
    }

    /**
     * Evaluate URL without writing audit log (suitable for pure pre-check).
     */
    public GuardResult check(String rawUrl) {
        return evaluate(rawUrl, false, false, "", "");
    }

    /**
     * Evaluate URL and record a HIGH-risk C06 security audit entry whenever blocked.
     */
    public GuardResult checkAndAudit(String rawUrl, String sourceId, String operation) {
        return evaluate(rawUrl, true, false, sourceId, operation);
    }

    /**
     * Config-save pre-check: strictly blocks all L0/L1/bad-scheme/userInfo/private-IP targets and audits them,
     * while allowing unresolvable internal hostnames that match an enabled host whitelist rule (or non-strict mode)
     * so offline config save isn't blocked when corporate DNS is unavailable; runtime egress still enforces full DNS.
     */
    public GuardResult checkForConfigSave(String rawUrl, String sourceId, String operation) {
        return evaluate(rawUrl, true, true, sourceId, operation);
    }

    /**
     * Record a redirect-based SSRF block event in C06 audit log and return structured GuardResult.
     */
    public GuardResult recordRedirectBlocked(String targetUrl, String location, int httpStatus, String sourceId, String operation) {
        String mode = getEffectiveMode();
        String msg = "安全拦截（SSRF_EGRESS_BLOCKED）：上游返回 HTTP " + httpStatus + " 重定向"
                + (location != null && !location.isBlank() ? "（Location: " + location + "）" : "")
                + "，网关已禁用自动跳转以防 SSRF 绕过与凭据泄露";
        GuardResult res = GuardResult.block("REDIRECT_BLOCKED", targetUrl, List.of(), mode, msg);
        return finish(res, true, sourceId, operation);
    }

    private GuardResult evaluate(String rawUrl, boolean recordAuditOnBlock, boolean allowUnresolvableHost,
                                 String sourceId, String operation) {
        String mode = getEffectiveMode();
        if (rawUrl == null || rawUrl.isBlank()) {
            return finish(GuardResult.block("SCHEME_OR_PORT_DENIED", "", List.of(), mode,
                    "安全拦截（SSRF_EGRESS_BLOCKED）：目标 URL 不能为空"), recordAuditOnBlock, sourceId, operation);
        }
        String trimmed = rawUrl.trim();
        for (int i = 0; i < trimmed.length(); i++) {
            char ch = trimmed.charAt(i);
            if (ch <= 0x1F || ch == 0x7F) {
                return finish(GuardResult.block("SCHEME_OR_PORT_DENIED", trimmed, List.of(), mode,
                        "安全拦截（SSRF_EGRESS_BLOCKED）：URL 包含非法控制字符"), recordAuditOnBlock, sourceId, operation);
            }
        }

        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (Exception e) {
            return finish(GuardResult.block("SCHEME_OR_PORT_DENIED", trimmed, List.of(), mode,
                    "安全拦截（SSRF_EGRESS_BLOCKED）：URL 语法非法"), recordAuditOnBlock, sourceId, operation);
        }

        String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
        if (!"http".equals(scheme) && !"https".equals(scheme)) {
            return finish(GuardResult.block("SCHEME_OR_PORT_DENIED", trimmed, List.of(), mode,
                    "安全拦截（SSRF_EGRESS_BLOCKED）：仅允许 http/https 协议，已拒绝 " + (scheme.isBlank() ? "未知协议" : scheme)),
                    recordAuditOnBlock, sourceId, operation);
        }

        if (uri.getRawUserInfo() != null && !uri.getRawUserInfo().isBlank()) {
            return finish(GuardResult.block("SCHEME_OR_PORT_DENIED", trimmed, List.of(), mode,
                    "安全拦截（SSRF_EGRESS_BLOCKED）：禁止在代理 URL 中携带 userInfo（防认证与主机解析混淆）"),
                    recordAuditOnBlock, sourceId, operation);
        }

        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            return finish(GuardResult.block("SCHEME_OR_PORT_DENIED", trimmed, List.of(), mode,
                    "安全拦截（SSRF_EGRESS_BLOCKED）：无法解析合法目标主机名"),
                    recordAuditOnBlock, sourceId, operation);
        }
        String normHost = stripBrackets(host).toLowerCase(Locale.ROOT);
        while (normHost.endsWith(".")) normHost = normHost.substring(0, normHost.length() - 1);

        int port = uri.getPort() > 0 ? uri.getPort() : ("https".equals(scheme) ? 443 : 80);

        // L0 Hostname Hard-Deny (Cloud metadata)
        if (METADATA_HOSTS.contains(normHost) || normHost.endsWith(".metadata.google.internal")) {
            return finish(GuardResult.block("METADATA_DENIED", trimmed, List.of(normHost), mode,
                    "安全拦截（SSRF_EGRESS_BLOCKED）：L0 绝对红线禁止访问云厂商元数据地址 " + normHost + "（白名单亦不可豁免）"),
                    recordAuditOnBlock, sourceId, operation);
        }

        // L1 Hostname Loopback check
        if (("localhost".equals(normHost) || normHost.endsWith(".localhost")) && !isLoopbackAllowedByEnv()) {
            return finish(GuardResult.block("LOOPBACK_DENIED", trimmed, List.of("127.0.0.1"), mode,
                    "安全拦截（SSRF_EGRESS_BLOCKED）：L1 禁止代理访问本机回环地址 " + normHost + "（防探测自身服务）"),
                    recordAuditOnBlock, sourceId, operation);
        }

        // Resolve ALL A/AAAA DNS records
        InetAddress[] addresses;
        try {
            addresses = dnsResolver.resolve(normHost);
        } catch (UnknownHostException e) {
            if (allowUnresolvableHost) {
                if (DANGEROUS_PORTS.contains(port)) {
                    return finish(GuardResult.block("SCHEME_OR_PORT_DENIED", trimmed, List.of(), mode,
                            "安全拦截（SSRF_EGRESS_BLOCKED）：禁止代理访问高危基础设施端口 :" + port),
                            recordAuditOnBlock, sourceId, operation);
                }
                List<NetEgressRule> enabledRules = loadEnabledRules();
                NetEgressRule hostRule = findHostOnlyRule(enabledRules, normHost, scheme, port);
                if (hostRule != null) {
                    return GuardResult.allow("ALLOWED_BY_WHITELIST", trimmed, List.of(),
                            hostRule.getId(), hostRule.getRuleName(), mode,
                            "配置预检通过：域名命中 C05 白名单 " + hostRule.getId() + "（运行时将实时校验 DNS 解析 IP）");
                }
                if (MODE_STRICT.equals(mode)) {
                    return finish(GuardResult.block("STRICT_WHITELIST_MISS", trimmed, List.of(), mode,
                            "安全拦截（SSRF_EGRESS_BLOCKED）：当前处于「模式 B · 严格零信任白名单」，目标 " + normHost + ":" + port + " 未在 C05 白名单启用"),
                            recordAuditOnBlock, sourceId, operation);
                }
                return GuardResult.allow("ALLOWED_PENDING_RUNTIME_DNS", trimmed, List.of(),
                        "", "", mode,
                        "配置预检通过（当前环境暂无法解析该域名，实际出网代理时将强制执行完整 DNS 与 IP 校验）");
            }
            return finish(GuardResult.block("DNS_UNRESOLVABLE", trimmed, List.of(), mode,
                    "安全拦截（SSRF_EGRESS_BLOCKED）：目标主机 " + normHost + " 无法完成 DNS 解析，拒绝出网请求"),
                    recordAuditOnBlock, sourceId, operation);
        }

        if (addresses == null || addresses.length == 0) {
            return finish(GuardResult.block("DNS_UNRESOLVABLE", trimmed, List.of(), mode,
                    "安全拦截（SSRF_EGRESS_BLOCKED）：目标主机 " + normHost + " 未返回任何 IP 解析记录"),
                    recordAuditOnBlock, sourceId, operation);
        }

        List<String> resolvedIpStrings = new ArrayList<>(addresses.length);
        boolean anyPrivateOrControlled = false;
        for (InetAddress rawAddr : addresses) {
            InetAddress addr = normalizeAddress(rawAddr);
            String ipStr = addr.getHostAddress();
            resolvedIpStrings.add(ipStr);

            // L0 Hard Deny: Cloud metadata / link-local / unspecified / multicast
            if (isHardDeniedAddress(addr)) {
                return finish(GuardResult.block("METADATA_DENIED", trimmed, resolvedIpStrings, mode,
                        "安全拦截（SSRF_EGRESS_BLOCKED）：L0 绝对红线禁止访问云元数据/链路本地/保留地址 " + ipStr + "（白名单亦不可覆盖）"),
                        recordAuditOnBlock, sourceId, operation);
            }

            // L1 Loopback Deny
            if (isLoopbackAddress(addr) && !isLoopbackAllowedByEnv()) {
                return finish(GuardResult.block("LOOPBACK_DENIED", trimmed, resolvedIpStrings, mode,
                        "安全拦截（SSRF_EGRESS_BLOCKED）：禁止代理访问回环地址 " + ipStr + "，如需访问企业内网系统请前往 C05「代理出网白名单」配置放行"),
                        recordAuditOnBlock, sourceId, operation);
            }

            if (isPrivateOrCgnatAddress(addr)) {
                anyPrivateOrControlled = true;
            }
        }

        // Check C05 DB whitelist & Env whitelist (EVERY resolved IP must satisfy whitelist for CIDR/mixed DNS Rebinding safety!)
        List<NetEgressRule> enabledRules = loadEnabledRules();
        NetEgressRule matchedRule = findMatchingRule(enabledRules, normHost, scheme, port, addresses);
        boolean matchedEnv = matchedRule == null && matchesEnvWhitelist(normHost, addresses);

        if (matchedRule != null) {
            // Explicit C05 whitelist matched (protocol + port + host/CIDR verified for ALL resolved IPs)
            return GuardResult.allow("ALLOWED_BY_WHITELIST", trimmed, resolvedIpStrings,
                    matchedRule.getId(), matchedRule.getRuleName(), mode,
                    "出网预检通过：命中 C05 白名单规则 " + matchedRule.getId() + "（" + matchedRule.getTargetPattern() + "）");
        }

        // Dangerous infrastructure port check (when not explicitly allowed by a C05 rule with that port)
        if (DANGEROUS_PORTS.contains(port)) {
            return finish(GuardResult.block("SCHEME_OR_PORT_DENIED", trimmed, resolvedIpStrings, mode,
                    "安全拦截（SSRF_EGRESS_BLOCKED）：禁止代理访问高危基础设施端口 :" + port + "（如需放行须在 C05 白名单显式指定端口）"),
                    recordAuditOnBlock, sourceId, operation);
        }

        if (matchedEnv) {
            return GuardResult.allow("ALLOWED_BY_ENV", trimmed, resolvedIpStrings,
                    "ENV_WHITELIST", "运维环境变量白名单", mode,
                    "出网预检通过：命中运维环境变量白名单（MCP_EGRESS_ALLOWED_*）");
        }

        // Mode B: Strict Zero-Trust Whitelist Only
        if (MODE_STRICT.equals(mode)) {
            return finish(GuardResult.block("STRICT_WHITELIST_MISS", trimmed, resolvedIpStrings, mode,
                    "安全拦截（SSRF_EGRESS_BLOCKED）：当前处于「模式 B · 严格零信任白名单」，目标 " + normHost + ":" + port + " 未在 C05 白名单启用"),
                    recordAuditOnBlock, sourceId, operation);
        }

        // Mode A: Private / CGNAT must be whitelisted
        if (anyPrivateOrControlled) {
            return finish(GuardResult.block("PRIVATE_NET_NOT_WHITELISTED", trimmed, resolvedIpStrings, mode,
                    "安全拦截（SSRF_EGRESS_BLOCKED）：目标解析为内网私网地址 " + resolvedIpStrings + "，未命中任何已启用 C05 出网白名单规则，请前往 C05「代理出网白名单」登记放行"),
                    recordAuditOnBlock, sourceId, operation);
        }

        return GuardResult.allow("ALLOWED_PUBLIC", trimmed, resolvedIpStrings,
                "", "", mode,
                "出网预检通过：模式 A 标准安全策略放行合法公网目标 " + normHost + ":" + port);
    }

    private GuardResult finish(GuardResult res, boolean recordAuditOnBlock, String sourceId, String operation) {
        if (!res.isAllowed() && recordAuditOnBlock && auditService != null) {
            String opTag = (operation != null && !operation.isBlank()) ? operation : "PROXY_EGRESS";
            String tid = auditService.recordAndReturnTraceId(
                    "SECURITY",
                    "API_PROXY",
                    ERROR_CODE,
                    "EGRESS_URL",
                    sourceId != null && !sourceId.isBlank() ? sourceId : res.getTargetUrl(),
                    res.getTargetUrl(),
                    "[" + opTag + "] " + res.getBlockCategory() + " · " + res.getTargetUrl()
                            + (res.getResolvedIps().isEmpty() ? "" : " -> " + res.getResolvedIps()),
                    null,
                    Map.of(
                            "errorCode", res.getErrorCode(),
                            "blockCategory", res.getBlockCategory(),
                            "targetUrl", res.getTargetUrl(),
                            "resolvedIps", res.getResolvedIps(),
                            "mode", res.getMode(),
                            "operation", opTag
                    ),
                    "HIGH",
                    "BLOCKED",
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
                // Every resolved IP must fall inside this CIDR (prevents DNS Rebinding mixed-IP bypass)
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
        String suffix = pattern.substring(1); // ".corp.internal"
        return host.endsWith(suffix) && host.length() > suffix.length();
    }

    /**
     * Converts IPv4-mapped IPv6 addresses (::ffff:a.b.c.d) to Inet4Address so IPv4 rules apply uniformly.
     */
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
        if (b.length == 4 && (b[0] & 0xFF) == 127) return true;
        return false;
    }

    static boolean isHardDeniedAddress(InetAddress addr) {
        if (addr.isAnyLocalAddress() || addr.isLinkLocalAddress() || addr.isMulticastAddress()) return true;
        byte[] b = addr.getAddress();
        if (b.length == 4) {
            int b0 = b[0] & 0xFF;
            int b1 = b[1] & 0xFF;
            int b2 = b[2] & 0xFF;
            int b3 = b[3] & 0xFF;
            if (b0 == 0) return true;                           // 0.0.0.0/8
            if (b0 == 169 && b1 == 254) return true;            // 169.254.0.0/16 (AWS/GCP/Azure metadata + link-local)
            if (b0 == 100 && b1 == 100 && b2 == 100 && b3 == 200) return true; // Alibaba Cloud metadata
            if (b0 >= 224) return true;                         // 224.0.0.0/4 multicast & 240.0.0.0/4 reserved
        } else if (b.length == 16) {
            int b0 = b[0] & 0xFF;
            int b1 = b[1] & 0xFF;
            // AWS IMDSv2 IPv6: fd00:ec2::254
            if (b0 == 0xFD && b1 == 0x00 && (b[2] & 0xFF) == 0x0E && (b[3] & 0xFF) == 0xC2 && (b[15] & 0xFF) == 0xFE) {
                return true;
            }
            // fe80::/10 link-local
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
            if (b0 == 10) return true;                          // 10.0.0.0/8
            if (b0 == 172 && b1 >= 16 && b1 <= 31) return true; // 172.16.0.0/12
            if (b0 == 192 && b1 == 168) return true;            // 192.168.0.0/16
            if (b0 == 100 && b1 >= 64 && b1 <= 127) return true;// 100.64.0.0/10 CGNAT
        } else if (b.length == 16) {
            int b0 = b[0] & 0xFF;
            if ((b0 & 0xFE) == 0xFC) return true;               // fc00::/7 IPv6 ULA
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
