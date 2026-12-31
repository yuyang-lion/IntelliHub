package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("cli_command_policy")
public class CliCommandPolicy {
    @TableId
    private String id;
    private String cliCode;
    private String subcommand;
    private String description;
    private String argsSchemaJson;
    private String exampleCmd;
    private String riskLevel;
    private String deniedArgRegex;
    private Boolean exposeAsMcp;
    private String mcpToolName;
    private Integer sortOrder;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCliCode() { return cliCode; }
    public void setCliCode(String cliCode) { this.cliCode = cliCode; }
    public String getSubcommand() { return subcommand; }
    public void setSubcommand(String subcommand) { this.subcommand = subcommand; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getArgsSchemaJson() { return argsSchemaJson; }
    public void setArgsSchemaJson(String argsSchemaJson) { this.argsSchemaJson = argsSchemaJson; }
    public String getExampleCmd() { return exampleCmd; }
    public void setExampleCmd(String exampleCmd) { this.exampleCmd = exampleCmd; }
    public String getRiskLevel() { return riskLevel; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }
    public String getDeniedArgRegex() { return deniedArgRegex; }
    public void setDeniedArgRegex(String deniedArgRegex) { this.deniedArgRegex = deniedArgRegex; }
    public Boolean getExposeAsMcp() { return exposeAsMcp; }
    public void setExposeAsMcp(Boolean exposeAsMcp) { this.exposeAsMcp = exposeAsMcp; }
    public String getMcpToolName() { return mcpToolName; }
    public void setMcpToolName(String mcpToolName) { this.mcpToolName = mcpToolName; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
}
