package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("iam_user")
public class IamUser {
    @TableId
    private String userId;
    private String empNo;
    private String name;
    private String phoneMasked;
    private String email;
    private String orgId;
    private String orgName;
    private String master4aId;
    private String subAccount;
    private String rolesJson;
    private String expireAt;
    private Integer daysLeft;
    private String status;
    private Boolean builtin;
    private String password;
    private Boolean mustChangePassword;
    private Integer failedLoginAttempts;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long lockedUntil;
    private String patToken;
    private String patGraceOldToken;
    private String patGraceExpireAt;
    private String patStatus;

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getEmpNo() { return empNo; }
    public void setEmpNo(String empNo) { this.empNo = empNo; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPhoneMasked() { return phoneMasked; }
    public void setPhoneMasked(String phoneMasked) { this.phoneMasked = phoneMasked; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getOrgId() { return orgId; }
    public void setOrgId(String orgId) { this.orgId = orgId; }
    public String getOrgName() { return orgName; }
    public void setOrgName(String orgName) { this.orgName = orgName; }
    public String getMaster4aId() { return master4aId; }
    public void setMaster4aId(String master4aId) { this.master4aId = master4aId; }
    public String getSubAccount() { return subAccount; }
    public void setSubAccount(String subAccount) { this.subAccount = subAccount; }
    public String getRolesJson() { return rolesJson; }
    public void setRolesJson(String rolesJson) { this.rolesJson = rolesJson; }
    public String getExpireAt() { return expireAt; }
    public void setExpireAt(String expireAt) { this.expireAt = expireAt; }
    public Integer getDaysLeft() { return daysLeft; }
    public void setDaysLeft(Integer daysLeft) { this.daysLeft = daysLeft; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Boolean getBuiltin() { return builtin; }
    public void setBuiltin(Boolean builtin) { this.builtin = builtin; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public Boolean getMustChangePassword() { return mustChangePassword; }
    public void setMustChangePassword(Boolean mustChangePassword) { this.mustChangePassword = mustChangePassword; }
    public Integer getFailedLoginAttempts() { return failedLoginAttempts; }
    public void setFailedLoginAttempts(Integer failedLoginAttempts) { this.failedLoginAttempts = failedLoginAttempts; }
    public Long getLockedUntil() { return lockedUntil; }
    public void setLockedUntil(Long lockedUntil) { this.lockedUntil = lockedUntil; }
    public String getPatToken() { return patToken; }
    public void setPatToken(String patToken) { this.patToken = patToken; }
    public String getPatGraceOldToken() { return patGraceOldToken; }
    public void setPatGraceOldToken(String patGraceOldToken) { this.patGraceOldToken = patGraceOldToken; }
    public String getPatGraceExpireAt() { return patGraceExpireAt; }
    public void setPatGraceExpireAt(String patGraceExpireAt) { this.patGraceExpireAt = patGraceExpireAt; }
    public String getPatStatus() { return patStatus; }
    public void setPatStatus(String patStatus) { this.patStatus = patStatus; }
}
