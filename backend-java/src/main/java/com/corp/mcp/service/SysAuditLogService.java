package com.corp.mcp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.corp.mcp.entity.McpAuditLog;
import com.corp.mcp.entity.SysAuditLog;
import com.corp.mcp.mapper.McpAuditLogMapper;
import com.corp.mcp.mapper.SysAuditLogMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Append-only system operation & security audit log service with automatic sensitive-field masking.
 */
@Service
public class SysAuditLogService {
    public static final String REQ_AUDIT_LOGGED = "INTELLIHUB_AUDIT_LOGGED";
    private static final DateTimeFormatter DT_SEC = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Set<String> SENSITIVE_KEYS = Set.of(
            "password", "newpassword", "oldpassword", "defaultpassword",
            "apikey", "api_key", "apikeyencrypted", "api_key_encrypted",
            "token", "sessiontoken", "accesstoken", "refreshtoken",
            "secret", "jwtsecret", "cryptokey", "credential", "authorization"
    );

    private final SysAuditLogMapper sysAuditLogMapper;
    private final McpAuditLogMapper mcpAuditLogMapper;
    private final UserSessionContext sessionContext;
    private final IamMemoryStore iam;
    private final ObjectMapper mapper;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    @org.springframework.context.annotation.Lazy
    private SiemExportService siemExportService;

    public SysAuditLogService(SysAuditLogMapper sysAuditLogMapper,
                              McpAuditLogMapper mcpAuditLogMapper,
                              UserSessionContext sessionContext,
                              IamMemoryStore iam) {
        this.sysAuditLogMapper = sysAuditLogMapper;
        this.mcpAuditLogMapper = mcpAuditLogMapper;
        this.sessionContext = sessionContext;
        this.iam = iam;
        this.mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
    }

    public Object maskSensitive(Object value) {
        if (value == null) return null;
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : map.entrySet()) {
                String k = String.valueOf(e.getKey());
                String norm = k.toLowerCase(Locale.ROOT).replace("-", "").replace("_", "");
                if (SENSITIVE_KEYS.contains(k.toLowerCase(Locale.ROOT)) || SENSITIVE_KEYS.contains(norm)
                        || norm.contains("password") || norm.contains("secret") || norm.contains("apikey")) {
                    out.put(k, "******");
                } else {
                    out.put(k, maskSensitive(e.getValue()));
                }
            }
            return out;
        }
        if (value instanceof Collection<?> col) {
            List<Object> list = new ArrayList<>(col.size());
            for (Object item : col) list.add(maskSensitive(item));
            return list;
        }
        return value;
    }

    public String toMaskedJson(Object obj) {
        if (obj == null) return "";
        try {
            return mapper.writeValueAsString(maskSensitive(obj));
        } catch (Exception e) {
            return String.valueOf(obj);
        }
    }

    public void record(String category, String module, String action,
                       String targetType, String targetId, String targetName,
                       String summary, Object beforeObj, Object afterObj,
                       String riskLevel, String result, String errorMsg) {
        recordWithOperator(category, module, action, null, null, null,
                targetType, targetId, targetName, summary, beforeObj, afterObj,
                riskLevel, result, errorMsg);
    }

    public String recordAndReturnTraceId(String category, String module, String action,
                                         String targetType, String targetId, String targetName,
                                         String summary, Object beforeObj, Object afterObj,
                                         String riskLevel, String result, String errorMsg) {
        return recordWithOperatorAndReturnTraceId(category, module, action, null, null, null,
                targetType, targetId, targetName, summary, beforeObj, afterObj,
                riskLevel, result, errorMsg);
    }

    public void recordWithOperator(String category, String module, String action,
                                   String opId, String opName, String op4a,
                                   String targetType, String targetId, String targetName,
                                   String summary, Object beforeObj, Object afterObj,
                                   String riskLevel, String result, String errorMsg) {
        recordWithOperatorAndReturnTraceId(category, module, action, opId, opName, op4a,
                targetType, targetId, targetName, summary, beforeObj, afterObj,
                riskLevel, result, errorMsg);
    }

    public String recordWithOperatorAndReturnTraceId(String category, String module, String action,
                                                     String opId, String opName, String op4a,
                                                     String targetType, String targetId, String targetName,
                                                     String summary, Object beforeObj, Object afterObj,
                                                     String riskLevel, String result, String errorMsg) {
        String traceId = "tr-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        try {
            HttpServletRequest req = currentRequest();
            if (req != null) {
                req.setAttribute(REQ_AUDIT_LOGGED, Boolean.TRUE);
            }
            if ((opId == null || opId.isBlank()) && sessionContext != null && iam != null) {
                Map<String, Object> cur = sessionContext.getCurrentUser(iam.currentUser);
                if (cur != null) {
                    opId = String.valueOf(cur.getOrDefault("userId", ""));
                    opName = String.valueOf(cur.getOrDefault("name", ""));
                }
            }
            if ((op4a == null || op4a.isBlank()) && opId != null && !opId.isBlank() && iam != null) {
                var u = iam.findUserEntity(opId);
                if (u != null) {
                    op4a = u.getSubAccount() != null && !u.getSubAccount().isBlank() ? u.getSubAccount() : u.getMaster4aId();
                }
            }

            SysAuditLog log = new SysAuditLog();
            log.setTraceId(traceId);
            log.setCategory(category != null ? category : "OPERATION");
            log.setModule(module != null ? module : "SYSTEM");
            log.setAction(action != null ? action : "UNKNOWN");
            log.setOperatorId(opId != null ? opId : "");
            log.setOperatorName(opName != null ? opName : "anonymous");
            log.setOperator4a(op4a != null ? op4a : "");
            log.setTargetType(targetType != null ? targetType : "");
            log.setTargetId(targetId != null ? targetId : "");
            log.setTargetName(targetName != null ? targetName : "");
            log.setSummary(truncate(summary, 500));
            log.setBeforeSnapshot(toMaskedJson(beforeObj));
            log.setAfterSnapshot(toMaskedJson(afterObj));
            log.setClientIp(req != null && req.getRemoteAddr() != null ? req.getRemoteAddr() : "127.0.0.1");
            log.setUserAgent(truncate(req != null ? req.getHeader("User-Agent") : "", 200));
            log.setHttpMethod(req != null ? req.getMethod() : "");
            log.setRequestPath(truncate(req != null ? req.getRequestURI() : "", 255));
            log.setRiskLevel(riskLevel != null ? riskLevel : "LOW");
            log.setResult(result != null ? result : "SUCCESS");
            log.setErrorMsg(truncate(errorMsg, 500));
            log.setCreatedAt(LocalDateTime.now().format(DT_SEC));
            sysAuditLogMapper.insert(log);
            if (siemExportService != null) {
                siemExportService.dispatchAsync(log);
            }
        } catch (Exception e) {
            // Audit logging must never break primary business transactions, but log errors to stderr
            System.err.println("[SysAuditLogService] Failed to persist audit log: " + e.getMessage());
        }
        return traceId;
    }

    public Map<String, Object> computeRealKpi(List<McpAuditLog> mcpLogs) {
        int totalCalls = mcpLogs.size();
        double p99 = 0.0;
        if (!mcpLogs.isEmpty()) {
            List<Integer> latencies = mcpLogs.stream()
                    .map(l -> l.getLatencyMs() != null ? l.getLatencyMs() : 0)
                    .sorted()
                    .toList();
            int idx = (int) Math.ceil(latencies.size() * 0.99) - 1;
            idx = Math.max(0, Math.min(idx, latencies.size() - 1));
            p99 = latencies.get(idx);
        }
        List<SysAuditLog> sysLogs = sysAuditLogMapper.selectList(null);
        long opCount = sysLogs.stream().filter(l -> "OPERATION".equalsIgnoreCase(l.getCategory())).count();
        long securityAlerts = sysLogs.stream().filter(l ->
                "SECURITY".equalsIgnoreCase(l.getCategory())
                        || "SYSTEM_ERROR".equalsIgnoreCase(l.getCategory())
                        || !"SUCCESS".equalsIgnoreCase(l.getResult())).count();

        Map<String, Object> kpi = new LinkedHashMap<>();
        kpi.put("totalCalls", totalCalls);
        kpi.put("p99LatencyMs", p99);
        kpi.put("opAuditCount", opCount);
        kpi.put("securityAlertCount", securityAlerts);
        return kpi;
    }

    public Map<String, Object> querySysLogs(String tab, String module, String riskLevel, String q) {
        List<SysAuditLog> all = sysAuditLogMapper.selectList(
                new LambdaQueryWrapper<SysAuditLog>().orderByDesc(SysAuditLog::getId));

        long loginSuccess = all.stream().filter(l -> "AUTH_LOGIN_SUCCESS".equals(l.getAction())).count();
        long loginFailed = all.stream().filter(l -> "AUTH_LOGIN_FAIL".equals(l.getAction())).count();
        long securityBlocked = all.stream().filter(l ->
                "SECURITY".equalsIgnoreCase(l.getCategory())
                        || "BLOCKED".equalsIgnoreCase(l.getResult())
                        || "DENIED".equalsIgnoreCase(l.getResult())).count();
        long systemErrors = all.stream().filter(l -> "SYSTEM_ERROR".equalsIgnoreCase(l.getCategory())).count();

        List<SysAuditLog> filtered = all.stream().filter(l -> {
            if ("OPERATION".equalsIgnoreCase(tab)) {
                if (!"OPERATION".equalsIgnoreCase(l.getCategory())) return false;
            } else if ("SECURITY".equalsIgnoreCase(tab)) {
                if ("OPERATION".equalsIgnoreCase(l.getCategory())) return false;
            }
            if (module != null && !module.isBlank() && !module.equalsIgnoreCase(l.getModule())) return false;
            if (riskLevel != null && !riskLevel.isBlank() && !riskLevel.equalsIgnoreCase(l.getRiskLevel())) return false;
            if (q != null && !q.isBlank()) {
                String kw = q.toLowerCase(Locale.ROOT);
                boolean hit = contains(l.getTraceId(), kw)
                        || contains(l.getOperatorName(), kw)
                        || contains(l.getOperator4a(), kw)
                        || contains(l.getAction(), kw)
                        || contains(l.getTargetName(), kw)
                        || contains(l.getSummary(), kw)
                        || contains(l.getClientIp(), kw);
                if (!hit) return false;
            }
            return true;
        }).toList();

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("loginSuccess", loginSuccess);
        stats.put("loginFailed", loginFailed);
        stats.put("securityBlocked", securityBlocked);
        stats.put("systemErrors", systemErrors);
        stats.put("totalCount", all.size());
        return Map.of("items", filtered, "stats", stats);
    }

    private boolean contains(String val, String kw) {
        return val != null && val.toLowerCase(Locale.ROOT).contains(kw);
    }

    private String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max);
    }

    private HttpServletRequest currentRequest() {
        var attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes sra) return sra.getRequest();
        return null;
    }
}
