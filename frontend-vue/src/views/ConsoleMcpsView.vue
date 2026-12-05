<template>
  <ConsoleShell>
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:16px">
      <h2 style="font-size:20px">MCP 服务生命周期管理</h2>
      <div style="display:flex;gap:10px">
        <button class="btn btn-outline" @click="router.push('/console/c03')">⚡ 存量 API 零代码封装</button>
        <button class="btn btn-outline" @click="router.push('/console/c07')">⚙ 调整 BPMN 审批流</button>
        <button class="btn btn-primary" @click="openCreate">+ 新增 MCP 服务</button>
      </div>
    </div>

    <div v-if="showCreate" class="card" style="margin-bottom:18px">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px">
        <strong style="font-size:15px;color:#0f3d8a">新增 MCP 服务（提交后自动匹配 BPMN 2.0 审批流程）</strong>
        <button class="btn btn-secondary btn-sm" @click="showCreate = false">收起</button>
      </div>

      <div v-if="previewWf?.workflow" style="background:#eff6ff;border:1px solid #bfdbfe;border-radius:8px;padding:10px 14px;margin-bottom:14px;display:flex;justify-content:space-between;align-items:center">
        <div style="font-size:12px;color:#0f3d8a">
          <span class="badge badge-blue">命中 BPMN 2.0 审批流</span>
          <strong style="margin-left:6px">{{ previewWf.workflow.name }} (v{{ previewWf.workflow.version }})</strong>
          <span style="margin-left:6px;color:#4b5563">· {{ previewWf.matchedBy }}</span>
          <div style="margin-top:4px">审批链路：<strong>{{ previewWf.workflow.chainPreview }}</strong></div>
        </div>
        <button class="btn btn-outline btn-sm" @click="router.push('/console/c07')">调整流程 →</button>
      </div>

      <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:12px">
        <div class="form-group">
          <label class="form-label">* 所属应用</label>
          <select v-model="form.appCode" class="form-select" @change="refreshPreview">
            <option v-for="a in apps" :key="a.appCode" :value="a.appCode">{{ a.appCode }} · {{ a.appName }}</option>
          </select>
        </div>
        <div class="form-group"><label class="form-label">* MCP 英文名</label><input v-model="form.nameEn" class="form-input" placeholder="如：crm-insight-mcp" /></div>
        <div class="form-group"><label class="form-label">* MCP 中文名</label><input v-model="form.nameCn" class="form-input" placeholder="如：客户洞察分析 MCP" /></div>
      </div>

      <div style="display:flex;gap:12px;align-items:center;margin-bottom:12px">
        <span class="form-label" style="margin:0">* 调用模式：</span>
        <button class="pill" :class="{ active: form.invokeMode === 'REMOTE' }" @click="form.invokeMode = 'REMOTE'; refreshPreview()">Remote 远程网关</button>
        <button class="pill" :class="{ active: form.invokeMode === 'LOCAL' }" @click="form.invokeMode = 'LOCAL'; refreshPreview()">Local 本地制品</button>
        <button class="btn btn-outline btn-sm" style="margin-left:auto" @click="probeTools">⚡ 自动探测后端 Tools</button>
      </div>

      <div v-if="form.tools.length" style="margin-bottom:12px">
        <div v-for="t in form.tools" :key="t.toolName" style="padding:8px 12px;background:#f8fafc;border-radius:6px;margin-bottom:6px;display:flex;justify-content:space-between;font-size:12px">
          <span><strong>{{ t.toolCnName }}</strong> (<code>{{ t.toolName }}</code>) — {{ t.desc }}</span>
          <span class="badge" :class="t.riskLevel === 'HIGH_RISK' ? 'badge-red' : 'badge-green'">{{ t.riskLevel }}</span>
        </div>
      </div>

      <div style="display:flex;justify-content:flex-end;gap:10px">
        <button class="btn btn-secondary" @click="submitMcp('DRAFT')">保存草稿</button>
        <button class="btn btn-primary" @click="submitMcp('SUBMIT')">提交并触发 BPMN 审批 →</button>
      </div>
    </div>

    <div class="card" style="padding:0;overflow:hidden">
      <table class="data-table">
        <thead><tr><th>服务编码</th><th>MCP 服务名称</th><th>模式</th><th>状态</th><th>广场上架</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="m in mcps" :key="m.mcpCode">
            <td><code>{{ m.mcpCode }}</code></td>
            <td><strong>{{ m.nameCn }}</strong><div style="font-size:11px;color:#9ca3af">{{ m.nameEn }}</div></td>
            <td>{{ m.invokeMode }}</td>
            <td><span class="badge" :class="m.status === 'PUBLISHED' ? 'badge-green' : m.status === 'PUBLISHING' ? 'badge-amber' : 'badge-blue'">{{ m.status }}</span></td>
            <td><span class="badge" :class="m.marketStatus === 'LISTED' ? 'badge-green' : 'badge-gray'">{{ m.marketStatus === 'LISTED' ? '已上架' : '未上架' }}</span></td>
            <td>
              <button class="btn-link" @click="router.push(`/portal/mcp/${m.mcpCode}`)">详情</button>
              <button v-if="m.status === 'DRAFT' || m.status === 'CREATED'" class="btn-link" @click="act(m.mcpCode, 'publish')">提交审批</button>
              <button v-if="m.status === 'PUBLISHED' && m.marketStatus !== 'LISTED'" class="btn-link" @click="act(m.mcpCode, 'list')">上架</button>
              <button v-if="m.marketStatus === 'LISTED'" class="btn-link" @click="act(m.mcpCode, 'unlist')">下架</button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </ConsoleShell>
</template>

<script setup>
import { ref, reactive, onMounted } from "vue";
import { useRouter } from "vue-router";
import ConsoleShell from "../components/ConsoleShell.vue";
import { api, toast } from "../api.js";

const router = useRouter();
const mcps = ref([]);
const apps = ref([]);
const showCreate = ref(false);
const previewWf = ref(null);
const form = reactive({ appCode: "00601001", nameEn: "", nameCn: "", invokeMode: "REMOTE", endpoint: "https://new-mcp.app.corp.internal:8443/mcp", tools: [] });

async function load() {
  const [mRes, aRes] = await Promise.all([api("/api/v1/console/mcps"), api("/api/v1/console/orgs-apps")]);
  mcps.value = mRes.items || [];
  apps.value = aRes.apps || [];
}

async function openCreate() {
  showCreate.value = true;
  await refreshPreview();
}

async function refreshPreview() {
  previewWf.value = await api("/api/v1/workflows/preview-match", {
    method: "POST",
    body: { appCode: form.appCode, invokeMode: form.invokeMode },
  }).catch(() => null);
}

async function probeTools() {
  const r = await api("/api/v1/console/mcps/probe-tools", { method: "POST", body: { endpoint: form.endpoint } });
  form.tools = r.tools || [];
  toast(`✓ 自动探测到 ${form.tools.length} 个 Tools（含高危工具将自动走高危审批分支）`);
}

async function submitMcp(action) {
  const r = await api("/api/v1/console/mcps", { method: "POST", body: { ...form, action } });
  toast(r.message);
  showCreate.value = false;
  form.tools = [];
  await load();
  if (action === "SUBMIT") router.push("/console/c04");
}

async function act(code, a) {
  const r = await api(`/api/v1/console/mcps/${code}/${a}`, { method: "POST" });
  toast(r.message);
  await load();
}

onMounted(load);
</script>
