package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("cli_credential_binding")
public class CliCredentialBinding {
    @TableId
    private String id;
    private String cliCode;
    private String envVarName;
    private String credSource;
    private String secretEnc;
    private Integer ticketTtlSec;
    private Boolean maskInAudit;
    private String description;
    private String updatedBy;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCliCode() { return cliCode; }
    public void setCliCode(String cliCode) { this.cliCode = cliCode; }
    public String getEnvVarName() { return envVarName; }
    public void setEnvVarName(String envVarName) { this.envVarName = envVarName; }
    public String getCredSource() { return credSource; }
    public void setCredSource(String credSource) { this.credSource = credSource; }
    public String getSecretEnc() { return secretEnc; }
    public void setSecretEnc(String secretEnc) { this.secretEnc = secretEnc; }
    public Integer getTicketTtlSec() { return ticketTtlSec; }
    public void setTicketTtlSec(Integer ticketTtlSec) { this.ticketTtlSec = ticketTtlSec; }
    public Boolean getMaskInAudit() { return maskInAudit; }
    public void setMaskInAudit(Boolean maskInAudit) { this.maskInAudit = maskInAudit; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
