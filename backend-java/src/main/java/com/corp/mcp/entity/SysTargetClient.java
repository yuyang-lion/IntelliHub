package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("sys_target_client")
public class SysTargetClient {
    @TableId
    private String clientCode;
    private String name;
    private String clientType;
    private Boolean supportsSkill;
    private Boolean supportsMcp;
    private String globalPath;
    private String projectPath;
    private String mcpConfigHint;
    private String cliTemplate;
    private Boolean recommended;
    private Boolean builtin;
    private Boolean enabled;
    private Integer sortOrder;
    private String updatedBy;
    private String updatedAt;

    public String getClientCode() { return clientCode; }
    public void setClientCode(String clientCode) { this.clientCode = clientCode; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getClientType() { return clientType; }
    public void setClientType(String clientType) { this.clientType = clientType; }
    public Boolean getSupportsSkill() { return supportsSkill; }
    public void setSupportsSkill(Boolean supportsSkill) { this.supportsSkill = supportsSkill; }
    public Boolean getSupportsMcp() { return supportsMcp; }
    public void setSupportsMcp(Boolean supportsMcp) { this.supportsMcp = supportsMcp; }
    public String getGlobalPath() { return globalPath; }
    public void setGlobalPath(String globalPath) { this.globalPath = globalPath; }
    public String getProjectPath() { return projectPath; }
    public void setProjectPath(String projectPath) { this.projectPath = projectPath; }
    public String getMcpConfigHint() { return mcpConfigHint; }
    public void setMcpConfigHint(String mcpConfigHint) { this.mcpConfigHint = mcpConfigHint; }
    public String getCliTemplate() { return cliTemplate; }
    public void setCliTemplate(String cliTemplate) { this.cliTemplate = cliTemplate; }
    public Boolean getRecommended() { return recommended; }
    public void setRecommended(Boolean recommended) { this.recommended = recommended; }
    public Boolean getBuiltin() { return builtin; }
    public void setBuiltin(Boolean builtin) { this.builtin = builtin; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
