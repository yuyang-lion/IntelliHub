package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("iam_auth_provider")
public class IamAuthProvider {
    @TableId
    private String id;
    private String name;
    private String protocol;
    private String issuerUrl;
    private String clientId;
    private String clientSecretEnc;
    private String callbackUrl;
    private String attrMappingJson;
    private Boolean webLoginEnabled;
    private Boolean builtin;
    private Boolean enabled;
    private Boolean isPrimary;
    private String lastTest;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getProtocol() { return protocol; }
    public void setProtocol(String protocol) { this.protocol = protocol; }
    public String getIssuerUrl() { return issuerUrl; }
    public void setIssuerUrl(String issuerUrl) { this.issuerUrl = issuerUrl; }
    public String getClientId() { return clientId; }
    public void setClientId(String clientId) { this.clientId = clientId; }
    public String getClientSecretEnc() { return clientSecretEnc; }
    public void setClientSecretEnc(String clientSecretEnc) { this.clientSecretEnc = clientSecretEnc; }
    public String getCallbackUrl() { return callbackUrl; }
    public void setCallbackUrl(String callbackUrl) { this.callbackUrl = callbackUrl; }
    public String getAttrMappingJson() { return attrMappingJson; }
    public void setAttrMappingJson(String attrMappingJson) { this.attrMappingJson = attrMappingJson; }
    public Boolean getWebLoginEnabled() { return webLoginEnabled; }
    public void setWebLoginEnabled(Boolean webLoginEnabled) { this.webLoginEnabled = webLoginEnabled; }
    public Boolean getBuiltin() { return builtin; }
    public void setBuiltin(Boolean builtin) { this.builtin = builtin; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public Boolean getIsPrimary() { return isPrimary; }
    public void setIsPrimary(Boolean isPrimary) { this.isPrimary = isPrimary; }
    public String getLastTest() { return lastTest; }
    public void setLastTest(String lastTest) { this.lastTest = lastTest; }
}
