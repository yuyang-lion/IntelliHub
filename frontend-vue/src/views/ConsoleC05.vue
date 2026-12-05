<template>
  <ConsoleShell>
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:18px">
      <h2 style="font-size:20px">域名、TLS 证书与线上网络策略管理</h2>
      <button class="btn btn-primary" @click="showNet = true">+ 提交线上网络策略单</button>
    </div>
    <div style="display:grid;grid-template-columns:1fr 1fr;gap:16px;margin-bottom:20px">
      <div v-for="d in domains" :key="d.id" class="card">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
          <strong>{{ d.domain }}</strong>
          <span class="badge" :class="d.daysLeft <= 30 ? 'badge-amber' : 'badge-green'">
            {{ d.daysLeft <= 30 ? `⚠ ${d.daysLeft} 天后到期` : `有效 · 剩 ${d.daysLeft} 天` }}
          </span>
        </div>
        <div style="font-size:12px;color:#6b7280;margin-bottom:4px">绑定应用：{{ d.appCode }} · {{ d.appName }} &nbsp;|&nbsp; 后端 IP：{{ d.ip }}</div>
        <div style="font-size:12px;color:#4b5563">证书类型：{{ d.certType }} ({{ d.algo }} · 至 {{ d.expireAt }})</div>
      </div>
    </div>
    <div class="card">
      <h3 style="font-size:15px;margin-bottom:12px">线上网络策略申请单（替代原线下 Excel 邮件流程）</h3>
      <table class="data-table">
        <thead><tr><th>策略单号</th><th>所属机构</th><th>网络流向与平面</th><th>协议端口</th><th>状态</th><th>提交日期</th></tr></thead>
        <tbody>
          <tr v-for="n in policies" :key="n.policyNo">
            <td><code>{{ n.policyNo }}</code></td><td>{{ n.orgName }}</td><td>{{ n.route }}</td><td><code>{{ n.port }}</code></td>
            <td><span class="badge" :class="n.status === 'APPROVED' ? 'badge-green' : 'badge-amber'">{{ n.status }}</span></td>
            <td>{{ n.createdAt }}</td>
          </tr>
        </tbody>
      </table>
    </div>

    <div v-if="showNet" class="backdrop" @click.self="showNet = false">
      <div class="modal">
        <h3 style="margin-bottom:14px">提交线上网络策略申请单</h3>
        <div class="form-group"><label class="form-label">* 目的服务器 IP</label><input v-model="form.targetIp" class="form-input" /></div>
        <div class="form-group"><label class="form-label">* 端口 (HTTPS)</label><input v-model="form.port" class="form-input" /></div>
        <div class="form-group"><label class="form-label">* 网络平面</label><select v-model="form.plane" class="form-select"><option>内网</option><option>IP承载网</option></select></div>
        <div style="display:flex;justify-content:flex-end;gap:10px">
          <button class="btn btn-secondary" @click="showNet = false">取消</button>
          <button class="btn btn-primary" @click="submitPolicy">提交申请</button>
        </div>
      </div>
    </div>
  </ConsoleShell>
</template>

<script setup>
import { ref, reactive, onMounted } from "vue";
import ConsoleShell from "../components/ConsoleShell.vue";
import { api, toast } from "../api.js";

const domains = ref([]);
const policies = ref([]);
const showNet = ref(false);
const form = reactive({ targetIp: "10.248.55.102", port: "8443", plane: "内网" });

async function load() {
  const r = await api("/api/v1/console/network");
  domains.value = r.domains || [];
  policies.value = r.netPolicies || [];
}
async function submitPolicy() {
  const r = await api("/api/v1/console/net-policies", { method: "POST", body: form });
  showNet.value = false;
  toast(r.message);
  await load();
}
onMounted(load);
</script>
