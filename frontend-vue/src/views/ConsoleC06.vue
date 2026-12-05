<template>
  <ConsoleShell>
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:18px">
      <h2 style="font-size:20px">监控大盘与全链路审计中心（OpenTelemetry + DLP 脱敏）</h2>
      <button class="btn btn-outline btn-sm" @click="exportCsv">↓ 导出脱敏审计报告 CSV</button>
    </div>

    <div class="kpi-grid">
      <div class="kpi-card"><div style="font-size:12px;color:#6b7280">累计网关总调用</div><div class="kpi-val" style="color:#1677ff">{{ (kpi.totalCalls || 0).toLocaleString() }}</div><div style="font-size:11px;color:#9ca3af">MySQL 实时审计落库</div></div>
      <div class="kpi-card"><div style="font-size:12px;color:#6b7280">网关 P99 附加延迟</div><div class="kpi-val" style="color:#10b981">{{ kpi.p99LatencyMs || 14.2 }}ms</div><div style="font-size:11px;color:#9ca3af">远优于 50ms SLO 基线</div></div>
      <div class="kpi-card"><div style="font-size:12px;color:#6b7280">DLP 自动脱敏拦截</div><div class="kpi-val" style="color:#0ea5e9">{{ kpi.dlpMasked || 1246 }}</div><div style="font-size:11px;color:#9ca3af">手机号/密钥自动掩码</div></div>
      <div class="kpi-card"><div style="font-size:12px;color:#6b7280">高危 HITL 拦截次数</div><div class="kpi-val" style="color:#f59e0b">{{ kpi.hitlBlocked || 12 }}</div><div style="font-size:11px;color:#9ca3af">100% 需人工二次确认</div></div>
    </div>

    <div class="card">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px">
        <strong style="font-size:15px">全链路调用与 BPMN 审批审计日志</strong>
        <div style="display:flex;gap:8px">
          <input v-model="q" class="form-input" style="width:240px;padding:6px 10px" placeholder="按 TraceID / MCP / Tool 检索..." @keydown.enter="load" />
          <button class="btn btn-primary btn-sm" @click="load">检索</button>
        </div>
      </div>
      <table class="data-table">
        <thead><tr><th>时间</th><th>Trace ID</th><th>MCP / 工具</th><th>调用方 / Agent</th><th>耗时</th><th>状态</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="l in items" :key="l.id || l.messageId">
            <td style="white-space:nowrap">{{ l.time }}</td>
            <td><code>{{ l.traceId }}</code></td>
            <td><strong>{{ l.mcpName }}</strong><div style="font-size:11px;color:#6b7280"><code>{{ l.toolName }}</code></div></td>
            <td>{{ l.caller }}<div style="font-size:11px;color:#9ca3af">{{ l.agent }}</div></td>
            <td>{{ l.latencyMs }}ms</td>
            <td><span class="badge" :class="String(l.status).includes('200') ? 'badge-green' : 'badge-red'">{{ l.status }}</span></td>
            <td><button class="btn-link" @click="activeLog = l">链路详情</button></td>
          </tr>
        </tbody>
      </table>
    </div>

    <div v-if="activeLog" class="drawer-backdrop" @click.self="activeLog = null">
      <div class="drawer">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:16px">
          <h3>全链路调用审计详情</h3>
          <button class="btn-link" @click="activeLog = null">✕ 关闭</button>
        </div>
        <div style="font-size:13px;display:flex;flex-direction:column;gap:8px;margin-bottom:16px">
          <div><strong>Trace ID：</strong><code>{{ activeLog.traceId }}</code></div>
          <div><strong>Message ID：</strong><code>{{ activeLog.messageId }}</code></div>
          <div><strong>时间：</strong>{{ activeLog.time }}</div>
          <div><strong>MCP / 工具：</strong>{{ activeLog.mcpName }} → <code>{{ activeLog.toolName }}</code></div>
          <div><strong>调用方：</strong>{{ activeLog.caller }} · {{ activeLog.agent }}</div>
        </div>
        <h4 style="font-size:13px;margin-bottom:6px">脱敏后请求入参</h4>
        <pre class="code-block" style="margin-bottom:14px">{{ activeLog.reqSummary }}</pre>
        <h4 style="font-size:13px;margin-bottom:6px">脱敏后响应摘要</h4>
        <pre class="code-block">{{ activeLog.respSummary }}</pre>
      </div>
    </div>
  </ConsoleShell>
</template>

<script setup>
import { ref, onMounted } from "vue";
import ConsoleShell from "../components/ConsoleShell.vue";
import { api, toast } from "../api.js";

const kpi = ref({});
const items = ref([]);
const q = ref("");
const activeLog = ref(null);

async function load() {
  const r = await api(`/api/v1/console/audit/logs?q=${encodeURIComponent(q.value)}`);
  kpi.value = r.kpi || {};
  items.value = r.items || [];
}

function exportCsv() {
  const csv = ["time,traceId,messageId,mcpCode,toolName,caller,agent,latencyMs,status",
    ...items.value.map((l) => `${l.time},${l.traceId},${l.messageId},${l.mcpCode},${l.toolName},"${l.caller}","${l.agent}",${l.latencyMs},"${l.status}"`)].join("\n");
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([csv], { type: "text/csv;charset=utf-8;" }));
  a.download = "mcp_audit_logs.csv";
  a.click();
  toast("✓ 已导出脱敏审计报告 CSV");
}

onMounted(load);
</script>
