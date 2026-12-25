package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("iam_app")
public class IamApp {
    @TableId
    private String appCode;
    private String orgCode;
    private String appName;
    private String gateway;
    private Integer maxQps;
    private Integer timeoutMs;
    private String keyAdmin;
    private String status;
    private String apiKey;
    private String graceOldKey;
    private String graceExpireAt;
    private Integer customGraceHours;

    public String getAppCode() { return appCode; }
    public void setAppCode(String appCode) { this.appCode = appCode; }
    public String getOrgCode() { return orgCode; }
    public void setOrgCode(String orgCode) { this.orgCode = orgCode; }
    public String getAppName() { return appName; }
    public void setAppName(String appName) { this.appName = appName; }
    public String getGateway() { return gateway; }
    public void setGateway(String gateway) { this.gateway = gateway; }
    public Integer getMaxQps() { return maxQps; }
    public void setMaxQps(Integer maxQps) { this.maxQps = maxQps; }
    public Integer getTimeoutMs() { return timeoutMs; }
    public void setTimeoutMs(Integer timeoutMs) { this.timeoutMs = timeoutMs; }
    public String getKeyAdmin() { return keyAdmin; }
    public void setKeyAdmin(String keyAdmin) { this.keyAdmin = keyAdmin; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getApiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey; }
    public String getGraceOldKey() { return graceOldKey; }
    public void setGraceOldKey(String graceOldKey) { this.graceOldKey = graceOldKey; }
    public String getGraceExpireAt() { return graceExpireAt; }
    public void setGraceExpireAt(String graceExpireAt) { this.graceExpireAt = graceExpireAt; }
    public Integer getCustomGraceHours() { return customGraceHours; }
    public void setCustomGraceHours(Integer customGraceHours) { this.customGraceHours = customGraceHours; }
}
