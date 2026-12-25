package com.corp.mcp.service;

import com.corp.mcp.entity.ApiDataSource;
import com.corp.mcp.mapper.ApiDataSourceMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

@Service
public class ApiProxyService {

    public static final class EgressBlockedException extends RuntimeException {
        private final OutboundUrlGuard.GuardResult guardResult;

        public EgressBlockedException(OutboundUrlGuard.GuardResult guardResult) {
            super(guardResult != null ? guardResult.getMessage() : "SSRF_EGRESS_BLOCKED");
            this.guardResult = guardResult;
        }

        public OutboundUrlGuard.GuardResult getGuardResult() {
            return guardResult;
        }
    }

    @FunctionalInterface
    public interface HttpSender {
        HttpResponse<InputStream> send(HttpRequest req) throws IOException, InterruptedException;
    }

    private final ApiDataSourceMapper sourceMapper;
    private final CryptoService crypto;
    private final ObjectMapper objectMapper;
    private final OutboundUrlGuard urlGuard;
    private final HttpClient httpClient;
    private final HttpSender httpSender;

    @Autowired
    public ApiProxyService(ApiDataSourceMapper sourceMapper,
                           CryptoService crypto,
                           ObjectMapper objectMapper,
                           OutboundUrlGuard urlGuard) {
        this(sourceMapper, crypto, objectMapper, urlGuard, null);
    }

    public ApiProxyService(ApiDataSourceMapper sourceMapper,
                           CryptoService crypto,
                           ObjectMapper objectMapper,
                           OutboundUrlGuard urlGuard,
                           HttpSender customSender) {
        this.sourceMapper = sourceMapper;
        this.crypto = crypto;
        this.objectMapper = objectMapper;
        this.urlGuard = urlGuard;
        // NEVER auto-follow 3xx redirects to prevent redirect-based SSRF bypass & credential leakage
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        this.httpSender = customSender != null
                ? customSender
                : (req -> this.httpClient.send(req, HttpResponse.BodyHandlers.ofInputStream()));
    }

    public HttpClient.Redirect getFollowRedirectsPolicy() {
        return this.httpClient.followRedirects();
    }

    public ApiProxyService(ApiDataSourceMapper sourceMapper, CryptoService crypto, ObjectMapper objectMapper) {
        this(sourceMapper, crypto, objectMapper, new OutboundUrlGuard(null, null, null));
    }

    public Map<String, Object> invokeUpstream(String sourceId, String method, String path,
                                              Map<String, Object> arguments, Integer timeoutMs) {
        ApiDataSource src = sourceMapper.selectById(sourceId);
        if (src == null) {
            return Map.of("ok", false, "status", 404, "latencyMs", 0, "error", "三方数据源不存在：" + sourceId);
        }
        return invokeRaw(src, method, path, arguments, timeoutMs != null ? timeoutMs : 8000, "PROXY_INVOKE");
    }

    public Map<String, Object> testSourceConnectivity(ApiDataSource src) {
        return invokeRaw(src, "GET", "", Map.of(), 5000, "SOURCE_CONNECTIVITY_TEST");
    }

    public Map<String, Object> invokeRaw(ApiDataSource src, String method, String path,
                                         Map<String, Object> arguments, int timeoutMs) {
        return invokeRaw(src, method, path, arguments, timeoutMs, "PROXY_INVOKE");
    }

    public Map<String, Object> invokeRaw(ApiDataSource src, String method, String path,
                                         Map<String, Object> arguments, int timeoutMs, String operationTag) {
        long start = System.currentTimeMillis();
        try {
            String base = src.getBaseUrl() != null ? src.getBaseUrl().trim() : "";
            while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
            String cleanPath = path != null ? path.trim() : "";
            if (!cleanPath.isBlank() && !cleanPath.startsWith("/")) cleanPath = "/" + cleanPath;

            String upperMethod = (method != null && !method.isBlank()) ? method.trim().toUpperCase() : "GET";
            Map<String, Object> args = arguments != null ? arguments : Map.of();

            // Replace {param} path templates if present
            Set<String> usedInPath = new HashSet<>();
            for (var entry : args.entrySet()) {
                String placeholder = "{" + entry.getKey() + "}";
                if (cleanPath.contains(placeholder)) {
                    cleanPath = cleanPath.replace(placeholder, URLEncoder.encode(String.valueOf(entry.getValue()), StandardCharsets.UTF_8));
                    usedInPath.add(entry.getKey());
                }
            }

            String fullUrl = base + cleanPath;
            if ("GET".equals(upperMethod) || "DELETE".equals(upperMethod)) {
                StringBuilder qs = new StringBuilder();
                for (var entry : args.entrySet()) {
                    if (usedInPath.contains(entry.getKey()) || entry.getValue() == null) continue;
                    qs.append(qs.isEmpty() ? (fullUrl.contains("?") ? "&" : "?") : "&");
                    qs.append(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8))
                            .append("=")
                            .append(URLEncoder.encode(String.valueOf(entry.getValue()), StandardCharsets.UTF_8));
                }
                fullUrl += qs.toString();
            }

            // Defense-in-depth SSRF & Egress Guard BEFORE decrypting or sending any credential
            if (urlGuard != null) {
                OutboundUrlGuard.GuardResult guard = urlGuard.checkAndAudit(fullUrl, src.getSourceId(), operationTag);
                if (!guard.isAllowed()) {
                    Map<String, Object> blocked = new LinkedHashMap<>(guard.toCheckResponse());
                    blocked.put("latencyMs", System.currentTimeMillis() - start);
                    blocked.put("url", fullUrl);
                    blocked.put("method", upperMethod);
                    return blocked;
                }
            }

            URI uri = URI.create(fullUrl);
            HttpRequest.Builder rb = HttpRequest.newBuilder()
                    .uri(uri)
                    .timeout(Duration.ofMillis(Math.max(1000, Math.min(timeoutMs, 20000))))
                    .header("Accept", "application/json, text/plain, */*")
                    .header("User-Agent", "IntelliHub-MCP-Gateway/4.1");

            // Inject decrypted upstream auth header transparently ONLY after URL guard passes
            String secret = decryptOrRaw(src.getAuthSecretEnc());
            String authType = src.getAuthType() != null ? src.getAuthType().toUpperCase() : "NONE";
            String headerName = (src.getAuthHeaderName() != null && !src.getAuthHeaderName().isBlank())
                    ? src.getAuthHeaderName().trim() : "Authorization";
            if (!secret.isBlank() && !"NONE".equals(authType)) {
                if ("BEARER".equals(authType)) {
                    rb.header(headerName, secret.startsWith("Bearer ") ? secret : "Bearer " + secret);
                } else if ("BASIC".equals(authType)) {
                    String val = secret.startsWith("Basic ")
                            ? secret
                            : "Basic " + Base64.getEncoder().encodeToString(secret.getBytes(StandardCharsets.UTF_8));
                    rb.header(headerName, val);
                } else if ("API_KEY".equals(authType)) {
                    rb.header(headerName, secret);
                }
            }

            if ("POST".equals(upperMethod) || "PUT".equals(upperMethod) || "PATCH".equals(upperMethod)) {
                Map<String, Object> bodyMap = new LinkedHashMap<>();
                for (var entry : args.entrySet()) {
                    if (!usedInPath.contains(entry.getKey())) bodyMap.put(entry.getKey(), entry.getValue());
                }
                String bodyJson = objectMapper.writeValueAsString(bodyMap);
                rb.header("Content-Type", "application/json");
                rb.method(upperMethod, HttpRequest.BodyPublishers.ofString(bodyJson, StandardCharsets.UTF_8));
            } else {
                rb.method(upperMethod, HttpRequest.BodyPublishers.noBody());
            }

            HttpResponse<InputStream> resp = httpSender.send(rb.build());
            long latency = System.currentTimeMillis() - start;

            // Block 3xx redirect bypass explicitly (Redirect.NEVER prevents following; we also surface structured SSRF error)
            if (resp.statusCode() >= 300 && resp.statusCode() < 400) {
                try (InputStream is = resp.body()) { /* close stream */ } catch (Exception ignored) {}
                String loc = resp.headers().firstValue("Location").orElse("");
                if (urlGuard != null) {
                    OutboundUrlGuard.GuardResult redir = urlGuard.recordRedirectBlocked(fullUrl, loc, resp.statusCode(), src.getSourceId(), operationTag);
                    Map<String, Object> blocked = new LinkedHashMap<>(redir.toCheckResponse());
                    blocked.put("latencyMs", latency);
                    blocked.put("url", fullUrl);
                    blocked.put("method", upperMethod);
                    blocked.put("redirectLocation", loc);
                    return blocked;
                }
            }

            int maxBytes = urlGuard != null ? urlGuard.maxResponseBytes(false) : OutboundUrlGuard.DEFAULT_MAX_PROXY_BYTES;
            String bodyText = readBoundedUtf8(resp.body(), maxBytes);
            if (bodyText.length() > 8000) bodyText = bodyText.substring(0, 8000) + "...(truncated)";

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("ok", resp.statusCode() >= 200 && resp.statusCode() < 300);
            res.put("status", resp.statusCode());
            res.put("latencyMs", latency);
            res.put("url", fullUrl);
            res.put("method", upperMethod);
            res.put("body", bodyText);
            return res;
        } catch (Exception ex) {
            long latency = System.currentTimeMillis() - start;
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("ok", false);
            res.put("status", 502);
            res.put("latencyMs", latency);
            res.put("error", "上游请求失败：" + ex.getClass().getSimpleName() + " - " + (ex.getMessage() != null ? ex.getMessage() : "连接不可达"));
            return res;
        }
    }

    public String fetchTextUrl(String url) throws Exception {
        return fetchTextUrl(url, "");
    }

    public String fetchTextUrl(String url, String sourceId) throws Exception {
        String trimmed = url != null ? url.trim() : "";
        if (urlGuard != null) {
            OutboundUrlGuard.GuardResult guard = urlGuard.checkAndAudit(trimmed, sourceId, "OPENAPI_IMPORT");
            if (!guard.isAllowed()) {
                throw new EgressBlockedException(guard);
            }
        }
        URI uri = URI.create(trimmed);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(uri)
                .timeout(Duration.ofSeconds(8))
                .header("Accept", "application/json, */*")
                .header("User-Agent", "IntelliHub-MCP-Gateway/4.1")
                .GET()
                .build();
        HttpResponse<InputStream> resp = httpSender.send(req);
        if (resp.statusCode() >= 300 && resp.statusCode() < 400) {
            try (InputStream is = resp.body()) { /* close */ } catch (Exception ignored) {}
            String loc = resp.headers().firstValue("Location").orElse("");
            OutboundUrlGuard.GuardResult redir = urlGuard != null
                    ? urlGuard.recordRedirectBlocked(trimmed, loc, resp.statusCode(), sourceId, "OPENAPI_IMPORT")
                    : OutboundUrlGuard.GuardResult.block("REDIRECT_BLOCKED", trimmed, List.of(), OutboundUrlGuard.MODE_STANDARD, "禁止 3xx 重定向");
            throw new EgressBlockedException(redir);
        }
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            try (InputStream is = resp.body()) { /* close */ } catch (Exception ignored) {}
            throw new IllegalStateException("拉取 OpenAPI 文档失败，HTTP " + resp.statusCode());
        }
        int maxBytes = urlGuard != null ? urlGuard.maxResponseBytes(true) : OutboundUrlGuard.DEFAULT_MAX_OPENAPI_BYTES;
        return readBoundedUtf8(resp.body(), maxBytes);
    }

    private String readBoundedUtf8(InputStream is, int maxBytes) throws IOException {
        if (is == null) return "";
        try (InputStream in = is; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int total = 0;
            int n;
            while ((n = in.read(buf)) != -1) {
                if (total + n > maxBytes) {
                    out.write(buf, 0, Math.max(0, maxBytes - total));
                    break;
                }
                out.write(buf, 0, n);
                total += n;
            }
            return out.toString(StandardCharsets.UTF_8);
        }
    }

    public Map<String, Object> parseJsonMap(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }

    private String decryptOrRaw(String stored) {
        if (stored == null || stored.isBlank()) return "";
        try {
            return crypto.decryptSecret(stored);
        } catch (Exception e) {
            return stored;
        }
    }
}
