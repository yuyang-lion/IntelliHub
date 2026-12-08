package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("mcp_order")
public class McpOrder {
    @TableId
    private String orderNo;
    private String orderType;
    private String title;
    private String mcpCode;
    private String appCode;
    private String applicantId;
    private String applicantName;
    private String orgCode;
    private String status;
    private String reason;
    private String comment;
    private String allowedToolsJson;
    private String impactedAppsJson;
    private String probeReportJson;
    private String createdAt;
    private String securityLevel;
    private String readUserIdsJson;
    private String flowStatus;
    private Boolean firstNodeApproved;
    private String endedAt;
    private String transferredToId;
    private String transferredToName;

    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public String getOrderType() { return orderType; }
    public void setOrderType(String orderType) { this.orderType = orderType; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getMcpCode() { return mcpCode; }
    public void setMcpCode(String mcpCode) { this.mcpCode = mcpCode; }
    public String getAppCode() { return appCode; }
    public void setAppCode(String appCode) { this.appCode = appCode; }
    public String getApplicantId() { return applicantId; }
    public void setApplicantId(String applicantId) { this.applicantId = applicantId; }
    public String getApplicantName() { return applicantName; }
    public void setApplicantName(String applicantName) { this.applicantName = applicantName; }
    public String getOrgCode() { return orgCode; }
    public void setOrgCode(String orgCode) { this.orgCode = orgCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public String getAllowedToolsJson() { return allowedToolsJson; }
    public void setAllowedToolsJson(String allowedToolsJson) { this.allowedToolsJson = allowedToolsJson; }
    public String getImpactedAppsJson() { return impactedAppsJson; }
    public void setImpactedAppsJson(String impactedAppsJson) { this.impactedAppsJson = impactedAppsJson; }
    public String getProbeReportJson() { return probeReportJson; }
    public void setProbeReportJson(String probeReportJson) { this.probeReportJson = probeReportJson; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getSecurityLevel() { return securityLevel; }
    public void setSecurityLevel(String securityLevel) { this.securityLevel = securityLevel; }
    public String getReadUserIdsJson() { return readUserIdsJson; }
    public void setReadUserIdsJson(String readUserIdsJson) { this.readUserIdsJson = readUserIdsJson; }
    public String getFlowStatus() { return flowStatus; }
    public void setFlowStatus(String flowStatus) { this.flowStatus = flowStatus; }
    public Boolean getFirstNodeApproved() { return firstNodeApproved; }
    public void setFirstNodeApproved(Boolean firstNodeApproved) { this.firstNodeApproved = firstNodeApproved; }
    public String getEndedAt() { return endedAt; }
    public void setEndedAt(String endedAt) { this.endedAt = endedAt; }
    public String getTransferredToId() { return transferredToId; }
    public void setTransferredToId(String transferredToId) { this.transferredToId = transferredToId; }
    public String getTransferredToName() { return transferredToName; }
    public void setTransferredToName(String transferredToName) { this.transferredToName = transferredToName; }
}
