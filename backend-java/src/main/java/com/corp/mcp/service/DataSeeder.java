package com.corp.mcp.service;

import com.corp.mcp.entity.*;
import com.corp.mcp.mapper.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class DataSeeder implements CommandLineRunner {
    private final McpServiceMapper mcpMapper;
    private final McpOrderMapper orderMapper;
    private final McpSubscriptionMapper subMapper;
    private final McpAuditLogMapper auditMapper;
    private final WfProcessDefMapper wfDefMapper;

    public DataSeeder(McpServiceMapper mcpMapper, McpOrderMapper orderMapper,
                      McpSubscriptionMapper subMapper, McpAuditLogMapper auditMapper,
                      WfProcessDefMapper wfDefMapper) {
        this.mcpMapper = mcpMapper;
        this.orderMapper = orderMapper;
        this.subMapper = subMapper;
        this.auditMapper = auditMapper;
        this.wfDefMapper = wfDefMapper;
    }

    @Override
    public void run(String... args) {
        if (mcpMapper.selectCount(null) == 0) {
            seedMcps();
        }
        if (orderMapper.selectCount(null) == 0) {
            seedOrders();
        }
        if (subMapper.selectCount(null) == 0) {
            seedSubscriptions();
        }
        if (auditMapper.selectCount(null) == 0) {
            seedAudits();
        }
        if (wfDefMapper.selectCount(null) == 0) {
            seedWorkflows();
        }
    }

    private void seedMcps() {
        McpService m1 = new McpService();
        m1.setMcpCode("M0060100021");
        m1.setAppCode("00601001");
        m1.setOrgName("信息技术中心 · 能力运营");
        m1.setNameEn("order-business-mcp");
        m1.setNameCn("综合业务查询办理 MCP");
        m1.setInvokeMode("REMOTE");
        m1.setTransportJson("[\"STREAMABLE_HTTP\",\"SSE\"]");
        m1.setAuthMode("OAUTH21_OR_BEARER");
        m1.setIdentityMode("OBO_TOKEN_EXCHANGE");
        m1.setCategoryId("marketing");
        m1.setCategoryName("业务与营销支撑");
        m1.setTagsJson("[\"查询类\",\"办理类\",\"高并发\"]");
        m1.setFeatured(true);
        m1.setHealth("HEALTHY");
        m1.setStatus("PUBLISHED");
        m1.setMarketStatus("LISTED");
        m1.setTrialEnabled(true);
        m1.setTrialHours(2);
        m1.setTrialQuota(25);
        m1.setEndpoint("https://order-00601001.app.corp.internal:8443/mcp");
        m1.setTimeoutMs(15000);
        m1.setMaxQps(500);
        m1.setIconText("业");
        m1.setIconBg("#DBEAFE");
        m1.setIconColor("#1D4ED8");
        m1.setSummary("支持企业用户已订购套餐查询、业务办理及状态核验，高并发多活网关接入，内置 OBO 令牌隔离与高危 HITL 确认。");
        m1.setUsageMd("1. 申请试用或正式授权获取专属 Endpoint 与 Bearer Token。\n2. 在 Cursor / 内部智能体平台粘贴右侧 JSON 配置即可调用。");
        m1.setToolsJson("[{\"toolName\":\"order-business-query\",\"toolCnName\":\"已订购业务查询\",\"riskLevel\":\"READ_ONLY\",\"desc\":\"实时查询指定用户已办理的套餐及活动状态。\"},{\"toolName\":\"account-balance-adjust\",\"toolCnName\":\"账户调账与退费\",\"riskLevel\":\"HIGH_RISK\",\"desc\":\"涉及资金变动的高危工具，网关拦截并触发人工二次审批确认（HITL）。\"}]");
        m1.setUpdatedAt("2026-12-01");
        mcpMapper.insert(m1);

        McpService m2 = new McpService();
        m2.setMcpCode("M0060100045");
        m2.setAppCode("00601001");
        m2.setOrgName("数据中台 · 可视化团队");
        m2.setNameEn("chart-visual-mcp");
        m2.setNameCn("智能图表处理 MCP");
        m2.setInvokeMode("REMOTE");
        m2.setTransportJson("[\"STREAMABLE_HTTP\",\"SSE\"]");
        m2.setCategoryId("bigdata");
        m2.setCategoryName("大数据与洞察");
        m2.setTagsJson("[\"图表\",\"BI可视化\"]");
        m2.setFeatured(true);
        m2.setHealth("HEALTHY");
        m2.setStatus("PUBLISHED");
        m2.setMarketStatus("LISTED");
        m2.setTrialEnabled(true);
        m2.setTrialHours(2);
        m2.setTrialQuota(25);
        m2.setEndpoint("https://chart-00601001.app.corp.internal:8443/mcp");
        m2.setTimeoutMs(15000);
        m2.setMaxQps(300);
        m2.setIconText("图");
        m2.setIconBg("#D1FAE5");
        m2.setIconColor("#047857");
        m2.setSummary("自动将结构化表格数据生成柱状图、折线图、饼图并返回高清晰度图表链接，适配实验场内联渲染。");
        m2.setUsageMd("直接粘贴 Markdown 表格或 JSON 数组并指定图表类型，MCP 自动完成聚合与渲染。");
        m2.setToolsJson("[{\"toolName\":\"generate_bar_chart\",\"toolCnName\":\"生成柱状图\",\"riskLevel\":\"READ_ONLY\",\"desc\":\"根据分类与数值数组生成对比柱状图。\"}]");
        m2.setUpdatedAt("2026-11-28");
        mcpMapper.insert(m2);

        McpService m3 = new McpService();
        m3.setMcpCode("M5710100001");
        m3.setAppCode("57101004");
        m3.setOrgName("浙江中台 · 数字内容");
        m3.setNameEn("zj-seal-missing-mcp");
        m3.setNameCn("印章缺失视觉检测 MCP");
        m3.setInvokeMode("REMOTE");
        m3.setTransportJson("[\"STREAMABLE_HTTP\"]");
        m3.setCategoryId("ai");
        m3.setCategoryName("AI 智能与大模型");
        m3.setTagsJson("[\"机器视觉\",\"待验证\"]");
        m3.setFeatured(false);
        m3.setHealth("HEALTHY");
        m3.setStatus("PUBLISHING");
        m3.setMarketStatus("UNLISTED");
        m3.setTrialEnabled(true);
        m3.setTrialHours(2);
        m3.setTrialQuota(25);
        m3.setEndpoint("https://zj-seal.app.corp.internal:8443/mcp");
        m3.setTimeoutMs(15000);
        m3.setMaxQps(100);
        m3.setIconText("印");
        m3.setIconBg("#FCE7F3");
        m3.setIconColor("#BE185D");
        m3.setSummary("基于 CV 大模型自动检测扫描件合同中的骑缝章、公章缺失与伪造风险。");
        m3.setUsageMd("传入扫描件影像 URL 返回检测框坐标与合规结论。");
        m3.setToolsJson("[{\"toolName\":\"detect_seal_missing\",\"toolCnName\":\"印章缺失检测\",\"riskLevel\":\"READ_ONLY\",\"desc\":\"检测 PDF/图片中的印章完整性。\"}]");
        m3.setUpdatedAt("2026-12-04");
        mcpMapper.insert(m3);
    }

    private void seedOrders() {
        McpOrder o1 = new McpOrder();
        o1.setOrderNo("MPB20261204001");
        o1.setOrderType("PUBLISH_VERIFY");
        o1.setTitle("Remote 发布与连通性验证 · 印章缺失视觉检测 MCP");
        o1.setMcpCode("M5710100001");
        o1.setApplicantId("u_chengong");
        o1.setApplicantName("陈工 (浙江中台)");
        o1.setOrgCode("57101");
        o1.setStatus("PENDING");
        o1.setCreatedAt("2026-12-04 10:15");
        orderMapper.insert(o1);

        McpOrder o2 = new McpOrder();
        o2.setOrderNo("MCH20261204008");
        o2.setOrderType("CHANGE");
        o2.setTitle("服务变更审核 · 综合业务查询办理 MCP (新增工具参数)");
        o2.setMcpCode("M0060100021");
        o2.setApplicantId("u_lina");
        o2.setApplicantName("李娜 (信息技术中心)");
        o2.setOrgCode("00601");
        o2.setStatus("PENDING");
        o2.setImpactedAppsJson("[{\"appCode\":\"00601001\",\"appName\":\"能力交付中心\",\"owner\":\"张伟\"}]");
        o2.setCreatedAt("2026-12-04 11:30");
        orderMapper.insert(o2);
    }

    private void seedSubscriptions() {
        McpSubscription s1 = new McpSubscription();
        s1.setId("SUB1001");
        s1.setMcpCode("M0060100021");
        s1.setGrantType("FORMAL");
        s1.setAppCode("00601001");
        s1.setAppName("能力交付中心");
        s1.setUserId("u_zhangwei");
        s1.setAllowedToolsJson("[\"order-business-query\",\"account-balance-adjust\"]");
        s1.setToken("mcp_live_7e3a91c4b2f08d61a9e2c118");
        s1.setExpireAt("2027-12-01");
        s1.setStatus("ACTIVE");
        subMapper.insert(s1);
    }

    private void seedAudits() {
        McpAuditLog a = new McpAuditLog();
        a.setTraceId("tr-9f8a2c41e7b0");
        a.setMessageId("9f8a2c41e7b04d88a120");
        a.setTime("2026-12-04 14:15:02");
        a.setMcpCode("M0060100021");
        a.setMcpName("综合业务查询办理 MCP");
        a.setToolName("order-business-query");
        a.setCaller("00601001 · 能力交付中心");
        a.setAgent("Spring Boot MCP Gateway");
        a.setLatencyMs(142);
        a.setStatus("200 OK");
        a.setReqSummary("{\"ServiceNumber\":\"138****8000\"}");
        a.setRespSummary("{\"BizCode\":\"0000\"}");
        auditMapper.insert(a);
    }

    private void seedWorkflows() {
        WfProcessDef wf = new WfProcessDef();
        wf.setId("WF_GLOBAL_001");
        wf.setProcessKey("wf_mcp_global_publish");
        wf.setName("平台标准 MCP 发布审批流");
        wf.setDescription("平台全局兜底审批流");
        wf.setScopeType("GLOBAL");
        wf.setScopeId("ALL");
        wf.setScopeLabel("平台全局 · 默认");
        wf.setTriggerEvent("MCP_CREATE_PUBLISH");
        wf.setVersion(3);
        wf.setIsDefault(true);
        wf.setStatus("ACTIVE");
        wf.setChainPreview("机构初审 → [Remote/Local] → 4步探测/安全扫描 → 技术复核 → 自动上架");
        wf.setBpmnXml(BpmnTemplates.STANDARD_XML);
        wf.setCreatedBy("u_zhangwei");
        wf.setCreatedByName("张伟");
        wf.setCreatedAt(LocalDateTime.now());
        wf.setUpdatedAt(LocalDateTime.now());
        wfDefMapper.insert(wf);
    }
}
