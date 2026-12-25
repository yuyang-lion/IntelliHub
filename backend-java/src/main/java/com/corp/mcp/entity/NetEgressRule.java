package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("net_egress_rule")
public class NetEgressRule {
    @TableId
    private String id;
    private String ruleName;
    private String matchType;      // EXACT_HOST | WILDCARD_HOST | CIDR
    private String targetPattern;  // crm.corp.internal | *.corp.internal | 10.248.51.0/24
    private String protocol;       // HTTPS_ONLY | HTTP_AND_HTTPS
    private String allowedPorts;   // 443,8443 or *
    private String scopeApp;
    private String sourceRef;      // MANUAL | NET_DOMAIN | NET_POLICY | ENV
    private String status;         // ENABLED | DISABLED
    private String remark;
    private String createdBy;
    private String updatedBy;
    private String createdAt;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getRuleName() { return ruleName; }
    public void setRuleName(String ruleName) { this.ruleName = ruleName; }
    public String getMatchType() { return matchType; }
    public void setMatchType(String matchType) { this.matchType = matchType; }
    public String getTargetPattern() { return targetPattern; }
    public void setTargetPattern(String targetPattern) { this.targetPattern = targetPattern; }
    public String getProtocol() { return protocol; }
    public void setProtocol(String protocol) { this.protocol = protocol; }
    public String getAllowedPorts() { return allowedPorts; }
    public void setAllowedPorts(String allowedPorts) { this.allowedPorts = allowedPorts; }
    public String getScopeApp() { return scopeApp; }
    public void setScopeApp(String scopeApp) { this.scopeApp = scopeApp; }
    public String getSourceRef() { return sourceRef; }
    public void setSourceRef(String sourceRef) { this.sourceRef = sourceRef; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
