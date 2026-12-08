package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("net_policy")
public class NetPolicy {
    @TableId
    private String policyNo;
    private String orgName;
    private String route;
    private String port;
    private String status;
    private String createdAt;

    public String getPolicyNo() { return policyNo; }
    public void setPolicyNo(String policyNo) { this.policyNo = policyNo; }
    public String getOrgName() { return orgName; }
    public void setOrgName(String orgName) { this.orgName = orgName; }
    public String getRoute() { return route; }
    public void setRoute(String route) { this.route = route; }
    public String getPort() { return port; }
    public void setPort(String port) { this.port = port; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
