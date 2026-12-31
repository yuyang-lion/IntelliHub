package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("mcp_bundle")
public class McpBundle {
    @TableId
    private String bundleCode;
    private String name;
    private String description;
    private String exposureMode; // DIRECT | DYNAMIC_SEARCH
    private Boolean namePrefixEnabled;
    private String targetRoleCodesJson;
    private String targetOrgIdsJson;
    private String linkedSkillCodesJson;
    private String status; // DRAFT | PENDING_APPROVAL | PUBLISHED | OFFLINE
    private String version;
    private String orderNo;
    private String createdBy;
    private String updatedBy;
    private String createdAt;
    private String updatedAt;
    private String publishedAt;

    @TableField(exist = false)
    private int selectedToolCount;

    public String getBundleCode() { return bundleCode; }
    public void setBundleCode(String bundleCode) { this.bundleCode = bundleCode; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getExposureMode() { return exposureMode; }
    public void setExposureMode(String exposureMode) { this.exposureMode = exposureMode; }
    public Boolean getNamePrefixEnabled() { return namePrefixEnabled; }
    public void setNamePrefixEnabled(Boolean namePrefixEnabled) { this.namePrefixEnabled = namePrefixEnabled; }
    public String getTargetRoleCodesJson() { return targetRoleCodesJson; }
    public void setTargetRoleCodesJson(String targetRoleCodesJson) { this.targetRoleCodesJson = targetRoleCodesJson; }
    public String getTargetOrgIdsJson() { return targetOrgIdsJson; }
    public void setTargetOrgIdsJson(String targetOrgIdsJson) { this.targetOrgIdsJson = targetOrgIdsJson; }
    public String getLinkedSkillCodesJson() { return linkedSkillCodesJson; }
    public void setLinkedSkillCodesJson(String linkedSkillCodesJson) { this.linkedSkillCodesJson = linkedSkillCodesJson; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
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
    public int getSelectedToolCount() { return selectedToolCount; }
    public void setSelectedToolCount(int selectedToolCount) { this.selectedToolCount = selectedToolCount; }
}
