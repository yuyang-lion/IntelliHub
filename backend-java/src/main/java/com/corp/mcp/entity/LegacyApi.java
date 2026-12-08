package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("legacy_api")
public class LegacyApi {
    @TableId
    private String apiCode;
    private String version;
    private String method;
    private String path;
    private String cnName;
    private String description;
    private String defaultTool;
    private String risk;

    public String getApiCode() { return apiCode; }
    public void setApiCode(String apiCode) { this.apiCode = apiCode; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getMethod() { return method; }
    public void setMethod(String method) { this.method = method; }
    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }
    public String getCnName() { return cnName; }
    public void setCnName(String cnName) { this.cnName = cnName; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getDefaultTool() { return defaultTool; }
    public void setDefaultTool(String defaultTool) { this.defaultTool = defaultTool; }
    public String getRisk() { return risk; }
    public void setRisk(String risk) { this.risk = risk; }
}
