<template>
  <ConsoleShell>
    <!-- 页头 -->
    <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:14px;flex-wrap:wrap;margin-bottom:16px">
      <div>
        <h2 style="font-size:20px;margin:0;color:#0f172a">CLI 工具管理</h2>
        <div style="font-size:12.5px;color:#64748b;margin-top:4px">
          统一纳管企业自研、商业厂商与外部开源 CLI；强制 BPMN 2.0 审批后方可使用，支持多版本更新服务、子命令高危护栏、凭据零落盘及一键转换 Skill / MCP
        </div>
      </div>
      <div style="display:flex;gap:8px;flex-wrap:wrap">
        <button class="btn btn-secondary btn-sm" @click="openIhModal">⚙ ih 启动器分发配置</button>
        <button class="btn btn-outline btn-sm" @click="router.push('/portal/cli')">前往 CLI 广场 ↗</button>
        <button v-if="canManage" class="btn btn-emerald btn-sm" @click="openCreate">+ 新建 CLI</button>
      </div>
    </div>

    <!-- 4 项运营 KPI -->
    <div class="kpi-grid" style="margin-bottom:14px">
      <div class="kpi-card">
        <div style="font-size:12px;color:#64748b">已纳管 CLI 工具</div>
        <div class="kpi-val">{{ counts.ALL || items.length }}</div>
        <div style="font-size:11px;color:#94a3b8">自研 {{ counts.INTERNAL || 0 }} · 商业 {{ counts.VENDOR || 0 }} · 开源 {{ counts.OPENSOURCE || 0 }}</div>
      </div>
      <div class="kpi-card">
        <div style="font-size:12px;color:#64748b">支持双模 / 云端沙箱</div>
        <div class="kpi-val" style="color:#059669">{{ counts.CLOUD_CAPABLE || 0 }}</div>
        <div style="font-size:11px;color:#94a3b8">凭据零落盘 · 参数数组防注入</div>
      </div>
      <div class="kpi-card">
        <div style="font-size:12px;color:#64748b">已生成配套 Skill / 封装 MCP</div>
        <div class="kpi-val" style="color:#6d28d9">{{ counts.LINKED_SKILL || 0 }} / {{ counts.LINKED_MCP || 0 }}</div>
        <div style="font-size:11px;color:#94a3b8">自动联动广场与接入客户端</div>
      </div>
      <div class="kpi-card">
        <div style="font-size:12px;color:#64748b">护栏拦截 / HITL 放行</div>
        <div class="kpi-val" style="color:#d97706">{{ counts.BLOCKED_AUDITS || 0 }} / {{ counts.HITL_AUDITS || 0 }}</div>
        <div style="font-size:11px;color:#94a3b8">全链路脱敏入库审计中心</div>
      </div>
    </div>

    <!-- 筛选条 -->
    <div class="card" style="padding:11px 14px;margin-bottom:14px;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap">
      <div class="pill-group">
        <button class="pill" :class="{ 'active-emerald': originFilter === 'ALL' }" @click="originFilter = 'ALL'">全部 CLI ({{ counts.ALL || items.length }})</button>
        <button class="pill" :class="{ 'active-emerald': originFilter === 'INTERNAL' }" @click="originFilter = 'INTERNAL'">企业自研 ({{ counts.INTERNAL || 0 }})</button>
        <button class="pill" :class="{ 'active-emerald': originFilter === 'VENDOR' }" @click="originFilter = 'VENDOR'">商业厂商 ({{ counts.VENDOR || 0 }})</button>
        <button class="pill" :class="{ 'active-emerald': originFilter === 'OPENSOURCE' }" @click="originFilter = 'OPENSOURCE'">开源生态 ({{ counts.OPENSOURCE || 0 }})</button>
        <button class="pill" :class="{ 'active-emerald': originFilter === 'CLOUD' }" @click="originFilter = 'CLOUD'">支持云端沙箱 ({{ counts.CLOUD_CAPABLE || 0 }})</button>
      </div>
      <input v-model="keyword" class="form-input" style="width:220px;height:32px;padding:4px 10px;font-size:12.5px" placeholder="搜索 CLI 名称或命令..." />
    </div>

    <!-- CLI 主表 -->
    <div class="card" style="overflow-x:auto">
      <table class="data-table">
        <thead>
          <tr>
            <th>CLI 名称与命令</th>
            <th>来源类型</th>
            <th>执行模式</th>
            <th>子命令与护栏</th>
            <th>协同资产</th>
            <th>版本状态（BPMN 审批）</th>
            <th>状态</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="c in pager.pagedItems.value" :key="c.cliCode">
            <td>
              <strong>{{ c.nameCn }}</strong>
              <div style="font-size:11px;color:#64748b">
                <code>{{ c.commandName }}</code> · {{ installTypeLabel(c.installType) }}
              </div>
            </td>
            <td style="white-space:nowrap">
              <span class="badge" :class="originBadgeClass(c.sourceOrigin)">{{ originLabel(c.sourceOrigin) }}</span>
            </td>
            <td style="white-space:nowrap">
              <span class="badge badge-emerald">{{ execModeLabel(c.execMode) }}</span>
            </td>
            <td style="white-space:nowrap;font-size:12px">
              {{ c.commandCount || 0 }} 条 · {{ c.highRiskCount || 0 }}高危 / {{ c.deniedCount || 0 }}禁
            </td>
            <td style="white-space:nowrap">
              <div style="display:flex;gap:4px">
                <span v-if="c.linkedSkillCode" class="badge badge-violet">Skill</span>
                <span v-if="c.linkedMcpCode" class="badge badge-blue">MCP</span>
                <span v-if="!c.linkedSkillCode && !c.linkedMcpCode" style="color:#94a3b8;font-size:12px">—</span>
              </div>
            </td>
            <td>
              <div style="display:flex;gap:4px;flex-wrap:wrap;align-items:center">
                <span v-if="c.activeVersion" class="badge badge-green">运行中 {{ c.activeVersion }}</span>
                <span v-if="c.draftVersion" class="badge" :class="c.draftStatus === 'PUBLISHING' ? 'badge-violet' : 'badge-amber'">
                  {{ c.draftStatus === 'PUBLISHING' ? '审批中' : '设计中' }} {{ c.draftVersion }}
                </span>
                <span v-if="(c.historyCount || 0) > 0" class="badge badge-gray">历史 ({{ c.historyCount }})</span>
              </div>
            </td>
            <td style="white-space:nowrap">
              <span v-if="c.status === 'PUBLISHING'" class="badge badge-amber">BPMN 审批中</span>
              <span v-else-if="c.status === 'DRAFT'" class="badge badge-gray">草稿（不可用）</span>
              <span v-else class="badge" :class="c.marketStatus === 'LISTED' ? 'badge-green' : 'badge-gray'">
                {{ c.marketStatus === 'LISTED' ? '已上架' : '已下架' }}
              </span>
            </td>
            <td style="white-space:nowrap">
              <div style="display:flex;gap:8px;flex-wrap:wrap">
                <button class="btn-link" @click="openDrawer(c, 'policies')">护栏与协同</button>
                <button class="btn-link" @click="openDrawer(c, 'credentials')">凭据托管</button>
                <template v-if="canManage && c.status === 'DRAFT'">
                  <button class="btn-link" style="color:#d97706;font-weight:600" @click="actCli(c, 'publish')">提交审批</button>
                </template>
                <template v-else-if="c.status === 'PUBLISHING'">
                  <button class="btn-link" style="color:#b45309" @click="router.push('/portal/process-center')">去审批</button>
                </template>
                <template v-else-if="canManage">
                  <button class="btn-link" :class="c.marketStatus === 'LISTED' ? 'danger' : ''" @click="actCli(c, c.marketStatus === 'LISTED' ? 'unlist' : 'list')">
                    {{ c.marketStatus === 'LISTED' ? '下架' : '上架' }}
                  </button>
                </template>
                <button class="btn-link" style="color:#059669;font-weight:600" @click="router.push(`/console/versions/CLI/${c.cliCode}`)">版本与更新 →</button>
                <button
                  class="btn-link"
                  :style="{ color: evalBadges[c.cliCode]?.gateDecision === 'BLOCK' ? '#dc2626' : '#2563eb', fontWeight: 600 }"
                  @click="goEval('CLI', c.cliCode, c.nameCn)"
                >
                  {{ evalBadges[c.cliCode]?.latestScore != null ? `评测 ${evalBadges[c.cliCode].latestScore}` : '去评测' }}
                </button>
                <button v-if="canManage" class="btn-link danger" @click="removeCli(c)">删除</button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
      <PaginationBar v-model:page="pager.page.value" v-model:page-size="pager.pageSize.value" :total="pager.total.value" :page-sizes="pager.pageSizes" />
    </div>

    <!-- 新建 CLI 弹窗（4 态动态联动表单） -->
    <div v-if="showCreate" class="backdrop" @click.self="showCreate = false">
      <div class="modal c11-create-modal">
        <div class="c11-modal-header">
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
            <h3 style="margin:0;font-size:16px">新建 CLI</h3>
            <span class="badge badge-amber">须经 BPMN 2.0 审批后方可使用</span>
          </div>
          <button class="btn-link" style="font-size:16px;color:#64748b" @click="showCreate = false">✕</button>
        </div>

        <div class="c11-modal-body">
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px;margin-bottom:12px">
            <div class="form-group" style="margin:0">
              <label class="form-label">* CLI 中文名称</label>
              <input v-model="createForm.nameCn" class="form-input" placeholder="如：企业工单运维 CLI" />
            </div>
            <div class="form-group" style="margin:0">
              <label class="form-label">* 命令名（小写字母/数字/连字符）</label>
              <input v-model="createForm.commandName" class="form-input" style="font-family:ui-monospace,SFMono-Regular,Menlo,monospace" placeholder="如：ticket-cli" />
            </div>
          </div>

          <CliDynamicFormFields
            :model-value="createForm"
            :command-name="createForm.commandName"
            :version="createForm.version"
          />

          <div style="display:grid;grid-template-columns:1fr 1fr 1fr;gap:10px;margin-bottom:12px">
            <div class="form-group" style="margin:0">
              <label class="form-label">* 初始版本号</label>
              <input v-model="createForm.version" class="form-input" placeholder="v1.0.0" />
            </div>
            <div class="form-group" style="margin:0">
              <label class="form-label">最低兼容版本（可选）</label>
              <input v-model="createForm.minSupportedVersion" class="form-input" placeholder="v1.0.0" />
            </div>
            <div class="form-group" style="margin:0">
              <label class="form-label">默认更新策略</label>
              <select v-model="createForm.upgradePolicy" class="form-select">
                <option value="RECOMMENDED">推荐更新</option>
                <option value="OPTIONAL">常规可选</option>
                <option value="FORCE">安全强制升级</option>
              </select>
            </div>
          </div>

          <div class="form-group" style="margin:0">
            <label class="form-label">能力简介</label>
            <textarea v-model="createForm.summary" class="form-textarea" rows="2" placeholder="简述 CLI 的适用业务场景与安全边界..."></textarea>
          </div>
        </div>

        <div class="c11-modal-footer">
          <span style="font-size:11.5px;color:#64748b">保存后可在「护栏与协同」中解析子命令、托管零落盘凭据并一键转 Skill / MCP</span>
          <div style="display:flex;gap:8px;flex-shrink:0">
            <button class="btn btn-secondary btn-sm" @click="showCreate = false">取消</button>
            <button class="btn btn-outline btn-sm" @click="submitCreate(true)">保存为草稿</button>
            <button class="btn btn-emerald btn-sm" @click="submitCreate(false)">提交 BPMN 2.0 审批发布</button>
          </div>
        </div>
      </div>
    </div>

    <!-- ih 启动器分发配置弹窗 -->
    <div v-if="showIhModal" class="backdrop" @click.self="showIhModal = false">
      <div class="modal" style="max-width:640px">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px">
          <h3 style="margin:0">⚙ 智枢受控启动器 (<code>ih</code>) 与更新服务分发</h3>
          <button class="btn-link" @click="showIhModal = false">✕ 关闭</button>
        </div>
        <p style="font-size:12.5px;color:#475569;margin-bottom:10px">
          员工本机只需配置个人 PAT（<code>IH_PAT=ih_pat_***</code>），安装 <code>ih</code> 后即可统一安装、零落盘调用和一键更新所有已通过 BPMN 2.0 审批的平台 CLI。
        </p>
        <pre class="code-block" style="margin-bottom:10px"># 安装智枢 ih 受控启动器
curl -fsSL -H "Authorization: Bearer $IH_PAT" "{{ origin }}/api/v1/cli/ih-wrapper/script" -o ~/.local/bin/ih && chmod +x ~/.local/bin/ih

# 安装或将本地老版本升级至平台最新已审批版本
ih cli install crm-cli
ih cli upgrade crm-cli

# 本地老版本检测更新 API
curl -H "Authorization: Bearer $IH_PAT" "{{ origin }}/api/v1/cli/updates/check?cmd=crm-cli&currentVersion=v2.3.0"</pre>
        <div style="display:flex;justify-content:flex-end;gap:8px">
          <button class="btn btn-secondary btn-sm" @click="showIhModal = false">关闭</button>
        </div>
      </div>
    </div>

    <!-- 右侧 690px 4-Tab 治理与协同抽屉 -->
    <div v-if="drawer.open && drawer.cli" class="c11-backdrop" @click.self="drawer.open = false">
      <div class="c11-drawer">
        <div class="c11-drawer-header">
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
            <h3 style="margin:0;font-size:16px">配置 CLI 治理与协同 · <code>{{ drawer.cli.commandName }}</code></h3>
            <span class="badge badge-emerald">{{ drawer.cli.activeVersion || drawer.cli.version }}</span>
            <span class="badge badge-blue">{{ execModeLabel(drawer.cli.execMode) }}</span>
          </div>
          <button class="btn-link" style="font-size:16px;color:#64748b" @click="drawer.open = false">✕</button>
        </div>

        <div class="c11-drawer-tabs">
          <button class="tab-btn" :class="{ active: drawer.tab === 'basic' }" @click="drawer.tab = 'basic'">基本信息与更新策略</button>
          <button class="tab-btn" :class="{ active: drawer.tab === 'policies' }" @click="drawer.tab = 'policies'">子命令护栏与转换 ({{ drawerPolicies.length }})</button>
          <button class="tab-btn" :class="{ active: drawer.tab === 'credentials' }" @click="drawer.tab = 'credentials'">凭据零落盘托管 ({{ drawerCreds.length }})</button>
          <button class="tab-btn" :class="{ active: drawer.tab === 'sandbox' }" @click="drawer.tab = 'sandbox'">双模安全自测</button>
        </div>

        <div class="c11-drawer-body">
          <!-- Tab 1: 基本信息与分发配置（动态联动） -->
          <template v-if="drawer.tab === 'basic'">
            <div class="form-group" style="margin-bottom:12px">
              <label class="form-label">CLI 中文名称</label>
              <input v-model="basicForm.nameCn" class="form-input" />
            </div>
            <CliDynamicFormFields
              :model-value="basicForm"
              :command-name="drawer.cli.commandName"
              :version="drawer.cli.activeVersion || drawer.cli.version"
              :cli-code="drawer.cli.cliCode"
            />
            <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px">
              <div class="form-group"><label class="form-label">最低允许运行版本（低于则强更拦截）</label><input v-model="basicForm.minSupportedVersion" class="form-input" placeholder="如：v2.3.0" /></div>
              <div class="form-group"><label class="form-label">默认更新策略</label>
                <select v-model="basicForm.upgradePolicy" class="form-select">
                  <option value="OPTIONAL">常规可选</option><option value="RECOMMENDED">推荐更新</option><option value="FORCE">安全强制升级</option>
                </select>
              </div>
            </div>
            <div class="form-group"><label class="form-label">能力简介</label><textarea v-model="basicForm.summary" class="form-textarea" rows="3"></textarea></div>
            <button v-if="canManage" class="btn btn-emerald btn-sm" @click="saveBasic">保存基础配置与分发策略</button>
          </template>

          <!-- Tab 2: 子命令护栏 + 双向转换引擎 -->
          <template v-else-if="drawer.tab === 'policies'">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;flex-wrap:wrap;gap:8px">
              <strong style="font-size:13px">1. 子命令护栏策略与 MCP 暴露勾选</strong>
              <div style="display:flex;gap:8px">
                <button v-if="canManage" class="btn btn-outline btn-sm" style="height:28px" @click="showHelpParser = !showHelpParser">⚡ 从 --help 自动解析</button>
                <button v-if="canManage" class="btn btn-secondary btn-sm" style="height:28px" @click="addPolicyRow">+ 手工添加</button>
              </div>
            </div>

            <div v-if="showHelpParser" style="background:#f8fafc;border:1px solid #cbd5e1;border-radius:8px;padding:10px;margin-bottom:10px">
              <textarea v-model="helpInput" class="form-textarea" rows="4" placeholder="粘贴 <cli> --help 输出，例如：&#10;  customer get    查询政企客户基础档案&#10;  order refund    发起订单退费（高危）&#10;  customer purge  清空客户历史数据"></textarea>
              <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:8px">
                <button class="btn btn-secondary btn-sm" @click="showHelpParser = false">收起</button>
                <button class="btn btn-emerald btn-sm" @click="runHelpParse">解析并追加至下方列表</button>
              </div>
            </div>

            <div style="border:1px solid #e5e7eb;border-radius:8px;overflow:hidden;margin-bottom:14px">
              <table class="data-table">
                <thead><tr><th>子命令</th><th>风险分级</th><th>禁止参数正则</th><th>暴露MCP</th><th>操作</th></tr></thead>
                <tbody>
                  <tr v-for="(p, idx) in drawerPolicies" :key="idx">
                    <td>
                      <input v-model="p.subcommand" class="form-input" style="padding:4px 7px;font-size:12px;margin-bottom:4px" placeholder="如 customer get" />
                      <input v-model="p.description" class="form-input" style="padding:3px 7px;font-size:11px;color:#475569" placeholder="说明..." />
                    </td>
                    <td>
                      <select v-model="p.riskLevel" class="form-select" style="padding:4px 6px;font-size:11.5px;width:110px">
                        <option value="READ_ONLY">只读放行</option>
                        <option value="WRITE">写操作</option>
                        <option value="HIGH_RISK">高危 HITL</option>
                        <option value="DENIED">红线禁止</option>
                      </select>
                    </td>
                    <td><input v-model="p.deniedArgRegex" class="form-input" style="padding:4px 7px;font-size:11.5px" placeholder="如 --force" /></td>
                    <td style="text-align:center"><input v-model="p.exposeAsMcp" type="checkbox" :disabled="p.riskLevel === 'DENIED'" /></td>
                    <td><button class="btn-link danger" @click="drawerPolicies.splice(idx, 1)">删</button></td>
                  </tr>
                </tbody>
              </table>
            </div>

            <div style="display:flex;justify-content:flex-end;margin-bottom:16px">
              <button v-if="canManage" class="btn btn-emerald btn-sm" @click="savePolicies">保存子命令护栏策略</button>
            </div>

            <!-- 双向转化引擎 -->
            <div style="font-size:13px;font-weight:700;margin-bottom:8px">2. 双向协同转化引擎（一键联动 Skill 广场 & MCP 网关）</div>
            <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px">
              <div style="background:#f5f3ff;border:1.5px solid #c4b5fd;border-radius:10px;padding:13px;display:flex;flex-direction:column;gap:8px">
                <div style="display:flex;justify-content:space-between;align-items:center">
                  <strong style="font-size:13px;color:#5b21b6">📘 CLI → 一键生成配套 Skill</strong>
                  <span v-if="drawer.cli.linkedSkillCode" class="badge badge-violet">{{ drawer.cli.linkedSkillCode }}</span>
                </div>
                <div style="font-size:11.5px;color:#4c1d95;line-height:1.5">
                  自动将放行子命令、参数示例、禁用红线及 <code>ih run</code> 规范编译为标准 <code>SKILL.md</code>，同步至 Skill 广场供 WorkBuddy / Cursor 一键安装。
                </div>
                <button v-if="canManage" class="btn btn-violet btn-sm" style="width:100%" @click="generateSkill">✨ 一键生成并同步配套 Skill →</button>
              </div>

              <div style="background:#eff6ff;border:1.5px solid #93c5fd;border-radius:10px;padding:13px;display:flex;flex-direction:column;gap:8px">
                <div style="display:flex;justify-content:space-between;align-items:center">
                  <strong style="font-size:13px;color:#1e40af">⚡ CLI → 一键封装 MCP 服务</strong>
                  <span v-if="drawer.cli.linkedMcpCode" class="badge badge-blue">{{ drawer.cli.linkedMcpCode }}</span>
                </div>
                <div style="font-size:11.5px;color:#1e3a8a;line-height:1.5">
                  将上方勾选「暴露 MCP」的 {{ drawerPolicies.filter(x => x.exposeAsMcp && x.riskLevel !== 'DENIED').length }} 条子命令映射为标准 Streamable HTTP MCP Tool（高危继承 HITL）。
                </div>
                <button v-if="canManage" class="btn btn-primary btn-sm" style="width:100%" @click="wrapMcp">⚡ 一键封装为 MCP 服务 →</button>
              </div>
            </div>
          </template>

          <!-- Tab 3: 凭据零落盘托管 -->
          <template v-else-if="drawer.tab === 'credentials'">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px">
              <strong style="font-size:13px">AES-256 凭据零落盘注入模板（子进程内存瞬时注入，员工离职即失效）</strong>
              <button v-if="canManage" class="btn btn-secondary btn-sm" style="height:28px" @click="addCredRow">+ 新增环境变量</button>
            </div>
            <div v-for="(cb, idx) in drawerCreds" :key="idx" style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;padding:12px;margin-bottom:10px">
              <div style="display:grid;grid-template-columns:1.2fr 1fr 80px auto;gap:8px;align-items:end;margin-bottom:8px">
                <div class="form-group" style="margin:0"><label class="form-label">环境变量名</label><input v-model="cb.envVarName" class="form-input" placeholder="CRM_API_TOKEN" /></div>
                <div class="form-group" style="margin:0"><label class="form-label">凭据来源</label>
                  <select v-model="cb.credSource" class="form-select">
                    <option value="PLATFORM_VAULT">平台 AES-256 托管密钥</option>
                    <option value="USER_PAT_OBO">员工个人 PAT 动态 OBO</option>
                  </select>
                </div>
                <div class="form-group" style="margin:0"><label class="form-label">TTL(秒)</label><input v-model.number="cb.ticketTtlSec" type="number" class="form-input" /></div>
                <button class="btn-link danger" @click="drawerCreds.splice(idx, 1)">删</button>
              </div>
              <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">
                <div v-if="cb.credSource === 'PLATFORM_VAULT'" class="form-group" style="margin:0">
                  <label class="form-label">托管密钥明文（留空则保留已加密密文）</label>
                  <input v-model="cb.secretValue" type="password" class="form-input" :placeholder="cb.hasSecret ? '已 AES-256 加密托管（留空不变）' : '输入需加密托管的密钥'" />
                </div>
                <div class="form-group" style="margin:0">
                  <label class="form-label">用途说明</label>
                  <input v-model="cb.description" class="form-input" placeholder="如：仅内存瞬时注入，审计自动脱敏" />
                </div>
              </div>
            </div>
            <button v-if="canManage" class="btn btn-emerald btn-sm" @click="saveCredentials">保存并 AES-256 加密托管</button>
          </template>

          <!-- Tab 4: 双模安全自测（含票据签发 & 强更拦截测试） -->
          <template v-else>
            <div style="font-size:12.5px;color:#475569;margin-bottom:10px">
              实时测试本 CLI 的 <strong>BPMN 审批门槛</strong>、<strong>老版本强更拦截</strong>、<strong>Shell 防注入</strong> 与 <strong>高危 HITL 护栏</strong>：
            </div>
            <div style="display:grid;grid-template-columns:1fr 1fr 120px;gap:8px;margin-bottom:10px">
              <div class="form-group" style="margin:0"><label class="form-label">子命令</label><input v-model="testForm.subcommand" class="form-input" placeholder="customer get" /></div>
              <div class="form-group" style="margin:0"><label class="form-label">参数</label><input v-model="testForm.argsText" class="form-input" placeholder="--phone 13800138000" /></div>
              <div class="form-group" style="margin:0"><label class="form-label">模拟本地版本</label><input v-model="testForm.cliVer" class="form-input" placeholder="v2.4.0" /></div>
            </div>
            <div style="display:flex;gap:8px;margin-bottom:12px">
              <button class="btn btn-outline btn-sm" @click="testTicket">测试 ih 零落盘票据签发</button>
              <button class="btn btn-emerald btn-sm" @click="testSandbox">测试云端安全沙箱执行</button>
            </div>
            <pre v-if="testOutput" class="code-block" style="max-height:280px;overflow:auto">{{ testOutput }}</pre>
          </template>
        </div>

        <div class="c11-drawer-footer">
          <span style="font-size:12px;color:#64748b">所有策略与凭据变更自动写入系统审计日志</span>
          <button class="btn btn-secondary btn-sm" @click="drawer.open = false">关闭</button>
        </div>
      </div>
    </div>
  </ConsoleShell>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted } from "vue";
import { useRouter } from "vue-router";
import ConsoleShell from "../components/ConsoleShell.vue";
import PaginationBar from "../components/PaginationBar.vue";
import CliDynamicFormFields from "../components/CliDynamicFormFields.vue";
import { usePagination } from "../composables/usePagination.js";
import { api, toast } from "../api.js";

function makeDefaultDynamicState() {
  return {
    originMeta: {
      ownerTeam: "信息技术中心",
      repoUrl: "",
      vendorName: "",
      officialDocUrl: "",
      licenseNo: "",
      ossLicense: "MIT",
    },
    distribution: {
      artifacts: {
        "darwin-arm64": { enabled: true, url: "", sha256: "" },
        "linux-x64": { enabled: true, url: "", sha256: "" },
        "windows-x64": { enabled: false, url: "", sha256: "" },
      },
      mirrorManager: "HOMEBREW",
      mirrorUrl: "",
      packageName: "",
      officialDownloadUrl: "",
      installCmdTemplate: "",
      officialSha256: "",
    },
    sandboxConfig: {
      image: "",
      entrypoint: "",
      quota: "0.5C / 512MB",
      timeoutSec: 30,
      networkMode: "ALLOWLIST_INTERNAL",
      hybridProfile: "0.5C/512MB · 30s · 仅白名单内网",
    },
  };
}

function hydrateDynamicState(cli) {
  const def = makeDefaultDynamicState();
  const m = cli?.installMatrix && typeof cli.installMatrix === "object" ? cli.installMatrix : {};
  if (m.originMeta && typeof m.originMeta === "object") {
    Object.assign(def.originMeta, m.originMeta);
  } else if (cli?.orgName) {
    def.originMeta.ownerTeam = cli.orgName;
  }
  if (m.distribution && typeof m.distribution === "object") {
    const d = m.distribution;
    def.distribution.mirrorManager = d.mirrorManager || def.distribution.mirrorManager;
    def.distribution.mirrorUrl = d.mirrorUrl || "";
    def.distribution.packageName = d.packageName || "";
    def.distribution.officialDownloadUrl = d.officialDownloadUrl || "";
    def.distribution.installCmdTemplate = d.installCmdTemplate || "";
    def.distribution.officialSha256 = d.officialSha256 || "";
    if (d.artifacts && typeof d.artifacts === "object") {
      for (const k of ["darwin-arm64", "linux-x64", "windows-x64"]) {
        if (d.artifacts[k]) def.distribution.artifacts[k] = { ...def.distribution.artifacts[k], ...d.artifacts[k] };
      }
    }
  } else {
    for (const k of ["darwin-arm64", "linux-x64", "windows-x64"]) {
      if (m[k] && typeof m[k] === "object") {
        def.distribution.artifacts[k] = {
          enabled: true,
          url: m[k].url || "",
          sha256: m[k].sha256 || "",
        };
      }
    }
  }
  if (m.sandboxConfig && typeof m.sandboxConfig === "object") {
    Object.assign(def.sandboxConfig, m.sandboxConfig);
  }
  return def;
}

function buildInstallMatrixPayload(form, cmdRaw, verRaw) {
  const cmd = (cmdRaw || "cli").trim().toLowerCase();
  const ver = (verRaw || "v1.0.0").trim().startsWith("v") ? (verRaw || "v1.0.0").trim() : "v" + (verRaw || "1.0.0").trim();
  const matrix = {
    originMeta: { ...form.originMeta },
    distribution: {
      ...form.distribution,
      artifacts: {
        "darwin-arm64": { ...form.distribution.artifacts["darwin-arm64"] },
        "linux-x64": { ...form.distribution.artifacts["linux-x64"] },
        "windows-x64": { ...form.distribution.artifacts["windows-x64"] },
      },
    },
    sandboxConfig: { ...form.sandboxConfig },
  };
  if (form.installType === "ARTIFACT") {
    for (const k of ["darwin-arm64", "linux-x64", "windows-x64"]) {
      const a = form.distribution.artifacts[k];
      if (a?.enabled) {
        matrix[k] = {
          cmd: `ih cli install ${cmd}@${ver}`,
          native: a.url ? `curl -fsSL ${a.url} | tar -xz` : `ih cli install ${cmd}@${ver}`,
          url: a.url || "",
          sha256: a.sha256 || "",
        };
      }
    }
  } else if (form.installType === "PACKAGE_MIRROR") {
    const pkg = form.distribution.packageName || `corp/${cmd}`;
    const reg = form.distribution.mirrorUrl || "https://mirror.corp.internal";
    const nativeCmd = form.distribution.mirrorManager === "NPM"
      ? `npm i -g ${pkg}@${ver.replace(/^v/, "")} --registry=${reg}`
      : form.distribution.mirrorManager === "PYPI"
        ? `uv tool install ${pkg}==${ver.replace(/^v/, "")} --index-url ${reg}`
        : `brew tap corp/tap ${reg} && brew install ${pkg}`;
    matrix["darwin-arm64"] = { cmd: `ih cli install ${cmd}@${ver}`, native: nativeCmd, mirrorUrl: reg };
    matrix["linux-x64"] = { cmd: `ih cli install ${cmd}@${ver}`, native: nativeCmd, mirrorUrl: reg };
  } else if (form.installType === "VENDOR_OFFICIAL") {
    const nativeCmd = form.distribution.installCmdTemplate || `brew install ${cmd}`;
    const sha = form.distribution.officialSha256 || "";
    matrix["darwin-arm64"] = { cmd: `ih cli install ${cmd}@${ver}`, native: nativeCmd, url: form.distribution.officialDownloadUrl || "", sha256: sha };
    matrix["linux-x64"] = { cmd: `ih cli install ${cmd}@${ver}`, native: nativeCmd, url: form.distribution.officialDownloadUrl || "", sha256: sha };
  }
  return matrix;
}

function validateDynamicForm(form, strict) {
  if (!strict) return null;
  if (form.sourceOrigin === "VENDOR" && !form.originMeta.vendorName.trim()) {
    return "商业厂商类型请填写厂商名称";
  }
  if (form.sourceOrigin === "OPENSOURCE" && !form.originMeta.repoUrl.trim()) {
    return "开源生态类型请填写开源仓库地址";
  }
  if (form.installType === "PACKAGE_MIRROR" && (!form.distribution.mirrorUrl.trim() || !form.distribution.packageName.trim())) {
    return "私服包管理器镜像模式请填写企业私服镜像源地址与私服包名";
  }
  if (form.installType === "VENDOR_OFFICIAL" && (!form.distribution.officialDownloadUrl.trim() || !form.distribution.officialSha256.trim())) {
    return "商业/官方校验源模式请填写官方下载源 URL 与防篡改 SHA-256 / GPG 指纹";
  }
  if ((form.installType === "CLOUD_IMAGE" || form.execMode === "CLOUD_SANDBOX") && !form.sandboxConfig.image.trim()) {
    return "仅云端沙箱模式请填写沙箱容器镜像地址";
  }
  return null;
}

const router = useRouter();
const origin = typeof window !== "undefined" ? window.location.origin : "http://127.0.0.1:8080";
const items = ref([]);
const evalBadges = ref({});
function goEval(assetType, assetCode, assetName) {
  const b = evalBadges.value[assetCode];
  if (b?.suiteId) router.push({ path: "/console/c16", query: { suiteId: b.suiteId } });
  else router.push({ path: "/console/c16", query: { assetType, assetCode, assetName: assetName || "" } });
}
const counts = ref({});
const canManage = ref(true);
const originFilter = ref("ALL");
const keyword = ref("");
const showCreate = ref(false);
const showIhModal = ref(false);
const showHelpParser = ref(false);
const helpInput = ref("");

const createForm = reactive({
  nameCn: "",
  commandName: "",
  sourceOrigin: "INTERNAL",
  installType: "ARTIFACT",
  execMode: "HYBRID",
  version: "v1.0.0",
  minSupportedVersion: "v1.0.0",
  upgradePolicy: "RECOMMENDED",
  summary: "",
  ...makeDefaultDynamicState(),
});

const drawer = reactive({ open: false, tab: "policies", cli: null });
const basicForm = reactive({
  nameCn: "",
  sourceOrigin: "INTERNAL",
  installType: "ARTIFACT",
  execMode: "HYBRID",
  minSupportedVersion: "",
  upgradePolicy: "RECOMMENDED",
  summary: "",
  ...makeDefaultDynamicState(),
});
const drawerPolicies = ref([]);
const drawerCreds = ref([]);
const testForm = reactive({ subcommand: "", argsText: "", cliVer: "" });
const testOutput = ref("");

const filteredItems = computed(() => {
  const kw = keyword.value.trim().toLowerCase();
  return items.value.filter((c) => {
    if (originFilter.value === "CLOUD" && c.execMode === "LOCAL_WRAPPER") return false;
    if (!["ALL", "CLOUD"].includes(originFilter.value) && c.sourceOrigin !== originFilter.value) return false;
    if (!kw) return true;
    return String(c.nameCn || "").toLowerCase().includes(kw) || String(c.commandName || "").toLowerCase().includes(kw);
  });
});

const pager = usePagination(filteredItems, { pageSize: 10 });
watch([originFilter, keyword], () => pager.resetPage());

function originLabel(o) { return o === "INTERNAL" ? "企业自研" : (o === "VENDOR" ? "商业厂商" : "开源生态"); }
function originBadgeClass(o) { return o === "INTERNAL" ? "badge-blue" : (o === "VENDOR" ? "badge-amber" : "badge-gray"); }
function execModeLabel(m) { return m === "HYBRID" ? "双模 (本地+云端)" : (m === "CLOUD_SANDBOX" ? "云端沙箱托管" : "本地受控 (ih)"); }
function installTypeLabel(t) {
  if (t === "ARTIFACT") return "二进制托管";
  if (t === "PACKAGE_MIRROR") return "私服镜像源";
  if (t === "CLOUD_IMAGE") return "云端沙箱镜像";
  return "官方校验源";
}

async function load() {
  const [r, eRes] = await Promise.all([
    api("/api/v1/console/clis"),
    api("/api/v1/eval/asset-badges?assetType=CLI").catch(() => ({ items: {} })),
  ]);
  items.value = r.items || [];
  counts.value = r.counts || {};
  canManage.value = r.canManage !== false;
  evalBadges.value = eRes.items || {};
  if (drawer.open && drawer.cli) {
    const updated = items.value.find((x) => x.cliCode === drawer.cli.cliCode);
    if (updated) syncDrawerFromCli(updated);
  }
}

function openCreate() {
  Object.assign(createForm, {
    nameCn: "",
    commandName: "",
    sourceOrigin: "INTERNAL",
    installType: "ARTIFACT",
    execMode: "HYBRID",
    version: "v1.0.0",
    minSupportedVersion: "v1.0.0",
    upgradePolicy: "RECOMMENDED",
    summary: "",
    ...makeDefaultDynamicState(),
  });
  showCreate.value = true;
}

function openIhModal() { showIhModal.value = true; }

async function submitCreate(saveAsDraft) {
  if (!createForm.nameCn.trim() || !createForm.commandName.trim()) {
    toast("请填写 CLI 中文名称和命令名");
    return;
  }
  const err = validateDynamicForm(createForm, !saveAsDraft);
  if (err) {
    toast(err);
    return;
  }
  try {
    const installMatrix = buildInstallMatrixPayload(createForm, createForm.commandName, createForm.version);
    const payload = {
      nameCn: createForm.nameCn,
      commandName: createForm.commandName,
      orgName: createForm.sourceOrigin === "INTERNAL" ? createForm.originMeta.ownerTeam : "",
      sourceOrigin: createForm.sourceOrigin,
      installType: createForm.installType,
      execMode: createForm.execMode,
      version: createForm.version,
      minSupportedVersion: createForm.minSupportedVersion,
      upgradePolicy: createForm.upgradePolicy,
      summary: createForm.summary,
      installMatrix,
      saveAsDraft,
    };
    const r = await api("/api/v1/console/clis", { method: "POST", body: payload });
    toast("✓ " + r.message);
    showCreate.value = false;
    await load();
  } catch (e) { toast(e.message); }
}

async function actCli(c, action) {
  try {
    const r = await api(`/api/v1/console/clis/${c.cliCode}/${action}`, { method: "POST" });
    toast("✓ " + r.message);
    await load();
  } catch (e) { toast(e.message); }
}

async function removeCli(c) {
  if (!window.confirm(`确认删除 CLI「${c.nameCn}」(${c.commandName})？`)) return;
  try {
    const r = await api(`/api/v1/console/clis/${c.cliCode}`, { method: "DELETE" });
    toast("✓ " + r.message);
    await load();
  } catch (e) { toast(e.message); }
}

function syncDrawerFromCli(c) {
  drawer.cli = c;
  Object.assign(basicForm, {
    nameCn: c.nameCn || "",
    sourceOrigin: c.sourceOrigin || "INTERNAL",
    installType: c.execMode === "CLOUD_SANDBOX" ? "CLOUD_IMAGE" : (c.installType || "ARTIFACT"),
    execMode: c.execMode || "HYBRID",
    minSupportedVersion: c.minSupportedVersion || "",
    upgradePolicy: c.upgradePolicy || "RECOMMENDED",
    summary: c.summary || "",
    ...hydrateDynamicState(c),
  });
  drawerPolicies.value = (c.policies || []).map((p) => ({ ...p }));
  drawerCreds.value = (c.credentials || []).map((cb) => ({ ...cb, secretValue: "" }));
  testForm.subcommand = drawerPolicies.value[0]?.subcommand || "status";
  testForm.cliVer = c.activeVersion || c.version || "v1.0.0";
}

function openDrawer(c, tab = "policies") {
  syncDrawerFromCli(c);
  drawer.tab = tab;
  testOutput.value = "";
  showHelpParser.value = false;
  drawer.open = true;
}

function addPolicyRow() {
  drawerPolicies.value.push({ subcommand: "", description: "", riskLevel: "READ_ONLY", deniedArgRegex: "", exposeAsMcp: true, mcpToolName: "" });
}

function addCredRow() {
  drawerCreds.value.push({ envVarName: "", credSource: "PLATFORM_VAULT", secretValue: "", ticketTtlSec: 60, description: "", hasSecret: false });
}

async function runHelpParse() {
  if (!helpInput.value.trim()) { toast("请先粘贴 --help 文本"); return; }
  const r = await api("/api/v1/console/clis/parse-help", {
    method: "POST",
    body: { commandName: drawer.cli.commandName, helpText: helpInput.value },
  });
  if (r.policies?.length) {
    drawerPolicies.value.push(...r.policies);
    showHelpParser.value = false;
    helpInput.value = "";
  }
  toast("✓ " + r.message);
}

async function saveBasic() {
  try {
    const installMatrix = buildInstallMatrixPayload(basicForm, drawer.cli.commandName, drawer.cli.activeVersion || drawer.cli.version);
    const payload = {
      nameCn: basicForm.nameCn,
      sourceOrigin: basicForm.sourceOrigin,
      installType: basicForm.installType,
      execMode: basicForm.execMode,
      minSupportedVersion: basicForm.minSupportedVersion,
      upgradePolicy: basicForm.upgradePolicy,
      summary: basicForm.summary,
      installMatrix,
    };
    const r = await api(`/api/v1/console/clis/${drawer.cli.cliCode}`, { method: "PUT", body: payload });
    toast("✓ " + r.message);
    await load();
  } catch (e) { toast(e.message); }
}

async function savePolicies() {
  try {
    const r = await api(`/api/v1/console/clis/${drawer.cli.cliCode}/policies`, { method: "PUT", body: { policies: drawerPolicies.value } });
    toast("✓ " + r.message);
    await load();
  } catch (e) { toast(e.message); }
}

async function saveCredentials() {
  try {
    const r = await api(`/api/v1/console/clis/${drawer.cli.cliCode}/credentials`, { method: "PUT", body: { credentials: drawerCreds.value } });
    toast("✓ " + r.message);
    await load();
  } catch (e) { toast(e.message); }
}

async function generateSkill() {
  try {
    const r = await api(`/api/v1/console/clis/${drawer.cli.cliCode}/generate-skill`, { method: "POST" });
    toast("✓ " + r.message);
    await load();
  } catch (e) { toast(e.message); }
}

async function wrapMcp() {
  try {
    const r = await api(`/api/v1/console/clis/${drawer.cli.cliCode}/wrap-mcp`, { method: "POST" });
    toast("✓ " + r.message);
    await load();
  } catch (e) { toast(e.message); }
}

async function testTicket() {
  try {
    const args = testForm.argsText.trim() ? testForm.argsText.trim().split(/\s+/) : [];
    const r = await api("/api/v1/cli/exec-ticket", {
      method: "POST",
      body: { cliCode: drawer.cli.cliCode, subcommand: testForm.subcommand, args, clientCliVersion: testForm.cliVer, clientHost: "console-self-test" },
    });
    testOutput.value = JSON.stringify(r, null, 2);
  } catch (e) {
    testOutput.value = "⛔ 拦截：" + e.message;
  }
}

async function testSandbox() {
  try {
    const args = testForm.argsText.trim() ? testForm.argsText.trim().split(/\s+/) : [];
    const r = await api("/api/v1/cli/sandbox/run", {
      method: "POST",
      body: { cliCode: drawer.cli.cliCode, subcommand: testForm.subcommand, args, clientHost: "console-self-test" },
    });
    testOutput.value = r.stdout || JSON.stringify(r, null, 2);
  } catch (e) {
    testOutput.value = "⛔ 拦截：" + e.message;
  }
}

onMounted(load);
</script>

<style scoped>
.c11-backdrop {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.45);
  z-index: 180;
  display: flex;
  justify-content: flex-end;
}
.c11-drawer {
  width: min(700px, 100vw);
  height: 100vh;
  background: #ffffff;
  box-shadow: -12px 0 36px rgba(15, 23, 42, 0.22);
  display: flex;
  flex-direction: column;
}
.c11-drawer-header {
  padding: 15px 22px;
  border-bottom: 1px solid #e5e7eb;
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.c11-drawer-tabs {
  padding: 10px 22px 0;
  display: flex;
  gap: 20px;
  border-bottom: 1px solid #e5e7eb;
}
.c11-drawer-body {
  padding: 16px 22px;
  overflow-y: auto;
  flex: 1;
}
.c11-drawer-footer {
  padding: 12px 22px;
  border-top: 1px solid #e5e7eb;
  background: #f8fafc;
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.c11-create-modal {
  max-width: 760px !important;
  width: min(760px, 95vw) !important;
  max-height: 90vh;
  padding: 0 !important;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.c11-modal-header {
  padding: 15px 22px;
  border-bottom: 1px solid #e5e7eb;
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-shrink: 0;
}
.c11-modal-body {
  padding: 16px 22px;
  overflow-y: auto;
  flex: 1;
}
.c11-modal-footer {
  padding: 12px 22px;
  border-top: 1px solid #e5e7eb;
  background: #f8fafc;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  flex-shrink: 0;
}
</style>
