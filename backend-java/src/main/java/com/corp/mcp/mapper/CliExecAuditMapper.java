package com.corp.mcp.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.corp.mcp.entity.CliExecAudit;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface CliExecAuditMapper extends BaseMapper<CliExecAudit> {
    @Select("SELECT cli_code AS assetCode, LEFT(created_at, 10) AS day, policy_decision AS decision, exit_code AS exitCode, COUNT(*) AS cnt " +
            "FROM cli_exec_audit WHERE created_at >= #{since} " +
            "GROUP BY cli_code, LEFT(created_at, 10), policy_decision, exit_code")
    List<Map<String, Object>> aggregateRecentByCli(@Param("since") String since);
}
