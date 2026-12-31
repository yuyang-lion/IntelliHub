<template>
  <div class="container">
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:16px;gap:10px;flex-wrap:wrap">
      <h2 style="font-size:20px;margin:0">{{ t('mineTitle') }}</h2>
      <span class="badge" :class="rotationPolicy.enabled ? 'badge-blue' : 'badge-gray'" style="font-size:12px">
        {{ rotationPolicy.enabled ? `当前密钥轮换策略：${rotationPolicy.graceHours}h 双活过渡（I04 全局配置）` : '当前密钥轮换策略：轮换后旧钥立即失效（I04 全局配置）' }}
      </span>
    </div>

    <!-- P05-V2 个人访问令牌 (PAT) 卡片 -->
    <div class="card" style="margin-bottom:18px;border:1.5px solid #93c5fd;background:#f8fbff">
      <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px;flex-wrap:wrap">
        <div>
          <div style="display:flex;align-items:center;gap:8px;margin-bottom:6px">
            <strong style="font-size:15px;color:#0f172a">🔑 我的个人访问令牌（Personal Access Token · PAT）</strong>
            <span class="badge" :class="pat.status === 'ACTIVE' ? 'badge-green' : 'badge-red'">{{ pat.status }}</span>
          </div>
          <div style="font-size:12px;color:#475569;margin-bottom:8px;line-height:1.6">
            💡 <strong>个人本机客户端专用</strong>：适用于 <strong>Cursor / Claude Code / WorkBuddy / 个人豆包</strong> 等单人工具，配置一次即可通调下方全部已获批/试用 MCP 并拉取 Skill（权限随人、离职自动失效）。<br />
            如需接入 <strong>企业豆包 / Dify / 团队共享机器人 / 生产后端</strong>，请使用 <code>C01</code> 应用主 API Key（<code>app_live_*</code>），避免因个人变动中断服务。
          </div>
          <div style="display:flex;align-items:center;gap:12px;flex-wrap:wrap;font-size:12.5px">
            <span style="display:inline-flex;align-items:center;gap:6px">
              主令牌：
              <SecretKeyField v-if="pat.patMasked" :masked="pat.patMasked" :raw="pat.patToken" />
              <code v-else>已吊销，请点击重新签发</code>
            </span>
            <span v-if="pat.graceOldMasked" style="font-size:11.5px;color:#d97706;display:inline-flex;align-items:center;gap:4px">
              过渡旧钥：
              <SecretKeyField :masked="pat.graceOldMasked" :raw="pat.graceOldToken" compact color="#d97706" />
              <span>（双活至 {{ pat.graceExpireAt }}）</span>
            </span>
          </div>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap">
          <button class="btn btn-primary btn-sm" @click="rotatePat">
            {{ pat.status === 'ACTIVE' ? (rotationPolicy.enabled ? `轮换 PAT (${rotationPolicy.graceHours}h双活)` : '轮换 PAT (立即失效)') : '重新签发 PAT' }}
          </button>
          <button v-if="pat.status === 'ACTIVE'" class="btn btn-outline btn-sm" @click="copyPatConfig">复制 IDE 统一配置</button>
          <button v-if="pat.status === 'ACTIVE'" class="btn btn-secondary btn-sm" style="color:#dc2626" @click="revokePat">立即吊销</button>
        </div>
      </div>
    </div>

    <div class="card" style="margin-bottom:18px;padding:0;overflow:hidden">
      <table class="data-table">
        <thead><tr><th>{{ t('mineColService') }}</th><th>{{ t('mineColGrant') }}</th><th>{{ t('mineColToken') }}</th><th>{{ t('mineColExpire') }}</th><th>{{ t('mineColStatus') }}</th><th>{{ t('mineColAction') }}</th></tr></thead>
        <tbody>
          <tr v-for="s in subsPager.pagedItems.value" :key="s.id">
            <td><strong>{{ s.mcpName }}</strong><div style="font-size:11px;color:#9ca3af">{{ s.mcpCode }}</div></td>
            <td><span class="badge" :class="s.grantType === 'FORMAL' ? 'badge-blue' : 'badge-amber'">{{ s.grantType }}</span> {{ s.appName }}</td>
            <td>
              <SecretKeyField :masked="s.tokenMasked" :raw="s.token" />
              <div v-if="s.graceOldToken" style="font-size:11px;color:#d97706;margin-top:4px;display:flex;align-items:center;gap:4px;flex-wrap:wrap">
                <span>过渡旧钥：</span>
                <SecretKeyField :masked="s.graceOldToken" :raw="s.graceOldTokenRaw" compact color="#d97706" />
                <span>{{ s.graceExpireAt ? `(双活至 ${s.graceExpireAt})` : `(${rotationPolicy.graceHours}h双活)` }}</span>
              </div>
            </td>
            <td>{{ s.expireAt }}</td>
            <td><span class="badge" :class="s.status === 'ACTIVE' ? 'badge-green' : 'badge-red'">{{ s.status }}</span></td>
            <td>
              <button v-if="s.status === 'ACTIVE' && s.grantType === 'FORMAL'" class="btn-link" @click="rotate(s.id)">
                {{ rotationPolicy.enabled ? `轮换密钥 (${rotationPolicy.graceHours}h双活)` : '轮换密钥 (立即失效)' }}
              </button>
              <button v-if="s.status === 'ACTIVE'" class="btn-link danger" @click="revoke(s.id)">{{ t('mineRevoke') }}</button>
            </td>
          </tr>
        </tbody>
      </table>
      <div style="padding:0 16px 12px">
        <PaginationBar v-model:page="subsPager.page.value" v-model:page-size="subsPager.pageSize.value" :total="subsPager.total.value" :page-sizes="subsPager.pageSizes" />
      </div>
    </div>

    <div class="card" style="padding:0;overflow:hidden">
      <div style="padding:14px 18px;border-bottom:1px solid #e5e7eb"><strong>{{ t('mineInstalledSkills', { n: skillInstalls.length }) }}</strong></div>
      <table class="data-table">
        <thead><tr><th>Skill 名称</th><th>Slug</th><th>目标客户端</th><th>安装路径</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="sk in skillsPager.pagedItems.value" :key="sk.skillCode">
            <td><strong>{{ sk.nameCn }}</strong></td>
            <td><code>{{ sk.slug }}</code></td>
            <td><span class="badge badge-violet">{{ sk.targetAgent }}</span></td>
            <td><code>{{ sk.installPath }}</code></td>
            <td><button class="btn-link danger" @click="uninstall(sk.skillCode)">{{ t('mineUninstall') }}</button></td>
          </tr>
        </tbody>
      </table>
      <div style="padding:0 16px 12px">
        <PaginationBar v-model:page="skillsPager.page.value" v-model:page-size="skillsPager.pageSize.value" :total="skillsPager.total.value" :page-sizes="skillsPager.pageSizes" />
      </div>
    </div>

    <!-- 已安装的 CLI 与本地版本更新提醒 -->
    <div class="card" style="padding:0;overflow:hidden;margin-top:18px">
      <div style="padding:14px 18px;border-bottom:1px solid #e5e7eb;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px">
        <strong>⌨ 我已安装的 CLI 与本地版本更新 ({{ cliInstalls.length }})</strong>
        <span style="font-size:12px;color:#059669">自动对比平台最新 BPMN 2.0 审批版本，支持一键复制更新命令</span>
      </div>
      <table class="data-table">
        <thead><tr><th>CLI 名称与命令</th><th>本机已装版本</th><th>平台最新已审批版本</th><th>架构 / 模式</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="ci in cliPager.pagedItems.value" :key="ci.id || ci.cliCode">
            <td><strong>{{ ci.nameCn }}</strong><div style="font-size:11px;color:#059669"><code>{{ ci.commandName }}</code></div></td>
            <td><code>{{ ci.installedVersion }}</code></td>
            <td>
              <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap">
                <code>{{ ci.latestVersion }}</code>
                <span v-if="ci.forceUpgrade" class="badge badge-red">⚠ 安全强更</span>
                <span v-else-if="ci.hasUpdate" class="badge badge-amber">发现新版本</span>
                <span v-else class="badge badge-green">已是最新</span>
              </div>
            </td>
            <td style="font-size:12px;color:#64748b">{{ ci.osArch }} · {{ ci.installMode }}</td>
            <td style="white-space:nowrap">
              <template v-if="ci.hasUpdate">
                <button class="btn-link" style="color:#059669;font-weight:600" @click="copyCliUpgrade(ci)">复制更新命令</button>
                <button class="btn-link" style="margin-left:8px" @click="markCliUpgraded(ci)">标记已更新</button>
              </template>
              <button class="btn-link danger" style="margin-left:8px" @click="removeCliInstall(ci)">移除</button>
            </td>
          </tr>
          <tr v-if="!cliInstalls.length">
            <td colspan="5" style="text-align:center;color:#94a3b8;padding:20px">暂未登记本机 CLI，前往「CLI 广场」即可安装并开启自动更新提醒</td>
          </tr>
        </tbody>
      </table>
      <div style="padding:0 16px 12px">
        <PaginationBar v-model:page="cliPager.page.value" v-model:page-size="cliPager.pageSize.value" :total="cliPager.total.value" :page-sizes="cliPager.pageSizes" />
      </div>
    </div>

    <div v-if="newTokenModal" class="backdrop" @click.self="newTokenModal = ''">
      <div class="modal">
        <h3 style="margin-bottom:10px">✓ 新密钥签发成功（仅本次明文展示）</h3>
        <p style="font-size:12.5px;color:#4b5563;margin-bottom:12px">
          {{ lastRotateInfo.graceHours > 0
              ? `旧密钥已进入 ${lastRotateInfo.graceHours} 小时双活平滑过渡期（截止 ${lastRotateInfo.graceExpireAt || '按策略计算'}），业务切换零中断。`
              : '按当前 I04 安全策略，旧密钥已立即失效，请尽快更新客户端配置。' }}
        </p>
        <pre class="code-block" style="margin-bottom:14px">{{ newTokenModal }}</pre>
        <div style="text-align:right"><button class="btn btn-primary btn-sm" @click="copyTok">复制新密钥并关闭</button></div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from "vue";
import { api, toast } from "../api.js";
import { t } from "../i18n.js";
import SecretKeyField from "../components/SecretKeyField.vue";
import PaginationBar from "../components/PaginationBar.vue";
import { usePagination } from "../composables/usePagination.js";

const subs = ref([]);
const skillInstalls = ref([]);
const cliInstalls = ref([]);
const subsPager = usePagination(subs, { pageSize: 10 });
const skillsPager = usePagination(skillInstalls, { pageSize: 10 });
const cliPager = usePagination(cliInstalls, { pageSize: 10 });
const newTokenModal = ref("");
const pat = reactive({ status: "ACTIVE", patToken: "", patMasked: "", graceOldToken: null, graceOldMasked: null, graceExpireAt: null });
const rotationPolicy = reactive({ enabled: true, graceHours: 24 });
const lastRotateInfo = reactive({ graceHours: 24, graceExpireAt: "" });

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
  toast(`✓ 已复制升级命令：${cmd}`);
}

async function markCliUpgraded(ci) {
  const r = await api(`/api/v1/cli-installs/${ci.cliCode}/mark-upgraded`, { method: "POST" });
  toast("✓ " + r.message);
  await load();
}

async function removeCliInstall(ci) {
  const r = await api(`/api/v1/cli-installs/${ci.cliCode}`, { method: "DELETE" });
  toast("✓ " + r.message);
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
  toast("✓ 已复制统一 PAT 接入配置模板（请将脱敏占位替换为轮换时保存的明文 PAT）");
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
  toast("✓ 新密钥已复制");
}

onMounted(load);
</script>
