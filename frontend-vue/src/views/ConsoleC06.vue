<template>
  <ConsoleShell>
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px;gap:10px;flex-wrap:wrap">
      <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap">
        <h2 style="font-size:20px;margin:0">监控大盘与全链路日志审计中心</h2>
        <span class="badge badge-green">只读防篡改 · 自动脱敏</span>
      </div>
      <div style="display:flex;gap:8px">
        <button class="btn btn-outline btn-sm" @click="exportCsv">↓ 导出脱敏 CSV</button>
        <button class="btn btn-secondary btn-sm" @click="exportJson">↓ 导出 JSON</button>
      </div>
    </div>

    <!-- 3 Tabs Bar -->
    <div style="display:inline-flex;gap:6px;background:#e2e8f0;padding:5px;border-radius:8px;margin-bottom:16px;flex-wrap:wrap">
      <button
        v-for="tb in tabs"
        :key="tb.key"
        @click="switchTab(tb.key)"
        style="border:none;cursor:pointer;padding:7px 14px;border-radius:6px;font-size:12.5px;transition:all .15s"
        :style="{
          background: activeTab === tb.key ? '#ffffff' : 'transparent',
          color: activeTab === tb.key ? '#1d4ed8' : '#475569',
          fontWeight: activeTab === tb.key ? 700 : 500,
          boxShadow: activeTab === tb.key ? '0 1px 2px rgba(0,0,0,0.08)' : 'none'
        }"
      >
        {{ tb.label }}
      </button>
    </div>

    <!-- Tab 1: MCP 调用日志 (Real DB KPI) -->
    <template v-if="activeTab === 'MCP'">
      <div class="kpi-grid">
        <div class="kpi-card">
          <div style="font-size:12px;color:#6b7280">累计网关调用 (DB 真实)</div>
          <div class="kpi-val" style="color:#1677ff">{{ (kpi.totalCalls || 0).toLocaleString() }}</div>
          <div style="font-size:11px;color:#9ca3af">mcp_audit_log 实时统计</div>
        </div>
        <div class="kpi-card">
          <div style="font-size:12px;color:#6b7280">真实 P99 延迟</div>
          <div class="kpi-val" style="color:#10b981">{{ kpi.p99LatencyMs ?? 0 }}ms</div>
          <div style="font-size:11px;color:#9ca3af">基于历史调用动态计算</div>
        </div>
        <div class="kpi-card">
          <div style="font-size:12px;color:#6b7280">管理操作留痕</div>
          <div class="kpi-val" style="color:#7c3aed">{{ (kpi.opAuditCount || 0).toLocaleString() }}</div>
          <div style="font-size:11px;color:#9ca3af">sys_audit_log 全模块覆盖</div>
        </div>
        <div class="kpi-card">
          <div style="font-size:12px;color:#6b7280">安全拦截 / 异常告警</div>
          <div class="kpi-val" style="color:#f59e0b">{{ (kpi.securityAlertCount || 0).toLocaleString() }}</div>
          <div style="font-size:11px;color:#9ca3af">403 越权 · SoD · 登录失败</div>
        </div>
      </div>

      <div class="card">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;gap:10px;flex-wrap:wrap">
          <strong style="font-size:15px">MCP 全链路调用审计日志 ({{ mcpItems.length }})</strong>
          <div style="display:flex;gap:8px">
            <input v-model="mcpQuery" class="form-input" style="width:240px;padding:6px 10px" placeholder="按 TraceID / MCP / Tool 检索..." @keydown.enter="loadMcp" />
            <button class="btn btn-primary btn-sm" @click="loadMcp">检索</button>
          </div>
        </div>
        <table class="data-table">
          <thead><tr><th>时间</th><th>Trace ID</th><th>MCP / 工具</th><th>调用方 / Agent</th><th>耗时</th><th>状态</th><th>操作</th></tr></thead>
          <tbody>
            <tr v-for="l in mcpPager.pagedItems.value" :key="l.id || l.messageId">
              <td style="white-space:nowrap">{{ l.time }}</td>
              <td><code>{{ l.traceId }}</code></td>
              <td><strong>{{ l.mcpName }}</strong><div style="font-size:11px;color:#6b7280"><code>{{ l.toolName }}</code></div></td>
              <td>{{ l.caller }}<div style="font-size:11px;color:#9ca3af">{{ l.agent }}</div></td>
              <td>{{ l.latencyMs }}ms</td>
              <td><span class="badge" :class="String(l.status).includes('200') ? 'badge-green' : 'badge-amber'">{{ l.status }}</span></td>
              <td><button class="btn-link" @click="activeMcpLog = l">链路详情</button></td>
            </tr>
            <tr v-if="!mcpItems.length">
              <td colspan="7" style="text-align:center;color:#9ca3af;padding:24px">暂无 MCP 调用日志</td>
            </tr>
          </tbody>
        </table>
        <PaginationBar v-model:page="mcpPager.page.value" v-model:page-size="mcpPager.pageSize.value" :total="mcpPager.total.value" :page-sizes="mcpPager.pageSizes" />
      </div>
    </template>

    <!-- Tab 2: 管理操作日志 -->
    <template v-else-if="activeTab === 'OPERATION'">
      <div class="card">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;gap:10px;flex-wrap:wrap">
          <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center">
            <select v-model="sysModule" class="form-select" style="width:auto;min-width:140px;padding:6px 10px;font-size:12.5px" @change="loadSys">
              <option value="">全部模块</option>
              <option value="IAM">IAM</option>
              <option value="MCP">MCP</option>
              <option value="SKILL">SKILL</option>
              <option value="WORKFLOW">WORKFLOW</option>
              <option value="MODEL">MODEL</option>
              <option value="NETWORK">NETWORK</option>
            </select>
            <select v-model="sysRisk" class="form-select" style="width:auto;min-width:120px;padding:6px 10px;font-size:12.5px" @change="loadSys">
              <option value="">全部风险等级</option>
              <option value="HIGH">高风险</option>
              <option value="MEDIUM">中风险</option>
              <option value="LOW">低风险</option>
            </select>
            <input v-model="sysQuery" class="form-input" style="width:240px;padding:6px 10px;font-size:12.5px" placeholder="搜索操作人 / 4A / 动作 / 摘要..." @keydown.enter="loadSys" />
          </div>
          <button class="btn btn-primary btn-sm" @click="loadSys">检索</button>
        </div>

        <table class="data-table">
          <thead><tr><th>时间 / IP</th><th>操作人 (4A)</th><th>模块</th><th>操作动作与变更摘要</th><th>风险</th><th>结果</th><th>详情</th></tr></thead>
          <tbody>
            <tr v-for="l in sysPager.pagedItems.value" :key="l.id">
              <td style="white-space:nowrap;font-size:12px">{{ l.createdAt }}<div style="font-size:11px;color:#9ca3af">{{ l.clientIp }}</div></td>
              <td><strong>{{ l.operatorName }}</strong><div style="font-size:11px;color:#9ca3af"><code>{{ l.operator4a || '-' }}</code></div></td>
              <td><span class="badge badge-blue">{{ l.module }}</span></td>
              <td>
                <div style="font-weight:600;font-size:12.5px"><code>{{ l.action }}</code></div>
                <div style="font-size:12px;color:#4b5563">{{ l.summary }}</div>
              </td>
              <td><span class="badge" :class="riskClass(l.riskLevel)">{{ riskLabel(l.riskLevel) }}</span></td>
              <td><span class="badge" :class="l.result === 'SUCCESS' ? 'badge-green' : 'badge-red'">{{ l.result }}</span></td>
              <td><button class="btn-link" style="font-weight:600" @click="activeSysLog = l">查看 Diff →</button></td>
            </tr>
            <tr v-if="!sysItems.length">
              <td colspan="7" style="text-align:center;color:#9ca3af;padding:24px">暂无管理操作日志，执行开户、变更组织、改权限等操作后将自动落库留痕</td>
            </tr>
          </tbody>
        </table>
        <PaginationBar v-model:page="sysPager.page.value" v-model:page-size="sysPager.pageSize.value" :total="sysPager.total.value" :page-sizes="sysPager.pageSizes" />
      </div>
    </template>

    <!-- Tab 3: 登录、安全拦截与系统异常 -->
    <template v-else-if="activeTab === 'SECURITY'">
      <div class="kpi-grid" style="margin-bottom:14px">
        <div class="kpi-card">
          <div style="font-size:12px;color:#6b7280">登录成功</div>
          <div class="kpi-val" style="color:#10b981">{{ sysStats.loginSuccess || 0 }}</div>
        </div>
        <div class="kpi-card">
          <div style="font-size:12px;color:#6b7280">登录失败</div>
          <div class="kpi-val" style="color:#f59e0b">{{ sysStats.loginFailed || 0 }}</div>
        </div>
        <div class="kpi-card">
          <div style="font-size:12px;color:#6b7280">403 越权 / SoD 拦截</div>
          <div class="kpi-val" style="color:#ef4444">{{ sysStats.securityBlocked || 0 }}</div>
        </div>
        <div class="kpi-card">
          <div style="font-size:12px;color:#6b7280">500 系统异常</div>
          <div class="kpi-val" style="color:#64748b">{{ sysStats.systemErrors || 0 }}</div>
        </div>
      </div>

      <div class="card">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;gap:10px;flex-wrap:wrap">
          <strong style="font-size:15px">登录、安全拦截与系统异常事件 ({{ sysItems.length }})</strong>
          <div style="display:flex;gap:8px">
            <input v-model="sysQuery" class="form-input" style="width:240px;padding:6px 10px;font-size:12.5px" placeholder="搜索账号 / IP / 事件详情..." @keydown.enter="loadSys" />
            <button class="btn btn-primary btn-sm" @click="loadSys">检索</button>
          </div>
        </div>
        <table class="data-table">
          <thead><tr><th>时间 / 来源 IP</th><th>事件类型</th><th>主体账号</th><th>安全事件详情 / 拦截原因</th><th>结果</th><th>详情</th></tr></thead>
          <tbody>
            <tr v-for="l in sysPager.pagedItems.value" :key="l.id">
              <td style="white-space:nowrap;font-size:12px">{{ l.createdAt }}<div style="font-size:11px;color:#9ca3af">{{ l.clientIp }}</div></td>
              <td><code>{{ l.action }}</code></td>
              <td><strong>{{ l.operatorName }}</strong><div style="font-size:11px;color:#9ca3af">{{ l.operator4a || '-' }}</div></td>
              <td style="font-size:12px;color:#374151">{{ l.summary }}<div v-if="l.errorMsg" style="font-size:11px;color:#dc2626">{{ l.errorMsg }}</div></td>
              <td><span class="badge" :class="l.result === 'SUCCESS' ? 'badge-green' : l.result === 'FAILED' ? 'badge-amber' : 'badge-red'">{{ l.result }}</span></td>
              <td><button class="btn-link" @click="activeSysLog = l">详情</button></td>
            </tr>
            <tr v-if="!sysItems.length">
              <td colspan="6" style="text-align:center;color:#9ca3af;padding:24px">暂无安全或异常事件记录</td>
            </tr>
          </tbody>
        </table>
        <PaginationBar v-model:page="sysPager.page.value" v-model:page-size="sysPager.pageSize.value" :total="sysPager.total.value" :page-sizes="sysPager.pageSizes" />
      </div>
    </template>

    <!-- Tab 4: CLI 执行与更新审计 -->
    <template v-else-if="activeTab === 'CLI'">
      <div class="card">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;gap:10px;flex-wrap:wrap">
          <strong style="font-size:15px">⌨ CLI 本地受控 / 云端沙箱与更新审计 ({{ cliAuditItems.length }})</strong>
          <div style="display:flex;gap:8px;align-items:center">
            <select v-model="cliDecision" class="form-select" style="width:160px;padding:6px 8px" @change="loadCliAudits">
              <option value="ALL">全部决策</option>
              <option value="ALLOWED">已放行 (ALLOWED)</option>
              <option value="HITL_APPROVED">高危人工放行</option>
              <option value="BLOCKED">安全拦截 (BLOCKED)</option>
              <option value="FORCE_UPGRADE_REQUIRED">强更拦截</option>
            </select>
            <button class="btn btn-primary btn-sm" @click="loadCliAudits">刷新</button>
          </div>
        </div>
        <table class="data-table">
          <thead><tr><th>时间</th><th>Trace ID</th><th>CLI / 子命令</th><th>执行模式 / 宿主</th><th>调用人 / 版本</th><th>策略判定</th><th>摘要</th></tr></thead>
          <tbody>
            <tr v-for="a in cliAuditPager.pagedItems.value" :key="a.id || a.traceId">
              <td style="white-space:nowrap">{{ a.createdAt }}</td>
              <td><code>{{ a.traceId }}</code></td>
              <td><strong>{{ a.commandName }}</strong> <code>{{ a.subcommand }}</code><div style="font-size:11px;color:#64748b">{{ a.maskedArgs }}</div></td>
              <td><span class="badge badge-emerald">{{ a.execMode }}</span><div style="font-size:11px;color:#64748b">{{ a.clientHost }}</div></td>
              <td style="white-space:nowrap">{{ a.callerName }}<div style="font-size:11px;color:#64748b">{{ a.clientCliVersion || '—' }}</div></td>
              <td>
                <span class="badge" :class="a.policyDecision === 'ALLOWED' || a.policyDecision === 'HITL_APPROVED' ? 'badge-green' : 'badge-red'">{{ a.policyDecision }}</span>
              </td>
              <td style="font-size:11.5px;color:#475569;max-width:260px">{{ a.outputSummary }}</td>
            </tr>
            <tr v-if="!cliAuditItems.length">
              <td colspan="7" style="text-align:center;color:#94a3b8;padding:24px">暂无 CLI 执行审计记录</td>
            </tr>
          </tbody>
        </table>
        <PaginationBar v-model:page="cliAuditPager.page.value" v-model:page-size="cliAuditPager.pageSize.value" :total="cliAuditPager.total.value" :page-sizes="cliAuditPager.pageSizes" />
      </div>
    </template>

    <!-- MCP 调用链路详情抽屉 -->
    <div v-if="activeMcpLog" class="drawer-backdrop" @click.self="activeMcpLog = null">
      <div class="drawer">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:16px">
          <h3>全链路调用审计详情</h3>
          <button class="btn-link" @click="activeMcpLog = null">✕ 关闭</button>
        </div>
        <div style="font-size:13px;display:flex;flex-direction:column;gap:8px;margin-bottom:16px">
          <div><strong>Trace ID：</strong><code>{{ activeMcpLog.traceId }}</code></div>
          <div><strong>Message ID：</strong><code>{{ activeMcpLog.messageId }}</code></div>
          <div><strong>时间：</strong>{{ activeMcpLog.time }}</div>
          <div><strong>MCP / 工具：</strong>{{ activeMcpLog.mcpName }} → <code>{{ activeMcpLog.toolName }}</code></div>
          <div><strong>调用方：</strong>{{ activeMcpLog.caller }} · {{ activeMcpLog.agent }}</div>
        </div>
        <h4 style="font-size:13px;margin-bottom:6px">脱敏后请求入参</h4>
        <pre class="code-block" style="margin-bottom:14px">{{ activeMcpLog.reqSummary }}</pre>
        <h4 style="font-size:13px;margin-bottom:6px">脱敏后响应摘要</h4>
        <pre class="code-block">{{ activeMcpLog.respSummary }}</pre>
      </div>
    </div>

    <!-- 管理操作与安全事件详情抽屉（Before / After Diff） -->
    <div v-if="activeSysLog" class="drawer-backdrop" @click.self="activeSysLog = null">
      <div class="drawer" style="width:620px;max-width:95vw">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px">
          <h3 style="margin:0">审计详情 · 变更前后 Diff</h3>
          <button class="btn-link" @click="activeSysLog = null">✕ 关闭</button>
        </div>

        <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;padding:12px 14px;margin-bottom:14px;font-size:12.5px;display:flex;flex-direction:column;gap:6px">
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
            <span class="badge badge-blue">{{ activeSysLog.module }}</span>
            <strong><code>{{ activeSysLog.action }}</code></strong>
            <span class="badge" :class="activeSysLog.result === 'SUCCESS' ? 'badge-green' : 'badge-red'">{{ activeSysLog.result }}</span>
            <span class="badge" :class="riskClass(activeSysLog.riskLevel)">{{ riskLabel(activeSysLog.riskLevel) }}</span>
          </div>
          <div><strong>Trace ID：</strong><code>{{ activeSysLog.traceId }}</code> &nbsp;|&nbsp; <strong>时间：</strong>{{ activeSysLog.createdAt }}</div>
          <div><strong>操作人：</strong>{{ activeSysLog.operatorName }} (<code>{{ activeSysLog.operator4a || '-' }}</code>) &nbsp;|&nbsp; <strong>来源 IP：</strong>{{ activeSysLog.clientIp }}</div>
          <div v-if="activeSysLog.targetName || activeSysLog.requestPath"><strong>目标对象：</strong>{{ activeSysLog.targetType }} / {{ activeSysLog.targetName || activeSysLog.requestPath }}</div>
          <div><strong>摘要：</strong>{{ activeSysLog.summary }}</div>
          <div v-if="activeSysLog.errorMsg" style="color:#dc2626"><strong>错误信息：</strong>{{ activeSysLog.errorMsg }}</div>
        </div>

        <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px;margin-bottom:14px">
          <div style="background:#fef2f2;border:1px solid #fecaca;border-radius:8px;padding:10px 12px">
            <div style="font-size:12px;font-weight:700;color:#b91c1c;margin-bottom:6px">变更前 (Before)</div>
            <pre style="margin:0;font-size:11.5px;white-space:pre-wrap;word-break:break-all;color:#7f1d1d">{{ activeSysLog.beforeSnapshot || '（无变更前快照）' }}</pre>
          </div>
          <div style="background:#ecfdf5;border:1px solid #a7f3d0;border-radius:8px;padding:10px 12px">
            <div style="font-size:12px;font-weight:700;color:#047857;margin-bottom:6px">变更后 (After)</div>
            <pre style="margin:0;font-size:11.5px;white-space:pre-wrap;word-break:break-all;color:#065f46">{{ activeSysLog.afterSnapshot || '（无变更后快照）' }}</pre>
          </div>
        </div>

        <div style="background:#eff6ff;border:1px solid #bfdbfe;color:#1e40af;border-radius:8px;padding:10px 12px;font-size:11.5px;line-height:1.5">
          <strong>合规与脱敏保障：</strong>敏感字段（password / apiKey / token / secret）在落库前已自动掩码为 <code>******</code>；全站不提供日志删除或修改接口，满足只读审计合规要求。
        </div>
      </div>
    </div>
  </ConsoleShell>
</template>

<script setup>
import { ref, onMounted } from "vue";
import ConsoleShell from "../components/ConsoleShell.vue";
import PaginationBar from "../components/PaginationBar.vue";
import { usePagination } from "../composables/usePagination.js";
import { api, toast } from "../api.js";

const tabs = [
  { key: "MCP", label: "MCP 调用日志 (实时)" },
  { key: "OPERATION", label: "管理操作日志 (全模块留痕)" },
  { key: "SECURITY", label: "登录、安全拦截与系统异常" },
  { key: "CLI", label: "CLI 执行与更新审计" },
];

const activeTab = ref("MCP");
const kpi = ref({});
const mcpItems = ref([]);
const mcpQuery = ref("");
const activeMcpLog = ref(null);
const mcpPager = usePagination(mcpItems, { pageSize: 10 });

const sysItems = ref([]);
const sysStats = ref({});
const sysModule = ref("");
const sysRisk = ref("");
const sysQuery = ref("");
const activeSysLog = ref(null);
const sysPager = usePagination(sysItems, { pageSize: 10 });
const cliAuditItems = ref([]);
const cliDecision = ref("ALL");
const cliAuditPager = usePagination(cliAuditItems, { pageSize: 10 });

function riskLabel(r) {
  if (r === "HIGH") return "高风险";
  if (r === "MEDIUM") return "中风险";
  return "低风险";
}
function riskClass(r) {
  if (r === "HIGH") return "badge-red";
  if (r === "MEDIUM") return "badge-amber";
  return "badge-gray";
}

async function loadMcp() {
  const r = await api(`/api/v1/console/audit/logs?q=${encodeURIComponent(mcpQuery.value)}`);
  kpi.value = r.kpi || {};
  mcpItems.value = r.items || [];
  mcpPager.resetPage();
}

async function loadSys() {
  const params = new URLSearchParams({
    tab: activeTab.value === "SECURITY" ? "SECURITY" : "OPERATION",
    module: sysModule.value,
    riskLevel: sysRisk.value,
    q: sysQuery.value,
  });
  const r = await api(`/api/v1/console/audit/sys-logs?${params.toString()}`);
  sysItems.value = r.items || [];
  sysStats.value = r.stats || {};
  sysPager.resetPage();
}

async function loadCliAudits() {
  const r = await api(`/api/v1/console/cli-audits?decision=${encodeURIComponent(cliDecision.value)}`);
  cliAuditItems.value = r.items || [];
  cliAuditPager.resetPage();
}

function switchTab(k) {
  activeTab.value = k;
  if (k === "MCP") loadMcp();
  else if (k === "CLI") loadCliAudits();
  else loadSys();
}

function downloadFile(content, filename, mime) {
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([content], { type: mime }));
  a.download = filename;
  a.click();
}

function exportCsv() {
  if (activeTab.value === "MCP") {
    const csv = ["time,traceId,messageId,mcpCode,toolName,caller,agent,latencyMs,status",
      ...mcpItems.value.map((l) => `${l.time},${l.traceId},${l.messageId},${l.mcpCode},${l.toolName},"${l.caller}","${l.agent}",${l.latencyMs},"${l.status}"`)].join("\n");
    downloadFile(csv, "mcp_audit_logs.csv", "text/csv;charset=utf-8;");
  } else {
    const csv = ["createdAt,traceId,category,module,action,operatorName,operator4a,clientIp,riskLevel,result,summary",
      ...sysItems.value.map((l) => `"${l.createdAt}","${l.traceId}","${l.category}","${l.module}","${l.action}","${l.operatorName}","${l.operator4a}","${l.clientIp}","${l.riskLevel}","${l.result}","${String(l.summary || "").replace(/"/g, '""')}"`)].join("\n");
    downloadFile(csv, `sys_audit_logs_${activeTab.value.toLowerCase()}.csv`, "text/csv;charset=utf-8;");
  }
  toast("✓ 已导出脱敏审计报告 CSV");
}

function exportJson() {
  const data = activeTab.value === "MCP" ? mcpItems.value : sysItems.value;
  downloadFile(JSON.stringify(data, null, 2), `audit_logs_${activeTab.value.toLowerCase()}.json`, "application/json;charset=utf-8;");
  toast("✓ 已导出脱敏审计报告 JSON");
}

onMounted(loadMcp);
</script>
