package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("nacos_registry_config")
public class NacosRegistryConfig {
    @TableId
    private String id;
    private String name;
    private String serverAddr;
    private String namespaceId;
    private String groupName;
    private String authMode;
    private String username;
    private String secretEnc;
    private String openapiPath;
    private String aiRegistryGroup;
    private Boolean autoReverseSync;
    private Boolean enabled;
    private String lastSyncAt;
    private String lastStatus;
    private String lastSummary;
    private String updatedBy;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getServerAddr() { return serverAddr; }
    public void setServerAddr(String serverAddr) { this.serverAddr = serverAddr; }
    public String getNamespaceId() { return namespaceId; }
    public void setNamespaceId(String namespaceId) { this.namespaceId = namespaceId; }
    public String getGroupName() { return groupName; }
    public void setGroupName(String groupName) { this.groupName = groupName; }
    public String getAuthMode() { return authMode; }
    public void setAuthMode(String authMode) { this.authMode = authMode; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getSecretEnc() { return secretEnc; }
    public void setSecretEnc(String secretEnc) { this.secretEnc = secretEnc; }
    public String getOpenapiPath() { return openapiPath; }
    public void setOpenapiPath(String openapiPath) { this.openapiPath = openapiPath; }
    public String getAiRegistryGroup() { return aiRegistryGroup; }
    public void setAiRegistryGroup(String aiRegistryGroup) { this.aiRegistryGroup = aiRegistryGroup; }
    public Boolean getAutoReverseSync() { return autoReverseSync; }
    public void setAutoReverseSync(Boolean autoReverseSync) { this.autoReverseSync = autoReverseSync; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public String getLastSyncAt() { return lastSyncAt; }
    public void setLastSyncAt(String lastSyncAt) { this.lastSyncAt = lastSyncAt; }
    public String getLastStatus() { return lastStatus; }
    public void setLastStatus(String lastStatus) { this.lastStatus = lastStatus; }
    public String getLastSummary() { return lastSummary; }
    public void setLastSummary(String lastSummary) { this.lastSummary = lastSummary; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
