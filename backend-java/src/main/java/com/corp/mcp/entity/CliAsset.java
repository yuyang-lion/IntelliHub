package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("cli_asset")
public class CliAsset {
    @TableId
    private String cliCode;
    private String commandName;
    private String nameCn;
    private String orgName;
    private String categoryId;
    private String categoryName;
    private String sourceOrigin;
    private String installType;
    private String execMode;
    private String version;
    private String activeVersion;
    private String draftVersion;
    private String minSupportedVersion;
    private String upgradePolicy;
    private String recalledVersionsJson;
    private String status;
    private String marketStatus;
    private String iconText;
    private String iconBg;
    private String iconColor;
    private String summary;
    private String installMatrixJson;
    private String linkedSkillCode;
    private String linkedMcpCode;
    private String securityScanJson;
    private Integer installs;
    private Integer stars;
    private String createdBy;
    private String updatedBy;
    private String createdAt;
    private String updatedAt;
    private String publishedAt;

    public String getCliCode() { return cliCode; }
    public void setCliCode(String cliCode) { this.cliCode = cliCode; }
    public String getCommandName() { return commandName; }
    public void setCommandName(String commandName) { this.commandName = commandName; }
    public String getNameCn() { return nameCn; }
    public void setNameCn(String nameCn) { this.nameCn = nameCn; }
    public String getOrgName() { return orgName; }
    public void setOrgName(String orgName) { this.orgName = orgName; }
    public String getCategoryId() { return categoryId; }
    public void setCategoryId(String categoryId) { this.categoryId = categoryId; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    public String getSourceOrigin() { return sourceOrigin; }
    public void setSourceOrigin(String sourceOrigin) { this.sourceOrigin = sourceOrigin; }
    public String getInstallType() { return installType; }
    public void setInstallType(String installType) { this.installType = installType; }
    public String getExecMode() { return execMode; }
    public void setExecMode(String execMode) { this.execMode = execMode; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getActiveVersion() { return activeVersion; }
    public void setActiveVersion(String activeVersion) { this.activeVersion = activeVersion; }
    public String getDraftVersion() { return draftVersion; }
    public void setDraftVersion(String draftVersion) { this.draftVersion = draftVersion; }
    public String getMinSupportedVersion() { return minSupportedVersion; }
    public void setMinSupportedVersion(String minSupportedVersion) { this.minSupportedVersion = minSupportedVersion; }
    public String getUpgradePolicy() { return upgradePolicy; }
    public void setUpgradePolicy(String upgradePolicy) { this.upgradePolicy = upgradePolicy; }
    public String getRecalledVersionsJson() { return recalledVersionsJson; }
    public void setRecalledVersionsJson(String recalledVersionsJson) { this.recalledVersionsJson = recalledVersionsJson; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getMarketStatus() { return marketStatus; }
    public void setMarketStatus(String marketStatus) { this.marketStatus = marketStatus; }
    public String getIconText() { return iconText; }
    public void setIconText(String iconText) { this.iconText = iconText; }
    public String getIconBg() { return iconBg; }
    public void setIconBg(String iconBg) { this.iconBg = iconBg; }
    public String getIconColor() { return iconColor; }
    public void setIconColor(String iconColor) { this.iconColor = iconColor; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public String getInstallMatrixJson() { return installMatrixJson; }
    public void setInstallMatrixJson(String installMatrixJson) { this.installMatrixJson = installMatrixJson; }
    public String getLinkedSkillCode() { return linkedSkillCode; }
    public void setLinkedSkillCode(String linkedSkillCode) { this.linkedSkillCode = linkedSkillCode; }
    public String getLinkedMcpCode() { return linkedMcpCode; }
    public void setLinkedMcpCode(String linkedMcpCode) { this.linkedMcpCode = linkedMcpCode; }
    public String getSecurityScanJson() { return securityScanJson; }
    public void setSecurityScanJson(String securityScanJson) { this.securityScanJson = securityScanJson; }
    public Integer getInstalls() { return installs; }
    public void setInstalls(Integer installs) { this.installs = installs; }
    public Integer getStars() { return stars; }
    public void setStars(Integer stars) { this.stars = stars; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public String getPublishedAt() { return publishedAt; }
    public void setPublishedAt(String publishedAt) { this.publishedAt = publishedAt; }
}
