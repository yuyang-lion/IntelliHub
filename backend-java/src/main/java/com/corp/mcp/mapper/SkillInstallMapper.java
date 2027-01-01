package com.corp.mcp.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.corp.mcp.entity.SkillInstall;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

public interface SkillInstallMapper extends BaseMapper<SkillInstall> {
    @Select("SELECT skill_code AS assetCode, LEFT(installed_at, 10) AS day, COUNT(*) AS cnt " +
            "FROM skill_install WHERE installed_at >= #{since} " +
            "GROUP BY skill_code, LEFT(installed_at, 10)")
    List<Map<String, Object>> aggregateRecentBySkill(@Param("since") String since);
}
