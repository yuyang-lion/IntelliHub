package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("runtime_pii_rule")
public class RuntimePiiRule {
    @TableId
    private String id;
    private String ruleCode;
    private String ruleName;
    private String category; // SECRET_REDLINE | BUILTIN_PII | CUSTOM_REGEX
    private String patternRegex;
    private String maskStrategy; // MASK_KEEP_EDGE | REPLACE_TAG
    private String replacementTag;
    private String sampleBefore;
    private String sampleAfter;
    private String description;
    private Boolean enabled;
    private Boolean locked;
    private Long hitCount;
    private String updatedBy;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getRuleCode() { return ruleCode; }
    public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }
    public String getRuleName() { return ruleName; }
    public void setRuleName(String ruleName) { this.ruleName = ruleName; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getPatternRegex() { return patternRegex; }
    public void setPatternRegex(String patternRegex) { this.patternRegex = patternRegex; }
    public String getMaskStrategy() { return maskStrategy; }
    public void setMaskStrategy(String maskStrategy) { this.maskStrategy = maskStrategy; }
    public String getReplacementTag() { return replacementTag; }
    public void setReplacementTag(String replacementTag) { this.replacementTag = replacementTag; }
    public String getSampleBefore() { return sampleBefore; }
    public void setSampleBefore(String sampleBefore) { this.sampleBefore = sampleBefore; }
    public String getSampleAfter() { return sampleAfter; }
    public void setSampleAfter(String sampleAfter) { this.sampleAfter = sampleAfter; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public Boolean getLocked() { return locked; }
    public void setLocked(Boolean locked) { this.locked = locked; }
    public Long getHitCount() { return hitCount; }
    public void setHitCount(Long hitCount) { this.hitCount = hitCount; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
