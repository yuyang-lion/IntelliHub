package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("im_webhook_channel")
public class ImWebhookChannel {
    @TableId
    private String id;
    private String platform;       // SLACK | MS_TEAMS | GOOGLE_CHAT | FEISHU | WECOM | DINGTALK | GENERIC_WEBHOOK | CUSTOM
    private String category;       // IM | REGISTRY | SIEM
    private String region;         // GLOBAL | DOMESTIC | GENERIC
    private String name;
    private String description;
    private Boolean builtin;
    private Boolean installed;
    private String authMode;       // ENTERPRISE_APP | BEARER_TOKEN | WEBHOOK
    private String appId;          // App ID / Client ID / CorpID / Bot Name
    private String appSecretEnc;   // AES-256-GCM encrypted App Secret / Bot Token / Client Secret
    private String appSecretMask;  // Display-only masked suffix e.g. ••••••••9K2m
    private String deliveryMode;   // DM_AND_GROUP | DM_ONLY | GROUP_ONLY
    private String targetChatId;   // Default group/channel ID e.g. oc_9e8a...3f1 or #ai-security-approvals
    private String extraConfigJson;// Optional platform JSON (agentId, tenantId, feishuRegion, etc.)
    private String webhookUrl;
    private String signingSecretEnc;
    private String cardLocale;     // AUTO | zh-CN | en-US | ja-JP | ko-KR | de-DE | ru-RU
    private String h5BaseUrl;
    private Boolean enabled;
    private Integer sentCount;
    private String lastStatus;     // IDLE | SENT | SIMULATED | BLOCKED_SSRF | FAILED
    private Integer lastLatencyMs;
    private String lastError;
    private String lastTestedAt;
    private String updatedBy;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getPlatform() { return platform; }
    public void setPlatform(String platform) { this.platform = platform; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Boolean getBuiltin() { return builtin; }
    public void setBuiltin(Boolean builtin) { this.builtin = builtin; }
    public Boolean getInstalled() { return installed; }
    public void setInstalled(Boolean installed) { this.installed = installed; }
    public String getAuthMode() { return authMode; }
    public void setAuthMode(String authMode) { this.authMode = authMode; }
    public String getAppId() { return appId; }
    public void setAppId(String appId) { this.appId = appId; }
    public String getAppSecretEnc() { return appSecretEnc; }
    public void setAppSecretEnc(String appSecretEnc) { this.appSecretEnc = appSecretEnc; }
    public String getAppSecretMask() { return appSecretMask; }
    public void setAppSecretMask(String appSecretMask) { this.appSecretMask = appSecretMask; }
    public String getDeliveryMode() { return deliveryMode; }
    public void setDeliveryMode(String deliveryMode) { this.deliveryMode = deliveryMode; }
    public String getTargetChatId() { return targetChatId; }
    public void setTargetChatId(String targetChatId) { this.targetChatId = targetChatId; }
    public String getExtraConfigJson() { return extraConfigJson; }
    public void setExtraConfigJson(String extraConfigJson) { this.extraConfigJson = extraConfigJson; }
    public String getWebhookUrl() { return webhookUrl; }
    public void setWebhookUrl(String webhookUrl) { this.webhookUrl = webhookUrl; }
    public String getSigningSecretEnc() { return signingSecretEnc; }
    public void setSigningSecretEnc(String signingSecretEnc) { this.signingSecretEnc = signingSecretEnc; }
    public String getCardLocale() { return cardLocale; }
    public void setCardLocale(String cardLocale) { this.cardLocale = cardLocale; }
    public String getH5BaseUrl() { return h5BaseUrl; }
    public void setH5BaseUrl(String h5BaseUrl) { this.h5BaseUrl = h5BaseUrl; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public Integer getSentCount() { return sentCount; }
    public void setSentCount(Integer sentCount) { this.sentCount = sentCount; }
    public String getLastStatus() { return lastStatus; }
    public void setLastStatus(String lastStatus) { this.lastStatus = lastStatus; }
    public Integer getLastLatencyMs() { return lastLatencyMs; }
    public void setLastLatencyMs(Integer lastLatencyMs) { this.lastLatencyMs = lastLatencyMs; }
    public String getLastError() { return lastError; }
    public void setLastError(String lastError) { this.lastError = lastError; }
    public String getLastTestedAt() { return lastTestedAt; }
    public void setLastTestedAt(String lastTestedAt) { this.lastTestedAt = lastTestedAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
