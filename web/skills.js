// 企业连接器平台 · Skill 连接器前端模块 (S01 Skill 广场 + S02 详情与一键安装 + C08 管控管理)

export function renderS01(state, esc) {
  const b = state.bootstrap;
  const cats = b?.skillCategories || [];
  const counts = b?.counts || {};
  const agents = ["Cursor", "Claude Code", "Antigravity", "Dify", "Gemini CLI"];

  return `
    <section class="hero-skill">
      <div style="display:flex;justify-content:center;align-items:center;gap:10px;margin-bottom:8px;flex-wrap:wrap">
        <h1 style="margin:0">企业级 Skill 连接器广场</h1>
        <span class="badge badge-violet">SKILL.md 渐进式披露标准</span>
      </div>
      <p>发现、审查与一键安装企业标准 AI 技能（参考 ModelScope Skills，兼容 Cursor / Claude Code / Antigravity / Dify，支持与企业 MCP 联动）</p>
      <div class="search-box">
        <input id="skill-search-input" value="${esc(state.skillQuery)}" placeholder="搜索 Skill 名称、@org/slug、触发场景、标签或适配客户端..." />
        <button class="btn btn-violet" id="btn-skill-search">搜索技能</button>
      </div>
      <div class="skill-stats-bar">
        <span>已上架 Skills <strong>${counts.totalSkills || 0} 个</strong></span>
        <span>官方认证 <strong>${counts.officialSkills || 0} 个</strong></span>
        <span>累计安装次数 <strong>${(counts.totalSkillInstalls || 0).toLocaleString()} 次</strong></span>
        <span>含 MCP 联动 <strong>${counts.withMcpSkills || 0} 个</strong></span>
      </div>
    </section>
    <div class="container">
      <div class="market-layout">
        <aside class="card" style="padding:14px">
          <div class="cat-list">
            <button class="cat-item ${state.skillMine ? "active-violet" : ""}" data-skill-cat="MINE"><span>我安装的 Skill</span><span>${counts.mySkills || 0}</span></button>
            <button class="cat-item ${state.skillFeatured ? "active-violet" : ""}" data-skill-cat="FEATURED"><span>精选推荐</span><span>${counts.featuredSkills || 0}</span></button>
            <hr style="border:none;border-top:1px solid #e5e7eb;margin:6px 0"/>
            <button class="cat-item ${!state.skillMine && !state.skillFeatured && !state.skillCategory ? "active-violet" : ""}" data-skill-cat="ALL"><span>全部技能</span><span>${counts.totalSkills || 0}</span></button>
            ${cats.map((c) => `
              <button class="cat-item ${state.skillCategory === c.id ? "active-violet" : ""}" data-skill-cat="${c.id}">
                <span>${esc(c.name)}</span>
              </button>
            `).join("")}
          </div>
        </aside>
        <main>
          <div class="filter-bar">
            <div class="pill-group">
              <strong style="margin-right:6px">匹配结果 (${state.skillItems.length})</strong>
              <button class="pill ${!state.skillAgent ? "active-violet" : ""}" data-skill-agent="">全部客户端</button>
              ${agents.map((ag) => `<button class="pill ${state.skillAgent === ag ? "active-violet" : ""}" data-skill-agent="${esc(ag)}">${esc(ag)}</button>`).join("")}
            </div>
            <div class="pill-group">
              <button class="pill ${state.skillWithMcp ? "active-violet" : ""}" id="btn-skill-with-mcp">⚡ 仅看 MCP 联动</button>
              <select id="sel-skill-sort" class="form-select" style="width:auto;padding:4px 10px;font-size:12px">
                <option value="installs" ${state.skillSort === "installs" ? "selected" : ""}>排序：最热安装</option>
                <option value="stars" ${state.skillSort === "stars" ? "selected" : ""}>排序：最多收藏</option>
                <option value="updated" ${state.skillSort === "updated" ? "selected" : ""}>排序：最新更新</option>
              </select>
            </div>
          </div>

          ${state.skillItems.length === 0
            ? `<div class="card" style="text-align:center;padding:48px;color:#6b7280">暂无匹配的 Skill 连接器 <div style="margin-top:12px"><button class="btn btn-outline-violet btn-sm" id="btn-reset-skill">清空筛选条件</button></div></div>`
            : `<div class="card-grid">
                ${state.skillItems.map((s) => `
                  <div class="skill-card" data-open-skill="${s.skillCode}">
                    <div style="display:flex;gap:12px;align-items:center">
                      <div class="mcp-icon" style="background:${s.iconBg};color:${s.iconColor}">${esc(s.iconText)}</div>
                      <div style="min-width:0">
                        <div style="font-weight:700;font-size:15px;color:#111827;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(s.nameCn)}</div>
                        <div class="skill-slug">${esc(s.slug)}</div>
                      </div>
                    </div>
                    <div class="pill-group">
                      ${s.official ? `<span class="badge badge-green">官方认证</span>` : ""}
                      ${s.featured ? `<span class="badge badge-amber">精选</span>` : ""}
                      ${s.boundMcps?.length ? `<span class="badge badge-violet">⚡ MCP 联动</span>` : ""}
                      ${s.installed ? `<span class="badge badge-blue">✓ 已安装</span>` : ""}
                    </div>
                    <div class="mcp-card-desc">${esc(s.summary)}</div>
                    <div class="pill-group">
                      ${(s.compatibleAgents || []).slice(0, 3).map((ag) => `<span class="badge badge-gray">${esc(ag)}</span>`).join("")}
                      ${(s.compatibleAgents || []).length > 3 ? `<span class="badge badge-gray">+${s.compatibleAgents.length - 3}</span>` : ""}
                    </div>
                    <div style="display:flex;justify-content:space-between;align-items:center;padding-top:8px;border-top:1px solid #f3f4f6;font-size:12px">
                      <span class="badge badge-gray">${esc(s.categoryName)}</span>
                      <div style="display:flex;gap:10px;align-items:center;color:#6b7280">
                        <span>⬇ ${(s.installs || 0).toLocaleString()}</span>
                        <span style="color:#d97706">★ ${s.stars || 0}</span>
                        <code style="font-size:11px;color:#9ca3af">${esc(s.version)}</code>
                      </div>
                    </div>
                  </div>
                `).join("")}
              </div>`}
        </main>
      </div>
    </div>
  `;
}

export function renderS02(state, esc) {
  const s = state.activeSkill;
  if (!s) return "";
  const shortName = s.slug.split("/")[1] || s.skillCode;
  const tab = state.skillDetailTab || "doc";
  const instTab = state.skillInstallTab || "cli";
  const files = s.files || [];
  const selFile = files.find((f) => f.path === state.skillSelectedFile) || files[0];
  const skillMdFile = files.find((f) => f.path === "SKILL.md") || files[0];

  const installSnippets = {
    cli: `# 推荐：通过企业连接器 CLI 安装至 ~/.agents/skills/\necp skills add ${s.slug}\n\n# 或免 CLI 一键脚本安装\ncurl -fsSL http://127.0.0.1:3456/skills/install.sh | bash -s -- ${s.slug}`,
    ide: `# 1. 同步至项目目录（Cursor / Claude Code / Antigravity 自动识别）\nmkdir -p .cursor/skills/${shortName}\necp skills add ${s.slug} --target .cursor/skills/${shortName}\n\n# 2. 全局用户目录（所有本地 Agent 共享）\n# ~/.agents/skills/${shortName}/SKILL.md`,
    git: `# 从企业内网 Git 镜像仓库克隆并软链\ngit clone https://git.corp.internal/skills/${shortName}.git ~/.agents/skills/${shortName}`,
    zip: `# 离线包信息\n文件名：${shortName}-${s.version}.zip\nSHA-256：${s.securityScan?.sha256 || "verified"}\n扫描状态：${s.securityScan?.engine || "磐舟引擎"} · ${s.securityScan?.promptInjectionRisk || "0 高危"}`,
  };

  return `
    <div class="container">
      <div style="font-size:12px;color:#6b7280;margin-bottom:14px">
        <button class="btn-link" data-nav="portal:S01">Skill 广场</button> / ${esc(s.categoryName)} / <strong>${esc(s.nameCn)}</strong>
      </div>

      <div class="card" style="display:flex;justify-content:space-between;align-items:center;margin-bottom:20px;flex-wrap:wrap;gap:16px">
        <div style="display:flex;gap:16px;align-items:center">
          <div class="mcp-icon" style="width:56px;height:56px;font-size:24px;background:${s.iconBg};color:${s.iconColor}">${esc(s.iconText)}</div>
          <div>
            <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:4px">
              <h2 style="font-size:20px;color:#111827">${esc(s.nameCn)}</h2>
              <span class="badge badge-violet">${esc(s.version)}</span>
              ${s.official ? `<span class="badge badge-green">官方认证</span>` : ""}
              <span class="badge badge-green">✓ 磐舟安全扫描 ${esc(s.securityScan?.promptInjectionRisk || "0 高危")}</span>
            </div>
            <div style="font-size:12px;color:#6b7280">
              <span class="skill-slug">${esc(s.slug)}</span> &nbsp;|&nbsp; 编码：${s.skillCode} &nbsp;|&nbsp; ${esc(s.orgName)} (${esc(s.author)}) &nbsp;|&nbsp; 更新于 ${s.updatedAt} &nbsp;|&nbsp; ⬇ ${(s.installs || 0).toLocaleString()} 安装 &nbsp; ★ ${s.stars || 0} 收藏
            </div>
          </div>
        </div>
        <div style="display:flex;gap:10px">
          <button class="btn ${s.starred ? "btn-outline-violet" : "btn-secondary"}" id="btn-skill-star">${s.starred ? "★ 已收藏" : "☆ 收藏"} (${s.stars || 0})</button>
          <button class="btn btn-violet" id="btn-skill-to-pg">✦ 去 AI 实验场体验 →</button>
        </div>
      </div>

      <div class="detail-grid">
        <div class="card">
          <div class="tabs">
            <button class="tab-btn ${tab === "doc" ? "active-violet" : ""}" data-skill-tab="doc">SKILL.md 技能文档</button>
            <button class="tab-btn ${tab === "files" ? "active-violet" : ""}" data-skill-tab="files">目录与文件浏览 (${files.length})</button>
            <button class="tab-btn ${tab === "security" ? "active-violet" : ""}" data-skill-tab="security">版本历史与安全扫描</button>
          </div>

          ${tab === "doc" ? `
            <div style="display:flex;flex-direction:column;gap:16px">
              <div style="background:#f5f3ff;border:1px solid #ddd6fe;border-radius:8px;padding:14px 16px">
                <div style="font-weight:700;font-size:13px;color:#5b21b6;margin-bottom:4px">✦ 技能触发条件（L1 元数据索引 · 渐进式披露）</div>
                <div style="font-size:13px;color:#4c1d95">${esc(s.triggerDesc || s.summary)}</div>
              </div>

              ${s.boundMcpDetails?.length ? `
                <div>
                  <h3 style="font-size:14px;margin-bottom:8px;color:#1d4ed8">⚡ 依赖绑定的企业 MCP 连接器（${s.boundMcpDetails.length} 个）</h3>
                  ${s.boundMcpDetails.map((m) => `
                    <div style="display:flex;justify-content:space-between;align-items:center;padding:12px 14px;background:#eff6ff;border:1px solid #bfdbfe;border-radius:8px;margin-bottom:8px;gap:12px">
                      <div>
                        <strong style="color:#1e3a8a">${esc(m.nameCn)}</strong> <code style="font-size:11px;color:#1d4ed8">${m.mcpCode} · ${esc(m.nameEn)}</code>
                        <div style="font-size:12px;color:#1e40af;margin-top:2px">${esc(m.summary)}</div>
                      </div>
                      <button class="btn btn-outline btn-sm" data-nav="portal:P02:${m.mcpCode}">查看 MCP 详情 →</button>
                    </div>
                  `).join("")}
                </div>` : ""}

              <div>
                <h3 style="font-size:15px;margin-bottom:8px">SKILL.md 核心工作流与安全护栏</h3>
                <div class="code-block" style="font-family:inherit;white-space:pre-wrap;line-height:1.65">${esc(skillMdFile?.content || "")}</div>
              </div>

              <div>
                <h3 style="font-size:14px;margin-bottom:8px">包含文件树（Progressive Disclosure 目录结构）</h3>
                <div class="pill-group">
                  ${files.map((f) => `
                    <button class="pill" data-jump-file="${esc(f.path)}">📄 ${esc(f.path)} <span style="color:#9ca3af">(${esc(f.size)})</span></button>
                  `).join("")}
                </div>
              </div>
            </div>
          ` : tab === "files" ? `
            <div class="skill-file-browser">
              <div style="border:1px solid #e5e7eb;border-radius:8px;padding:10px;background:#f8fafc">
                <div style="font-size:11px;font-weight:700;color:#6b7280;margin-bottom:8px;padding-left:6px">${esc(s.slug)}/</div>
                <div class="cat-list">
                  ${files.map((f) => `
                    <button class="cat-item ${f.path === selFile?.path ? "active-violet" : ""}" data-sel-file="${esc(f.path)}" style="font-size:12px">
                      <span style="word-break:break-all">${f.path.includes("/") ? "└ " : ""}${esc(f.path)}</span>
                      <span style="font-size:10px;color:#9ca3af">${esc(f.size)}</span>
                    </button>
                  `).join("")}
                </div>
              </div>
              <div>
                <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
                  <strong style="font-size:13px">${esc(selFile?.path || "SKILL.md")}</strong>
                  <button class="btn btn-secondary btn-sm" id="btn-copy-file">复制文件内容</button>
                </div>
                <div class="code-block" id="skill-file-preview" style="max-height:520px;overflow-y:auto">${esc(selFile?.content || "")}</div>
              </div>
            </div>
          ` : `
            <div style="display:flex;flex-direction:column;gap:16px">
              <div style="background:#ecfdf5;border:1px solid #a7f3d0;border-radius:8px;padding:14px 16px">
                <div style="font-weight:700;color:#065f46;margin-bottom:6px">✓ ${esc(s.securityScan?.engine || "磐舟 Skill 安全扫描引擎")} · 扫描通过</div>
                <div style="display:grid;grid-template-columns:repeat(2,1fr);gap:8px;font-size:12px;color:#047857">
                  <div>Prompt 注入风险：<strong>${esc(s.securityScan?.promptInjectionRisk || "0 高危")}</strong></div>
                  <div>脚本命令检测：<strong>${esc(s.securityScan?.scriptRisk || "0 越权命令")}</strong></div>
                  <div>制品 SHA-256：<code>${esc(s.securityScan?.sha256 || "verified")}</code></div>
                  <div>扫描时间：${esc(s.securityScan?.scannedAt || s.updatedAt)}</div>
                </div>
              </div>
              <div>
                <h3 style="font-size:15px;margin-bottom:10px">版本发布记录</h3>
                ${(s.versions || []).map((v) => `
                  <div style="padding:12px 14px;border:1px solid #e5e7eb;border-radius:8px;margin-bottom:8px;display:flex;justify-content:space-between;align-items:center">
                    <div>
                      <span class="badge badge-violet">${esc(v.version)}</span>
                      <span style="margin-left:8px;font-size:13px;color:#374151">${esc(v.notes)}</span>
                    </div>
                    <span style="font-size:12px;color:#9ca3af">${esc(v.date)}</span>
                  </div>
                `).join("")}
              </div>
            </div>
          `}
        </div>

        <aside class="card" style="position:sticky;top:76px;display:flex;flex-direction:column;gap:14px">
          <h3 style="font-size:15px">一键安装与分发（ModelScope 标准）</h3>
          <div class="pill-group">
            ${[["cli", "CLI 安装"], ["ide", "Cursor / IDE"], ["git", "Git 克隆"], ["zip", "ZIP 包"]].map(([k, l]) =>
              `<button class="pill ${instTab === k ? "active-violet" : ""}" data-inst-tab="${k}">${l}</button>`
            ).join("")}
          </div>
          <div class="code-block" id="skill-install-code" style="font-size:11.5px">${esc(installSnippets[instTab] || installSnippets.cli)}</div>
          <div style="display:flex;gap:8px">
            ${instTab === "zip"
              ? `<button class="btn btn-secondary btn-sm" style="flex:1" id="btn-download-skill-md">⬇ 下载 SKILL.md</button>`
              : `<button class="btn btn-secondary btn-sm" style="flex:1" id="btn-copy-install">复制安装命令</button>`}
            <button class="btn btn-violet btn-sm" style="flex:1" id="btn-record-install">${s.installed ? "✓ 已记录安装" : "一键记录安装"}</button>
          </div>
          <button class="btn btn-primary" id="btn-skill-to-pg-side">✦ 去 AI 实验场挂载体验 →</button>
          <div style="background:#f8fafc;border:1px solid #e5e7eb;border-radius:8px;padding:12px 14px;font-size:12px;display:flex;flex-direction:column;gap:6px">
            <div style="font-weight:700;color:#374151;margin-bottom:2px">资产信息与安全背书</div>
            <div style="display:flex;justify-content:space-between"><span style="color:#6b7280">兼容客户端</span><strong>${esc((s.compatibleAgents || []).slice(0, 3).join(" · "))}</strong></div>
            <div style="display:flex;justify-content:space-between"><span style="color:#6b7280">维护团队</span><strong>${esc(s.orgName)}</strong></div>
            <div style="display:flex;justify-content:space-between"><span style="color:#6b7280">许可协议</span><strong>${esc(s.license || "Enterprise Internal")}</strong></div>
            <div style="display:flex;justify-content:space-between"><span style="color:#6b7280">安全扫描</span><strong style="color:#047857">0 Prompt 注入 · 0 越权</strong></div>
          </div>
        </aside>
      </div>
    </div>
  `;
}

export function renderC08(state, esc, statusBadge, renderConsoleShell) {
  const list = state.consoleSkills || [];
  const listed = list.filter((s) => s.marketStatus === "LISTED");
  const totalInstalls = list.reduce((a, b) => a + (b.installs || 0), 0);
  const pending = list.filter((s) => s.status === "PUBLISHING").length;
  const withMcp = list.filter((s) => s.boundMcps?.length > 0).length;

  const wfPrev = state.skillPreviewWf?.workflow;

  return renderConsoleShell(`
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:16px;flex-wrap:wrap;gap:12px">
      <div>
        <h2 style="font-size:20px">Skill 资产与生命周期管理（C08）</h2>
        <div style="font-size:12px;color:#6b7280;margin-top:2px">统一治理企业内部 SKILL.md 资产、磐舟 Prompt 注入扫描、BPMN 2.0 审批流编排与多端分发（支持 MySQL 8.0 持久化）</div>
      </div>
      <div style="display:flex;gap:10px;align-items:center">
        <span class="badge ${state.bootstrap?.storageMode === "mysql" ? "badge-green" : "badge-blue"}" style="height:36px;padding:0 12px;font-size:12px">存储引擎：${state.bootstrap?.storageMode === "mysql" ? "MySQL 8.0 已连接" : "内置演示库（支持 MySQL 8.0）"}</span>
        <button class="btn btn-outline-violet" id="btn-c08-to-wf">⚙ 配置 Skill 审批流 (BPMN 2.0)</button>
        <button class="btn btn-violet" id="btn-open-new-skill">+ 发布新 Skill</button>
      </div>
    </div>

    ${wfPrev ? `
      <div style="background:#f5f3ff;border:1px solid #ddd6fe;border-radius:8px;padding:12px 16px;margin-bottom:16px;display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap">
        <div style="font-size:12px;color:#4c1d95">
          <span class="badge badge-violet" style="margin-right:6px">BPMN 2.0 生效流</span>
          <strong>${esc(wfPrev.name)}</strong> (v${wfPrev.version} · ${esc(wfPrev.scopeLabel || "全局默认")})
          <div style="color:#6d28d9;margin-top:4px">审批链路：${esc(wfPrev.chainPreview || "")}</div>
        </div>
        <button class="btn btn-outline-violet btn-sm" data-nav="console:C07-D:${wfPrev.id}">在 BPMN 设计器中编辑 →</button>
      </div>` : ""}

    <div class="kpi-grid">
      <div class="kpi-card"><div style="font-size:12px;color:#6b7280">已上架 Skill 资产</div><div class="kpi-val" style="color:#7c3aed">${listed.length}</div><div style="font-size:11px;color:#9ca3af">总资产 ${list.length} 个 · 官方认证 ${list.filter((s) => s.official).length} 个</div></div>
      <div class="kpi-card"><div style="font-size:12px;color:#6b7280">全站累计安装次数</div><div class="kpi-val" style="color:#1677ff">${totalInstalls.toLocaleString()}</div><div style="font-size:11px;color:#9ca3af">覆盖 Cursor / Claude Code / Antigravity / Dify</div></div>
      <div class="kpi-card"><div style="font-size:12px;color:#6b7280">含 MCP 联动技能</div><div class="kpi-val" style="color:#10b981">${withMcp}</div><div style="font-size:11px;color:#9ca3af">执行时自动继承 OBO 鉴权与 HITL 护栏</div></div>
      <div class="kpi-card"><div style="font-size:12px;color:#6b7280">待安全审核 Skill</div><div class="kpi-val" style="color:#f59e0b">${pending}</div><div style="font-size:11px;color:#9ca3af">前往 C04 审批工作台审核上架</div></div>
    </div>

    <div class="card">
      <table class="data-table">
        <thead><tr><th>Skill 编码</th><th>技能名称 / @slug</th><th>分类</th><th>关联 MCP</th><th>磐舟扫描</th><th>安装 / 收藏</th><th>状态 / 上架</th><th>操作</th></tr></thead>
        <tbody>
          ${list.map((s) => `
            <tr>
              <td><code>${s.skillCode}</code></td>
              <td>
                <strong>${esc(s.nameCn)}</strong> ${s.featured ? `<span class="badge badge-amber">精选</span>` : ""}
                <div class="skill-slug">${esc(s.slug)} · ${esc(s.version)}</div>
              </td>
              <td><span class="badge badge-gray">${esc(s.categoryName)}</span></td>
              <td>${s.boundMcps?.length ? s.boundMcps.map((c) => `<span class="badge badge-blue">${c}</span>`).join(" ") : `<span style="color:#9ca3af">—</span>`}</td>
              <td><span class="badge badge-green">✓ ${esc(s.securityScan?.promptInjectionRisk || "0 高危")}</span></td>
              <td style="font-size:12px">⬇ ${(s.installs || 0).toLocaleString()} / ★ ${s.stars || 0}</td>
              <td>
                ${statusBadge(s.status)}
                <span class="badge ${s.marketStatus === "LISTED" ? "badge-green" : "badge-gray"}">${s.marketStatus === "LISTED" ? "已上架" : "未上架"}</span>
              </td>
              <td>
                <button class="btn-link" data-nav="portal:S02:${s.skillCode}">详情</button>
                ${s.status === "DRAFT" ? `<button class="btn-link" data-skill-act="publish:${s.skillCode}">提交发布</button>` : ""}
                ${s.status === "PUBLISHING" ? `<button class="btn-link" data-nav="console:C04">去审批</button>` : ""}
                ${s.status === "PUBLISHED" && s.marketStatus !== "LISTED" ? `<button class="btn-link" data-skill-act="list:${s.skillCode}">上架</button>` : ""}
                ${s.marketStatus === "LISTED" ? `<button class="btn-link" data-skill-act="toggle-featured:${s.skillCode}">${s.featured ? "取消精选" : "设为精选"}</button><button class="btn-link danger" data-skill-act="unlist:${s.skillCode}">下架</button>` : ""}
              </td>
            </tr>
          `).join("")}
        </tbody>
      </table>
    </div>
  `);
}

export function openPublishSkillModal({ state, api, esc, openModal, closeModal, toast, navigate }) {
  const cats = state.bootstrap?.skillCategories || [];
  const mcps = state.consoleMcps?.length ? state.consoleMcps : (state.marketItems || []);
  const defaultTemplate = `---\nname: finops-cost-optimizer\nslug: "@corp/finops-cost-optimizer"\nversion: 1.0.0\ndescription: 云资源成本分析与 FinOps 优化技能。\nrequired_mcps:\n  - M0060100045 (chart-visual-mcp)\n---\n\n# 云资源成本优化标准 SOP\n1. 拉取近 30 天低利用率主机与容器实例清单。\n2. 按部门与环境汇总闲置成本，过滤白名单压测资源。\n3. 调用智能图表处理 MCP 生成降本趋势柱状图与优化建议。`;

  openModal(`
    <h3 style="font-size:17px;margin-bottom:14px">发布新 Skill 连接器（自动触发磐舟安全扫描）</h3>
    <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px">
      <div class="form-group"><label class="form-label">* Skill 语义化标识 (@org/slug)</label><input id="ns-slug" class="form-input" placeholder="@corp/finops-cost-optimizer" value="@corp/finops-cost-optimizer" /></div>
      <div class="form-group"><label class="form-label">* 业务分类</label>
        <select id="ns-cat" class="form-select">${cats.map((c) => `<option value="${c.id}">${esc(c.name)}</option>`).join("")}</select>
      </div>
    </div>
    <div class="form-group"><label class="form-label">* Skill 中文名称</label><input id="ns-name" class="form-input" value="云资源成本分析与 FinOps 优化 Skill" /></div>
    <div class="form-group"><label class="form-label">* 一句话简介</label><input id="ns-summary" class="form-input" value="沉淀企业云资源利用率核查与降本 SOP，自动联动智能图表 MCP 输出 FinOps 报告。" /></div>
    <div class="form-group"><label class="form-label">* 触发条件描述 (L1 索引)</label><input id="ns-trigger" class="form-input" value="当用户询问云主机利用率、费用突增归因或输出降本建议报告时自动激活。" /></div>
    <div class="form-group">
      <label class="form-label">绑定关联企业 MCP（可选）</label>
      <div class="pill-group">
        ${mcps.slice(0, 4).map((m) => `<label style="font-size:12px;display:flex;align-items:center;gap:4px;background:#f8fafc;padding:4px 8px;border-radius:6px;border:1px solid #e5e7eb"><input type="checkbox" class="ns-mcp-chk" value="${m.mcpCode}" ${m.mcpCode === "M0060100045" ? "checked" : ""} /> ${esc(m.nameCn)}</label>`).join("")}
      </div>
    </div>
    <div class="form-group">
      <div style="display:flex;justify-content:space-between;align-items:center">
        <label class="form-label">* SKILL.md 内容（YAML Frontmatter + SOP 工作流）</label>
        <button class="btn-link" id="btn-fill-skill-tpl" style="color:#7c3aed">⚡ 一键填充标准模板</button>
      </div>
      <textarea id="ns-md" class="form-textarea" rows="7" style="font-family:monospace;font-size:12px">${esc(defaultTemplate)}</textarea>
    </div>
    <div id="ns-bpmn-preview" style="background:#f5f3ff;border:1px solid #ddd6fe;border-radius:6px;padding:10px 12px;font-size:11.5px;color:#5b21b6;margin-bottom:14px">
      <strong>✦ 命中 BPMN 2.0 审批流：</strong>${esc(state.skillPreviewWf?.workflow?.name || "平台标准 Skill 安全扫描与发布审批流")}
      <div id="ns-bpmn-branch" style="margin-top:3px;color:#6d28d9">当前路由分支：含 MCP 联动 → 磐舟扫描 → 机构管理员初审 → 技术安全复核 → 自动上架 Skill 广场</div>
    </div>
    <div style="display:flex;justify-content:flex-end;gap:10px">
      <button class="btn btn-secondary" id="ns-cancel">取消</button>
      <button class="btn btn-secondary" id="ns-draft">保存草稿</button>
      <button class="btn btn-violet" id="ns-submit">提交安全扫描并发布</button>
    </div>
  `);

  document.getElementById("ns-cancel").onclick = closeModal;
  document.querySelectorAll(".ns-mcp-chk").forEach((chk) => {
    chk.onchange = () => {
      const cnt = document.querySelectorAll(".ns-mcp-chk:checked").length;
      const br = document.getElementById("ns-bpmn-branch");
      if (br) {
        br.textContent = cnt > 0
          ? `当前路由分支：含 ${cnt} 个 MCP 联动 → 磐舟扫描 → 机构管理员初审 → 技术安全复核 → 自动上架 Skill 广场`
          : "当前路由分支：纯知识 SOP（无 MCP 联动）→ 磐舟扫描 → 机构审核单签 → 自动上架 Skill 广场";
      }
    };
  });
  document.getElementById("btn-fill-skill-tpl").onclick = () => {
    document.getElementById("ns-md").value = defaultTemplate;
    toast("已填充标准 SKILL.md 模板");
  };
  const submit = async (action) => {
    const btnDraft = document.getElementById("ns-draft");
    const btnSub = document.getElementById("ns-submit");
    if (btnDraft) btnDraft.disabled = true;
    if (btnSub) { btnSub.disabled = true; btnSub.textContent = action === "DRAFT" ? "保存中..." : "扫描并提交中..."; }
    try {
      const boundMcps = [...document.querySelectorAll(".ns-mcp-chk:checked")].map((c) => c.value);
      const r = await api("/api/v1/console/skills", {
        method: "POST",
        body: {
          action,
          slug: document.getElementById("ns-slug").value,
          categoryId: document.getElementById("ns-cat").value,
          nameCn: document.getElementById("ns-name").value,
          summary: document.getElementById("ns-summary").value,
          triggerDesc: document.getElementById("ns-trigger").value,
          skillMd: document.getElementById("ns-md").value,
          boundMcps,
        },
      });
      closeModal();
      toast(r.message || "提交成功");
      await navigate("console", "C08");
    } catch (e) {
      toast(`发布失败：${e.message || "请确认后端服务已重启至最新版本 (当前新服务端口 3457)"}`);
      if (btnDraft) btnDraft.disabled = false;
      if (btnSub) { btnSub.disabled = false; btnSub.textContent = "提交安全扫描并发布"; }
    }
  };
  document.getElementById("ns-draft").onclick = () => submit("DRAFT");
  document.getElementById("ns-submit").onclick = () => submit("SUBMIT");
}
