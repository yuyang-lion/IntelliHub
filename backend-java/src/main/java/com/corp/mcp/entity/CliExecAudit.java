package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("cli_exec_audit")
public class CliExecAudit {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String traceId;
    private String cliCode;
    private String commandName;
    private String subcommand;
    private String execMode;
    private String callerUserId;
    private String callerName;
    private String clientHost;
    private String clientCliVersion;
    private String maskedArgs;
    private String policyDecision;
    private String hitlOrderNo;
    private Integer exitCode;
    private Integer latencyMs;
    private String outputSummary;
    private String createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTraceId() { return traceId; }
    public void setTraceId(String traceId) { this.traceId = traceId; }
    public String getCliCode() { return cliCode; }
    public void setCliCode(String cliCode) { this.cliCode = cliCode; }
    public String getCommandName() { return commandName; }
    public void setCommandName(String commandName) { this.commandName = commandName; }
    public String getSubcommand() { return subcommand; }
    public void setSubcommand(String subcommand) { this.subcommand = subcommand; }
    public String getExecMode() { return execMode; }
    public void setExecMode(String execMode) { this.execMode = execMode; }
    public String getCallerUserId() { return callerUserId; }
    public void setCallerUserId(String callerUserId) { this.callerUserId = callerUserId; }
    public String getCallerName() { return callerName; }
    public void setCallerName(String callerName) { this.callerName = callerName; }
    public String getClientHost() { return clientHost; }
    public void setClientHost(String clientHost) { this.clientHost = clientHost; }
    public String getClientCliVersion() { return clientCliVersion; }
    public void setClientCliVersion(String clientCliVersion) { this.clientCliVersion = clientCliVersion; }
    public String getMaskedArgs() { return maskedArgs; }
    public void setMaskedArgs(String maskedArgs) { this.maskedArgs = maskedArgs; }
    public String getPolicyDecision() { return policyDecision; }
    public void setPolicyDecision(String policyDecision) { this.policyDecision = policyDecision; }
    public String getHitlOrderNo() { return hitlOrderNo; }
    public void setHitlOrderNo(String hitlOrderNo) { this.hitlOrderNo = hitlOrderNo; }
    public Integer getExitCode() { return exitCode; }
    public void setExitCode(Integer exitCode) { this.exitCode = exitCode; }
    public Integer getLatencyMs() { return latencyMs; }
    public void setLatencyMs(Integer latencyMs) { this.latencyMs = latencyMs; }
    public String getOutputSummary() { return outputSummary; }
    public void setOutputSummary(String outputSummary) { this.outputSummary = outputSummary; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
