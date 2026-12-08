# 智枢 IntelliHub —— 企业级 MCP 与技能管理平台

> GitHub 仓库：<https://github.com/yuyang-lion/IntelliHub>

**智枢（IntelliHub）**是面向企业的 MCP 与 AI Skill 统一治理与分发平台（Vue 3 + Spring Boot 3 + MyBatis-Plus + MySQL + BPMN 2.0），覆盖能力发现、安全审批、OAuth 2.1 / OBO 网关鉴权、Skill 渐进式披露分发、AI 双引擎实验场与全链路可观测审计。

## 启动方式

### 本地单端口一键构建启动
```bash
./scripts/build-and-start.sh
# 访问 http://127.0.0.1:8080
```

### Docker Compose 启动
```bash
docker compose up -d --build
# 访问 http://127.0.0.1:8080
```

## 已完整实现的 11 大功能模块与核心交互

### 门户侧（Portal）
- **P01 MCP 广场首页**：全局实时检索、分类导航（我的服务 / 精选服务 / 全部服务 / 业务分类）、Remote/Local & Streamable HTTP/SSE 筛选、服务健康状态卡片。
- **P02 MCP 服务详情与订购**：Markdown 说明、Tools 列表（含只读/写操作/高危 HITL 标签）、**P02-M1 参数 Schema 抽屉**、**P02-M3 自助试用确认弹窗**、**P02-M2 正式授权工单弹窗**（含工具白名单多选、线上审批/短信核验双路径）、JSON 接入配置一键复制。
- **P03 工具在线测试（Tool Inspector）**：选择试用或正式凭证、表单/Raw JSON 双向切换、一键填充示例、真实调用并扣减试用配额、高危工具 HITL 二次确认、展示耗时与 `x-sg-mcp-message-id`。
- **P04 MCP 实验场（AI Playground）**：多模型切换、多选挂载 1–5 个 Remote MCP、流式工具调用卡片展开、内联柱状图渲染、高危调账意图触发 **P04-M1 HITL 人工确认放行/拦截**。
- **P05 我的服务与凭证中心**：试用/正式授权管理、**24 小时双活密钥轮换（Rotate）**（新密钥一次性明文弹窗展示）与紧急吊销（Revoke）。

### 管控运营侧（Console）
- **C01 机构与应用管理**：多租户服务机构概览、应用列表与「+ 新增应用」表单（密钥管理员绑定、QPS 上限）。
- **C02 MCP 服务管理 & C02-F 分步注册表单**：全生命周期状态流转（草稿 → 已创建 → 发布中 → 已发布 → 上架/下架/精选）、Remote/Local 表单动态联动、**「⚡ 自动探测后端 Tools」**。
- **C03 存量 API 零代码封装向导**：网关零代码托管代理 vs 引擎制品打包、多选存量网关 API 一键生成托管 MCP 并立即同步至广场。
- **C04 审批与连通性验证工作台**：统一待办队列、**4 步一键网关连通性自动探测报告**（TLS + initialize + ping + tools/list）、变更影响面已订购应用列表、职责分离（SoD）校验与审批通过同步网关。
- **C05 域名证书与网络策略管理**：TLS 证书到期预警（30 天橙色提醒）、线上网络策略申请单提交。
- **C06 监控大盘与全链路审计中心**：OpenTelemetry KPI、实时记录所有 Inspector/Playground 调用、按 TraceID / MessageID 精确溯源、链路详情抽屉与一键导出 CSV 审计报告。

### 真实 MCP Streamable HTTP 网关端点
```bash
# 支持标准 JSON-RPC 2.0 (initialize / ping / tools/list 含 Context Narrowing 动态裁剪)
curl -X POST http://127.0.0.1:3456/mcp/v1/M0060100021 \
  -H "Authorization: Bearer mcp_live_7e3a91c4b2f08d61a9e2c118" \
  -H "Content-Type: application/json" \
  -d '{"jsonrpc":"2.0","id":1,"method":"tools/list"}'
```
