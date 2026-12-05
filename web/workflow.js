// C07 BPMN 2.0 审批流程设计器（基于开源 bpmn-io/bpmn-js）+ C04 实时进度渲染

let activeModeler = null;
let activeViewer = null;

export function destroyBpmnInstances() {
  if (activeModeler) {
    try { activeModeler.destroy(); } catch {}
    activeModeler = null;
  }
  if (activeViewer) {
    try { activeViewer.destroy(); } catch {}
    activeViewer = null;
  }
}

function scopeBadge(w) {
  if (w.scopeType === "GLOBAL") return `<span class="badge badge-blue">${w.scopeLabel}</span>`;
  if (w.scopeType === "ORG") return `<span class="badge" style="background:#ede9fe;color:#6d28d9">${w.scopeLabel}</span>`;
  if (w.scopeType === "USER") return `<span class="badge badge-amber">${w.scopeLabel}</span>`;
  return `<span class="badge badge-gray">${w.scopeLabel}</span>`;
}

function triggerLabel(t) {
  if (t === "MCP_CREATE_PUBLISH") return "MCP 创建/发布审批";
  if (t === "MCP_CHANGE") return "MCP 服务变更审批";
  if (t === "MCP_SUBSCRIBE") return "MCP 正式授权审批";
  if (t === "SKILL_PUBLISH") return "Skill 发布与安全审批";
  if (t === "SKILL_CHANGE") return "Skill 版本变更审批";
  return t;
}

// ===================== C07-A: 审批流程模板列表 =====================
export function renderC07List(state, esc, renderConsoleShell) {
  const wfState = state.wf;
  const items = wfState.items || [];
  const dbStatus = wfState.dbStatus || { engine: "InMemory", connected: false };
  const tab = wfState.scopeTab || "ALL";
  const kw = (wfState.query || "").trim().toLowerCase();

  const filtered = items.filter((w) => {
    if (tab === "SKILL" && !String(w.triggerEvent || "").startsWith("SKILL_")) return false;
    if (tab === "MINE" && w.scopeType !== "USER") return false;
    if (tab === "ORG_00601" && !(w.scopeType === "ORG" && w.scopeId === "00601")) return false;
    if (tab === "ORG_57101" && !(w.scopeType === "ORG" && w.scopeId === "57101")) return false;
    if (tab === "GLOBAL" && w.scopeType !== "GLOBAL") return false;
    if (kw && !(w.name.toLowerCase().includes(kw) || w.processKey.toLowerCase().includes(kw) || w.createdByName.toLowerCase().includes(kw))) return false;
    return true;
  });

  return renderConsoleShell(`
    <div style="display:flex;justify-content:space-between;align-items:flex-start;margin-bottom:14px">
      <div>
        <div style="display:flex;align-items:center;gap:10px">
          <h2 style="font-size:20px">审批流程设计器 (BPMN 2.0)</h2>
          <span class="badge ${dbStatus.connected ? "badge-green" : "badge-amber"}" title="${esc(dbStatus.error || "MySQL 持久化已连接")}">
            ${dbStatus.connected ? `● MySQL 已连接 (${esc(dbStatus.database)})` : "● 内存兜底模式（配置 .env 连接本地 MySQL）"}
          </span>
        </div>
        <div style="font-size:12px;color:#6b7280;margin-top:4px">基于 GitHub 开源 <code>bpmn-io/bpmn-js</code>，支持不同用户、服务机构与分类按需定制 MCP 插件创建与发布审批流</div>
      </div>
      <div style="display:flex;gap:10px">
        <input type="file" id="wf-import-file" accept=".bpmn,.xml" style="display:none" />
        <button class="btn btn-outline" id="btn-wf-import">↑ 导入 .bpmn 文件</button>
        <button class="btn btn-primary" id="btn-wf-new">+ 新建审批流程</button>
      </div>
    </div>

    <div style="background:#eff6ff;border:1px solid #bfdbfe;border-radius:8px;padding:10px 14px;margin-bottom:14px;display:flex;align-items:center;gap:10px;font-size:12px;color:#0f3d8a">
      <span class="badge badge-blue">路由匹配优先级</span>
      <span><strong>1. 用户/应用自定义流</strong> &gt; <strong>2. 所属服务机构默认流</strong> &gt; <strong>3. 业务分类流</strong> &gt; <strong>4. 平台全局默认流</strong>（含高危 HITL 工具强制校验安全审核与 SOD-001 底线）</span>
    </div>

    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px;gap:12px;flex-wrap:wrap">
      <div style="display:flex;gap:8px;flex-wrap:wrap">
        <button class="pill ${tab === "ALL" ? "active" : ""}" data-wf-tab="ALL">全部流程 (${items.length})</button>
        <button class="pill ${tab === "SKILL" ? "active-violet" : ""}" data-wf-tab="SKILL">✦ Skill 审批流 (${items.filter((x) => String(x.triggerEvent || "").startsWith("SKILL_")).length})</button>
        <button class="pill ${tab === "MINE" ? "active" : ""}" data-wf-tab="MINE">我的自定义流程 (${items.filter((x) => x.scopeType === "USER").length})</button>
        <button class="pill ${tab === "ORG_00601" ? "active" : ""}" data-wf-tab="ORG_00601">信息技术中心 · 00601 (${items.filter((x) => x.scopeType === "ORG" && x.scopeId === "00601").length})</button>
        <button class="pill ${tab === "ORG_57101" ? "active" : ""}" data-wf-tab="ORG_57101">浙江中台 · 57101 (${items.filter((x) => x.scopeType === "ORG" && x.scopeId === "57101").length})</button>
        <button class="pill ${tab === "GLOBAL" ? "active" : ""}" data-wf-tab="GLOBAL">平台全局默认 (${items.filter((x) => x.scopeType === "GLOBAL").length})</button>
      </div>
      <input id="wf-search-input" class="form-input" style="width:240px;padding:6px 10px" placeholder="搜索流程名称 / Key / 创建人..." value="${esc(wfState.query || "")}" />
    </div>

    <div class="card" style="margin-bottom:18px;padding:0;overflow:hidden">
      <table class="data-table">
        <thead>
          <tr>
            <th>流程名称与标识</th>
            <th>适用范围 / 租户</th>
            <th>版本与状态</th>
            <th>BPMN 2.0 审批链路预览</th>
            <th>在途工单</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          ${filtered.length === 0 ? `<tr><td colspan="6" style="text-align:center;color:#9ca3af;padding:24px">暂无匹配的审批流程</td></tr>` : filtered.map((w) => `
            <tr>
              <td>
                <strong>${esc(w.name)}</strong> ${w.isDefault ? `<span class="badge badge-blue" style="margin-left:4px">默认</span>` : ""}
                <div style="font-size:11px;color:#9ca3af"><code>${esc(w.processKey)}</code> · ${triggerLabel(w.triggerEvent)} · ${esc(w.createdByName)}</div>
              </td>
              <td>${scopeBadge(w)}</td>
              <td>
                <span class="badge ${w.status === "ACTIVE" ? "badge-green" : "badge-gray"}">v${w.version} · ${w.status === "ACTIVE" ? "生效中" : "草稿"}</span>
              </td>
              <td style="max-width:300px;font-size:12px;color:#374151">${esc(w.chainPreview)}</td>
              <td><span style="font-weight:600;color:${w.inFlightCount ? "#1677ff" : "#6b7280"}">${w.inFlightCount || 0} 单</span></td>
              <td style="white-space:nowrap">
                <button class="btn-link" style="font-weight:600" data-wf-design="${w.id}">设计流程</button>
                <button class="btn-link" data-wf-clone="${w.id}">复制模板</button>
                ${w.status === "ACTIVE" && !w.isDefault ? `<button class="btn-link" data-wf-default="${w.id}">设为默认</button>` : ""}
                ${w.status === "DRAFT" ? `<button class="btn-link" data-wf-quickpub="${w.id}">发布启用</button>` : ""}
                <button class="btn-link" data-wf-export="${w.id}">导出 .bpmn</button>
              </td>
            </tr>
          `).join("")}
        </tbody>
      </table>
    </div>

    <div>
      <h3 style="font-size:14px;margin-bottom:10px">预置 BPMN 2.0 快捷模板（一键克隆定制）</h3>
      <div style="display:grid;grid-template-columns:repeat(4,1fr);gap:14px">
        <div class="card" style="padding:14px 16px">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px">
            <strong style="font-size:13px">模板 1 · MCP 标准多级流</strong>
            <span class="badge badge-blue">MCP 通用</span>
          </div>
          <div style="font-size:12px;color:#6b7280;margin-bottom:10px">机构初审 → Remote/Local 排他分流 → 自动探测/安全扫描 → 技术复核 → 自动上架</div>
          <button class="btn-link" data-wf-tpl="STANDARD">基于此模板创建流程 →</button>
        </div>
        <div class="card" style="padding:14px 16px">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px">
            <strong style="font-size:13px">模板 2 · 高危 HITL 会签流</strong>
            <span class="badge badge-blue">金融/高敏</span>
          </div>
          <div style="font-size:12px;color:#6b7280;margin-bottom:10px">检测含高危工具时触发并行网关：技术审核员 + 4步网关连通探测并行会签后放行</div>
          <button class="btn-link" data-wf-tpl="HIGHRISK">基于此模板创建流程 →</button>
        </div>
        <div class="card" style="padding:14px 16px">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px">
            <strong style="font-size:13px">模板 3 · 轻量快速单签流</strong>
            <span class="badge badge-blue">敏捷团队</span>
          </div>
          <div style="font-size:12px;color:#6b7280;margin-bottom:10px">适用于非高危内部效率工具：指定审批人单签 + 4步网关连通探测自动同步发布</div>
          <button class="btn-link" data-wf-tpl="LITE">基于此模板创建流程 →</button>
        </div>
        <div class="card" style="padding:14px 16px;border-color:#ddd6fe;background:#faf8ff">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px">
            <strong style="font-size:13px;color:#5b21b6">模板 4 · Skill 安全发布流</strong>
            <span class="badge badge-violet">Skill 专用</span>
          </div>
          <div style="font-size:12px;color:#6b7280;margin-bottom:10px">磐舟 Prompt/脚本自动扫描 → 含 MCP 联动分流（双审/单签）→ 自动上架 Skill 广场</div>
          <button class="btn-link" style="color:#7c3aed" data-wf-tpl="SKILL_STANDARD">基于此模板创建 Skill 流程 →</button>
        </div>
      </div>
    </div>
  `);
}

// ===================== C07-B: BPMN 2.0 三栏可视化设计器 =====================
export function renderC07Designer(state, esc) {
  const wf = state.wf.activeWorkflow;
  if (!wf) return `<div style="padding:40px;text-align:center;color:#6b7280">未选择流程，正在返回...</div>`;
  return `
    <div class="bpmn-designer-shell">
      <div class="bpmn-topbar">
        <div style="display:flex;align-items:center;gap:10px">
          <button class="btn btn-secondary btn-sm" id="btn-bpmn-back">← 返回列表</button>
          <strong style="font-size:15px" id="bpmn-title-text">${esc(wf.name)}</strong>
          ${scopeBadge(wf)}
          <span class="badge ${wf.status === "ACTIVE" ? "badge-green" : "badge-amber"}">v${wf.version} · ${wf.status === "ACTIVE" ? "已发布" : "草稿"}</span>
        </div>
        <div style="display:flex;align-items:center;gap:6px">
          <button class="btn btn-secondary btn-sm" id="btn-bpmn-undo">撤销</button>
          <button class="btn btn-secondary btn-sm" id="btn-bpmn-redo">重做</button>
          <button class="btn btn-secondary btn-sm" id="btn-bpmn-fit">适应画布</button>
        </div>
        <div style="display:flex;align-items:center;gap:8px">
          <input type="file" id="bpmn-canvas-import-file" accept=".bpmn,.xml" style="display:none" />
          <button class="btn btn-secondary btn-sm" id="btn-bpmn-import">导入 XML</button>
          <button class="btn btn-secondary btn-sm" id="btn-bpmn-export">导出 .bpmn</button>
          <button class="btn btn-secondary btn-sm" id="btn-bpmn-xml">XML 源码</button>
          <button class="btn btn-outline btn-sm" style="border-color:#10b981;color:#047857" id="btn-bpmn-validate">⚡ 校验流程</button>
          <button class="btn btn-secondary btn-sm" id="btn-bpmn-save">保存草稿</button>
          <button class="btn btn-primary btn-sm" id="btn-bpmn-publish">发布启用</button>
        </div>
      </div>

      <div class="bpmn-workspace">
        <div class="bpmn-canvas-wrap">
          <div id="bpmn-canvas-host" class="bpmn-canvas-host"></div>
          <div id="bpmn-err-container"></div>
          <div class="bpmn-canvas-status">
            <span class="badge badge-gray">bpmn-js · BPMN 2.0 XML 标准</span>
            <span id="bpmn-guardrail-msg" style="color:#047857;font-weight:500">提示：点击画布中的任务节点、网关或条件连线，可在右侧定制 IAM 审批人与流转条件</span>
          </div>
        </div>
        <aside class="bpmn-prop-panel" id="bpmn-prop-panel">
          <div style="color:#6b7280;font-size:12px">正在初始化 BPMN 2.0 属性面板...</div>
        </aside>
      </div>
    </div>
  `;
}

function getBpmnAttr(bo, key, fallback = "") {
  if (!bo) return fallback;
  if (bo.$attrs && bo.$attrs[key] !== undefined) return bo.$attrs[key];
  return fallback;
}

function setBpmnAttr(modeler, element, attrs) {
  const modeling = modeler.get("modeling");
  const bo = element.businessObject;
  if (!bo.$attrs) bo.$attrs = {};
  Object.assign(bo.$attrs, attrs);
  modeling.updateProperties(element, {});
}

export async function mountBpmnDesigner(state, ctx) {
  destroyBpmnInstances();
  const host = document.getElementById("bpmn-canvas-host");
  const wf = state.wf.activeWorkflow;
  if (!host || !wf) return;
  if (typeof window.BpmnJS !== "function") {
    host.innerHTML = `<div style="padding:32px;color:#b91c1c">bpmn-js 资源未加载，请检查 /assets/vendor/bpmn-js/bpmn-modeler.production.min.js</div>`;
    return;
  }

  const modeler = new window.BpmnJS({ container: host });
  activeModeler = modeler;

  try {
    await modeler.importXML(wf.bpmnXml);
    modeler.get("canvas").zoom("fit-viewport", "auto");
  } catch (e) {
    ctx.toast("BPMN XML 解析失败：" + e.message);
  }

  const roles = state.iamRoles?.roles || [
    { roleCode: "ORG_ADMIN", roleName: "双平面机构管理员" },
    { roleCode: "TECH_REVIEWER", roleName: "技术/安全审核员" },
    { roleCode: "OPS_VERIFIER", roleName: "平台运维/验证人员" },
    { roleCode: "PLATFORM_ADMIN", roleName: "平台超级管理员" },
  ];
  const users = state.iamUsers || [];

  const renderPropPanel = (el) => {
    const panel = document.getElementById("bpmn-prop-panel");
    if (!panel) return;
    const esc = ctx.esc;

    // 1. 空白画布 -> 流程全局属性
    if (!el || el.type === "bpmn:Process" || el.type === "bpmn:Collaboration") {
      panel.innerHTML = `
        <div style="display:flex;justify-content:space-between;align-items:center">
          <strong style="font-size:14px">流程全局配置</strong>
          <span class="badge badge-gray">Process</span>
        </div>
        <div class="form-group"><label class="form-label">流程名称</label><input id="pp-wf-name" class="form-input" value="${esc(wf.name)}" /></div>
        <div class="form-group"><label class="form-label">流程标识 Key</label><input class="form-input" disabled value="${esc(wf.processKey)}" /></div>
        <div class="form-group"><label class="form-label">适用作用域</label>
          <select id="pp-wf-scope" class="form-select">
            <option value="USER:u_zhangwei" ${wf.scopeType === "USER" ? "selected" : ""}>个人自定义 (${esc(state.currentUser?.name || "当前用户")})</option>
            <option value="ORG:00601" ${wf.scopeType === "ORG" && wf.scopeId === "00601" ? "selected" : ""}>服务机构 · 00601 信息技术中心</option>
            <option value="ORG:57101" ${wf.scopeType === "ORG" && wf.scopeId === "57101" ? "selected" : ""}>服务机构 · 57101 浙江中台</option>
            <option value="GLOBAL:ALL" ${wf.scopeType === "GLOBAL" ? "selected" : ""}>平台全局默认流</option>
          </select>
        </div>
        <div class="form-group"><label class="form-label">触发时机</label>
          <select id="pp-wf-trigger" class="form-select">
            <option value="MCP_CREATE_PUBLISH" ${wf.triggerEvent === "MCP_CREATE_PUBLISH" ? "selected" : ""}>MCP 插件创建 / 发布审批</option>
            <option value="MCP_CHANGE" ${wf.triggerEvent === "MCP_CHANGE" ? "selected" : ""}>MCP 服务变更审批</option>
            <option value="MCP_SUBSCRIBE" ${wf.triggerEvent === "MCP_SUBSCRIBE" ? "selected" : ""}>MCP 正式授权审批</option>
            <option value="SKILL_PUBLISH" ${wf.triggerEvent === "SKILL_PUBLISH" ? "selected" : ""}>Skill 发布与安全扫描审批</option>
            <option value="SKILL_CHANGE" ${wf.triggerEvent === "SKILL_CHANGE" ? "selected" : ""}>Skill 版本变更审批</option>
          </select>
        </div>
        <div class="form-group"><label class="form-label">流程说明</label><textarea id="pp-wf-desc" class="form-textarea" rows="3">${esc(wf.description || "")}</textarea></div>
        <div style="background:#f0fdf4;border:1px solid #86efac;border-radius:8px;padding:10px 12px;font-size:11px;color:#166534">
          <strong>安全底线说明：</strong><br/>点击画布上的任意「人工审批节点 (UserTask)」「系统任务 (ServiceTask)」或「条件连线」，即可配置对应的 IAM 角色、会签模式与条件分支。
        </div>
      `;
      document.getElementById("pp-wf-name").oninput = (e) => {
        wf.name = e.target.value;
        const t = document.getElementById("bpmn-title-text");
        if (t) t.textContent = wf.name;
      };
      document.getElementById("pp-wf-scope").onchange = (e) => {
        const [st, sid] = e.target.value.split(":");
        wf.scopeType = st;
        wf.scopeId = sid;
        wf.scopeLabel = st === "GLOBAL" ? "平台全局" : st === "ORG" ? `机构 ${sid}` : "个人自定义";
      };
      document.getElementById("pp-wf-trigger").onchange = (e) => { wf.triggerEvent = e.target.value; };
      document.getElementById("pp-wf-desc").oninput = (e) => { wf.description = e.target.value; };
      return;
    }

    const bo = el.businessObject;

    // 2. 人工审批节点 (UserTask)
    if (el.type === "bpmn:UserTask" || el.type === "bpmn:Task") {
      const aType = getBpmnAttr(bo, "mcp:assigneeType", "ROLE");
      const aVal = getBpmnAttr(bo, "mcp:assigneeValue", "ORG_ADMIN");
      const picked = aVal ? aVal.split(",").filter(Boolean) : [];
      const mode = getBpmnAttr(bo, "mcp:approvalMode", "SINGLE");
      const sla = getBpmnAttr(bo, "mcp:slaHours", "24");

      panel.innerHTML = `
        <div style="display:flex;justify-content:space-between;align-items:center">
          <strong style="font-size:14px">节点属性配置</strong>
          <span class="badge badge-blue">UserTask · 人工审批</span>
        </div>
        <div class="form-group"><label class="form-label">节点标识 (Element ID)</label><input class="form-input" disabled value="${esc(bo.id)}" /></div>
        <div class="form-group"><label class="form-label">节点名称</label><input id="pp-el-name" class="form-input" value="${esc(bo.name || "")}" /></div>
        <div class="form-group">
          <label class="form-label">审批人分配方式 (mcp:assigneeType)</label>
          <div style="display:flex;gap:6px">
            <button class="btn btn-sm ${aType === "ROLE" ? "btn-primary" : "btn-secondary"}" data-pp-atype="ROLE">按 IAM 角色</button>
            <button class="btn btn-sm ${aType === "USER" ? "btn-primary" : "btn-secondary"}" data-pp-atype="USER">指定用户</button>
            <button class="btn btn-sm ${aType === "ORG_LEADER" ? "btn-primary" : "btn-secondary"}" data-pp-atype="ORG_LEADER">部门负责人</button>
          </div>
        </div>
        ${aType === "ROLE" ? `
          <div class="form-group">
            <label class="form-label">候选 IAM 角色（关联 I03 角色矩阵）</label>
            <div class="bpmn-chip-list">
              ${picked.map((rc) => {
                const rObj = roles.find((r) => r.roleCode === rc);
                return `<span class="bpmn-chip">${esc(rc)}${rObj ? ` · ${esc(rObj.roleName.slice(0, 8))}` : ""}<button data-rm-role="${esc(rc)}">×</button></span>`;
              }).join("") || `<span style="font-size:11px;color:#9ca3af">未选择角色</span>`}
            </div>
            <select id="pp-add-role" class="form-select" style="margin-top:6px">
              <option value="">+ 从 IAM 角色库添加候选角色...</option>
              ${roles.filter((r) => !picked.includes(r.roleCode)).map((r) => `<option value="${r.roleCode}">${r.roleCode} · ${esc(r.roleName)}</option>`).join("")}
            </select>
          </div>
        ` : aType === "USER" ? `
          <div class="form-group">
            <label class="form-label">指定审批用户（关联 I02 员工账号）</label>
            <select id="pp-pick-user" class="form-select">
              ${users.map((u) => `<option value="${u.userId}" ${picked.includes(u.userId) ? "selected" : ""}>${esc(u.name)} (${esc(u.orgName)})</option>`).join("")}
            </select>
          </div>
        ` : `<div style="font-size:12px;color:#4b5563;background:#f8fafc;padding:8px 10px;border-radius:6px">运行时自动路由至申请人所属行政组织（<code>I01</code>）负责人审批。</div>`}
        <div class="form-group">
          <label class="form-label">审批方式 (mcp:approvalMode)</label>
          <select id="pp-mode" class="form-select">
            <option value="SINGLE" ${mode === "SINGLE" ? "selected" : ""}>单人或签 (SINGLE · 任一人通过即可)</option>
            <option value="ALL" ${mode === "ALL" ? "selected" : ""}>多人会签 (ALL · 全部候选人通过)</option>
            <option value="MAJORITY" ${mode === "MAJORITY" ? "selected" : ""}>多数通过 (MAJORITY · 过半通过)</option>
          </select>
        </div>
        <div style="background:#ecfdf5;border:1px solid #10b981;border-radius:8px;padding:10px 12px">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:4px">
            <strong style="font-size:12px;color:#047857">✓ 强制开启 SOD-001</strong>
            <span class="badge badge-green">安全底线锁定</span>
          </div>
          <div style="font-size:11px;color:#065f46">申请人不可审批本人提交的 MCP 插件，由控制面 BPMN 引擎强制校验。</div>
        </div>
        <div class="form-group">
          <label class="form-label">审批超时 SLA（小时）</label>
          <input id="pp-sla" type="number" class="form-input" value="${esc(sla)}" />
        </div>
      `;

      document.getElementById("pp-el-name").oninput = (e) => {
        modeler.get("modeling").updateLabel(el, e.target.value);
      };
      panel.querySelectorAll("[data-pp-atype]").forEach((btn) => {
        btn.onclick = () => {
          const nextType = btn.dataset.ppAtype;
          const defVal = nextType === "ROLE" ? "ORG_ADMIN" : nextType === "USER" ? (users[0]?.userId || "u_lina") : "ORG_LEADER";
          setBpmnAttr(modeler, el, { "mcp:assigneeType": nextType, "mcp:assigneeValue": defVal, "mcp:enforceSoD": "true" });
          renderPropPanel(el);
        };
      });
      const addRoleSel = document.getElementById("pp-add-role");
      if (addRoleSel) addRoleSel.onchange = () => {
        if (!addRoleSel.value) return;
        const next = [...new Set([...picked, addRoleSel.value])];
        setBpmnAttr(modeler, el, { "mcp:assigneeValue": next.join(",") });
        renderPropPanel(el);
      };
      panel.querySelectorAll("[data-rm-role]").forEach((btn) => {
        btn.onclick = () => {
          const next = picked.filter((x) => x !== btn.dataset.rmRole);
          setBpmnAttr(modeler, el, { "mcp:assigneeValue": next.join(",") });
          renderPropPanel(el);
        };
      });
      const pickUser = document.getElementById("pp-pick-user");
      if (pickUser) pickUser.onchange = () => setBpmnAttr(modeler, el, { "mcp:assigneeValue": pickUser.value });
      document.getElementById("pp-mode").onchange = (e) => setBpmnAttr(modeler, el, { "mcp:approvalMode": e.target.value });
      document.getElementById("pp-sla").oninput = (e) => setBpmnAttr(modeler, el, { "mcp:slaHours": e.target.value });
      return;
    }

    // 3. 系统自动任务 (ServiceTask)
    if (el.type === "bpmn:ServiceTask") {
      const act = getBpmnAttr(bo, "mcp:serviceAction", "GATEWAY_PROBE");
      panel.innerHTML = `
        <div style="display:flex;justify-content:space-between;align-items:center">
          <strong style="font-size:14px">系统自动任务配置</strong>
          <span class="badge" style="background:#eef2ff;color:#4f46e5">ServiceTask</span>
        </div>
        <div class="form-group"><label class="form-label">节点标识</label><input class="form-input" disabled value="${esc(bo.id)}" /></div>
        <div class="form-group"><label class="form-label">节点名称</label><input id="pp-el-name" class="form-input" value="${esc(bo.name || "")}" /></div>
        <div class="form-group">
          <label class="form-label">内置自动执行动作 (mcp:serviceAction)</label>
          <select id="pp-svc-act" class="form-select">
            <option value="GATEWAY_PROBE" ${act === "GATEWAY_PROBE" ? "selected" : ""}>4步网关连通性自动探测 (GATEWAY_PROBE)</option>
            <option value="SECURITY_SCAN" ${act === "SECURITY_SCAN" ? "selected" : ""}>Local 制品磐舟安全扫描 (SECURITY_SCAN)</option>
            <option value="SYNC_GATEWAY" ${act === "SYNC_GATEWAY" ? "selected" : ""}>自动编译路由并同步网关上架 (SYNC_GATEWAY)</option>
            <option value="PUBLISH_MARKET" ${act === "PUBLISH_MARKET" ? "selected" : ""}>自动上架至 MCP 广场 (PUBLISH_MARKET)</option>
            <option value="SKILL_SECURITY_SCAN" ${act === "SKILL_SECURITY_SCAN" ? "selected" : ""}>✦ 磐舟 Skill Prompt 注入与脚本扫描 (SKILL_SECURITY_SCAN)</option>
            <option value="PUBLISH_SKILL_MARKET" ${act === "PUBLISH_SKILL_MARKET" ? "selected" : ""}>✦ 自动上架至 Skill 广场 (PUBLISH_SKILL_MARKET)</option>
            <option value="NOTIFY_WEBHOOK" ${act === "NOTIFY_WEBHOOK" ? "selected" : ""}>发送企微/邮件审批通知 (NOTIFY_WEBHOOK)</option>
          </select>
        </div>
      `;
      document.getElementById("pp-el-name").oninput = (e) => modeler.get("modeling").updateLabel(el, e.target.value);
      document.getElementById("pp-svc-act").onchange = (e) => setBpmnAttr(modeler, el, { "mcp:serviceAction": e.target.value });
      return;
    }

    // 4. 条件顺序流 (SequenceFlow)
    if (el.type === "bpmn:SequenceFlow") {
      const expr = bo.conditionExpression?.body || "";
      const presets = [
        ["", "无条件 / 默认顺序流"],
        ["${mcp.hasHighRiskTool == true}", "MCP 含高危 HITL 工具 (hasHighRiskTool == true)"],
        ["${mcp.hasHighRiskTool == false}", "MCP 仅普通工具 (hasHighRiskTool == false)"],
        ["${mcp.invokeMode == 'REMOTE'}", "MCP 远程调用模式 (invokeMode == 'REMOTE')"],
        ["${mcp.invokeMode == 'LOCAL'}", "MCP 本地制品模式 (invokeMode == 'LOCAL')"],
        ["${mcp.toolCount > 3}", "MCP 工具数量大于 3 个 (toolCount > 3)"],
        ["${skill.hasBoundMcp == true}", "✦ Skill 含 MCP 联动 (skill.hasBoundMcp == true)"],
        ["${skill.hasBoundMcp == false}", "✦ Skill 纯知识 SOP (skill.hasBoundMcp == false)"],
        ["${skill.hasScripts == true}", "✦ Skill 含可执行脚本 (skill.hasScripts == true)"],
      ];
      panel.innerHTML = `
        <div style="display:flex;justify-content:space-between;align-items:center">
          <strong style="font-size:14px">条件连线配置</strong>
          <span class="badge badge-amber">SequenceFlow</span>
        </div>
        <div class="form-group"><label class="form-label">连线名称</label><input id="pp-el-name" class="form-input" value="${esc(bo.name || "")}" /></div>
        <div class="form-group">
          <label class="form-label">可视化条件快捷构建</label>
          <select id="pp-cond-preset" class="form-select">
            ${presets.map(([v, l]) => `<option value="${esc(v)}" ${expr === v ? "selected" : ""}>${esc(l)}</option>`).join("")}
          </select>
        </div>
        <div class="form-group">
          <label class="form-label">BPMN 条件表达式 (FormalExpression)</label>
          <input id="pp-cond-expr" class="form-input" placeholder="如：\${mcp.hasHighRiskTool == true}" value="${esc(expr)}" />
        </div>
      `;
      const applyExpr = (val) => {
        const moddle = modeler.get("moddle");
        const modeling = modeler.get("modeling");
        const condObj = val ? moddle.create("bpmn:FormalExpression", { body: val }) : undefined;
        modeling.updateProperties(el, { conditionExpression: condObj });
      };
      document.getElementById("pp-el-name").oninput = (e) => modeler.get("modeling").updateLabel(el, e.target.value);
      document.getElementById("pp-cond-preset").onchange = (e) => {
        document.getElementById("pp-cond-expr").value = e.target.value;
        applyExpr(e.target.value);
      };
      document.getElementById("pp-cond-expr").oninput = (e) => applyExpr(e.target.value);
      return;
    }

    // 5. 其他元素（StartEvent / EndEvent / Gateway）
    panel.innerHTML = `
      <div style="display:flex;justify-content:space-between;align-items:center">
        <strong style="font-size:14px">元素基础属性</strong>
        <span class="badge badge-gray">${esc(el.type.replace("bpmn:", ""))}</span>
      </div>
      <div class="form-group"><label class="form-label">元素标识</label><input class="form-input" disabled value="${esc(bo.id)}" /></div>
      <div class="form-group"><label class="form-label">显示名称</label><input id="pp-el-name" class="form-input" value="${esc(bo.name || "")}" /></div>
      <div style="font-size:12px;color:#6b7280">提示：若需配置分支条件，请点击该网关发出的<strong>连线箭头</strong>。</div>
    `;
    document.getElementById("pp-el-name").oninput = (e) => modeler.get("modeling").updateLabel(el, e.target.value);
  };

  renderPropPanel(null);
  modeler.on("selection.changed", (e) => {
    renderPropPanel(e.newSelection?.[0] || null);
  });

  // 顶部工具栏事件绑定
  const exportXml = async () => {
    const { xml } = await modeler.saveXML({ format: true });
    return xml;
  };

  document.getElementById("btn-bpmn-back").onclick = () => {
    destroyBpmnInstances();
    ctx.navigate("console", "C07");
  };
  document.getElementById("btn-bpmn-undo").onclick = () => modeler.get("commandStack").undo();
  document.getElementById("btn-bpmn-redo").onclick = () => modeler.get("commandStack").redo();
  document.getElementById("btn-bpmn-fit").onclick = () => modeler.get("canvas").zoom("fit-viewport", "auto");

  document.getElementById("btn-bpmn-import").onclick = () => document.getElementById("bpmn-canvas-import-file").click();
  document.getElementById("bpmn-canvas-import-file").onchange = async (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const text = await file.text();
    try {
      await modeler.importXML(text);
      modeler.get("canvas").zoom("fit-viewport", "auto");
      ctx.toast(`已导入 ${file.name}`);
    } catch (err) { ctx.toast("导入失败：" + err.message); }
  };

  document.getElementById("btn-bpmn-export").onclick = async () => {
    const xml = await exportXml();
    const blob = new Blob([xml], { type: "application/xml" });
    const a = document.createElement("a");
    a.href = URL.createObjectURL(blob);
    a.download = `${wf.processKey}_v${wf.version}.bpmn`;
    a.click();
    ctx.toast(`已导出 ${wf.processKey}_v${wf.version}.bpmn`);
  };

  document.getElementById("btn-bpmn-xml").onclick = async () => {
    const xml = await exportXml();
    ctx.openModal(`
      <h3 style="margin-bottom:10px">标准 BPMN 2.0 XML 源码（兼容 Flowable / Camunda）</h3>
      <pre class="code-block" style="max-height:420px;overflow:auto;font-size:11px">${ctx.esc(xml)}</pre>
      <div style="display:flex;justify-content:flex-end;gap:10px;margin-top:12px">
        <button class="btn btn-secondary" id="xml-copy">复制 XML</button>
        <button class="btn btn-primary" id="xml-close">关闭</button>
      </div>
    `);
    document.getElementById("xml-copy").onclick = () => { navigator.clipboard?.writeText(xml); ctx.toast("✓ 已复制标准 BPMN 2.0 XML"); };
    document.getElementById("xml-close").onclick = ctx.closeModal;
  };

  const runValidate = async () => {
    const xml = await exportXml();
    const res = await ctx.api("/api/v1/workflows/validate", { method: "POST", body: { bpmnXml: xml, scopeType: wf.scopeType } });
    const errBox = document.getElementById("bpmn-err-container");
    const msgEl = document.getElementById("bpmn-guardrail-msg");
    if (res.valid) {
      errBox.innerHTML = "";
      msgEl.style.color = "#047857";
      msgEl.textContent = `✓ 拓扑与安全底线校验通过（${res.nodeCount} 个节点）· 链路：${res.chainPreview}`;
      ctx.toast("✓ BPMN 2.0 流程校验通过");
    } else {
      msgEl.style.color = "#b91c1c";
      msgEl.textContent = `✕ 发现 ${res.errors.length} 项校验错误，请修复后发布`;
      errBox.innerHTML = `<div class="bpmn-err-bar"><strong>校验未通过：</strong>${res.errors.map((er) => `<div style="margin-top:4px;cursor:pointer" data-focus-node="${ctx.esc(er.nodeId || "")}">• ${ctx.esc(er.message)}</div>`).join("")}</div>`;
      errBox.querySelectorAll("[data-focus-node]").forEach((row) => {
        row.onclick = () => {
          const nid = row.dataset.focusNode;
          if (!nid) return;
          const elem = modeler.get("elementRegistry").get(nid);
          if (elem) modeler.get("selection").select(elem);
        };
      });
    }
    return { xml, res };
  };

  document.getElementById("btn-bpmn-validate").onclick = runValidate;

  document.getElementById("btn-bpmn-save").onclick = async () => {
    const xml = await exportXml();
    const r = await ctx.api(`/api/v1/workflows/${wf.id}`, {
      method: "PUT",
      body: { name: wf.name, description: wf.description, scopeType: wf.scopeType, scopeId: wf.scopeId, scopeLabel: wf.scopeLabel, triggerEvent: wf.triggerEvent, bpmnXml: xml },
    });
    state.wf.activeWorkflow = r.workflow;
    ctx.toast("✓ " + r.message);
  };

  document.getElementById("btn-bpmn-publish").onclick = async () => {
    const { xml, res } = await runValidate();
    if (!res.valid) return;
    ctx.openModal(`
      <h3 style="margin-bottom:10px">确认发布启用 BPMN 2.0 审批流程？</h3>
      <p style="font-size:13px;color:#4b5563;margin-bottom:12px">
        流程「<strong>${ctx.esc(wf.name)}</strong>」已通过拓扑与安全底线校验。<br/>
        • 发布后版本号将生效为 <strong>v${wf.status === "ACTIVE" ? wf.version + 1 : wf.version}</strong><br/>
        • <strong>在途隔离</strong>：已处于审批中的历史工单仍按原 XML 快照执行，仅新提交的 MCP 插件生效新流程。
      </p>
      <label style="display:flex;align-items:center;gap:6px;font-size:13px;margin-bottom:16px">
        <input type="checkbox" id="pub-set-def" checked /> 同时设为「${ctx.esc(wf.scopeLabel)}」作用域默认审批流
      </label>
      <div style="display:flex;justify-content:flex-end;gap:10px">
        <button class="btn btn-secondary" id="pub-no">取消</button>
        <button class="btn btn-primary" id="pub-ok">确认发布启用</button>
      </div>
    `);
    document.getElementById("pub-no").onclick = ctx.closeModal;
    document.getElementById("pub-ok").onclick = async () => {
      try {
        const setDefault = document.getElementById("pub-set-def").checked;
        const r = await ctx.api(`/api/v1/workflows/${wf.id}/publish`, {
          method: "POST",
          body: { name: wf.name, scopeType: wf.scopeType, bpmnXml: xml, setDefault },
        });
        ctx.closeModal();
        ctx.toast("✓ " + r.message);
        destroyBpmnInstances();
        ctx.navigate("console", "C07");
      } catch (e) { ctx.toast(e.message); }
    };
  };
}

// ===================== C04: 只读 BPMN 2.0 实时进度渲染 =====================
export async function mountC04BpmnViewer(containerId, trace) {
  if (activeViewer) {
    try { activeViewer.destroy(); } catch {}
    activeViewer = null;
  }
  const el = document.getElementById(containerId);
  if (!el || !trace?.bpmnXmlSnapshot || typeof window.BpmnJS !== "function") return;

  const viewer = new window.BpmnJS({ container: el });
  activeViewer = viewer;
  try {
    await viewer.importXML(trace.bpmnXmlSnapshot);
    const canvas = viewer.get("canvas");
    canvas.zoom("fit-viewport", "auto");
    for (const id of trace.completedNodeIds || []) {
      try { canvas.addMarker(id, "bpmn-node-done"); } catch {}
    }
    for (const id of trace.currentNodeIds || []) {
      try { canvas.addMarker(id, "bpmn-node-active"); } catch {}
    }
    for (const id of trace.rejectedNodeIds || []) {
      try { canvas.addMarker(id, "bpmn-node-rejected"); } catch {}
    }
  } catch (e) {
    el.innerHTML = `<div style="padding:16px;font-size:12px;color:#9ca3af">流程图渲染失败：${e.message}</div>`;
  }
}
