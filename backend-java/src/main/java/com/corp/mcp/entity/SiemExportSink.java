package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("siem_export_sink")
public class SiemExportSink {
    @TableId
    private String id;
    private String name;
    private String sinkType; // WEBHOOK_JSON | SPLUNK_HEC | OTLP_HTTP | SYSLOG_HTTP
    private String endpointUrl;
    private String authHeader;
    private String authTokenEnc;
    private String categoriesCsv; // ALL | SECURITY,AUTH,OPERATION,SYSTEM
    private String minRiskLevel; // LOW | MEDIUM | HIGH
    private Boolean enabled;
    private Long sentCount;
    private Long failedCount;
    private String lastSentAt;
    private String lastStatus; // IDLE | DELIVERED | FAILED | SSRF_BLOCKED
    private String lastError;
    private String updatedBy;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSinkType() { return sinkType; }
    public void setSinkType(String sinkType) { this.sinkType = sinkType; }
    public String getEndpointUrl() { return endpointUrl; }
    public void setEndpointUrl(String endpointUrl) { this.endpointUrl = endpointUrl; }
    public String getAuthHeader() { return authHeader; }
    public void setAuthHeader(String authHeader) { this.authHeader = authHeader; }
    public String getAuthTokenEnc() { return authTokenEnc; }
    public void setAuthTokenEnc(String authTokenEnc) { this.authTokenEnc = authTokenEnc; }
    public String getCategoriesCsv() { return categoriesCsv; }
    public void setCategoriesCsv(String categoriesCsv) { this.categoriesCsv = categoriesCsv; }
    public String getMinRiskLevel() { return minRiskLevel; }
    public void setMinRiskLevel(String minRiskLevel) { this.minRiskLevel = minRiskLevel; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public Long getSentCount() { return sentCount; }
    public void setSentCount(Long sentCount) { this.sentCount = sentCount; }
    public Long getFailedCount() { return failedCount; }
    public void setFailedCount(Long failedCount) { this.failedCount = failedCount; }
    public String getLastSentAt() { return lastSentAt; }
    public void setLastSentAt(String lastSentAt) { this.lastSentAt = lastSentAt; }
    public String getLastStatus() { return lastStatus; }
    public void setLastStatus(String lastStatus) { this.lastStatus = lastStatus; }
    public String getLastError() { return lastError; }
    public void setLastError(String lastError) { this.lastError = lastError; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
