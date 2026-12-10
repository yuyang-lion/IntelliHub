# 智枢 IntelliHub 阶段性复盘与交接清单（2026-12-10 补充版）

> **原始更新时间**：2026-12-08 19:12  
> **补充更新时间**：2026-12-10  
> **原始工作目录**：`/Volumes/ORICO/antigravity/mcpcenter`  
> **当前工作目录**：`/root/IntelliHub`  
> **GitHub 仓库**：<https://github.com/yuyang-lion/IntelliHub>（`HEAD: 143964a`，`Public` · `AGPL-3.0-only`）  
> **官方网站（GitHub Pages）**：<https://yuyang-lion.github.io/IntelliHub/>  
> **当前服务状态**：systemd `intellihub` 运行中，80 端口；日志 `/tmp/intellihub.log`；2026-12-10 的 IAM 改动未提交、未推送。

---

## 2026-12-10 今日补充

### 1. 今天完成的

- **IAM 动态组织人数**
  - `IamMemoryStore.listOrgUnits()` 改为按组织路径和 `iam_user.orgId` 动态统计，排除 `CLOSED` 和空 `orgId`。
  - API 验证：`000 / 006 / 00601 / 00602 / 571 = 5 / 3 / 2 / 1 / 1`。
- **账户组织归属**
  - 开户接口支持 `orgId`，`createUser` 校验并回填 `orgName`。
  - 新增 `IamMemoryStore.moveUserToOrg`，`AuthIamController` 增加 `case "org"` 调整组织接口。
  - 实测新增账户、迁移组织后人数变化正确，测试数据已清理。
- **前端 I01/I02**
  - I01 增加“+ 新增成员”，开户弹窗增加所属组织下拉。
  - I02 增加“调整组织”入口和弹窗。
  - `IamViews.vue` 增加 `orgOptions`、`openAddUser`、`openOrgModal`、`confirmMoveOrg`。
- **构建与运行**
  - 后端 `mvn test` 通过。
  - 前端 `npm run build` 通过。
  - 已重新打包并重启 80 端口服务；systemd unit `intellihub` 运行中，日志 `/tmp/intellihub.log`。
- **方案确认**
  - I01/I02 合并为单一入口：`/console/i01`，`/console/i02` 重定向。
  - 四个 Tab 全部持久化：基本信息、生态账号、虚拟组织、高级设置。
  - 人数按可见成员去重，排除 `CLOSED / DELETED`。
  - 软删除：离职 `CLOSED`，删除 `DELETED` 并进入回收站；组织软删除前校验子组织/成员。
  - 计划新增：`iam_user_profile`、`iam_user_org`、`iam_org_unit_lifecycle`。
- **未提交**
  - 以上改动均未提交 Git，未推送 GitHub，等待明确命令。

### 2. 未完成的

- **I01/I02 合并尚未正式实现**
  - 当前仍是 I01/I02 分页面 + 弹窗增强，未落单入口和四 Tab 持久化。
  - 计划表 `iam_user_profile`、`iam_user_org`、`iam_org_unit_lifecycle` 未创建。
  - 软删除、回收站、恢复、彻底删除未实现。
  - 批量调整/批量恢复未实现。
- **数据一致性**
  - `DataSeeder` 仍保留硬编码 `memberCount`，目前依赖 API 动态覆盖；直接读库的地方可能拿到旧值。
  - 前端 `curOrgMembers` 仍用 `orgId.startsWith(id)`，需要改为按组织路径/编码边界匹配，避免 `00601` 误匹配 `006010`。
- **测试**
  - 本轮只做了后端单测和前端构建；没有重新跑浏览器 E2E/截图回归。
- **Git**
  - 所有改动未提交、未推送。

### 3. 待确认的

1. `iam_user.org_id` 是否继续作为主部门字段，`iam_user_org` 是否作为多组织关系的唯一来源？
2. 组织人数是“直属成员”还是“含子组织成员”？当前 API 是含子树；需要确认产品口径。
3. 软删除保留期、恢复规则、彻底删除条件是否需要和现有审计/权限模型绑定？
4. 是否现在提交当前 IAM 改动？未经明确命令不提交、不推送。
5. 四 Tab 的字段范围和权限：哪些字段平台超管可改，哪些机构管理员可改？

### 4. 我认为有问题的

- **人数统计性能**：`listOrgUnits()` 在内存中按组织遍历用户，组织/用户量大时需要改为 SQL 聚合 + 索引。
- **种子数据与动态统计不一致**：`iam_org_unit.member_count` 仍是旧值，容易误导直接查库的调用方。
- **前端组织匹配边界**：`startsWith` 可能误匹配相似编码，建议统一用 `orgPath` 或 `orgId + '/'`。
- **四 Tab 未落库**：当前只是规划，生态账号、虚拟组织、高级设置还没有真实数据模型。
- **软删除未落地**：离职/删除/恢复的状态流转还没有统一入口和审计。

### 5. 未来需要补充或改进的

- **P0**：完成 I01/I02 合并的数据库迁移和 API；用 SQL 聚合替代内存统计；统一组织匹配规则。
- **P1**：实现四 Tab 持久化、软删除/回收站、批量调整；补前端 E2E 和权限用例。
- **P2**：清理 `DataSeeder` 中的 `memberCount` 硬编码；补组织/用户量增长后的性能测试和审计日志。

### 6. 我现在最没把握的部分

- 多组织关系最终用 `iam_user.org_id` 还是 `iam_user_org` 作为主数据源，迁移成本不确定。
- “含子组织人数”与“直属人数”在产品上如何展示，是否需要两个口径并存。
- 软删除后的恢复是否要恢复原组织、原角色、原生态账号绑定，规则还未定。
- 前端四 Tab 的状态持久化是走 URL query、localStorage 还是后端用户偏好，尚未确认。

### 7. 关于当前情况，最需要先处理的事情

**先修数据口径，再做 UI 合并。** 当前 API 人数已经是动态的，但数据库 `member_count` 仍是旧值，前端成员过滤仍用 `startsWith`；如果直接在这个基础上合并 I01/I02，容易出现“页面人数和列表不一致”。建议先统一组织路径匹配和统计来源，再进入四 Tab/软删除开发。

---

## 2026-12-08 历史记录

### 1. 今天完成的

- **修复 P0 门户导航菜单点击无反应问题**（已推送 `a0a8ac6`）
  - 根因：路由懒加载分包哈希失效 + 缺少 `router.onError` / `vite:preloadError` 恢复兜底 + `SpaForwardController` 缺少禁缓存头。
  - 修复：将 `SkillsMarketS01S02`、`PlaygroundP04`、`MyServicesP05` 静态打入主包（[router.js](./frontend-vue/src/router.js)），补充全局分包自愈（[main.js](./frontend-vue/src/main.js)）、SPA HTML `Cache-Control: no-cache, no-store, must-revalidate`（[SpaForwardController.java](./backend-java/src/main/java/com/corp/mcp/config/SpaForwardController.java)）以及 `.nav-link` 禁止折行（[styles.css](./frontend-vue/src/styles.css)），浏览器实测 0 报错通过。
- **整体品牌升级为「智枢 IntelliHub — 企业级 MCP 与技能管理平台」并切换 AGPLv3 协议**（已推送 `a0a8ac6` / `ff744ee`）
  - Git `origin` 已切换至 `https://github.com/yuyang-lion/IntelliHub.git`；页面标题、顶栏 Logo（`枢`）、登录页、管控台侧栏与 Maven 工程名全面同步。
  - 新增 GNU 官方完整原文 [LICENSE](./LICENSE)（661 行），同步写入 [package.json](./package.json)、[frontend-vue/package.json](./frontend-vue/package.json) 与 [backend-java/pom.xml](./backend-java/pom.xml)。
- **官方网站（GitHub Pages）、6 国语言 README 与动态交互架构图上线**（已推送 `e8a13bd` / `bf693e7` / `fe16da5` / `8e5e26e`）
  - 仓库已改为 Public 并开启 `main /docs` GitHub Pages（HTTPS 强制开启）：<https://yuyang-lion.github.io/IntelliHub/>。
  - 交付居中 SVG Logo（[logo.svg](./docs/assets/logo.svg)）+ 6 国语言互通 README（`README.md` + `en/ru/ja/ko/de`）、动态交互架构图（[intellihub_architecture.html](./docs/architecture/intellihub_architecture.html)）及产品使用手册（[intellihub_user_manual.md](./docs/intellihub_user_manual.md)）。
  - 删除 12 份历史旧版 PRD/Spec，随后按最新要求通过 `git rm --cached` 与 [.gitignore](./.gitignore) 将 PRD / Spec / 原型移出 GitHub 追踪，仅保留使用手册与架构图。
- **全栈 6 国语言国际化（`zh/en/ru/ja/ko/de`）+ 方案 A 切换器 + 全站按钮/输入框覆盖**
  - 后端新增 [I18nConfig.java](./backend-java/src/main/java/com/corp/mcp/config/I18nConfig.java)、[I18nService.java](./backend-java/src/main/java/com/corp/mcp/service/I18nService.java) 及 7 份 `messages*.properties`，6 语言 `Accept-Language` 实测通过（已推送 `143964a`）。
  - 多语言切换器最终采纳 **方案 A**，并落地 [LanguageSwitcher.vue](./frontend-vue/src/components/LanguageSwitcher.vue)（完全替代原生 `<select>`）。
  - 新增 [i18n-controls.js](./frontend-vue/src/i18n-controls.js) 全量覆盖全站 18 页按钮、输入框占位符与下拉选项；首轮 12 路由浏览器巡检 0 报错，揪出的 3 处遗漏（`P01` 实时切换、`P06` 侧栏 7 按钮、`C09` 8 个模型卡片）已修复并通过 Node 全量验证（`missed=0`），本地 `8080` 已重新打包运行。
- **X（Twitter）对外宣发与个人资料更新**
  - 生成 1600×900 暗黑科技风全栈架构图（本地矢量版 `intellihub_x_arch.svg` & 位图版 `intellihub_x_arch.png`），并通过 `@lionbjauto` 发布带架构配图的宣传推文：<https://x.com/lionbjauto/status/2130175792189444299>（已删除原纯文字帖）。
  - 更新 X 个人简介为 `1. IntelliHub (智枢)` + `2. Personal Memory MCP` 双项目分点格式（152 字符完整无截断），官网链接更新为 `https://yuyang-lion.github.io/IntelliHub/`。
- **长期记忆规则沉淀**：已归档全局/项目规则（文档仅留最新版且 GitHub 不传 PRD/Spec/原型；未经命令禁止提交 GitHub）。

---

### 2. 未完成的

- **最新 16 项本地改动尚未提交并推送到 GitHub**（等待你的明确命令）：
  - `LanguageSwitcher.vue`（方案 A）与 `i18n-controls.js`（全站按钮/输入框/选项国际化）
  - 从 GitHub 移除 `docs/intellihub_prd_v4.0.md`、`docs/intellihub_spec_v4.0.md`、`docs/prototype/intellihub_prototype.html` 及对应的 `.gitignore`、6 份 README 和官网 `docs/index.html` 链接清理
  - 本次更新的 `mcpskillscan.md`
- **二次回归浏览器视觉复测未自动重跑**：修复首轮巡检 3 处 i18n 遗漏后，二次浏览器子代理触发 `429 RESOURCE_EXHAUSTED`，目前仅完成了 Node 单元测试验证（`missed=0`），尚未重新跑一遍浏览器截图验收。

---

### 3. 待确认的

1. **是否现在提交并推送当前本地改动到 GitHub**：不推送的话，线上 GitHub 仓库与官网仍保留着旧版原生 `<select>` 和 `docs/` 下的 PRD/Spec/原型文件；如果同时希望从 Git 历史提交 `e8a13bd` 中彻底抹除 PRD/Spec/原型，需确认是否执行历史重写（`git filter-repo` + 强推）。
2. **数据库返回的动态中文业务数据与后端 Toast 文案是否也需要 6 语言化**：当前仅 UI 控件、导航、登录和 401 鉴权提示已 6 语言化；广场分类名、演示服务名以及 `PortalController`/`SkillsController`/`ProcessCenterController`/`ConsoleController` 的成功/错误提示目前仍是中文。
3. **官网 `docs/index.html` 顶部语言下拉框**：是否也同步替换成与主应用一致的 **方案 A 地球浮层组件**？

---

### 4. 我认为有问题的

- **线上 Public 仓库仍在公开暴露 PRD / Spec / 原型文件**：你刚在 X 上发布了公开宣传推文，访客点击 GitHub 链接后，目前在 `main` 分支 `docs/` 下依然能直接看到尚未推送删除的 PRD / Spec / 原型，且即便普通提交删除后，Git 历史提交 `e8a13bd` 中依然可被翻阅。
- **窄视口（`< 900px`）顶栏右侧元素可能被挤出**：`.nav-link` 禁止折行后，较窄浏览器宽度下顶栏右侧的语言切换器、头像或退出登录缺少响应式折叠处理。
- **`i18n-controls.js` 依赖 DOM `MutationObserver` 翻译**：能快速实现零遗漏兜底，但长期演进中若新增硬编码中文按钮而未同步补 `DICT`，容易出现静默漏翻，后续建议逐步迁移为显式 `t('key')` + 构建期扫描。

---

### 5. 未来需要补充或改进的

- **P0**：推送本地 16 项改动上线（同时视保密要求决定是否清理 Git 历史中的 PRD/Spec/原型）；在官网 `docs/index.html` 同步升级方案 A 语言切换器。
- **P1**：将后端全部业务 Controller 的响应 `message` 接入 `I18nService`；补齐弹窗/抽屉正文、表单校验提示的 6 语言词条；完善 `< 900px` 窄屏顶栏响应式布局。
- **P2**：在 `npm run build` 前增加自动化 i18n 漏翻检查脚本；为 `P04` 补齐真实多轮 MCP Function Calling 编排。

---

### 6. 我现在最没把握的部分

- **深层二级弹窗/抽屉在长文本语种（俄文 / 德文）下的排版表现**：首轮巡检验证了 12 个主路由，但没有逐一点开所有二级弹窗（如 `IamViews` 开户/销户弹窗、`ConsoleMcpsView` 分步向导、`WorkflowDesignerView` 属性面板）去核对俄文/德文按钮是否会折行或撑破弹窗宽度。
- **本地 `8080` 后台进程持久性**：当前 `PID 81985` 依托对话后台任务运行，系统休眠或会话重启后会退出，需按需重启。

---

### 7. 关于当前情况，你漏掉的最重要的事情

**你刚在 X 发布了带 GitHub 仓库链接的公开宣传推文，但“移除 PRD / Spec / 产品原型图”的改动目前只停留在本地未推送，而且这些文件已经进入过公开仓库的 Git 历史（提交 `e8a13bd`）。**

- **理由**：推文发出后外部访客随时会点进 `https://github.com/yuyang-lion/IntelliHub` 查看 `docs/` 目录和提交历史；如果这些内部 PRD/Spec/原型不希望对外公开，不仅需要立刻把本地的删除与 `.gitignore` 改动推送到 GitHub，还需要确认是否重写 Git 历史彻底清除 `e8a13bd` 中的旧记录，否则外部依然能通过 Commit History 完整下载它们。
