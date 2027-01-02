package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("eval_suite")
public class EvalSuite {
    @TableId(value = "suite_id", type = IdType.INPUT)
    private String suiteId;
    private String suiteCode;
    private String name;
    private String assetType;
    private String assetCode;
    private String assetName;
    private String evalMode;
    private String description;
    private Integer revision;
    private String contentHash;
    private String gateMode;
    private Double minPassScore;
    private Double maxRegressionDrop;
    private String judgeModelId;
    private String baselineRunId;
    private String weightsJson;
    private String orgCode;
    private String status;
    private String createdBy;
    private String createdAt;
    private String updatedAt;

    public String getSuiteId() { return suiteId; }
    public void setSuiteId(String suiteId) { this.suiteId = suiteId; }
    public String getSuiteCode() { return suiteCode; }
    public void setSuiteCode(String suiteCode) { this.suiteCode = suiteCode; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getAssetType() { return assetType; }
    public void setAssetType(String assetType) { this.assetType = assetType; }
    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String assetCode) { this.assetCode = assetCode; }
    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }
    public String getEvalMode() { return evalMode; }
    public void setEvalMode(String evalMode) { this.evalMode = evalMode; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Integer getRevision() { return revision; }
    public void setRevision(Integer revision) { this.revision = revision; }
    public String getContentHash() { return contentHash; }
    public void setContentHash(String contentHash) { this.contentHash = contentHash; }
    public String getGateMode() { return gateMode; }
    public void setGateMode(String gateMode) { this.gateMode = gateMode; }
    public Double getMinPassScore() { return minPassScore; }
    public void setMinPassScore(Double minPassScore) { this.minPassScore = minPassScore; }
    public Double getMaxRegressionDrop() { return maxRegressionDrop; }
    public void setMaxRegressionDrop(Double maxRegressionDrop) { this.maxRegressionDrop = maxRegressionDrop; }
    public String getJudgeModelId() { return judgeModelId; }
    public void setJudgeModelId(String judgeModelId) { this.judgeModelId = judgeModelId; }
    public String getBaselineRunId() { return baselineRunId; }
    public void setBaselineRunId(String baselineRunId) { this.baselineRunId = baselineRunId; }
    public String getWeightsJson() { return weightsJson; }
    public void setWeightsJson(String weightsJson) { this.weightsJson = weightsJson; }
    public String getOrgCode() { return orgCode; }
    public void setOrgCode(String orgCode) { this.orgCode = orgCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
