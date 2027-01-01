<template>
  <ConsoleShell>
    <div style="display:flex;justify-content:space-between;align-items:flex-start;margin-bottom:14px;gap:10px;flex-wrap:wrap">
      <div>
        <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap">
          <h2 style="font-size:20px;margin:0">审批流程治理与 BPMN 2.0 设计器</h2>
          <span class="badge badge-blue">两层极简路由 · 分类红线 &gt; 机构特例 &gt; 全局默认</span>
        </div>
        <div style="font-size:12px;color:#6b7280;margin-top:4px">
          内置动态角色路由（1 张图通吃全公司）；仅需维护全局默认主图与少数例外覆盖规则，支持一键启停与当场模拟验证。
        </div>
      </div>
      <div style="display:flex;gap:10px;flex-wrap:wrap">
        <input ref="fileInput" type="file" accept=".bpmn,.xml" style="display:none" @change="onImportFile" />
        <button class="btn btn-outline btn-sm" @click="router.push('/console/c14')">渠道连接器</button>
        <button class="btn btn-outline btn-sm" @click="fileInput?.click()">↑ 导入 .bpmn</button>
        <button class="btn btn-primary btn-sm" @click="openNewModal">+ 新建例外 / 审批流程</button>
      </div>
    </div>

    <!-- 内置路由命中测试器 -->
    <div class="card" style="border:1px solid #93c5fd;margin-bottom:16px;padding:14px 16px">
      <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;margin-bottom:10px">
        <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
          <strong style="font-size:13.5px;color:#1e40af">⚡ 路由命中测试器</strong>
          <select v-model="sim.triggerEvent" class="form-select" style="width:auto;padding:5px 10px;font-size:12px" @change="runSimulate">
            <option value="MCP_CREATE_PUBLISH">业务：MCP 发布审批</option>
            <option value="MCP_FORMAL_GRANT">业务：MCP 正式授权</option>
            <option value="SKILL_PUBLISH">业务：Skill 上架审批</option>
            <option value="NET_POLICY_APPROVAL">业务：网络开通与外联放行</option>
          </select>
          <select v-model="sim.appCode" class="form-select" style="width:auto;min-width:190px;padding:5px 10px;font-size:12px" @change="runSimulate">
            <option v-for="a in apps" :key="a.appCode" :value="a.appCode">应用：{{ a.appCode }} · {{ a.appName }}</option>
          </select>
          <select v-model="sim.categoryId" class="form-select" style="width:auto;min-width:160px;padding:5px 10px;font-size:12px" @change="runSimulate">
            <option v-for="c in categories" :key="c.id" :value="c.id">分类：{{ c.name }}</option>
          </select>
          <label style="display:inline-flex;align-items:center;gap:5px;font-size:12px;color:#b91c1c;background:#fef2f2;border:1px solid #fecaca;padding:4px 8px;border-radius:6px;cursor:pointer">
            <input type="checkbox" v-model="sim.hasHighRiskTool" @change="runSimulate" />
            <span>含高危 Tool</span>
          </label>
        </div>
        <button class="btn btn-primary btn-sm" @click="runSimulate">测试命中</button>
      </div>

      <div v-if="simResult?.workflow" style="background:#ecfdf5;border:1px solid #a7f3d0;border-radius:8px;padding:10px 12px;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap">
        <div style="font-size:12px;color:#065f46">
          <div>
            <strong>✓ 命中流程：{{ simResult.workflow.name }} (v{{ simResult.workflow.version }})</strong>
            <span style="margin-left:10px">链路：{{ simResult.workflow.chainPreview }}</span>
          </div>
          <div v-if="simResult.branchHint" style="font-size:11.5px;color:#047857;margin-top:3px">{{ simResult.branchHint }}</div>
        </div>
        <span class="badge badge-green">{{ simResult.matchedBy }}</span>
      </div>
    </div>

    <!-- 分组 1：平台全局默认流 -->
    <div class="card" style="margin-bottom:16px">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px">
        <strong style="font-size:14.5px">1. 平台全局默认流（兜底主图 · 覆盖 90% 常规场景，动态按角色找审批人）</strong>
        <span class="badge badge-blue">共 {{ globalFlows.length }} 条</span>
      </div>
      <div style="display:flex;flex-direction:column;gap:8px">
        <div v-for="w in globalPager.pagedItems.value" :key="w.id"
             style="padding:11px 14px;background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap">
          <div style="min-width:0;flex:1">
            <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:4px">
              <strong>{{ w.name }}</strong>
              <span class="badge badge-blue">{{ triggerLabel(w.triggerEvent) }}</span>
              <span class="badge" :class="w.status === 'ACTIVE' ? 'badge-green' : 'badge-gray'">v{{ w.version }} · {{ w.status === 'ACTIVE' ? '生效中' : '已停用' }}</span>
              <span v-if="w.isDefault" class="badge badge-green">全局默认</span>
            </div>
            <div style="font-size:12px;color:#64748b">{{ w.chainPreview }}</div>
          </div>
          <div style="display:flex;gap:10px;align-items:center;white-space:nowrap">
            <button class="btn-link" style="font-weight:600" @click="router.push(`/console/c07/${w.id}`)">设计画布</button>
            <button v-if="w.status === 'ACTIVE' && !w.isDefault" class="btn-link" @click="setDef(w.id)">设为默认</button>
            <button class="btn-link" @click="exportWf(w.id)">导出 .bpmn</button>
          </div>
        </div>
      </div>
      <PaginationBar v-model:page="globalPager.page.value" v-model:page-size="globalPager.pageSize.value" :total="globalPager.total.value" :page-sizes="globalPager.pageSizes" compact />
    </div>

    <!-- 分组 2：例外覆盖规则 -->
    <div class="card" style="margin-bottom:16px">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;gap:10px;flex-wrap:wrap">
        <strong style="font-size:14.5px">2. 例外覆盖规则（按需配置 · 优先级：分类红线 &gt; 服务机构特例 · 一键启停）</strong>
        <div style="display:flex;gap:8px;align-items:center">
          <input v-model="query" class="form-input" style="width:210px;padding:5px 10px;font-size:12px" placeholder="搜索例外流程名称..." />
          <span class="badge badge-amber">{{ exceptionFlows.filter(x => x.status === 'ACTIVE').length }} 条生效中</span>
        </div>
      </div>
      <div v-if="exceptionFlows.length" style="display:flex;flex-direction:column;gap:8px">
        <div v-for="w in exceptionPager.pagedItems.value" :key="w.id"
             style="padding:11px 14px;border:1px solid #e2e8f0;border-radius:8px;display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap"
             :style="{ background: w.status === 'ACTIVE' ? '#ffffff' : '#f8fafc' }">
          <div style="min-width:0;flex:1">
            <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:4px">
              <strong :style="{ color: w.status === 'ACTIVE' ? '#0f172a' : '#64748b' }">{{ w.name }}</strong>
              <span class="badge" :class="w.scopeType === 'CATEGORY' ? 'badge-red' : w.scopeType === 'ORG' ? 'badge-purple' : 'badge-gray'">
                {{ w.scopeType === 'CATEGORY' ? '分类红线' : w.scopeType === 'ORG' ? '机构特例' : '历史规则' }} · {{ w.scopeLabel }}
              </span>
              <span class="badge" :class="w.status === 'ACTIVE' ? 'badge-green' : 'badge-gray'">v{{ w.version }} · {{ w.status === 'ACTIVE' ? '生效中' : '已停用' }}</span>
            </div>
            <div style="font-size:12px;color:#64748b">{{ w.chainPreview }}</div>
          </div>
          <div style="display:flex;gap:10px;align-items:center;white-space:nowrap">
            <button class="btn-link" style="font-weight:600" @click="router.push(`/console/c07/${w.id}`)">设计画布</button>
            <button class="btn btn-sm" :class="w.status === 'ACTIVE' ? 'btn-secondary' : 'btn-outline'" @click="toggleWf(w)">
              {{ w.status === 'ACTIVE' ? '停用' : '启用' }}
            </button>
            <button class="btn-link" @click="cloneWf(w)">复制</button>
            <button v-if="w.status !== 'ACTIVE' || w.scopeType === 'USER'" class="btn-link danger" @click="deleteWf(w)">删除</button>
            <button class="btn-link" @click="exportWf(w.id)">导出 .bpmn</button>
          </div>
        </div>
        <PaginationBar v-model:page="exceptionPager.page.value" v-model:page-size="exceptionPager.pageSize.value" :total="exceptionPager.total.value" :page-sizes="exceptionPager.pageSizes" />
      </div>
      <div v-else style="text-align:center;color:#9ca3af;padding:20px;font-size:12.5px">
        暂无例外覆盖规则，所有业务将统一走上方平台全局默认流
      </div>
    </div>

    <!-- 新建例外 / 审批流程弹窗 (C07-M1) -->
    <div v-if="showNew" class="backdrop" @click.self="showNew = false">
      <div class="modal" style="max-width:560px">
        <h3 style="margin-bottom:14px">新建例外 / BPMN 2.0 审批流程</h3>
        <div class="form-group">
          <label class="form-label">* 流程名称</label>
          <input v-model="newForm.name" class="form-input" placeholder="如：财务合规类 MCP 双签严审流" />
        </div>
        <div class="form-group">
          <label class="form-label">* 适用业务动作</label>
          <select v-model="newForm.triggerEvent" class="form-select" @change="onTriggerChange">
            <option value="MCP_CREATE_PUBLISH">MCP 发布上架审批 (MCP_CREATE_PUBLISH)</option>
            <option value="MCP_FORMAL_GRANT">MCP 正式授权审批 (MCP_FORMAL_GRANT)</option>
            <option value="SKILL_PUBLISH">Skill 上架审批 (SKILL_PUBLISH)</option>
            <option value="NET_POLICY_APPROVAL">网络开通与外联放行审批 (NET_POLICY_APPROVAL)</option>
          </select>
        </div>
        <div class="form-group">
          <label class="form-label">* 规则层级（已移除个人流防绕审）</label>
          <div style="display:flex;gap:8px;flex-wrap:wrap">
            <button type="button" class="pill" :class="{ active: newForm.scopeType === 'CATEGORY' }" @click="setNewScopeType('CATEGORY')">分类红线 (优先级 1)</button>
            <button type="button" class="pill" :class="{ active: newForm.scopeType === 'ORG' }" @click="setNewScopeType('ORG')">机构特例 (优先级 2)</button>
            <button type="button" class="pill" :class="{ active: newForm.scopeType === 'GLOBAL' }" @click="setNewScopeType('GLOBAL')">平台全局默认 (兜底)</button>
          </div>
        </div>
        <div v-if="newForm.scopeType === 'CATEGORY'" class="form-group">
          <label class="form-label">* 选择业务分类（实时读取分类字典）</label>
          <select v-model="newForm.scopeId" class="form-select">
            <option v-for="c in categories" :key="c.id" :value="c.id">{{ c.code || c.id }} · {{ c.name }}</option>
          </select>
        </div>
        <div v-else-if="newForm.scopeType === 'ORG'" class="form-group">
          <label class="form-label">* 选择服务机构（实时读取服务机构表）</label>
          <select v-model="newForm.scopeId" class="form-select">
            <option v-for="o in serviceOrgs" :key="o.orgCode" :value="o.orgCode">{{ o.orgCode }} · {{ o.orgName }}</option>
          </select>
        </div>
        <div class="form-group">
          <label class="form-label">* 初始 BPMN 2.0 模板</label>
          <select v-model="newForm.template" class="form-select">
            <option value="STANDARD">模板 1 · 标准多级审批流</option>
            <option value="HIGHRISK">模板 2 · 高危 HITL 双人会签流</option>
            <option value="LITE">模板 3 · 轻量快速单签流</option>
            <option value="NET_POLICY">模板 4 · 网络开通与外联放行两级审批流</option>
          </select>
        </div>
        <div style="background:#eff6ff;border:1px solid #bfdbfe;color:#1e40af;border-radius:8px;padding:9px 12px;font-size:11.5px;margin-bottom:14px">
          新流程默认保存为「草稿」，在 BPMN 画布微调审批角色后一键「启用」即生效；可直接使用顶部「路由命中测试器」验证。
        </div>
        <div style="display:flex;justify-content:flex-end;gap:10px">
          <button class="btn btn-secondary" @click="showNew = false">取消</button>
          <button class="btn btn-primary" @click="submitNew">创建并进入 BPMN 画布</button>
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
import { usePagination } from "../composables/usePagination.js";
import { api, toast } from "../api.js";

const router = useRouter();
const items = ref([]);
const apps = ref([]);
const serviceOrgs = ref([]);
const categories = ref([]);
const query = ref("");
const showNew = ref(false);
const fileInput = ref(null);

const sim = reactive({
  triggerEvent: "MCP_CREATE_PUBLISH",
  appCode: "00601001",
  categoryId: "security",
  hasHighRiskTool: true,
});
const simResult = ref(null);

const newForm = reactive({
  name: "",
  triggerEvent: "MCP_CREATE_PUBLISH",
  scopeType: "CATEGORY",
  scopeId: "security",
  template: "HIGHRISK",
});

const globalFlows = computed(() => items.value.filter((w) => w.scopeType === "GLOBAL"));
const exceptionFlows = computed(() => {
  const kw = query.value.trim().toLowerCase();
  return items.value
    .filter((w) => w.scopeType !== "GLOBAL")
    .filter((w) => !kw || w.name.toLowerCase().includes(kw) || String(w.scopeLabel || "").toLowerCase().includes(kw))
    .sort((a, b) => {
      const rank = (x) => (x.scopeType === "CATEGORY" ? 1 : x.scopeType === "ORG" ? 2 : 3);
      return rank(a) - rank(b);
    });
});
const globalPager = usePagination(globalFlows, { pageSize: 10 });
const exceptionPager = usePagination(exceptionFlows, { pageSize: 10 });
watch(query, () => exceptionPager.resetPage());

function triggerLabel(ev) {
  if (ev === "NET_POLICY_APPROVAL") return "网络开通放行";
  if (ev === "MCP_FORMAL_GRANT") return "MCP 正式授权";
  if (ev === "SKILL_PUBLISH") return "Skill 技能发布";
  if (ev === "MCP_CHANGE" || ev === "MCP_UPDATE") return "MCP 变更审批";
  return "MCP 发布上架";
}

function onTriggerChange() {
  if (newForm.triggerEvent === "NET_POLICY_APPROVAL") {
    newForm.template = "NET_POLICY";
    if (newForm.scopeType === "CATEGORY") setNewScopeType("ORG");
  }
}

function setNewScopeType(st) {
  newForm.scopeType = st;
  if (st === "CATEGORY") newForm.scopeId = categories.value[0]?.id || "security";
  else if (st === "ORG") newForm.scopeId = serviceOrgs.value[0]?.orgCode || "00601";
  else newForm.scopeId = "ALL";
}

function openNewModal() {
  newForm.name = "";
  newForm.triggerEvent = "MCP_CREATE_PUBLISH";
  setNewScopeType("CATEGORY");
  newForm.template = "HIGHRISK";
  showNew.value = true;
}

async function load() {
  const [wfRes, oaRes, catRes] = await Promise.all([
    api("/api/v1/workflows"),
    api("/api/v1/console/orgs-apps"),
    api("/api/v1/console/categories?scope=MCP"),
  ]);
  items.value = wfRes.items || [];
  apps.value = oaRes.apps || [];
  serviceOrgs.value = oaRes.orgs || [];
  categories.value = catRes.items || [];
  if (apps.value.length && !apps.value.some((a) => a.appCode === sim.appCode)) sim.appCode = apps.value[0].appCode;
  if (categories.value.length && !categories.value.some((c) => c.id === sim.categoryId)) sim.categoryId = categories.value[0].id;
  await runSimulate();
}

async function runSimulate() {
  try {
    simResult.value = await api("/api/v1/workflows/preview-match", { method: "POST", body: { ...sim } });
  } catch {
    simResult.value = null;
  }
}

async function submitNew() {
  try {
    const r = await api("/api/v1/workflows", {
      method: "POST",
      body: {
        name: newForm.name || "新建例外审批流程",
        triggerEvent: newForm.triggerEvent,
        scopeType: newForm.scopeType,
        scopeId: newForm.scopeId,
        template: newForm.template,
      },
    });
    showNew.value = false;
    toast("✓ " + r.message);
    router.push(`/console/c07/${r.workflow.id}`);
  } catch (e) { toast(e.message); }
}

async function toggleWf(w) {
  try {
    const r = await api(`/api/v1/workflows/${w.id}/toggle`, { method: "POST" });
    toast("✓ " + r.message);
    await load();
  } catch (e) { toast(e.message); }
}

async function deleteWf(w) {
  try {
    const r = await api(`/api/v1/workflows/${w.id}`, { method: "DELETE" });
    toast("✓ " + r.message);
    await load();
  } catch (e) { toast(e.message); }
}

async function cloneWf(w) {
  try {
    const st = w.scopeType === "USER" ? "ORG" : w.scopeType;
    const sid = w.scopeType === "USER" ? (serviceOrgs.value[0]?.orgCode || "00601") : w.scopeId;
    const r = await api("/api/v1/workflows", {
      method: "POST",
      body: { name: `${w.name} (副本)`, scopeType: st, scopeId: sid, triggerEvent: w.triggerEvent, cloneFromId: w.id },
    });
    toast("✓ " + r.message);
    router.push(`/console/c07/${r.workflow.id}`);
  } catch (e) { toast(e.message); }
}

async function setDef(id) {
  try {
    const r = await api(`/api/v1/workflows/${id}/set-default`, { method: "POST" });
    toast("✓ " + r.message);
    await load();
  } catch (e) { toast(e.message); }
}

async function exportWf(id) {
  const r = await api(`/api/v1/workflows/${id}/export`);
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([r.bpmnXml], { type: "application/xml" }));
  a.download = r.fileName || "workflow.bpmn";
  a.click();
  toast("✓ 已导出标准 BPMN 2.0 XML 文件");
}

async function onImportFile(e) {
  const f = e.target.files?.[0];
  if (!f) return;
  const xml = await f.text();
  try {
    const r = await api("/api/v1/workflows", {
      method: "POST",
      body: { name: f.name.replace(/\.(bpmn|xml)$/i, ""), scopeType: "CATEGORY", scopeId: categories.value[0]?.id || "security", bpmnXml: xml },
    });
    toast("✓ 已导入 BPMN 文件：" + f.name);
    router.push(`/console/c07/${r.workflow.id}`);
  } catch (err) { toast(err.message); }
}

onMounted(async () => {
  await load();
});
</script>
