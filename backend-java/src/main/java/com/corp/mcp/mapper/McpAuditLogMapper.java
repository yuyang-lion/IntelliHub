package com.corp.mcp.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.corp.mcp.entity.McpAuditLog;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

public interface McpAuditLogMapper extends BaseMapper<McpAuditLog> {
    @Select("SELECT mcp_code AS assetCode, LEFT(time, 10) AS day, status AS status, COUNT(*) AS cnt " +
            "FROM mcp_audit_log WHERE time >= #{since} " +
            "GROUP BY mcp_code, LEFT(time, 10), status")
    List<Map<String, Object>> aggregateRecentByMcp(@Param("since") String since);
}
