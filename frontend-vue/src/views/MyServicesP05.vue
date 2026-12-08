<template>
  <div class="container">
    <h2 style="font-size:20px;margin-bottom:16px">{{ t('mineTitle') }}</h2>

    <div class="card" style="margin-bottom:18px;padding:0;overflow:hidden">
      <table class="data-table">
        <thead><tr><th>{{ t('mineColService') }}</th><th>{{ t('mineColGrant') }}</th><th>{{ t('mineColToken') }}</th><th>{{ t('mineColExpire') }}</th><th>{{ t('mineColStatus') }}</th><th>{{ t('mineColAction') }}</th></tr></thead>
        <tbody>
          <tr v-for="s in subs" :key="s.id">
            <td><strong>{{ s.mcpName }}</strong><div style="font-size:11px;color:#9ca3af">{{ s.mcpCode }}</div></td>
            <td><span class="badge" :class="s.grantType === 'FORMAL' ? 'badge-blue' : 'badge-amber'">{{ s.grantType }}</span> {{ s.appName }}</td>
            <td><code>{{ s.tokenMasked }}</code><div v-if="s.graceOldToken" style="font-size:11px;color:#d97706">过渡旧钥：{{ s.graceOldToken }} (24h双活)</div></td>
            <td>{{ s.expireAt }}</td>
            <td><span class="badge" :class="s.status === 'ACTIVE' ? 'badge-green' : 'badge-red'">{{ s.status }}</span></td>
            <td>
              <button v-if="s.status === 'ACTIVE' && s.grantType === 'FORMAL'" class="btn-link" @click="rotate(s.id)">{{ t('mineRotate') }}</button>
              <button v-if="s.status === 'ACTIVE'" class="btn-link danger" @click="revoke(s.id)">{{ t('mineRevoke') }}</button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <div class="card" style="padding:0;overflow:hidden">
      <div style="padding:14px 18px;border-bottom:1px solid #e5e7eb"><strong>{{ t('mineInstalledSkills', { n: skillInstalls.length }) }}</strong></div>
      <table class="data-table">
        <thead><tr><th>Skill 名称</th><th>Slug</th><th>目标客户端</th><th>安装路径</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="sk in skillInstalls" :key="sk.skillCode">
            <td><strong>{{ sk.nameCn }}</strong></td>
            <td><code>{{ sk.slug }}</code></td>
            <td><span class="badge badge-violet">{{ sk.targetAgent }}</span></td>
            <td><code>{{ sk.installPath }}</code></td>
            <td><button class="btn-link danger" @click="uninstall(sk.skillCode)">{{ t('mineUninstall') }}</button></td>
          </tr>
        </tbody>
      </table>
    </div>

    <div v-if="newTokenModal" class="backdrop" @click.self="newTokenModal = ''">
      <div class="modal">
        <h3 style="margin-bottom:10px">✓ 新密钥签发成功（仅本次明文展示）</h3>
        <p style="font-size:12.5px;color:#4b5563;margin-bottom:12px">旧密钥已进入 24 小时双活平滑过渡期，业务切换零中断。</p>
        <pre class="code-block" style="margin-bottom:14px">{{ newTokenModal }}</pre>
        <div style="text-align:right"><button class="btn btn-primary btn-sm" @click="copyTok">复制新密钥并关闭</button></div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from "vue";
import { api, toast } from "../api.js";
import { t } from "../i18n.js";

const subs = ref([]);
const skillInstalls = ref([]);
const newTokenModal = ref("");

async function load() {
  const [sRes, kRes] = await Promise.all([api("/api/v1/subscriptions"), api("/api/v1/skill-installs")]);
  subs.value = sRes.items || [];
  skillInstalls.value = kRes.items || [];
}

async function rotate(id) {
  const r = await api(`/api/v1/subscriptions/${id}/rotate`, { method: "POST" });
  newTokenModal.value = r.newToken;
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
