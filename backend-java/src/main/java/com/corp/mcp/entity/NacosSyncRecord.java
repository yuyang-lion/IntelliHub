package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("nacos_sync_record")
public class NacosSyncRecord {
    @TableId
    private String id;
    private String registryId;
    private String direction;
    private String nacosServiceName;
    private String protocol;
    private Integer instanceCount;
    private Integer healthyInstances;
    private String baseUrl;
    private String openapiEndpoint;
    private Integer apiCount;
    private String discoveredApisJson;
    private String linkedSourceId;
    private String linkedAssetCode;
    private String payloadPreviewJson;
    private String syncStatus;
    private String message;
    private String syncedBy;
    private String syncedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getRegistryId() { return registryId; }
    public void setRegistryId(String registryId) { this.registryId = registryId; }
    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public String getNacosServiceName() { return nacosServiceName; }
    public void setNacosServiceName(String nacosServiceName) { this.nacosServiceName = nacosServiceName; }
    public String getProtocol() { return protocol; }
    public void setProtocol(String protocol) { this.protocol = protocol; }
    public Integer getInstanceCount() { return instanceCount; }
    public void setInstanceCount(Integer instanceCount) { this.instanceCount = instanceCount; }
    public Integer getHealthyInstances() { return healthyInstances; }
    public void setHealthyInstances(Integer healthyInstances) { this.healthyInstances = healthyInstances; }
    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
    public String getOpenapiEndpoint() { return openapiEndpoint; }
    public void setOpenapiEndpoint(String openapiEndpoint) { this.openapiEndpoint = openapiEndpoint; }
    public Integer getApiCount() { return apiCount; }
    public void setApiCount(Integer apiCount) { this.apiCount = apiCount; }
    public String getDiscoveredApisJson() { return discoveredApisJson; }
    public void setDiscoveredApisJson(String discoveredApisJson) { this.discoveredApisJson = discoveredApisJson; }
    public String getLinkedSourceId() { return linkedSourceId; }
    public void setLinkedSourceId(String linkedSourceId) { this.linkedSourceId = linkedSourceId; }
    public String getLinkedAssetCode() { return linkedAssetCode; }
    public void setLinkedAssetCode(String linkedAssetCode) { this.linkedAssetCode = linkedAssetCode; }
    public String getPayloadPreviewJson() { return payloadPreviewJson; }
    public void setPayloadPreviewJson(String payloadPreviewJson) { this.payloadPreviewJson = payloadPreviewJson; }
    public String getSyncStatus() { return syncStatus; }
    public void setSyncStatus(String syncStatus) { this.syncStatus = syncStatus; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getSyncedBy() { return syncedBy; }
    public void setSyncedBy(String syncedBy) { this.syncedBy = syncedBy; }
    public String getSyncedAt() { return syncedAt; }
    public void setSyncedAt(String syncedAt) { this.syncedAt = syncedAt; }
}
