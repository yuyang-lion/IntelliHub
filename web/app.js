// 企业连接器平台 · 全功能前端 SPA (A01 登录 + MCP P01-P05 + Skill S01-S02 + 管控台 C01-C08 / IAM I01-I04)
import { renderA01, renderI01, renderI02, renderI03, renderI04 } from "./iam.js";
import { renderC07List, renderC07Designer, mountBpmnDesigner, mountC04BpmnViewer, destroyBpmnInstances } from "./workflow.js";
import { renderS01, renderS02, renderC08, openPublishSkillModal } from "./skills.js";

function randomCaptcha() {
  const chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  return Array.from({ length: 4 }, () => chars[Math.floor(Math.random() * chars.length)]).join("");
}

const state = {
  sessionToken: localStorage.getItem("mcp_session_token") || "",
  currentUser: null,
  loginTab: "SMS",
  captchaCode: randomCaptcha(),
  smsCooldown: 0,
  area: "portal", // 'auth' | 'portal' | 'console'
  page: "A01",    // A01 | P01..P05 | C01..C06 | C02-F | I01..I04
  bootstrap: null,
  // IAM caches
  iamOrgs: { orgUnits: [], serviceOrgs: [] },
  selectedOrgId: "00601",
  iamUsers: [],
  iamRoles: { roles: [], sodRules: [] },
  selectedRoleCode: "ORG_ADMIN",
  iamAuth: { providers: [], gatewayAuthConfig: {}, sessions: [] },
  // P01 filters
  marketQuery: "",
  marketCategory: "",
  marketMine: false,
  marketFeatured: false,
  marketMode: "",
  marketProto: "",
  marketItems: [],
  // P02 / P03 detail
  activeMcp: null,
  detailTab: "detail", // 'detail' | 'inspector'
  revealToken: false,
  inspectorSubId: "",
  inspectorToolName: "",
  inspectorRawMode: false,
  inspectorFormValues: {},
  inspectorRawText: "{}",
  inspectorResult: null,
  // P04 playground
  pgModel: "Qwen3-Coder-480B",
  pgMounted: ["M0060100045", "M0060100021"],
  pgMountedSkills: ["S0060100001"],
  pgMessages: [
    { role: "user", text: "按企业数仓口径汇总 2026 核心业务线调用量，并生成 BI 柱状图洞察报告。" },
    {
      role: "ai",
      activatedSkill: {
        skillCode: "S0060100001",
        slug: "@corp/sql-insight-analyst",
        nameCn: "企业数据洞察与 BI 报告生成 Skill",
        version: "v1.4.0",
        steps: [
          "已加载 L1/L2 指令：@corp/sql-insight-analyst/SKILL.md",
          "渐进式披露引用：references/kpi-glossary.md、references/sql-style-guide.md",
          "已协同调度绑定 MCP：M0060100045 (chart-visual-mcp)",
        ],
      },
      toolCall: { mcpName: "智能图表处理 MCP", toolName: "generate_bar_chart", latencyMs: 186, status: "SUCCESS", messageId: "3c1e8b90a4d11f22b801", arguments: { title: "2026 核心业务线连接器调用量对比" }, result: { status: "success", chartType: "bar" } },
      chart: {
        title: "各核心业务线连接器月均调用量对比（万次）",
        bars: [
          { label: "智慧办公协同", value: 146.7, color: "#1677FF" },
          { label: "营销业务支撑", value: 118.2, color: "#7C3AED" },
          { label: "云网运维排障", value: 89.5, color: "#10B981" },
          { label: "数据可视化分析", value: 67.4, color: "#0EA5E9" },
        ],
      },
      text: "已按「企业数据洞察与 BI 报告生成 Skill」SOP 完成指标核验，并调用「智能图表处理 MCP」生成柱状图。您也可以输入包含「调账」或「退费」的指令体验高危工具 HITL 人工确认拦截。",
    },
  ],
  pgInput: "",
  // P05
  subs: [],
  subsFilter: "ALL",
  p05Tab: "mcp", // 'mcp' | 'skills'
  mySkillInstalls: [],
  // S01 / S02 Skill Marketplace
  skillQuery: "",
  skillCategory: "",
  skillMine: false,
  skillFeatured: false,
  skillAgent: "",
  skillWithMcp: false,
  skillSort: "installs",
  skillItems: [],
  activeSkill: null,
  skillDetailTab: "doc", // 'doc' | 'files' | 'security'
  skillInstallTab: "cli", // 'cli' | 'ide' | 'git' | 'zip'
  skillSelectedFile: "SKILL.md",
  consoleSkills: [],
  // Console caches
  orgsApps: { orgs: [], apps: [] },
  consoleMcps: [],
  orders: [],
  selectedOrderNo: "",
  legacyApis: [],
  wrapSelectedApis: ["S10060105227", "S10060105277"],
  wrapMode: "GATEWAY_PROXY",
  networkData: { domains: [], netPolicies: [] },
  auditData: { kpi: {}, items: [] },
  auditQuery: "",
  // C02-F form
  regForm: { invokeMode: "REMOTE", transport: ["STREAMABLE_HTTP", "SSE"], trialEnabled: true, tools: [] },
  regPreviewWf: null,
  // C04 & C07 BPMN 2.0 workflow caches
  activeOrderTrace: null,
  wf: { items: [], dbStatus: null, scopeTab: "ALL", query: "", activeWorkflow: null },
};

async function api(path, opts = {}) {
  const headers = { "Content-Type": "application/json" };
  if (state.sessionToken) headers["X-Session-Token"] = state.sessionToken;
  const res = await fetch(path, {
    headers,
    ...opts,
    body: opts.body ? JSON.stringify(opts.body) : undefined,
  });
  const ct = res.headers.get("content-type") || "";
  if (!ct.includes("application/json")) {
    throw Object.assign(new Error("后端接口未就绪或返回非 JSON，请重启后端服务 (npm start)"), { status: res.status });
  }
  const data = await res.json().catch(() => ({}));
  if (!res.ok) throw Object.assign(new Error(data.message || data.error || "请求失败"), { status: res.status, data });
  return data;
}

function toast(msg) {
  const root = document.getElementById("toast-root");
  const el = document.createElement("div");
  el.className = "toast";
  el.textContent = msg;
  root.appendChild(el);
  setTimeout(() => el.remove(), 2600);
}

function esc(s) {
  return String(s ?? "").replace(/[&<>"']/g, (m) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[m]));
}

function riskBadge(risk) {
  if (risk === "HIGH_RISK") return `<span class="badge badge-red">高危 · 需HITL确认</span>`;
  if (risk === "WRITE") return `<span class="badge badge-blue">写操作</span>`;
  return `<span class="badge badge-green">只读</span>`;
}

function statusBadge(st) {
  const map = {
    PUBLISHED: ["已发布", "badge-green"],
    PUBLISHING: ["发布中", "badge-amber"],
    CREATED: ["已创建", "badge-blue"],
    DRAFT: ["草稿", "badge-gray"],
    ACTIVE: ["生效中", "badge-green"],
    REVOKED: ["已吊销", "badge-red"],
    PENDING: ["待审批", "badge-amber"],
    APPROVED: ["已通过", "badge-green"],
    REJECTED: ["已驳回", "badge-red"],
  };
  const [label, cls] = map[st] || [st, "badge-gray"];
  return `<span class="badge ${cls}">${label}</span>`;
}

async function refreshBootstrap() {
  state.bootstrap = await api("/api/v1/bootstrap");
}

async function navigate(area, page, param = null) {
  state.area = area;
  state.page = page;
  closeModal();
  closeDrawer();
  await refreshBootstrap();

  if (page === "P01") await loadMarket();
  else if (page === "S01") await loadSkills();
  else if (page === "S02") {
    const code = param || state.activeSkill?.skillCode || "S0060100001";
    state.activeSkill = await api(`/api/v1/market/skills/${code}`);
    state.skillDetailTab = "doc";
    state.skillSelectedFile = state.activeSkill.files?.[0]?.path || "SKILL.md";
  } else if (page === "P02" || page === "P03") {
    const code = param || state.activeMcp?.mcpCode || "M0060100021";
    state.activeMcp = await api(`/api/v1/market/mcps/${code}`);
    state.detailTab = page === "P03" ? "inspector" : "detail";
    const firstSub = state.activeMcp.mySubscriptions?.[0];
    state.inspectorSubId = firstSub?.id || "";
    const firstTool = state.activeMcp.tools?.[0];
    state.inspectorToolName = firstTool?.toolName || "";
    initInspectorForm(firstTool);
  } else if (page === "P04") {
    if (param) {
      if (param.startsWith("S")) {
        if (!state.pgMountedSkills.includes(param)) state.pgMountedSkills.push(param);
      } else if (!state.pgMounted.includes(param)) {
        state.pgMounted.push(param);
      }
    }
    await Promise.all([loadMarket(), loadSkills()]);
  } else if (page === "P05") {
    const [subRes, skRes] = await Promise.all([api("/api/v1/subscriptions"), api("/api/v1/skill-installs")]);
    state.subs = subRes.items;
    state.mySkillInstalls = skRes.items || [];
  } else if (page === "C08") {
    const [skRes, mcpRes, wfPrev] = await Promise.all([
      api("/api/v1/console/skills"),
      api("/api/v1/console/mcps"),
      api("/api/v1/workflows/preview-match", { method: "POST", body: { triggerEvent: "SKILL_PUBLISH" } }).catch(() => null),
    ]);
    state.consoleSkills = skRes.items || [];
    state.consoleMcps = mcpRes.items || [];
    state.skillPreviewWf = wfPrev;
  } else if (page === "C01") {
    state.orgsApps = await api("/api/v1/console/orgs-apps");
  } else if (page === "C02") {
    const res = await api("/api/v1/console/mcps");
    state.consoleMcps = res.items;
  } else if (page === "C02-F") {
    state.orgsApps = await api("/api/v1/console/orgs-apps");
    state.regPreviewWf = await api("/api/v1/workflows/preview-match", {
      method: "POST",
      body: { appCode: state.orgsApps.apps?.[0]?.appCode || "00601001", invokeMode: state.regForm.invokeMode, tools: state.regForm.tools },
    }).catch(() => null);
  } else if (page === "C03") {
    const res = await api("/api/v1/console/legacy-apis");
    state.legacyApis = res.items;
  } else if (page === "C04") {
    const res = await api("/api/v1/console/orders");
    state.orders = res.items;
    if (!state.selectedOrderNo || !state.orders.some((o) => o.orderNo === state.selectedOrderNo)) {
      state.selectedOrderNo = state.orders[0]?.orderNo || "";
    }
    state.activeOrderTrace = state.selectedOrderNo
      ? (await api(`/api/v1/console/orders/${state.selectedOrderNo}/workflow-trace`).catch(() => ({ trace: null }))).trace
      : null;
  } else if (page === "C05") {
    state.networkData = await api("/api/v1/console/network");
  } else if (page === "C06") {
    state.auditData = await api(`/api/v1/console/audit/logs?q=${encodeURIComponent(state.auditQuery)}`);
  } else if (page === "C07") {
    destroyBpmnInstances();
    const res = await api("/api/v1/workflows");
    state.wf.items = res.items || [];
    state.wf.dbStatus = res.dbStatus || null;
  } else if (page === "C07-D") {
    const [wfRes, roleRes, userRes] = await Promise.all([
      api(`/api/v1/workflows/${param}`),
      api("/api/v1/iam/roles"),
      api("/api/v1/iam/users"),
    ]);
    state.wf.activeWorkflow = wfRes.workflow;
    state.iamRoles = roleRes;
    state.iamUsers = userRes.items || [];
  } else if (page === "I01") {
    state.iamOrgs = await api("/api/v1/iam/orgs");
    state.iamUsers = (await api("/api/v1/iam/users")).items;
  } else if (page === "I02") {
    state.iamUsers = (await api("/api/v1/iam/users")).items;
    state.iamRoles = await api("/api/v1/iam/roles");
  } else if (page === "I03") {
    state.iamRoles = await api("/api/v1/iam/roles");
  } else if (page === "I04") {
    state.iamAuth = await api("/api/v1/iam/auth-config");
  }
  render();
}

async function loadMarket() {
  const params = new URLSearchParams();
  if (state.marketQuery) params.set("q", state.marketQuery);
  if (state.marketCategory) params.set("categoryId", state.marketCategory);
  if (state.marketMine) params.set("mine", "true");
  if (state.marketFeatured) params.set("featured", "true");
  if (state.marketMode) params.set("invokeMode", state.marketMode);
  if (state.marketProto) params.set("transport", state.marketProto);
  const res = await api(`/api/v1/market/mcps?${params.toString()}`);
  state.marketItems = res.items;
}

async function loadSkills() {
  const params = new URLSearchParams();
  if (state.skillQuery) params.set("q", state.skillQuery);
  if (state.skillCategory) params.set("categoryId", state.skillCategory);
  if (state.skillMine) params.set("mine", "true");
  if (state.skillFeatured) params.set("featured", "true");
  if (state.skillAgent) params.set("agent", state.skillAgent);
  if (state.skillWithMcp) params.set("withMcp", "true");
  if (state.skillSort) params.set("sort", state.skillSort);
  const res = await api(`/api/v1/market/skills?${params.toString()}`);
  state.skillItems = res.items;
}

function initInspectorForm(tool) {
  state.inspectorResult = null;
  if (!tool) return;
  const vals = {};
  const props = tool.inputSchema?.properties || {};
  for (const [k, v] of Object.entries(props)) {
    vals[k] = tool.requestExample?.[k] ?? v.default ?? "";
  }
  state.inspectorFormValues = vals;
  state.inspectorRawText = JSON.stringify(vals, null, 2);
}

// ===================== 通用顶栏 & 管控侧边栏 =====================
function renderTopNav() {
  const b = state.bootstrap;
  const active = state.area === "console" ? "console" : state.page;
  return `
    <header class="topnav">
      <div class="topnav-left">
        <div class="brand" data-nav="portal:P01">
          <div class="logo-box">连</div>
          <span class="brand-name">企业连接器平台</span>
        </div>
        <nav class="nav-links">
          <button class="nav-link ${active === "P01" || active === "P02" || active === "P03" ? "active" : ""}" data-nav="portal:P01">MCP 广场</button>
          <button class="nav-link ${active === "S01" || active === "S02" ? "active-violet" : ""}" data-nav="portal:S01">Skill 广场</button>
          <button class="nav-link ${active === "P04" ? "active" : ""}" data-nav="portal:P04">AI 实验场</button>
          <button class="nav-link ${active === "P05" ? "active" : ""}" data-nav="portal:P05">我的服务与凭证</button>
        </nav>
      </div>
      <div class="topnav-right">
        ${state.area === "portal"
          ? `<button class="btn btn-outline btn-sm" data-nav="console:C02">进入管控台 ${b?.counts?.pendingOrders ? `<span class="badge badge-amber">${b.counts.pendingOrders}</span>` : ""}</button>`
          : `<button class="btn btn-outline btn-sm" data-nav="portal:P01">← 返回连接器广场</button>`}
        <div class="avatar" title="${esc(state.currentUser?.name || b?.user?.name || "张伟")}">${esc((state.currentUser?.name || b?.user?.name || "张").slice(0, 1))}</div>
        <button class="btn-link" id="btn-logout" style="color:#6b7280">退出登录</button>
      </div>
    </header>
  `;
}

// ===================== P01: MCP 广场首页 =====================
function renderP01() {
  const b = state.bootstrap;
  const cats = b?.categories || [];
  return `
    <section class="hero">
      <h1>企业级 MCP 能力广场</h1>
      <p>统一发现、安全授权、零代码接入企业内部 AI 工具与数据能力（支持 Streamable HTTP & OAuth 2.1）</p>
      <div class="search-box">
        <input id="market-search-input" value="${esc(state.marketQuery)}" placeholder="搜索 MCP 服务名称、编码、工具名或业务场景..." />
        <button class="btn btn-primary" id="btn-market-search">搜索</button>
      </div>
    </section>
    <div class="container">
      <div class="market-layout">
        <aside class="card" style="padding:14px">
          <div class="cat-list">
            <button class="cat-item ${state.marketMine ? "active" : ""}" data-cat="MINE"><span>我的服务</span><span>${b?.counts?.myServices || 0}</span></button>
            <button class="cat-item ${state.marketFeatured ? "active" : ""}" data-cat="FEATURED"><span>精选服务</span><span>${b?.counts?.featured || 0}</span></button>
            <hr style="border:none;border-top:1px solid #e5e7eb;margin:6px 0"/>
            <button class="cat-item ${!state.marketMine && !state.marketFeatured && !state.marketCategory ? "active" : ""}" data-cat="ALL"><span>全部服务</span><span>${b?.counts?.totalListed || 0}</span></button>
            ${cats.map((c) => `
              <button class="cat-item ${state.marketCategory === c.id ? "active" : ""}" data-cat="${c.id}">
                <span>${esc(c.name)}</span>
              </button>
            `).join("")}
          </div>
        </aside>
        <main>
          <div class="filter-bar">
            <div class="pill-group">
              <strong style="margin-right:6px">匹配结果 (${state.marketItems.length})</strong>
              <button class="pill ${!state.marketMode ? "active" : ""}" data-mode="">全部模式</button>
              <button class="pill ${state.marketMode === "REMOTE" ? "active" : ""}" data-mode="REMOTE">Remote</button>
              <button class="pill ${state.marketMode === "LOCAL" ? "active" : ""}" data-mode="LOCAL">Local</button>
            </div>
            <div class="pill-group">
              <button class="pill ${!state.marketProto ? "active" : ""}" data-proto="">全部协议</button>
              <button class="pill ${state.marketProto === "STREAMABLE_HTTP" ? "active" : ""}" data-proto="STREAMABLE_HTTP">Streamable HTTP</button>
              <button class="pill ${state.marketProto === "SSE" ? "active" : ""}" data-proto="SSE">SSE</button>
            </div>
          </div>
          ${state.marketItems.length === 0
            ? `<div class="card" style="text-align:center;padding:48px;color:#6b7280">暂无匹配的 MCP 服务 <div style="margin-top:12px"><button class="btn btn-outline btn-sm" id="btn-reset-market">清空筛选条件</button></div></div>`
            : `<div class="card-grid">
                ${state.marketItems.map((m) => `
                  <div class="mcp-card" data-open-mcp="${m.mcpCode}">
                    <div style="display:flex;gap:12px;align-items:center">
                      <div class="mcp-icon" style="background:${m.iconBg};color:${m.iconColor}">${esc(m.iconText)}</div>
                      <div style="min-width:0">
                        <div style="font-weight:700;font-size:15px;color:#111827;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(m.nameCn)}</div>
                        <div style="font-size:12px;color:#6b7280">${esc(m.orgName)}</div>
                      </div>
                    </div>
                    <div class="pill-group">
                      ${m.featured ? `<span class="badge badge-amber">精选</span>` : ""}
                      <span class="badge ${m.invokeMode === "REMOTE" ? "badge-blue" : "badge-gray"}">${m.invokeMode}</span>
                      <span class="badge badge-green">${esc(m.transport.join(" / "))}</span>
                    </div>
                    <div class="mcp-card-desc">${esc(m.summary)}</div>
                    <div style="display:flex;justify-content:space-between;align-items:center;padding-top:6px;border-top:1px solid #f3f4f6">
                      <span class="badge badge-gray">${esc(m.categoryName)}</span>
                      <span style="font-size:12px;color:#10b981;font-weight:500">● 服务正常</span>
                    </div>
                  </div>
                `).join("")}
              </div>`}
        </main>
      </div>
    </div>
  `;
}

// ===================== P02 & P03: 服务详情与工具在线测试 =====================
function renderP02P03() {
  const m = state.activeMcp;
  if (!m) return "";
  const activeSub = m.mySubscriptions?.find((s) => s.id === state.inspectorSubId) || m.mySubscriptions?.[0] || null;
  const configJson = activeSub
    ? JSON.stringify({
        mcpServers: {
          [m.nameEn]: {
            transport: m.transport.includes("STREAMABLE_HTTP") ? "streamable-http" : "sse",
            url: `http://127.0.0.1:3456/mcp/v1/${m.mcpCode}`,
            headers: { Authorization: `Bearer ${state.revealToken ? activeSub.token : activeSub.tokenMasked}` },
          },
        },
      }, null, 2)
    : "";

  return `
    <div class="container">
      <div style="font-size:12px;color:#6b7280;margin-bottom:14px">
        <button class="btn-link" data-nav="portal:P01">MCP 广场</button> / ${esc(m.categoryName)} / <strong>${esc(m.nameCn)}</strong>
      </div>
      <div class="card" style="display:flex;justify-content:space-between;align-items:center;margin-bottom:20px;flex-wrap:wrap;gap:16px">
        <div style="display:flex;gap:16px;align-items:center">
          <div class="mcp-icon" style="width:54px;height:54px;font-size:22px;background:${m.iconBg};color:${m.iconColor}">${esc(m.iconText)}</div>
          <div>
            <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:4px">
              <h2 style="font-size:20px;color:#111827">${esc(m.nameCn)}</h2>
              ${m.featured ? `<span class="badge badge-amber">精选能力</span>` : ""}
              <span class="badge badge-blue">${m.invokeMode}</span>
              <span class="badge badge-green">${esc(m.transport.join(" / "))}</span>
            </div>
            <div style="font-size:12px;color:#6b7280">服务编码：${m.mcpCode} &nbsp;|&nbsp; 所属机构：${esc(m.orgName)} &nbsp;|&nbsp; 更新于：${m.updatedAt}</div>
          </div>
        </div>
        <div style="display:flex;gap:10px">
          ${m.invokeMode === "REMOTE" && m.trialEnabled ? `<button class="btn btn-outline" id="btn-open-trial">申请试用</button>` : ""}
          <button class="btn btn-primary" id="btn-open-formal">申请正式授权</button>
        </div>
      </div>

      <div class="detail-grid">
        <div class="card">
          <div class="tabs">
            <button class="tab-btn ${state.detailTab === "detail" ? "active" : ""}" data-detail-tab="detail">服务详情</button>
            ${m.invokeMode === "REMOTE" ? `<button class="tab-btn ${state.detailTab === "inspector" ? "active" : ""}" data-detail-tab="inspector">工具在线测试 (Tool Inspector)</button>` : ""}
          </div>
          ${state.detailTab === "detail" ? renderDetailTab(m) : renderInspectorTab(m, activeSub)}
        </div>

        <aside class="card" style="position:sticky;top:76px;display:flex;flex-direction:column;gap:14px">
          <h3 style="font-size:15px">连接配置与凭证</h3>
          ${!activeSub
            ? `<div style="background:#f9fafb;border:1px dashed #d1d5db;border-radius:8px;padding:24px;text-align:center;color:#6b7280">
                 <div style="font-size:22px;margin-bottom:6px">🔒</div>
                 <div style="margin-bottom:12px">您尚未获取该服务的访问授权</div>
                 <div style="display:flex;gap:8px;justify-content:center">
                   ${m.trialEnabled ? `<button class="btn btn-outline btn-sm" id="btn-open-trial-side">申请试用</button>` : ""}
                   <button class="btn btn-primary btn-sm" id="btn-open-formal-side">申请正式授权</button>
                 </div>
               </div>`
            : m.invokeMode === "LOCAL"
              ? `<div style="background:#ecfdf5;border:1px solid #a7f3d0;border-radius:8px;padding:12px;font-size:12px;color:#065f46">
                   ✓ 已获正式授权：${esc(activeSub.appName)}
                 </div>
                 <div style="border:1px solid #e5e7eb;border-radius:8px;padding:14px">
                   <div style="font-weight:700;margin-bottom:4px">📦 ${esc(m.artifact?.fileName || "mcp-server.zip")}</div>
                   <div style="font-size:12px;color:#6b7280;margin-bottom:8px">大小：${esc(m.artifact?.size || "2.4MB")} · ${esc(m.artifact?.scanStatus || "安全扫描通过")}</div>
                   <button class="btn btn-primary btn-sm" id="btn-download-local">下载制品包到本地</button>
                 </div>`
              : `<div style="display:flex;justify-content:space-between;align-items:center">
                   <span style="font-size:12px;color:#6b7280">当前凭证上下文</span>
                   <select id="sel-detail-sub" class="form-select" style="width:auto;padding:4px 8px">
                     ${m.mySubscriptions.map((s) => `<option value="${s.id}" ${s.id === activeSub.id ? "selected" : ""}>${s.grantType === "TRIAL" ? "试用授权" : `正式 · ${s.appName}`}</option>`).join("")}
                   </select>
                 </div>
                 ${activeSub.grantType === "TRIAL"
                   ? `<div style="background:#fef9e7;border:1px solid #fde68a;border-radius:6px;padding:10px 12px;font-size:12px;color:#92400e">
                        <div>试用到期：${esc(activeSub.expireAt.replace("T", " ").slice(0, 19))}</div>
                        <div style="font-weight:700;margin-top:2px">剩余调用次数：${activeSub.remainingQuota} / ${activeSub.totalQuota} 次</div>
                      </div>`
                   : `<div style="background:#eff6ff;border-radius:6px;padding:8px 12px;font-size:12px;color:#1e40af">正式应用凭证 · 有效期至 ${esc(activeSub.expireAt)}</div>`}
                 <div class="code-block">${esc(configJson)}</div>
                 <div style="display:flex;gap:8px">
                   <button class="btn btn-secondary btn-sm" style="flex:1" id="btn-copy-cfg">复制配置 JSON</button>
                   <button class="btn btn-secondary btn-sm" id="btn-toggle-reveal">${state.revealToken ? "隐藏" : "明文"}</button>
                 </div>
                 <button class="btn btn-primary" data-nav="portal:P04:${m.mcpCode}">去 MCP 实验场体验 →</button>`}
        </aside>
      </div>
    </div>
  `;
}

function renderDetailTab(m) {
  return `
    <div style="display:flex;flex-direction:column;gap:18px">
      <div>
        <h3 style="font-size:15px;margin-bottom:6px">功能说明</h3>
        <p style="color:#4b5563">${esc(m.summary)}</p>
      </div>
      <div>
        <h3 style="font-size:15px;margin-bottom:6px">使用说明</h3>
        <div style="background:#f8fafc;border-radius:8px;padding:12px 14px;white-space:pre-line;font-size:13px;color:#374151">${esc(m.usageMd)}</div>
      </div>
      <div>
        <h3 style="font-size:15px;margin-bottom:10px">工具列表（Tools · 共 ${m.tools.length} 个）</h3>
        <div style="display:flex;flex-direction:column;gap:10px">
          ${m.tools.map((t) => `
            <div style="border:1px solid #e5e7eb;background:#f9fafb;border-radius:8px;padding:14px">
              <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px">
                <div style="display:flex;align-items:center;gap:8px">
                  <strong>${esc(t.toolCnName)}</strong>
                  <code style="font-size:12px;color:#6b7280">${esc(t.toolName)}</code>
                  ${riskBadge(t.riskLevel)}
                </div>
                <button class="btn-link" data-open-schema="${esc(t.toolName)}">查看参数 Schema →</button>
              </div>
              <div style="font-size:12px;color:#4b5563">${esc(t.desc)}</div>
            </div>
          `).join("")}
        </div>
      </div>
      ${m.docs?.length ? `
        <div>
          <h3 style="font-size:15px;margin-bottom:8px">参考文档</h3>
          ${m.docs.map((d) => `
            <div style="display:flex;justify-content:space-between;padding:10px 14px;background:#f9fafb;border:1px solid #e5e7eb;border-radius:6px;font-size:13px">
              <span>📄 ${esc(d.name)} (${esc(d.size)})</span>
              <button class="btn-link" onclick="alert('已开始下载参考文档：${esc(d.name)}')">下载文档</button>
            </div>
          `).join("")}
        </div>` : ""}
    </div>
  `;
}

function renderInspectorTab(m, activeSub) {
  if (!activeSub) {
    return `<div style="padding:36px;text-align:center;color:#6b7280">请先在右侧「申请试用」或「申请正式授权」后再进行工具在线调测。</div>`;
  }
  const tool = m.tools.find((t) => t.toolName === state.inspectorToolName) || m.tools[0];
  const props = tool?.inputSchema?.properties || {};
  const required = tool?.inputSchema?.required || [];
  return `
    <div style="display:flex;flex-direction:column;gap:16px">
      <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px">
        <div style="display:flex;align-items:center;gap:8px">
          <select id="sel-insp-tool" class="form-select" style="width:auto;font-weight:600">
            ${m.tools.map((t) => `<option value="${esc(t.toolName)}" ${t.toolName === tool.toolName ? "selected" : ""}>${esc(t.toolCnName)} (${esc(t.toolName)})</option>`).join("")}
          </select>
          ${riskBadge(tool.riskLevel)}
        </div>
        <div style="display:flex;align-items:center;gap:8px">
          <button class="pill ${!state.inspectorRawMode ? "active" : ""}" id="btn-mode-form">表单模式</button>
          <button class="pill ${state.inspectorRawMode ? "active" : ""}" id="btn-mode-raw">Raw JSON</button>
          <button class="btn-link" id="btn-fill-example">一键填充示例</button>
        </div>
      </div>

      ${!state.inspectorRawMode
        ? `<div>
            ${Object.entries(props).map(([k, p]) => `
              <div class="form-group">
                <label class="form-label">${required.includes(k) ? `<span style="color:#ef4444">* </span>` : ""}${esc(k)} <span style="color:#9ca3af;font-weight:400">(${esc(p.type || "string")} · ${esc(p.description || "")})</span></label>
                <input class="form-input insp-field" data-key="${esc(k)}" value="${esc(state.inspectorFormValues[k] ?? "")}" />
              </div>
            `).join("")}
          </div>`
        : `<textarea id="insp-raw-input" class="form-textarea" rows="6" style="font-family:monospace">${esc(state.inspectorRawText)}</textarea>`}

      <div style="display:flex;gap:10px">
        <button class="btn btn-primary" id="btn-exec-tool">▶ 执行工具调用</button>
        <button class="btn btn-secondary" id="btn-reset-tool">重置参数</button>
      </div>

      ${state.inspectorResult ? `
        <div style="border-top:1px solid #e5e7eb;padding-top:14px">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
            <div style="display:flex;gap:8px;align-items:center">
              <strong>响应结果</strong>
              <span class="badge ${state.inspectorResult.ok ? "badge-green" : "badge-red"}">${state.inspectorResult.statusCode}</span>
              ${state.inspectorResult.latencyMs ? `<span style="font-size:12px;color:#6b7280">耗时：${state.inspectorResult.latencyMs}ms</span>` : ""}
            </div>
            ${state.inspectorResult.messageId ? `<span style="font-size:11px;color:#6b7280">x-sg-mcp-message-id: <code>${esc(state.inspectorResult.messageId)}</code></span>` : ""}
          </div>
          <div class="code-block">${esc(JSON.stringify(state.inspectorResult.payload, null, 2))}</div>
        </div>` : ""}
    </div>
  `;
}

// ===================== P04: AI 实验场 (MCP + Skill 双引擎协同) =====================
function renderP04() {
  const remoteMcps = state.marketItems.filter((m) => m.invokeMode === "REMOTE");
  const listedSkills = state.skillItems || [];
  return `
    <div class="playground-shell">
      <aside class="chat-sidebar" style="overflow-y:auto">
        <button class="btn btn-primary" id="btn-pg-new">+ 新建对话</button>
        <div style="font-size:11px;color:#9ca3af;margin-top:8px">快速体验指令</div>
        <button class="cat-item" data-pg-preset="按企业数仓口径汇总 2026 核心业务线调用量，并生成 BI 柱状图洞察报告">📊 BI 洞察 Skill + 图表 MCP</button>
        <button class="cat-item" data-pg-preset="请帮我查询 13800138000 已订购的业务套餐">🔍 综合业务套餐查询</button>
        <button class="cat-item" data-pg-preset="请帮我给 13800138000 发起 200 元重复扣费退费调账">⚠ 高危调账 (触发 HITL)</button>

        <div style="font-size:11px;color:#6d28d9;font-weight:700;margin-top:10px">挂载 Skill 技能 (${state.pgMountedSkills.length}/3)</div>
        <div style="display:flex;flex-direction:column;gap:5px">
          ${listedSkills.map((s) => {
            const on = state.pgMountedSkills.includes(s.skillCode);
            return `<label style="display:flex;align-items:center;gap:8px;font-size:12px;padding:6px 8px;border-radius:6px;background:${on ? "#f5f3ff" : "#f9fafb"};border:1px solid ${on ? "#ddd6fe" : "transparent"};cursor:pointer">
              <input type="checkbox" class="pg-skill-chk" value="${s.skillCode}" ${on ? "checked" : ""} />
              <span style="color:${on ? "#5b21b6" : "#374151"}">${esc(s.nameCn)}</span>
            </label>`;
          }).join("")}
        </div>

        <div style="font-size:11px;color:#1d4ed8;font-weight:700;margin-top:10px">挂载 Remote MCP (${state.pgMounted.length}/5)</div>
        <div style="display:flex;flex-direction:column;gap:5px">
          ${remoteMcps.map((m) => {
            const on = state.pgMounted.includes(m.mcpCode);
            return `<label style="display:flex;align-items:center;gap:8px;font-size:12px;padding:6px 8px;border-radius:6px;background:${on ? "#eff6ff" : "#f9fafb"};border:1px solid ${on ? "#bfdbfe" : "transparent"};cursor:pointer">
              <input type="checkbox" class="pg-mount-chk" value="${m.mcpCode}" ${on ? "checked" : ""} />
              <span>${esc(m.nameCn)}</span>
            </label>`;
          }).join("")}
        </div>
      </aside>
      <main class="chat-main">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px">
          <h2 style="font-size:16px">AI 实验场 · MCP + Skill 双引擎协同调试</h2>
          <div class="pill-group">
            ${state.pgMountedSkills.map((code) => {
              const found = listedSkills.find((s) => s.skillCode === code);
              return `<span class="badge badge-violet">✦ ${esc(found?.nameCn || code)}</span>`;
            }).join("")}
            ${state.pgMounted.map((code) => {
              const found = remoteMcps.find((m) => m.mcpCode === code);
              return `<span class="badge badge-blue">✓ ${esc(found?.nameCn || code)}</span>`;
            }).join("")}
          </div>
        </div>
        <div class="chat-messages" id="pg-msg-list">
          ${state.pgMessages.map((msg, idx) => msg.role === "user"
            ? `<div class="msg-user">${esc(msg.text)}</div>`
            : `<div class="msg-ai">
                ${msg.activatedSkill ? `
                  <details class="skill-act-card" open>
                    <summary style="cursor:pointer;display:flex;justify-content:space-between;font-weight:600;color:#5b21b6">
                      <span>✦ 已激活 Skill 工作流：${esc(msg.activatedSkill.slug)} (${esc(msg.activatedSkill.version || "v1.0")})</span>
                      <span style="color:#7c3aed">渐进式披露已就绪</span>
                    </summary>
                    <div style="margin-top:6px;font-size:11.5px;display:flex;flex-direction:column;gap:3px">
                      ${(msg.activatedSkill.steps || []).map((st, i) => `<div>${i + 1}. ${esc(st)}</div>`).join("")}
                    </div>
                  </details>` : ""}
                ${msg.toolCall ? `
                  <details class="tool-call-card">
                    <summary style="cursor:pointer;display:flex;justify-content:space-between;font-weight:600;color:#0369a1">
                      <span>⚙ 已调用 MCP 工具：${esc(msg.toolCall.mcpName)} → ${esc(msg.toolCall.toolName)}</span>
                      <span style="color:#047857">✓ ${msg.toolCall.latencyMs || 120}ms · 展开入参/出参</span>
                    </summary>
                    <div class="code-block" style="margin-top:8px">${esc(JSON.stringify({ arguments: msg.toolCall.arguments, result: msg.toolCall.result }, null, 2))}</div>
                  </details>` : ""}
                ${msg.hitlRequired && !msg.hitlHandled ? `
                  <div class="hitl-card">
                    <strong>⚠ 高危工具调用人工确认 (Human-in-the-Loop)</strong>
                    <div style="font-size:12px">网关已挂起高危工具 <code>${esc(msg.toolCall.toolName)}</code>（入参：${esc(JSON.stringify(msg.toolCall.arguments))}），请确认是否放行执行：</div>
                    <div style="display:flex;gap:10px;justify-content:flex-end">
                      <button class="btn btn-secondary btn-sm" data-hitl-reject="${idx}">拒绝执行</button>
                      <button class="btn btn-danger btn-sm" data-hitl-approve="${idx}">确认放行执行</button>
                    </div>
                  </div>` : ""}
                <div>${esc(msg.text)}</div>
                ${msg.chart ? `
                  <div style="background:#f9fafb;border:1px solid #e5e7eb;border-radius:8px;padding:14px">
                    <div style="font-weight:700;font-size:13px;margin-bottom:10px">${esc(msg.chart.title)}</div>
                    ${msg.chart.bars.map((b) => `
                      <div style="display:flex;align-items:center;gap:10px;margin-bottom:8px;font-size:12px">
                        <span style="width:100px;color:#374151">${esc(b.label)}</span>
                        <div style="height:18px;border-radius:4px;background:${b.color};width:${Math.round((b.value / 150) * 360)}px"></div>
                        <strong>${b.value} 万</strong>
                      </div>
                    `).join("")}
                  </div>` : ""}
              </div>`).join("")}
        </div>
        <div class="card" style="padding:12px 16px">
          <textarea id="pg-input" class="form-textarea" rows="2" style="border:none;padding:0;resize:none" placeholder="输入您的问题，体验 Skill SOP 与企业已授权 MCP 工具双引擎协同执行...">${esc(state.pgInput)}</textarea>
          <div style="display:flex;justify-content:space-between;align-items:center;margin-top:10px">
            <select id="pg-model-sel" class="form-select" style="width:auto">
              ${["Qwen3-Coder-480B", "DeepSeek-R1-Enterprise", "GLM-4-Plus-Internal"].map((md) => `<option ${md === state.pgModel ? "selected" : ""}>${md}</option>`).join("")}
            </select>
            <button class="btn btn-primary btn-sm" id="btn-pg-send">发送 ↑</button>
          </div>
        </div>
      </main>
    </div>
  `;
}

// ===================== P05: 我的服务与凭证中心 (MCP + Skills) =====================
function renderP05() {
  const filtered = state.subs.filter((s) => state.subsFilter === "ALL" || s.grantType === state.subsFilter || s.status === state.subsFilter);
  const graceSub = state.subs.find((s) => s.graceOldToken && s.status === "ACTIVE");
  const isSkillsTab = state.p05Tab === "skills";
  return `
    <div class="container">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px;flex-wrap:wrap;gap:12px">
        <h2 style="font-size:20px">我的服务与凭证中心</h2>
        ${!isSkillsTab ? `
          <div class="pill-group">
            ${[["ALL", "全部"], ["FORMAL", "正式授权"], ["TRIAL", "试用中"], ["REVOKED", "已吊销"]].map(([k, l]) =>
              `<button class="pill ${state.subsFilter === k ? "active" : ""}" data-sub-filter="${k}">${l}</button>`
            ).join("")}
          </div>` : `<button class="btn btn-outline-violet btn-sm" data-nav="portal:S01">+ 去 Skill 广场发现更多技能</button>`}
      </div>

      <div class="tabs">
        <button class="tab-btn ${!isSkillsTab ? "active" : ""}" data-p05-tab="mcp">MCP 授权与凭证 (${state.subs.length})</button>
        <button class="tab-btn ${isSkillsTab ? "active-violet" : ""}" data-p05-tab="skills">我安装的 Skills (${state.mySkillInstalls.length})</button>
      </div>

      ${!isSkillsTab ? `
        ${graceSub ? `
          <div style="background:#fef9e7;border:1px solid #fde68a;border-radius:8px;padding:12px 16px;margin-bottom:16px;font-size:13px;color:#92400e">
            ⚡ 密钥轮换双活提示：应用「${esc(graceSub.appName)}」的新密钥已生效，旧密钥处于 24 小时平滑过渡期，业务可零中断切换。
          </div>` : ""}
        <div class="card">
          <table class="data-table">
            <thead><tr><th>MCP 服务</th><th>应用 / 用户</th><th>授权类型</th><th>当前凭证 (脱敏)</th><th>配额 / 有效期</th><th>状态</th><th>操作</th></tr></thead>
            <tbody>
              ${filtered.map((s) => `
                <tr>
                  <td><strong>${esc(s.mcpName)}</strong><div style="font-size:11px;color:#9ca3af">${s.mcpCode}</div></td>
                  <td>${esc(s.appName)}</td>
                  <td><span class="badge ${s.grantType === "FORMAL" ? "badge-blue" : "badge-amber"}">${s.grantType === "FORMAL" ? "正式授权" : "自助试用"}</span></td>
                  <td><code>${esc(s.tokenMasked)}</code>${s.graceOldToken ? `<div><span class="badge badge-amber">双活过渡中</span></div>` : ""}</td>
                  <td>${s.grantType === "TRIAL" ? `剩余 ${s.remainingQuota}/${s.totalQuota} 次` : `至 ${esc(s.expireAt)}`}</td>
                  <td>${statusBadge(s.status)}</td>
                  <td>
                    ${s.status === "ACTIVE" ? `
                      <button class="btn-link" data-nav="portal:P03:${s.mcpCode}">去调试</button>
                      ${s.grantType === "FORMAL" ? `<button class="btn-link" data-rotate-sub="${s.id}">轮换密钥</button>` : ""}
                      <button class="btn-link danger" data-revoke-sub="${s.id}">吊销</button>
                    ` : "—"}
                  </td>
                </tr>
              `).join("")}
            </tbody>
          </table>
        </div>
      ` : `
        <div class="card">
          ${state.mySkillInstalls.length === 0
            ? `<div style="text-align:center;padding:36px;color:#6b7280">您尚未安装任何 Skill 连接器，请前往「Skill 广场」一键安装。</div>`
            : `<table class="data-table">
                <thead><tr><th>Skill 技能</th><th>版本</th><th>安装客户端</th><th>本地安装路径</th><th>安装时间</th><th>操作</th></tr></thead>
                <tbody>
                  ${state.mySkillInstalls.map((inst) => `
                    <tr>
                      <td>
                        <strong>${esc(inst.skill.nameCn)}</strong>
                        <div class="skill-slug">${esc(inst.skill.slug)}</div>
                      </td>
                      <td><span class="badge badge-violet">${esc(inst.skill.version)}</span></td>
                      <td><span class="badge badge-gray">${esc(inst.client)}</span></td>
                      <td><code style="font-size:12px">${esc(inst.installPath)}</code></td>
                      <td style="font-size:12px;color:#6b7280">${esc(inst.installedAt)}</td>
                      <td>
                        <button class="btn-link" data-nav="portal:S02:${inst.skillCode}">详情</button>
                        <button class="btn-link" data-nav="portal:P04:${inst.skillCode}">去实验场</button>
                        <button class="btn-link danger" data-uninstall-skill="${inst.skillCode}">移除</button>
                      </td>
                    </tr>
                  `).join("")}
                </tbody>
              </table>`}
        </div>
      `}
    </div>
  `;
}

// ===================== 管控侧通用外壳 (C01 - C08 & I01 - I04) =====================
function renderConsoleShell(innerHtml) {
  const pending = state.bootstrap?.counts?.pendingOrders || 0;
  const menus = [
    ["C01", "C01 机构与应用管理"],
    ["C02", "C02 MCP 服务管理"],
    ["C03", "C03 存量 API 零代码封装"],
    ["C04", `C04 审批与验证工作台${pending ? ` (${pending})` : ""}`],
    ["C05", "C05 域名证书与网络策略"],
    ["C06", "C06 监控与全链路审计"],
    ["C07", "C07 审批流程设计器"],
  ];
  const iamMenus = [
    ["I01", "I01 企业级组织架构"],
    ["I02", "I02 账户与4A从账号"],
    ["I03", "I03 角色权限与SoD"],
    ["I04", "I04 认证体系与IdP"],
  ];
  const cur = state.page === "C02-F" ? "C02" : state.page === "C07-D" ? "C07" : state.page;
  return `
    <div class="console-shell">
      <aside class="console-sidebar">
        <div class="console-side-title">企业连接器管控中心</div>
        <div class="console-side-sub">Control Plane · MCP &amp; Skill v3.0</div>
        <div class="side-group-label">组织与身份认证 (IAM)</div>
        ${iamMenus.map(([id, label]) => `
          <button class="side-btn ${cur === id ? "active" : ""}" data-nav="console:${id}">${esc(label)}</button>
        `).join("")}
        <div class="side-group-label" style="margin-top:8px">MCP 连接器治理</div>
        ${menus.map(([id, label]) => `
          <button class="side-btn ${cur === id ? "active" : ""}" data-nav="console:${id}">${esc(label)}</button>
        `).join("")}
        <div class="side-group-label" style="margin-top:8px;color:#a78bfa">Skill 连接器治理</div>
        <button class="side-btn ${cur === "C08" ? "active-violet" : ""}" data-nav="console:C08">C08 Skill 资产与发布管理</button>
      </aside>
      <main class="console-main">${innerHtml}</main>
    </div>
  `;
}

function renderC01() {
  return renderConsoleShell(`
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:18px">
      <h2 style="font-size:20px">机构与应用管理（多租户与职责分离）</h2>
      <button class="btn btn-primary" id="btn-open-new-app">+ 新增应用</button>
    </div>
    <div class="card" style="margin-bottom:18px">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px">
        <strong style="color:#0f3d8a">当前服务机构：00601 · 信息技术中心能力运营中心（归属组织：006 集团数智化部）</strong>
        <span class="badge badge-green">已入驻 · 生产可用</span>
      </div>
      <div style="font-size:12px;color:#6b7280">职责分离约束（SoD）：应用创建申请提交人与审批人不可为同一账号；每个应用必须绑定唯一主密钥管理员。</div>
    </div>
    <div class="card">
      <table class="data-table">
        <thead><tr><th>应用编码</th><th>应用名称</th><th>所属网关 / 数据中心</th><th>峰值 QPS / 超时</th><th>主密钥管理员</th><th>状态</th></tr></thead>
        <tbody>
          ${state.orgsApps.apps.map((a) => `
            <tr>
              <td><code>${a.appCode}</code></td>
              <td><strong>${esc(a.appName)}</strong></td>
              <td>${esc(a.gateway)}</td>
              <td>${a.maxQps} QPS / ${a.timeoutMs / 1000}s</td>
              <td>${esc(a.keyAdmin)}</td>
              <td>${statusBadge(a.status)}</td>
            </tr>
          `).join("")}
        </tbody>
      </table>
    </div>
  `);
}

function renderC02() {
  const b = state.bootstrap;
  return renderConsoleShell(`
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:18px">
      <h2 style="font-size:20px">MCP 服务生命周期管理</h2>
      <div style="display:flex;gap:10px">
        <button class="btn btn-outline" data-nav="console:C03">⚡ 存量 API 零代码封装</button>
        <button class="btn btn-primary" data-nav="console:C02-F">+ 新增 MCP 服务</button>
      </div>
    </div>
    <div class="kpi-grid">
      <div class="kpi-card"><div style="font-size:12px;color:#6b7280">已上架 MCP 服务</div><div class="kpi-val" style="color:#1677ff">${b?.counts?.totalListed || 0}</div><div style="font-size:11px;color:#9ca3af">精选能力 ${b?.counts?.featured || 0} 个</div></div>
      <div class="kpi-card"><div style="font-size:12px;color:#6b7280">今日网关总调用</div><div class="kpi-val" style="color:#10b981">128,450</div><div style="font-size:11px;color:#9ca3af">P99 附加延迟 14.2ms</div></div>
      <div class="kpi-card"><div style="font-size:12px;color:#6b7280">全局调用成功率</div><div class="kpi-val" style="color:#0ea5e9">99.94%</div><div style="font-size:11px;color:#9ca3af">零凭证泄露事件</div></div>
      <div class="kpi-card"><div style="font-size:12px;color:#6b7280">待处理审批工单</div><div class="kpi-val" style="color:#f59e0b">${b?.counts?.pendingOrders || 0}</div><div style="font-size:11px;color:#9ca3af">点击 C04 立即审批</div></div>
    </div>
    <div class="card">
      <table class="data-table">
        <thead><tr><th>服务编码</th><th>MCP 服务名称</th><th>模式 / 协议</th><th>服务状态</th><th>上架状态</th><th>精选</th><th>操作</th></tr></thead>
        <tbody>
          ${state.consoleMcps.map((m) => `
            <tr>
              <td><code>${m.mcpCode}</code></td>
              <td><strong>${esc(m.nameCn)}</strong><div style="font-size:11px;color:#9ca3af">${esc(m.nameEn)}</div></td>
              <td>${m.invokeMode} · ${esc(m.transport.join("/"))}</td>
              <td>${statusBadge(m.status)}</td>
              <td><span class="badge ${m.marketStatus === "LISTED" ? "badge-green" : "badge-gray"}">${m.marketStatus === "LISTED" ? "已上架" : "未上架"}</span></td>
              <td>${m.featured ? `<span class="badge badge-amber">精选</span>` : "普通"}</td>
              <td>
                <button class="btn-link" data-nav="portal:P02:${m.mcpCode}">详情</button>
                ${m.status === "CREATED" || m.status === "DRAFT" ? `<button class="btn-link" data-mcp-act="publish:${m.mcpCode}">提交发布</button>` : ""}
                ${m.status === "PUBLISHED" && m.marketStatus !== "LISTED" ? `<button class="btn-link" data-mcp-act="list:${m.mcpCode}">上架</button>` : ""}
                ${m.marketStatus === "LISTED" ? `<button class="btn-link" data-mcp-act="toggle-featured:${m.mcpCode}">${m.featured ? "取消精选" : "设为精选"}</button><button class="btn-link danger" data-mcp-act="unlist:${m.mcpCode}">下架</button>` : ""}
              </td>
            </tr>
          `).join("")}
        </tbody>
      </table>
    </div>
  `);
}

function renderC02F() {
  const isRemote = state.regForm.invokeMode === "REMOTE";
  return renderConsoleShell(`
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:18px">
      <h2 style="font-size:20px">← 新增 MCP 服务（Remote / Local 动态联动）</h2>
      <div style="display:flex;gap:10px">
        <button class="btn btn-secondary" data-nav="console:C02">取消</button>
        <button class="btn btn-outline" id="btn-reg-draft">保存草稿</button>
        <button class="btn btn-primary" id="btn-reg-submit">提交并触发审批</button>
      </div>
    </div>
    ${state.regPreviewWf?.workflow ? `
      <div style="background:#eff6ff;border:1px solid #bfdbfe;border-radius:8px;padding:12px 16px;margin-bottom:16px;display:flex;justify-content:space-between;align-items:center;gap:12px">
        <div style="font-size:12px;color:#0f3d8a">
          <div style="margin-bottom:4px">
            <span class="badge badge-blue">提交后自动触发 BPMN 2.0 审批流</span>
            <strong style="margin-left:6px">${esc(state.regPreviewWf.workflow.name)} (v${state.regPreviewWf.workflow.version})</strong>
            <span style="color:#4b5563;margin-left:6px">· ${esc(state.regPreviewWf.matchedBy)}</span>
          </div>
          <div>预计审批路径：<strong>${esc(state.regPreviewWf.workflow.chainPreview)}</strong></div>
        </div>
        <button class="btn btn-outline btn-sm" data-nav="console:C07">调整我的审批流程 →</button>
      </div>
    ` : ""}
    <div class="card" style="margin-bottom:16px">
      <h3 style="font-size:15px;color:#0f3d8a;margin-bottom:12px">一、基本信息定义</h3>
      <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:14px">
        <div class="form-group"><label class="form-label">* 所属应用</label>
          <select id="rf-app" class="form-select">${state.orgsApps.apps.map((a) => `<option value="${a.appCode}">${a.appCode} · ${esc(a.appName)}</option>`).join("")}</select>
        </div>
        <div class="form-group"><label class="form-label">* MCP 英文名 (全局唯一)</label><input id="rf-en" class="form-input" placeholder="如：crm-insight-mcp" /></div>
        <div class="form-group"><label class="form-label">* MCP 中文名 (全局唯一)</label><input id="rf-cn" class="form-input" placeholder="如：客户洞察分析 MCP" /></div>
      </div>
      <div style="display:flex;gap:16px;align-items:center;margin-bottom:12px">
        <span class="form-label">* 调用方式：</span>
        <button class="pill ${isRemote ? "active" : ""}" data-rf-mode="REMOTE">远程调用 (Remote)</button>
        <button class="pill ${!isRemote ? "active" : ""}" data-rf-mode="LOCAL">本地调用 (Local · 制品/命令)</button>
      </div>
      <div class="form-group"><label class="form-label">* 服务简介</label><input id="rf-summary" class="form-input" placeholder="简述该 MCP 提供的核心能力与适用场景" /></div>
    </div>

    ${isRemote ? `
      <div class="card" style="margin-bottom:16px">
        <h3 style="font-size:15px;color:#0f3d8a;margin-bottom:12px">二、接入 MCP 网关信息（Remote 模式专属）</h3>
        <div style="display:grid;grid-template-columns:2fr 1fr 1fr;gap:14px">
          <div class="form-group"><label class="form-label">* 后端 HTTPS Endpoint URL</label><input id="rf-endpoint" class="form-input" value="https://new-mcp.app.corp.internal:8443/mcp" /></div>
          <div class="form-group"><label class="form-label">* 超时时间 (ms)</label><input id="rf-timeout" class="form-input" value="15000" /></div>
          <div class="form-group"><label class="form-label">* 最大流控 (QPS)</label><input id="rf-qps" class="form-input" value="300" /></div>
        </div>
      </div>
      <div class="card">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px">
          <h3 style="font-size:15px;color:#0f3d8a">三、工具信息定义（Tools Schema）</h3>
          <button class="btn btn-outline btn-sm" id="btn-probe-tools">⚡ 自动探测后端 Tools</button>
        </div>
        ${state.regForm.tools.length === 0
          ? `<div style="color:#9ca3af;font-size:13px;padding:12px;background:#f9fafb;border-radius:6px">点击右上角「⚡ 自动探测后端 Tools」，由网关自动拉取后端 tools/list 并填充表单。</div>`
          : state.regForm.tools.map((t) => `<div style="padding:10px 12px;background:#f8fafc;border-radius:6px;margin-bottom:6px;display:flex;justify-content:space-between"><span><strong>${esc(t.toolCnName)}</strong> (<code>${esc(t.toolName)}</code>) — ${esc(t.desc)}</span>${riskBadge(t.riskLevel)}</div>`).join("")}
      </div>` : `
      <div class="card">
        <h3 style="font-size:15px;color:#0f3d8a;margin-bottom:12px">二、本地制品分发与安全扫描（Local 模式专属）</h3>
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:14px">
          <div class="form-group"><label class="form-label">* 开发语言与版本</label><input class="form-input" value="Python 3.11 / Node 22" /></div>
          <div class="form-group"><label class="form-label">* 制品版本号</label><input class="form-input" value="v1.0.0" /></div>
        </div>
        <div style="padding:12px;background:#fef9e7;border:1px solid #fde68a;border-radius:6px;font-size:12px;color:#92400e">安全准入要求：Local 模式制品包（.zip ≤ 200MB）必须附带磐舟等可信平台代码安全扫描报告（0 高危漏洞）方可提交审核。</div>
      </div>`}
  `);
}

function renderC03() {
  return renderConsoleShell(`
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:18px">
      <h2 style="font-size:20px">存量 API 零代码封装引擎（API-to-MCP）</h2>
      <span class="badge badge-blue">支持网关零代码实时协议转换</span>
    </div>
    <div class="card" style="margin-bottom:16px">
      <div style="display:grid;grid-template-columns:1fr 1fr;gap:14px;margin-bottom:14px">
        <div class="form-group"><label class="form-label">* 封装后 MCP 英文名</label><input id="wrap-en" class="form-input" value="crm-zero-code-mcp" /></div>
        <div class="form-group"><label class="form-label">* 封装后 MCP 中文名</label><input id="wrap-cn" class="form-input" value="存量CRM零代码封装 MCP" /></div>
      </div>
      <div style="display:grid;grid-template-columns:1fr 1fr;gap:14px">
        <div data-wrap-mode="GATEWAY_PROXY" style="cursor:pointer;padding:14px;border-radius:8px;border:1.5px solid ${state.wrapMode === "GATEWAY_PROXY" ? "#1677ff" : "#e5e7eb"};background:${state.wrapMode === "GATEWAY_PROXY" ? "#eff6ff" : "#fff"}">
          <strong>● 模式 A：网关零代码托管代理（推荐 · 免部署）</strong>
          <div style="font-size:12px;color:#4b5563;margin-top:4px">MCP Gateway 自动编译路由并完成 JSON-RPC ↔ REST 协议转换，提交后立即可用。</div>
        </div>
        <div data-wrap-mode="ARTIFACT_PKG" style="cursor:pointer;padding:14px;border-radius:8px;border:1.5px solid ${state.wrapMode === "ARTIFACT_PKG" ? "#1677ff" : "#e5e7eb"};background:${state.wrapMode === "ARTIFACT_PKG" ? "#eff6ff" : "#fff"}">
          <strong>○ 模式 B：导出标准引擎制品包（独立部署）</strong>
          <div style="font-size:12px;color:#4b5563;margin-top:4px">自动构建容器镜像 + 配置文件 + 安全扫描报告，供提供方私有环境部署。</div>
        </div>
      </div>
    </div>
    <div class="card">
      <h3 style="font-size:15px;margin-bottom:12px">勾选企业网关（AMG）已发布 API（自动生成 Tool Schema）</h3>
      <table class="data-table">
        <thead><tr><th style="width:40px">选择</th><th>API 编码 : 版本</th><th>HTTP 路径</th><th>自动映射 Tool 名</th><th>风险等级</th></tr></thead>
        <tbody>
          ${state.legacyApis.map((a) => `
            <tr>
              <td><input type="checkbox" class="wrap-api-chk" value="${a.apiCode}" ${state.wrapSelectedApis.includes(a.apiCode) ? "checked" : ""} /></td>
              <td><code>${a.apiCode}:${a.version}</code></td>
              <td><span class="badge badge-gray">${a.method}</span> <code>${esc(a.path)}</code></td>
              <td><strong>${esc(a.defaultTool)}</strong><div style="font-size:11px;color:#6b7280">${esc(a.cnName)} — ${esc(a.desc)}</div></td>
              <td>${riskBadge(a.risk)}</td>
            </tr>
          `).join("")}
        </tbody>
      </table>
      <div style="display:flex;justify-content:flex-end;margin-top:16px">
        <button class="btn btn-primary" id="btn-submit-wrap">⚡ 一键提交封装并同步至 MCP 广场 →</button>
      </div>
    </div>
  `);
}

function renderC04() {
  const curOrder = state.orders.find((o) => o.orderNo === state.selectedOrderNo) || state.orders[0];
  const trace = state.activeOrderTrace;
  const curNode = trace?.currentNodes?.[0];
  return renderConsoleShell(`
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:18px">
      <h2 style="font-size:20px">审批与自动化连通性验证工作台</h2>
      <button class="btn btn-outline btn-sm" data-nav="console:C07">⚙ 自定义 BPMN 2.0 审批流程</button>
    </div>
    <div style="display:grid;grid-template-columns:340px 1fr;gap:18px;align-items:start">
      <div class="card" style="padding:14px;display:flex;flex-direction:column;gap:10px">
        <strong style="font-size:14px">工单队列 (${state.orders.length})</strong>
        ${state.orders.map((o) => `
          <div data-sel-order="${o.orderNo}" style="cursor:pointer;padding:12px;border-radius:8px;border:1px solid ${o.orderNo === curOrder?.orderNo ? "#1677ff" : "#e5e7eb"};background:${o.orderNo === curOrder?.orderNo ? "#eff6ff" : "#f9fafb"}">
            <div style="display:flex;justify-content:space-between;margin-bottom:4px">${statusBadge(o.status)}<span style="font-size:11px;color:#6b7280">${o.createdAt}</span></div>
            <div style="font-weight:600;font-size:13px;margin-bottom:2px">${esc(o.title)}</div>
            <div style="font-size:11px;color:#6b7280">单号：${o.orderNo} · 申请人：${esc(o.applicantName)}</div>
            ${o.workflowName ? `<div style="font-size:11px;color:#1d4ed8;margin-top:4px">流程：${esc(o.workflowName)} · 节点：${esc(o.currentNodeName || "")}</div>` : ""}
          </div>
        `).join("")}
      </div>
      <div class="card">
        ${!curOrder ? `<div style="color:#9ca3af">暂无工单</div>` : `
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px">
            <h3 style="font-size:16px">${esc(curOrder.title)}</h3>
            ${statusBadge(curOrder.status)}
          </div>
          <div style="font-size:12px;color:#6b7280;margin-bottom:14px">工单号：${curOrder.orderNo} · MCP编码：${curOrder.mcpCode} · 申请人：${esc(curOrder.applicantName)}</div>

          ${trace ? `
            <div style="background:#f8fafc;border:1px solid #e5e7eb;border-radius:8px;padding:12px 14px;margin-bottom:16px">
              <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
                <div style="display:flex;align-items:center;gap:8px">
                  <strong style="font-size:13px">BPMN 2.0 实时审批进度</strong>
                  <span class="badge badge-blue">${esc(trace.processName)} · v${trace.processVersion}</span>
                  ${curNode ? `<span class="badge badge-amber">当前节点：${esc(curNode.name)} (${esc(curNode.assigneeValue || "")})</span>` : ""}
                </div>
                <div style="font-size:11px;color:#6b7280">
                  <span style="color:#10b981;font-weight:600">■ 已通过</span> &nbsp;
                  <span style="color:#1677ff;font-weight:600">■ 当前待办</span> &nbsp;
                  <span style="color:#ef4444;font-weight:600">■ 已驳回</span>
                </div>
              </div>
              <div id="c04-bpmn-viewer" class="bpmn-viewer-box"></div>
              ${trace.logs?.length ? `
                <div style="margin-top:10px;border-top:1px dashed #e5e7eb;padding-top:8px;display:flex;flex-direction:column;gap:4px">
                  <div style="font-size:11px;font-weight:600;color:#4b5563">审批流转轨迹 (${trace.logs.length})</div>
                  ${trace.logs.map((lg) => `
                    <div style="font-size:11px;color:#374151;display:flex;justify-content:space-between;gap:8px">
                      <span>${lg.decision === "REJECT" ? "✕" : "✓"} <strong>${esc(lg.nodeName)}</strong>（${esc(lg.assigneeName)}）— ${esc(lg.comment)}</span>
                      <span style="color:#9ca3af;white-space:nowrap">${esc(lg.createdAt)}</span>
                    </div>
                  `).join("")}
                </div>
              ` : ""}
            </div>
          ` : ""}

          ${curOrder.orderType === "PUBLISH_VERIFY" ? `
            <div style="background:#f0fdf4;border:1px solid #86efac;border-radius:8px;padding:14px 16px;margin-bottom:16px">
              <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px">
                <strong style="color:#166534">⚡ 网关一键连通性自动探测（4 步协议验证）</strong>
                <button class="btn btn-outline btn-sm" id="btn-run-probe" data-order="${curOrder.orderNo}">${curOrder.probeReport ? "重新探测" : "立即执行探测"}</button>
              </div>
              ${curOrder.probeReport
                ? curOrder.probeReport.steps.map((s) => `<div style="font-size:12px;color:#14532d;margin-bottom:4px">✓ ${esc(s.step)} — ${esc(s.detail)} (${s.latencyMs}ms)</div>`).join("")
                : `<div style="font-size:12px;color:#15803d">点击右侧按钮从生产网关自动执行 TLS 握手、initialize、ping 与 tools/list 契约一致性检查。</div>`}
            </div>` : ""}

          ${curOrder.impactedApps?.length ? `
            <div style="background:#fef9e7;border:1px solid #fde68a;border-radius:8px;padding:12px 14px;margin-bottom:16px">
              <strong style="font-size:13px;color:#92400e">⚠ 变更影响面：以下 ${curOrder.impactedApps.length} 个已订购应用将受影响</strong>
              ${curOrder.impactedApps.map((a) => `<div style="font-size:12px;color:#78350f;margin-top:4px">• ${a.appCode} · ${esc(a.appName)}（负责人：${esc(a.owner)}）</div>`).join("")}
            </div>` : ""}

          ${curOrder.reason ? `<div style="background:#f8fafc;padding:10px 12px;border-radius:6px;font-size:13px;margin-bottom:16px"><strong>申请理由：</strong>${esc(curOrder.reason)}</div>` : ""}

          ${curOrder.status === "PENDING" ? `
            <div class="form-group"><label class="form-label">审核/验证意见</label><input id="order-comment" class="form-input" value="契约校验与安全审核通过，同意推进流程" /></div>
            <div style="display:flex;justify-content:space-between;align-items:center">
              <label style="font-size:13px;display:flex;align-items:center;gap:6px"><input type="checkbox" id="order-featured" checked /> 上架同时标记为「精选能力」</label>
              <div style="display:flex;gap:10px">
                <button class="btn btn-danger btn-sm" data-decide="REJECT:${curOrder.orderNo}">驳回</button>
                <button class="btn btn-success btn-sm" data-decide="APPROVE:${curOrder.orderNo}">${curNode ? `✓ 通过「${esc(curNode.name)}」并推进` : "✓ 审核通过并同步网关"}</button>
              </div>
            </div>` : `<div style="font-size:13px;color:#047857">审核结果：${esc(curOrder.comment || curOrder.status)}</div>`}
        `}
      </div>
    </div>
  `);
}

function renderC05() {
  return renderConsoleShell(`
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:18px">
      <h2 style="font-size:20px">域名、TLS 证书与线上网络策略管理</h2>
      <button class="btn btn-primary" id="btn-open-net-policy">+ 提交线上网络策略单</button>
    </div>
    <div style="display:grid;grid-template-columns:1fr 1fr;gap:16px;margin-bottom:20px">
      ${state.networkData.domains.map((d) => `
        <div class="card">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
            <strong>${esc(d.domain)}</strong>
            <span class="badge ${d.daysLeft <= 30 ? "badge-amber" : "badge-green"}">${d.daysLeft <= 30 ? `⚠ ${d.daysLeft} 天后到期` : `有效 · 剩 ${d.daysLeft} 天`}</span>
          </div>
          <div style="font-size:12px;color:#6b7280;margin-bottom:4px">绑定应用：${d.appCode} · ${esc(d.appName)} &nbsp;|&nbsp; 后端 IP：${esc(d.ip)}</div>
          <div style="font-size:12px;color:#4b5563">证书类型：${esc(d.certType)} (${d.algo} · 至 ${d.expireAt})</div>
        </div>
      `).join("")}
    </div>
    <div class="card">
      <h3 style="font-size:15px;margin-bottom:12px">线上网络策略申请单（替代原线下 Excel 邮件流程）</h3>
      <table class="data-table">
        <thead><tr><th>策略单号</th><th>所属机构</th><th>网络流向与平面</th><th>协议端口</th><th>状态</th><th>提交日期</th></tr></thead>
        <tbody>
          ${state.networkData.netPolicies.map((n) => `
            <tr><td><code>${n.policyNo}</code></td><td>${esc(n.orgName)}</td><td>${esc(n.route)}</td><td><code>${esc(n.port)}</code></td><td>${statusBadge(n.status)}</td><td>${n.createdAt}</td></tr>
          `).join("")}
        </tbody>
      </table>
    </div>
  `);
}

function renderC06() {
  const { kpi, items } = state.auditData;
  return renderConsoleShell(`
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:18px">
      <h2 style="font-size:20px">全链路可观测与安全审计中心（OpenTelemetry）</h2>
      <button class="btn btn-outline btn-sm" id="btn-export-csv">导出脱敏审计报告 (CSV)</button>
    </div>
    <div class="kpi-grid">
      <div class="kpi-card"><div style="font-size:12px;color:#6b7280">今日调用总量</div><div class="kpi-val" style="color:#1677ff">${kpi.totalCalls || 128450}</div></div>
      <div class="kpi-card"><div style="font-size:12px;color:#6b7280">网关 P99 附加延迟</div><div class="kpi-val" style="color:#10b981">${kpi.p99LatencyMs || 14.2} ms</div></div>
      <div class="kpi-card"><div style="font-size:12px;color:#6b7280">DLP 自动脱敏次数</div><div class="kpi-val" style="color:#0ea5e9">${kpi.dlpMasked || 1246}</div></div>
      <div class="kpi-card"><div style="font-size:12px;color:#6b7280">高危 HITL 拦截次数</div><div class="kpi-val" style="color:#ef4444">${kpi.hitlBlocked || 0}</div></div>
    </div>
    <div class="card">
      <div style="display:flex;gap:10px;margin-bottom:14px">
        <input id="audit-q" class="form-input" style="max-width:360px" value="${esc(state.auditQuery)}" placeholder="按 TraceID / x-sg-mcp-message-id / MCP编码 / 工具名检索..." />
        <button class="btn btn-primary btn-sm" id="btn-audit-search">精确溯源</button>
      </div>
      <table class="data-table">
        <thead><tr><th>调用时间</th><th>Message ID</th><th>MCP 服务 · 工具</th><th>调用方</th><th>来源 Agent</th><th>耗时</th><th>状态</th><th>操作</th></tr></thead>
        <tbody>
          ${items.map((l, idx) => `
            <tr>
              <td style="font-size:12px">${esc(l.time)}</td>
              <td><code style="font-size:11px">${esc(l.messageId)}</code></td>
              <td><strong>${esc(l.mcpName)}</strong><div style="font-size:11px;color:#6b7280">${esc(l.toolName)}</div></td>
              <td style="font-size:12px">${esc(l.caller)}</td>
              <td style="font-size:12px">${esc(l.agent)}</td>
              <td>${l.latencyMs} ms</td>
              <td><span class="badge ${l.status.startsWith("200") ? "badge-green" : "badge-red"}">${esc(l.status)}</span></td>
              <td><button class="btn-link" data-audit-detail="${idx}">链路详情 →</button></td>
            </tr>
          `).join("")}
        </tbody>
      </table>
    </div>
  `);
}

// ===================== 弹窗与抽屉 =====================
function openModal(html) {
  document.getElementById("modal-root").innerHTML = `<div class="backdrop" id="modal-backdrop"><div class="modal">${html}</div></div>`;
  document.getElementById("modal-backdrop").addEventListener("click", (e) => { if (e.target.id === "modal-backdrop") closeModal(); });
}
function closeModal() { document.getElementById("modal-root").innerHTML = ""; }

function openDrawer(html) {
  document.getElementById("drawer-root").innerHTML = `<div class="drawer-backdrop" id="drawer-backdrop"><div class="drawer">${html}</div></div>`;
  document.getElementById("drawer-backdrop").addEventListener("click", (e) => { if (e.target.id === "drawer-backdrop") closeDrawer(); });
}
function closeDrawer() { document.getElementById("drawer-root").innerHTML = ""; }

function openSchemaDrawer(toolName) {
  const tool = state.activeMcp?.tools?.find((t) => t.toolName === toolName);
  if (!tool) return;
  const props = tool.inputSchema?.properties || {};
  const req = tool.inputSchema?.required || [];
  openDrawer(`
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:16px">
      <h3 style="font-size:16px">参数 Schema · ${esc(tool.toolName)}</h3>
      <button class="btn-link" onclick="document.getElementById('drawer-root').innerHTML=''">✕ 关闭</button>
    </div>
    <div style="margin-bottom:12px">${riskBadge(tool.riskLevel)} <span style="font-size:13px;color:#4b5563;margin-left:6px">${esc(tool.desc)}</span></div>
    <h4 style="font-size:13px;margin:14px 0 8px">输入参数 (Input Schema)</h4>
    ${Object.entries(props).map(([k, v]) => `
      <div style="background:#f8fafc;border-radius:6px;padding:10px 12px;margin-bottom:8px">
        <div style="display:flex;gap:8px;align-items:center;margin-bottom:4px">
          <strong>${esc(k)}</strong><span class="badge badge-blue">${esc(v.type || "string")}</span>
          <span class="badge ${req.includes(k) ? "badge-red" : "badge-gray"}">${req.includes(k) ? "必填" : "选填"}</span>
        </div>
        <div style="font-size:12px;color:#4b5563">${esc(v.description || "—")}</div>
      </div>
    `).join("")}
    <h4 style="font-size:13px;margin:14px 0 8px">请求示例报文</h4>
    <div class="code-block">${esc(JSON.stringify(tool.requestExample || {}, null, 2))}</div>
    <h4 style="font-size:13px;margin:14px 0 8px">响应示例报文</h4>
    <div class="code-block">${esc(JSON.stringify(tool.mockResponse || {}, null, 2))}</div>
  `);
}

async function openFormalModal() {
  const m = state.activeMcp;
  const { apps } = await api("/api/v1/console/orgs-apps");
  openModal(`
    <h3 style="font-size:16px;margin-bottom:14px">申请 MCP 正式授权 · ${esc(m.nameCn)}</h3>
    <div class="form-group"><label class="form-label">* 订购应用</label>
      <select id="fm-app" class="form-select">${apps.filter((a) => a.status === "CREATED").map((a) => `<option value="${a.appCode}">${a.appCode} · ${esc(a.appName)}（密钥管理员：${esc(a.keyAdmin)}）</option>`).join("")}</select>
    </div>
    <div class="form-group"><label class="form-label">* 授权 Tools 范围（按最小权限勾选）</label>
      ${m.tools.map((t) => `<label style="display:flex;justify-content:space-between;padding:7px 10px;background:#f8fafc;border-radius:6px;font-size:12px">
        <span><input type="checkbox" class="fm-tool-chk" value="${esc(t.toolName)}" checked /> ${esc(t.toolCnName)} (<code>${esc(t.toolName)}</code>)</span>
        ${riskBadge(t.riskLevel)}
      </label>`).join("")}
    </div>
    <div class="form-group"><label class="form-label">* 审批路径</label>
      <select id="fm-mode" class="form-select">
        <option value="WORKFLOW">线上审批工单流（提交至 C04 工作台审批 · 推荐）</option>
        <option value="SMS_FAST">密钥管理员短信验证码快捷核验（即时生效）</option>
      </select>
    </div>
    <div class="form-group"><label class="form-label">* 申请理由</label>
      <textarea id="fm-reason" class="form-textarea" rows="2">用于企业智能体平台生产环境接入调用。</textarea>
    </div>
    <div style="display:flex;justify-content:flex-end;gap:10px">
      <button class="btn btn-secondary" id="fm-cancel">取消</button>
      <button class="btn btn-primary" id="fm-submit">提交授权申请</button>
    </div>
  `);
  document.getElementById("fm-cancel").onclick = closeModal;
  document.getElementById("fm-submit").onclick = async () => {
    const allowedTools = [...document.querySelectorAll(".fm-tool-chk:checked")].map((el) => el.value);
    const res = await api("/api/v1/subscriptions/formal", {
      method: "POST",
      body: { mcpCode: m.mcpCode, appCode: document.getElementById("fm-app").value, allowedTools, approvalMode: document.getElementById("fm-mode").value, reason: document.getElementById("fm-reason").value },
    });
    closeModal();
    toast(res.message);
    await navigate("portal", "P02", m.mcpCode);
  };
}

function openTrialModal() {
  const m = state.activeMcp;
  openModal(`
    <h3 style="font-size:16px;margin-bottom:10px">确认开通 MCP 自助试用？</h3>
    <p style="font-size:13px;color:#4b5563;margin-bottom:16px">开通后将即时生成专属试用 Endpoint 与临时 Token：<br/>• 试用有效期：<strong>${m.trialHours} 小时</strong>（到期自动回收）<br/>• 调用限额：<strong>${m.trialQuota} 次</strong>（次数用尽需到期后重新申请）</p>
    <div style="display:flex;justify-content:flex-end;gap:10px">
      <button class="btn btn-secondary" id="tm-cancel">取消</button>
      <button class="btn btn-primary" id="tm-confirm">确认开通试用</button>
    </div>
  `);
  document.getElementById("tm-cancel").onclick = closeModal;
  document.getElementById("tm-confirm").onclick = async () => {
    try {
      const res = await api("/api/v1/subscriptions/trial", { method: "POST", body: { mcpCode: m.mcpCode } });
      closeModal();
      toast(res.message);
      await navigate("portal", "P02", m.mcpCode);
    } catch (e) { toast(e.message); }
  };
}

// ===================== 渲染与事件绑定 =====================
function render() {
  if (state.page === "A01") {
    document.getElementById("app").innerHTML = renderA01(state, esc);
    bindEvents();
    return;
  }
  let content = "";
  if (state.page === "P01") content = renderP01();
  else if (state.page === "S01") content = renderS01(state, esc);
  else if (state.page === "S02") content = renderS02(state, esc);
  else if (state.page === "P02" || state.page === "P03") content = renderP02P03();
  else if (state.page === "P04") content = renderP04();
  else if (state.page === "P05") content = renderP05();
  else if (state.page === "C01") content = renderC01();
  else if (state.page === "C02") content = renderC02();
  else if (state.page === "C02-F") content = renderC02F();
  else if (state.page === "C03") content = renderC03();
  else if (state.page === "C04") content = renderC04();
  else if (state.page === "C05") content = renderC05();
  else if (state.page === "C06") content = renderC06();
  else if (state.page === "C07") content = renderC07List(state, esc, renderConsoleShell);
  else if (state.page === "C07-D") content = renderC07Designer(state, esc);
  else if (state.page === "C08") content = renderC08(state, esc, statusBadge, renderConsoleShell);
  else if (state.page === "I01") content = renderI01(state, esc, renderConsoleShell);
  else if (state.page === "I02") content = renderI02(state, esc, statusBadge, renderConsoleShell);
  else if (state.page === "I03") content = renderI03(state, esc, renderConsoleShell);
  else if (state.page === "I04") content = renderI04(state, esc, renderConsoleShell);

  document.getElementById("app").innerHTML = renderTopNav() + content;
  bindEvents();

  if (state.page === "C07-D") {
    mountBpmnDesigner(state, { api, toast, openModal, closeModal, esc, navigate, render });
  } else if (state.page === "C04" && state.activeOrderTrace) {
    mountC04BpmnViewer("c04-bpmn-viewer", state.activeOrderTrace);
  }
}

function bindEvents() {
  // Navigation
  document.querySelectorAll("[data-nav]").forEach((el) => {
    el.onclick = () => {
      const [area, page, param] = el.dataset.nav.split(":");
      navigate(area, page, param || null);
    };
  });

  // P01
  const sBtn = document.getElementById("btn-market-search");
  if (sBtn) {
    const doSearch = async () => { state.marketQuery = document.getElementById("market-search-input").value; await loadMarket(); render(); };
    sBtn.onclick = doSearch;
    document.getElementById("market-search-input").onkeydown = (e) => { if (e.key === "Enter") doSearch(); };
  }
  document.querySelectorAll("[data-cat]").forEach((el) => {
    el.onclick = async () => {
      const v = el.dataset.cat;
      state.marketMine = v === "MINE";
      state.marketFeatured = v === "FEATURED";
      state.marketCategory = ["MINE", "FEATURED", "ALL"].includes(v) ? "" : v;
      await loadMarket(); render();
    };
  });
  document.querySelectorAll("[data-mode]").forEach((el) => { el.onclick = async () => { state.marketMode = el.dataset.mode; await loadMarket(); render(); }; });
  document.querySelectorAll("[data-proto]").forEach((el) => { el.onclick = async () => { state.marketProto = el.dataset.proto; await loadMarket(); render(); }; });
  const resetM = document.getElementById("btn-reset-market");
  if (resetM) resetM.onclick = async () => { state.marketQuery = ""; state.marketCategory = ""; state.marketMine = false; state.marketFeatured = false; state.marketMode = ""; state.marketProto = ""; await loadMarket(); render(); };
  document.querySelectorAll("[data-open-mcp]").forEach((el) => { el.onclick = () => navigate("portal", "P02", el.dataset.openMcp); });

  // P02 / P03
  document.querySelectorAll("[data-detail-tab]").forEach((el) => { el.onclick = () => { state.detailTab = el.dataset.detailTab; render(); }; });
  document.querySelectorAll("[data-open-schema]").forEach((el) => { el.onclick = () => openSchemaDrawer(el.dataset.openSchema); });
  const tBtn = document.getElementById("btn-open-trial") || document.getElementById("btn-open-trial-side");
  if (tBtn) tBtn.onclick = openTrialModal;
  ["btn-open-trial", "btn-open-trial-side"].forEach((id) => { const el = document.getElementById(id); if (el) el.onclick = openTrialModal; });
  ["btn-open-formal", "btn-open-formal-side"].forEach((id) => { const el = document.getElementById(id); if (el) el.onclick = openFormalModal; });

  const selSub = document.getElementById("sel-detail-sub");
  if (selSub) selSub.onchange = () => { state.inspectorSubId = selSub.value; render(); };
  const btnReveal = document.getElementById("btn-toggle-reveal");
  if (btnReveal) btnReveal.onclick = () => { state.revealToken = !state.revealToken; render(); };
  const btnCopy = document.getElementById("btn-copy-cfg");
  if (btnCopy) btnCopy.onclick = () => { navigator.clipboard?.writeText(document.querySelector(".code-block")?.textContent || ""); toast("✓ 已复制标准客户端配置 JSON"); };
  const btnDl = document.getElementById("btn-download-local");
  if (btnDl) btnDl.onclick = () => toast("✓ 已生成 5 分钟有效预签名链接并开始下载 Zip 制品包");

  // Inspector
  const selTool = document.getElementById("sel-insp-tool");
  if (selTool) selTool.onchange = () => { state.inspectorToolName = selTool.value; initInspectorForm(state.activeMcp.tools.find((t) => t.toolName === selTool.value)); render(); };
  const btnForm = document.getElementById("btn-mode-form");
  if (btnForm) btnForm.onclick = () => { state.inspectorRawMode = false; render(); };
  const btnRaw = document.getElementById("btn-mode-raw");
  if (btnRaw) btnRaw.onclick = () => { state.inspectorRawMode = true; state.inspectorRawText = JSON.stringify(state.inspectorFormValues, null, 2); render(); };
  const btnEx = document.getElementById("btn-fill-example");
  if (btnEx) btnEx.onclick = () => { initInspectorForm(state.activeMcp.tools.find((t) => t.toolName === state.inspectorToolName)); toast("已填充示例参数"); render(); };
  const btnResetT = document.getElementById("btn-reset-tool");
  if (btnResetT) btnResetT.onclick = () => { state.inspectorFormValues = {}; state.inspectorRawText = "{}"; state.inspectorResult = null; render(); };

  document.querySelectorAll(".insp-field").forEach((inp) => { inp.oninput = () => { state.inspectorFormValues[inp.dataset.key] = inp.value; }; });
  const rawArea = document.getElementById("insp-raw-input");
  if (rawArea) rawArea.oninput = () => { state.inspectorRawText = rawArea.value; };

  const btnExec = document.getElementById("btn-exec-tool");
  if (btnExec) {
    btnExec.onclick = async () => {
      let args = state.inspectorFormValues;
      if (state.inspectorRawMode) {
        try { args = JSON.parse(state.inspectorRawText); } catch { return toast("JSON 语法错误，请检查入参"); }
      }
      const runCall = async (hitlConfirmed = false) => {
        try {
          const r = await api("/api/v1/inspector/invoke", { method: "POST", body: { mcpCode: state.activeMcp.mcpCode, subscriptionId: state.inspectorSubId, toolName: state.inspectorToolName, arguments: args, hitlConfirmed } });
          state.inspectorResult = { ok: true, statusCode: 200, latencyMs: r.latencyMs, messageId: r.messageId, payload: r.result };
          state.activeMcp = await api(`/api/v1/market/mcps/${state.activeMcp.mcpCode}`);
          render();
        } catch (e) {
          if (e.data?.error === "MCP_HITL_REQUIRED") {
            openModal(`
              <h3 style="color:#b91c1c;margin-bottom:10px">⚠ 高危工具人工二次确认 (HITL)</h3>
              <p style="font-size:13px;color:#7f1d1d;margin-bottom:16px">您即将调用高危工具 <code>${esc(state.inspectorToolName)}</code>，网关已拦截并要求人工确认后放行。</p>
              <div style="display:flex;justify-content:flex-end;gap:10px">
                <button class="btn btn-secondary" id="hitl-no">取消</button>
                <button class="btn btn-danger" id="hitl-yes">确认放行执行</button>
              </div>
            `);
            document.getElementById("hitl-no").onclick = closeModal;
            document.getElementById("hitl-yes").onclick = () => { closeModal(); runCall(true); };
          } else {
            state.inspectorResult = { ok: false, statusCode: e.status || 500, messageId: e.data?.messageId, payload: e.data || { error: e.message } };
            toast(e.message);
            render();
          }
        }
      };
      await runCall(false);
    };
  }

  // P04 Playground
  const pgModel = document.getElementById("pg-model-sel");
  if (pgModel) pgModel.onchange = () => { state.pgModel = pgModel.value; };
  document.querySelectorAll(".pg-mount-chk").forEach((chk) => {
    chk.onchange = () => {
      if (chk.checked) {
        if (state.pgMounted.length >= 5) { chk.checked = false; return toast("单次对话最多挂载 5 个 Remote MCP"); }
        state.pgMounted.push(chk.value);
      } else {
        state.pgMounted = state.pgMounted.filter((c) => c !== chk.value);
      }
      render();
    };
  });
  const sendPg = async (text, hitlConfirmed = false) => {
    const prompt = text.trim();
    if (!prompt) return;
    if (!hitlConfirmed) state.pgMessages.push({ role: "user", text: prompt });
    state.pgInput = "";
    render();
    const res = await api("/api/v1/playground/chat", { method: "POST", body: { prompt, model: state.pgModel, mcpCodes: state.pgMounted, skillCodes: state.pgMountedSkills, hitlConfirmed } });
    state.pgMessages.push({ role: "ai", text: res.reply, activatedSkill: res.activatedSkill, toolCall: res.toolCall, chart: res.chart, hitlRequired: res.hitlRequired, origPrompt: prompt });
    render();
    const list = document.getElementById("pg-msg-list");
    if (list) list.scrollTop = list.scrollHeight;
  };
  const btnPgSend = document.getElementById("btn-pg-send");
  if (btnPgSend) btnPgSend.onclick = () => sendPg(document.getElementById("pg-input").value);
  const btnPgNew = document.getElementById("btn-pg-new");
  if (btnPgNew) btnPgNew.onclick = () => { state.pgMessages = []; render(); };
  document.querySelectorAll("[data-pg-preset]").forEach((el) => { el.onclick = () => sendPg(el.dataset.pgPreset); });
  document.querySelectorAll("[data-hitl-approve]").forEach((el) => {
    el.onclick = () => { const m = state.pgMessages[Number(el.dataset.hitlApprove)]; m.hitlHandled = true; sendPg(m.origPrompt, true); };
  });
  document.querySelectorAll("[data-hitl-reject]").forEach((el) => {
    el.onclick = () => { state.pgMessages[Number(el.dataset.hitlReject)].hitlHandled = true; state.pgMessages.push({ role: "ai", text: "已人工拒绝该高危工具调用，操作已中止。" }); render(); };
  });

  // P05
  document.querySelectorAll("[data-sub-filter]").forEach((el) => { el.onclick = () => { state.subsFilter = el.dataset.subFilter; render(); }; });
  document.querySelectorAll("[data-rotate-sub]").forEach((el) => {
    el.onclick = async () => {
      const r = await api(`/api/v1/subscriptions/${el.dataset.rotateSub}/rotate`, { method: "POST" });
      openModal(`
        <h3 style="margin-bottom:10px">✓ 密钥轮换成功（旧密钥保留 24h 双活过渡期）</h3>
        <p style="font-size:12px;color:#6b7280;margin-bottom:10px">新密钥明文仅本次展示一次，请立即保存：</p>
        <div class="code-block" style="margin-bottom:14px">${esc(r.newPlainToken)}</div>
        <div style="display:flex;justify-content:flex-end"><button class="btn btn-primary" id="rot-ok">我已复制保存</button></div>
      `);
      document.getElementById("rot-ok").onclick = () => { closeModal(); navigate("portal", "P05"); };
    };
  });
  document.querySelectorAll("[data-revoke-sub]").forEach((el) => {
    el.onclick = async () => {
      const r = await api(`/api/v1/subscriptions/${el.dataset.revokeSub}/revoke`, { method: "POST" });
      toast(r.message);
      navigate("portal", "P05");
    };
  });

  // C01 New App
  const btnApp = document.getElementById("btn-open-new-app");
  if (btnApp) btnApp.onclick = () => {
    openModal(`
      <h3 style="margin-bottom:14px">新增应用（最小提供与消费单元）</h3>
      <div class="form-group"><label class="form-label">* 应用名称</label><input id="na-name" class="form-input" placeholder="如：智能客服中枢应用" /></div>
      <div class="form-group"><label class="form-label">* 峰值 QPS 上限</label><input id="na-qps" class="form-input" value="300" /></div>
      <div class="form-group"><label class="form-label">* 主密钥管理员（必选唯一 1 人）</label><input id="na-admin" class="form-input" value="张伟 (138****8001)" /></div>
      <div style="display:flex;justify-content:flex-end;gap:10px"><button class="btn btn-secondary" id="na-no">取消</button><button class="btn btn-primary" id="na-ok">提交创建</button></div>
    `);
    document.getElementById("na-no").onclick = closeModal;
    document.getElementById("na-ok").onclick = async () => {
      const r = await api("/api/v1/console/apps", { method: "POST", body: { appName: document.getElementById("na-name").value || "新建业务应用", maxQps: document.getElementById("na-qps").value, keyAdmin: document.getElementById("na-admin").value } });
      closeModal(); toast(r.message); navigate("console", "C01");
    };
  };

  // C02 actions
  document.querySelectorAll("[data-mcp-act]").forEach((el) => {
    el.onclick = async () => {
      const [act, code] = el.dataset.mcpAct.split(":");
      const r = await api(`/api/v1/console/mcps/${code}/${act}`, { method: "POST" });
      toast(r.message);
      navigate("console", "C02");
    };
  });

  // C02-F
  document.querySelectorAll("[data-rf-mode]").forEach((el) => { el.onclick = () => { state.regForm.invokeMode = el.dataset.rfMode; render(); }; });
  const btnProbe = document.getElementById("btn-probe-tools");
  if (btnProbe) btnProbe.onclick = async () => {
    const r = await api("/api/v1/console/mcps/probe-tools", { method: "POST", body: { endpoint: document.getElementById("rf-endpoint")?.value } });
    state.regForm.tools = r.tools;
    toast(`✓ 自动探测成功，已填充 ${r.tools.length} 个 Tools`);
    render();
  };
  const submitReg = async (action) => {
    const r = await api("/api/v1/console/mcps", {
      method: "POST",
      body: {
        action, appCode: document.getElementById("rf-app")?.value, nameEn: document.getElementById("rf-en")?.value,
        nameCn: document.getElementById("rf-cn")?.value, summary: document.getElementById("rf-summary")?.value,
        invokeMode: state.regForm.invokeMode, endpoint: document.getElementById("rf-endpoint")?.value,
        timeoutMs: document.getElementById("rf-timeout")?.value, maxQps: document.getElementById("rf-qps")?.value,
        tools: state.regForm.tools,
      },
    });
    state.regForm.tools = [];
    toast(r.message);
    navigate("console", "C02");
  };
  const btnDraft = document.getElementById("btn-reg-draft");
  if (btnDraft) btnDraft.onclick = () => submitReg("DRAFT");
  const btnSub = document.getElementById("btn-reg-submit");
  if (btnSub) btnSub.onclick = () => submitReg("SUBMIT");

  // C03
  document.querySelectorAll("[data-wrap-mode]").forEach((el) => { el.onclick = () => { state.wrapMode = el.dataset.wrapMode; render(); }; });
  document.querySelectorAll(".wrap-api-chk").forEach((chk) => {
    chk.onchange = () => {
      if (chk.checked) state.wrapSelectedApis.push(chk.value);
      else state.wrapSelectedApis = state.wrapSelectedApis.filter((x) => x !== chk.value);
    };
  });
  const btnWrap = document.getElementById("btn-submit-wrap");
  if (btnWrap) btnWrap.onclick = async () => {
    try {
      const r = await api("/api/v1/console/wrappers", { method: "POST", body: { nameEn: document.getElementById("wrap-en").value, nameCn: document.getElementById("wrap-cn").value, wrapMode: state.wrapMode, apiCodes: state.wrapSelectedApis } });
      toast(r.message);
      navigate("portal", "P02", r.mcp.mcpCode);
    } catch (e) { toast(e.message); }
  };

  // C04
  document.querySelectorAll("[data-sel-order]").forEach((el) => {
    el.onclick = async () => {
      state.selectedOrderNo = el.dataset.selOrder;
      state.activeOrderTrace = (await api(`/api/v1/console/orders/${state.selectedOrderNo}/workflow-trace`).catch(() => ({ trace: null }))).trace;
      render();
    };
  });
  const btnRunProbe = document.getElementById("btn-run-probe");
  if (btnRunProbe) btnRunProbe.onclick = async () => {
    const r = await api(`/api/v1/console/orders/${btnRunProbe.dataset.order}/verify`, { method: "POST" });
    toast(r.message);
    navigate("console", "C04");
  };
  document.querySelectorAll("[data-decide]").forEach((el) => {
    el.onclick = async () => {
      try {
        const [decision, orderNo] = el.dataset.decide.split(":");
        const r = await api(`/api/v1/console/orders/${orderNo}/decision`, { method: "POST", body: { decision, comment: document.getElementById("order-comment")?.value, setFeatured: document.getElementById("order-featured")?.checked } });
        toast(r.message);
        navigate("console", "C04");
      } catch (e) { toast(e.message); }
    };
  });

  // C07 BPMN 2.0 审批流程列表事件
  document.querySelectorAll("[data-wf-tab]").forEach((el) => {
    el.onclick = () => { state.wf.scopeTab = el.dataset.wfTab; render(); };
  });
  const wfSearch = document.getElementById("wf-search-input");
  if (wfSearch) wfSearch.oninput = () => { state.wf.query = wfSearch.value; render(); };

  const btnWfImport = document.getElementById("btn-wf-import");
  const wfImportFile = document.getElementById("wf-import-file");
  if (btnWfImport && wfImportFile) {
    btnWfImport.onclick = () => wfImportFile.click();
    wfImportFile.onchange = async (e) => {
      const f = e.target.files?.[0];
      if (!f) return;
      const bpmnXml = await f.text();
      const r = await api("/api/v1/workflows", { method: "POST", body: { name: f.name.replace(/\.(bpmn|xml)$/i, ""), scopeType: "USER", bpmnXml } });
      toast(r.message);
      navigate("console", "C07-D", r.workflow.id);
    };
  }

  const btnWfNew = document.getElementById("btn-wf-new");
  if (btnWfNew) btnWfNew.onclick = () => {
    openModal(`
      <h3 style="margin-bottom:12px">新建 BPMN 2.0 审批流程</h3>
      <div class="form-group"><label class="form-label">* 流程名称</label><input id="nw-name" class="form-input" placeholder="如：营销插件快速审批流" /></div>
      <div class="form-group"><label class="form-label">* 适用作用域</label>
        <select id="nw-scope" class="form-select">
          <option value="USER:u_zhangwei">个人自定义 (${esc(state.currentUser?.name || "张伟")})</option>
          <option value="ORG:00601">服务机构 · 00601 信息技术中心</option>
          <option value="ORG:57101">服务机构 · 57101 浙江中台</option>
          <option value="GLOBAL:ALL">平台全局默认流</option>
        </select>
      </div>
      <div class="form-group"><label class="form-label">* 初始 BPMN 2.0 模板</label>
        <select id="nw-tpl" class="form-select">
          <option value="STANDARD">模板 1 · 标准多级审批流（Remote/Local 分流）</option>
          <option value="HIGHRISK">模板 2 · 高危 HITL 双人会签流（并行网关）</option>
          <option value="LITE">模板 3 · 轻量快速单签流</option>
        </select>
      </div>
      <div style="display:flex;justify-content:flex-end;gap:10px">
        <button class="btn btn-secondary" id="nw-no">取消</button>
        <button class="btn btn-primary" id="nw-ok">创建并进入画布</button>
      </div>
    `);
    document.getElementById("nw-no").onclick = closeModal;
    document.getElementById("nw-ok").onclick = async () => {
      try {
        const [scopeType, scopeId] = document.getElementById("nw-scope").value.split(":");
        const r = await api("/api/v1/workflows", {
          method: "POST",
          body: { name: document.getElementById("nw-name").value || "新建审批流程", scopeType, scopeId, template: document.getElementById("nw-tpl").value },
        });
        if (!r?.workflow?.id) throw new Error("后端未返回新流程 ID，请重启后端服务 (npm start)");
        closeModal();
        toast(r.message || "已创建流程草稿");
        navigate("console", "C07-D", r.workflow.id);
      } catch (e) { toast(e.message || "创建失败"); }
    };
  };

  document.querySelectorAll("[data-wf-design]").forEach((el) => {
    el.onclick = () => navigate("console", "C07-D", el.dataset.wfDesign);
  });
  document.querySelectorAll("[data-wf-clone]").forEach((el) => {
    el.onclick = async () => {
      try {
        const src = state.wf.items.find((x) => x.id === el.dataset.wfClone);
        const r = await api("/api/v1/workflows", { method: "POST", body: { name: `${src?.name || "流程"} (副本)`, scopeType: "USER", cloneFromId: el.dataset.wfClone } });
        toast(r.message);
        navigate("console", "C07-D", r.workflow.id);
      } catch (e) { toast(e.message || "复制失败"); }
    };
  });
  document.querySelectorAll("[data-wf-tpl]").forEach((el) => {
    el.onclick = async () => {
      try {
        const names = {
          STANDARD: "MCP 标准多级审批流 (自定义)",
          HIGHRISK: "高危 HITL 双人会签流 (自定义)",
          LITE: "轻量快速单签流 (自定义)",
          SKILL_STANDARD: "Skill 安全扫描与联动审批流 (自定义)",
        };
        const isSkill = el.dataset.wfTpl === "SKILL_STANDARD";
        const r = await api("/api/v1/workflows", {
          method: "POST",
          body: {
            name: names[el.dataset.wfTpl],
            scopeType: "USER",
            template: el.dataset.wfTpl,
            triggerEvent: isSkill ? "SKILL_PUBLISH" : "MCP_CREATE_PUBLISH",
          },
        });
        toast(r.message);
        navigate("console", "C07-D", r.workflow.id);
      } catch (e) { toast(e.message || "基于模板创建失败"); }
    };
  });
  document.querySelectorAll("[data-wf-default]").forEach((el) => {
    el.onclick = async () => {
      const r = await api(`/api/v1/workflows/${el.dataset.wfDefault}/set-default`, { method: "POST" });
      toast(r.message);
      navigate("console", "C07");
    };
  });
  document.querySelectorAll("[data-wf-quickpub]").forEach((el) => {
    el.onclick = async () => {
      try {
        const r = await api(`/api/v1/workflows/${el.dataset.wfQuickpub}/publish`, { method: "POST", body: { setDefault: false } });
        toast(r.message);
        navigate("console", "C07");
      } catch (e) { toast(e.message); }
    };
  });
  document.querySelectorAll("[data-wf-export]").forEach((el) => {
    el.onclick = async () => {
      const { workflow } = await api(`/api/v1/workflows/${el.dataset.wfExport}`);
      const blob = new Blob([workflow.bpmnXml], { type: "application/xml" });
      const a = document.createElement("a");
      a.href = URL.createObjectURL(blob);
      a.download = `${workflow.processKey}_v${workflow.version}.bpmn`;
      a.click();
      toast(`✓ 已导出 ${workflow.processKey}_v${workflow.version}.bpmn`);
    };
  });

  // C05
  const btnNp = document.getElementById("btn-open-net-policy");
  if (btnNp) btnNp.onclick = () => {
    openModal(`
      <h3 style="margin-bottom:14px">提交线上网络策略申请单</h3>
      <div class="form-group"><label class="form-label">* 目的服务器 IP</label><input id="np-ip" class="form-input" value="10.248.55.102" /></div>
      <div class="form-group"><label class="form-label">* 端口 (HTTPS)</label><input id="np-port" class="form-input" value="8443" /></div>
      <div class="form-group"><label class="form-label">* 网络平面</label><select id="np-plane" class="form-select"><option>内网</option><option>IP承载网</option></select></div>
      <div style="display:flex;justify-content:flex-end;gap:10px"><button class="btn btn-secondary" id="np-no">取消</button><button class="btn btn-primary" id="np-ok">提交申请</button></div>
    `);
    document.getElementById("np-no").onclick = closeModal;
    document.getElementById("np-ok").onclick = async () => {
      const r = await api("/api/v1/console/net-policies", { method: "POST", body: { targetIp: document.getElementById("np-ip").value, port: document.getElementById("np-port").value, plane: document.getElementById("np-plane").value } });
      closeModal(); toast(r.message); navigate("console", "C05");
    };
  };

  // C06
  const btnAudS = document.getElementById("btn-audit-search");
  if (btnAudS) btnAudS.onclick = async () => { state.auditQuery = document.getElementById("audit-q").value; await navigate("console", "C06"); };
  document.querySelectorAll("[data-audit-detail]").forEach((el) => {
    el.onclick = () => {
      const l = state.auditData.items[Number(el.dataset.auditDetail)];
      openDrawer(`
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:16px">
          <h3>全链路调用审计详情</h3>
          <button class="btn-link" onclick="document.getElementById('drawer-root').innerHTML=''">✕ 关闭</button>
        </div>
        <div style="font-size:13px;display:flex;flex-direction:column;gap:8px;margin-bottom:16px">
          <div><strong>Trace ID：</strong><code>${esc(l.traceId)}</code></div>
          <div><strong>Message ID：</strong><code>${esc(l.messageId)}</code></div>
          <div><strong>调用时间：</strong>${esc(l.time)}</div>
          <div><strong>MCP / 工具：</strong>${esc(l.mcpName)} → <code>${esc(l.toolName)}</code></div>
          <div><strong>调用方 / Agent：</strong>${esc(l.caller)} · ${esc(l.agent)}</div>
          <div><strong>网关耗时 / 状态：</strong>${l.latencyMs} ms · ${esc(l.status)}</div>
        </div>
        <h4 style="font-size:13px;margin-bottom:6px">脱敏后请求入参</h4>
        <div class="code-block" style="margin-bottom:14px">${esc(l.reqSummary)}</div>
        <h4 style="font-size:13px;margin-bottom:6px">脱敏后响应摘要</h4>
        <div class="code-block">${esc(l.respSummary)}</div>
      `);
    };
  });
  const btnCsv = document.getElementById("btn-export-csv");
  if (btnCsv) btnCsv.onclick = () => {
    const csv = ["time,traceId,messageId,mcpCode,toolName,caller,agent,latencyMs,status", ...state.auditData.items.map((l) => `${l.time},${l.traceId},${l.messageId},${l.mcpCode},${l.toolName},"${l.caller}","${l.agent}",${l.latencyMs},"${l.status}"`)].join("\n");
    const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
    const a = document.createElement("a"); a.href = URL.createObjectURL(blob); a.download = "mcp_audit_logs.csv"; a.click();
    toast("✓ 已导出脱敏审计报告 CSV");
  };

  // ===================== Logout =====================
  const btnLogout = document.getElementById("btn-logout");
  if (btnLogout) btnLogout.onclick = async () => {
    await api("/api/v1/auth/logout", { method: "POST" }).catch(() => {});
    state.sessionToken = "";
    state.currentUser = null;
    localStorage.removeItem("mcp_session_token");
    state.area = "auth"; state.page = "A01";
    toast("已安全退出登录");
    render();
  };

  // ===================== A01 Login Events =====================
  document.querySelectorAll("[data-login-tab]").forEach((el) => { el.onclick = () => { state.loginTab = el.dataset.loginTab; render(); }; });
  const btnRefCap = document.getElementById("btn-refresh-captcha");
  if (btnRefCap) btnRefCap.onclick = () => { state.captchaCode = randomCaptcha(); render(); };
  const btnSms = document.getElementById("btn-send-sms");
  if (btnSms) btnSms.onclick = () => {
    if (state.smsCooldown > 0) return;
    toast("✓ 验证码已发送（演示验证码：123456）");
    state.smsCooldown = 60; render();
    const timer = setInterval(() => { state.smsCooldown--; if (state.smsCooldown <= 0) clearInterval(timer); if (state.page === "A01") render(); }, 1000);
  };
  const btn4aGuide = document.getElementById("btn-4a-guide");
  if (btn4aGuide) btn4aGuide.onclick = () => openModal(`
    <h3 style="margin-bottom:10px">企业 4A 从账号开户指引</h3>
    <p style="font-size:13px;color:#4b5563;line-height:1.7;margin-bottom:14px">
      1. 登录各单位 OA 系统，跳转「账号统一管理平台」。<br/>
      2. 路径：新建申请 → 应用从账号开户申请 → 业务系统选择「中台能力运营中心」。<br/>
      3. 选择对应服务机构（新建机构 T+1 同步）及角色（双平面机构人员 219 / 机构管理员 244），有效期不超过 1 年。
    </p>
    <div style="text-align:right"><button class="btn btn-primary btn-sm" id="g4a-ok">我知道了</button></div>
  `);
  const g4aOk = document.getElementById("g4a-ok"); if (g4aOk) g4aOk.onclick = closeModal;

  const completeLogin = async (body) => {
    try {
      const r = await api("/api/v1/auth/login", { method: "POST", body });
      state.sessionToken = r.token;
      state.currentUser = r.user;
      localStorage.setItem("mcp_session_token", r.token);
      toast(r.message);
      await navigate("portal", "P01");
    } catch (e) { toast(e.message); }
  };
  const btnSso = document.getElementById("btn-login-sso");
  if (btnSso) btnSso.onclick = () => completeLogin({ loginType: "4A_SSO" });
  const btnLoginSub = document.getElementById("btn-login-submit");
  if (btnLoginSub) btnLoginSub.onclick = () => {
    const cap = (document.getElementById("lg-captcha")?.value || "").trim().toUpperCase();
    if (cap !== state.captchaCode) return toast("图形验证码不正确，请重新输入");
    if (state.loginTab === "SMS") {
      completeLogin({ loginType: "SMS", phone: document.getElementById("lg-phone")?.value, smsCode: document.getElementById("lg-sms")?.value });
    } else {
      completeLogin({ loginType: "PASSWORD", account: document.getElementById("lg-acc")?.value, password: document.getElementById("lg-pwd")?.value });
    }
  };

  // ===================== I01 Org Events =====================
  document.querySelectorAll("[data-sel-org]").forEach((el) => { el.onclick = () => { state.selectedOrgId = el.dataset.selOrg; render(); }; });
  const btnSyncHr = document.getElementById("btn-sync-hr");
  if (btnSyncHr) btnSyncHr.onclick = async () => { const r = await api("/api/v1/iam/orgs/sync-hr", { method: "POST" }); toast(r.summary); navigate("console", "I01"); };
  const btnAddOrg = document.getElementById("btn-add-org");
  if (btnAddOrg) btnAddOrg.onclick = () => {
    openModal(`
      <h3 style="margin-bottom:12px">新增子组织（挂载至 ${esc(state.selectedOrgId)} 下级）</h3>
      <div class="form-group"><label class="form-label">* 组织编码</label><input id="no-code" class="form-input" placeholder="如：00604" /></div>
      <div class="form-group"><label class="form-label">* 组织名称</label><input id="no-name" class="form-input" placeholder="如：AI 基础设施研发部" /></div>
      <div class="form-group"><label class="form-label">负责人</label><input id="no-lead" class="form-input" value="周工" /></div>
      <div style="display:flex;justify-content:flex-end;gap:10px"><button class="btn btn-secondary" id="no-no">取消</button><button class="btn btn-primary" id="no-ok">确定创建</button></div>
    `);
    document.getElementById("no-no").onclick = closeModal;
    document.getElementById("no-ok").onclick = async () => {
      try {
        const r = await api("/api/v1/iam/orgs", { method: "POST", body: { parentId: state.selectedOrgId, orgCode: document.getElementById("no-code").value, orgName: document.getElementById("no-name").value, leader: document.getElementById("no-lead").value } });
        closeModal(); toast(r.message); navigate("console", "I01");
      } catch (e) { toast(e.message); }
    };
  };
  const btnBindSo = document.getElementById("btn-bind-so");
  if (btnBindSo) btnBindSo.onclick = () => {
    openModal(`
      <h3 style="margin-bottom:12px">关联 5 位服务机构</h3>
      <div class="form-group"><label class="form-label">* 5 位机构编码（3位组织码+2位流水）</label><input id="bso-code" class="form-input" value="00602" /></div>
      <div class="form-group"><label class="form-label">* 服务机构名称</label><input id="bso-name" class="form-input" value="一级号卡与营销能力平台" /></div>
      <div style="display:flex;justify-content:flex-end;gap:10px"><button class="btn btn-secondary" id="bso-no">取消</button><button class="btn btn-primary" id="bso-ok">确认绑定</button></div>
    `);
    document.getElementById("bso-no").onclick = closeModal;
    document.getElementById("bso-ok").onclick = async () => {
      const r = await api(`/api/v1/iam/orgs/${state.selectedOrgId}/bind-service-org`, { method: "POST", body: { serviceOrgCode: document.getElementById("bso-code").value, serviceOrgName: document.getElementById("bso-name").value } });
      closeModal(); toast(r.message); navigate("console", "I01");
    };
  };

  // ===================== I02 User Lifecycle Events =====================
  const btnAddUser = document.getElementById("btn-add-user");
  if (btnAddUser) btnAddUser.onclick = () => {
    openModal(`
      <h3 style="margin-bottom:12px">新增账户 / 4A 从账号开户（有效期 ≤ 1 年）</h3>
      <div class="form-group"><label class="form-label">* 姓名</label><input id="nu-name" class="form-input" placeholder="如：刘洋" /></div>
      <div class="form-group"><label class="form-label">* 手机号</label><input id="nu-phone" class="form-input" value="13800138899" /></div>
      <div class="form-group"><label class="form-label">* 4A 主账号</label><input id="nu-4a" class="form-input" placeholder="如：liuyang" /></div>
      <div style="display:flex;justify-content:flex-end;gap:10px"><button class="btn btn-secondary" id="nu-no">取消</button><button class="btn btn-primary" id="nu-ok">提交开户</button></div>
    `);
    document.getElementById("nu-no").onclick = closeModal;
    document.getElementById("nu-ok").onclick = async () => {
      const r = await api("/api/v1/iam/users", { method: "POST", body: { name: document.getElementById("nu-name").value, phone: document.getElementById("nu-phone").value, master4aId: document.getElementById("nu-4a").value } });
      closeModal(); toast(r.message); navigate("console", "I02");
    };
  };
  document.querySelectorAll("[data-u-renew]").forEach((el) => { el.onclick = async () => { const r = await api(`/api/v1/iam/users/${el.dataset.uRenew}/renew`, { method: "POST" }); toast(r.message); navigate("console", "I02"); }; });
  document.querySelectorAll("[data-u-toggle]").forEach((el) => { el.onclick = async () => { const [uid, st] = el.dataset.uToggle.split(":"); const r = await api(`/api/v1/iam/users/${uid}/status`, { method: "POST", body: { status: st } }); toast(r.message); navigate("console", "I02"); }; });
  document.querySelectorAll("[data-u-kick]").forEach((el) => { el.onclick = async () => { const r = await api(`/api/v1/iam/users/${el.dataset.uKick}/kick`, { method: "POST" }); toast(r.message); }; });
  document.querySelectorAll("[data-u-roles]").forEach((el) => {
    el.onclick = () => {
      const u = state.iamUsers.find((x) => x.userId === el.dataset.uRoles);
      const roles = state.iamRoles.roles || [];
      openModal(`
        <h3 style="margin-bottom:10px">分配角色 · ${esc(u.name)}（实时执行 SoD 互斥校验）</h3>
        <div style="display:flex;flex-direction:column;gap:8px;margin-bottom:14px">
          ${roles.map((r) => `<label style="display:flex;justify-content:space-between;padding:8px 10px;background:#f8fafc;border-radius:6px;font-size:13px">
            <span><input type="checkbox" class="ur-chk" value="${r.roleCode}" ${u.roles.includes(r.roleCode) ? "checked" : ""} /> ${esc(r.roleName)}</span>
            <span class="badge badge-gray">${r.dataScope}</span>
          </label>`).join("")}
        </div>
        <div style="display:flex;justify-content:flex-end;gap:10px"><button class="btn btn-secondary" id="ur-no">取消</button><button class="btn btn-primary" id="ur-ok">保存角色</button></div>
      `);
      document.getElementById("ur-no").onclick = closeModal;
      document.getElementById("ur-ok").onclick = async () => {
        try {
          const picked = [...document.querySelectorAll(".ur-chk:checked")].map((c) => c.value);
          const r = await api(`/api/v1/iam/users/${u.userId}/roles`, { method: "POST", body: { roles: picked } });
          closeModal(); toast(r.message); navigate("console", "I02");
        } catch (e) { toast(e.message); }
      };
    };
  });
  document.querySelectorAll("[data-u-offboard]").forEach((el) => {
    el.onclick = async () => {
      const uid = el.dataset.uOffboard;
      try {
        const r = await api(`/api/v1/iam/users/${uid}/offboard`, { method: "POST", body: {} });
        toast(r.message); navigate("console", "I02");
      } catch (e) {
        if (e.data?.error === "KEY_ADMIN_HANDOVER_REQUIRED") {
          openModal(`
            <h3 style="color:#b91c1c;margin-bottom:10px">⚠ 阻断销户：需先完成主密钥管理员交接</h3>
            <p style="font-size:13px;color:#7f1d1d;margin-bottom:12px">${esc(e.message)}</p>
            <div class="form-group"><label class="form-label">* 指定新主密钥管理员</label><input id="ho-admin" class="form-input" value="陈工 (135****6102)" /></div>
            <div style="display:flex;justify-content:flex-end;gap:10px"><button class="btn btn-secondary" id="ho-no">取消</button><button class="btn btn-danger" id="ho-ok">完成交接并销户</button></div>
          `);
          document.getElementById("ho-no").onclick = closeModal;
          document.getElementById("ho-ok").onclick = async () => {
            const r = await api(`/api/v1/iam/users/${uid}/offboard`, { method: "POST", body: { handoverTo: document.getElementById("ho-admin").value } });
            closeModal(); toast(r.message); navigate("console", "I02");
          };
        } else toast(e.message);
      }
    };
  });

  // ===================== I03 RBAC & SoD Events =====================
  document.querySelectorAll("[data-sel-role]").forEach((el) => { el.onclick = () => { state.selectedRoleCode = el.dataset.selRole; render(); }; });
  const btnSaveRole = document.getElementById("btn-save-role");
  if (btnSaveRole) btnSaveRole.onclick = async () => {
    try {
      const perms = [...document.querySelectorAll(".role-perm-chk:checked")].map((c) => c.value);
      const r = await api(`/api/v1/iam/roles/${btnSaveRole.dataset.role}`, { method: "PUT", body: { permissions: perms } });
      toast(r.message); navigate("console", "I03");
    } catch (e) { toast(e.message); }
  };
  document.querySelectorAll(".sod-toggle").forEach((chk) => {
    chk.onchange = async () => {
      const r = await api("/api/v1/iam/sod-rules", { method: "PUT", body: { id: chk.dataset.sod, enabled: chk.checked } });
      toast(r.message); navigate("console", "I03");
    };
  });
  const btnNewRole = document.getElementById("btn-new-role");
  if (btnNewRole) btnNewRole.onclick = () => {
    openModal(`
      <h3 style="margin-bottom:12px">新建自定义角色</h3>
      <div class="form-group"><label class="form-label">* 角色名称</label><input id="nr-name" class="form-input" placeholder="如：数据中台只读观察员" /></div>
      <div class="form-group"><label class="form-label">* 数据域范围</label><select id="nr-scope" class="form-select"><option value="SERVICE_ORG">SERVICE_ORG (仅本服务机构)</option><option value="ORG_TREE">ORG_TREE (本组织及下级)</option><option value="ALL">ALL (全平台)</option></select></div>
      <div style="display:flex;justify-content:flex-end;gap:10px"><button class="btn btn-secondary" id="nr-no">取消</button><button class="btn btn-primary" id="nr-ok">确定创建</button></div>
    `);
    document.getElementById("nr-no").onclick = closeModal;
    document.getElementById("nr-ok").onclick = async () => {
      const r = await api("/api/v1/iam/roles", { method: "POST", body: { roleName: document.getElementById("nr-name").value, dataScope: document.getElementById("nr-scope").value } });
      closeModal(); toast(r.message); state.selectedRoleCode = r.role.roleCode; navigate("console", "I03");
    };
  };

  // ===================== I04 Auth & Sessions Events =====================
  document.querySelectorAll("[data-idp-test]").forEach((el) => { el.onclick = async () => { const r = await api(`/api/v1/iam/providers/${el.dataset.idpTest}/test`, { method: "POST" }); toast(r.message); navigate("console", "I04"); }; });
  document.querySelectorAll("[data-idp-toggle]").forEach((el) => { el.onclick = async () => { try { const r = await api(`/api/v1/iam/providers/${el.dataset.idpToggle}/toggle`, { method: "POST" }); toast(r.message); navigate("console", "I04"); } catch (e) { toast(e.message); } }; });
  const btnSaveCfg = document.getElementById("btn-save-auth-cfg");
  if (btnSaveCfg) btnSaveCfg.onclick = async () => {
    const r = await api("/api/v1/iam/auth-config", {
      method: "PUT",
      body: {
        rfc9728Endpoint: document.getElementById("cfg-rfc").value,
        jwtTtlMin: Number(document.getElementById("cfg-jwt").value),
        maxFailedAttempts: Number(document.getElementById("cfg-fail").value),
        maxAccountDays: Number(document.getElementById("cfg-days").value),
        enforcePkce: document.getElementById("cfg-pkce").checked,
        defaultObo: document.getElementById("cfg-obo").checked,
        requireMfaHighRisk: document.getElementById("cfg-mfa").checked,
      },
    });
    toast(r.message);
  };
  document.querySelectorAll("[data-kick-ses]").forEach((el) => { el.onclick = async () => { const r = await api(`/api/v1/iam/sessions/${el.dataset.kickSes}`, { method: "DELETE" }); toast(r.message); navigate("console", "I04"); }; });

  // ===================== S01 Skill Marketplace Events =====================
  const skSearchBtn = document.getElementById("btn-skill-search");
  if (skSearchBtn) {
    const doSkSearch = async () => { state.skillQuery = document.getElementById("skill-search-input").value; await loadSkills(); render(); };
    skSearchBtn.onclick = doSkSearch;
    document.getElementById("skill-search-input").onkeydown = (e) => { if (e.key === "Enter") doSkSearch(); };
  }
  document.querySelectorAll("[data-skill-cat]").forEach((el) => {
    el.onclick = async () => {
      const v = el.dataset.skillCat;
      state.skillMine = v === "MINE";
      state.skillFeatured = v === "FEATURED";
      state.skillCategory = ["MINE", "FEATURED", "ALL"].includes(v) ? "" : v;
      await loadSkills(); render();
    };
  });
  document.querySelectorAll("[data-skill-agent]").forEach((el) => {
    el.onclick = async () => { state.skillAgent = el.dataset.skillAgent; await loadSkills(); render(); };
  });
  const btnWithMcp = document.getElementById("btn-skill-with-mcp");
  if (btnWithMcp) btnWithMcp.onclick = async () => { state.skillWithMcp = !state.skillWithMcp; await loadSkills(); render(); };
  const selSkSort = document.getElementById("sel-skill-sort");
  if (selSkSort) selSkSort.onchange = async () => { state.skillSort = selSkSort.value; await loadSkills(); render(); };
  const btnResetSk = document.getElementById("btn-reset-skill");
  if (btnResetSk) btnResetSk.onclick = async () => { state.skillQuery = ""; state.skillCategory = ""; state.skillMine = false; state.skillFeatured = false; state.skillAgent = ""; state.skillWithMcp = false; await loadSkills(); render(); };
  document.querySelectorAll("[data-open-skill]").forEach((el) => { el.onclick = () => navigate("portal", "S02", el.dataset.openSkill); });

  // ===================== S02 Skill Detail Events =====================
  document.querySelectorAll("[data-skill-tab]").forEach((el) => { el.onclick = () => { state.skillDetailTab = el.dataset.skillTab; render(); }; });
  document.querySelectorAll("[data-inst-tab]").forEach((el) => { el.onclick = () => { state.skillInstallTab = el.dataset.instTab; render(); }; });
  document.querySelectorAll("[data-sel-file]").forEach((el) => { el.onclick = () => { state.skillSelectedFile = el.dataset.selFile; render(); }; });
  document.querySelectorAll("[data-jump-file]").forEach((el) => { el.onclick = () => { state.skillDetailTab = "files"; state.skillSelectedFile = el.dataset.jumpFile; render(); }; });
  const btnCopyFile = document.getElementById("btn-copy-file");
  if (btnCopyFile) btnCopyFile.onclick = () => { navigator.clipboard?.writeText(document.getElementById("skill-file-preview")?.textContent || ""); toast("✓ 已复制文件源码"); };
  const btnCopyInst = document.getElementById("btn-copy-install");
  if (btnCopyInst) btnCopyInst.onclick = () => { navigator.clipboard?.writeText(document.getElementById("skill-install-code")?.textContent || ""); toast("✓ 已复制 Skill 安装命令"); };
  const btnDlMd = document.getElementById("btn-download-skill-md");
  if (btnDlMd && state.activeSkill) btnDlMd.onclick = () => {
    const md = state.activeSkill.files?.find((f) => f.path === "SKILL.md")?.content || "";
    const blob = new Blob([md], { type: "text/markdown;charset=utf-8;" });
    const a = document.createElement("a"); a.href = URL.createObjectURL(blob); a.download = `${state.activeSkill.slug.split("/")[1] || "SKILL"}-SKILL.md`; a.click();
    toast("✓ 已下载 SKILL.md 文件");
  };
  const btnRecInst = document.getElementById("btn-record-install");
  if (btnRecInst && state.activeSkill) btnRecInst.onclick = async () => {
    const clientMap = { cli: "CLI", ide: "Cursor", git: "Git", zip: "ZIP" };
    const r = await api(`/api/v1/market/skills/${state.activeSkill.skillCode}/install`, { method: "POST", body: { client: clientMap[state.skillInstallTab] || "CLI" } });
    state.activeSkill = r.skill;
    await refreshBootstrap();
    toast(r.message);
    render();
  };
  const btnSkStar = document.getElementById("btn-skill-star");
  if (btnSkStar && state.activeSkill) btnSkStar.onclick = async () => {
    const r = await api(`/api/v1/market/skills/${state.activeSkill.skillCode}/star`, { method: "POST" });
    state.activeSkill = r.skill;
    toast(r.message);
    render();
  };
  ["btn-skill-to-pg", "btn-skill-to-pg-side"].forEach((id) => {
    const el = document.getElementById(id);
    if (el && state.activeSkill) el.onclick = () => {
      for (const mc of state.activeSkill.boundMcps || []) {
        if (!state.pgMounted.includes(mc) && state.pgMounted.length < 5) state.pgMounted.push(mc);
      }
      navigate("portal", "P04", state.activeSkill.skillCode);
    };
  });

  // ===================== P04 Skill Mount & P05 Skills Tab =====================
  document.querySelectorAll(".pg-skill-chk").forEach((chk) => {
    chk.onchange = () => {
      if (chk.checked) {
        if (state.pgMountedSkills.length >= 3) { chk.checked = false; return toast("单次对话最多挂载 3 个 Skill 技能"); }
        state.pgMountedSkills.push(chk.value);
        const sk = state.skillItems.find((s) => s.skillCode === chk.value);
        for (const mc of sk?.boundMcps || []) {
          if (!state.pgMounted.includes(mc) && state.pgMounted.length < 5) state.pgMounted.push(mc);
        }
      } else {
        state.pgMountedSkills = state.pgMountedSkills.filter((c) => c !== chk.value);
      }
      render();
    };
  });
  document.querySelectorAll("[data-p05-tab]").forEach((el) => { el.onclick = () => { state.p05Tab = el.dataset.p05Tab; render(); }; });
  document.querySelectorAll("[data-uninstall-skill]").forEach((el) => {
    el.onclick = async () => {
      const r = await api(`/api/v1/market/skills/${el.dataset.uninstallSkill}/install`, { method: "DELETE" });
      toast(r.message);
      navigate("portal", "P05");
    };
  });

  // ===================== C08 Skill Console Events =====================
  const btnC08Wf = document.getElementById("btn-c08-to-wf");
  if (btnC08Wf) btnC08Wf.onclick = () => { state.wf.scopeTab = "SKILL"; navigate("console", "C07"); };
  const btnNewSk = document.getElementById("btn-open-new-skill");
  if (btnNewSk) btnNewSk.onclick = () => openPublishSkillModal({ state, api, esc, openModal, closeModal, toast, navigate });
  document.querySelectorAll("[data-skill-act]").forEach((el) => {
    el.onclick = async () => {
      const [act, code] = el.dataset.skillAct.split(":");
      const r = await api(`/api/v1/console/skills/${code}/${act}`, { method: "POST" });
      toast(r.message);
      navigate("console", "C08");
    };
  });
}

// 启动应用：校验登录态，未登录默认展示 A01 统一登录页
(async function boot() {
  if (state.sessionToken) {
    try {
      const me = await api("/api/v1/auth/me");
      state.currentUser = me.user;
      return navigate("portal", "P01");
    } catch {
      state.sessionToken = "";
      localStorage.removeItem("mcp_session_token");
    }
  }
  state.area = "auth";
  state.page = "A01";
  render();
})();
