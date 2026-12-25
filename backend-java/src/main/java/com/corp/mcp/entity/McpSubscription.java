package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("mcp_subscription")
public class McpSubscription {
    @TableId
    private String id;
    private String mcpCode;
    private String grantType;
    private String appCode;
    private String appName;
    private String userId;
    private String allowedToolsJson;
    private String token;
    private String graceOldToken;
    private String graceExpireAt;
    private Integer remainingQuota;
    private Integer totalQuota;
    private String expireAt;
    private String status;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getMcpCode() { return mcpCode; }
    public void setMcpCode(String mcpCode) { this.mcpCode = mcpCode; }
    public String getGrantType() { return grantType; }
    public void setGrantType(String grantType) { this.grantType = grantType; }
    public String getAppCode() { return appCode; }
    public void setAppCode(String appCode) { this.appCode = appCode; }
    public String getAppName() { return appName; }
    public void setAppName(String appName) { this.appName = appName; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getAllowedToolsJson() { return allowedToolsJson; }
    public void setAllowedToolsJson(String allowedToolsJson) { this.allowedToolsJson = allowedToolsJson; }
    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }
    public String getGraceOldToken() { return graceOldToken; }
    public void setGraceOldToken(String graceOldToken) { this.graceOldToken = graceOldToken; }
    public String getGraceExpireAt() { return graceExpireAt; }
    public void setGraceExpireAt(String graceExpireAt) { this.graceExpireAt = graceExpireAt; }
    public Integer getRemainingQuota() { return remainingQuota; }
    public void setRemainingQuota(Integer remainingQuota) { this.remainingQuota = remainingQuota; }
    public Integer getTotalQuota() { return totalQuota; }
    public void setTotalQuota(Integer totalQuota) { this.totalQuota = totalQuota; }
    public String getExpireAt() { return expireAt; }
    public void setExpireAt(String expireAt) { this.expireAt = expireAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
