package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("net_policy")
public class NetPolicy {
    @TableId
    private String policyNo;
    private String orgName;
    private String route;
    private String port;
    private String status;
    private String createdAt;
    private String systemName;
    private String targetPattern;
    private String matchType;
    private String protocol;
    private String allowedPorts;
    private String plane;
    private String reason;
    private String orderNo;
    private String egressRuleId;
    private String applicantName;

    public String getPolicyNo() { return policyNo; }
    public void setPolicyNo(String policyNo) { this.policyNo = policyNo; }
    public String getOrgName() { return orgName; }
    public void setOrgName(String orgName) { this.orgName = orgName; }
    public String getRoute() { return route; }
    public void setRoute(String route) { this.route = route; }
    public String getPort() { return port; }
    public void setPort(String port) { this.port = port; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getSystemName() { return systemName; }
    public void setSystemName(String systemName) { this.systemName = systemName; }
    public String getTargetPattern() { return targetPattern; }
    public void setTargetPattern(String targetPattern) { this.targetPattern = targetPattern; }
    public String getMatchType() { return matchType; }
    public void setMatchType(String matchType) { this.matchType = matchType; }
    public String getProtocol() { return protocol; }
    public void setProtocol(String protocol) { this.protocol = protocol; }
    public String getAllowedPorts() { return allowedPorts; }
    public void setAllowedPorts(String allowedPorts) { this.allowedPorts = allowedPorts; }
    public String getPlane() { return plane; }
    public void setPlane(String plane) { this.plane = plane; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public String getEgressRuleId() { return egressRuleId; }
    public void setEgressRuleId(String egressRuleId) { this.egressRuleId = egressRuleId; }
    public String getApplicantName() { return applicantName; }
    public void setApplicantName(String applicantName) { this.applicantName = applicantName; }
}
