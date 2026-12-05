<template>
  <ConsoleShell>
    <div style="display:flex;justify-content:space-between;align-items:flex-start;margin-bottom:14px">
      <div>
        <div style="display:flex;align-items:center;gap:10px">
          <h2 style="font-size:20px">审批流程设计器 (BPMN 2.0)</h2>
          <span class="badge badge-green">● {{ dbStatus?.engine || "MySQL (Spring Boot + MyBatis-Plus)" }}</span>
        </div>
        <div style="font-size:12px;color:#6b7280;margin-top:4px">
          Vue 3 + 开源 <code>bpmn-io/bpmn-js</code>，支持不同用户、服务机构按需定制 MCP 插件创建与发布审批流
        </div>
      </div>
      <div style="display:flex;gap:10px">
        <input ref="fileInput" type="file" accept=".bpmn,.xml" style="display:none" @change="onImportFile" />
        <button class="btn btn-outline" @click="fileInput?.click()">↑ 导入 .bpmn 文件</button>
        <button class="btn btn-primary" @click="showNew = true">+ 新建审批流程</button>
      </div>
    </div>

    <div style="background:#eff6ff;border:1px solid #bfdbfe;border-radius:8px;padding:10px 14px;margin-bottom:14px;display:flex;align-items:center;gap:10px;font-size:12px;color:#0f3d8a">
      <span class="badge badge-blue">路由匹配优先级</span>
      <span><strong>1. 用户/应用自定义流</strong> &gt; <strong>2. 所属服务机构默认流</strong> &gt; <strong>3. 业务分类流</strong> &gt; <strong>4. 平台全局默认流</strong></span>
    </div>

    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px;gap:10px;flex-wrap:wrap">
      <div style="display:flex;gap:8px;flex-wrap:wrap">
        <button class="pill" :class="{ active: scopeTab === 'ALL' }" @click="scopeTab = 'ALL'">全部流程 ({{ items.length }})</button>
        <button class="pill" :class="{ active: scopeTab === 'USER' }" @click="scopeTab = 'USER'">我的自定义 ({{ items.filter(x => x.scopeType === 'USER').length }})</button>
        <button class="pill" :class="{ active: scopeTab === 'ORG_00601' }" @click="scopeTab = 'ORG_00601'">机构 00601 ({{ items.filter(x => x.scopeType === 'ORG' && x.scopeId === '00601').length }})</button>
        <button class="pill" :class="{ active: scopeTab === 'ORG_57101' }" @click="scopeTab = 'ORG_57101'">机构 57101 ({{ items.filter(x => x.scopeType === 'ORG' && x.scopeId === '57101').length }})</button>
        <button class="pill" :class="{ active: scopeTab === 'GLOBAL' }" @click="scopeTab = 'GLOBAL'">平台全局 ({{ items.filter(x => x.scopeType === 'GLOBAL').length }})</button>
      </div>
      <input v-model="query" class="form-input" style="width:240px;padding:6px 10px" placeholder="搜索流程名称 / Key..." />
    </div>

    <div class="card" style="padding:0;overflow:hidden;margin-bottom:18px">
      <table class="data-table">
        <thead>
          <tr>
            <th>流程名称与标识</th>
            <th>适用范围</th>
            <th>版本与状态</th>
            <th>BPMN 2.0 审批链路预览</th>
            <th>在途工单</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="w in filtered" :key="w.id">
            <td>
              <strong>{{ w.name }}</strong>
              <span v-if="w.isDefault" class="badge badge-blue" style="margin-left:6px">默认</span>
              <div style="font-size:11px;color:#9ca3af"><code>{{ w.processKey }}</code> · {{ w.createdByName }}</div>
            </td>
            <td>
              <span class="badge" :class="w.scopeType === 'GLOBAL' ? 'badge-blue' : w.scopeType === 'ORG' ? 'badge-purple' : 'badge-amber'">{{ w.scopeLabel }}</span>
            </td>
            <td>
              <span class="badge" :class="w.status === 'ACTIVE' ? 'badge-green' : 'badge-gray'">v{{ w.version }} · {{ w.status === 'ACTIVE' ? '生效中' : '草稿' }}</span>
            </td>
            <td style="max-width:300px;font-size:12px;color:#374151">{{ w.chainPreview }}</td>
            <td><strong :style="{ color: w.inFlightCount ? '#1677ff' : '#6b7280' }">{{ w.inFlightCount || 0 }} 单</strong></td>
            <td style="white-space:nowrap">
              <button class="btn-link" style="font-weight:600" @click="router.push(`/console/c07/${w.id}`)">设计流程</button>
              <button class="btn-link" @click="cloneWf(w)">复制模板</button>
              <button v-if="w.status === 'ACTIVE' && !w.isDefault" class="btn-link" @click="setDef(w.id)">设为默认</button>
              <button v-if="w.status === 'DRAFT'" class="btn-link" @click="quickPub(w.id)">发布启用</button>
              <button class="btn-link" @click="exportWf(w.id)">导出 .bpmn</button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:14px">
      <div class="card" style="padding:14px 16px">
        <strong>模板 1 · 标准多级审批流</strong>
        <p style="font-size:12px;color:#6b7280;margin:6px 0 10px">机构初审 → Remote/Local 分流 → 自动探测/安全扫描 → 技术复核 → 自动上架</p>
        <button class="btn-link" @click="createFromTpl('STANDARD', '标准多级审批流 (自定义)')">基于此模板创建 →</button>
      </div>
      <div class="card" style="padding:14px 16px">
        <strong>模板 2 · 高危 HITL 双人会签流</strong>
        <p style="font-size:12px;color:#6b7280;margin:6px 0 10px">检测含高危工具时触发并行网关：技术审核员 + 4步网关连通探测会签放行</p>
        <button class="btn-link" @click="createFromTpl('HIGHRISK', '高危 HITL 双人会签流 (自定义)')">基于此模板创建 →</button>
      </div>
      <div class="card" style="padding:14px 16px">
        <strong>模板 3 · 轻量快速单签流</strong>
        <p style="font-size:12px;color:#6b7280;margin:6px 0 10px">适用于非高危内部效率工具：指定审批人单签 + 4步网关连通探测自动发布</p>
        <button class="btn-link" @click="createFromTpl('LITE', '轻量快速单签流 (自定义)')">基于此模板创建 →</button>
      </div>
    </div>

    <div v-if="showNew" class="backdrop" @click.self="showNew = false">
      <div class="modal">
        <h3 style="margin-bottom:14px">新建 BPMN 2.0 审批流程</h3>
        <div class="form-group"><label class="form-label">* 流程名称</label><input v-model="newForm.name" class="form-input" placeholder="如：营销插件快速审批流" /></div>
        <div class="form-group">
          <label class="form-label">* 适用作用域</label>
          <select v-model="newForm.scope" class="form-select">
            <option value="USER:u_zhangwei">个人自定义 (张伟)</option>
            <option value="ORG:00601">服务机构 · 00601 信息技术中心</option>
            <option value="ORG:57101">服务机构 · 57101 浙江中台</option>
            <option value="GLOBAL:ALL">平台全局默认流</option>
          </select>
        </div>
        <div class="form-group">
          <label class="form-label">* 初始 BPMN 2.0 模板</label>
          <select v-model="newForm.template" class="form-select">
            <option value="STANDARD">模板 1 · 标准多级审批流</option>
            <option value="HIGHRISK">模板 2 · 高危 HITL 双人会签流</option>
            <option value="LITE">模板 3 · 轻量快速单签流</option>
          </select>
        </div>
        <div style="display:flex;justify-content:flex-end;gap:10px;margin-top:16px">
          <button class="btn btn-secondary" @click="showNew = false">取消</button>
          <button class="btn btn-primary" @click="submitNew">创建并进入画布</button>
        </div>
      </div>
    </div>
  </ConsoleShell>
</template>

<script setup>
import { ref, computed, onMounted } from "vue";
import { useRouter } from "vue-router";
import ConsoleShell from "../components/ConsoleShell.vue";
import { api, toast } from "../api.js";

const router = useRouter();
const items = ref([]);
const dbStatus = ref(null);
const scopeTab = ref("ALL");
const query = ref("");
const showNew = ref(false);
const fileInput = ref(null);
const newForm = ref({ name: "", scope: "USER:u_zhangwei", template: "STANDARD" });

const filtered = computed(() => items.value.filter((w) => {
  if (scopeTab.value === "USER" && w.scopeType !== "USER") return false;
  if (scopeTab.value === "ORG_00601" && !(w.scopeType === "ORG" && w.scopeId === "00601")) return false;
  if (scopeTab.value === "ORG_57101" && !(w.scopeType === "ORG" && w.scopeId === "57101")) return false;
  if (scopeTab.value === "GLOBAL" && w.scopeType !== "GLOBAL") return false;
  if (query.value && !w.name.toLowerCase().includes(query.value.toLowerCase()) && !w.processKey.toLowerCase().includes(query.value.toLowerCase())) return false;
  return true;
}));

async function load() {
  const res = await api("/api/v1/workflows");
  items.value = res.items || [];
  dbStatus.value = res.dbStatus;
}

async function submitNew() {
  try {
    const [scopeType, scopeId] = newForm.value.scope.split(":");
    const r = await api("/api/v1/workflows", {
      method: "POST",
      body: { name: newForm.value.name || "新建审批流程", scopeType, scopeId, template: newForm.value.template },
    });
    showNew.value = false;
    toast(r.message);
    router.push(`/console/c07/${r.workflow.id}`);
  } catch (e) { toast(e.message); }
}

async function cloneWf(w) {
  try {
    const r = await api("/api/v1/workflows", { method: "POST", body: { name: `${w.name} (副本)`, scopeType: "USER", cloneFromId: w.id } });
    toast(r.message);
    router.push(`/console/c07/${r.workflow.id}`);
  } catch (e) { toast(e.message); }
}

async function createFromTpl(template, name) {
  try {
    const r = await api("/api/v1/workflows", { method: "POST", body: { name, scopeType: "USER", template } });
    toast(r.message);
    router.push(`/console/c07/${r.workflow.id}`);
  } catch (e) { toast(e.message); }
}

async function setDef(id) {
  const r = await api(`/api/v1/workflows/${id}/set-default`, { method: "POST" });
  toast(r.message);
  await load();
}

async function quickPub(id) {
  try {
    const r = await api(`/api/v1/workflows/${id}/publish`, { method: "POST", body: { setDefault: false } });
    toast(r.message);
    await load();
  } catch (e) { toast(e.message); }
}

async function exportWf(id) {
  const { workflow } = await api(`/api/v1/workflows/${id}`);
  const blob = new Blob([workflow.bpmnXml], { type: "application/xml" });
  const a = document.createElement("a");
  a.href = URL.createObjectURL(blob);
  a.download = `${workflow.processKey}_v${workflow.version}.bpmn`;
  a.click();
  toast(`已导出 ${workflow.processKey}_v${workflow.version}.bpmn`);
}

async function onImportFile(e) {
  const f = e.target.files?.[0];
  if (!f) return;
  const bpmnXml = await f.text();
  const r = await api("/api/v1/workflows", { method: "POST", body: { name: f.name.replace(/\.(bpmn|xml)$/i, ""), scopeType: "USER", bpmnXml } });
  toast(r.message);
  router.push(`/console/workflows/${r.workflow.id}`);
}

onMounted(load);
</script>
