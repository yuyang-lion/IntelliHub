// 企业级内部 MCP 管理平台 · 登录与 IAM 组织/账户/角色/认证模块 (A01 & I01-I04)

export function renderLoginSvgHero() {
  return `
    <svg viewBox="0 0 540 360" width="460" height="310" class="float-anim" xmlns="http://www.w3.org/2000/svg">
      <defs>
        <radialGradient id="coreGlow" cx="50%" cy="50%" r="50%">
          <stop offset="0%" stop-color="#38BDF8" stop-opacity="0.95"/>
          <stop offset="45%" stop-color="#1677FF" stop-opacity="0.45"/>
          <stop offset="100%" stop-color="#081833" stop-opacity="0"/>
        </radialGradient>
        <linearGradient id="cubeTop" x1="0%" y1="0%" x2="100%" y2="100%">
          <stop offset="0%" stop-color="#60A5FA" stop-opacity="0.9"/>
          <stop offset="100%" stop-color="#2563EB" stop-opacity="0.7"/>
        </linearGradient>
        <linearGradient id="cubeLeft" x1="0%" y1="0%" x2="0%" y2="100%">
          <stop offset="0%" stop-color="#38BDF8" stop-opacity="0.75"/>
          <stop offset="100%" stop-color="#1E3A8A" stop-opacity="0.85"/>
        </linearGradient>
        <linearGradient id="cubeRight" x1="0%" y1="0%" x2="100%" y2="100%">
          <stop offset="0%" stop-color="#1D4ED8" stop-opacity="0.85"/>
          <stop offset="100%" stop-color="#0F172A" stop-opacity="0.9"/>
        </linearGradient>
        <linearGradient id="beam" x1="0%" y1="0%" x2="100%" y2="0%">
          <stop offset="0%" stop-color="#38BDF8" stop-opacity="0.15"/>
          <stop offset="50%" stop-color="#38BDF8" stop-opacity="0.95"/>
          <stop offset="100%" stop-color="#60A5FA" stop-opacity="0.25"/>
        </linearGradient>
      </defs>
      <!-- Ambient Core Glow -->
      <circle cx="270" cy="180" r="135" fill="url(#coreGlow)"/>
      <!-- Optical Fiber Streams -->
      <g fill="none" stroke="url(#beam)" stroke-width="2" stroke-linecap="round">
        <path d="M120 96 C175 112, 200 142, 240 165"/>
        <path d="M112 106 C170 124, 198 150, 236 172" stroke-opacity="0.5"/>
        <path d="M420 96 C365 112, 340 142, 300 165"/>
        <path d="M428 106 C370 124, 342 150, 304 172" stroke-opacity="0.5"/>
        <path d="M120 264 C175 248, 200 218, 240 195"/>
        <path d="M420 264 C365 248, 340 218, 300 195"/>
      </g>
      <!-- Central 3D Sapphire Glass MCP Core Cube -->
      <g transform="translate(270,180)">
        <polygon points="0,-64 56,-32 0,0 -56,-32" fill="url(#cubeTop)" stroke="#93C5FD" stroke-width="1.4"/>
        <polygon points="-56,-32 0,0 0,64 -56,32" fill="url(#cubeLeft)" stroke="#60A5FA" stroke-width="1.2"/>
        <polygon points="56,-32 0,0 0,64 56,32" fill="url(#cubeRight)" stroke="#3B82F6" stroke-width="1.2"/>
        <!-- Inner glowing core -->
        <polygon points="0,-24 22,-11 0,2 -22,-11" fill="#E0F2FE" fill-opacity="0.85"/>
        <circle cx="0" cy="-4" r="14" fill="#38BDF8" fill-opacity="0.55"/>
      </g>
      <!-- Top-Left Node: Security Shield -->
      <g transform="translate(95,92)">
        <rect x="-32" y="-32" width="64" height="64" rx="16" fill="#0B2249" fill-opacity="0.72" stroke="#60A5FA" stroke-opacity="0.6" stroke-width="1.2"/>
        <path d="M0,-16 L14,-10 L14,2 C14,11 7,16 0,19 C-7,16 -14,11 -14,2 L-14,-10 Z" fill="#38BDF8" fill-opacity="0.28" stroke="#7DD3FC" stroke-width="1.8"/>
        <path d="M-5,1 L-1,5 L7,-4" fill="none" stroke="#E0F2FE" stroke-width="2" stroke-linecap="round"/>
      </g>
      <!-- Top-Right Node: Cloud Gateway Prism -->
      <g transform="translate(445,92)">
        <rect x="-32" y="-32" width="64" height="64" rx="16" fill="#0B2249" fill-opacity="0.72" stroke="#60A5FA" stroke-opacity="0.6" stroke-width="1.2"/>
        <path d="M-12,8 H12 C16,8 19,5 19,1 C19,-3 16,-6 12,-6 C11,-12 6,-15 0,-15 C-6,-15 -11,-11 -12,-5 C-16,-4 -19,-1 -19,2 C-19,6 -16,8 -12,8 Z" fill="#38BDF8" fill-opacity="0.28" stroke="#7DD3FC" stroke-width="1.6"/>
      </g>
      <!-- Bottom-Left Node: Hexagonal Data Hub -->
      <g transform="translate(95,268)">
        <rect x="-32" y="-32" width="64" height="64" rx="16" fill="#0B2249" fill-opacity="0.72" stroke="#60A5FA" stroke-opacity="0.6" stroke-width="1.2"/>
        <polygon points="0,-16 14,-8 14,8 0,16 -14,8 -14,-8" fill="#38BDF8" fill-opacity="0.25" stroke="#7DD3FC" stroke-width="1.6"/>
        <circle cx="0" cy="0" r="4" fill="#E0F2FE"/>
      </g>
      <!-- Bottom-Right Node: Neural AI Spark -->
      <g transform="translate(445,268)">
        <rect x="-32" y="-32" width="64" height="64" rx="16" fill="#0B2249" fill-opacity="0.72" stroke="#60A5FA" stroke-opacity="0.6" stroke-width="1.2"/>
        <circle cx="0" cy="0" r="6" fill="#38BDF8" stroke="#E0F2FE" stroke-width="1.5"/>
        <circle cx="-13" cy="-10" r="3" fill="#7DD3FC"/><circle cx="13" cy="-10" r="3" fill="#7DD3FC"/>
        <circle cx="-13" cy="11" r="3" fill="#7DD3FC"/><circle cx="13" cy="11" r="3" fill="#7DD3FC"/>
        <path d="M-10,-8 L-4,-3 M10,-8 L4,-3 M-10,9 L-4,3 M10,9 L4,3" stroke="#93C5FD" stroke-width="1.3"/>
      </g>
    </svg>
  `;
}

export function renderA01(state, esc) {
  const tab = state.loginTab || "SMS";
  return `
    <div class="login-shell">
      <section class="login-hero">
        <div class="login-hero-grid"></div>
        <div style="position:relative;z-index:2">
          <div style="display:flex;align-items:center;gap:12px;margin-bottom:22px">
            <div class="logo-box" style="width:38px;height:38px;font-size:20px">连</div>
            <span style="font-size:20px;font-weight:700">企业连接器平台</span>
          </div>
          <h1 style="font-size:28px;line-height:1.35;margin-bottom:10px">三层零信任身份认证 · 企业级 MCP &amp; Skill 连接器中枢</h1>
          <p style="font-size:13px;color:#bfdbfe;max-width:560px">打通企业 4A / OIDC 单点登录，统一治理 MCP 工具网关与 Agent Skill 技能资产，让每一次 AI 连接与执行安全可信。</p>
        </div>

        <div class="login-visual-stage">${renderLoginSvgHero()}</div>

        <div style="position:relative;z-index:2">
          <div class="glass-cards">
            <div class="glass-card"><strong>MCP &amp; Skill 双引擎</strong><span>工具网关 · SKILL.md 分发</span></div>
            <div class="glass-card"><strong>三层零信任认证</strong><span>4A SSO · OAuth 2.1 · OBO</span></div>
            <div class="glass-card"><strong>全链路安全审计</strong><span>安全扫描 · DLP · HITL</span></div>
          </div>
          <div style="font-size:11px;color:#94a3b8">© 2026 企业连接器平台 · 等保三级安全合规认证体系</div>
        </div>
      </section>

      <section class="login-right">
        <div class="login-card">
          <h2 style="font-size:22px;color:#111827">欢迎登录企业连接器平台</h2>
          <button class="btn btn-primary" style="height:44px;font-size:14px" id="btn-login-sso">🔐 企业 4A / SSO 一键单点登录（推荐）</button>
          <div style="text-align:center;font-size:11px;color:#9ca3af">──────── 或使用本地 / 兜底方式登录 ────────</div>

          <div class="tabs" style="margin-bottom:2px">
            <button class="tab-btn ${tab === "SMS" ? "active" : ""}" data-login-tab="SMS">短信验证码登录</button>
            <button class="tab-btn ${tab === "PASSWORD" ? "active" : ""}" data-login-tab="PASSWORD">账号密码登录</button>
          </div>

          ${tab === "SMS" ? `
            <div class="form-group" style="margin-bottom:0"><label class="form-label">企业绑定手机号</label><input id="lg-phone" class="form-input" value="13800138001" placeholder="演示号：13800138001" /></div>
            <div class="form-group" style="margin-bottom:0"><label class="form-label">图形验证码</label>
              <div style="display:flex;gap:10px">
                <input id="lg-captcha" class="form-input" value="${esc(state.captchaCode)}" />
                <div class="captcha-box" id="btn-refresh-captcha" title="点击刷新">${esc(state.captchaCode)}</div>
              </div>
            </div>
            <div class="form-group" style="margin-bottom:0"><label class="form-label">短信验证码</label>
              <div style="display:flex;gap:10px">
                <input id="lg-sms" class="form-input" value="123456" placeholder="6位验证码（演示：123456）" />
                <button class="btn btn-outline btn-sm" style="height:36px" id="btn-send-sms">${state.smsCooldown > 0 ? `${state.smsCooldown}s` : "获取验证码"}</button>
              </div>
            </div>
          ` : `
            <div class="form-group" style="margin-bottom:0"><label class="form-label">4A 主账号 / 工号 / 从账号</label><input id="lg-acc" class="form-input" value="zhangwei" placeholder="演示账号：zhangwei / lina / wangqiang" /></div>
            <div class="form-group" style="margin-bottom:0"><label class="form-label">登录密码</label><input id="lg-pwd" type="password" class="form-input" value="123456" placeholder="演示密码：123456（连续错5次锁定）" /></div>
            <div class="form-group" style="margin-bottom:0"><label class="form-label">图形验证码</label>
              <div style="display:flex;gap:10px">
                <input id="lg-captcha" class="form-input" value="${esc(state.captchaCode)}" />
                <div class="captcha-box" id="btn-refresh-captcha" title="点击刷新">${esc(state.captchaCode)}</div>
              </div>
            </div>
          `}

          <button class="btn btn-primary" style="height:42px;font-size:14px" id="btn-login-submit">立即登录</button>
          <div style="display:flex;justify-content:space-between;font-size:12px">
            <button class="btn-link" id="btn-4a-guide">4A 从账号开户指引 →</button>
            <span style="color:#6b7280">演示密码：123456</span>
          </div>
          <div style="background:#fef9e7;border:1px solid #fde68a;border-radius:6px;padding:10px 12px;font-size:11px;color:#92400e;line-height:1.5">
            安全提示：连续输错密码 5 次将自动锁定账户 15 分钟；企业账号与角色授权最长有效期 1 年，到期自动冻结。
          </div>
        </div>
      </section>
    </div>
  `;
}

export function renderI01(state, esc, renderConsoleShell) {
  const units = state.iamOrgs.orgUnits || [];
  const sel = units.find((u) => u.orgId === state.selectedOrgId) || units[2] || units[0];
  const serviceOrgs = state.iamOrgs.serviceOrgs || [];
  const linked = serviceOrgs.filter((s) => sel?.linkedServiceOrgs?.includes(s.orgCode));
  const members = (state.iamUsers || []).filter((u) => u.orgId === sel?.orgId);
  return renderConsoleShell(`
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:18px">
      <h2 style="font-size:20px">企业级多级组织架构与服务机构映射</h2>
      <div style="display:flex;gap:10px">
        <button class="btn btn-outline" id="btn-sync-hr">⚡ 立即同步 OA / LDAP</button>
        <button class="btn btn-primary" id="btn-add-org">+ 新增子组织</button>
      </div>
    </div>
    <div style="display:grid;grid-template-columns:300px 1fr;gap:18px;align-items:start">
      <div class="card" style="padding:14px">
        <div style="font-size:12px;font-weight:700;margin-bottom:10px">行政组织树（最近同步：${esc(sel?.lastSync || "今日 02:00")}）</div>
        <div class="cat-list">
          ${units.map((u) => {
            const depth = Math.max(0, u.orgPath.split("/").filter(Boolean).length - 1);
            return `<button class="cat-item ${u.orgId === sel?.orgId ? "active" : ""}" style="padding-left:${12 + depth * 16}px" data-sel-org="${u.orgId}">
              <span>${depth === 0 ? "🏢" : depth === 1 ? "📂" : "▪"} ${esc(u.orgCode)} · ${esc(u.orgName)}</span>
              <span style="font-size:11px;color:#9ca3af">${u.memberCount}人</span>
            </button>`;
          }).join("")}
        </div>
      </div>
      <div style="display:flex;flex-direction:column;gap:16px">
        <div class="card">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
            <h3 style="font-size:16px;color:#0f3d8a">${esc(sel?.orgCode)} · ${esc(sel?.orgName)}</h3>
            <button class="btn btn-outline btn-sm" id="btn-bind-so">+ 关联 5 位服务机构</button>
          </div>
          <div style="font-size:12px;color:#6b7280">物化路径：<code>${esc(sel?.orgPath)}</code> &nbsp;|&nbsp; 数据源：${esc(sel?.source)} &nbsp;|&nbsp; 负责人：${esc(sel?.leader)} &nbsp;|&nbsp; 数据域边界：<code>ORG_TREE</code></div>
        </div>
        <div class="card">
          <h3 style="font-size:15px;margin-bottom:12px">已关联服务机构（5位机构编码 = 3位组织码 + 2位流水）</h3>
          ${linked.length === 0 ? `<div style="color:#9ca3af;font-size:13px">暂未关联服务机构，可点击上方「+ 关联 5 位服务机构」绑定。</div>` :
            linked.map((s) => `<div style="display:flex;justify-content:space-between;padding:12px 14px;background:#f8fafc;border:1px solid #e5e7eb;border-radius:8px;margin-bottom:8px">
              <span><strong>${s.orgCode} · ${esc(s.orgName)}</strong> <span style="font-size:12px;color:#6b7280">（归属组织：${esc(s.deptName)}）</span></span>
              <span class="badge badge-green">生产运行中</span>
            </div>`).join("")}
        </div>
        <div class="card">
          <h3 style="font-size:15px;margin-bottom:10px">组织下属重点成员 (${members.length})</h3>
          ${members.length === 0 ? `<div style="color:#9ca3af;font-size:12px">该节点暂无直属演示账号</div>` :
            members.map((m) => `<div style="display:flex;justify-content:space-between;padding:8px 12px;border-bottom:1px solid #f1f5f9;font-size:13px">
              <span><strong>${esc(m.name)}</strong> (${m.empNo}) · 4A: <code>${esc(m.master4aId)}</code></span>
              <span style="font-size:12px;color:#6b7280">${esc(m.roles.join(", "))}</span>
            </div>`).join("")}
        </div>
      </div>
    </div>
  `);
}

export function renderI02(state, esc, statusBadge, renderConsoleShell) {
  const expiringCount = state.iamUsers.filter((u) => u.daysLeft <= 30 && u.status !== "CLOSED").length;
  return renderConsoleShell(`
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:16px">
      <h2 style="font-size:20px">账户与 4A 主从账号全生命周期管理</h2>
      <button class="btn btn-primary" id="btn-add-user">+ 新增账户 / 邀请入驻</button>
    </div>
    ${expiringCount ? `<div style="background:#fef9e7;border:1px solid #fde68a;border-radius:8px;padding:11px 16px;margin-bottom:16px;font-size:13px;color:#92400e">
      ⚠ 合规预警：当前有 <strong>${expiringCount}</strong> 个账户的角色有效期将在 30 天内到期（平台强制账号与角色有效期 ≤ 1 年），请及时续期。
    </div>` : ""}
    <div class="card">
      <table class="data-table">
        <thead><tr><th>姓名 / 工号</th><th>4A 主/从账号</th><th>所属组织</th><th>已分配角色</th><th>有效期 (≤1年)</th><th>状态</th><th>生命周期操作</th></tr></thead>
        <tbody>
          ${state.iamUsers.map((u) => `
            <tr>
              <td><strong>${esc(u.name)}</strong><div style="font-size:11px;color:#9ca3af">${u.empNo} · ${u.phoneMasked}</div></td>
              <td><code>${esc(u.master4aId)}</code> / <code>${esc(u.subAccount)}</code></td>
              <td style="font-size:12px">${esc(u.orgName)}</td>
              <td>${u.roles.map((r) => `<span class="badge badge-blue" style="margin:2px">${esc(r)}</span>`).join("")}</td>
              <td style="font-size:12px;color:${u.daysLeft <= 30 ? "#b45309" : "#4b5563"}">${esc(u.expireAt)}<div style="font-size:11px">剩 ${u.daysLeft} 天</div></td>
              <td>${u.status === "EXPIRING" ? `<span class="badge badge-amber">将到期</span>` : u.status === "CLOSED" ? `<span class="badge badge-gray">已销户</span>` : statusBadge(u.status === "LOCKED" ? "REVOKED" : "ACTIVE").replace("已吊销", "已锁定")}</td>
              <td>
                ${u.status !== "CLOSED" ? `
                  <button class="btn-link" data-u-roles="${u.userId}">分配角色</button>
                  <button class="btn-link" data-u-renew="${u.userId}">续期1年</button>
                  <button class="btn-link" data-u-toggle="${u.userId}:${u.status === "LOCKED" ? "ACTIVE" : "LOCKED"}">${u.status === "LOCKED" ? "解锁" : "冻结"}</button>
                  <button class="btn-link" data-u-kick="${u.userId}">下线</button>
                  <button class="btn-link danger" data-u-offboard="${u.userId}">离职销户</button>
                ` : "已归档"}
              </td>
            </tr>
          `).join("")}
        </tbody>
      </table>
    </div>
  `);
}

export function renderI03(state, esc, renderConsoleShell) {
  const roles = state.iamRoles.roles || [];
  const sodRules = state.iamRoles.sodRules || [];
  const cur = roles.find((r) => r.roleCode === state.selectedRoleCode) || roles[2] || roles[0];
  const allMenus = [
    ["门户侧 (P01-P05)", ["P01", "P02", "P03", "P04", "P05"]],
    ["管控侧 (C01-C06)", ["C01", "C02", "C03", "C04", "C05", "C06"]],
    ["组织与IAM (I01-I04)", ["I01", "I02", "I03", "I04"]],
  ];
  return renderConsoleShell(`
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:18px">
      <h2 style="font-size:20px">角色权限矩阵（RBAC）与职责分离（SoD）策略</h2>
      <div style="display:flex;gap:10px">
        <button class="btn btn-outline" id="btn-new-role">+ 新建自定义角色</button>
        <button class="btn btn-primary" id="btn-save-role" data-role="${cur?.roleCode}">保存权限变更</button>
      </div>
    </div>
    <div style="display:grid;grid-template-columns:270px 1fr;gap:18px;align-items:start">
      <div class="card" style="padding:14px">
        <div style="font-size:12px;font-weight:700;margin-bottom:10px">系统内置与自定义角色 (${roles.length})</div>
        <div class="cat-list">
          ${roles.map((r) => `<button class="cat-item ${r.roleCode === cur?.roleCode ? "active" : ""}" data-sel-role="${r.roleCode}">
            <span>${esc(r.roleName)}</span><span class="badge badge-gray">${r.dataScope}</span>
          </button>`).join("")}
        </div>
      </div>
      <div style="display:flex;flex-direction:column;gap:16px">
        <div class="card">
          <h3 style="font-size:15px;color:#0f3d8a;margin-bottom:6px">${esc(cur?.roleName)} (${cur?.roleCode})</h3>
          <div style="font-size:12px;color:#6b7280;margin-bottom:14px">${esc(cur?.desc)} · 数据域：<code>${cur?.dataScope}</code></div>
          ${allMenus.map(([grp, codes]) => `
            <div style="background:#f8fafc;border-radius:8px;padding:12px 14px;margin-bottom:10px">
              <strong style="font-size:12px;display:block;margin-bottom:8px">${grp}</strong>
              <div style="display:flex;gap:16px;flex-wrap:wrap">
                ${codes.map((c) => `<label style="font-size:12px;display:flex;align-items:center;gap:5px">
                  <input type="checkbox" class="role-perm-chk" value="${c}" ${cur?.permissions?.includes(c) ? "checked" : ""} ${cur?.roleCode === "SECURITY_AUDITOR" ? "disabled" : ""} /> ${c}
                </label>`).join("")}
              </div>
            </div>
          `).join("")}
        </div>
        <div class="card">
          <h3 style="font-size:15px;color:#b91c1c;margin-bottom:12px">全局职责分离（SoD）互斥安全策略</h3>
          ${sodRules.map((r) => `
            <div style="display:flex;justify-content:space-between;align-items:center;padding:10px 14px;background:#fef2f2;border-radius:8px;margin-bottom:8px">
              <div><strong style="font-size:13px;color:#7f1d1d">${r.id} · ${esc(r.name)}</strong><div style="font-size:12px;color:#991b1b">${esc(r.desc)}</div></div>
              <label style="display:flex;align-items:center;gap:6px;font-size:12px;font-weight:600;color:#b91c1c;cursor:pointer">
                <input type="checkbox" class="sod-toggle" data-sod="${r.id}" ${r.enabled ? "checked" : ""} /> ${r.enabled ? "已启用" : "已停用"}
              </label>
            </div>
          `).join("")}
        </div>
      </div>
    </div>
  `);
}

export function renderI04(state, esc, renderConsoleShell) {
  const { providers = [], gatewayAuthConfig: cfg = {}, sessions = [] } = state.iamAuth || {};
  return renderConsoleShell(`
    <h2 style="font-size:20px;margin-bottom:18px">用户认证体系、企业 IdP 与 MCP 网关 OAuth 2.1 配置</h2>
    <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:14px;margin-bottom:18px">
      ${providers.map((p) => `
        <div class="card" style="display:flex;flex-direction:column;gap:8px">
          <div style="display:flex;justify-content:space-between;align-items:center">
            <strong style="font-size:14px">${esc(p.name)}</strong>
            <span class="badge ${p.enabled ? "badge-green" : "badge-gray"}">${p.enabled ? "已启用" : "已停用"}</span>
          </div>
          <div style="font-size:12px;color:#6b7280">协议：${esc(p.protocol)}</div>
          <div style="font-size:11px;color:#4b5563"><code>${esc(p.issuerUrl)}</code></div>
          <div style="font-size:11px;color:#10b981">${esc(p.lastTest)}</div>
          <div style="display:flex;gap:12px;padding-top:6px;border-top:1px solid #f1f5f9">
            <button class="btn-link" data-idp-test="${p.id}">⚡ 测试连通性</button>
            <button class="btn-link" data-idp-toggle="${p.id}">${p.enabled ? "停用" : "启用"}</button>
          </div>
        </div>
      `).join("")}
    </div>
    <div class="card" style="margin-bottom:18px">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px">
        <h3 style="font-size:15px;color:#0f3d8a">MCP 网关 OAuth 2.1 Resource Server 与全局安全基线</h3>
        <button class="btn btn-primary btn-sm" id="btn-save-auth-cfg">保存安全基线</button>
      </div>
      <div style="display:grid;grid-template-columns:2fr 1fr 1fr 1fr;gap:12px;margin-bottom:10px">
        <div class="form-group" style="margin:0"><label class="form-label">RFC 9728 发现端点</label><input id="cfg-rfc" class="form-input" value="${esc(cfg.rfc9728Endpoint || "")}" /></div>
        <div class="form-group" style="margin:0"><label class="form-label">JWT 有效期 (分钟)</label><input id="cfg-jwt" class="form-input" value="${cfg.jwtTtlMin || 15}" /></div>
        <div class="form-group" style="margin:0"><label class="form-label">失败锁定阈值 (次)</label><input id="cfg-fail" class="form-input" value="${cfg.maxFailedAttempts || 5}" /></div>
        <div class="form-group" style="margin:0"><label class="form-label">账号最长有效期 (天)</label><input id="cfg-days" class="form-input" value="${cfg.maxAccountDays || 365}" /></div>
      </div>
      <div style="display:flex;gap:24px;font-size:12px;color:#374151">
        <label><input type="checkbox" id="cfg-pkce" ${cfg.enforcePkce ? "checked" : ""} /> 强制 OAuth 2.1 PKCE (S256)</label>
        <label><input type="checkbox" id="cfg-obo" ${cfg.defaultObo ? "checked" : ""} /> 默认开启 OBO 令牌交换隔离</label>
        <label><input type="checkbox" id="cfg-mfa" ${cfg.requireMfaHighRisk ? "checked" : ""} /> 高危操作强制 MFA 二次验证</label>
      </div>
    </div>
    <div class="card">
      <h3 style="font-size:15px;margin-bottom:12px">全站活跃在线会话监控 (${sessions.length})</h3>
      <table class="data-table">
        <thead><tr><th>会话 ID</th><th>用户</th><th>认证方式</th><th>来源 IP</th><th>终端设备</th><th>活跃时间</th><th>操作</th></tr></thead>
        <tbody>
          ${sessions.map((s) => `
            <tr>
              <td><code>${s.sessionId}</code></td>
              <td><strong>${esc(s.userName)}</strong></td>
              <td><span class="badge badge-blue">${esc(s.loginType)}</span></td>
              <td><code>${esc(s.ip)}</code></td>
              <td style="font-size:12px">${esc(s.device)}</td>
              <td style="font-size:12px">${esc(s.lastActiveAt)}</td>
              <td><button class="btn-link danger" data-kick-ses="${s.sessionId}">强制踢出</button></td>
            </tr>
          `).join("")}
        </tbody>
      </table>
    </div>
  `);
}
