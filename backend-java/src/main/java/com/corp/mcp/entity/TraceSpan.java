package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("trace_span")
public class TraceSpan {
    @TableId
    private String spanId;
    private String traceId;
    private String parentSpanId;
    private String rootType;       // VMCP_CALL | MCP_CALL | CLI_EXEC | API_PROXY | PLAYGROUND
    private String spanKind;       // GATEWAY_AUTH | BUNDLE_DISPATCH | CONTRACT_GUARD | SSRF_GUARD | UPSTREAM_PROXY | CLI_SANDBOX | HITL_WAIT | PII_REDACT
    private String serviceCode;
    private String serviceName;
    private String operationName;
    private String actorId;
    private String actorName;
    private String orgCode;
    private String orgName;
    private Long startEpochMs;
    private Integer durationMs;
    private String status;         // OK | BLOCKED | HITL_PENDING | ERROR
    private String securityTagsJson;
    private String inputPreview;
    private String outputPreview;
    private String errorCode;
    private String errorMessage;
    private String createdAt;

    public String getSpanId() { return spanId; }
    public void setSpanId(String spanId) { this.spanId = spanId; }
    public String getTraceId() { return traceId; }
    public void setTraceId(String traceId) { this.traceId = traceId; }
    public String getParentSpanId() { return parentSpanId; }
    public void setParentSpanId(String parentSpanId) { this.parentSpanId = parentSpanId; }
    public String getRootType() { return rootType; }
    public void setRootType(String rootType) { this.rootType = rootType; }
    public String getSpanKind() { return spanKind; }
    public void setSpanKind(String spanKind) { this.spanKind = spanKind; }
    public String getServiceCode() { return serviceCode; }
    public void setServiceCode(String serviceCode) { this.serviceCode = serviceCode; }
    public String getServiceName() { return serviceName; }
    public void setServiceName(String serviceName) { this.serviceName = serviceName; }
    public String getOperationName() { return operationName; }
    public void setOperationName(String operationName) { this.operationName = operationName; }
    public String getActorId() { return actorId; }
    public void setActorId(String actorId) { this.actorId = actorId; }
    public String getActorName() { return actorName; }
    public void setActorName(String actorName) { this.actorName = actorName; }
    public String getOrgCode() { return orgCode; }
    public void setOrgCode(String orgCode) { this.orgCode = orgCode; }
    public String getOrgName() { return orgName; }
    public void setOrgName(String orgName) { this.orgName = orgName; }
    public Long getStartEpochMs() { return startEpochMs; }
    public void setStartEpochMs(Long startEpochMs) { this.startEpochMs = startEpochMs; }
    public Integer getDurationMs() { return durationMs; }
    public void setDurationMs(Integer durationMs) { this.durationMs = durationMs; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getSecurityTagsJson() { return securityTagsJson; }
    public void setSecurityTagsJson(String securityTagsJson) { this.securityTagsJson = securityTagsJson; }
    public String getInputPreview() { return inputPreview; }
    public void setInputPreview(String inputPreview) { this.inputPreview = inputPreview; }
    public String getOutputPreview() { return outputPreview; }
    public void setOutputPreview(String outputPreview) { this.outputPreview = outputPreview; }
    public String getErrorCode() { return errorCode; }
    public void setErrorCode(String errorCode) { this.errorCode = errorCode; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
