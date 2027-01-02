<template>
  <div class="container mine-page">
    <!-- Clean Page Header -->
    <div class="mine-head">
      <div>
        <h2 class="mine-title">{{ t('mineTitle') }}</h2>
        <p class="mine-sub">统一管理个人访问令牌，以及已开通的 MCP 服务、Skill 技能与本机 CLI 工具</p>
      </div>
      <span class="mine-policy-pill" :class="rotationPolicy.enabled ? 'pill-blue' : 'pill-gray'">
        {{ rotationPolicy.enabled ? `密钥轮换策略：${rotationPolicy.graceHours}h 双活过渡` : '密钥轮换策略：轮换后旧钥立即失效' }}
      </span>
    </div>

    <!-- Shared Top Card: Personal Access Token (PAT) -->
    <div class="mine-pat-card">
      <div class="mine-pat-top">
        <div class="mine-pat-info">
          <div class="mine-pat-title-row">
            <span class="mine-pat-icon" aria-hidden="true">🔑</span>
            <strong class="mine-pat-title">个人访问令牌（Personal Access Token · PAT）</strong>
            <span class="badge" :class="pat.status === 'ACTIVE' ? 'badge-green' : 'badge-red'">
              {{ pat.status === 'ACTIVE' ? '生效中' : '已吊销' }}
            </span>
          </div>
          <p class="mine-pat-desc">
            个人本机客户端专用（Cursor / Claude Code / WorkBuddy），一次配置即可通调下方已获批 MCP 并拉取 Skill。
          </p>
        </div>
        <div class="mine-pat-actions">
          <button type="button" class="btn btn-primary btn-sm" @click="rotatePat">
            {{ pat.status === 'ACTIVE' ? (rotationPolicy.enabled ? `轮换 PAT（${rotationPolicy.graceHours}h 双活）` : '轮换 PAT（立即失效）') : '重新签发 PAT' }}
          </button>
          <button v-if="pat.status === 'ACTIVE'" type="button" class="btn btn-outline btn-sm" @click="copyPatConfig">
            复制 IDE 统一配置
          </button>
          <button v-if="pat.status === 'ACTIVE'" type="button" class="btn btn-secondary btn-sm mine-btn-danger" @click="revokePat">
            吊销
          </button>
        </div>
      </div>

      <div class="mine-pat-bar">
        <div class="mine-pat-token-group">
          <span class="mine-pat-label">主令牌</span>
          <SecretKeyField v-if="pat.patMasked" :masked="pat.patMasked" :raw="pat.patToken" />
          <code v-else class="mine-pat-revoked">已吊销，请点击重新签发</code>
          <span v-if="pat.graceOldMasked" class="mine-grace-inline">
            过渡旧钥：
            <SecretKeyField :masked="pat.graceOldMasked" :raw="pat.graceOldToken" compact color="#d97706" />
            <span>（双活至 {{ pat.graceExpireAt }}）</span>
          </span>
        </div>
        <span class="mine-pat-hint">生产应用或团队共享机器人请使用管控台应用 API Key（app_live_*）</span>
      </div>
    </div>

    <!-- Unified 3-Tab Card: MCP 服务 / Skill 技能 / CLI 工具 -->
    <div class="mine-tabs-card">
      <div class="mine-tabs-bar">
        <div class="mine-tabs-nav" role="tablist">
          <button
            type="button"
            role="tab"
            :aria-selected="activeTab === 'MCP'"
            class="mine-tab-btn"
            :class="{ active: activeTab === 'MCP' }"
            @click="switchTab('MCP')"
          >
            <span>MCP 服务</span>
            <span class="mine-tab-count">{{ subs.length }}</span>
          </button>
          <button
            type="button"
            role="tab"
            :aria-selected="activeTab === 'SKILL'"
            class="mine-tab-btn"
            :class="{ active: activeTab === 'SKILL' }"
            @click="switchTab('SKILL')"
          >
            <span>Skill 技能</span>
            <span class="mine-tab-count">{{ skillInstalls.length }}</span>
          </button>
          <button
            type="button"
            role="tab"
            :aria-selected="activeTab === 'CLI'"
            class="mine-tab-btn"
            :class="{ active: activeTab === 'CLI' }"
            @click="switchTab('CLI')"
          >
            <span>CLI 工具</span>
            <span class="mine-tab-count">{{ cliInstalls.length }}</span>
            <span v-if="cliUpdateCount > 0" class="mine-tab-upd">{{ cliUpdateCount }} 可更新</span>
          </button>
        </div>

        <div class="mine-tabs-toolbar">
          <input
            v-model="searchQuery"
            type="text"
            class="mine-search-input"
            :placeholder="searchPlaceholder"
          />

          <select v-if="activeTab === 'MCP'" v-model="mcpStatusFilter" class="mine-filter-select">
            <option value="ALL">状态：全部</option>
            <option value="ACTIVE">状态：生效中</option>
            <option value="REVOKED">状态：已吊销</option>
          </select>

          <select v-else-if="activeTab === 'SKILL'" v-model="skillAgentFilter" class="mine-filter-select">
            <option value="ALL">客户端：全部</option>
            <option v-for="ag in skillAgents" :key="ag" :value="ag">{{ ag }}</option>
          </select>

          <button
            v-else
            type="button"
            class="mine-filter-toggle"
            :class="{ active: cliOnlyUpdatable }"
            @click="cliOnlyUpdatable = !cliOnlyUpdatable"
          >
            仅看可更新{{ cliUpdateCount > 0 ? ` (${cliUpdateCount})` : '' }}
          </button>
        </div>
      </div>

      <!-- Tab 1: MCP 服务 -->
      <div v-if="activeTab === 'MCP'">
        <table class="data-table mine-table">
          <thead>
            <tr>
              <th>{{ t('mineColService') }}</th>
              <th>{{ t('mineColGrant') }}</th>
              <th>{{ t('mineColToken') }}</th>
              <th>{{ t('mineColExpire') }}</th>
              <th>{{ t('mineColStatus') }}</th>
              <th style="text-align:right">{{ t('mineColAction') }}</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="s in subsPager.pagedItems.value" :key="s.id">
              <td>
                <strong>{{ s.mcpName }}</strong>
                <div class="mine-code-sub">{{ s.mcpCode }}</div>
              </td>
              <td>
                <span class="badge" :class="s.grantType === 'FORMAL' ? 'badge-blue' : 'badge-amber'">{{ s.grantType }}</span>
                <span style="margin-left:6px">{{ s.appName }}</span>
              </td>
              <td>
                <SecretKeyField :masked="s.tokenMasked" :raw="s.token" />
                <div v-if="s.graceOldToken" class="mine-grace-row">
                  <span>过渡旧钥：</span>
                  <SecretKeyField :masked="s.graceOldToken" :raw="s.graceOldTokenRaw" compact color="#d97706" />
                  <span>{{ s.graceExpireAt ? `(双活至 ${s.graceExpireAt})` : `(${rotationPolicy.graceHours}h双活)` }}</span>
                </div>
              </td>
              <td class="mine-muted">{{ s.expireAt }}</td>
              <td>
                <span class="badge" :class="s.status === 'ACTIVE' ? 'badge-green' : 'badge-red'">{{ s.status }}</span>
              </td>
              <td style="text-align:right;white-space:nowrap">
                <button v-if="s.status === 'ACTIVE' && s.grantType === 'FORMAL'" type="button" class="btn-link" @click="rotate(s.id)">
                  {{ rotationPolicy.enabled ? `轮换密钥 (${rotationPolicy.graceHours}h双活)` : '轮换密钥 (立即失效)' }}
                </button>
                <button v-if="s.status === 'ACTIVE'" type="button" class="btn-link danger" style="margin-left:10px" @click="revoke(s.id)">
                  {{ t('mineRevoke') }}
                </button>
                <span v-if="s.status !== 'ACTIVE'" class="mine-muted">已失效</span>
              </td>
            </tr>
            <tr v-if="!filteredSubs.length">
              <td colspan="6" class="mine-empty">
                {{ subs.length ? '未找到匹配的 MCP 服务' : '暂未开通任何 MCP 服务，前往「MCP 广场」即可申请试用或正式授权' }}
              </td>
            </tr>
          </tbody>
        </table>
        <div class="mine-tab-foot">
          <button type="button" class="btn-link mine-foot-link" @click="router.push('/portal/mcp')">
            前往 MCP 广场申请更多 →
          </button>
          <PaginationBar
            v-model:page="subsPager.page.value"
            v-model:page-size="subsPager.pageSize.value"
            :total="subsPager.total.value"
            :page-sizes="subsPager.pageSizes"
          />
        </div>
      </div>

      <!-- Tab 2: Skill 技能 -->
      <div v-else-if="activeTab === 'SKILL'">
        <table class="data-table mine-table">
          <thead>
            <tr>
              <th>Skill 名称</th>
              <th>Slug</th>
              <th>目标客户端</th>
              <th>安装路径</th>
              <th style="text-align:right">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="sk in skillsPager.pagedItems.value" :key="sk.skillCode">
              <td><strong>{{ sk.nameCn }}</strong></td>
              <td><code>{{ sk.slug }}</code></td>
              <td><span class="badge badge-violet">{{ sk.targetAgent }}</span></td>
              <td><code>{{ sk.installPath }}</code></td>
              <td style="text-align:right">
                <button type="button" class="btn-link danger" @click="uninstall(sk.skillCode)">{{ t('mineUninstall') }}</button>
              </td>
            </tr>
            <tr v-if="!filteredSkills.length">
              <td colspan="5" class="mine-empty">
                {{ skillInstalls.length ? '未找到匹配的 Skill 技能' : '暂未安装任何 Skill 技能，前往「Skill 广场」一键登记并安装' }}
              </td>
            </tr>
          </tbody>
        </table>
        <div class="mine-tab-foot">
          <button type="button" class="btn-link mine-foot-link" @click="router.push('/portal/skills')">
            前往 Skill 广场发现更多 →
          </button>
          <PaginationBar
            v-model:page="skillsPager.page.value"
            v-model:page-size="skillsPager.pageSize.value"
            :total="skillsPager.total.value"
            :page-sizes="skillsPager.pageSizes"
          />
        </div>
      </div>

      <!-- Tab 3: CLI 工具 -->
      <div v-else>
        <table class="data-table mine-table">
          <thead>
            <tr>
              <th>CLI 名称与命令</th>
              <th>本机已装版本</th>
              <th>平台最新已审批版本</th>
              <th>架构 / 模式</th>
              <th style="text-align:right">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="ci in cliPager.pagedItems.value" :key="ci.id || ci.cliCode">
              <td>
                <strong>{{ ci.nameCn }}</strong>
                <div class="mine-cli-cmd"><code>{{ ci.commandName }}</code></div>
              </td>
              <td><code>{{ ci.installedVersion }}</code></td>
              <td>
                <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap">
                  <code>{{ ci.latestVersion }}</code>
                  <span v-if="ci.forceUpgrade" class="badge badge-red">安全强更</span>
                  <span v-else-if="ci.hasUpdate" class="badge badge-amber">发现新版本</span>
                  <span v-else class="badge badge-green">已是最新</span>
                </div>
              </td>
              <td class="mine-muted">{{ ci.osArch }} · {{ ci.installMode }}</td>
              <td style="text-align:right;white-space:nowrap">
                <template v-if="ci.hasUpdate">
                  <button type="button" class="btn-link" style="color:#059669;font-weight:600" @click="copyCliUpgrade(ci)">
                    复制更新命令
                  </button>
                  <button type="button" class="btn-link" style="margin-left:10px" @click="markCliUpgraded(ci)">
                    标记已更新
                  </button>
                </template>
                <button type="button" class="btn-link danger" style="margin-left:10px" @click="removeCliInstall(ci)">
                  移除
                </button>
              </td>
            </tr>
            <tr v-if="!filteredCli.length">
              <td colspan="5" class="mine-empty">
                {{ cliInstalls.length ? '未找到匹配的 CLI 工具' : '暂未登记本机 CLI，前往「CLI 广场」即可安装并开启自动更新提醒' }}
              </td>
            </tr>
          </tbody>
        </table>
        <div class="mine-tab-foot">
          <div style="display:flex;align-items:center;gap:14px;flex-wrap:wrap">
            <span class="mine-muted" style="font-size:12px">自动对比平台最新审批版本，支持一键复制更新命令</span>
            <button type="button" class="btn-link mine-foot-link" @click="router.push('/portal/cli')">
              前往 CLI 广场安装更多 →
            </button>
          </div>
          <PaginationBar
            v-model:page="cliPager.page.value"
            v-model:page-size="cliPager.pageSize.value"
            :total="cliPager.total.value"
            :page-sizes="cliPager.pageSizes"
          />
        </div>
      </div>
    </div>

    <!-- New Token Modal (shown once on rotate/re-issue) -->
    <div v-if="newTokenModal" class="backdrop" @click.self="newTokenModal = ''">
      <div class="modal">
        <h3 style="margin-bottom:10px">新密钥签发成功（仅本次明文展示）</h3>
        <p style="font-size:12.5px;color:#4b5563;margin-bottom:12px">
          {{ lastRotateInfo.graceHours > 0
              ? `旧密钥已进入 ${lastRotateInfo.graceHours} 小时双活平滑过渡期（截止 ${lastRotateInfo.graceExpireAt || '按策略计算'}），业务切换零中断。`
              : '按当前安全策略，旧密钥已立即失效，请尽快更新客户端配置。' }}
        </p>
        <pre class="code-block" style="margin-bottom:14px">{{ newTokenModal }}</pre>
        <div style="text-align:right">
          <button type="button" class="btn btn-primary btn-sm" @click="copyTok">复制新密钥并关闭</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { api, toast } from "../api.js";
import { t } from "../i18n.js";
import SecretKeyField from "../components/SecretKeyField.vue";
import PaginationBar from "../components/PaginationBar.vue";
import { usePagination } from "../composables/usePagination.js";

const route = useRoute();
const router = useRouter();

const activeTab = ref("MCP"); // 'MCP' | 'SKILL' | 'CLI'
const searchQuery = ref("");
const mcpStatusFilter = ref("ALL");
const skillAgentFilter = ref("ALL");
const cliOnlyUpdatable = ref(false);

const subs = ref([]);
const skillInstalls = ref([]);
const cliInstalls = ref([]);
const newTokenModal = ref("");
const pat = reactive({
  status: "ACTIVE",
  patToken: "",
  patMasked: "",
  graceOldToken: null,
  graceOldMasked: null,
  graceExpireAt: null,
});
const rotationPolicy = reactive({ enabled: true, graceHours: 24 });
const lastRotateInfo = reactive({ graceHours: 24, graceExpireAt: "" });

const searchPlaceholder = computed(() => {
  if (activeTab.value === "SKILL") return "搜索 Skill 名称或 Slug...";
  if (activeTab.value === "CLI") return "搜索 CLI 名称或命令...";
  return "搜索 MCP 名称或编码...";
});

const skillAgents = computed(() => {
  const set = new Set();
  for (const sk of skillInstalls.value) {
    if (sk.targetAgent) set.add(sk.targetAgent);
  }
  return [...set];
});

const cliUpdateCount = computed(() =>
  cliInstalls.value.filter((ci) => ci.hasUpdate || ci.forceUpgrade).length
);

const filteredSubs = computed(() => {
  const q = searchQuery.value.trim().toLowerCase();
  return subs.value.filter((s) => {
    if (mcpStatusFilter.value === "ACTIVE" && s.status !== "ACTIVE") return false;
    if (mcpStatusFilter.value === "REVOKED" && s.status === "ACTIVE") return false;
    if (!q) return true;
    const hay = `${s.mcpName || ""} ${s.mcpCode || ""} ${s.appName || ""}`.toLowerCase();
    return hay.includes(q);
  });
});

const filteredSkills = computed(() => {
  const q = searchQuery.value.trim().toLowerCase();
  return skillInstalls.value.filter((sk) => {
    if (skillAgentFilter.value !== "ALL" && sk.targetAgent !== skillAgentFilter.value) return false;
    if (!q) return true;
    const hay = `${sk.nameCn || ""} ${sk.slug || ""} ${sk.targetAgent || ""} ${sk.installPath || ""}`.toLowerCase();
    return hay.includes(q);
  });
});

const filteredCli = computed(() => {
  const q = searchQuery.value.trim().toLowerCase();
  return cliInstalls.value.filter((ci) => {
    if (cliOnlyUpdatable.value && !ci.hasUpdate && !ci.forceUpgrade) return false;
    if (!q) return true;
    const hay = `${ci.nameCn || ""} ${ci.commandName || ""} ${ci.osArch || ""}`.toLowerCase();
    return hay.includes(q);
  });
});

const subsPager = usePagination(filteredSubs, { pageSize: 10 });
const skillsPager = usePagination(filteredSkills, { pageSize: 10 });
const cliPager = usePagination(filteredCli, { pageSize: 10 });

function switchTab(tab) {
  activeTab.value = tab;
  searchQuery.value = "";
  const q = tab.toLowerCase();
  if (route.query.tab !== q) {
    router.replace({ query: { ...route.query, tab: q } }).catch(() => {});
  }
}

watch(
  () => route.query.tab,
  (val) => {
    const up = String(val || "").toUpperCase();
    if (up === "MCP" || up === "SKILL" || up === "CLI") {
      activeTab.value = up;
    }
  },
  { immediate: true }
);

async function load() {
  const [sRes, kRes, pRes, cRes] = await Promise.all([
    api("/api/v1/subscriptions"),
    api("/api/v1/skill-installs"),
    api("/api/v1/pat").catch(() => null),
    api("/api/v1/cli-installs").catch(() => null),
  ]);
  subs.value = sRes.items || [];
  if (sRes.keyRotationPolicy) {
    rotationPolicy.enabled = Boolean(sRes.keyRotationPolicy.enabled);
    rotationPolicy.graceHours = Number(sRes.keyRotationPolicy.graceHours ?? 24);
  }
  if (pRes) {
    pat.status = pRes.status || "ACTIVE";
    pat.patToken = pRes.patToken || "";
    pat.patMasked = pRes.patMasked || "";
    pat.graceOldToken = pRes.graceOldToken || null;
    pat.graceOldMasked = pRes.graceOldMasked || null;
    pat.graceExpireAt = pRes.graceExpireAt || null;
  }
  skillInstalls.value = kRes.items || [];
  cliInstalls.value = cRes?.items || [];
}

function copyCliUpgrade(ci) {
  const cmd = ci.ihUpgradeCmd || `ih cli upgrade ${ci.commandName}`;
  navigator.clipboard?.writeText(cmd);
  toast(`已复制升级命令：${cmd}`);
}

async function markCliUpgraded(ci) {
  const r = await api(`/api/v1/cli-installs/${ci.cliCode}/mark-upgraded`, { method: "POST" });
  toast(r.message);
  await load();
}

async function removeCliInstall(ci) {
  const r = await api(`/api/v1/cli-installs/${ci.cliCode}`, { method: "DELETE" });
  toast(r.message);
  await load();
}

async function rotatePat() {
  const r = await api("/api/v1/pat/rotate", { method: "POST" });
  newTokenModal.value = r.newToken;
  lastRotateInfo.graceHours = Number(r.graceHours ?? rotationPolicy.graceHours);
  lastRotateInfo.graceExpireAt = r.graceExpireAt || "";
  toast(r.message);
  await load();
}

async function revokePat() {
  const r = await api("/api/v1/pat/revoke", { method: "POST" });
  toast(r.message);
  await load();
}

function copyPatConfig() {
  const servers = {};
  for (const s of subs.value.filter((x) => x.status === "ACTIVE")) {
    servers[s.mcpCode] = {
      transport: "streamable-http",
      url: `http://127.0.0.1:8080/mcp/v1/${s.mcpCode}`,
      headers: { Authorization: `Bearer ${pat.patMasked}` },
    };
  }
  navigator.clipboard?.writeText(JSON.stringify({ mcpServers: servers }, null, 2));
  toast("已复制统一 PAT 接入配置模板（请将脱敏占位替换为轮换时保存的明文 PAT）");
}

async function rotate(id) {
  const r = await api(`/api/v1/subscriptions/${id}/rotate`, { method: "POST" });
  newTokenModal.value = r.newToken;
  lastRotateInfo.graceHours = Number(r.graceHours ?? rotationPolicy.graceHours);
  lastRotateInfo.graceExpireAt = r.graceExpireAt || "";
  toast(r.message);
  await load();
}

async function revoke(id) {
  const r = await api(`/api/v1/subscriptions/${id}/revoke`, { method: "POST" });
  toast(r.message);
  await load();
}

async function uninstall(code) {
  const r = await api(`/api/v1/skill-installs/${code}`, { method: "DELETE" });
  toast(r.message);
  await load();
}

function copyTok() {
  navigator.clipboard?.writeText(newTokenModal.value);
  newTokenModal.value = "";
  toast("新密钥已复制");
}

onMounted(load);
</script>

<style scoped>
.mine-page {
  padding-bottom: 36px;
}
.mine-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 18px;
}
.mine-title {
  margin: 0;
  font-size: 21px;
  font-weight: 700;
  color: #0f172a;
}
.mine-sub {
  margin: 5px 0 0;
  font-size: 13px;
  color: #64748b;
}
.mine-policy-pill {
  padding: 5px 12px;
  border-radius: 8px;
  font-size: 12px;
  font-weight: 500;
}
.pill-blue {
  background: #eff6ff;
  color: #2563eb;
  border: 1px solid #bfdbfe;
}
.pill-gray {
  background: #f1f5f9;
  color: #475569;
  border: 1px solid #e2e8f0;
}

/* Shared PAT Card */
.mine-pat-card {
  background: #ffffff;
  border: 1.5px solid #dbeafe;
  border-radius: 12px;
  padding: 18px 22px;
  margin-bottom: 18px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.mine-pat-top {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 14px;
  flex-wrap: wrap;
}
.mine-pat-info {
  min-width: 0;
  flex: 1;
}
.mine-pat-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.mine-pat-icon {
  font-size: 15px;
}
.mine-pat-title {
  font-size: 15px;
  color: #0f172a;
}
.mine-pat-desc {
  margin: 6px 0 0;
  font-size: 12.5px;
  color: #64748b;
  line-height: 1.55;
}
.mine-pat-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  flex-shrink: 0;
}
.mine-btn-danger {
  color: #dc2626;
  border-color: #fecaca;
  background: #ffffff;
}
.mine-btn-danger:hover {
  background: #fef2f2;
}
.mine-pat-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  padding: 9px 14px;
  border-radius: 8px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
}
.mine-pat-token-group {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  font-size: 12.5px;
}
.mine-pat-label {
  font-size: 12px;
  font-weight: 500;
  color: #64748b;
}
.mine-pat-revoked {
  color: #dc2626;
}
.mine-grace-inline {
  font-size: 11.5px;
  color: #d97706;
  display: inline-flex;
  align-items: center;
  gap: 4px;
}
.mine-pat-hint {
  font-size: 12px;
  color: #94a3b8;
}

/* Unified 3-Tab Card */
.mine-tabs-card {
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  overflow: hidden;
}
.mine-tabs-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
  padding: 0 20px 0 24px;
  border-bottom: 1px solid #e2e8f0;
  background: #ffffff;
}
.mine-tabs-nav {
  display: flex;
  align-items: stretch;
  gap: 26px;
}
.mine-tab-btn {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 15px 2px 13px;
  border: none;
  border-bottom: 2px solid transparent;
  background: transparent;
  font-size: 14px;
  font-weight: 500;
  color: #64748b;
  cursor: pointer;
  transition: color 0.15s, border-color 0.15s;
}
.mine-tab-btn:hover {
  color: #0f172a;
}
.mine-tab-btn.active {
  color: #2563eb;
  font-weight: 700;
  border-bottom-color: #2563eb;
}
.mine-tab-count {
  padding: 1px 7px;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 500;
  background: #f1f5f9;
  color: #64748b;
}
.mine-tab-btn.active .mine-tab-count {
  background: #eff6ff;
  color: #2563eb;
}
.mine-tab-upd {
  padding: 1px 7px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  background: #fef3c7;
  color: #b45309;
}
.mine-tabs-toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 0;
  flex-wrap: wrap;
}
.mine-search-input {
  width: 220px;
  height: 32px;
  padding: 0 11px;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  background: #f8fafc;
  font-size: 12.5px;
  color: #0f172a;
  outline: none;
  transition: border-color 0.15s, background 0.15s;
}
.mine-search-input:focus {
  border-color: #2563eb;
  background: #ffffff;
}
.mine-filter-select {
  height: 32px;
  padding: 0 10px;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  background: #ffffff;
  font-size: 12.5px;
  color: #475569;
  outline: none;
  cursor: pointer;
}
.mine-filter-toggle {
  height: 32px;
  padding: 0 12px;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  background: #ffffff;
  font-size: 12.5px;
  font-weight: 500;
  color: #475569;
  cursor: pointer;
  transition: all 0.15s;
}
.mine-filter-toggle.active {
  background: #fffbeb;
  border-color: #fcd34d;
  color: #b45309;
}

/* Table & Footer */
.mine-table th {
  background: #f8fafc;
}
.mine-code-sub {
  font-size: 11px;
  color: #94a3b8;
  margin-top: 2px;
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
}
.mine-cli-cmd {
  font-size: 11.5px;
  color: #059669;
  margin-top: 2px;
}
.mine-grace-row {
  font-size: 11px;
  color: #d97706;
  margin-top: 4px;
  display: flex;
  align-items: center;
  gap: 4px;
  flex-wrap: wrap;
}
.mine-muted {
  color: #64748b;
  font-size: 12.5px;
}
.mine-empty {
  text-align: center;
  color: #94a3b8;
  padding: 36px 16px !important;
  font-size: 13px;
}
.mine-tab-foot {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  padding: 8px 20px 12px 24px;
  border-top: 1px solid #f1f5f9;
}
.mine-foot-link {
  font-size: 12.5px;
  font-weight: 500;
  color: #2563eb;
}
</style>
