package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("mcp_audit_log")
public class McpAuditLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String traceId;
    private String messageId;
    private String time;
    private String mcpCode;
    private String mcpName;
    private String toolName;
    private String caller;
    private String agent;
    private Integer latencyMs;
    private String status;
    private String reqSummary;
    private String respSummary;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTraceId() { return traceId; }
    public void setTraceId(String traceId) { this.traceId = traceId; }
    public String getMessageId() { return messageId; }
    public void setMessageId(String messageId) { this.messageId = messageId; }
    public String getTime() { return time; }
    public void setTime(String time) { this.time = time; }
    public String getMcpCode() { return mcpCode; }
    public void setMcpCode(String mcpCode) { this.mcpCode = mcpCode; }
    public String getMcpName() { return mcpName; }
    public void setMcpName(String mcpName) { this.mcpName = mcpName; }
    public String getToolName() { return toolName; }
    public void setToolName(String toolName) { this.toolName = toolName; }
    public String getCaller() { return caller; }
    public void setCaller(String caller) { this.caller = caller; }
    public String getAgent() { return agent; }
    public void setAgent(String agent) { this.agent = agent; }
    public Integer getLatencyMs() { return latencyMs; }
    public void setLatencyMs(Integer latencyMs) { this.latencyMs = latencyMs; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReqSummary() { return reqSummary; }
    public void setReqSummary(String reqSummary) { this.reqSummary = reqSummary; }
    public String getRespSummary() { return respSummary; }
    public void setRespSummary(String respSummary) { this.respSummary = respSummary; }
}
