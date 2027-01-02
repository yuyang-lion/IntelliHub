package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("eval_case")
public class EvalCase {
    @TableId(value = "case_id", type = IdType.INPUT)
    private String caseId;
    private String suiteId;
    private String title;
    private String caseKind;
    private String prompt;
    private String expectedTool;
    private String assertionsJson;
    private String rubricJson;
    private Double weight;
    private String sourceTraceId;
    private Integer enabled;
    private Integer sortOrder;
    private String createdAt;

    public String getCaseId() { return caseId; }
    public void setCaseId(String caseId) { this.caseId = caseId; }
    public String getSuiteId() { return suiteId; }
    public void setSuiteId(String suiteId) { this.suiteId = suiteId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getCaseKind() { return caseKind; }
    public void setCaseKind(String caseKind) { this.caseKind = caseKind; }
    public String getPrompt() { return prompt; }
    public void setPrompt(String prompt) { this.prompt = prompt; }
    public String getExpectedTool() { return expectedTool; }
    public void setExpectedTool(String expectedTool) { this.expectedTool = expectedTool; }
    public String getAssertionsJson() { return assertionsJson; }
    public void setAssertionsJson(String assertionsJson) { this.assertionsJson = assertionsJson; }
    public String getRubricJson() { return rubricJson; }
    public void setRubricJson(String rubricJson) { this.rubricJson = rubricJson; }
    public Double getWeight() { return weight; }
    public void setWeight(Double weight) { this.weight = weight; }
    public String getSourceTraceId() { return sourceTraceId; }
    public void setSourceTraceId(String sourceTraceId) { this.sourceTraceId = sourceTraceId; }
    public Integer getEnabled() { return enabled; }
    public void setEnabled(Integer enabled) { this.enabled = enabled; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
