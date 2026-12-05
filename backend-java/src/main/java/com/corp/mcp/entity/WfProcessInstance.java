package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("wf_process_instance")
public class WfProcessInstance {
    @TableId
    private String instanceId;
    private String orderNo;
    private String mcpCode;
    private String processDefId;
    private String processName;
    private Integer processVersion;
    private String bpmnXmlSnapshot;
    private String currentNodeIds;
    private String completedNodeIds;
    private String rejectedNodeIds;
    private String contextJson;
    private String status;
    private LocalDateTime startedAt;
    private LocalDateTime endedAt;

    public String getInstanceId() { return instanceId; }
    public void setInstanceId(String instanceId) { this.instanceId = instanceId; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public String getMcpCode() { return mcpCode; }
    public void setMcpCode(String mcpCode) { this.mcpCode = mcpCode; }
    public String getProcessDefId() { return processDefId; }
    public void setProcessDefId(String processDefId) { this.processDefId = processDefId; }
    public String getProcessName() { return processName; }
    public void setProcessName(String processName) { this.processName = processName; }
    public Integer getProcessVersion() { return processVersion; }
    public void setProcessVersion(Integer processVersion) { this.processVersion = processVersion; }
    public String getBpmnXmlSnapshot() { return bpmnXmlSnapshot; }
    public void setBpmnXmlSnapshot(String bpmnXmlSnapshot) { this.bpmnXmlSnapshot = bpmnXmlSnapshot; }
    public String getCurrentNodeIds() { return currentNodeIds; }
    public void setCurrentNodeIds(String currentNodeIds) { this.currentNodeIds = currentNodeIds; }
    public String getCompletedNodeIds() { return completedNodeIds; }
    public void setCompletedNodeIds(String completedNodeIds) { this.completedNodeIds = completedNodeIds; }
    public String getRejectedNodeIds() { return rejectedNodeIds; }
    public void setRejectedNodeIds(String rejectedNodeIds) { this.rejectedNodeIds = rejectedNodeIds; }
    public String getContextJson() { return contextJson; }
    public void setContextJson(String contextJson) { this.contextJson = contextJson; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
    public LocalDateTime getEndedAt() { return endedAt; }
    public void setEndedAt(LocalDateTime endedAt) { this.endedAt = endedAt; }
}
