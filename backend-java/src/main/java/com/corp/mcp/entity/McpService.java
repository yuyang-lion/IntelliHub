package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("mcp_service")
public class McpService {
    @TableId
    private String mcpCode;
    private String appCode;
    private String orgName;
    private String nameEn;
    private String nameCn;
    private String invokeMode;
    private String transportJson;
    private String authMode;
    private String identityMode;
    private String categoryId;
    private String categoryName;
    private String tagsJson;
    private Boolean featured;
    private String health;
    private String status;
    private String marketStatus;
    private Boolean trialEnabled;
    private Integer trialHours;
    private Integer trialQuota;
    private String endpoint;
    private Integer timeoutMs;
    private Integer maxQps;
    private String iconText;
    private String iconBg;
    private String iconColor;
    private String summary;
    private String usageMd;
    private String toolsJson;
    private String artifactJson;
    private String sourceType;
    private String wrapperConfigJson;
    private String version;
    private String activeVersion;
    private String draftVersion;
    private String createdAt;
    private String updatedAt;
    private String createdBy;
    private String updatedBy;
    private String publishedAt;

    public String getMcpCode() { return mcpCode; }
    public void setMcpCode(String mcpCode) { this.mcpCode = mcpCode; }
    public String getAppCode() { return appCode; }
    public void setAppCode(String appCode) { this.appCode = appCode; }
    public String getOrgName() { return orgName; }
    public void setOrgName(String orgName) { this.orgName = orgName; }
    public String getNameEn() { return nameEn; }
    public void setNameEn(String nameEn) { this.nameEn = nameEn; }
    public String getNameCn() { return nameCn; }
    public void setNameCn(String nameCn) { this.nameCn = nameCn; }
    public String getInvokeMode() { return invokeMode; }
    public void setInvokeMode(String invokeMode) { this.invokeMode = invokeMode; }
    public String getTransportJson() { return transportJson; }
    public void setTransportJson(String transportJson) { this.transportJson = transportJson; }
    public String getAuthMode() { return authMode; }
    public void setAuthMode(String authMode) { this.authMode = authMode; }
    public String getIdentityMode() { return identityMode; }
    public void setIdentityMode(String identityMode) { this.identityMode = identityMode; }
    public String getCategoryId() { return categoryId; }
    public void setCategoryId(String categoryId) { this.categoryId = categoryId; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    public String getTagsJson() { return tagsJson; }
    public void setTagsJson(String tagsJson) { this.tagsJson = tagsJson; }
    public Boolean getFeatured() { return featured; }
    public void setFeatured(Boolean featured) { this.featured = featured; }
    public String getHealth() { return health; }
    public void setHealth(String health) { this.health = health; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getMarketStatus() { return marketStatus; }
    public void setMarketStatus(String marketStatus) { this.marketStatus = marketStatus; }
    public Boolean getTrialEnabled() { return trialEnabled; }
    public void setTrialEnabled(Boolean trialEnabled) { this.trialEnabled = trialEnabled; }
    public Integer getTrialHours() { return trialHours; }
    public void setTrialHours(Integer trialHours) { this.trialHours = trialHours; }
    public Integer getTrialQuota() { return trialQuota; }
    public void setTrialQuota(Integer trialQuota) { this.trialQuota = trialQuota; }
    public String getEndpoint() { return endpoint; }
    public void setEndpoint(String endpoint) { this.endpoint = endpoint; }
    public Integer getTimeoutMs() { return timeoutMs; }
    public void setTimeoutMs(Integer timeoutMs) { this.timeoutMs = timeoutMs; }
    public Integer getMaxQps() { return maxQps; }
    public void setMaxQps(Integer maxQps) { this.maxQps = maxQps; }
    public String getIconText() { return iconText; }
    public void setIconText(String iconText) { this.iconText = iconText; }
    public String getIconBg() { return iconBg; }
    public void setIconBg(String iconBg) { this.iconBg = iconBg; }
    public String getIconColor() { return iconColor; }
    public void setIconColor(String iconColor) { this.iconColor = iconColor; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public String getUsageMd() { return usageMd; }
    public void setUsageMd(String usageMd) { this.usageMd = usageMd; }
    public String getToolsJson() { return toolsJson; }
    public void setToolsJson(String toolsJson) { this.toolsJson = toolsJson; }
    public String getArtifactJson() { return artifactJson; }
    public void setArtifactJson(String artifactJson) { this.artifactJson = artifactJson; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getWrapperConfigJson() { return wrapperConfigJson; }
    public void setWrapperConfigJson(String wrapperConfigJson) { this.wrapperConfigJson = wrapperConfigJson; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getActiveVersion() { return activeVersion; }
    public void setActiveVersion(String activeVersion) { this.activeVersion = activeVersion; }
    public String getDraftVersion() { return draftVersion; }
    public void setDraftVersion(String draftVersion) { this.draftVersion = draftVersion; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getPublishedAt() { return publishedAt; }
    public void setPublishedAt(String publishedAt) { this.publishedAt = publishedAt; }
}
