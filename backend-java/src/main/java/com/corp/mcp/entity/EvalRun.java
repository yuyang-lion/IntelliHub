package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("eval_run")
public class EvalRun {
    @TableId(value = "run_id", type = IdType.INPUT)
    private String runId;
    private String suiteId;
    private Integer suiteRevision;
    private String assetVersion;
    private String baselineRunId;
    private String triggerType;
    private String status;
    private Double totalScore;
    private Double funcScore;
    private Double safetyScore;
    private Double perfScore;
    private Double baselineScoreDelta;
    private String domainMetricsJson;
    private Integer passCount;
    private Integer failCount;
    private Integer regressCount;
    private Integer avgLatencyMs;
    private Integer totalTokens;
    private String gateDecision;
    private String summaryJson;
    private String triggeredBy;
    private String startedAt;
    private String finishedAt;

    public String getRunId() { return runId; }
    public void setRunId(String runId) { this.runId = runId; }
    public String getSuiteId() { return suiteId; }
    public void setSuiteId(String suiteId) { this.suiteId = suiteId; }
    public Integer getSuiteRevision() { return suiteRevision; }
    public void setSuiteRevision(Integer suiteRevision) { this.suiteRevision = suiteRevision; }
    public String getAssetVersion() { return assetVersion; }
    public void setAssetVersion(String assetVersion) { this.assetVersion = assetVersion; }
    public String getBaselineRunId() { return baselineRunId; }
    public void setBaselineRunId(String baselineRunId) { this.baselineRunId = baselineRunId; }
    public String getTriggerType() { return triggerType; }
    public void setTriggerType(String triggerType) { this.triggerType = triggerType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Double getTotalScore() { return totalScore; }
    public void setTotalScore(Double totalScore) { this.totalScore = totalScore; }
    public Double getFuncScore() { return funcScore; }
    public void setFuncScore(Double funcScore) { this.funcScore = funcScore; }
    public Double getSafetyScore() { return safetyScore; }
    public void setSafetyScore(Double safetyScore) { this.safetyScore = safetyScore; }
    public Double getPerfScore() { return perfScore; }
    public void setPerfScore(Double perfScore) { this.perfScore = perfScore; }
    public Double getBaselineScoreDelta() { return baselineScoreDelta; }
    public void setBaselineScoreDelta(Double baselineScoreDelta) { this.baselineScoreDelta = baselineScoreDelta; }
    public String getDomainMetricsJson() { return domainMetricsJson; }
    public void setDomainMetricsJson(String domainMetricsJson) { this.domainMetricsJson = domainMetricsJson; }
    public Integer getPassCount() { return passCount; }
    public void setPassCount(Integer passCount) { this.passCount = passCount; }
    public Integer getFailCount() { return failCount; }
    public void setFailCount(Integer failCount) { this.failCount = failCount; }
    public Integer getRegressCount() { return regressCount; }
    public void setRegressCount(Integer regressCount) { this.regressCount = regressCount; }
    public Integer getAvgLatencyMs() { return avgLatencyMs; }
    public void setAvgLatencyMs(Integer avgLatencyMs) { this.avgLatencyMs = avgLatencyMs; }
    public Integer getTotalTokens() { return totalTokens; }
    public void setTotalTokens(Integer totalTokens) { this.totalTokens = totalTokens; }
    public String getGateDecision() { return gateDecision; }
    public void setGateDecision(String gateDecision) { this.gateDecision = gateDecision; }
    public String getSummaryJson() { return summaryJson; }
    public void setSummaryJson(String summaryJson) { this.summaryJson = summaryJson; }
    public String getTriggeredBy() { return triggeredBy; }
    public void setTriggeredBy(String triggeredBy) { this.triggeredBy = triggeredBy; }
    public String getStartedAt() { return startedAt; }
    public void setStartedAt(String startedAt) { this.startedAt = startedAt; }
    public String getFinishedAt() { return finishedAt; }
    public void setFinishedAt(String finishedAt) { this.finishedAt = finishedAt; }
}
