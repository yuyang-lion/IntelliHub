package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("mcp_contract_baseline")
public class McpContractBaseline {
    @TableId
    private String mcpCode;
    private String mcpName;
    private String lockedVersion;
    private String baselineSha256;
    private String baselineToolsJson;
    private String latestSha256;
    private String latestToolsJson;
    private String driftStatus; // MATCHED | MINOR_DRIFT | BLOCKED_POISONING
    private String promptInjectionHitsJson;
    private Boolean circuitBroken;
    private String reapproveOrderNo;
    private String lastCheckedAt;
    private String updatedBy;
    private String updatedAt;

    public String getMcpCode() { return mcpCode; }
    public void setMcpCode(String mcpCode) { this.mcpCode = mcpCode; }
    public String getMcpName() { return mcpName; }
    public void setMcpName(String mcpName) { this.mcpName = mcpName; }
    public String getLockedVersion() { return lockedVersion; }
    public void setLockedVersion(String lockedVersion) { this.lockedVersion = lockedVersion; }
    public String getBaselineSha256() { return baselineSha256; }
    public void setBaselineSha256(String baselineSha256) { this.baselineSha256 = baselineSha256; }
    public String getBaselineToolsJson() { return baselineToolsJson; }
    public void setBaselineToolsJson(String baselineToolsJson) { this.baselineToolsJson = baselineToolsJson; }
    public String getLatestSha256() { return latestSha256; }
    public void setLatestSha256(String latestSha256) { this.latestSha256 = latestSha256; }
    public String getLatestToolsJson() { return latestToolsJson; }
    public void setLatestToolsJson(String latestToolsJson) { this.latestToolsJson = latestToolsJson; }
    public String getDriftStatus() { return driftStatus; }
    public void setDriftStatus(String driftStatus) { this.driftStatus = driftStatus; }
    public String getPromptInjectionHitsJson() { return promptInjectionHitsJson; }
    public void setPromptInjectionHitsJson(String promptInjectionHitsJson) { this.promptInjectionHitsJson = promptInjectionHitsJson; }
    public Boolean getCircuitBroken() { return circuitBroken; }
    public void setCircuitBroken(Boolean circuitBroken) { this.circuitBroken = circuitBroken; }
    public String getReapproveOrderNo() { return reapproveOrderNo; }
    public void setReapproveOrderNo(String reapproveOrderNo) { this.reapproveOrderNo = reapproveOrderNo; }
    public String getLastCheckedAt() { return lastCheckedAt; }
    public void setLastCheckedAt(String lastCheckedAt) { this.lastCheckedAt = lastCheckedAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
