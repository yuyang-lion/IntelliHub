# MCP & Skill 连接器平台阶段性复盘与交接清单（2026-12-07 终版）

> **更新时间**：2026-12-07 22:08  
> **工作目录**：`/Volumes/ORICO/antigravity/mcpcenter`

**结论先行**：今天完成了从 MySQL 全量落库、`C09` 真实大模型、`P06` 门户流程中心（含 Figma 3 屏）到多账号并发 Token、密码/密钥加密、RBAC、两级 BPMN 与单端口打包的全链路交付（自动化 E2E 回归 **8/8 通过**）；当前前后端服务均已停止（`lsof -i :8080 -i :5173` 无监听），且 **88 个改动文件尚未做任何 Git 提交**。

---

### 1. 今天完成的
- **全量 MySQL 持久化与安全治理**：24+ 张表落库（[schema.sql](./backend-java/src/main/resources/sql/schema.sql)、[DataSeeder.java](./backend-java/src/main/java/com/corp/mcp/service/DataSeeder.java)）；移除 [application.yml](./backend-java/src/main/resources/application.yml) 明文密码，完善 [.gitignore](./.gitignore)，全局清理历史敏感命名。
- **Vue 3 1:1 交互补齐 + ModelScope 真实导入**：补齐 `P02/P03`、`S02`、`C02-F`、`I01–I04` 并通过浏览器验收；实测导入 ModelScope 真实 MCP（`M0060100107`）与真实 Skill（`SK100005`）。
- **C09 模型管理 & P04 真实 LLM**：新增 [ModelConfigController.java](./backend-java/src/main/java/com/corp/mcp/controller/ModelConfigController.java) 与 [ConsoleC09Models.vue](./frontend-vue/src/views/ConsoleC09Models.vue)，`P04` 接入真实 OpenAI 兼容 / Anthropic 模型并清空虚假模型种子。
- **P06 流程中心（原型 + 全栈 + 精修）**：完成 Figma 3 屏定稿（`P06-A/B/C`），落地 [ProcessCenterController.java](./backend-java/src/main/java/com/corp/mcp/controller/ProcessCenterController.java) 与 [ProcessCenterP06.vue](./frontend-vue/src/views/ProcessCenterP06.vue)：严格仅看本人、三态按钮（审批中未审显示「撤销」，驳回仅保留「提交」）、下个节点审批人卡片、真实转办、委托时间窗/环形冲突拦截、催办审计留痕。
- **并发多账号 + 加密合规 + RBAC + 两级 BPMN**：
  - [UserSessionContext.java](./backend-java/src/main/java/com/corp/mcp/service/UserSessionContext.java) + [AuthSessionFilter.java](./backend-java/src/main/java/com/corp/mcp/config/AuthSessionFilter.java) + [api.js](./frontend-vue/src/api.js) 实现并发 Bearer Token 隔离；
  - [CryptoService.java](./backend-java/src/main/java/com/corp/mcp/service/CryptoService.java) 实现 `I02` 重置密码（默认 `12345678`）`PBKDF2WithHmacSHA256` 加盐哈希 + 首次强制改密（[LoginA01.vue](./frontend-vue/src/views/LoginA01.vue)），以及模型 `api_key` 的 `AES-256-GCM` 加密落库；
  - `P05` 个人凭证按 `userId` 隔离；`SUBSCRIBE` 正式授权接入标准两级 BPMN（`ORG_ADMIN → TECH_REVIEWER`），新增 `resetForResubmit()` 修复重提状态机，扩展 `wf_task_log.decision` 为 `VARCHAR(32)`。
- **单端口一体打包 + 自动化回归 + v2.3 Word 交付**：新增 [SpaForwardController.java](./backend-java/src/main/java/com/corp/mcp/config/SpaForwardController.java)、[scripts/build-and-start.sh](./scripts/build-and-start.sh)、[scripts/e2e_regression_test.py](./scripts/e2e_regression_test.py)（实测 **8/8 PASS**，单端口 `8080` 返回 `HTTP 200`）；导出 [Spec v2.3 Word](./docs/企业级内部MCP管理平台规格说明书_v2.3.docx) 与 [PRD v2.3 Word](./docs/企业级内部MCP管理平台产品需求文档_PRD_v2.3.docx)；清理了 `370% CPU` 的孤儿 `esbuild` 进程（PID `92875`）。

---

### 2. 未完成的
- **Figma 画板未补齐增量功能**：`C09 模型管理`、`I02 重置密码与首次改密弹窗` 尚未补画至 Figma。
- **P06 前端转办选人弹窗**：后端 `TRANSFER` 已支持任意目标审批人，但 [ProcessCenterP06.vue](./frontend-vue/src/views/ProcessCenterP06.vue) 尚未做下拉选人弹窗。
- **P04 真实多工具 Function Calling 编排**：目前仅直连真实 LLM 对话，尚未把勾选 MCP Tools 的 `inputSchema` 注入模型执行多轮 Tool Call。
- **Java 侧 JUnit 5 单测 & 容器化配置**：`backend-java/pom.xml` 未引入 `spring-boot-starter-test`；尚未提供 `Dockerfile` / `docker-compose.yml`；旧版 `server/`、`web/` 目录未清理。

---

### 3. 待确认的
1. **生产会话持久化方案**：将 `UserSessionContext` 升级为 **自签名 JWT + Redis 吊销表**，还是落库 **MySQL `iam_session`**？
2. **演示库脏数据清理**：今天多轮联调与 E2E 测试在本地 MySQL 留下了若干测试工单与测试 MCP，对外演示前是否需要一键重置纯净演示数据的脚本？
3. **非高危 MCP 发布流级数**：`SUBSCRIBE` 已强制两级审批，`PUBLISH_VERIFY` 非高危服务目前仍走单节点快通道，是否也要求强制两级？
4. **旧版 Node 目录（`server/`、`web/`）**：直接删除还是移入归档目录？

---

### 4. 我认为有问题的
- **未认证请求兜底风险**：[AuthSessionFilter.java](./backend-java/src/main/java/com/corp/mcp/config/AuthSessionFilter.java) 在无 `Authorization` 头时仍回退至 `iam.currentUser`，上线前必须关闭并返回 `401`。
- **Token 存 JVM 内存，重启即丢**：后端重启后浏览器 `localStorage.mcp_vue_token` 会失效并静默回退兜底态，不会主动跳转 `/login`。
- **演示免密切号缺少环境开关**：[AuthIamController.java](./backend-java/src/main/java/com/corp/mcp/controller/AuthIamController.java) 与 [App.vue](./frontend-vue/src/App.vue) 的快捷切号入口未受 `app.demo-mode` 控制。
- **后端 RBAC 尚未全量覆盖**：`ConsoleController`、`WorkflowController`、`SkillsController` 仍有部分写接口缺少后端角色强拦截。
- **单端口构建产物可能污染 Git**：`backend-java/src/main/resources/static/` 是从 `frontend-vue/dist` 复制的构建产物，尚未加入 `.gitignore`。

---

### 5. 未来需要补充或改进的
- **P0**：升级为无状态签名 JWT（含吊销机制）+ `app.demo-mode` 开关；补齐 `Console/Workflow/Skills` 后端 RBAC；补齐 `P06` 前端转办选人弹窗；把 `backend-java/src/main/resources/static/` 加入 `.gitignore`。
- **P1**：打通 `P04` 真实 LLM + MCP Function Calling；接入真实消息通知（站内信/企微/钉钉 Webhook）；对 `bpmn-js` 做路由级懒加载（当前主 chunk 约 `884 kB`）。
- **P2**：补充 `docker-compose.yml` 与 JUnit 5 + CI 回归；按需评估复杂审批流迁移至 **Flowable 7**。

---

### 6. 我现在最没把握的部分
1. **旧数据与新隔离/新 BPMN 逻辑的边界兼容性**：`DataSeeder` 中早期种子订阅与历史工单（例如今天反复驳回/重提的 `MAU9361936`）是在引入 `SUBSCRIBE` 两级 BPMN 与 `P05` 按 `userId` 隔离之前生成的，虽然做了向后兼容兜底，但未经「清空库 → 重新初始化 → 全页面手工点一遍」的冷启动验收。
2. **首次登录强制改密弹窗的浏览器端实机交互**：该逻辑已在 `scripts/e2e_regression_test.py` 通过 API 全链路验证（401 → 200 `mustChangePassword=true` → 400 弱密码拦截 → 200 改密成功），但还没有在真实浏览器中点击走一遍 UI 弹窗流程。

---

### 7. 关于当前情况，你漏掉的最重要的事情
**你今天一整天的全部成果（88 个改动/新增文件）还没有做任何 Git 提交，且项目正存放在外接移动硬盘（`/Volumes/ORICO`）上。**

- **依据**：`git status --short | wc -l` 显示 **88 个未提交文件**，`HEAD` 仍停留在之前的 `5e1f4b1`。
- **理由**：一旦外接盘意外弹出、断电或后续重构误操作，今天完成的 24+ 表持久化、`P06` 流程中心、`C09`、`CryptoService`、并发 Token 隔离与 v2.3 文档都没有版本回滚点。建议**先把 `backend-java/src/main/resources/static/` 加入 `.gitignore`，然后立刻执行一次 `git commit`（并推送远端）锁定今天的稳定基线**。
