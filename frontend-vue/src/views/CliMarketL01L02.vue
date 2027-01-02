<template>
  <div>
    <!-- 列表视图：CLI 广场 -->
    <template v-if="!activeCli">
      <section class="hero-cli">
        <div style="display:flex;justify-content:center;align-items:center;gap:10px;margin-bottom:8px;flex-wrap:wrap">
          <h1 style="margin:0">{{ t('cliHeroTitle') }}</h1>
          <span class="badge badge-emerald">双模执行 · 零落盘凭据 · BPMN 审批上架</span>
        </div>
        <p>{{ t('cliHeroDesc') }}</p>
        <div class="search-box" style="border-color:#6ee7b7">
          <input v-model="q" placeholder="搜索 CLI 名称、命令名（如 crm-cli / gh / aliyun）或子命令能力..." @keydown.enter="load" />
          <button class="btn btn-emerald" @click="load">检索 CLI</button>
        </div>
      </section>

      <div class="container">
        <div class="market-layout">
          <aside class="card" style="padding:14px">
            <div class="cat-list">
              <button class="cat-item" :class="{ 'active-emerald': catFilter === 'ALL' }" @click="catFilter = 'ALL'">
                <span>全部 CLI 工具</span><span>{{ items.length }}</span>
              </button>
              <button class="cat-item" :class="{ 'active-emerald': catFilter === 'biz' }" @click="catFilter = 'biz'">
                <span>业务系统自研 CLI</span><span>{{ countByCat('biz') }}</span>
              </button>
              <button class="cat-item" :class="{ 'active-emerald': catFilter === 'ops' }" @click="catFilter = 'ops'">
                <span>研发运维与 DevOps</span><span>{{ countByCat('ops') }}</span>
              </button>
              <button class="cat-item" :class="{ 'active-emerald': catFilter === 'cloud' }" @click="catFilter = 'cloud'">
                <span>云厂商与基础设施</span><span>{{ countByCat('cloud') }}</span>
              </button>
              <button class="cat-item" :class="{ 'active-emerald': catFilter === 'office' }" @click="catFilter = 'office'">
                <span>办公协同与 SaaS</span><span>{{ countByCat('office') }}</span>
              </button>
              <button class="cat-item" :class="{ 'active-emerald': catFilter === 'LINKED_SKILL' }" @click="catFilter = 'LINKED_SKILL'">
                <span>已关联配套 Skill</span><span>{{ items.filter(x => x.linkedSkillCode).length }}</span>
              </button>
              <button class="cat-item" :class="{ 'active-emerald': catFilter === 'LINKED_MCP' }" @click="catFilter = 'LINKED_MCP'">
                <span>已封装为 MCP</span><span>{{ items.filter(x => x.linkedMcpCode).length }}</span>
              </button>
            </div>
          </aside>

          <main>
            <div class="filter-bar">
              <div class="pill-group">
                <button class="pill" :class="{ 'active-emerald': originFilter === 'ALL' }" @click="originFilter = 'ALL'">全部来源 ({{ items.length }})</button>
                <button class="pill" :class="{ 'active-emerald': originFilter === 'INTERNAL' }" @click="originFilter = 'INTERNAL'">企业自研 ({{ countByOrigin('INTERNAL') }})</button>
                <button class="pill" :class="{ 'active-emerald': originFilter === 'VENDOR' }" @click="originFilter = 'VENDOR'">商业厂商 ({{ countByOrigin('VENDOR') }})</button>
                <button class="pill" :class="{ 'active-emerald': originFilter === 'OPENSOURCE' }" @click="originFilter = 'OPENSOURCE'">开源生态 ({{ countByOrigin('OPENSOURCE') }})</button>
              </div>
              <div style="display:flex;gap:8px;align-items:center">
                <select v-model="execModeFilter" class="form-select" style="width:170px;padding:5px 10px;font-size:12px">
                  <option value="ALL">执行模式：全部</option>
                  <option value="HYBRID">双模 (本地+云端)</option>
                  <option value="LOCAL_WRAPPER">仅本地受控 (ih)</option>
                  <option value="CLOUD_SANDBOX">仅云端沙箱托管</option>
                </select>
                <button v-if="canManage" class="btn btn-outline btn-sm" @click="router.push('/console/c11')">⚙ 管理 CLI →</button>
              </div>
            </div>

            <div class="card-grid">
              <div v-for="c in pager.pagedItems.value" :key="c.cliCode" class="cli-card" @click="openCli(c.cliCode)">
                <div style="display:flex;gap:12px;align-items:center">
                  <div class="mcp-icon" :style="{ background: c.iconBg, color: c.iconColor }">{{ c.iconText }}</div>
                  <div style="min-width:0">
                    <div style="font-weight:700;font-size:15px;color:#0f172a">{{ c.nameCn }}</div>
                    <div style="font-family:ui-monospace,SFMono-Regular,Menlo,monospace;font-size:11.5px;color:#059669;font-weight:600">
                      {{ c.commandName }} · {{ c.activeVersion || c.version }}
                    </div>
                  </div>
                </div>
                <div class="pill-group" style="gap:5px">
                  <span class="badge" :class="originBadgeClass(c.sourceOrigin)">{{ originLabel(c.sourceOrigin) }}</span>
                  <span class="badge badge-emerald">{{ execModeLabel(c.execMode) }}</span>
                  <span v-if="c.linkedSkillCode" class="badge badge-violet">Skill</span>
                  <span v-if="c.linkedMcpCode" class="badge badge-blue">MCP</span>
                </div>
                <div class="mcp-card-desc">{{ c.summary }}</div>
                <div style="font-size:11px;color:#64748b;display:flex;flex-wrap:wrap;gap:4px 10px">
                  <span>创建人：{{ c.createdBy || '—' }}</span>
                  <span>修改人：{{ c.updatedBy || '—' }}</span>
                  <span>发布：{{ c.publishedAt || '—' }}</span>
                </div>
                <div style="display:flex;justify-content:space-between;align-items:center;font-size:12px;color:#64748b;padding-top:8px;border-top:1px solid #f1f5f9;gap:6px;flex-wrap:wrap">
                  <span>{{ c.commandCount || 0 }} 个子命令 · {{ c.highRiskCount || 0 }} 高危 · ⬇ {{ c.installs || 0 }}</span>
                  <HealthBadgeSparkline v-if="c.healthScore" :score="c.healthScore" />
                  <span style="color:#059669;font-weight:600">查看与接入 →</span>
                </div>
              </div>
            </div>
            <div v-if="!filteredItems.length" class="card" style="text-align:center;color:#94a3b8;padding:36px">
              暂无符合条件的已审批 CLI 工具
            </div>
            <PaginationBar v-model:page="pager.page.value" v-model:page-size="pager.pageSize.value" :total="pager.total.value" :page-sizes="pager.pageSizes" />
          </main>
        </div>
      </div>
    </template>

    <!-- 详情视图：CLI 子命令护栏 + 双模接入与更新服务 -->
    <template v-else>
      <div class="container">
        <div style="font-size:12px;color:#6b7280;margin-bottom:14px">
          <button class="btn-link" @click="activeCli = null">← 返回 CLI 广场</button>
          <span> / {{ originLabel(activeCli.sourceOrigin) }} / <strong>{{ activeCli.nameCn }} ({{ activeCli.commandName }})</strong></span>
        </div>

        <!-- 头部总览卡 -->
        <div class="card" style="margin-bottom:16px;display:flex;justify-content:space-between;align-items:center;gap:14px;flex-wrap:wrap">
          <div style="display:flex;gap:14px;align-items:center">
            <div class="mcp-icon" style="width:52px;height:52px;font-size:22px" :style="{ background: activeCli.iconBg, color: activeCli.iconColor }">
              {{ activeCli.iconText }}
            </div>
            <div>
              <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
                <h2 style="font-size:20px;margin:0">{{ activeCli.nameCn }}</h2>
                <span class="badge badge-emerald">{{ activeCli.activeVersion || activeCli.version }}</span>
                <span class="badge" :class="originBadgeClass(activeCli.sourceOrigin)">{{ originLabel(activeCli.sourceOrigin) }}</span>
                <span class="badge badge-green">✓ 已通过 BPMN 2.0 审批</span>
              </div>
              <div style="font-size:12px;color:#64748b;margin-top:4px">
                命令名：<code>{{ activeCli.commandName }}</code> · {{ activeCli.orgName }} · ⬇ {{ activeCli.installs || 0 }} 次安装 · {{ execModeLabel(activeCli.execMode) }}
              </div>
              <div style="font-size:11.5px;color:#64748b;margin-top:4px;display:flex;flex-wrap:wrap;gap:6px 14px">
                <span>创建人：<strong>{{ activeCli.createdBy || '—' }}</strong></span>
                <span>修改人：<strong>{{ activeCli.updatedBy || '—' }}</strong></span>
                <span>最低兼容版本：<code>{{ activeCli.minSupportedVersion || '无限制' }}</code></span>
                <span>发布时间：<strong style="color:#059669">{{ activeCli.publishedAt || '—' }}</strong></span>
              </div>
            </div>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap">
            <button v-if="activeCli.execMode !== 'LOCAL_WRAPPER'" class="btn btn-outline btn-sm" @click="router.push('/portal/playground')">🧪 去 AI 实验场体验</button>
            <button v-if="activeCli.linkedSkillCode" class="btn btn-violet btn-sm" @click="installLinkedSkill">
              ✨ 一键安装配套 Skill 至 {{ selectedClientName }}
            </button>
          </div>
        </div>

        <AssetHealthReportCard v-if="activeCli.healthScore" :score="activeCli.healthScore" />

        <div class="detail-grid" style="grid-template-columns:1fr 420px">
          <!-- 左侧：协同资产 + 子命令契约 + 安全扫描 -->
          <div style="display:flex;flex-direction:column;gap:14px">
            <!-- 双向协同资产条 -->
            <div class="card" style="padding:12px 16px;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap">
              <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
                <strong style="font-size:12.5px;color:#334155">双向协同资产：</strong>
                <button v-if="activeCli.linkedSkillCode" class="badge badge-violet" style="border:none;cursor:pointer;padding:4px 10px" @click="router.push('/portal/skills')">
                  📘 配套 Skill：{{ activeCli.linkedSkillCode }} →
                </button>
                <span v-else class="badge badge-gray">暂未生成配套 Skill</span>
                <button v-if="activeCli.linkedMcpCode" class="badge badge-blue" style="border:none;cursor:pointer;padding:4px 10px" @click="router.push(`/portal/mcp/${activeCli.linkedMcpCode}`)">
                  ⚡ 已封装 MCP：{{ activeCli.linkedMcpCode }} →
                </button>
                <span v-else class="badge badge-gray">暂未封装 MCP</span>
              </div>
              <span style="font-size:11.5px;color:#059669">零落盘凭据托管 · {{ (activeCli.credentials || []).length }} 项环境变量</span>
            </div>

            <!-- 子命令契约与安全护栏表 -->
            <div class="card" style="padding:16px">
              <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;flex-wrap:wrap;gap:8px">
                <h3 style="font-size:15px;margin:0">子命令契约与安全护栏 ({{ (activeCli.policies || []).length }})</h3>
                <span v-if="activeCli.credentials?.length" class="badge badge-emerald">
                  凭据托管：{{ activeCli.credentials.map(x => x.envVarName).join(' / ') }}（内存瞬时注入）
                </span>
              </div>
              <p style="font-size:12.5px;color:#4b5563;margin-bottom:12px">{{ activeCli.summary }}</p>
              <table class="data-table">
                <thead>
                  <tr>
                    <th>子命令</th>
                    <th>说明与参数防线</th>
                    <th>风险护栏</th>
                    <th>暴露 MCP</th>
                    <th>云端试跑</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="p in activeCli.policies || []" :key="p.id || p.subcommand">
                    <td><code>{{ activeCli.commandName }} {{ p.subcommand }}</code></td>
                    <td>
                      <div style="font-size:12.5px;color:#1f2937">{{ p.description }}</div>
                      <div v-if="p.deniedArgRegex" style="font-size:11px;color:#dc2626;margin-top:2px">拦截参数正则：<code>{{ p.deniedArgRegex }}</code></div>
                    </td>
                    <td>
                      <span class="badge" :class="riskClass(p.riskLevel)">{{ riskLabel(p.riskLevel) }}</span>
                    </td>
                    <td style="white-space:nowrap">
                      <span v-if="p.exposeAsMcp" style="color:#1d4ed8;font-size:12px;font-weight:600">✓ 已暴露</span>
                      <span v-else style="color:#94a3b8;font-size:12px">—</span>
                    </td>
                    <td style="white-space:nowrap">
                      <button
                        v-if="activeCli.execMode !== 'LOCAL_WRAPPER' && p.riskLevel !== 'DENIED'"
                        class="btn-link"
                        style="color:#059669"
                        @click="openSandboxTest(p)"
                      >
                        ▶ 云端试跑
                      </button>
                      <span v-else-if="p.riskLevel === 'DENIED'" style="font-size:11.5px;color:#dc2626">红线拦截</span>
                      <span v-else style="font-size:11.5px;color:#94a3b8">仅本地 ih</span>
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>

            <!-- 供应链安全扫描摘要 -->
            <div class="card" style="padding:12px 16px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px">
              <div style="font-size:12.5px;color:#334155">
                🛡 <strong>供应链与防注入核验</strong>：0 高危 CVE · SHA-256 <code>{{ activeCli.securityScan?.sha256 || '已签名' }}</code> · 强制参数数组执行（严禁 Shell 拼接注入）
              </div>
              <span class="badge badge-green">已签名验证</span>
            </div>
          </div>

          <!-- 右侧：双模安装、老版本升级与目标客户端联动面板 -->
          <aside class="card" style="position:sticky;top:74px;border:1.5px solid #a7f3d0">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px">
              <h3 style="font-size:15px;margin:0">双模安装与平台更新</h3>
              <span class="badge badge-emerald">零落盘凭据</span>
            </div>

            <!-- 本地版本更新提醒卡（若已安装旧版） -->
            <div v-if="activeCli.myInstall?.updateCheck?.hasUpdate" style="padding:10px 12px;border-radius:8px;margin-bottom:10px;font-size:12px"
                 :style="{
                   background: activeCli.myInstall.updateCheck.forceUpgrade ? '#fef2f2' : '#fffbeb',
                   border: activeCli.myInstall.updateCheck.forceUpgrade ? '1px solid #fecaca' : '1px solid #fde68a',
                   color: activeCli.myInstall.updateCheck.forceUpgrade ? '#991b1b' : '#92400e'
                 }">
              <div style="font-weight:700;margin-bottom:4px">
                {{ activeCli.myInstall.updateCheck.forceUpgrade ? '⚠ 安全强制升级提醒' : '🔄 发现平台最新已审批版本' }}
              </div>
              <div>本机已装 <code>{{ activeCli.myInstall.installedVersion }}</code> → 平台最新版 <code>{{ activeCli.myInstall.updateCheck.latestVersion }}</code></div>
              <div style="margin-top:6px;display:flex;gap:6px">
                <button class="btn btn-emerald btn-sm" style="height:26px;font-size:11.5px" @click="copyText(activeCli.myInstall.updateCheck.ihUpgradeCmd, '已复制一键升级命令')">复制升级命令</button>
                <button class="btn btn-outline btn-sm" style="height:26px;font-size:11.5px" @click="markUpgraded">同步为最新版</button>
              </div>
            </div>

            <!-- 4 种接入模式 Tab -->
            <div style="display:grid;grid-template-columns:repeat(4,1fr);gap:4px;margin-bottom:12px;background:#f1f5f9;padding:3px;border-radius:8px">
              <button v-for="tab in accessTabs" :key="tab.id" class="btn btn-sm"
                      style="padding:5px 4px;font-size:11.5px;border:none"
                      :class="accessTab === tab.id ? 'btn-emerald' : 'btn-secondary'"
                      @click="accessTab = tab.id">{{ tab.label }}</button>
            </div>

            <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;margin-bottom:10px">
              <div>
                <label class="form-label" style="font-size:11.5px">操作系统架构</label>
                <select v-model="osArch" class="form-select" style="padding:6px 8px;font-size:12px">
                  <option value="darwin-arm64">macOS (Apple Silicon)</option>
                  <option value="linux-x64">Linux (x86_64)</option>
                  <option value="windows-x64">Windows (x64)</option>
                </select>
              </div>
              <div>
                <label class="form-label" style="font-size:11.5px">目标 Agent 客户端</label>
                <select v-model="selectedClientCode" class="form-select" style="padding:6px 8px;font-size:12px">
                  <option v-for="cl in targetClients" :key="cl.clientCode" :value="cl.clientCode">
                    {{ cl.name }}{{ cl.recommended ? ' · 推荐' : '' }}
                  </option>
                </select>
              </div>
            </div>

            <template v-if="accessTab === 'ih'">
              <div style="font-size:12px;color:#4b5563;margin-bottom:6px">通过受控启动器 <code>ih</code> 安装、运行或升级本地老版本（仅拉取 BPMN 已审批最新版）：</div>
              <pre class="code-block" style="margin-bottom:10px">{{ ihSnippet }}</pre>
              <button class="btn btn-outline btn-sm" style="width:100%;margin-bottom:8px" @click="copyText(ihSnippet, '已复制 ih 安装与升级命令')">📋 复制受控安装与升级命令</button>
            </template>

            <template v-else-if="accessTab === 'native'">
              <div style="font-size:12px;color:#4b5563;margin-bottom:6px">原生包管理器或内网镜像源安装 + 平台一键自升级脚本：</div>
              <pre class="code-block" style="margin-bottom:10px">{{ nativeSnippet }}</pre>
              <button class="btn btn-outline btn-sm" style="width:100%;margin-bottom:8px" @click="copyText(nativeSnippet, '已复制原生安装与更新脚本')">📋 复制原生安装与更新脚本</button>
            </template>

            <template v-else-if="accessTab === 'cloud'">
              <div style="font-size:12px;color:#4b5563;margin-bottom:6px">无需本机安装，直接通过平台云端沙箱 API 或封装 MCP 调用：</div>
              <pre class="code-block" style="margin-bottom:10px">{{ cloudSnippet }}</pre>
              <button class="btn btn-outline btn-sm" style="width:100%;margin-bottom:8px" @click="copyText(cloudSnippet, '已复制云端沙箱调用示例')">📋 复制云端调用命令</button>
            </template>

            <template v-else>
              <div style="font-size:12px;color:#4b5563;margin-bottom:8px">下载已通过 BPMN 2.0 审批且附带 SHA-256 校验头的受控启动包：</div>
              <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;padding:10px;font-size:12px;margin-bottom:10px">
                <div><strong>{{ activeCli.commandName }}-{{ activeCli.activeVersion || activeCli.version }}-{{ osArch }}.sh</strong></div>
                <div style="color:#64748b;margin-top:4px">SHA-256 验签 · 内置 <code>self-update</code> 自动升级入口</div>
              </div>
              <button class="btn btn-outline btn-sm" style="width:100%;margin-bottom:8px" @click="downloadApprovedArtifact">⬇ 下载已审批版本包</button>
            </template>

            <button class="btn btn-emerald btn-sm" style="width:100%;margin-bottom:8px" @click="registerLocalInstall">
              {{ activeCli.myInstall ? `✓ 已登记本机 (${activeCli.myInstall.installedVersion}) · 更新记录` : '登记安装至本机（开启新版本自动提醒）' }}
            </button>
          </aside>
        </div>
      </div>
    </template>

    <!-- 云端沙箱在线试跑弹窗（含高危 HITL 确认） -->
    <div v-if="sandboxModal.open" class="backdrop" @click.self="sandboxModal.open = false">
      <div class="modal" style="max-width:640px">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px">
          <h3 style="margin:0">🧪 云端安全沙箱试跑 · <code>{{ activeCli?.commandName }} {{ sandboxModal.subcommand }}</code></h3>
          <button class="btn-link" @click="sandboxModal.open = false">✕ 关闭</button>
        </div>
        <div class="form-group">
          <label class="form-label">参数列表（空格分隔，参数数组防 Shell 注入执行）</label>
          <input v-model="sandboxModal.argsText" class="form-input" placeholder="如：--phone 13800138000" />
        </div>
        <div v-if="sandboxModal.hitlRequired" class="hitl-card" style="margin-bottom:12px">
          <div><strong>⚠ 高危子命令二次确认（HITL）</strong></div>
          <div style="font-size:12.5px">{{ sandboxModal.message }}</div>
          <div>
            <button class="btn btn-danger btn-sm" @click="runSandbox(true)">确认放行并执行高危命令</button>
          </div>
        </div>
        <div v-if="sandboxModal.output" style="margin-bottom:12px">
          <div style="font-size:12px;color:#64748b;margin-bottom:4px">
            执行结果（TraceID: <code>{{ sandboxModal.traceId }}</code> · 决策: <strong>{{ sandboxModal.decision }}</strong>）
          </div>
          <pre class="code-block" style="max-height:240px;overflow:auto">{{ sandboxModal.output }}</pre>
        </div>
        <div style="display:flex;justify-content:flex-end;gap:8px">
          <button class="btn btn-secondary btn-sm" @click="sandboxModal.open = false">关闭</button>
          <button class="btn btn-emerald btn-sm" :disabled="sandboxModal.running" @click="runSandbox(false)">
            {{ sandboxModal.running ? '沙箱执行中...' : '▶ 执行云端沙箱试跑' }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted } from "vue";
import { useRoute, useRouter } from "vue-router";
import { api, toast } from "../api.js";
import { t } from "../i18n.js";
import PaginationBar from "../components/PaginationBar.vue";
import HealthBadgeSparkline from "../components/HealthBadgeSparkline.vue";
import AssetHealthReportCard from "../components/AssetHealthReportCard.vue";
import { usePagination } from "../composables/usePagination.js";

const route = useRoute();
const router = useRouter();
const items = ref([]);
const canManage = ref(false);
const q = ref("");
const catFilter = ref("ALL");
const originFilter = ref("ALL");
const execModeFilter = ref("ALL");
const activeCli = ref(null);
const accessTab = ref("ih");
const osArch = ref("darwin-arm64");
const targetClients = ref([
  { clientCode: "workbuddy", name: "WorkBuddy", recommended: true },
  { clientCode: "cursor", name: "Cursor" },
]);
const selectedClientCode = ref("workbuddy");

const accessTabs = [
  { id: "ih", label: "ih 启动器" },
  { id: "native", label: "原生包源" },
  { id: "cloud", label: "云端托管" },
  { id: "offline", label: "离线包" },
];

const sandboxModal = reactive({
  open: false,
  subcommand: "",
  argsText: "",
  running: false,
  hitlRequired: false,
  message: "",
  output: "",
  traceId: "",
  decision: "",
});

const selectedClientName = computed(() => {
  const f = targetClients.value.find((c) => c.clientCode === selectedClientCode.value);
  return f ? f.name : "WorkBuddy";
});

const filteredItems = computed(() => {
  return items.value.filter((c) => {
    if (catFilter.value === "LINKED_SKILL" && !c.linkedSkillCode) return false;
    if (catFilter.value === "LINKED_MCP" && !c.linkedMcpCode) return false;
    if (!["ALL", "LINKED_SKILL", "LINKED_MCP"].includes(catFilter.value) && c.categoryId !== catFilter.value) return false;
    if (originFilter.value !== "ALL" && c.sourceOrigin !== originFilter.value) return false;
    if (execModeFilter.value !== "ALL" && c.execMode !== execModeFilter.value) return false;
    return true;
  });
});

const pager = usePagination(filteredItems, { pageSize: 9, pageSizes: [6, 9, 18] });
watch([catFilter, originFilter, execModeFilter], () => pager.resetPage());

function countByCat(id) { return items.value.filter((x) => x.categoryId === id).length; }
function countByOrigin(o) { return items.value.filter((x) => x.sourceOrigin === o).length; }
function originLabel(o) {
  return o === "INTERNAL" ? "企业自研" : (o === "VENDOR" ? "商业厂商" : "开源生态");
}
function originBadgeClass(o) {
  return o === "INTERNAL" ? "badge-blue" : (o === "VENDOR" ? "badge-amber" : "badge-gray");
}
function execModeLabel(m) {
  return m === "HYBRID" ? "双模 (本地+云端)" : (m === "CLOUD_SANDBOX" ? "云端沙箱托管" : "本地受控 (ih)");
}
function riskLabel(r) {
  if (r === "DENIED") return "红线 · 禁止执行";
  if (r === "HIGH_RISK") return "高危 · 需 HITL";
  if (r === "WRITE") return "写操作 · 需授权";
  return "只读 · 直接放行";
}
function riskClass(r) {
  if (r === "DENIED") return "badge-red";
  if (r === "HIGH_RISK") return "badge-amber";
  if (r === "WRITE") return "badge-blue";
  return "badge-green";
}

const ihSnippet = computed(() => {
  if (!activeCli.value) return "";
  const cmd = activeCli.value.commandName;
  const ver = activeCli.value.activeVersion || activeCli.value.version;
  const firstPolicy = (activeCli.value.policies || []).find((p) => p.riskLevel !== "DENIED");
  const sample = firstPolicy?.exampleCmd || `${cmd} --help`;
  return `# 1. 安装或升级本地老版本（仅拉取 BPMN 2.0 已审批最新版）\nih cli install ${cmd}@${ver}  # 老版本一键升级：ih cli upgrade ${cmd}\n# 2. 零落盘执行（网关动态注入短期凭据并记录审计）\nih run ${sample}\n# 3. 安装配套 Skill 到 ${selectedClientName.value}\necp skills add @corp/${cmd}-helper --agent ${selectedClientCode.value}`;
});

const nativeSnippet = computed(() => {
  if (!activeCli.value) return "";
  const cmd = activeCli.value.commandName;
  const origin = window.location.origin;
  const entry = activeCli.value.installMatrix?.[osArch.value];
  const nativeCmd = entry?.native || `brew install ${cmd}`;
  return `# 原生包源安装 (${osArch.value})\n${nativeCmd}\n# 本地老版本直接调取平台最新版本自升级（SHA-256 校验 + 失败自动回滚）\ncurl -fsSL -H "Authorization: Bearer $IH_PAT" "${origin}/api/v1/cli/updates/script/${cmd}" | bash`;
});

const cloudSnippet = computed(() => {
  if (!activeCli.value) return "";
  const firstPolicy = (activeCli.value.policies || []).find((p) => p.riskLevel !== "DENIED");
  const sub = firstPolicy?.subcommand || "status";
  return `curl -X POST "${window.location.origin}/api/v1/cli/sandbox/run" \\\n  -H "Authorization: Bearer $IH_PAT" -H "Content-Type: application/json" \\\n  -d '{"cliCode":"${activeCli.value.cliCode}","subcommand":"${sub}","args":[]}'`;
});

function copyText(txt, msg) {
  navigator.clipboard?.writeText(txt);
  toast("✓ " + msg);
}

async function load() {
  const [r, cl] = await Promise.all([
    api(`/api/v1/market/clis?q=${encodeURIComponent(q.value)}`),
    api("/api/v1/clients?capability=SKILL").catch(() => null),
  ]);
  items.value = r.items || [];
  canManage.value = Boolean(r.canManage);
  if (cl?.items?.length) {
    targetClients.value = cl.items;
    const rec = cl.items.find((x) => x.recommended) || cl.items[0];
    if (rec && !cl.items.some((x) => x.clientCode === selectedClientCode.value)) {
      selectedClientCode.value = rec.clientCode;
    }
  }
  pager.resetPage();
}

async function openCli(code) {
  activeCli.value = await api(`/api/v1/market/clis/${code}`);
}

async function registerLocalInstall() {
  if (!activeCli.value) return;
  const r = await api(`/api/v1/market/clis/${activeCli.value.cliCode}/install`, {
    method: "POST",
    body: { osArch: osArch.value, installMode: accessTab.value === "ih" ? "IH_WRAPPER" : "NATIVE" },
  });
  toast("✓ " + r.message);
  await openCli(activeCli.value.cliCode);
  await load();
}

async function markUpgraded() {
  if (!activeCli.value) return;
  const r = await api(`/api/v1/cli-installs/${activeCli.value.cliCode}/mark-upgraded`, { method: "POST" });
  toast("✓ " + r.message);
  await openCli(activeCli.value.cliCode);
}

async function installLinkedSkill() {
  if (!activeCli.value?.linkedSkillCode) return;
  const r = await api(`/api/v1/market/skills/${activeCli.value.linkedSkillCode}/install`, {
    method: "POST",
    body: { targetAgent: selectedClientName.value, installMode: "GLOBAL" },
  });
  toast("✓ " + r.message);
}

function downloadApprovedArtifact() {
  if (!activeCli.value) return;
  const [os, arch] = osArch.value.split("-");
  const ver = activeCli.value.activeVersion || activeCli.value.version;
  const tok = localStorage.getItem("mcp_vue_token") || "";
  fetch(`/api/v1/cli/updates/download/${activeCli.value.cliCode}/${ver}?os=${os}&arch=${arch || "arm64"}`, {
    headers: { Authorization: `Bearer ${tok}` },
  })
    .then(async (res) => {
      if (!res.ok) throw new Error((await res.json().catch(() => ({}))).message || "下载失败");
      const sha = res.headers.get("X-IntelliHub-SHA256") || "";
      const blob = await res.blob();
      const a = document.createElement("a");
      a.href = URL.createObjectURL(blob);
      a.download = `${activeCli.value.commandName}-${ver}-${osArch.value}.sh`;
      a.click();
      toast(`✓ 已下载已审批制品包（SHA-256: ${sha.slice(0, 12)}...）`);
    })
    .catch((e) => toast(e.message));
}

function openSandboxTest(policy) {
  sandboxModal.open = true;
  sandboxModal.subcommand = policy.subcommand;
  const parts = (policy.exampleCmd || "").replace(activeCli.value.commandName, "").replace(policy.subcommand, "").trim();
  sandboxModal.argsText = parts;
  sandboxModal.hitlRequired = false;
  sandboxModal.message = "";
  sandboxModal.output = "";
  sandboxModal.traceId = "";
  sandboxModal.decision = "";
}

async function runSandbox(hitlConfirmed) {
  sandboxModal.running = true;
  sandboxModal.hitlRequired = false;
  try {
    const args = sandboxModal.argsText.trim() ? sandboxModal.argsText.trim().split(/\s+/) : [];
    const r = await api("/api/v1/cli/sandbox/run", {
      method: "POST",
      body: {
        cliCode: activeCli.value.cliCode,
        subcommand: sandboxModal.subcommand,
        args,
        clientHost: "cli-plaza-sandbox",
        hitlConfirmed,
      },
    });
    sandboxModal.traceId = r.traceId || "";
    sandboxModal.decision = r.decision || "";
    if (r.hitlRequired) {
      sandboxModal.hitlRequired = true;
      sandboxModal.message = r.message;
      sandboxModal.output = "";
    } else {
      sandboxModal.output = r.stdout || JSON.stringify(r, null, 2);
      toast("✓ " + (r.message || "执行完成"));
    }
  } catch (e) {
    sandboxModal.decision = "BLOCKED";
    sandboxModal.output = "⛔ " + e.message;
    toast(e.message);
  } finally {
    sandboxModal.running = false;
  }
}

onMounted(async () => {
  await load();
  const qCode = typeof route.query.code === "string" ? route.query.code.trim() : "";
  if (qCode) {
    try {
      await openCli(qCode);
    } catch {}
  }
});
</script>

<style scoped>
.cli-card {
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 10px;
  padding: 16px;
  display: flex;
  flex-direction: column;
  gap: 9px;
  cursor: pointer;
  transition: all 0.15s;
}
.cli-card:hover {
  border-color: #10b981;
  box-shadow: 0 8px 20px rgba(5, 150, 105, 0.09);
  transform: translateY(-2px);
}
</style>
