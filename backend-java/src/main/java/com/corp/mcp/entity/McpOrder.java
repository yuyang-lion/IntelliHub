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
}
