package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("wf_approval_delegation")
public class WfApprovalDelegation {
    @TableId
    private String id;
    private String name;
    private String delegatorId;
    private String delegatorName;
    private String delegateeId;
    private String delegateeName;
    private String delegateType;
    private String scopeTypesJson;
    private String startAt;
    private String endAt;
    private Boolean enabled;
    private String description;
    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDelegatorId() { return delegatorId; }
    public void setDelegatorId(String delegatorId) { this.delegatorId = delegatorId; }
    public String getDelegatorName() { return delegatorName; }
    public void setDelegatorName(String delegatorName) { this.delegatorName = delegatorName; }
    public String getDelegateeId() { return delegateeId; }
    public void setDelegateeId(String delegateeId) { this.delegateeId = delegateeId; }
    public String getDelegateeName() { return delegateeName; }
    public void setDelegateeName(String delegateeName) { this.delegateeName = delegateeName; }
    public String getDelegateType() { return delegateType; }
    public void setDelegateType(String delegateType) { this.delegateType = delegateType; }
    public String getScopeTypesJson() { return scopeTypesJson; }
    public void setScopeTypesJson(String scopeTypesJson) { this.scopeTypesJson = scopeTypesJson; }
    public String getStartAt() { return startAt; }
    public void setStartAt(String startAt) { this.startAt = startAt; }
    public String getEndAt() { return endAt; }
    public void setEndAt(String endAt) { this.endAt = endAt; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
