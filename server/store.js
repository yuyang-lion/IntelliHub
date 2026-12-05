// 企业连接器平台 · 核心数据存储与领域逻辑 (MCP & Skill Registry v2.2)
import crypto from "node:crypto";

export const CATEGORIES = [
  { id: "ai", name: "AI 智能与大模型", code: "01" },
  { id: "security", name: "安全与风控合规", code: "02" },
  { id: "office", name: "智慧办公协同", code: "03" },
  { id: "bigdata", name: "大数据与洞察", code: "04" },
  { id: "marketing", name: "业务与营销支撑", code: "05" },
  { id: "ops", name: "运维与可观测", code: "16" },
  { id: "comm", name: "通信与消息触达", code: "10" },
  { id: "dev", name: "研发与测试工具", code: "15" },
];

export const SKILL_CATEGORIES = [
  { id: "dev", name: "研发与编程辅助" },
  { id: "data", name: "数据分析与可视化" },
  { id: "doc", name: "文档与内容创作" },
  { id: "ops", name: "云网运维与排障" },
  { id: "compliance", name: "法务风控与合规" },
  { id: "office", name: "智慧办公与 SOP" },
];

export const CURRENT_USER = {
  userId: "u_zhangwei",
  name: "张伟",
  phoneMasked: "138****8001",
  orgCode: "00601",
  orgName: "信息技术中心能力运营中心",
  roles: ["PLATFORM_ADMIN", "TECH_REVIEWER", "OPS_VERIFIER", "ORG_ADMIN", "PROVIDER", "KEY_ADMIN"],
};

function genId(prefix) {
  return `${prefix}${Date.now().toString().slice(-6)}${Math.floor(100 + Math.random() * 900)}`;
}

function genToken(prefix = "mcp_live_") {
  return prefix + crypto.randomBytes(12).toString("hex");
}

function maskToken(tok) {
  if (!tok || tok.length < 10) return "****";
  return `${tok.slice(0, 10)}****${tok.slice(-4)}`;
}

export const db = {
  orgs: [
    { orgCode: "00601", orgName: "信息技术中心能力运营中心", deptCode: "006", deptName: "集团数智化部", status: "ACTIVE" },
    { orgCode: "57101", orgName: "浙江中台能力运营中心", deptCode: "571", deptName: "浙江分公司", status: "ACTIVE" },
  ],
  apps: [
    { appCode: "00601001", orgCode: "00601", appName: "能力交付中心", gateway: "集团AMG · 呼池/哈池双活", maxQps: 500, timeoutMs: 15000, keyAdmin: "张伟 (138****8001)", status: "CREATED" },
    { appCode: "00601002", orgCode: "00601", appName: "法务合规智能体应用", gateway: "集团AMG · 郑州节点", maxQps: 200, timeoutMs: 10000, keyAdmin: "李娜 (139****2014)", status: "CREATED" },
    { appCode: "00601003", orgCode: "00601", appName: "全渠道营销助手", gateway: "集团AMG · 宁波节点", maxQps: 800, timeoutMs: 15000, keyAdmin: "王强 (137****9920)", status: "PENDING" },
    { appCode: "57101004", orgCode: "57101", appName: "数字化内容运营平台", gateway: "省分AMG · 杭州节点", maxQps: 300, timeoutMs: 12000, keyAdmin: "陈工 (135****6102)", status: "CREATED" },
  ],
  mcps: [
    {
      mcpCode: "M0060100021",
      appCode: "00601001",
      orgName: "信息技术中心 · 能力运营",
      nameEn: "order-business-mcp",
      nameCn: "综合业务查询办理 MCP",
      invokeMode: "REMOTE",
      transport: ["STREAMABLE_HTTP", "SSE"],
      authMode: "OAUTH21_OR_BEARER",
      identityMode: "OBO_TOKEN_EXCHANGE",
      categoryId: "marketing",
      categoryName: "业务与营销支撑",
      tags: ["查询类", "办理类", "高并发"],
      featured: true,
      health: "HEALTHY",
      status: "PUBLISHED",
      marketStatus: "LISTED",
      trialEnabled: true,
      trialHours: 2,
      trialQuota: 25,
      endpoint: "https://order-00601001.app.corp.internal:8443/mcp",
      timeoutMs: 15000,
      maxQps: 500,
      updatedAt: "2026-12-01",
      iconText: "业",
      iconBg: "#DBEAFE",
      iconColor: "#1D4ED8",
      summary: "支持企业用户已订购套餐查询、业务办理及状态核验，高并发多活网关接入，内置 OBO 令牌隔离与高危 HITL 确认。",
      usageMd: "1. 申请试用或正式授权获取专属 Endpoint 与 Bearer Token。\n2. 在 Cursor / Cherry Studio / 内部智能体平台粘贴右侧 JSON 配置即可调用。\n3. 高危调账工具将触发网关人工二次确认（HITL）。",
      docs: [{ name: "综合业务查询办理MCP接入与错误码规范_v2.0.docx", size: "1.71 MB" }],
      tools: [
        {
          toolName: "order-business-query",
          toolCnName: "已订购业务查询",
          riskLevel: "READ_ONLY",
          desc: "实时查询指定用户已办理的套餐、增值业务及活动状态。",
          inputSchema: {
            type: "object",
            required: ["x-sg-route-type", "ServiceNumber", "BusiType"],
            properties: {
              "x-sg-route-type": { type: "string", description: "路由类型编码：00-手机号码；01-宽带账号", default: "00" },
              ServiceNumber: { type: "string", description: "11位业务号码", default: "13800138000" },
              BusiType: { type: "string", description: "业务范围：01-全部套餐；02-增值业务", default: "01" },
            },
          },
          requestExample: { "x-sg-route-type": "00", ServiceNumber: "13800138000", BusiType: "01" },
          mockResponse: { BizCode: "0000", BizDesc: "查询成功", ServiceNumber: "138****8000", Packages: [{ ProductId: "P5G001", ProductName: "5G尊享企业流量包", Status: "ACTIVE" }] },
        },
        {
          toolName: "combo-order-submit",
          toolCnName: "综合业务订单受理",
          riskLevel: "WRITE",
          desc: "发起标准化业务套餐变更与受理下单，支持幂等流水号校验。",
          inputSchema: {
            type: "object",
            required: ["ServiceNumber", "ProductId"],
            properties: {
              ServiceNumber: { type: "string", description: "目标业务号码", default: "13800138000" },
              ProductId: { type: "string", description: "订购产品编码", default: "P5G002" },
            },
          },
          requestExample: { ServiceNumber: "13800138000", ProductId: "P5G002" },
          mockResponse: { BizCode: "0000", BizDesc: "受理成功", OrderId: "ORD202612049981" },
        },
        {
          toolName: "account-balance-adjust",
          toolCnName: "账户调账与退费",
          riskLevel: "HIGH_RISK",
          desc: "涉及资金变动的高危工具，网关拦截并触发人工二次审批确认（HITL）。",
          inputSchema: {
            type: "object",
            required: ["ServiceNumber", "AmountYuan", "Reason"],
            properties: {
              ServiceNumber: { type: "string", description: "目标号码", default: "13800138000" },
              AmountYuan: { type: "number", description: "调账金额（元）", default: 200 },
              Reason: { type: "string", description: "调账原因", default: "套餐重复扣费退费" },
            },
          },
          requestExample: { ServiceNumber: "13800138000", AmountYuan: 200, Reason: "套餐重复扣费退费" },
          mockResponse: { BizCode: "0000", BizDesc: "人工确认通过，调账已完成", AdjustId: "ADJ20261204007" },
        },
      ],
    },
    {
      mcpCode: "M0060100045",
      appCode: "00601001",
      orgName: "数据中台 · 可视化团队",
      nameEn: "chart-visual-mcp",
      nameCn: "智能图表处理 MCP",
      invokeMode: "REMOTE",
      transport: ["STREAMABLE_HTTP", "SSE"],
      authMode: "OAUTH21_OR_BEARER",
      identityMode: "PLATFORM_UNIFIED",
      categoryId: "bigdata",
      categoryName: "大数据与洞察",
      tags: ["图表", "BI可视化"],
      featured: true,
      health: "HEALTHY",
      status: "PUBLISHED",
      marketStatus: "LISTED",
      trialEnabled: true,
      trialHours: 2,
      trialQuota: 25,
      endpoint: "https://chart-00601001.app.corp.internal:8443/mcp",
      timeoutMs: 15000,
      maxQps: 300,
      updatedAt: "2026-11-28",
      iconText: "图",
      iconBg: "#D1FAE5",
      iconColor: "#047857",
      summary: "自动将结构化表格数据生成柱状图、折线图、饼图并返回高清晰度图表链接，适配实验场内联渲染。",
      usageMd: "直接粘贴 Markdown 表格或 JSON 数组并指定图表类型，MCP 自动完成聚合与渲染。",
      docs: [{ name: "智能图表处理MCP使用手册.docx", size: "980 KB" }],
      tools: [
        {
          toolName: "generate_bar_chart",
          toolCnName: "生成柱状图",
          riskLevel: "READ_ONLY",
          desc: "根据分类与数值数组生成横向或纵向对比柱状图。",
          inputSchema: {
            type: "object",
            required: ["title", "data"],
            properties: {
              title: { type: "string", description: "图表标题", default: "各业务线调用量对比" },
              data: { type: "string", description: "JSON 数据数组", default: '[{"label":"智慧办公","value":146.7},{"label":"营销支撑","value":118.2}]' },
            },
          },
          requestExample: { title: "各业务线调用量对比", data: '[{"label":"智慧办公","value":146.7},{"label":"营销支撑","value":118.2}]' },
          mockResponse: { status: "success", chartType: "bar", imageUrl: "https://charts.corp.internal/r/bar_20261204.png" },
        },
      ],
    },
    {
      mcpCode: "M0060100062",
      appCode: "00601001",
      orgName: "云网运维中心",
      nameEn: "aiops-alarm-mcp",
      nameCn: "运维告警与排障 MCP",
      invokeMode: "REMOTE",
      transport: ["SSE"],
      authMode: "OAUTH21_OR_BEARER",
      identityMode: "PLATFORM_UNIFIED",
      categoryId: "ops",
      categoryName: "运维与可观测",
      tags: ["AIOps", "告警排障"],
      featured: true,
      health: "HEALTHY",
      status: "PUBLISHED",
      marketStatus: "LISTED",
      trialEnabled: true,
      trialHours: 2,
      trialQuota: 25,
      endpoint: "https://aiops-00601001.app.corp.internal:8443/sse",
      timeoutMs: 20000,
      maxQps: 200,
      updatedAt: "2026-11-22",
      iconText: "维",
      iconBg: "#FEF3C7",
      iconColor: "#B45309",
      summary: "聚合监控告警查询、日志溯源与自动化巡检工具，助力智能运维排障与根因定位。",
      usageMd: "支持按服务名、集群名与时间窗拉取 P0/P1 告警并关联链路日志。",
      docs: [],
      tools: [
        {
          toolName: "query_active_alarms",
          toolCnName: "查询活跃告警",
          riskLevel: "READ_ONLY",
          desc: "查询指定微服务或网关集群当前未恢复的告警列表。",
          inputSchema: {
            type: "object",
            required: ["cluster"],
            properties: { cluster: { type: "string", description: "集群名称", default: "prod-mcp-gw-hz" } },
          },
          requestExample: { cluster: "prod-mcp-gw-hz" },
          mockResponse: { cluster: "prod-mcp-gw-hz", activeCount: 1, alarms: [{ level: "P2", msg: "证书 zj-seal 将在 21 天后到期" }] },
        },
      ],
    },
    {
      mcpCode: "M0060100074",
      appCode: "00601002",
      orgName: "法务与风控中心",
      nameEn: "contract-compliance-mcp",
      nameCn: "合同与文本合规审查 MCP",
      invokeMode: "REMOTE",
      transport: ["STREAMABLE_HTTP"],
      authMode: "OAUTH21_OR_BEARER",
      identityMode: "OBO_TOKEN_EXCHANGE",
      categoryId: "security",
      categoryName: "安全与风控合规",
      tags: ["DLP脱敏", "法务审查"],
      featured: false,
      health: "HEALTHY",
      status: "PUBLISHED",
      marketStatus: "LISTED",
      trialEnabled: true,
      trialHours: 2,
      trialQuota: 25,
      endpoint: "https://legal-00601002.app.corp.internal:8443/mcp",
      timeoutMs: 15000,
      maxQps: 150,
      updatedAt: "2026-11-18",
      iconText: "审",
      iconBg: "#EDE9FE",
      iconColor: "#6D28D9",
      summary: "提供条款比对、风险点抽取及敏感词合规核查能力，响应自动开启网关 DLP 脱敏防护。",
      usageMd: "传入合同段落文本即可返回风险等级、条款建议与脱敏后摘要。",
      docs: [],
      tools: [
        {
          toolName: "review_contract_clause",
          toolCnName: "合同条款合规核查",
          riskLevel: "READ_ONLY",
          desc: "识别合同文本中的违约责任不对等与合规风险条款。",
          inputSchema: {
            type: "object",
            required: ["clauseText"],
            properties: { clauseText: { type: "string", description: "合同条款文本", default: "乙方逾期交付每日按合同总额5%支付违约金" } },
          },
          requestExample: { clauseText: "乙方逾期交付每日按合同总额5%支付违约金" },
          mockResponse: { riskScore: 82, riskLevel: "HIGH", suggestion: "日违约金 5% 明显过高，建议调整为 0.05%–0.1%" },
        },
      ],
    },
    {
      mcpCode: "M0060100082",
      appCode: "00601001",
      orgName: "终端研发效能组",
      nameEn: "local-desktop-files-mcp",
      nameCn: "本地桌面文件助手 MCP",
      invokeMode: "LOCAL",
      transport: ["STDIO"],
      authMode: "LOCAL_SELF",
      identityMode: "NONE",
      categoryId: "office",
      categoryName: "智慧办公协同",
      tags: ["本地制品", "安全扫描通过"],
      featured: false,
      health: "HEALTHY",
      status: "PUBLISHED",
      marketStatus: "LISTED",
      trialEnabled: false,
      trialHours: 0,
      trialQuota: 0,
      artifact: { fileName: "local-desktop-files-mcp-v1.4.2.zip", size: "2.48 MB", sha256: "e8f9a1c34d89b720...91a4", scanStatus: "磐舟安全扫描通过 (0高危)" },
      updatedAt: "2026-11-10",
      iconText: "档",
      iconBg: "#E0F2FE",
      iconColor: "#0369A1",
      summary: "支持检索本地文件、解析 Office 文档并安全打开桌面应用，已通过企业磐舟代码安全扫描。",
      usageMd: "申请正式授权后下载 Zip 制品包解压至本地，按 JSON 模板配置到桌面客户端即可使用。",
      docs: [{ name: "本地MCP安全配置指南.pdf", size: "620 KB" }],
      tools: [
        { toolName: "search_files", toolCnName: "查找本地文件", riskLevel: "READ_ONLY", desc: "按关键字或扩展名检索本地授权目录文件。", inputSchema: { type: "object", properties: { keyword: { type: "string", description: "文件名关键词" } } } },
      ],
    },
    {
      mcpCode: "M5710100001",
      appCode: "57101004",
      orgName: "浙江中台 · 数字内容",
      nameEn: "zj-seal-missing-mcp",
      nameCn: "印章缺失视觉检测 MCP",
      invokeMode: "REMOTE",
      transport: ["STREAMABLE_HTTP"],
      authMode: "OAUTH21_OR_BEARER",
      identityMode: "PLATFORM_UNIFIED",
      categoryId: "ai",
      categoryName: "AI 智能与大模型",
      tags: ["机器视觉", "待验证"],
      featured: false,
      health: "HEALTHY",
      status: "PUBLISHING",
      marketStatus: "UNLISTED",
      trialEnabled: true,
      trialHours: 2,
      trialQuota: 25,
      endpoint: "https://zj-seal.app.corp.internal:8443/mcp",
      timeoutMs: 15000,
      maxQps: 100,
      updatedAt: "2026-12-04",
      iconText: "印",
      iconBg: "#FCE7F3",
      iconColor: "#BE185D",
      summary: "基于 CV 大模型自动检测扫描件合同中的骑缝章、公章缺失与伪造风险。",
      usageMd: "传入扫描件影像 URL 返回检测框坐标与合规结论。",
      docs: [],
      tools: [
        { toolName: "detect_seal_missing", toolCnName: "印章缺失检测", riskLevel: "READ_ONLY", desc: "检测 PDF/图片中的印章完整性。", inputSchema: { type: "object", properties: { imageUrl: { type: "string", description: "影像URL" } } } },
      ],
    },
  ],
  subscriptions: [
    {
      id: "SUB1001",
      mcpCode: "M0060100021",
      grantType: "FORMAL",
      appCode: "00601001",
      appName: "能力交付中心",
      userId: "u_zhangwei",
      allowedTools: ["order-business-query", "combo-order-submit", "account-balance-adjust"],
      token: "mcp_live_7e3a91c4b2f08d61a9e2c118",
      graceOldToken: "mcp_live_old_4a12b88c0091e2f1",
      graceExpireAt: new Date(Date.now() + 22 * 3600 * 1000).toISOString(),
      expireAt: "2027-12-01",
      status: "ACTIVE",
    },
    {
      id: "SUB1002",
      mcpCode: "M0060100045",
      grantType: "FORMAL",
      appCode: "00601001",
      appName: "能力交付中心",
      userId: "u_zhangwei",
      allowedTools: ["generate_bar_chart"],
      token: "mcp_live_2d8c55f190ae4b77c3119a04",
      graceOldToken: null,
      graceExpireAt: null,
      expireAt: "2027-10-15",
      status: "ACTIVE",
    },
    {
      id: "SUB1003",
      mcpCode: "M0060100062",
      grantType: "TRIAL",
      appCode: null,
      appName: "当前个人试用",
      userId: "u_zhangwei",
      allowedTools: ["query_active_alarms"],
      token: "mcp_trial_9f8a2c41e7b04d88a120",
      remainingQuota: 18,
      totalQuota: 25,
      expireAt: new Date(Date.now() + 102 * 60 * 1000).toISOString(),
      status: "ACTIVE",
    },
  ],
  orders: [
    {
      orderNo: "MPB20261204001",
      orderType: "PUBLISH_VERIFY",
      title: "Remote 发布与连通性验证 · 印章缺失视觉检测 MCP",
      mcpCode: "M5710100001",
      applicantId: "u_chengong",
      applicantName: "陈工 (浙江中台)",
      orgCode: "57101",
      status: "PENDING",
      createdAt: "2026-12-04 10:15",
      probeReport: null,
      impactedApps: [],
    },
    {
      orderNo: "MCH20261204008",
      orderType: "CHANGE",
      title: "服务变更审核 · 综合业务查询办理 MCP (新增工具参数)",
      mcpCode: "M0060100021",
      applicantId: "u_lina",
      applicantName: "李娜 (信息技术中心)",
      orgCode: "00601",
      status: "PENDING",
      createdAt: "2026-12-04 11:30",
      impactedApps: [
        { appCode: "00601001", appName: "能力交付中心", owner: "张伟" },
        { appCode: "00601002", appName: "法务合规智能体应用", owner: "李娜" },
      ],
    },
    {
      orderNo: "MAU20261204015",
      orderType: "SUBSCRIBE",
      title: "正式授权审批 · 合同合规审查 MCP → 法务合规智能体应用",
      mcpCode: "M0060100074",
      appCode: "00601002",
      allowedTools: ["review_contract_clause"],
      applicantId: "u_lina",
      applicantName: "李娜 (法务风控)",
      orgCode: "00601",
      status: "PENDING",
      createdAt: "2026-12-04 13:20",
      reason: "用于法务 AI 助手自动审查供应商标准采购合同条款。",
    },
    {
      orderNo: "SKP20261204003",
      orderType: "SKILL_PUBLISH",
      title: "Skill 发布与安全扫描审核 · 浙江中台印章核验自动化 Skill",
      skillCode: "S5710100007",
      mcpCode: "S5710100007",
      applicantId: "u_chengong",
      applicantName: "陈工 (浙江中台)",
      orgCode: "57101",
      status: "PENDING",
      createdAt: "2026-12-04 14:05",
      reason: "已完成磐舟 Prompt 注入与脚本安全扫描（0 高危），申请上架至企业 Skill 广场。",
    },
  ],
  // ===================== Skill 连接器资产库 (参考 ModelScope Skills 标准) =====================
  skills: [
    {
      skillCode: "S0060100001",
      slug: "@corp/sql-insight-analyst",
      nameCn: "企业数据洞察与 BI 报告生成 Skill",
      orgName: "数据中台 · BI 洞察组",
      author: "李明",
      categoryId: "data",
      categoryName: "数据分析与可视化",
      version: "v1.4.0",
      license: "Enterprise Internal",
      featured: true,
      official: true,
      status: "PUBLISHED",
      marketStatus: "LISTED",
      installs: 3842,
      stars: 412,
      updatedAt: "2026-12-03",
      iconText: "数",
      iconBg: "#EDE9FE",
      iconColor: "#6D28D9",
      summary: "封装企业数仓指标口径、SQL 规范与可视化图表 SOP，自动联动「智能图表处理 MCP」输出结构化 BI 经营洞察报告。",
      triggerDesc: "当用户要求分析经营指标、撰写 SQL 查询、对比各业务线调用量或生成可视化周报/月报时触发。",
      tags: ["BI洞察", "SQL规范", "MCP联动", "渐进式披露"],
      compatibleAgents: ["Cursor", "Claude Code", "Antigravity", "Dify", "Gemini CLI"],
      boundMcps: ["M0060100045"],
      securityScan: {
        status: "PASSED",
        engine: "磐舟 Skill 安全扫描引擎 v3.2",
        promptInjectionRisk: "0 高危",
        scriptRisk: "0 越权命令",
        sha256: "a94f81c2e70d4b31...8f2c",
        scannedAt: "2026-12-03 18:20",
      },
      versions: [
        { version: "v1.4.0", date: "2026-12-03", notes: "新增智能图表处理 MCP 联动模板与口径校验脚本" },
        { version: "v1.3.0", date: "2026-11-18", notes: "支持渐进式披露 references/kpi-glossary.md" },
        { version: "v1.0.0", date: "2026-10-12", notes: "首个企业正式版发布" },
      ],
      files: [
        {
          path: "SKILL.md",
          type: "markdown",
          size: "3.4 KB",
          content: `---
name: sql-insight-analyst
slug: "@corp/sql-insight-analyst"
version: 1.4.0
description: 企业数据洞察与 BI 报告生成技能。当用户需要分析业务指标、编写规范 SQL 或生成可视化图表报告时激活。
required_mcps:
  - M0060100045 (chart-visual-mcp)
compatible_agents: [Cursor, Claude Code, Antigravity, Dify, Gemini CLI]
---

# 企业数据洞察与 BI 报告生成 SOP

## 1. 触发条件与边界
- **适用场景**：月度经营分析、多业务线指标对比、SQL 口径核查、柱状图/趋势图自动渲染。
- **禁止事项**：严禁在未脱敏情况下输出原始客户手机号、身份证号等 PII 字段。

## 2. 标准执行工作流（渐进式披露）
1. **口径对齐**：优先读取 \`references/kpi-glossary.md\` 确认指标计算公式与时间粒度。
2. **数据校验**：执行查询前按 \`references/sql-style-guide.md\` 强制添加分区过滤条件。
3. **图表渲染**：调用关联的 \`chart-visual-mcp\` (\`generate_bar_chart\`) 生成可视化图表。
4. **报告输出**：套用 \`assets/report-template.md\` 输出「核心结论 → 异常归因 → 行动建议」三段式报告。

## 3. 输出检查清单 (Checklist)
- [ ] 所有数值已标注单位（万次 / 万元 / %）
- [ ] 已执行 \`scripts/validate_chart_json.py\` 校验图表数据结构
- [ ] 已完成敏感字段 DLP 脱敏检查`,
        },
        {
          path: "references/kpi-glossary.md",
          type: "markdown",
          size: "1.8 KB",
          content: `# 企业核心数仓指标口径字典

| 指标名称 | 字段编码 | 标准口径 |
| --- | --- | --- |
| 月均活跃调用量 | \`monthly_mcp_calls\` | 剔除健康检查与内部拨测后的有效 JSON-RPC 调用总数 |
| 网关 P99 附加延迟 | \`gw_p99_overhead_ms\` | 请求进入 AMG 网关到转发至后端的纯网关耗时 P99 |
| 一次解决率 (FCR) | \`fcr_rate\` | 首次 AI 对话即闭环且 24h 内无人工转接的占比 |`,
        },
        {
          path: "references/sql-style-guide.md",
          type: "markdown",
          size: "1.2 KB",
          content: `# 数仓 SQL 编写安全规范
1. 所有大表查询必须显式声明 \`dt >= 'YYYY-MM-DD'\` 分区条件。
2. 禁止使用 \`SELECT *\`，仅拉取分析必需列。
3. 涉及用户标识字段统一通过 \`mask_phone(service_no)\` 脱敏输出。`,
        },
        {
          path: "scripts/validate_chart_json.py",
          type: "python",
          size: "0.9 KB",
          content: `#!/usr/bin/env python3
"""校验传入 chart-visual-mcp 的 JSON 数组格式是否合法"""
import json, sys

def validate(raw: str) -> bool:
    data = json.loads(raw)
    assert isinstance(data, list) and len(data) > 0, "必须为非空数组"
    for item in data:
        assert "label" in item and isinstance(item.get("value"), (int, float))
    return True

if __name__ == "__main__":
    print("OK" if validate(sys.stdin.read()) else "INVALID")`,
        },
        {
          path: "assets/report-template.md",
          type: "markdown",
          size: "0.7 KB",
          content: `# {{周期}} 经营洞察分析报告

## 一、核心指标概览
> 摘要一句话结论...

## 二、分业务线对比可视化
{{CHART_BLOCK}}

## 三、根因拆解与改进建议
1. ...`,
        },
      ],
    },
    {
      skillCode: "S0060100002",
      slug: "@corp/contract-risk-auditor",
      nameCn: "合同条款智能风控审查 Skill",
      orgName: "法务与风控中心",
      author: "李娜",
      categoryId: "compliance",
      categoryName: "法务风控与合规",
      version: "v2.1.0",
      license: "Enterprise Internal",
      featured: true,
      official: true,
      status: "PUBLISHED",
      marketStatus: "LISTED",
      installs: 2619,
      stars: 328,
      updatedAt: "2026-12-01",
      iconText: "法",
      iconBg: "#FCE7F3",
      iconColor: "#BE185D",
      summary: "内置企业采购/政企合同红线条款库与分级审查清单，联动「合同与文本合规审查 MCP」自动识别违约金失衡、知识产权归属与合规风险。",
      triggerDesc: "当用户上传合同片段、要求审查供应商协议条款或起草法务修改意见时触发。",
      tags: ["法务合规", "红线审查", "DLP脱敏", "MCP联动"],
      compatibleAgents: ["Cursor", "Claude Code", "Dify", "Antigravity"],
      boundMcps: ["M0060100074"],
      securityScan: {
        status: "PASSED",
        engine: "磐舟 Skill 安全扫描引擎 v3.2",
        promptInjectionRisk: "0 高危",
        scriptRisk: "纯声明式 SOP",
        sha256: "c31e90b4f21a7d88...11e9",
        scannedAt: "2026-12-01 11:10",
      },
      versions: [
        { version: "v2.1.0", date: "2026-12-01", notes: "补充 2026 版政企数据安全附则红线条款" },
        { version: "v2.0.0", date: "2026-11-05", notes: "接入 contract-compliance-mcp 自动打分" },
      ],
      files: [
        {
          path: "SKILL.md",
          type: "markdown",
          size: "2.9 KB",
          content: `---
name: contract-risk-auditor
slug: "@corp/contract-risk-auditor"
version: 2.1.0
description: 企业合同条款智能风控审查技能。识别违约责任不对等、数据合规与知识产权风险并输出修订建议。
required_mcps:
  - M0060100074 (contract-compliance-mcp)
---

# 合同风控审查标准作业程序 (SOP)

## 1. 审查步骤
1. 加载 \`references/redline-clauses.md\` 对照企业十大红线条款。
2. 逐段调用 \`contract-compliance-mcp\` 的 \`review_contract_clause\` 工具获取风险评分。
3. 将高危（RiskScore ≥ 75）条款标记为 🔴 必改项，中危标记为 🟡 建议协商项。
4. 按 \`assets/audit-summary-template.md\` 输出可直接发给法务复核的批注表格。`,
        },
        {
          path: "references/redline-clauses.md",
          type: "markdown",
          size: "1.5 KB",
          content: `# 企业合同十大合规红线
1. **违约金上限**：日违约金不得超过合同总额的 0.1%，累计上限不超过 10%。
2. **数据主权**：所有企业业务数据及衍生模型归属甲方，乙方不得留存副本。
3. **单方解约权**：严禁约定乙方可无条件单方中止核心生产系统运维服务。`,
        },
        {
          path: "assets/audit-summary-template.md",
          type: "markdown",
          size: "0.6 KB",
          content: `| 条款序号 | 风险等级 | 原文摘要 | 风险说明 | 推荐修订措辞 |
| --- | --- | --- | --- | --- |`,
        },
      ],
    },
    {
      skillCode: "S0060100003",
      slug: "@corp/aiops-incident-triage",
      nameCn: "P0/P1 故障应急定位与根因分析 Skill",
      orgName: "云网运维中心",
      author: "赵敏",
      categoryId: "ops",
      categoryName: "云网运维与排障",
      version: "v1.6.2",
      license: "Enterprise Internal",
      featured: true,
      official: true,
      status: "PUBLISHED",
      marketStatus: "LISTED",
      installs: 2180,
      stars: 295,
      updatedAt: "2026-11-29",
      iconText: "障",
      iconBg: "#FEF3C7",
      iconColor: "#B45309",
      summary: "标准化 SRE 应急响应手册，联动「运维告警与排障 MCP」拉取集群活跃告警与链路 Trace，5 分钟内定位变更回滚点并生成复盘报告。",
      triggerDesc: "当出现线上告警、网关超时、证书到期预警或 P0/P1 故障排障时触发。",
      tags: ["AIOps", "SRE手册", "根因分析", "MCP联动"],
      compatibleAgents: ["Cursor", "Claude Code", "Antigravity", "Gemini CLI"],
      boundMcps: ["M0060100062"],
      securityScan: {
        status: "PASSED",
        engine: "磐舟 Skill 安全扫描引擎 v3.2",
        promptInjectionRisk: "0 高危",
        scriptRisk: "仅只读诊断命令",
        sha256: "f72a19d80c41e552...44b0",
        scannedAt: "2026-11-29 16:40",
      },
      versions: [
        { version: "v1.6.2", date: "2026-11-29", notes: "新增 TLS 证书到期预警自动诊断分支" },
      ],
      files: [
        {
          path: "SKILL.md",
          type: "markdown",
          size: "2.6 KB",
          content: `---
name: aiops-incident-triage
slug: "@corp/aiops-incident-triage"
version: 1.6.2
description: P0/P1 线上故障应急排障与根因分析 SOP，联动运维告警 MCP 快速定位异常。
required_mcps:
  - M0060100062 (aiops-alarm-mcp)
---

# 故障应急排障 SOP

1. **拉取现场**：调用 \`aiops-alarm-mcp/query_active_alarms\` 获取目标集群未恢复告警。
2. **止血优先**：参照 \`references/runbook-k8s.md\` 判断是否需触发流量摘除或灰度回滚。
3. **只读取证**：严禁自动执行重启/删除等写命令，所有变更必须经值班长 HITL 确认。`,
        },
        {
          path: "references/runbook-k8s.md",
          type: "markdown",
          size: "1.4 KB",
          content: `# 网关与容器集群应急止血手册
- **502/504 突增**：优先核查上游连接池与证书有效期。
- **P99 延迟飙升**：检查 OBO 令牌缓存命中率及下游超时配置。`,
        },
        {
          path: "scripts/collect_trace.sh",
          type: "shell",
          size: "0.5 KB",
          content: `#!/usr/bin/env bash
# 只读采集指定 TraceID 的网关日志摘要
TRACE_ID="$1"
echo "[INFO] Collecting read-only trace summary for: \${TRACE_ID:-latest}"`,
        },
      ],
    },
    {
      skillCode: "S0060100004",
      slug: "@corp/enterprise-code-reviewer",
      nameCn: "企业级代码安全与规范审查 Skill",
      orgName: "终端研发效能组",
      author: "张伟",
      categoryId: "dev",
      categoryName: "研发与编程辅助",
      version: "v3.0.1",
      license: "Enterprise Internal",
      featured: true,
      official: true,
      status: "PUBLISHED",
      marketStatus: "LISTED",
      installs: 5120,
      stars: 634,
      updatedAt: "2026-12-04",
      iconText: "码",
      iconBg: "#DBEAFE",
      iconColor: "#1D4ED8",
      summary: "深度适配 Cursor / Claude Code / Antigravity，基于 OWASP Top 10 与企业研发红线自动审查 PR 差异、硬编码密钥与并发安全隐患。",
      triggerDesc: "当开发者要求 Code Review、检查 PR 变更、审计代码安全漏洞或优化代码质量时触发。",
      tags: ["CodeReview", "OWASP", "密钥扫描", "研发效能"],
      compatibleAgents: ["Cursor", "Claude Code", "Antigravity", "Gemini CLI"],
      boundMcps: [],
      securityScan: {
        status: "PASSED",
        engine: "磐舟 Skill 安全扫描引擎 v3.2",
        promptInjectionRisk: "0 高危",
        scriptRisk: "0 越权命令",
        sha256: "88d1c44b90e21f7a...90c1",
        scannedAt: "2026-12-04 08:30",
      },
      versions: [
        { version: "v3.0.1", date: "2026-12-04", notes: "增强 Go/Java/Node.js 异步资源泄露与硬编码 Token 检测" },
        { version: "v2.8.0", date: "2026-11-12", notes: "新增前端 XSS 与 CSRF 审查规则" },
      ],
      files: [
        {
          path: "SKILL.md",
          type: "markdown",
          size: "3.1 KB",
          content: `---
name: enterprise-code-reviewer
slug: "@corp/enterprise-code-reviewer"
version: 3.0.1
description: 企业级代码安全与规范审查技能，覆盖 OWASP Top 10、敏感密钥检测与性能反模式。
compatible_agents: [Cursor, Claude Code, Antigravity, Gemini CLI]
---

# 企业级 Code Review 工作流

## 1. 审查优先级
1. **阻断级 (P0)**：硬编码凭证/私钥、SQL 注入、越权访问、命令注入。
2. **高危级 (P1)**：空指针/未捕获异常、资源未关闭、N+1 查询。
3. **建议级 (P2)**：命名规范、圈复杂度过高、缺少单元测试。

## 2. 执行步骤
- 阅读 \`references/owasp-top10-checklist.md\` 逐项核对变更文件。
- 运行 \`scripts/check_secrets.py\` 扫描新增 diff 中是否存在 AK/SK 或 Bearer Token。
- 按「文件:行号 + 严重级别 + 修复补丁」格式输出评审意见。`,
        },
        {
          path: "references/owasp-top10-checklist.md",
          type: "markdown",
          size: "1.6 KB",
          content: `# OWASP Top 10 快速核查清单
- A01 失效的访问控制：所有写接口必须校验租户 orgCode 与 RBAC 权限。
- A03 注入防护：严禁字符串拼接 SQL 或 Shell 命令。
- A07 身份认证缺陷：Session Token 必须支持强制吊销与短期过期。`,
        },
        {
          path: "scripts/check_secrets.py",
          type: "python",
          size: "0.8 KB",
          content: `#!/usr/bin/env python3
import re, sys
PATTERNS = [r"mcp_live_[a-f0-9]{16,}", r"AKIA[0-9A-Z]{16}", r"-----BEGIN PRIVATE KEY-----"]
text = sys.stdin.read()
hits = [p for p in PATTERNS if re.search(p, text)]
print("CLEAN" if not hits else f"FOUND_SECRETS: {hits}")`,
        },
      ],
    },
    {
      skillCode: "S0060100005",
      slug: "@corp/prd-spec-architect",
      nameCn: "PRD 与架构规格说明书撰写 Skill",
      orgName: "信息技术中心 · 架构组",
      author: "周工",
      categoryId: "doc",
      categoryName: "文档与内容创作",
      version: "v1.2.0",
      license: "Enterprise Internal",
      featured: false,
      official: true,
      status: "PUBLISHED",
      marketStatus: "LISTED",
      installs: 1745,
      stars: 218,
      updatedAt: "2026-11-25",
      iconText: "文",
      iconBg: "#E0F2FE",
      iconColor: "#0369A1",
      summary: "内置企业级 PRD 与技术规格说明书（Spec/RFC）标准章节模板，帮助产品与架构师快速产出包含状态机、接口契约与安全合规的完整文档。",
      triggerDesc: "当用户需要撰写 PRD、技术 Spec、架构 RFC 或接口契约设计文档时触发。",
      tags: ["PRD模板", "架构Spec", "文档规范"],
      compatibleAgents: ["Cursor", "Claude Code", "Antigravity", "Dify"],
      boundMcps: [],
      securityScan: {
        status: "PASSED",
        engine: "磐舟 Skill 安全扫描引擎 v3.2",
        promptInjectionRisk: "0 高危",
        scriptRisk: "纯声明式模板",
        sha256: "5b12f9c08a3d6e11...73d2",
        scannedAt: "2026-11-25 10:15",
      },
      versions: [
        { version: "v1.2.0", date: "2026-11-25", notes: "新增企业级 IAM / SoD 合规章节模板" },
      ],
      files: [
        {
          path: "SKILL.md",
          type: "markdown",
          size: "2.1 KB",
          content: `---
name: prd-spec-architect
slug: "@corp/prd-spec-architect"
version: 1.2.0
description: 企业级 PRD 与技术规格说明书撰写技能，确保文档覆盖业务目标、状态机、API 契约与安全合规。
---

# PRD / Spec 撰写规范
1. 先向用户确认目标角色、核心痛点与验收指标。
2. 加载 \`assets/prd-template.md\` 生成结构化大纲。
3. 对所有状态流转补充 Mermaid 状态图，对高敏操作明确标注审批与审计要求。`,
        },
        {
          path: "assets/prd-template.md",
          type: "markdown",
          size: "1.0 KB",
          content: `# {{项目名称}} 产品需求文档 (PRD)
## 1. 背景与目标
## 2. 角色与权限矩阵 (RBAC / SoD)
## 3. 核心功能流程与交互规范
## 4. 非功能性需求（性能 / 安全 / 审计）`,
        },
      ],
    },
    {
      skillCode: "S0060100006",
      slug: "@corp/crm-order-sop-assistant",
      nameCn: "综合业务受理与客户服务 SOP Skill",
      orgName: "信息技术中心 · 能力运营",
      author: "张伟",
      categoryId: "office",
      categoryName: "智慧办公与 SOP",
      version: "v1.5.0",
      license: "Enterprise Internal",
      featured: false,
      official: true,
      status: "PUBLISHED",
      marketStatus: "LISTED",
      installs: 1930,
      stars: 184,
      updatedAt: "2026-12-02",
      iconText: "客",
      iconBg: "#D1FAE5",
      iconColor: "#047857",
      summary: "编排套餐查询、订单变更与退费调账的标准客服作业流，深度联动「综合业务查询办理 MCP」并严格执行高危资金 HITL 二次确认。",
      triggerDesc: "当用户咨询已订购业务套餐、发起套餐办理或申请重复扣费退费调账时触发。",
      tags: ["业务SOP", "HITL护栏", "MCP联动"],
      compatibleAgents: ["Dify", "Cursor", "Antigravity"],
      boundMcps: ["M0060100021"],
      securityScan: {
        status: "PASSED",
        engine: "磐舟 Skill 安全扫描引擎 v3.2",
        promptInjectionRisk: "0 高危",
        scriptRisk: "纯声明式 SOP",
        sha256: "2d77a1c04e89b551...30a8",
        scannedAt: "2026-12-02 15:00",
      },
      versions: [
        { version: "v1.5.0", date: "2026-12-02", notes: "强化退费调账前的金额核验与 HITL 升级说明" },
      ],
      files: [
        {
          path: "SKILL.md",
          type: "markdown",
          size: "2.4 KB",
          content: `---
name: crm-order-sop-assistant
slug: "@corp/crm-order-sop-assistant"
version: 1.5.0
description: 综合业务查询办理与客服受理 SOP 技能，内置资费核验与高危退费 HITL 护栏。
required_mcps:
  - M0060100021 (order-business-mcp)
---

# 客户服务与业务办理 SOP

1. **先查后办**：先调用 \`order-business-query\` 核实用户当前生效套餐。
2. **资费说明**：对照 \`references/tariff-rules.md\` 清晰告知资费生效时间与互斥规则。
3. **高危调账红线**：涉及退费/调账（\`account-balance-adjust\`）必须向用户复述金额与原因，等待网关 HITL 人工放行。`,
        },
        {
          path: "references/tariff-rules.md",
          type: "markdown",
          size: "0.9 KB",
          content: `# 套餐资费与退费核验规则
- 5G 尊享企业流量包：次月生效，支持随时退订。
- 重复扣费退费：单笔 ≤ 500 元可走 AI 辅助发起 + 人工 HITL 审批。`,
        },
      ],
    },
    {
      skillCode: "S5710100007",
      slug: "@zj/seal-audit-workflow",
      nameCn: "浙江中台印章核验自动化 Skill",
      orgName: "浙江中台 · 数字内容",
      author: "陈工",
      categoryId: "compliance",
      categoryName: "法务风控与合规",
      version: "v1.0.0",
      license: "Enterprise Internal",
      featured: false,
      official: false,
      status: "PUBLISHING",
      marketStatus: "UNLISTED",
      installs: 28,
      stars: 9,
      updatedAt: "2026-12-04",
      iconText: "章",
      iconBg: "#FEF2F2",
      iconColor: "#DC2626",
      summary: "联动「印章缺失视觉检测 MCP」自动校验合同扫描件骑缝章与公章完整性，输出结构化核验单（待审批上架）。",
      triggerDesc: "当用户上传合同扫描件并要求检查公章/骑缝章是否缺失时触发。",
      tags: ["印章核验", "待审核", "MCP联动"],
      compatibleAgents: ["Dify", "Cursor", "Antigravity"],
      boundMcps: ["M5710100001"],
      securityScan: {
        status: "PASSED",
        engine: "磐舟 Skill 安全扫描引擎 v3.2",
        promptInjectionRisk: "0 高危",
        scriptRisk: "纯声明式 SOP",
        sha256: "91c4e82a0b5d3f10...66f2",
        scannedAt: "2026-12-04 13:55",
      },
      versions: [
        { version: "v1.0.0", date: "2026-12-04", notes: "首次提交发布审核" },
      ],
      files: [
        {
          path: "SKILL.md",
          type: "markdown",
          size: "1.6 KB",
          content: `---
name: seal-audit-workflow
slug: "@zj/seal-audit-workflow"
version: 1.0.0
description: 自动化校验扫描件公章与骑缝章完整性。
required_mcps:
  - M5710100001 (zj-seal-missing-mcp)
---

# 印章核验 SOP
1. 调用 \`detect_seal_missing\` 获取每页印章检测框。
2. 汇总缺失页码并输出整改通知清单。`,
        },
      ],
    },
  ],
  skillInstalls: [
    { id: "SKI1001", skillCode: "S0060100001", userId: "u_zhangwei", client: "Cursor", installPath: "~/.agents/skills/sql-insight-analyst", installedAt: "2026-12-03 19:10" },
    { id: "SKI1002", skillCode: "S0060100004", userId: "u_zhangwei", client: "Antigravity", installPath: "~/.agents/skills/enterprise-code-reviewer", installedAt: "2026-12-04 09:20" },
  ],
  skillStars: ["S0060100001", "S0060100004"],
  legacyApis: [
    { apiCode: "S10060105227", version: "V1", method: "POST", path: "/api/crm/order/query", cnName: "客户订单查询接口", desc: "根据客户编号查询近半年订单明细", defaultTool: "query_customer_orders", risk: "READ_ONLY" },
    { apiCode: "S10060105277", version: "V1", method: "GET", path: "/api/crm/profile/basic", cnName: "客户基础画像查询", desc: "获取脱敏后的客户星级、在网时长与标签", defaultTool: "get_customer_profile", risk: "READ_ONLY" },
    { apiCode: "S10060105279", version: "V2", method: "POST", path: "/api/crm/ticket/create", cnName: "客服工单创建接口", desc: "自动创建并派发标准化客户服务工单", defaultTool: "create_service_ticket", risk: "WRITE" },
    { apiCode: "S10060105301", version: "V1", method: "POST", path: "/api/oa/meeting/book", cnName: "智慧会议室预定接口", desc: "按时间与参会人数自动检索并预定空闲会议室", defaultTool: "book_meeting_room", risk: "WRITE" },
  ],
  domains: [
    { id: "DOM1", domain: "order-00601001.app.corp.internal", appCode: "00601001", appName: "能力交付中心", ip: "10.248.51.129:8443", certType: "平台标准泛域名 (*.app.corp.internal)", algo: "RSA-2048", daysLeft: 258, expireAt: "2027-08-19" },
    { id: "DOM2", domain: "zj-seal.internal.cmcc.cn", appCode: "57101004", appName: "数字化内容运营平台", ip: "10.212.18.44:443", certType: "自有 CA 证书 (PEM)", algo: "RSA-2048", daysLeft: 21, expireAt: "2026-12-25" },
  ],
  netPolicies: [
    { policyNo: "NET20261204001", orgName: "57101 · 浙江中台", route: "集团MCP网关 → 10.212.18.44 (承载网)", port: "HTTPS : 443", status: "APPROVED", createdAt: "2026-12-01" },
    { policyNo: "NET20261204005", orgName: "00601 · 信息技术中心", route: "集团MCP网关 → 10.248.52.88 (内网)", port: "HTTPS : 8443", status: "PENDING", createdAt: "2026-12-04" },
  ],
  auditLogs: [
    { traceId: "tr-9f8a2c41e7b0", messageId: "9f8a2c41e7b04d88a120", time: "2026-12-04 14:15:02", mcpCode: "M0060100021", mcpName: "综合业务查询办理 MCP", toolName: "order-business-query", caller: "00601001 · 能力交付中心", agent: "聚智客服Agent", latencyMs: 142, status: "200 OK", reqSummary: '{"ServiceNumber":"138****8000","BusiType":"01"}', respSummary: '{"BizCode":"0000","Packages":[...]}' },
    { traceId: "tr-3c1e8b90a4d1", messageId: "3c1e8b90a4d11f22b801", time: "2026-12-04 14:14:48", mcpCode: "M0060100045", mcpName: "智能图表处理 MCP", toolName: "generate_bar_chart", caller: "138****8001 (试用)", agent: "MCP 实验场", latencyMs: 218, status: "200 OK", reqSummary: '{"title":"各业务线调用量对比"}', respSummary: '{"status":"success","chartType":"bar"}' },
    { traceId: "tr-7b44e019c2a8", messageId: "7b44e019c2a88901d410", time: "2026-12-04 14:12:19", mcpCode: "M0060100021", mcpName: "综合业务查询办理 MCP", toolName: "account-balance-adjust", caller: "00601001 · 能力交付中心", agent: "Cursor IDE", latencyMs: 12, status: "403 HITL拦截", reqSummary: '{"AmountYuan":200,"ServiceNumber":"138****8000"}', respSummary: '{"error":"MCP_HITL_REQUIRED"}' },
    { traceId: "tr-1a90d551f3e0", messageId: "1a90d551f3e07c44e992", time: "2026-12-04 14:10:05", mcpCode: "M0060100074", mcpName: "合同合规审查 MCP", toolName: "review_contract_clause", caller: "00601002 · 法务助手", agent: "Dify 工作流", latencyMs: 89, status: "200 (DLP脱敏)", reqSummary: '{"clauseText":"乙方逾期交付..."}', respSummary: '{"riskScore":82,"riskLevel":"HIGH"}' },
  ],
  // ===================== IAM 企业级组织 / 账户 / 角色 / 认证体系 =====================
  orgUnits: [
    { orgId: "000", parentId: null, orgCode: "000", orgName: "集团总部", orgPath: "/000/", type: "GROUP", leader: "集团CTO", memberCount: 1420, source: "OA主数据", lastSync: "2026-12-04 02:00", linkedServiceOrgs: [] },
    { orgId: "006", parentId: "000", orgCode: "006", orgName: "集团数智化部", orgPath: "/000/006/", type: "DEPT", leader: "周主任", memberCount: 286, source: "OA主数据", lastSync: "2026-12-04 02:00", linkedServiceOrgs: ["00601"] },
    { orgId: "00601", parentId: "006", orgCode: "00601", orgName: "信息技术中心", orgPath: "/000/006/00601/", type: "TEAM", leader: "张伟", memberCount: 142, source: "OA主数据", lastSync: "2026-12-04 02:00", linkedServiceOrgs: ["00601"] },
    { orgId: "00602", parentId: "006", orgCode: "00602", orgName: "数据中台研发部", orgPath: "/000/006/00602/", type: "TEAM", leader: "李明", memberCount: 88, source: "OA主数据", lastSync: "2026-12-04 02:00", linkedServiceOrgs: ["00601"] },
    { orgId: "00603", parentId: "006", orgCode: "00603", orgName: "云网运维中心", orgPath: "/000/006/00603/", type: "TEAM", leader: "赵敏", memberCount: 56, source: "OA主数据", lastSync: "2026-12-04 02:00", linkedServiceOrgs: ["00601"] },
    { orgId: "571", parentId: "000", orgCode: "571", orgName: "浙江分公司", orgPath: "/000/571/", type: "PROVINCE", leader: "陈总", memberCount: 410, source: "OA主数据", lastSync: "2026-12-04 02:00", linkedServiceOrgs: ["57101"] },
    { orgId: "531", parentId: "000", orgCode: "531", orgName: "山东分公司", orgPath: "/000/531/", type: "PROVINCE", leader: "孙总", memberCount: 324, source: "OA主数据", lastSync: "2026-12-04 02:00", linkedServiceOrgs: [] },
  ],
  users: [
    { userId: "u_zhangwei", empNo: "E0013001", name: "张伟", phone: "13800138001", phoneMasked: "138****8001", email: "zhangwei@corp.internal", orgId: "00601", orgName: "00601 · 信息技术中心", serviceOrgCode: "00601", master4aId: "zhangwei", subAccount: "zhangwei_01", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "KEY_ADMIN"], expireAt: "2027-10-01", daysLeft: 301, status: "ACTIVE", failedAttempts: 0 },
    { userId: "u_lina", empNo: "E0013042", name: "李娜", phone: "13900132014", phoneMasked: "139****2014", email: "lina@corp.internal", orgId: "00601", orgName: "00601 · 法务合规组", serviceOrgCode: "00601", master4aId: "lina", subAccount: "lina_02", roles: ["PROVIDER"], expireAt: "2026-12-18", daysLeft: 14, status: "EXPIRING", failedAttempts: 0 },
    { userId: "u_chengong", empNo: "E5710088", name: "陈工", phone: "13500136102", phoneMasked: "135****6102", email: "chengong@corp.internal", orgId: "571", orgName: "57101 · 浙江中台", serviceOrgCode: "57101", master4aId: "chengong", subAccount: "chengong_01", roles: ["TECH_REVIEWER", "OPS_VERIFIER"], expireAt: "2027-08-15", daysLeft: 254, status: "ACTIVE", failedAttempts: 0 },
    { userId: "u_wangqiang", empNo: "E0013099", name: "王强", phone: "13700139920", phoneMasked: "137****9920", email: "wangqiang@corp.internal", orgId: "00602", orgName: "00602 · 营销支撑", serviceOrgCode: "00601", master4aId: "wangqiang", subAccount: "wangqiang_03", roles: ["CONSUMER"], expireAt: "2027-06-01", daysLeft: 179, status: "LOCKED", failedAttempts: 5 },
    { userId: "u_auditor", empNo: "E0010009", name: "林审计", phone: "13600130009", phoneMasked: "136****0009", email: "audit@corp.internal", orgId: "000", orgName: "000 · 集团安全审计部", serviceOrgCode: "00601", master4aId: "linaudit", subAccount: "audit_01", roles: ["SECURITY_AUDITOR"], expireAt: "2027-11-30", daysLeft: 361, status: "ACTIVE", failedAttempts: 0 },
  ],
  roles: [
    { roleCode: "PLATFORM_ADMIN", roleName: "平台超级管理员", dataScope: "ALL", builtin: true, desc: "全局配置、组织/账户/IdP 管理与角色授权", permissions: ["P01", "P02", "P03", "P04", "P05", "S01", "S02", "C01", "C02", "C03", "C04", "C05", "C06", "C07", "I01", "I02", "I03", "I04"] },
    { roleCode: "TECH_REVIEWER", roleName: "技术/安全审核员", dataScope: "ALL", builtin: true, desc: "审核 MCP/Skill 发布、变更、上下架与精选标记", permissions: ["P01", "P02", "P03", "P04", "S01", "S02", "C02", "C04", "C06", "C07"] },
    { roleCode: "ORG_ADMIN", roleName: "双平面机构管理员 (244)", dataScope: "SERVICE_ORG", builtin: true, desc: "审批本机构应用申请、管理本机构成员与配额", permissions: ["P01", "P02", "P03", "P04", "P05", "S01", "S02", "C01", "C04", "C06", "I02"] },
    { roleCode: "PROVIDER", roleName: "双平面服务提供者 (219)", dataScope: "SERVICE_ORG", builtin: true, desc: "注册/封装/变更/上下架本机构 MCP 与 Skill 连接器", permissions: ["P01", "P02", "P03", "P04", "P05", "S01", "S02", "C01", "C02", "C03", "C05", "C06", "C07"] },
    { roleCode: "OPS_VERIFIER", roleName: "平台运维/验证人员", dataScope: "ALL", builtin: true, desc: "网关连通性验证、域名证书与网络策略审批", permissions: ["P01", "P02", "S01", "S02", "C04", "C05", "C06"] },
    { roleCode: "SECURITY_AUDITOR", roleName: "独立安全审计员 (只读)", dataScope: "ALL", builtin: true, desc: "独立只读查阅与导出全链路审计日志，与业务角色互斥", permissions: ["C06"] },
  ],
  sodRules: [
    { id: "SOD-001", name: "申请与审批强分离", desc: "同一账号不可同时提交并审批同一工单（应用/MCP发布/正式授权）", action: "BLOCK", enabled: true },
    { id: "SOD-002", name: "密钥管理员与研发提供者分离", desc: "生产高敏机构分配冲突角色时触发安全告警并记录审计", action: "WARN", enabled: true },
    { id: "SOD-003", name: "安全审计员独立只读互斥", desc: "安全审计员严禁兼任服务提供者或平台管理员，保障审计独立性", action: "BLOCK", enabled: true },
  ],
  authProviders: [
    { id: "idp_4a", name: "集团 4A 统一账号平台", protocol: "4A SSO + 主从同步", issuerUrl: "https://4a.corp.internal/oauth", clientId: "mcp-platform-prod", enabled: true, isPrimary: true, lastTest: "2026-12-04 09:00 · 正常 (22ms)" },
    { id: "idp_oidc", name: "企业 OIDC (Keycloak)", protocol: "OAuth 2.1 / OIDC", issuerUrl: "https://sso.corp.internal/realms/mcp", clientId: "mcp-gateway-as", enabled: true, isPrimary: false, lastTest: "2026-12-04 09:00 · 正常 (15ms)" },
    { id: "idp_ldap", name: "企业 LDAP / AD 目录", protocol: "LDAPS 组织同步", issuerUrl: "ldaps://ad.corp.internal:636", clientId: "cn=mcp-sync,dc=corp", enabled: true, isPrimary: false, lastTest: "今日 02:00 同步成功" },
  ],
  gatewayAuthConfig: {
    rfc9728Endpoint: "https://mcp.corp.internal/.well-known/oauth-protected-resource",
    enforcePkce: true,
    defaultObo: true,
    jwtTtlMin: 15,
    maxFailedAttempts: 5,
    lockMinutes: 15,
    maxAccountDays: 365,
    requireMfaHighRisk: true,
  },
  sessions: [
    { sessionId: "SES-9001", userId: "u_zhangwei", userName: "张伟 (E0013001)", loginType: "4A SSO 单点登录", ip: "10.248.12.88", device: "Chrome 131 · macOS", lastActiveAt: "刚刚活跃", token: "ses_demo_active_001", revoked: false },
    { sessionId: "SES-9002", userId: "u_lina", userName: "李娜 (E0013042)", loginType: "短信验证码登录", ip: "10.248.18.41", device: "Edge 131 · Windows", lastActiveAt: "3 分钟前", token: "ses_demo_active_002", revoked: false },
    { sessionId: "SES-9003", userId: "u_chengong", userName: "Cursor-Client (00601001)", loginType: "OAuth 2.1 PKCE", ip: "10.248.33.19", device: "Cursor MCP Client", lastActiveAt: "1 分钟前", token: "ses_demo_active_003", revoked: false },
  ],
};

export function dlpMask(obj) {
  const s = typeof obj === "string" ? obj : JSON.stringify(obj);
  return s.replace(/(1[3-9]\d)\d{4}(\d{4})/g, "$1****$2");
}

export function addAuditLog(entry) {
  const msgId = crypto.randomBytes(10).toString("hex");
  const rec = {
    traceId: `tr-${msgId.slice(0, 12)}`,
    messageId: msgId,
    time: new Date().toISOString().replace("T", " ").slice(0, 19),
    ...entry,
  };
  db.auditLogs.unshift(rec);
  return rec;
}

export { genId, genToken, maskToken };
