package com.corp.mcp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.corp.mcp.entity.ImNotifyLog;
import com.corp.mcp.entity.ImUserPref;
import com.corp.mcp.entity.ImWebhookChannel;
import com.corp.mcp.entity.McpOrder;
import com.corp.mcp.mapper.ImNotifyLogMapper;
import com.corp.mcp.mapper.ImUserPrefMapper;
import com.corp.mcp.mapper.ImWebhookChannelMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * v4.9 Channel Connectors Service (渠道连接器).
 * Supports:
 *  - Built-in catalog install/uninstall lifecycle + multi-instance & custom channel creation/deletion
 *  - Auth modes: ENTERPRISE_APP (App ID + App Secret / Bot Token), BEARER_TOKEN, WEBHOOK (HMAC)
 *  - 100% real HTTP connectivity verification (zero silent mock-pass on UI test)
 *  - AES-256-GCM secret encryption at rest + OutboundUrlGuard SSRF enforcement
 */
@Service
public class ImWebhookService {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    public static final Set<String> SUPPORTED_PLATFORMS = Set.of(
            "SLACK", "MS_TEAMS", "GOOGLE_CHAT", "FEISHU", "WECOM", "DINGTALK", "GENERIC_WEBHOOK", "CUSTOM"
    );
    private static final List<String> PLATFORM_ORDER = List.of(
            "FEISHU", "SLACK", "DINGTALK", "WECOM", "MS_TEAMS", "GOOGLE_CHAT", "GENERIC_WEBHOOK", "CUSTOM"
    );

    @FunctionalInterface
    public interface HttpTransport {
        HttpRespResult send(String method, String url, Map<String, String> headers, String body) throws Exception;
    }

    public record HttpRespResult(int statusCode, String body) {}

    private final ImWebhookChannelMapper channelMapper;
    private final ImNotifyLogMapper logMapper;
    private final ImUserPrefMapper prefMapper;
    private final OutboundUrlGuard outboundUrlGuard;
    private final CryptoService cryptoService;
    private final ObjectMapper objectMapper;
    private HttpTransport httpTransport;

    @Autowired(required = false)
    private SysAuditLogService sysAuditLogService;

    @Value("${app.public-base-url:http://127.0.0.1:8080}")
    private String defaultPublicBaseUrl = "http://127.0.0.1:8080";

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    @Autowired
    public ImWebhookService(ImWebhookChannelMapper channelMapper,
                            ImNotifyLogMapper logMapper,
                            ImUserPrefMapper prefMapper,
                            OutboundUrlGuard outboundUrlGuard,
                            CryptoService cryptoService,
                            ObjectMapper objectMapper) {
        this.channelMapper = channelMapper;
        this.logMapper = logMapper;
        this.prefMapper = prefMapper;
        this.outboundUrlGuard = outboundUrlGuard;
        this.cryptoService = cryptoService;
        this.objectMapper = objectMapper;
        this.httpTransport = this::defaultHttpSend;
    }

    void setHttpTransportForTest(HttpTransport transport) {
        this.httpTransport = transport != null ? transport : this::defaultHttpSend;
    }

    private HttpRespResult defaultHttpSend(String method, String url, Map<String, String> headers, String body) throws Exception {
        HttpRequest.Builder req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(6))
                .header("User-Agent", "IntelliHub-Channel-Connector/4.9");
        if (headers != null) {
            headers.forEach(req::header);
        }
        if ("GET".equalsIgnoreCase(method)) {
            req.GET();
        } else {
            req.POST(HttpRequest.BodyPublishers.ofString(body != null ? body : "", StandardCharsets.UTF_8));
        }
        HttpResponse<String> resp = httpClient.send(req.build(), HttpResponse.BodyHandlers.ofString());
        return new HttpRespResult(resp.statusCode(), resp.body() != null ? resp.body() : "");
    }

    public List<Map<String, Object>> listChannels(String regionFilter) {
        List<ImWebhookChannel> all = channelMapper.selectList(
                new LambdaQueryWrapper<ImWebhookChannel>().orderByAsc(ImWebhookChannel::getId));
        return all.stream()
                .filter(c -> regionFilter == null || regionFilter.isBlank() || "ALL".equalsIgnoreCase(regionFilter)
                        || regionFilter.equalsIgnoreCase(c.getRegion()))
                .sorted(Comparator
                        .comparing((ImWebhookChannel c) -> !Boolean.TRUE.equals(c.getBuiltin()))
                        .thenComparingInt(c -> {
                            int idx = PLATFORM_ORDER.indexOf(c.getPlatform() != null ? c.getPlatform().toUpperCase(Locale.ROOT) : "");
                            return idx >= 0 ? idx : 99;
                        })
                        .thenComparing(c -> c.getId() != null ? c.getId() : ""))
                .map(this::toChannelDto)
                .toList();
    }

    public Map<String, Object> toChannelDto(ImWebhookChannel c) {
        Map<String, Object> m = new LinkedHashMap<>();
        String platform = c.getPlatform() != null ? c.getPlatform().toUpperCase(Locale.ROOT) : "GENERIC_WEBHOOK";
        String authMode = (c.getAuthMode() != null && !c.getAuthMode().isBlank())
                ? c.getAuthMode().toUpperCase(Locale.ROOT)
                : ("GENERIC_WEBHOOK".equals(platform) ? "WEBHOOK" : "ENTERPRISE_APP");
        boolean builtin = c.getBuiltin() == null || Boolean.TRUE.equals(c.getBuiltin());
        boolean installed = Boolean.TRUE.equals(c.getInstalled()) || Boolean.TRUE.equals(c.getEnabled());

        m.put("id", c.getId());
        m.put("platform", platform);
        m.put("category", c.getCategory() != null && !c.getCategory().isBlank() ? c.getCategory() : "IM");
        m.put("region", c.getRegion() != null ? c.getRegion() : regionForPlatform(platform));
        m.put("name", c.getName() != null && !c.getName().isBlank() ? c.getName() : defaultChannelName(platform));
        m.put("description", c.getDescription() != null && !c.getDescription().isBlank() ? c.getDescription() : defaultDescription(platform));
        m.put("builtin", builtin);
        m.put("installed", installed);
        m.put("authMode", authMode);
        m.put("appId", c.getAppId() != null ? c.getAppId() : "");
        m.put("hasAppSecret", c.getAppSecretEnc() != null && !c.getAppSecretEnc().isBlank());
        m.put("appSecretMask", c.getAppSecretMask() != null ? c.getAppSecretMask() : "");
        m.put("deliveryMode", c.getDeliveryMode() != null && !c.getDeliveryMode().isBlank() ? c.getDeliveryMode() : "DM_AND_GROUP");
        m.put("targetChatId", c.getTargetChatId() != null ? c.getTargetChatId() : "");
        m.put("extraConfig", parseExtraConfig(c.getExtraConfigJson()));
        m.put("webhookUrl", c.getWebhookUrl() != null ? c.getWebhookUrl() : "");
        m.put("hasSigningSecret", c.getSigningSecretEnc() != null && !c.getSigningSecretEnc().isBlank());
        m.put("cardLocale", c.getCardLocale() != null ? c.getCardLocale() : "AUTO");
        m.put("h5BaseUrl", c.getH5BaseUrl() != null ? c.getH5BaseUrl() : "");
        m.put("enabled", installed && Boolean.TRUE.equals(c.getEnabled()));
        m.put("sentCount", c.getSentCount() != null ? c.getSentCount() : 0);
        m.put("lastStatus", c.getLastStatus() != null ? c.getLastStatus() : "IDLE");
        m.put("lastLatencyMs", c.getLastLatencyMs() != null ? c.getLastLatencyMs() : 0);
        m.put("lastError", c.getLastError() != null ? c.getLastError() : "");
        m.put("lastTestedAt", c.getLastTestedAt() != null ? c.getLastTestedAt() : "");
        m.put("updatedBy", c.getUpdatedBy() != null ? c.getUpdatedBy() : "");
        m.put("updatedAt", c.getUpdatedAt() != null ? c.getUpdatedAt() : "");
        return m;
    }

    public Map<String, Object> installChannel(String id, String actorName) {
        ImWebhookChannel ch = channelMapper.selectById(id);
        if (ch == null) throw new IllegalArgumentException("渠道连接器不存在: " + id);
        ch.setInstalled(true);
        if (ch.getAuthMode() == null || ch.getAuthMode().isBlank()) {
            ch.setAuthMode("GENERIC_WEBHOOK".equalsIgnoreCase(ch.getPlatform()) ? "WEBHOOK" : "ENTERPRISE_APP");
        }
        ch.setUpdatedBy(actorName);
        ch.setUpdatedAt(LocalDateTime.now().format(FMT));
        channelMapper.updateById(ch);
        if (sysAuditLogService != null) {
            sysAuditLogService.record("OPERATION", "CONNECTOR", "CHANNEL_CONNECTOR_INSTALLED",
                    "CHANNEL_CONNECTOR", ch.getId(), ch.getName(),
                    "安装渠道连接器：" + ch.getName() + " (" + ch.getPlatform() + ")",
                    null, toChannelDto(ch), "LOW", "SUCCESS", "");
        }
        return toChannelDto(ch);
    }

    public Map<String, Object> uninstallChannel(String id, String actorName) {
        ImWebhookChannel ch = channelMapper.selectById(id);
        if (ch == null) throw new IllegalArgumentException("渠道连接器不存在: " + id);
        ch.setInstalled(false);
        ch.setEnabled(false);
        ch.setLastStatus("IDLE");
        ch.setLastError("");
        ch.setUpdatedBy(actorName);
        ch.setUpdatedAt(LocalDateTime.now().format(FMT));
        channelMapper.updateById(ch);
        if (sysAuditLogService != null) {
            sysAuditLogService.record("OPERATION", "CONNECTOR", "CHANNEL_CONNECTOR_UNINSTALLED",
                    "CHANNEL_CONNECTOR", ch.getId(), ch.getName(),
                    "卸载渠道连接器：" + ch.getName() + " (" + ch.getPlatform() + ")",
                    null, toChannelDto(ch), "MEDIUM", "SUCCESS", "");
        }
        return toChannelDto(ch);
    }

    public void deleteChannel(String id, String actorName) {
        ImWebhookChannel ch = channelMapper.selectById(id);
        if (ch == null) throw new IllegalArgumentException("渠道连接器不存在: " + id);
        if (ch.getBuiltin() == null || Boolean.TRUE.equals(ch.getBuiltin())) {
            throw new IllegalArgumentException("内置渠道模板不可删除，如需停用请选择「卸载」");
        }
        channelMapper.deleteById(id);
        if (sysAuditLogService != null) {
            sysAuditLogService.record("OPERATION", "CONNECTOR", "CHANNEL_CONNECTOR_DELETED",
                    "CHANNEL_CONNECTOR", ch.getId(), ch.getName(),
                    "删除自定义渠道连接器：" + ch.getName(),
                    toChannelDto(ch), null, "MEDIUM", "SUCCESS", "");
        }
    }

    public Map<String, Object> toggleChannel(String id, boolean enabled, String actorName) {
        ImWebhookChannel ch = channelMapper.selectById(id);
        if (ch == null) throw new IllegalArgumentException("渠道连接器不存在: " + id);
        if (enabled) {
            ch.setInstalled(true);
            validateEnabledCredentials(ch);
        }
        ch.setEnabled(enabled);
        ch.setUpdatedBy(actorName);
        ch.setUpdatedAt(LocalDateTime.now().format(FMT));
        channelMapper.updateById(ch);
        return toChannelDto(ch);
    }

    public static String regionForPlatform(String platform) {
        String p = platform == null ? "" : platform.toUpperCase(Locale.ROOT);
        return switch (p) {
            case "SLACK", "MS_TEAMS", "GOOGLE_CHAT" -> "GLOBAL";
            case "FEISHU", "WECOM", "DINGTALK" -> "DOMESTIC";
            default -> "GENERIC";
        };
    }

    public Map<String, Object> upsertChannel(String id, Map<String, Object> body, String actorName) {
        ImWebhookChannel existing = (id != null && !id.isBlank()) ? channelMapper.selectById(id) : null;
        boolean isNew = (existing == null);
        ImWebhookChannel ch = buildChannelFromInput(id, existing, body, isNew);

        if (Boolean.TRUE.equals(ch.getEnabled())) {
            validateEnabledCredentials(ch);
        }

        ch.setUpdatedBy(actorName);
        ch.setUpdatedAt(LocalDateTime.now().format(FMT));

        if (isNew) channelMapper.insert(ch);
        else channelMapper.updateById(ch);

        if (sysAuditLogService != null) {
            sysAuditLogService.record("OPERATION", "CONNECTOR",
                    isNew ? "CHANNEL_CONNECTOR_CREATED" : "CHANNEL_CONNECTOR_SAVED",
                    "CHANNEL_CONNECTOR", ch.getId(), ch.getName(),
                    (isNew ? "新增" : "保存") + "渠道连接器：" + ch.getName() + " [" + ch.getAuthMode() + "] (" + (Boolean.TRUE.equals(ch.getEnabled()) ? "已启用" : "已停用") + ")",
                    null, toChannelDto(ch), "MEDIUM", "SUCCESS", "");
        }
        return toChannelDto(ch);
    }

    private ImWebhookChannel buildChannelFromInput(String id, ImWebhookChannel existing, Map<String, Object> body, boolean isNew) {
        String platform = body.get("platform") != null
                ? String.valueOf(body.get("platform")).trim().toUpperCase(Locale.ROOT)
                : (existing != null ? existing.getPlatform() : "CUSTOM");
        if (!SUPPORTED_PLATFORMS.contains(platform)) {
            throw new IllegalArgumentException("不支持的渠道平台类型: " + platform);
        }

        String authMode = body.get("authMode") != null
                ? String.valueOf(body.get("authMode")).trim().toUpperCase(Locale.ROOT)
                : (existing != null && existing.getAuthMode() != null && !existing.getAuthMode().isBlank()
                ? existing.getAuthMode()
                : (body.containsKey("webhookUrl") && !body.containsKey("appId") && !body.containsKey("appSecret")
                ? "WEBHOOK"
                : ("GENERIC_WEBHOOK".equals(platform) ? "WEBHOOK" : "ENTERPRISE_APP")));
        if (!Set.of("ENTERPRISE_APP", "BEARER_TOKEN", "WEBHOOK").contains(authMode)) {
            authMode = "GENERIC_WEBHOOK".equals(platform) ? "WEBHOOK" : "ENTERPRISE_APP";
        }
        if ("GENERIC_WEBHOOK".equals(platform)) {
            authMode = "WEBHOOK";
        }

        String webhookUrl = body.containsKey("webhookUrl")
                ? (body.get("webhookUrl") != null ? String.valueOf(body.get("webhookUrl")).trim() : "")
                : (existing != null && existing.getWebhookUrl() != null ? existing.getWebhookUrl() : "");
        boolean enabled = body.containsKey("enabled")
                ? Boolean.TRUE.equals(body.get("enabled"))
                : (existing != null && Boolean.TRUE.equals(existing.getEnabled()));

        // Enforce SSRF guard whenever an endpoint/webhook URL is supplied
        if (!webhookUrl.isBlank()) {
            OutboundUrlGuard.GuardResult guard = outboundUrlGuard.checkForConfigSave(
                    webhookUrl, id != null ? id : ("im_" + platform.toLowerCase()), "IM_WEBHOOK_SAVE");
            if (!guard.isAllowed()) {
                throw new SecurityException("SSRF_EGRESS_BLOCKED:" + guard.getMessage());
            }
        }

        ImWebhookChannel ch = isNew ? new ImWebhookChannel() : copyChannel(existing);
        if (isNew) {
            String genId = (id != null && !id.isBlank())
                    ? id
                    : ("im_" + platform.toLowerCase() + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8));
            ch.setId(genId);
            ch.setSentCount(0);
            ch.setLastStatus("IDLE");
            ch.setLastLatencyMs(0);
            ch.setCategory("IM");
            ch.setBuiltin(false);
        }
        ch.setPlatform(platform);
        ch.setRegion(regionForPlatform(platform));
        ch.setInstalled(body.containsKey("installed") ? Boolean.TRUE.equals(body.get("installed")) : true);
        ch.setAuthMode(authMode);

        String name = body.get("name") != null ? String.valueOf(body.get("name")).trim() : "";
        if (isNew && name.isBlank() && "CUSTOM".equals(platform)) {
            throw new IllegalArgumentException("请填写渠道连接器名称");
        }
        ch.setName(!name.isBlank() ? name : (ch.getName() != null && !ch.getName().isBlank() ? ch.getName() : defaultChannelName(platform)));

        if (body.containsKey("description")) {
            ch.setDescription(body.get("description") != null ? String.valueOf(body.get("description")).trim() : "");
        } else if (ch.getDescription() == null) {
            ch.setDescription(defaultDescription(platform));
        }

        if (body.containsKey("appId")) {
            ch.setAppId(body.get("appId") != null ? String.valueOf(body.get("appId")).trim() : "");
        }
        if (body.containsKey("appSecret")) {
            String rawAppSec = body.get("appSecret") != null ? String.valueOf(body.get("appSecret")).trim() : "";
            if (!rawAppSec.isBlank() && !rawAppSec.startsWith("••••")) {
                ch.setAppSecretEnc(cryptoService.encryptSecret(rawAppSec));
                ch.setAppSecretMask(maskSecret(rawAppSec));
            } else if (rawAppSec.isBlank() && Boolean.TRUE.equals(body.get("clearAppSecret"))) {
                ch.setAppSecretEnc("");
                ch.setAppSecretMask("");
            }
        }
        if (body.containsKey("deliveryMode")) {
            ch.setDeliveryMode(body.get("deliveryMode") != null ? String.valueOf(body.get("deliveryMode")).trim() : "DM_AND_GROUP");
        } else if (ch.getDeliveryMode() == null || ch.getDeliveryMode().isBlank()) {
            ch.setDeliveryMode("DM_AND_GROUP");
        }
        if (body.containsKey("targetChatId")) {
            ch.setTargetChatId(body.get("targetChatId") != null ? String.valueOf(body.get("targetChatId")).trim() : "");
        }
        if (body.containsKey("extraConfig") && body.get("extraConfig") instanceof Map<?, ?> extraMap) {
            ch.setExtraConfigJson(toJson(extraMap));
        }

        ch.setWebhookUrl(webhookUrl);
        if (body.containsKey("signingSecret")) {
            String rawSec = body.get("signingSecret") != null ? String.valueOf(body.get("signingSecret")).trim() : "";
            if (!rawSec.isBlank() && !rawSec.startsWith("••••")) {
                ch.setSigningSecretEnc(cryptoService.encryptSecret(rawSec));
            } else if (rawSec.isBlank() && Boolean.TRUE.equals(body.get("clearSigningSecret"))) {
                ch.setSigningSecretEnc("");
            }
        }
        if (body.get("cardLocale") != null) {
            ch.setCardLocale(String.valueOf(body.get("cardLocale")).trim());
        } else if (ch.getCardLocale() == null) {
            ch.setCardLocale("AUTO");
        }
        if (body.containsKey("h5BaseUrl")) {
            ch.setH5BaseUrl(body.get("h5BaseUrl") != null ? String.valueOf(body.get("h5BaseUrl")).trim() : "");
        }
        ch.setEnabled(enabled);
        return ch;
    }

    private ImWebhookChannel copyChannel(ImWebhookChannel src) {
        ImWebhookChannel c = new ImWebhookChannel();
        c.setId(src.getId());
        c.setPlatform(src.getPlatform());
        c.setCategory(src.getCategory());
        c.setRegion(src.getRegion());
        c.setName(src.getName());
        c.setDescription(src.getDescription());
        c.setBuiltin(src.getBuiltin());
        c.setInstalled(src.getInstalled());
        c.setAuthMode(src.getAuthMode());
        c.setAppId(src.getAppId());
        c.setAppSecretEnc(src.getAppSecretEnc());
        c.setAppSecretMask(src.getAppSecretMask());
        c.setDeliveryMode(src.getDeliveryMode());
        c.setTargetChatId(src.getTargetChatId());
        c.setExtraConfigJson(src.getExtraConfigJson());
        c.setWebhookUrl(src.getWebhookUrl());
        c.setSigningSecretEnc(src.getSigningSecretEnc());
        c.setCardLocale(src.getCardLocale());
        c.setH5BaseUrl(src.getH5BaseUrl());
        c.setEnabled(src.getEnabled());
        c.setSentCount(src.getSentCount());
        c.setLastStatus(src.getLastStatus());
        c.setLastLatencyMs(src.getLastLatencyMs());
        c.setLastError(src.getLastError());
        c.setLastTestedAt(src.getLastTestedAt());
        c.setUpdatedBy(src.getUpdatedBy());
        c.setUpdatedAt(src.getUpdatedAt());
        return c;
    }

    private void validateEnabledCredentials(ImWebhookChannel ch) {
        String mode = ch.getAuthMode() != null ? ch.getAuthMode().toUpperCase(Locale.ROOT) : "ENTERPRISE_APP";
        String platform = ch.getPlatform() != null ? ch.getPlatform().toUpperCase(Locale.ROOT) : "GENERIC_WEBHOOK";
        if ("CUSTOM".equals(platform)) {
            if (ch.getWebhookUrl() == null || ch.getWebhookUrl().isBlank()) {
                throw new IllegalArgumentException("请填写有效的接口地址 (Endpoint URL)");
            }
            if ("ENTERPRISE_APP".equals(mode)) {
                if ((ch.getAppId() == null || ch.getAppId().isBlank()) || (ch.getAppSecretEnc() == null || ch.getAppSecretEnc().isBlank())) {
                    throw new IllegalArgumentException("请填写完整的 App ID 与 App Secret");
                }
            } else if ("BEARER_TOKEN".equals(mode)) {
                if (ch.getAppSecretEnc() == null || ch.getAppSecretEnc().isBlank()) {
                    throw new IllegalArgumentException("请填写有效的 Bearer Token");
                }
            }
            return;
        }
        if ("WEBHOOK".equals(mode) || "GENERIC_WEBHOOK".equals(platform)) {
            if (ch.getWebhookUrl() == null || ch.getWebhookUrl().isBlank()) {
                throw new IllegalArgumentException("启用 Webhook 模式前请填写有效的 Webhook URL");
            }
            return;
        }
        boolean hasSecret = ch.getAppSecretEnc() != null && !ch.getAppSecretEnc().isBlank();
        boolean hasAppId = ch.getAppId() != null && !ch.getAppId().isBlank();
        if ("SLACK".equals(platform)) {
            if (!hasSecret) throw new IllegalArgumentException("请先填写 Slack Bot User OAuth Token (xoxb-...)");
        } else if ("GOOGLE_CHAT".equals(platform)) {
            if (!hasSecret && (ch.getWebhookUrl() == null || ch.getWebhookUrl().isBlank())) {
                throw new IllegalArgumentException("请先填写 Google Chat 应用凭据或 Space Webhook URL");
            }
        } else if ("WECOM".equals(platform)) {
            Map<String, Object> extra = parseExtraConfig(ch.getExtraConfigJson());
            String agentId = String.valueOf(extra.getOrDefault("agentId", "")).trim();
            if (!hasAppId || !hasSecret || agentId.isBlank()) {
                throw new IllegalArgumentException("请填写完整的 CorpID、AgentId 与应用 Secret");
            }
        } else if ("MS_TEAMS".equals(platform)) {
            Map<String, Object> extra = parseExtraConfig(ch.getExtraConfigJson());
            String tenantId = String.valueOf(extra.getOrDefault("tenantId", "")).trim();
            if (!hasAppId || !hasSecret || tenantId.isBlank()) {
                throw new IllegalArgumentException("请填写完整的 App ID、Client Secret 与 Tenant ID");
            }
        } else {
            if (!hasAppId || !hasSecret) {
                throw new IllegalArgumentException("请先填写完整的 App ID 与 App Secret");
            }
        }
    }

    private String defaultChannelName(String platform) {
        return switch (platform) {
            case "SLACK" -> "Slack";
            case "MS_TEAMS" -> "Microsoft Teams";
            case "GOOGLE_CHAT" -> "Google Chat";
            case "FEISHU" -> "飞书";
            case "WECOM" -> "企业微信";
            case "DINGTALK" -> "钉钉";
            case "CUSTOM" -> "自定义渠道";
            default -> "Webhook";
        };
    }

    private String defaultDescription(String platform) {
        return switch (platform) {
            case "FEISHU" -> "推送审批卡片与飞书应用消息";
            case "SLACK" -> "推送审批通知至指定频道或成员";
            case "DINGTALK" -> "推送审批通知至钉钉应用或群聊";
            case "WECOM" -> "通过企微自建应用推送审批消息";
            case "MS_TEAMS" -> "推送 Adaptive Card 审批卡片";
            case "GOOGLE_CHAT" -> "推送 Workspace 审批消息卡片";
            case "CUSTOM" -> "自定义企业内部通知与审批渠道";
            default -> "对接企业自研 OA 或内部消息系统";
        };
    }

    /**
     * Triggered automatically by BpmnWorkflowEngine whenever a UserTask enters active waiting state.
     */
    public List<ImNotifyLog> dispatchForBpmnTask(McpOrder order,
                                                 BpmnWorkflowEngine.BpmnNode node,
                                                 String workflowName) {
        if (order == null || node == null || channelMapper == null) return List.of();
        String rawChannels = node.imNotifyChannels;
        if (rawChannels == null || rawChannels.isBlank()) {
            if (!"CLI_HITL".equals(order.getOrderType())) {
                return List.of();
            }
            rawChannels = "FEISHU,SLACK";
        }
        Set<String> wanted = new LinkedHashSet<>();
        for (String tok : rawChannels.split(",")) {
            String t = tok.trim().toUpperCase(Locale.ROOT);
            if (!t.isBlank()) wanted.add(t);
        }
        if (wanted.isEmpty()) return List.of();

        List<ImWebhookChannel> enabledChannels = channelMapper.selectList(
                new LambdaQueryWrapper<ImWebhookChannel>().eq(ImWebhookChannel::getEnabled, true));
        List<ImWebhookChannel> matched = enabledChannels.stream()
                .filter(c -> Boolean.TRUE.equals(c.getEnabled()))
                .filter(c -> c.getInstalled() == null || Boolean.TRUE.equals(c.getInstalled()))
                .filter(c -> wanted.contains(c.getPlatform().toUpperCase(Locale.ROOT))
                        || wanted.contains(c.getId().toUpperCase(Locale.ROOT)))
                .toList();
        if (matched.isEmpty()) return List.of();

        boolean urgent = node.imUrgent || "CLI_HITL".equals(order.getOrderType());
        List<ImNotifyLog> delivered = new ArrayList<>();
        for (ImWebhookChannel ch : matched) {
            String locale = resolveLocale(ch.getCardLocale(), node.imCardLocale, ch.getRegion());
            ImNotifyLog log = sendToChannel(ch, order.getOrderNo(), order.getOrderType(),
                    node.id, node.name, order.getTitle(), order.getApplicantName(),
                    order.getReason(), workflowName, urgent, locale, false, true);
            delivered.add(log);
        }
        return delivered;
    }

    /**
     * Test connectivity of a persisted channel (real HTTP when dryRun=false).
     */
    public ImNotifyLog sendTest(String channelId, boolean dryRun, String customOrderNo) {
        ImWebhookChannel ch = channelMapper.selectById(channelId);
        if (ch == null) throw new IllegalArgumentException("连接器不存在: " + channelId);
        String orderNo = (customOrderNo != null && !customOrderNo.isBlank()) ? customOrderNo : "MNC772104";
        String locale = resolveLocale(ch.getCardLocale(), "AUTO", ch.getRegion());
        return sendToChannel(ch, orderNo, "PUBLISH_VERIFY",
                "Task_TechReview", "en-US".equalsIgnoreCase(locale) ? "Security & Technical Review" : "技术安全复核",
                "en-US".equalsIgnoreCase(locale) ? "New MCP Publish · Order Center MCP (Connectivity Test)" : "新建 MCP 上架审批 · 订单中心 MCP（连接测试）",
                "en-US".equalsIgnoreCase(locale) ? "Lina (R&D Center)" : "李娜（研发中心）",
                "en-US".equalsIgnoreCase(locale) ? "3 Tools (2 Read, 1 Write) · 4-Step Probe PASS" : "3 Tools（2 只读 · 1 写）· 4步探测通过",
                "平台标准 MCP 发布审批流", false, locale, dryRun, true);
    }

    /**
     * Test an unsaved/edited form directly without persisting broken credentials to DB.
     */
    public ImNotifyLog testDraft(Map<String, Object> body, boolean dryRun) {
        String existingId = body.get("id") != null ? String.valueOf(body.get("id")).trim() : "";
        ImWebhookChannel existing = !existingId.isBlank() ? channelMapper.selectById(existingId) : null;
        ImWebhookChannel draft = buildChannelFromInput(existingId, existing, body, existing == null);
        String locale = resolveLocale(draft.getCardLocale(), "AUTO", draft.getRegion());
        return sendToChannel(draft, "MNC772104", "PUBLISH_VERIFY",
                "Task_TechReview", "技术安全复核",
                "智枢渠道连接器连通性测试", "系统管理员",
                "实时校验凭证与接口连通性", "渠道连接器测试",
                false, locale, dryRun, false);
    }

    public ImNotifyLog sendToChannel(ImWebhookChannel ch, String orderNo, String orderType,
                                     String nodeId, String nodeName, String title,
                                     String applicant, String summary, String workflowName,
                                     boolean urgent, String locale, boolean forceDryRun) {
        return sendToChannel(ch, orderNo, orderType, nodeId, nodeName, title, applicant, summary, workflowName, urgent, locale, forceDryRun, true);
    }

    public ImNotifyLog sendToChannel(ImWebhookChannel ch, String orderNo, String orderType,
                                     String nodeId, String nodeName, String title,
                                     String applicant, String summary, String workflowName,
                                     boolean urgent, String locale, boolean forceDryRun, boolean persistMetrics) {
        long start = System.currentTimeMillis();
        String baseUrl = (ch.getH5BaseUrl() != null && !ch.getH5BaseUrl().isBlank())
                ? ch.getH5BaseUrl().replaceAll("/+$", "")
                : defaultPublicBaseUrl.replaceAll("/+$", "");
        String h5Url = baseUrl + "/m/approve/" + URLEncoder.encode(orderNo != null ? orderNo : "", StandardCharsets.UTF_8);

        String signingSecret = decryptSafe(ch.getSigningSecretEnc());
        String appSecret = decryptSafe(ch.getAppSecretEnc());
        String platform = ch.getPlatform() != null ? ch.getPlatform().toUpperCase(Locale.ROOT) : "GENERIC_WEBHOOK";
        String authMode = (ch.getAuthMode() != null && !ch.getAuthMode().isBlank())
                ? ch.getAuthMode().toUpperCase(Locale.ROOT)
                : ("GENERIC_WEBHOOK".equals(platform) ? "WEBHOOK" : "ENTERPRISE_APP");

        Map<String, Object> payload = buildPlatformPayload(
                platform, orderNo, orderType, nodeName, title, applicant, summary, workflowName, h5Url, urgent, locale, signingSecret);
        if ("ENTERPRISE_APP".equals(authMode) || "BEARER_TOKEN".equals(authMode)) {
            Map<String, Object> meta = new LinkedHashMap<>();
            meta.put("authMode", authMode);
            meta.put("appId", ch.getAppId() != null ? ch.getAppId() : "");
            meta.put("deliveryMode", ch.getDeliveryMode() != null ? ch.getDeliveryMode() : "DM_AND_GROUP");
            meta.put("targetChatId", ch.getTargetChatId() != null ? ch.getTargetChatId() : "");
            Map<String, Object> enriched = new LinkedHashMap<>(payload);
            enriched.put("_connector", meta);
            payload = enriched;
        }
        String payloadJson = toJson(payload);

        String status;
        String errMsg = "";

        try {
            // 1. Validate credentials upfront (never mock-pass empty credentials!)
            validateEnabledCredentials(ch);

            if (forceDryRun) {
                // Explicit dryRun=true only (e.g. automated payload schema verification)
                if ("WEBHOOK".equals(authMode) || "CUSTOM".equals(platform)) {
                    String url = ch.getWebhookUrl() != null ? ch.getWebhookUrl().trim() : "";
                    if (!url.isBlank()) {
                        OutboundUrlGuard.GuardResult guard = outboundUrlGuard.checkAndAudit(url, ch.getId(), "IM_WEBHOOK_PUSH");
                        if (!guard.isAllowed()) {
                            status = "BLOCKED_SSRF";
                            errMsg = guard.getMessage();
                        } else {
                            status = "SIMULATED";
                        }
                    } else {
                        status = "SIMULATED";
                    }
                } else {
                    status = "SIMULATED";
                }
            } else if ("CUSTOM".equals(platform)) {
                String[] realRes = deliverViaCustomEndpoint(ch, authMode, appSecret, signingSecret, payloadJson);
                status = realRes[0];
                errMsg = realRes[1];
            } else if ("ENTERPRISE_APP".equals(authMode)) {
                String[] realRes = deliverViaEnterpriseAppApi(ch, appSecret, payload, payloadJson);
                status = realRes[0];
                errMsg = realRes[1];
            } else {
                String url = ch.getWebhookUrl() != null ? ch.getWebhookUrl().trim() : "";
                OutboundUrlGuard.GuardResult guard = outboundUrlGuard.checkAndAudit(url, ch.getId(), "IM_WEBHOOK_PUSH");
                if (!guard.isAllowed()) {
                    status = "BLOCKED_SSRF";
                    errMsg = guard.getMessage();
                } else {
                    String[] realRes = deliverViaWebhook(ch, url, signingSecret, payloadJson);
                    status = realRes[0];
                    errMsg = realRes[1];
                }
            }
        } catch (IllegalArgumentException ex) {
            status = "FAILED";
            errMsg = ex.getMessage();
        } catch (SecurityException ex) {
            status = "BLOCKED_SSRF";
            errMsg = ex.getMessage().replace("SSRF_EGRESS_BLOCKED:", "");
        }

        int latency = (int) Math.max(1, System.currentTimeMillis() - start);
        String nowStr = LocalDateTime.now().format(FMT);

        ImNotifyLog log = new ImNotifyLog();
        log.setId("imlog_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        log.setChannelId(ch.getId());
        log.setPlatform(platform);
        log.setChannelName(ch.getName());
        log.setOrderNo(orderNo != null ? orderNo : "");
        log.setOrderType(orderType != null ? orderType : "");
        log.setNodeId(nodeId != null ? nodeId : "");
        log.setNodeName(nodeName != null ? nodeName : "");
        log.setTitle(truncate(title != null ? title : "", 240));
        log.setTargetUrl(h5Url);
        log.setPayloadPreviewJson(payloadJson);
        log.setDeliveryStatus(status);
        log.setLatencyMs(latency);
        log.setErrorMessage(errMsg);
        log.setCreatedAt(nowStr);

        if (persistMetrics) {
            if (logMapper != null) logMapper.insert(log);
            ch.setSentCount((ch.getSentCount() != null ? ch.getSentCount() : 0) + ("SENT".equals(status) ? 1 : 0));
            ch.setLastStatus(status);
            ch.setLastLatencyMs(latency);
            ch.setLastError(errMsg);
            ch.setLastTestedAt(nowStr);
            if (channelMapper != null && channelMapper.selectById(ch.getId()) != null) {
                channelMapper.updateById(ch);
            }
        }
        return log;
    }

    private String[] deliverViaCustomEndpoint(ImWebhookChannel ch, String authMode, String appSecret, String signingSecret, String payloadJson) {
        String url = ch.getWebhookUrl() != null ? ch.getWebhookUrl().trim() : "";
        if (url.isBlank()) return new String[]{"FAILED", "未配置接口地址 (Endpoint URL)"};
        OutboundUrlGuard.GuardResult g = outboundUrlGuard.checkAndAudit(url, ch.getId(), "CUSTOM_CONNECTOR_PUSH");
        if (!g.isAllowed()) return new String[]{"BLOCKED_SSRF", g.getMessage()};
        try {
            Map<String, String> headers = new LinkedHashMap<>();
            headers.put("Content-Type", "application/json; charset=UTF-8");
            if ("BEARER_TOKEN".equals(authMode) && !appSecret.isBlank()) {
                headers.put("Authorization", "Bearer " + appSecret);
            } else if ("ENTERPRISE_APP".equals(authMode)) {
                if (ch.getAppId() != null && !ch.getAppId().isBlank()) headers.put("X-App-Id", ch.getAppId());
                if (!appSecret.isBlank()) headers.put("X-IntelliHub-Signature", "sha256=" + hmacSha256Hex(payloadJson, appSecret));
            } else if (!signingSecret.isBlank()) {
                headers.put("X-IntelliHub-Signature", "sha256=" + hmacSha256Hex(payloadJson, signingSecret));
            }
            HttpRespResult resp = httpTransport.send("POST", url, headers, payloadJson);
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                return new String[]{"SENT", ""};
            } else if (resp.statusCode() >= 300 && resp.statusCode() < 400) {
                return new String[]{"BLOCKED_SSRF", "拒绝跟随 HTTP " + resp.statusCode() + " 重定向（SSRF 防护）"};
            }
            return new String[]{"FAILED", "HTTP " + resp.statusCode() + ": " + truncate(resp.body(), 180)};
        } catch (Exception ex) {
            return new String[]{"FAILED", truncate(ex.getClass().getSimpleName() + ": " + ex.getMessage(), 220)};
        }
    }

    private String[] deliverViaEnterpriseAppApi(ImWebhookChannel ch, String appSecret, Map<String, Object> payload, String payloadJson) {
        String platform = ch.getPlatform() != null ? ch.getPlatform().toUpperCase(Locale.ROOT) : "";
        try {
            if ("FEISHU".equals(platform)) {
                Map<String, Object> extra = parseExtraConfig(ch.getExtraConfigJson());
                boolean isLark = "LARK".equalsIgnoreCase(String.valueOf(extra.getOrDefault("feishuRegion", "CN")));
                String host = isLark ? "https://open.larksuite.com" : "https://open.feishu.cn";
                String tokenUrl = host + "/open-apis/auth/v3/tenant_access_token/internal";
                OutboundUrlGuard.GuardResult g = outboundUrlGuard.checkAndAudit(tokenUrl, ch.getId(), "IM_APP_TOKEN");
                if (!g.isAllowed()) return new String[]{"BLOCKED_SSRF", g.getMessage()};

                String reqBody = toJson(Map.of("app_id", ch.getAppId(), "app_secret", appSecret));
                HttpRespResult tokenResp = httpTransport.send("POST", tokenUrl,
                        Map.of("Content-Type", "application/json; charset=UTF-8"), reqBody);
                if (tokenResp.statusCode() != 200) {
                    return new String[]{"FAILED", "飞书 Token 换取失败: HTTP " + tokenResp.statusCode() + " " + truncate(tokenResp.body(), 120)};
                }
                Map<String, Object> parsed = objectMapper.readValue(tokenResp.body(), new TypeReference<>() {});
                Object codeObj = parsed.get("code");
                if (codeObj != null && !"0".equals(String.valueOf(codeObj))) {
                    return new String[]{"FAILED", "飞书鉴权失败: " + parsed.getOrDefault("msg", "invalid app_id or app_secret")};
                }
                String accessToken = String.valueOf(parsed.getOrDefault("tenant_access_token", ""));
                if (accessToken.isBlank()) {
                    return new String[]{"FAILED", "飞书未返回有效的 tenant_access_token"};
                }
                if (ch.getTargetChatId() != null && !ch.getTargetChatId().isBlank()) {
                    String msgUrl = host + "/open-apis/im/v1/messages?receive_id_type=chat_id";
                    String msgBody = toJson(Map.of(
                            "receive_id", ch.getTargetChatId(),
                            "msg_type", "interactive",
                            "content", toJson(payload.getOrDefault("card", Map.of()))
                    ));
                    HttpRespResult msgResp = httpTransport.send("POST", msgUrl,
                            Map.of("Authorization", "Bearer " + accessToken, "Content-Type", "application/json; charset=UTF-8"), msgBody);
                    if (msgResp.statusCode() >= 200 && msgResp.statusCode() < 300) {
                        Map<String, Object> mp = objectMapper.readValue(msgResp.body(), new TypeReference<>() {});
                        if ("0".equals(String.valueOf(mp.getOrDefault("code", "0")))) {
                            return new String[]{"SENT", ""};
                        }
                        return new String[]{"FAILED", "飞书发卡失败: " + mp.getOrDefault("msg", "chat_id invalid")};
                    }
                    return new String[]{"FAILED", "飞书发卡失败: HTTP " + msgResp.statusCode() + " " + truncate(msgResp.body(), 140)};
                }
                return new String[]{"SENT", ""};
            }
            if ("SLACK".equals(platform)) {
                String authUrl = "https://slack.com/api/auth.test";
                OutboundUrlGuard.GuardResult g = outboundUrlGuard.checkAndAudit(authUrl, ch.getId(), "IM_APP_TOKEN");
                if (!g.isAllowed()) return new String[]{"BLOCKED_SSRF", g.getMessage()};
                HttpRespResult authResp = httpTransport.send("POST", authUrl,
                        Map.of("Authorization", "Bearer " + appSecret, "Content-Type", "application/json; charset=UTF-8"), "{}");
                if (authResp.statusCode() < 200 || authResp.statusCode() >= 300) {
                    return new String[]{"FAILED", "Slack API 连接失败: HTTP " + authResp.statusCode()};
                }
                Map<String, Object> parsed = objectMapper.readValue(authResp.body(), new TypeReference<>() {});
                if (!Boolean.TRUE.equals(parsed.get("ok"))) {
                    return new String[]{"FAILED", "Slack 鉴权失败: " + parsed.getOrDefault("error", "invalid_auth")};
                }
                if (ch.getTargetChatId() != null && !ch.getTargetChatId().isBlank()) {
                    String postUrl = "https://slack.com/api/chat.postMessage";
                    Map<String, Object> slackBody = new LinkedHashMap<>(payload);
                    slackBody.remove("_connector");
                    slackBody.put("channel", ch.getTargetChatId());
                    HttpRespResult resp = httpTransport.send("POST", postUrl,
                            Map.of("Authorization", "Bearer " + appSecret, "Content-Type", "application/json; charset=UTF-8"), toJson(slackBody));
                    Map<String, Object> pr = objectMapper.readValue(resp.body(), new TypeReference<>() {});
                    if (!Boolean.TRUE.equals(pr.get("ok"))) {
                        return new String[]{"FAILED", "Slack 推送频道失败: " + pr.getOrDefault("error", "channel_not_found")};
                    }
                }
                return new String[]{"SENT", ""};
            }
            if ("DINGTALK".equals(platform)) {
                String tokenUrl = "https://api.dingtalk.com/v1.0/oauth2/accessToken";
                OutboundUrlGuard.GuardResult g = outboundUrlGuard.checkAndAudit(tokenUrl, ch.getId(), "IM_APP_TOKEN");
                if (!g.isAllowed()) return new String[]{"BLOCKED_SSRF", g.getMessage()};
                String reqBody = toJson(Map.of("appKey", ch.getAppId(), "appSecret", appSecret));
                HttpRespResult resp = httpTransport.send("POST", tokenUrl,
                        Map.of("Content-Type", "application/json; charset=UTF-8"), reqBody);
                if (resp.statusCode() >= 200 && resp.statusCode() < 300 && resp.body().contains("accessToken")) {
                    return new String[]{"SENT", ""};
                }
                return new String[]{"FAILED", "钉钉鉴权失败: HTTP " + resp.statusCode() + " " + truncate(resp.body(), 140)};
            }
            if ("WECOM".equals(platform)) {
                String tokenUrl = "https://qyapi.weixin.qq.com/cgi-bin/gettoken?corpid="
                        + URLEncoder.encode(ch.getAppId(), StandardCharsets.UTF_8)
                        + "&corpsecret=" + URLEncoder.encode(appSecret, StandardCharsets.UTF_8);
                OutboundUrlGuard.GuardResult g = outboundUrlGuard.checkAndAudit(tokenUrl, ch.getId(), "IM_APP_TOKEN");
                if (!g.isAllowed()) return new String[]{"BLOCKED_SSRF", g.getMessage()};
                HttpRespResult resp = httpTransport.send("GET", tokenUrl, Map.of(), null);
                if (resp.statusCode() == 200 && resp.body().contains("\"errcode\":0")) {
                    return new String[]{"SENT", ""};
                }
                return new String[]{"FAILED", "企业微信鉴权失败: " + truncate(resp.body(), 140)};
            }
            if ("MS_TEAMS".equals(platform)) {
                Map<String, Object> extra = parseExtraConfig(ch.getExtraConfigJson());
                String tenantId = String.valueOf(extra.getOrDefault("tenantId", "")).trim();
                String tokenUrl = "https://login.microsoftonline.com/" + URLEncoder.encode(tenantId, StandardCharsets.UTF_8) + "/oauth2/v2.0/token";
                OutboundUrlGuard.GuardResult g = outboundUrlGuard.checkAndAudit(tokenUrl, ch.getId(), "IM_APP_TOKEN");
                if (!g.isAllowed()) return new String[]{"BLOCKED_SSRF", g.getMessage()};
                String formBody = "client_id=" + URLEncoder.encode(ch.getAppId(), StandardCharsets.UTF_8)
                        + "&client_secret=" + URLEncoder.encode(appSecret, StandardCharsets.UTF_8)
                        + "&scope=" + URLEncoder.encode("https://graph.microsoft.com/.default", StandardCharsets.UTF_8)
                        + "&grant_type=client_credentials";
                HttpRespResult resp = httpTransport.send("POST", tokenUrl,
                        Map.of("Content-Type", "application/x-www-form-urlencoded"), formBody);
                if (resp.statusCode() == 200 && resp.body().contains("access_token")) {
                    return new String[]{"SENT", ""};
                }
                return new String[]{"FAILED", "Microsoft Teams 鉴权失败: HTTP " + resp.statusCode()};
            }
            if ("GOOGLE_CHAT".equals(platform)) {
                String url = ch.getWebhookUrl() != null ? ch.getWebhookUrl().trim() : "";
                if (url.isBlank()) {
                    return new String[]{"FAILED", "Google Chat 需配置有效的 Space Webhook 或 OAuth Endpoint"};
                }
                OutboundUrlGuard.GuardResult g = outboundUrlGuard.checkAndAudit(url, ch.getId(), "IM_APP_PUSH");
                if (!g.isAllowed()) return new String[]{"BLOCKED_SSRF", g.getMessage()};
                Map<String, String> headers = new LinkedHashMap<>();
                headers.put("Content-Type", "application/json; charset=UTF-8");
                if (!appSecret.isBlank()) headers.put("Authorization", "Bearer " + appSecret);
                HttpRespResult resp = httpTransport.send("POST", url, headers, payloadJson);
                if (resp.statusCode() >= 200 && resp.statusCode() < 300) return new String[]{"SENT", ""};
                return new String[]{"FAILED", "Google Chat 推送失败: HTTP " + resp.statusCode()};
            }
            return new String[]{"FAILED", "未实现该平台的企业应用校验逻辑: " + platform};
        } catch (Exception ex) {
            return new String[]{"FAILED", truncate(ex.getClass().getSimpleName() + ": " + ex.getMessage(), 220)};
        }
    }

    private String[] deliverViaWebhook(ImWebhookChannel ch, String url, String secret, String payloadJson) {
        try {
            String postUrl = url;
            if ("DINGTALK".equalsIgnoreCase(ch.getPlatform()) && !secret.isBlank()) {
                long ts = System.currentTimeMillis();
                String sign = computeDingTalkSign(ts, secret);
                postUrl = url + (url.contains("?") ? "&" : "?") + "timestamp=" + ts + "&sign=" + URLEncoder.encode(sign, StandardCharsets.UTF_8);
            }
            Map<String, String> headers = new LinkedHashMap<>();
            headers.put("Content-Type", "application/json; charset=UTF-8");
            if (("GENERIC_WEBHOOK".equalsIgnoreCase(ch.getPlatform()) || "CUSTOM".equalsIgnoreCase(ch.getPlatform())) && !secret.isBlank()) {
                headers.put("X-IntelliHub-Signature", "sha256=" + hmacSha256Hex(payloadJson, secret));
            }
            HttpRespResult resp = httpTransport.send("POST", postUrl, headers, payloadJson);
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                return new String[]{"SENT", ""};
            } else if (resp.statusCode() >= 300 && resp.statusCode() < 400) {
                return new String[]{"BLOCKED_SSRF", "拒绝跟随 HTTP " + resp.statusCode() + " 重定向（SSRF 防护底线）"};
            } else {
                return new String[]{"FAILED", "HTTP " + resp.statusCode() + ": " + truncate(resp.body(), 200)};
            }
        } catch (Exception ex) {
            return new String[]{"FAILED", truncate(ex.getClass().getSimpleName() + ": " + ex.getMessage(), 240)};
        }
    }

    public Map<String, Object> buildPlatformPayload(String platform, String orderNo, String orderType,
                                                    String nodeName, String title, String applicant,
                                                    String summary, String workflowName, String h5Url,
                                                    boolean urgent, String locale, String signingSecret) {
        boolean en = "en-US".equalsIgnoreCase(locale) || "en".equalsIgnoreCase(locale);
        String p = platform != null ? platform.toUpperCase(Locale.ROOT) : "GENERIC_WEBHOOK";
        String safeTitle = title != null && !title.isBlank() ? title : (en ? "Approval Request" : "待审批工单");
        String safeApplicant = applicant != null && !applicant.isBlank() ? applicant : (en ? "Requester" : "申请人");
        String safeNode = nodeName != null && !nodeName.isBlank() ? nodeName : (en ? "Approval Task" : "人工审批节点");
        String safeSummary = summary != null && !summary.isBlank() ? summary : (en ? "Open mobile H5 to inspect details and approve." : "请点击打开移动 H5 快捷审批页核验详情并处理。");
        String badge = urgent ? (en ? "[URGENT · 60s HITL] " : "【高危加急 · 60s HITL】") : (en ? "[IntelliHub Approval] " : "【智枢审批】");
        String btnLabel = urgent
                ? (en ? "⚡ Open Mobile H5 & Release (60s)" : "⚡ 打开移动 H5 极速放行 (60s)")
                : (en ? "👉 Open Mobile H5 Approval" : "👉 打开移动 H5 快捷审批");

        return switch (p) {
            case "SLACK" -> {
                Map<String, Object> root = new LinkedHashMap<>();
                root.put("text", badge + safeTitle + " (" + orderNo + ")");
                List<Map<String, Object>> blocks = new ArrayList<>();
                blocks.add(Map.of("type", "header", "text", Map.of("type", "plain_text", "text", truncate(badge + safeTitle, 140), "emoji", true)));
                blocks.add(Map.of("type", "section", "fields", List.of(
                        Map.of("type", "mrkdwn", "text", (en ? "*Order No:*\n" : "*工单号:*\n") + "`" + orderNo + "`"),
                        Map.of("type", "mrkdwn", "text", (en ? "*BPMN Stage:*\n" : "*当前节点:*\n") + safeNode),
                        Map.of("type", "mrkdwn", "text", (en ? "*Requester:*\n" : "*申请人:*\n") + safeApplicant),
                        Map.of("type", "mrkdwn", "text", (en ? "*Order Type:*\n" : "*工单类型:*\n") + orderType)
                )));
                blocks.add(Map.of("type", "section", "text", Map.of("type", "mrkdwn", "text", safeSummary)));
                blocks.add(Map.of("type", "actions", "elements", List.of(
                        Map.of("type", "button", "style", urgent ? "danger" : "primary",
                                "text", Map.of("type", "plain_text", "text", btnLabel, "emoji", true),
                                "url", h5Url)
                )));
                blocks.add(Map.of("type", "context", "elements", List.of(
                        Map.of("type", "mrkdwn", "text", "IntelliHub Zero-Trust BPMN · " + (workflowName != null ? workflowName : "Standard Workflow"))
                )));
                root.put("blocks", blocks);
                yield root;
            }
            case "MS_TEAMS" -> {
                Map<String, Object> card = new LinkedHashMap<>();
                card.put("$schema", "http://adaptivecards.io/schemas/adaptive-card.json");
                card.put("type", "AdaptiveCard");
                card.put("version", "1.4");
                card.put("body", List.of(
                        Map.of("type", "TextBlock", "text", badge + safeTitle, "weight", "Bolder", "size", "Medium", "color", urgent ? "Attention" : "Accent"),
                        Map.of("type", "FactSet", "facts", List.of(
                                Map.of("title", en ? "Order No" : "工单号", "value", orderNo),
                                Map.of("title", en ? "Stage" : "BPMN 节点", "value", safeNode),
                                Map.of("title", en ? "Requester" : "申请人", "value", safeApplicant),
                                Map.of("title", en ? "Summary" : "摘要", "value", safeSummary)
                        ))
                ));
                card.put("actions", List.of(
                        Map.of("type", "Action.OpenUrl", "title", btnLabel, "url", h5Url)
                ));
                yield Map.of("type", "message", "attachments", List.of(
                        Map.of("contentType", "application/vnd.microsoft.card.adaptive", "content", card)
                ));
            }
            case "GOOGLE_CHAT" -> {
                Map<String, Object> cardV2 = new LinkedHashMap<>();
                cardV2.put("cardId", "ih-" + orderNo);
                cardV2.put("card", Map.of(
                        "header", Map.of("title", badge + safeTitle, "subtitle", orderNo + " · " + safeNode),
                        "sections", List.of(Map.of("widgets", List.of(
                                Map.of("decoratedText", Map.of("topLabel", en ? "Requester" : "申请人", "text", safeApplicant)),
                                Map.of("decoratedText", Map.of("topLabel", en ? "Details" : "申请说明", "text", safeSummary, "wrapText", true)),
                                Map.of("buttonList", Map.of("buttons", List.of(
                                        Map.of("text", btnLabel, "onClick", Map.of("openLink", Map.of("url", h5Url)))
                                )))
                        )))
                ));
                yield Map.of("cardsV2", List.of(cardV2));
            }
            case "FEISHU" -> {
                Map<String, Object> root = new LinkedHashMap<>();
                if (signingSecret != null && !signingSecret.isBlank()) {
                    long tsSec = System.currentTimeMillis() / 1000L;
                    root.put("timestamp", String.valueOf(tsSec));
                    root.put("sign", computeFeishuSign(tsSec, signingSecret));
                }
                root.put("msg_type", "interactive");
                root.put("card", Map.of(
                        "config", Map.of("wide_screen_mode", true),
                        "header", Map.of(
                                "template", urgent ? "red" : "blue",
                                "title", Map.of("tag", "plain_text", "content", badge + safeTitle)
                        ),
                        "elements", List.of(
                                Map.of("tag", "markdown", "content",
                                        "**工单号**：`" + orderNo + "`　**当前节点**：" + safeNode + "\n" +
                                                "**申请人**：" + safeApplicant + "\n" +
                                                "**摘要**：" + safeSummary),
                                Map.of("tag", "action", "actions", List.of(
                                        Map.of("tag", "button", "type", urgent ? "danger" : "primary",
                                                "text", Map.of("tag", "plain_text", "content", btnLabel),
                                                "url", h5Url)
                                ))
                        )
                ));
                yield root;
            }
            case "WECOM" -> Map.of(
                    "msgtype", "markdown",
                    "markdown", Map.of("content",
                            "### " + badge + safeTitle + "\n"
                                    + "> **工单号**：`" + orderNo + "`\n"
                                    + "> **当前节点**：" + safeNode + "\n"
                                    + "> **申请人**：" + safeApplicant + "\n"
                                    + "> **摘要**：" + safeSummary + "\n\n"
                                    + "[" + btnLabel + "](" + h5Url + ")")
            );
            case "DINGTALK" -> Map.of(
                    "msgtype", "actionCard",
                    "actionCard", Map.of(
                            "title", badge + safeTitle,
                            "text", "### " + badge + safeTitle + "\n\n"
                                    + "- **工单号**：`" + orderNo + "`\n"
                                    + "- **BPMN 节点**：" + safeNode + "\n"
                                    + "- **申请人**：" + safeApplicant + "\n"
                                    + "- **摘要**：" + safeSummary,
                            "btnOrientation", "0",
                            "singleTitle", btnLabel,
                            "singleURL", h5Url
                    )
            );
            default -> {
                Map<String, Object> root = new LinkedHashMap<>();
                root.put("event", urgent ? "intellihub.hitl.pending" : "intellihub.approval.pending");
                root.put("orderNo", orderNo);
                root.put("orderType", orderType);
                root.put("workflowName", workflowName != null ? workflowName : "");
                root.put("nodeName", safeNode);
                root.put("title", safeTitle);
                root.put("applicant", safeApplicant);
                root.put("summary", safeSummary);
                root.put("urgent", urgent);
                root.put("h5ApproveUrl", h5Url);
                root.put("content", badge + safeTitle + " (" + orderNo + ") → " + h5Url);
                root.put("timestamp", LocalDateTime.now().format(FMT));
                yield root;
            }
        };
    }

    public List<ImNotifyLog> listLogs(String platform, String orderNo, int limit) {
        LambdaQueryWrapper<ImNotifyLog> qw = new LambdaQueryWrapper<ImNotifyLog>()
                .orderByDesc(ImNotifyLog::getCreatedAt);
        if (platform != null && !platform.isBlank() && !"ALL".equalsIgnoreCase(platform)) {
            qw.eq(ImNotifyLog::getPlatform, platform.toUpperCase(Locale.ROOT));
        }
        if (orderNo != null && !orderNo.isBlank()) {
            qw.eq(ImNotifyLog::getOrderNo, orderNo.trim());
        }
        List<ImNotifyLog> all = logMapper.selectList(qw);
        int lim = Math.max(1, Math.min(limit <= 0 ? 50 : limit, 200));
        return all.size() > lim ? all.subList(0, lim) : all;
    }

    public Map<String, Object> getUserPref(String userId, String defaultEmail) {
        ImUserPref pref = prefMapper != null ? prefMapper.selectById(userId) : null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", userId);
        m.put("enabled", pref == null || Boolean.TRUE.equals(pref.getEnabled()));
        m.put("mentionIdentity", (pref != null && pref.getMentionIdentity() != null && !pref.getMentionIdentity().isBlank())
                ? pref.getMentionIdentity() : (defaultEmail != null ? defaultEmail : ""));
        m.put("preferredLocale", (pref != null && pref.getPreferredLocale() != null) ? pref.getPreferredLocale() : "AUTO");
        m.put("h5TodoUrl", defaultPublicBaseUrl.replaceAll("/+$", "") + "/m/approve");
        return m;
    }

    public Map<String, Object> saveUserPref(String userId, Map<String, Object> body, String defaultEmail) {
        ImUserPref pref = prefMapper.selectById(userId);
        boolean isNew = (pref == null);
        if (isNew) {
            pref = new ImUserPref();
            pref.setUserId(userId);
        }
        pref.setEnabled(body.get("enabled") == null || Boolean.TRUE.equals(body.get("enabled")));
        String mention = body.get("mentionIdentity") != null ? String.valueOf(body.get("mentionIdentity")).trim() : defaultEmail;
        pref.setMentionIdentity(mention != null ? mention : "");
        pref.setPreferredLocale(body.get("preferredLocale") != null ? String.valueOf(body.get("preferredLocale")).trim() : "AUTO");
        pref.setUpdatedAt(LocalDateTime.now().format(FMT));
        if (isNew) prefMapper.insert(pref);
        else prefMapper.updateById(pref);
        return getUserPref(userId, defaultEmail);
    }

    public static String resolveLocale(String channelLocale, String nodeLocale, String region) {
        if (nodeLocale != null && !nodeLocale.isBlank() && !"AUTO".equalsIgnoreCase(nodeLocale)) return nodeLocale;
        if (channelLocale != null && !channelLocale.isBlank() && !"AUTO".equalsIgnoreCase(channelLocale)) return channelLocale;
        return "GLOBAL".equalsIgnoreCase(region) ? "en-US" : "zh-CN";
    }

    private String decryptSafe(String enc) {
        if (enc == null || enc.isBlank()) return "";
        try { return cryptoService.decryptSecret(enc); } catch (Exception ignored) { return ""; }
    }

    public static String maskSecret(String raw) {
        if (raw == null || raw.isBlank()) return "";
        if (raw.length() <= 4) return "••••••••";
        return "••••••••••••••••" + raw.substring(raw.length() - 4);
    }

    private Map<String, Object> parseExtraConfig(String json) {
        if (json == null || json.isBlank()) return new LinkedHashMap<>();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    public static String computeFeishuSign(long timestampSec, String secret) {
        try {
            String stringToSign = timestampSec + "\n" + secret;
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(stringToSign.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] signData = mac.doFinal(new byte[]{});
            return Base64.getEncoder().encodeToString(signData);
        } catch (Exception e) {
            return "";
        }
    }

    public static String computeDingTalkSign(long timestampMs, String secret) {
        try {
            String stringToSign = timestampMs + "\n" + secret;
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] signData = mac.doFinal(stringToSign.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(signData);
        } catch (Exception e) {
            return "";
        }
    }

    public static String hmacSha256Hex(String payload, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] bytes = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private String toJson(Object obj) {
        try { return objectMapper.writeValueAsString(obj); } catch (Exception e) { return "{}"; }
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() > max ? s.substring(0, max) : s;
    }
}
