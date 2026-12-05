# 企业连接器平台规格说明书（Spec v3.0 · MCP & Skill 双引擎融合版）

> **文档版本**：v3.0（品牌升级为**企业连接器平台**，全面新增 **Skill 连接器平台**技术规格，参考 ModelScope Skills 生态规范与 Anthropic Agent Skills 标准）  
> **适用范围**：架构师、网关研发、Skill 资产平台研发、控制面/前端研发、安全与运维团队  
> **关联文档**：[企业连接器平台产品需求文档（PRD v3.0）](./enterprise_connector_platform_prd_v3.0.md) · [v2.2 历史规格说明书](./enterprise_mcp_platform_spec.md)  

---

## 1. 平台定位升级与总体架构

### 1.1 从「MCP 管理平台」升级为「企业连接器平台」
原平台聚焦于 MCP（Model Context Protocol）工具连接器的注册与网关治理；在企业级 AI Agent 落地实践中，**仅靠原子化 Tool（MCP）不足以保证复杂任务的稳定交付**，还必须引入面向 Agent 的**标准作业程序与领域知识封装层——Skill 连接器**。

升级后的**企业连接器平台（Enterprise Connector Platform）**形成 **MCP + Skill 双连接器统一中枢**：
- **MCP 连接器（工具与数据层 / Action & Data）**：解决“Agent 能调用什么企业系统与 API”，由 MCP Gateway 提供 OAuth 2.1、OBO 令牌交换、Context Narrowing、DLP 脱敏与 HITL 高危拦截。
- **Skill 连接器（流程与知识层 / SOP & Knowledge）**：解决“Agent 应该按什么规范、步骤、模板与护栏来完成业务任务”，参考 [ModelScope Skills](https://modelscope.cn/skills) 设计，遵循 `SKILL.md` + `references/` + `scripts/` + `assets/` 渐进式披露（Progressive Disclosure）规范，支持一键分发至 Cursor、Claude Code、Antigravity、Gemini CLI、Dify 及企业内部智能体平台，并可显式声明依赖绑定的企业 MCP 服务。

### 1.2 双引擎总体架构图

```mermaid
flowchart TB
    subgraph Clients["AI 客户端与智能体消费端"]
        C1["Cursor / Claude Code / Antigravity / Gemini CLI"]
        C2["Dify / 企业自研智能体 / AI 实验场 (P04)"]
        C3["ecp CLI / Git / ZIP 离线分发"]
    end

    subgraph Portal["统一门户平面 (Portal)"]
        P_MCP["MCP 广场 (P01-P03)"]
        P_SKILL["Skill 广场与详情 (S01-S02)"]
        P_PG["AI 实验场 · MCP+Skill协同 (P04)"]
        P_MY["我的服务、凭证与已装 Skill (P05)"]
    end

    subgraph Control["统一管控与治理平面 (Control Plane)"]
        IAM["IAM 组织/4A/RBAC/SoD (I01-I04)"]
        MCP_REG["MCP Registry & API 零代码封装 (C01-C03)"]
        SKILL_REG["Skill Registry & 版本/安全扫描 (C08)"]
        WF["审批工作台 & BPMN 2.0 流程引擎 (C04, C07)"]
        OBS["可观测与全链路审计 (C05-C06)"]
    end

    subgraph DataPlane["数据与分发平面 (Data & Distribution Plane)"]
        GW["MCP Gateway (Streamable HTTP / SSE / OAuth 2.1 / HITL)"]
        DIST["Skill 分发服务 (Registry API / CLI Installer / Tarball CDN / Git Mirror)"]
        SCAN["磐舟安全扫描引擎 (Prompt Injection + 恶意脚本 + 密钥泄露检测)"]
    end

    Clients --> Portal
    Clients --> GW
    Clients --> DIST
    Portal --> Control
    SKILL_REG --> SCAN
    SKILL_REG --> DIST
    MCP_REG --> GW
    WF --> MCP_REG
    WF --> SKILL_REG
    GW --> OBS
    DIST --> OBS
```

---

## 2. Skill 连接器核心协议与资产规范（v3.0 新增）

### 2.1 标准 Skill 目录结构与渐进式披露原则
每个企业 Skill 为一个版本化的结构化目录包（支持 Git 仓库同步或在线/ZIP 上传），严格遵循**渐进式披露（Progressive Disclosure）**三层加载机制，避免 Agent 上下文窗口膨胀：

```text
@org/skill-slug/
├── SKILL.md                  # [必需 · L1+L2] YAML Frontmatter 元数据 + 核心 SOP 工作流与检查清单
├── references/               # [可选 · L3 按需加载] 指标口径字典、合规红线、Runbook、API 规范
├── scripts/                  # [可选 · L3 确定性执行] 校验脚本、只读诊断脚本（须经安全白名单扫描）
└── assets/                   # [可选 · L3 静态资源] 报告模板、表格模板、配置样例
```

- **L1 索引层（~100 tokens）**：仅加载 `name`、`slug`、`description`（触发条件描述），供 Agent 决策是否激活该 Skill。
- **L2 指令层（推荐 < 500 行）**：命中触发条件后加载 `SKILL.md` 正文，获取编号步骤、护栏与关联 MCP 调用顺序。
- **L3 扩展资源层（按需）**：执行至特定步骤时再按需读取 `references/*`、`assets/*` 或执行 `scripts/*`。

### 2.2 `SKILL.md` Frontmatter 元数据契约

```yaml
---
name: sql-insight-analyst
slug: "@corp/sql-insight-analyst"
version: 1.4.0
description: 企业数据洞察与 BI 报告生成技能。当用户需要分析业务指标、编写规范 SQL 或生成可视化图表报告时激活。
category: data
compatible_agents:
  - Cursor
  - Claude Code
  - Antigravity
  - Dify
  - Gemini CLI
required_mcps:
  - mcpCode: M0060100045
    nameEn: chart-visual-mcp
    minVersion: "1.0.0"
security_level: INTERNAL
---
```

### 2.3 Skill 编码与命名规范
- **全局唯一编码 `skillCode`**：`S + 5位服务机构编码 + 5位递增流水`（11 位，如 `S0060100001`），与 MCP 编码 `M + 5位机构编码 + 5位序号` 对齐。
- **语义化标识 `slug`**：`@{orgScope}/{kebab-case-name}`（如 `@corp/sql-insight-analyst`、`@zj/seal-audit-workflow`），全局唯一，供 CLI 与 IDE 一键安装定位。
- **语义化版本 `version`**：遵循 SemVer 2.0（`vMAJOR.MINOR.PATCH`），每次发布固化不可变快照与 SHA-256 摘要。

---

## 3. Skill 连接器安全治理与合规规格

### 3.1 磐舟 Skill 安全扫描引擎（入库强制门禁）
所有 Skill 提交发布（`C08 → C04/C07`）时，系统自动触发三项静态与语义安全检测，任一高危项阻断上架：
1. **Prompt 注入与越狱检测（Prompt Injection Scan）**：检测 `SKILL.md` 与 `references/` 中是否存在诱导忽略系统指令、窃取上下文凭证、外传内部数据的恶意提示词。
2. **脚本与命令安全检测（Script AST Scan）**：扫描 `scripts/` 中的 Python/Shell/JS 脚本，拦截高危系统命令（如 `rm -rf`、`curl | bash`、未经授权的外网回连、读取 `~/.ssh` 或环境变量密钥）。
3. **敏感信息与硬编码密钥检测（Secret Scan）**：扫描全目录防止携带内部 AK/SK、Bearer Token、明文手机号/IP 资产。

### 3.2 MCP + Skill 协同鉴权与权限继承
- Skill 本身属于知识与流程资产，**不持有任何业务系统凭证**。
- 当 Skill 声明 `required_mcps` 并在客户端或 `P04 AI 实验场` 激活时，实际调用 MCP Tool 仍严格受限于**当前用户/应用对该 MCP 的授权范围（ACL / `allowed_tools` / OBO 令牌 / 高危 HITL 拦截）**，杜绝“借 Skill 提权”。

---

## 4. 新增模块技术规格（S01, S02, C08 & P04/P05 升级）

| 模块编号 | 模块名称 | 核心技术实现要点 |
| :--- | :--- | :--- |
| `S01` | Skill 连接器广场 | 支持关键词检索（名称/`@slug`/触发词/标签）、左侧分类树（我安装的/精选/全部/6大业务分类）、多维过滤（适配客户端、排序、含 MCP 联动）；卡片展示安装量、收藏数、版本、官方认证与 MCP 联动标识。 |
| `S02` | Skill 详情与一键安装 | 左栏 3 Tab：① `SKILL.md` 渲染视图 + Frontmatter 卡片 + 关联 MCP 可点击跳转卡片；② 交互式目录与文件代码预览器；③ 版本历史与磐舟安全扫描报告。右栏吸顶分发面板：支持 `CLI 一键安装`、`Cursor / IDE`、`Git 克隆`、`ZIP 下载` 四种分发方式，一键复制/下载并记录安装审计，支持一键跳转 `P04 AI 实验场` 自动挂载该 Skill 及其依赖 MCP。 |
| `P04` | AI 实验场（双引擎升级） | 左侧栏新增「挂载 Skill 技能 (最多 3 个)」区域，与「挂载 Remote MCP (最多 5 个)」并行；对话流新增紫罗兰色「✦ Skill 工作流激活卡片」（展示渐进式加载的步骤与引用文件），并与蓝色「⚙ MCP Tool 调用卡片」、红色「⚠ HITL 人工确认卡片」协同呈现。 |
| `P05` | 我的服务与凭证中心（升级） | 顶部新增 Tab 切换：「MCP 服务与凭证」与「我安装的 Skills」（展示安装客户端、本地安装路径、版本更新提示、快捷复制命令与卸载记录）。 |
| `C08` | Skill 资产与发布管理 | 管控台新增「Skill 连接器治理」分组，提供 Skill 列表、KPI 概览、在线注册/编辑表单（含 `SKILL.md` 标准模板一键生成、关联 MCP 选择、适配客户端勾选）、一键触发磐舟安全扫描、提交发布审批（对接 `C04` 与 `C07` BPMN 2.0 `SKILL_PUBLISH` 流程）、上架/下架/精选操作。 |

---

## 5. 新增数据模型与 REST API 契约（v3.0）

### 5.1 核心新增数据实体

| 表名 | 核心字段 | 说明 |
| :--- | :--- | :--- |
| `CONNECTOR_SKILL` | `skill_code`, `slug`, `name_cn`, `org_code`, `author`, `category_id`, `version`, `license`, `featured`, `official`, `status(DRAFT/PUBLISHING/PUBLISHED)`, `market_status(LISTED/UNLISTED)`, `summary`, `trigger_desc`, `compatible_agents[]`, `bound_mcps[]`, `installs`, `stars`, `updated_at` | Skill 连接器主表 |
| `CONNECTOR_SKILL_FILE` | `id`, `skill_code`, `version`, `file_path`, `file_type`, `size_bytes`, `content`, `sha256` | Skill 目录文件存储表（`SKILL.md` / `references` / `scripts` / `assets`） |
| `CONNECTOR_SKILL_SCAN` | `scan_id`, `skill_code`, `version`, `status(PASSED/FAILED)`, `prompt_injection_risk`, `script_risk`, `secret_risk`, `sha256`, `scanned_at` | 磐舟 Skill 安全扫描报告表 |
| `CONNECTOR_SKILL_INSTALL` | `id`, `skill_code`, `user_id`, `client`, `install_path`, `version`, `installed_at` | 用户 Skill 安装与分发审计记录表 |

### 5.2 新增 REST API 契约

| 模块 | Method & Path | 说明 | 权限角色 |
| :--- | :--- | :--- | :--- |
| Skill 广场检索 | `GET /api/v1/market/skills` | 检索已上架 Skill（支持 `q`, `categoryId`, `agent`, `featured`, `mine`, `withMcp`, `sort`） | 全部登录用户 |
| Skill 详情 | `GET /api/v1/market/skills/{skillCode}` | 获取完整元数据、文件树、关联 MCP 详情、安全扫描报告及当前用户安装/收藏态 | 全部登录用户 |
| 记录/一键安装 | `POST /api/v1/market/skills/{skillCode}/install` | 记录用户通过 CLI/IDE/ZIP 安装该 Skill 并递增安装计数与写入审计 | 全部登录用户 |
| 移除安装记录 | `DELETE /api/v1/market/skills/{skillCode}/install` | 从「我的已装 Skill」中移除记录 | 全部登录用户 |
| 收藏/取消收藏 | `POST /api/v1/market/skills/{skillCode}/star` | 切换 Skill 收藏状态并更新 Stars 计数 | 全部登录用户 |
| 我的已装 Skills | `GET /api/v1/skill-installs` | 获取当前用户已安装的所有 Skill 列表与版本状态 | 全部登录用户 |
| Skill 管控列表 | `GET /api/v1/console/skills` | 获取本机构/全平台 Skill 资产列表（含草稿、发布中、已上架） | 提供者/审核员/超管 |
| 注册/发布 Skill | `POST /api/v1/console/skills` | 新增 Skill（支持 `DRAFT` 草稿或 `SUBMIT` 提交安全扫描与发布） | 服务提供者 |
| Skill 状态流转 | `POST /api/v1/console/skills/{skillCode}/{action}` | `publish`（提交发布单）/ `list`（上架）/ `unlist`（下架）/ `toggle-featured`（精选） | 提供者/审核员/超管 |
| 实验场双挂载 | `POST /api/v1/playground/chat` | 扩展入参 `skillCodes[]`，返回 `activatedSkill` + `toolCall` 协同结果 | 全部登录用户 |

### 5.3 CLI 分发协议（参考 ModelScope Skills）
平台提供统一命令行与脚本安装入口（支持企业内网免外网依赖）：
```bash
# 方式 1：企业连接器 CLI 一键安装至标准 ~/.agents/skills/ 目录
ecp skills add @corp/sql-insight-analyst

# 方式 2：无 CLI 环境通过一键安装脚本拉取
curl -fsSL https://connector.corp.internal/skills/install.sh | bash -s -- @corp/sql-insight-analyst

# 方式 3：Git 镜像克隆至 Cursor / Claude Code 项目目录
git clone https://git.corp.internal/skills/sql-insight-analyst.git .cursor/skills/sql-insight-analyst
```

---

## 6. 兼容性与存量模块继承说明
本规格说明书 v3.0 **完全向下兼容 v2.2 全部能力**：
- 门户侧 `P01`–`P03`（MCP 广场、详情、Tool Inspector）、管控侧 `C01`–`C07`（机构应用、MCP 管理、API 零代码封装、审批验证、域名证书、全链路审计、BPMN 2.0 流程设计器）以及 `A01` / `I01`–`I04`（企业级 IAM 认证与组织权限体系）所有接口与数据契约保持不变，仅统一品牌文案为**企业连接器平台**并在 `C04` 审批工作台、`C07` BPMN 流程触发事件与 `I03` RBAC 权限矩阵中扩展 `S01`、`S02`、`C08` 与 `SKILL_PUBLISH` 类型。
