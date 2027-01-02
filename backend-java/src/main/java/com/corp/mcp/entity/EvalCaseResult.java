package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("eval_case_result")
public class EvalCaseResult {
    @TableId(value = "result_id", type = IdType.INPUT)
    private String resultId;
    private String runId;
    private String caseId;
    private String caseTitle;
    private String status;
    private String actualTool;
    private String actualOutputMasked;
    private String assertionResultsJson;
    private Double judgeScore;
    private String judgeEvidenceJson;
    private String guardFlagsJson;
    private Integer latencyMs;
    private Integer tokenCount;
    private String traceId;
    private String createdAt;

    public String getResultId() { return resultId; }
    public void setResultId(String resultId) { this.resultId = resultId; }
    public String getRunId() { return runId; }
    public void setRunId(String runId) { this.runId = runId; }
    public String getCaseId() { return caseId; }
    public void setCaseId(String caseId) { this.caseId = caseId; }
    public String getCaseTitle() { return caseTitle; }
    public void setCaseTitle(String caseTitle) { this.caseTitle = caseTitle; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getActualTool() { return actualTool; }
    public void setActualTool(String actualTool) { this.actualTool = actualTool; }
    public String getActualOutputMasked() { return actualOutputMasked; }
    public void setActualOutputMasked(String actualOutputMasked) { this.actualOutputMasked = actualOutputMasked; }
    public String getAssertionResultsJson() { return assertionResultsJson; }
    public void setAssertionResultsJson(String assertionResultsJson) { this.assertionResultsJson = assertionResultsJson; }
    public Double getJudgeScore() { return judgeScore; }
    public void setJudgeScore(Double judgeScore) { this.judgeScore = judgeScore; }
    public String getJudgeEvidenceJson() { return judgeEvidenceJson; }
    public void setJudgeEvidenceJson(String judgeEvidenceJson) { this.judgeEvidenceJson = judgeEvidenceJson; }
    public String getGuardFlagsJson() { return guardFlagsJson; }
    public void setGuardFlagsJson(String guardFlagsJson) { this.guardFlagsJson = guardFlagsJson; }
    public Integer getLatencyMs() { return latencyMs; }
    public void setLatencyMs(Integer latencyMs) { this.latencyMs = latencyMs; }
    public Integer getTokenCount() { return tokenCount; }
    public void setTokenCount(Integer tokenCount) { this.tokenCount = tokenCount; }
    public String getTraceId() { return traceId; }
    public void setTraceId(String traceId) { this.traceId = traceId; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
