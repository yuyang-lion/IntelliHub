package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("iam_org_unit")
public class IamOrgUnit {
    @TableId
    private String orgId;
    private String parentId;
    private String orgCode;
    private String orgName;
    private String orgPath;
    private String type;
    private String leader;
    private Integer memberCount;
    private String source;
    private String lastSync;
    private String linkedServiceOrgsJson;

    public String getOrgId() { return orgId; }
    public void setOrgId(String orgId) { this.orgId = orgId; }
    public String getParentId() { return parentId; }
    public void setParentId(String parentId) { this.parentId = parentId; }
    public String getOrgCode() { return orgCode; }
    public void setOrgCode(String orgCode) { this.orgCode = orgCode; }
    public String getOrgName() { return orgName; }
    public void setOrgName(String orgName) { this.orgName = orgName; }
    public String getOrgPath() { return orgPath; }
    public void setOrgPath(String orgPath) { this.orgPath = orgPath; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getLeader() { return leader; }
    public void setLeader(String leader) { this.leader = leader; }
    public Integer getMemberCount() { return memberCount; }
    public void setMemberCount(Integer memberCount) { this.memberCount = memberCount; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getLastSync() { return lastSync; }
    public void setLastSync(String lastSync) { this.lastSync = lastSync; }
    public String getLinkedServiceOrgsJson() { return linkedServiceOrgsJson; }
    public void setLinkedServiceOrgsJson(String linkedServiceOrgsJson) { this.linkedServiceOrgsJson = linkedServiceOrgsJson; }
}
