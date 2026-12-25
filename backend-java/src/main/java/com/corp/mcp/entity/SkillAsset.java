package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("skill_asset")
public class SkillAsset {
    @TableId
    private String skillCode;
    private String slug;
    private String nameCn;
    private String orgName;
    private String author;
    private String categoryId;
    private String categoryName;
    private String version;
    private String activeVersion;
    private String draftVersion;
    private String license;
    private Boolean official;
    private Boolean featured;
    private String status;
    private String marketStatus;
    private Integer installs;
    private Integer stars;
    private String iconText;
    private String iconBg;
    private String iconColor;
    private String summary;
    private String triggerDesc;
    private String tagsJson;
    private String compatibleAgentsJson;
    private String boundMcpsJson;
    private String securityScanJson;
    private String versionsJson;
    private String filesJson;
    private String createdAt;
    private String updatedAt;
    private String createdBy;
    private String updatedBy;
    private String publishedAt;

    public String getSkillCode() { return skillCode; }
    public void setSkillCode(String skillCode) { this.skillCode = skillCode; }
    public String getSlug() { return slug; }
    public void setSlug(String slug) { this.slug = slug; }
    public String getNameCn() { return nameCn; }
    public void setNameCn(String nameCn) { this.nameCn = nameCn; }
    public String getOrgName() { return orgName; }
    public void setOrgName(String orgName) { this.orgName = orgName; }
    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }
    public String getCategoryId() { return categoryId; }
    public void setCategoryId(String categoryId) { this.categoryId = categoryId; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getActiveVersion() { return activeVersion; }
    public void setActiveVersion(String activeVersion) { this.activeVersion = activeVersion; }
    public String getDraftVersion() { return draftVersion; }
    public void setDraftVersion(String draftVersion) { this.draftVersion = draftVersion; }
    public String getLicense() { return license; }
    public void setLicense(String license) { this.license = license; }
    public Boolean getOfficial() { return official; }
    public void setOfficial(Boolean official) { this.official = official; }
    public Boolean getFeatured() { return featured; }
    public void setFeatured(Boolean featured) { this.featured = featured; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getMarketStatus() { return marketStatus; }
    public void setMarketStatus(String marketStatus) { this.marketStatus = marketStatus; }
    public Integer getInstalls() { return installs; }
    public void setInstalls(Integer installs) { this.installs = installs; }
    public Integer getStars() { return stars; }
    public void setStars(Integer stars) { this.stars = stars; }
    public String getIconText() { return iconText; }
    public void setIconText(String iconText) { this.iconText = iconText; }
    public String getIconBg() { return iconBg; }
    public void setIconBg(String iconBg) { this.iconBg = iconBg; }
    public String getIconColor() { return iconColor; }
    public void setIconColor(String iconColor) { this.iconColor = iconColor; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public String getTriggerDesc() { return triggerDesc; }
    public void setTriggerDesc(String triggerDesc) { this.triggerDesc = triggerDesc; }
    public String getTagsJson() { return tagsJson; }
    public void setTagsJson(String tagsJson) { this.tagsJson = tagsJson; }
    public String getCompatibleAgentsJson() { return compatibleAgentsJson; }
    public void setCompatibleAgentsJson(String compatibleAgentsJson) { this.compatibleAgentsJson = compatibleAgentsJson; }
    public String getBoundMcpsJson() { return boundMcpsJson; }
    public void setBoundMcpsJson(String boundMcpsJson) { this.boundMcpsJson = boundMcpsJson; }
    public String getSecurityScanJson() { return securityScanJson; }
    public void setSecurityScanJson(String securityScanJson) { this.securityScanJson = securityScanJson; }
    public String getVersionsJson() { return versionsJson; }
    public void setVersionsJson(String versionsJson) { this.versionsJson = versionsJson; }
    public String getFilesJson() { return filesJson; }
    public void setFilesJson(String filesJson) { this.filesJson = filesJson; }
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
