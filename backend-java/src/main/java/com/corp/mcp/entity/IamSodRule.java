package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("iam_sod_rule")
public class IamSodRule {
    @TableId
    private String id;
    private String name;
    private String description;
    private String ruleType;
    private String leftRolesJson;
    private String rightRolesJson;
    private String action;
    private Boolean enabled;
    private Boolean builtin;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getRuleType() { return ruleType; }
    public void setRuleType(String ruleType) { this.ruleType = ruleType; }
    public String getLeftRolesJson() { return leftRolesJson; }
    public void setLeftRolesJson(String leftRolesJson) { this.leftRolesJson = leftRolesJson; }
    public String getRightRolesJson() { return rightRolesJson; }
    public void setRightRolesJson(String rightRolesJson) { this.rightRolesJson = rightRolesJson; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public Boolean getBuiltin() { return builtin; }
    public void setBuiltin(Boolean builtin) { this.builtin = builtin; }
}
