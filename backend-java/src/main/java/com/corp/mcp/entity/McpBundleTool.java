package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("mcp_bundle_tool")
public class McpBundleTool {
    @TableId
    private String id;
    private String bundleCode;
    private String sourceMcpCode;
    private String sourceMcpName;
    private String sourceType; // NATIVE | API_WRAPPER | CLI_WRAPPER
    private String domainPrefix;
    private String originalToolName;
    private String exposedToolName;
    private String toolDescription;
    private String inputSchemaJson;
    private String riskLevel; // READ_ONLY | WRITE | HIGH_RISK
    private Boolean enabled;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getBundleCode() { return bundleCode; }
    public void setBundleCode(String bundleCode) { this.bundleCode = bundleCode; }
    public String getSourceMcpCode() { return sourceMcpCode; }
    public void setSourceMcpCode(String sourceMcpCode) { this.sourceMcpCode = sourceMcpCode; }
    public String getSourceMcpName() { return sourceMcpName; }
    public void setSourceMcpName(String sourceMcpName) { this.sourceMcpName = sourceMcpName; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getDomainPrefix() { return domainPrefix; }
    public void setDomainPrefix(String domainPrefix) { this.domainPrefix = domainPrefix; }
    public String getOriginalToolName() { return originalToolName; }
    public void setOriginalToolName(String originalToolName) { this.originalToolName = originalToolName; }
    public String getExposedToolName() { return exposedToolName; }
    public void setExposedToolName(String exposedToolName) { this.exposedToolName = exposedToolName; }
    public String getToolDescription() { return toolDescription; }
    public void setToolDescription(String toolDescription) { this.toolDescription = toolDescription; }
    public String getInputSchemaJson() { return inputSchemaJson; }
    public void setInputSchemaJson(String inputSchemaJson) { this.inputSchemaJson = inputSchemaJson; }
    public String getRiskLevel() { return riskLevel; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
}
