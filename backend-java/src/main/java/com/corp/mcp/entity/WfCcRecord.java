package com.corp.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("wf_cc_record")
public class WfCcRecord {
    @TableId
    private String id;
    private String orderNo;
    private String ccFromId;
    private String ccFromName;
    private String ccToId;
    private String ccToName;
    private Boolean isRead;
    private String ccAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public String getCcFromId() { return ccFromId; }
    public void setCcFromId(String ccFromId) { this.ccFromId = ccFromId; }
    public String getCcFromName() { return ccFromName; }
    public void setCcFromName(String ccFromName) { this.ccFromName = ccFromName; }
    public String getCcToId() { return ccToId; }
    public void setCcToId(String ccToId) { this.ccToId = ccToId; }
    public String getCcToName() { return ccToName; }
    public void setCcToName(String ccToName) { this.ccToName = ccToName; }
    public Boolean getIsRead() { return isRead; }
    public void setIsRead(Boolean isRead) { this.isRead = isRead; }
    public String getCcAt() { return ccAt; }
    public void setCcAt(String ccAt) { this.ccAt = ccAt; }
}
