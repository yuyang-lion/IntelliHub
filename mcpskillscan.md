# MCP & Skill 连接器平台工作梳理（2026-12-04）

> **工作日期**：2026-12-04  
> **工作目录**：`/Volumes/ORICO/antigravity/mcpcenter`  
> **关联文档**：[Spec v2.2](./docs/enterprise_mcp_platform_spec.md) · [PRD v2.2](./docs/enterprise_mcp_platform_prd.md) · [Figma 原型](https://www.figma.com/design/wp2Q9oni8pCYa6yWH5ZFZx)

---

## 一、已完成（Completed）

### 1. 开源 BPMN 2.0 流程设计器选型与文档/原型设计
- **技术选型**：完成 GitHub 开源 BPMN 2.0 设计器对比，确定采用行业事实标准 **[bpmn-io/bpmn-js](https://github.com/bpmn-io/bpmn-js)**（兼容 OMG BPMN 2.0 XML 标准，支持离线化部署与后续无缝对接 Flowable / Camunda）。
- **文档升级至 v2.2**：
  - 更新 [docs/enterprise_mcp_platform_spec.md](./docs/enterprise_mcp_platform_spec.md)：新增第 6 章 BPMN 2.0 可视化审批流编排与执行引擎规格（元素扩展属性 `mcp:*`、路由优先级 `USER > ORG > CATEGORY > GLOBAL`、安全底线校验、`wf_*` 3 张数据表与 7 个 REST API）。
  - 更新 [docs/enterprise_mcp_platform_prd.md](./docs/enterprise_mcp_platform_prd.md)：新增 `C07` 审批流程设计器（模板列表视图 + 三栏画布设计器视图），更新 `C02-F` 提交审批流预览条与 `C04` 实时审批进度图交互。
- **Figma 原型更新**：
  - 在原 Figma 文件 `wp2Q9oni8pCYa6yWH5ZFZx` 中将页面 `02` 重命名为 `02 管控运营台完整原型 (C01-C07)`；
  - 更新 `C04 审批与连通性验证工作台`（节点 `7:416`，新增 BPMN 2.0 实时进度卡片与 `C07` 导航）；
  - 新增 `C07-A 审批流程模板列表 (BPMN 2.0)`（节点 `17:27`）与 `C07-B BPMN 2.0 审批流程设计器`（节点 `18:2`）。

### 2. 原版 Node.js 工程集成 `bpmn-js` 与本地 MySQL 持久化
- 安装 `bpmn-js` 与 `mysql2`，并将 `bpmn-js` UMD 与字体图标资产离线化部署至 `web/assets/vendor/bpmn-js/`。
- 完成本地 MySQL 8.0（`root@127.0.0.1:3306/mcp_platform`）自动建库建表（[server/sql/bpmn_workflow_schema.sql](./server/sql/bpmn_workflow_schema.sql)）及 5 套预置 BPMN 2.0 流程初始化（[server/db.js](./server/db.js)、[server/bpmn-templates.js](./server/bpmn-templates.js)）。
- 实现轻量级 BPMN 2.0 执行引擎（[server/workflow-engine.js](./server/workflow-engine.js)）与前端三栏设计器/C04 只读进度高亮图（[web/workflow.js](./web/workflow.js)），并通过端到端高危双人会签流程测试。

### 3. 全栈重构为 Vue 3 + Java (Spring Boot 3) + MySQL
- **本地工具链**：在 `.tools/` 目录下部署便携版 **Eclipse Temurin JDK 17**（aarch64）与 **Apache Maven 3.9.9**。
- **Java 后端（`backend-java/`）**：
  - 基于 **Spring Boot 3.3.5 + MyBatis-Plus 3.5.9 + MySQL Connector/J** 搭建工程，完成 `wf_process_def`、`wf_process_instance`、`wf_task_log`、`mcp_service`、`mcp_order`、`mcp_subscription`、`mcp_audit_log` 7 张表的 MySQL 持久化；
  - 实现 Java 版 BPMN 2.0 DOM 解析、拓扑与 `SOD-001` 安全底线校验、多级路由匹配与状态机流转引擎（[BpmnWorkflowEngine.java](./backend-java/src/main/java/com/corp/mcp/service/BpmnWorkflowEngine.java)）；
  - 补齐 `WorkflowController`、`ConsoleController`、`PortalController`、`AuthIamController`、`SkillsController` 与 `/mcp/v1/{mcpCode}` JSON-RPC 2.0 网关；
  - `mvn package` 编译打包成功，服务已启动在 `http://127.0.0.1:8080` 并直连本地 MySQL。
- **Vue 3 前端（`frontend-vue/`）**：
  - 基于 **Vue 3 + Vite 6 + Vue Router 4 + `bpmn-js` 18** 搭建工程，同步原版 `styles.css`，覆盖 `A01` 登录、`P01`–`P05` 门户、`S01`–`S02` Skill 广场、`C01`–`C08` 管控台与 `I01`–`I04` IAM 页面；
  - 修复 `P04` 实验场、`A01` 登录页、`P02`/`S02` 详情页与弹窗遮罩的 CSS 类名对齐问题；
  - `vite build` 生产构建通过，开发服务已启动在 `http://127.0.0.1:5173` 并代理至 Java 8080，核心接口实测全部返回 `HTTP 200`。

---

## 二、未完成（Not Yet Completed）

1. **Java 后端全量 MySQL 表落库**：
   - 目前仅 7 张核心表（3 张 BPMN 流程表 + 4 张 MCP 业务表）已持久化至 MySQL；
   - IAM（行政组织树、员工 4A 账号、角色权限矩阵、SoD 规则、IdP 配置、活跃会话）、应用列表、存量 API、域名证书/网络策略、Skill 连接器及安装记录目前仍在 [IamMemoryStore.java](./backend-java/src/main/java/com/corp/mcp/service/IamMemoryStore.java) 内存态，重启后变更会重置。
2. **Vue 3 前端与原版 3457 的细粒度 1:1 交互补齐**：
   - `P02` / `P03` 工具在线测试尚未还原「表单模式 / Raw JSON 双向切换」与「一键填充示例」；
   - `S02` Skill 详情尚未还原 4 种安装方式 Tab 切换（CLI / IDE / Git / 离线 Zip）与左侧多文件目录树预览；
   - `C02-F` 新增 MCP 表单尚未还原完整分步卡片与 Local 模式制品/扫描报告配置；
   - `I01` 组织树多级缩进与成员列表、`I02` 角色勾选弹窗与离职交接弹窗、`I03` 菜单/按钮细粒度权限勾选树尚未完全展开。
3. **Word 版文档同步**：
   - `docs/` 下目前仅更新了 Markdown 源文件（v2.2），原有的 `.docx` 文件仍停留在 v2.0，尚未重新导出 v2.2 Word 版。
4. **自动化测试覆盖**：
   - 尚未编写 Java 后端 JUnit 5 单元测试 / MockMvc 集成测试，以及 Vue 3 前端的端到端回归测试。

---

## 三、存在的问题与风险（Known Issues & Risks）

1. **Vue 页面逐页视觉/交互验收尚未全部闭环**：
   - 前期因 CSS 类名未完全对齐原版 `styles.css` 导致 `P04` 等页面布局错位（已修复 4 类核心样式），但其余十余个子页面尚未全部通过真实浏览器逐页截图比对确认无细微排版偏差。
2. **Java 种子数据丰富度低于原版 Node 工程**：
   - [DataSeeder.java](./backend-java/src/main/java/com/corp/mcp/service/DataSeeder.java) 当前仅预置了 3 个 MCP 服务与 2 条工单（原版 `server/store.js` 有 6 个含 Local 模式的 MCP、完整 `inputSchema`/`requestExample` 与 3 条工单），影响演示丰富度。
3. **本地敏感配置与大体积目录防误提交**：
   - 根目录 `.env` 与 [application.yml](./backend-java/src/main/resources/application.yml) 含本地 MySQL 密码 `123456`；
   - `.tools/`（便携 JDK 17 + Maven）、`node_modules/`、`backend-java/target/`、`frontend-vue/dist/` 体积较大，若无完善的 `.gitignore` 易误提交至 Git。
4. **多端口服务并存易混淆**：
   - 当前同时存在原版 Node 工程（3456/3457）与新版 Vue（5173）+ Java Spring Boot（8080），开发/演示时需明确区分访问入口。

---

## 四、后续需要跟进事项（Action Items）

| 优先级 | 跟进事项 | 目标说明 |
| :---: | :--- | :--- |
| **P0** | **Vue 3 前端逐页 1:1 精细核对与修复** | 对照 `http://127.0.0.1:3457` 与 Figma 原型，逐页检查并补齐 `P02-P03`、`S01-S02`、`C02-F`、`C07`、`I01-I04` 的全部按钮、弹窗、抽屉与排版细节 |
| **P0** | **补齐 Java 后端 MySQL 持久化与完整种子数据** | 将 `IamMemoryStore` 中的 IAM、应用、网络策略、Skill 全部建表并改用 MyBatis-Plus 落库，补全 6+ MCP 服务与完整 `inputSchema` 演示数据 |
| **P1** | **补充 `.gitignore` 与安全配置治理** | 忽略 `.env`、`.tools/`、`node_modules/`、`target/`、`dist/`，移除 `application.yml` 中的明文默认密码 |
| **P1** | **前后端一体化生产部署方案** | 支持将 `frontend-vue/dist` 集成至 Spring Boot `static/` 或通过 Nginx 统一代理单端口访问，下线旧 Node 过渡服务 |
| **P2** | **审批流引擎生产级演进评估** | 若后续需要复杂子流程、会签退回、定时边界事件或历史审计大并发，可将 `BpmnWorkflowEngine` 平滑替换为 **Flowable 7**（前端 `bpmn-js` 标准 XML 零改动） |
| **P2** | **导出 Spec & PRD v2.2 Word 文档 & 补齐单测** | 同步生成 v2.2 `.docx` 交付物，并为 `BpmnWorkflowEngine` 核心流转逻辑补充 JUnit 5 自动化测试 |
