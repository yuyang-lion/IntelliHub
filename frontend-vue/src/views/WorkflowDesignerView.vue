<template>
  <div class="bpmn-designer-shell">
    <div class="bpmn-topbar" style="flex-wrap:wrap;height:auto;min-height:54px;padding:8px 16px;row-gap:8px">
      <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap">
        <button class="btn btn-secondary btn-sm" @click="router.push('/console/c07')">← 返回列表</button>
        <strong style="font-size:15px;white-space:nowrap">{{ wf?.name || "加载中..." }}</strong>
        <span v-if="wf" class="badge badge-violet">{{ wf.scopeLabel }}</span>
        <span v-if="wf" class="badge" :class="wf.status === 'ACTIVE' ? 'badge-green' : 'badge-amber'">v{{ wf.version }} · {{ wf.status === 'ACTIVE' ? '已发布' : '草稿' }}</span>
      </div>
      <div style="display:flex;gap:6px;flex-wrap:wrap">
        <button class="btn btn-secondary btn-sm" @click="undo">撤销</button>
        <button class="btn btn-secondary btn-sm" @click="redo">重做</button>
        <button class="btn btn-secondary btn-sm" @click="fitCanvas">适应画布</button>
      </div>
      <div style="display:flex;gap:8px;flex-wrap:wrap">
        <button class="btn btn-secondary btn-sm" @click="exportBpmn">导出 .bpmn</button>
        <button class="btn btn-secondary btn-sm" @click="openXmlModal">XML 源码</button>
        <button class="btn btn-outline btn-sm" style="border-color:#10b981;color:#047857" @click="validateFlow">⚡ 校验流程</button>
        <button class="btn btn-secondary btn-sm" @click="router.push('/console/c14')">渠道连接器 ({{ enabledConnectors.length }})</button>
        <button class="btn btn-secondary btn-sm" @click="saveDraft">保存草稿</button>
        <button class="btn btn-primary btn-sm" @click="publishFlow">发布启用</button>
      </div>
    </div>

    <div class="bpmn-workspace">
      <div class="bpmn-canvas-wrap">
        <div ref="canvasEl" class="bpmn-canvas-host"></div>
        <div v-if="valErrors.length" class="bpmn-err-bar">
          <strong>校验未通过：</strong>
          <div v-for="(er, idx) in valErrors" :key="idx" style="margin-top:3px">• {{ er.message }}</div>
        </div>
        <div class="bpmn-canvas-status">
          <span class="badge badge-gray">bpmn-js 18 · BPMN 2.0 XML</span>
          <span style="color:#047857">{{ statusMsg }}</span>
        </div>
      </div>

      <aside class="bpmn-prop-panel">
        <template v-if="!selectedEl || selectedType === 'bpmn:Process'">
          <div style="display:flex;justify-content:space-between;align-items:center">
            <strong style="font-size:14px">流程全局配置</strong>
            <span class="badge badge-gray">Process</span>
          </div>
          <div v-if="wf" class="form-group"><label class="form-label">流程名称</label><input v-model="wf.name" class="form-input" /></div>
          <div v-if="wf" class="form-group"><label class="form-label">流程标识 Key</label><input :value="wf.processKey" disabled class="form-input" /></div>
          <div v-if="wf" class="form-group">
            <label class="form-label">适用作用域</label>
            <select v-model="wf.scopeType" class="form-select">
              <option value="USER">个人自定义</option>
              <option value="ORG">服务机构默认流</option>
              <option value="GLOBAL">平台全局默认流</option>
            </select>
          </div>
          <div style="background:#f0fdf4;border:1px solid #86efac;border-radius:8px;padding:10px 12px;font-size:11px;color:#166534">
            点击画布上的 <strong>人工审批节点 (UserTask)</strong>、<strong>自动任务 (ServiceTask)</strong> 或 <strong>条件连线</strong>，即可配置 IAM 审批人与流转条件。
          </div>
        </template>

        <template v-else-if="selectedType === 'bpmn:UserTask' || selectedType === 'bpmn:Task'">
          <div style="display:flex;justify-content:space-between;align-items:center">
            <strong style="font-size:14px">人工审批节点配置</strong>
            <span class="badge badge-blue">UserTask</span>
          </div>
          <div class="form-group"><label class="form-label">节点名称</label><input v-model="propForm.name" class="form-input" @input="updateLabel" /></div>
          <div class="form-group">
            <label class="form-label">审批人类型 (mcp:assigneeType)</label>
            <select v-model="propForm.assigneeType" class="form-select" @change="syncAttrs">
              <option value="ROLE">按 IAM 角色分配</option>
              <option value="USER">指定具体员工</option>
              <option value="ORG_LEADER">申请人所属部门负责人</option>
            </select>
          </div>
          <div v-if="propForm.assigneeType === 'ROLE'" class="form-group">
            <label class="form-label">候选 IAM 角色 (逗号分隔)</label>
            <select v-model="propForm.assigneeValue" class="form-select" @change="syncAttrs">
              <option value="ORG_ADMIN">ORG_ADMIN · 机构管理员</option>
              <option value="TECH_REVIEWER">TECH_REVIEWER · 技术/安全审核员</option>
              <option value="TECH_REVIEWER,PLATFORM_ADMIN">TECH_REVIEWER + PLATFORM_ADMIN (高危会签)</option>
              <option value="OPS_VERIFIER">OPS_VERIFIER · 平台运维验证员</option>
              <option value="PLATFORM_ADMIN">PLATFORM_ADMIN · 平台超管</option>
            </select>
          </div>
          <div v-if="propForm.assigneeType === 'USER'" class="form-group">
            <label class="form-label">指定审批人</label>
            <select v-model="propForm.assigneeValue" class="form-select" @change="syncAttrs">
              <option v-for="u in iamUsers" :key="u.userId" :value="u.userId">{{ u.name }} ({{ u.orgName }})</option>
            </select>
          </div>
          <div class="form-group">
            <label class="form-label">审批方式 (mcp:approvalMode)</label>
            <select v-model="propForm.approvalMode" class="form-select" @change="syncAttrs">
              <option value="SINGLE">单人或签 (SINGLE)</option>
              <option value="ALL">多人会签 (ALL)</option>
              <option value="MAJORITY">多数通过 (MAJORITY)</option>
            </select>
          </div>
          <div style="background:#ecfdf5;border:1px solid #10b981;border-radius:8px;padding:10px 12px;font-size:11px;color:#065f46">
            <strong>✓ 强制开启 SOD-001 职责分离</strong>（申请人不可审批本人提交的资产）
          </div>

          <!-- 极简渠道连接器引用（仅显示已在「渠道连接器」安装并启用的连接器） -->
          <div style="border-top:1px solid #e4e9f0;margin-top:14px;padding-top:14px">
            <label class="form-label" style="margin-bottom:8px;display:block">通知连接器</label>
            <div class="conn-select-wrap" @click.stop>
              <div class="conn-tag-box" :class="{ open: showConnDropdown }" @click="showConnDropdown = !showConnDropdown">
                <div class="conn-tags">
                  <span v-for="ch in selectedConnectors" :key="ch.id" class="conn-tag">
                    <span>{{ ch.name }}</span>
                    <button type="button" class="conn-tag-x" @click.stop="toggleConnectorInstance(ch)">×</button>
                  </span>
                  <span v-if="!selectedConnectors.length" style="color:#94a3b8;font-size:12.5px">选择已启用的通知连接器...</span>
                </div>
                <span style="color:#94a3b8;font-size:11px;flex-shrink:0">{{ showConnDropdown ? '▴' : '▾' }}</span>
              </div>

              <div v-if="showConnDropdown" class="conn-menu">
                <div v-if="!enabledConnectors.length" style="padding:10px 12px;font-size:12px;color:#94a3b8">
                  暂无已启用的通知连接器
                </div>
                <button
                  v-for="ch in enabledConnectors"
                  :key="ch.id"
                  type="button"
                  class="conn-menu-item"
                  :class="{ checked: isConnectorSelected(ch) }"
                  @click="toggleConnectorInstance(ch)"
                >
                  <span class="conn-mini-icon" :style="{ background: connectorIconBg(ch.platform) }">
                    {{ connectorIconChar(ch.platform, ch.name) }}
                  </span>
                  <span class="conn-menu-text">
                    <span class="conn-menu-name">{{ ch.name }}</span>
                    <span class="conn-menu-sub">{{ ch.authMode === 'ENTERPRISE_APP' ? '企业应用' : (ch.authMode === 'BEARER_TOKEN' ? 'Bearer Token' : 'Webhook') }} · 已启用</span>
                  </span>
                  <span v-if="isConnectorSelected(ch)" style="color:#2563eb;font-weight:700">✓</span>
                </button>
                <div style="height:1px;background:#e4e9f0;margin:4px 0"></div>
                <button type="button" class="conn-menu-link" @click="router.push('/console/c14')">
                  + 去「渠道连接器」安装更多 →
                </button>
              </div>
            </div>
          </div>
        </template>

        <template v-else-if="selectedType === 'bpmn:ServiceTask'">
          <div style="display:flex;justify-content:space-between;align-items:center">
            <strong style="font-size:14px">系统自动任务配置</strong>
            <span class="badge badge-purple">ServiceTask</span>
          </div>
          <div class="form-group"><label class="form-label">节点名称</label><input v-model="propForm.name" class="form-input" @input="updateLabel" /></div>
          <div class="form-group">
            <label class="form-label">内置自动动作 (mcp:serviceAction)</label>
            <select v-model="propForm.serviceAction" class="form-select" @change="syncAttrs">
              <option value="GATEWAY_PROBE">4步网关连通性自动探测 (GATEWAY_PROBE)</option>
              <option value="SECURITY_SCAN">Local 制品安全扫描 (SECURITY_SCAN)</option>
              <option value="SYNC_GATEWAY">自动同步网关并上架 (SYNC_GATEWAY)</option>
              <option value="NOTIFY_WEBHOOK">企微/邮件变更通知 (NOTIFY_WEBHOOK)</option>
            </select>
          </div>
        </template>

        <template v-else-if="selectedType === 'bpmn:SequenceFlow'">
          <div style="display:flex;justify-content:space-between;align-items:center">
            <strong style="font-size:14px">条件连线配置</strong>
            <span class="badge badge-amber">SequenceFlow</span>
          </div>
          <div class="form-group"><label class="form-label">连线名称</label><input v-model="propForm.name" class="form-input" @input="updateLabel" /></div>
          <div class="form-group">
            <label class="form-label">快捷条件选择</label>
            <select v-model="propForm.condition" class="form-select" @change="syncCondition">
              <option value="">无条件 / 默认流向</option>
              <option value="${mcp.hasHighRiskTool == true}">含高危 HITL 工具 (hasHighRiskTool == true)</option>
              <option value="${mcp.invokeMode == 'REMOTE'}">远程调用模式 (invokeMode == 'REMOTE')</option>
              <option value="${mcp.invokeMode == 'LOCAL'}">本地制品模式 (invokeMode == 'LOCAL')</option>
            </select>
          </div>
          <div class="form-group"><label class="form-label">表达式源码</label><input v-model="propForm.condition" class="form-input" @input="syncCondition" /></div>
        </template>

        <template v-else>
          <strong style="font-size:14px">元素属性 ({{ selectedType.replace("bpmn:", "") }})</strong>
          <div class="form-group"><label class="form-label">显示名称</label><input v-model="propForm.name" class="form-input" @input="updateLabel" /></div>
        </template>
      </aside>
    </div>

    <div v-if="xmlModal" class="backdrop" @click.self="xmlModal = ''">
      <div class="modal" style="width:720px">
        <h3 style="margin-bottom:10px">标准 BPMN 2.0 XML 源码</h3>
        <pre style="background:#0f172a;color:#e2e8f0;padding:14px;border-radius:8px;max-height:420px;overflow:auto;font-size:11px">{{ xmlModal }}</pre>
        <div style="text-align:right;margin-top:12px"><button class="btn btn-primary btn-sm" @click="xmlModal = ''">关闭</button></div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onBeforeUnmount } from "vue";
import { useRoute, useRouter } from "vue-router";
import BpmnModeler from "bpmn-js/lib/Modeler";
import { api, toast } from "../api.js";

const route = useRoute();
const router = useRouter();
const canvasEl = ref(null);
const wf = ref(null);
const iamUsers = ref([]);
const selectedEl = ref(null);
const selectedType = ref("");
const valErrors = ref([]);
const xmlModal = ref("");
const statusMsg = ref("拖拽左侧元件即可编排 BPMN 2.0 流程，修改后自动保存至 MySQL");
const allConnectors = ref([]);
const showConnDropdown = ref(false);
const enabledConnectors = computed(() =>
  allConnectors.value.filter((c) => c.installed && c.enabled)
);
const selectedConnectors = computed(() =>
  enabledConnectors.value.filter((ch) => isConnectorSelected(ch))
);

const propForm = reactive({
  name: "", assigneeType: "ROLE", assigneeValue: "ORG_ADMIN", approvalMode: "SINGLE",
  serviceAction: "GATEWAY_PROBE", condition: "",
  imEnabled: false, imChannels: [], imUrgent: false, imCardLocale: "AUTO",
});

let modeler = null;

function connectorIconChar(code, name = "") {
  return { FEISHU: "飞", SLACK: "S", DINGTALK: "钉", WECOM: "微", MS_TEAMS: "T", GOOGLE_CHAT: "G", GENERIC_WEBHOOK: "W", CUSTOM: (name || "自").slice(0, 1) }[code] || "C";
}
function connectorIconBg(code) {
  return { FEISHU: "#3272F6", SLACK: "#611F69", DINGTALK: "#0089FF", WECOM: "#0C85F2", MS_TEAMS: "#6264A7", GOOGLE_CHAT: "#00AC47", GENERIC_WEBHOOK: "#475569", CUSTOM: "#0F172A" }[code] || "#334155";
}
function isConnectorSelected(ch) {
  const idKey = String(ch.id || "").toUpperCase();
  const platKey = String(ch.platform || "").toUpperCase();
  return propForm.imChannels.includes(idKey) || (ch.builtin !== false && propForm.imChannels.includes(platKey));
}
function toggleConnectorInstance(ch) {
  const idKey = String(ch.id || "").toUpperCase();
  const platKey = String(ch.platform || "").toUpperCase();
  if (isConnectorSelected(ch)) {
    propForm.imChannels = propForm.imChannels.filter((k) => k !== idKey && !(ch.builtin !== false && k === platKey));
  } else {
    propForm.imChannels.push(idKey);
  }
  propForm.imEnabled = propForm.imChannels.length > 0;
  syncAttrs();
}
function closeConnDropdown() {
  showConnDropdown.value = false;
}

onMounted(async () => {
  window.addEventListener("click", closeConnDropdown);
  const [wfRes, uRes, imRes] = await Promise.all([
    api(`/api/v1/workflows/${route.params.id}`),
    api("/api/v1/iam/users"),
    api("/api/v1/channel-connectors").catch(() => ({ items: [] })),
  ]);
  wf.value = wfRes.workflow;
  iamUsers.value = uRes.items || [];
  allConnectors.value = imRes?.items || [];

  modeler = new BpmnModeler({ container: canvasEl.value });
  await modeler.importXML(wf.value.bpmnXml);
  modeler.get("canvas").zoom("fit-viewport", "auto");

  modeler.on("selection.changed", (e) => {
    showConnDropdown.value = false;
    const el = e.newSelection?.[0] || null;
    selectedEl.value = el;
    selectedType.value = el?.type || "";
    if (el?.businessObject) {
      const bo = el.businessObject;
      const attrs = bo.$attrs || {};
      propForm.name = bo.name || "";
      propForm.assigneeType = attrs["mcp:assigneeType"] || "ROLE";
      propForm.assigneeValue = attrs["mcp:assigneeValue"] || "ORG_ADMIN";
      propForm.approvalMode = attrs["mcp:approvalMode"] || "SINGLE";
      propForm.serviceAction = attrs["mcp:serviceAction"] || "GATEWAY_PROBE";
      propForm.condition = bo.conditionExpression?.body || "";
      const rawIm = String(attrs["mcp:imNotifyChannels"] || "").trim();
      propForm.imChannels = rawIm ? rawIm.split(",").map((s) => s.trim().toUpperCase()).filter(Boolean) : [];
      propForm.imEnabled = propForm.imChannels.length > 0;
      propForm.imUrgent = String(attrs["mcp:imUrgent"] || "").toLowerCase() === "true";
      propForm.imCardLocale = attrs["mcp:imCardLocale"] || "AUTO";
    }
  });
});

function toggleImChannel(code) {
  const idx = propForm.imChannels.indexOf(code);
  if (idx >= 0) propForm.imChannels.splice(idx, 1);
  else propForm.imChannels.push(code);
  propForm.imEnabled = propForm.imChannels.length > 0;
  syncAttrs();
}

onBeforeUnmount(() => {
  window.removeEventListener("click", closeConnDropdown);
  if (modeler) modeler.destroy();
});

function updateLabel() {
  if (selectedEl.value && modeler) modeler.get("modeling").updateLabel(selectedEl.value, propForm.name);
}
function syncAttrs() {
  if (!selectedEl.value || !modeler) return;
  const bo = selectedEl.value.businessObject;
  if (!bo.$attrs) bo.$attrs = {};
  if (selectedType.value === "bpmn:ServiceTask") {
    bo.$attrs["mcp:serviceAction"] = propForm.serviceAction;
  } else {
    bo.$attrs["mcp:assigneeType"] = propForm.assigneeType;
    bo.$attrs["mcp:assigneeValue"] = propForm.assigneeValue;
    bo.$attrs["mcp:approvalMode"] = propForm.approvalMode;
    bo.$attrs["mcp:enforceSoD"] = "true";
    bo.$attrs["mcp:imNotifyChannels"] = propForm.imEnabled ? propForm.imChannels.join(",") : "";
    bo.$attrs["mcp:imUrgent"] = propForm.imUrgent ? "true" : "false";
    bo.$attrs["mcp:imCardLocale"] = propForm.imCardLocale || "AUTO";
    statusMsg.value = propForm.imEnabled && propForm.imChannels.length
      ? `✓ 已同步节点属性：mcp:imNotifyChannels="${propForm.imChannels.join(",")}"`
      : "✓ 已更新当前审批节点属性（点击「保存草稿」或「发布启用」持久化）";
  }
  modeler.get("modeling").updateProperties(selectedEl.value, {});
}
function syncCondition() {
  if (!selectedEl.value || !modeler) return;
  const moddle = modeler.get("moddle");
  const condObj = propForm.condition ? moddle.create("bpmn:FormalExpression", { body: propForm.condition }) : undefined;
  modeler.get("modeling").updateProperties(selectedEl.value, { conditionExpression: condObj });
}

const undo = () => modeler?.get("commandStack").undo();
const redo = () => modeler?.get("commandStack").redo();
const fitCanvas = () => modeler?.get("canvas").zoom("fit-viewport", "auto");

async function exportBpmn() {
  const { xml } = await modeler.saveXML({ format: true });
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([xml], { type: "application/xml" }));
  a.download = `${wf.value.processKey}_v${wf.value.version}.bpmn`;
  a.click();
}
async function openXmlModal() {
  const { xml } = await modeler.saveXML({ format: true });
  xmlModal.value = xml;
}
async function validateFlow() {
  const { xml } = await modeler.saveXML({ format: true });
  const r = await api("/api/v1/workflows/validate", { method: "POST", body: { bpmnXml: xml, scopeType: wf.value.scopeType } });
  valErrors.value = r.errors || [];
  if (r.valid) {
    statusMsg.value = `✓ 拓扑与安全底线校验通过（${r.nodeCount} 节点）`;
    toast("✓ BPMN 2.0 校验通过");
  } else {
    statusMsg.value = `✕ 发现 ${valErrors.value.length} 项校验错误`;
    toast("校验未通过，请查看底部提示");
  }
  return { xml, valid: r.valid };
}
async function saveDraft() {
  const { xml } = await modeler.saveXML({ format: true });
  const r = await api(`/api/v1/workflows/${wf.value.id}`, {
    method: "PUT",
    body: { name: wf.value.name, scopeType: wf.value.scopeType, bpmnXml: xml },
  });
  wf.value = r.workflow;
  toast("✓ " + r.message);
}
async function publishFlow() {
  const { xml, valid } = await validateFlow();
  if (!valid) return;
  const r = await api(`/api/v1/workflows/${wf.value.id}/publish`, {
    method: "POST",
    body: { name: wf.value.name, scopeType: wf.value.scopeType, bpmnXml: xml, setDefault: true },
  });
  toast("✓ " + r.message);
  router.push("/console/c07");
}
</script>

<style scoped>
.conn-select-wrap {
  position: relative;
}
.conn-tag-box {
  min-height: 38px;
  padding: 5px 10px;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  background: #ffffff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  cursor: pointer;
}
.conn-tag-box.open {
  border-color: #2563eb;
}
.conn-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
  align-items: center;
}
.conn-tag {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 8px;
  border-radius: 6px;
  background: #f1f5f9;
  color: #0f172a;
  font-size: 12px;
  font-weight: 500;
}
.conn-tag-x {
  border: none;
  background: transparent;
  color: #94a3b8;
  font-size: 13px;
  line-height: 1;
  cursor: pointer;
  padding: 0;
}
.conn-tag-x:hover {
  color: #0f172a;
}
.conn-menu {
  margin-top: 6px;
  padding: 6px;
  border: 1px solid #e4e9f0;
  border-radius: 10px;
  background: #ffffff;
  box-shadow: 0 8px 24px rgba(15, 23, 42, 0.08);
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.conn-menu-item {
  width: 100%;
  border: none;
  background: transparent;
  padding: 8px 10px;
  border-radius: 7px;
  display: flex;
  align-items: center;
  gap: 10px;
  cursor: pointer;
  text-align: left;
}
.conn-menu-item:hover {
  background: #f8fafc;
}
.conn-menu-item.checked {
  background: #eff6ff;
}
.conn-mini-icon {
  width: 22px;
  height: 22px;
  border-radius: 5px;
  color: #ffffff;
  font-size: 11px;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.conn-menu-text {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-width: 0;
}
.conn-menu-name {
  font-size: 12.5px;
  font-weight: 500;
  color: #0f172a;
}
.conn-menu-sub {
  font-size: 10.5px;
  color: #94a3b8;
}
.conn-menu-link {
  width: 100%;
  border: none;
  background: transparent;
  padding: 8px 10px 6px;
  text-align: left;
  font-size: 12px;
  font-weight: 500;
  color: #2563eb;
  cursor: pointer;
  border-radius: 6px;
}
.conn-menu-link:hover {
  background: #eff6ff;
}
</style>
