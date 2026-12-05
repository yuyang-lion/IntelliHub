<template>
  <ConsoleShell>
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:16px">
      <h2 style="font-size:20px">审批与自动化连通性验证工作台</h2>
      <button class="btn btn-outline btn-sm" @click="router.push('/console/c07')">⚙ 自定义 BPMN 2.0 审批流程</button>
    </div>

    <div style="display:grid;grid-template-columns:340px 1fr;gap:18px;align-items:start">
      <div class="card" style="padding:14px;display:flex;flex-direction:column;gap:10px">
        <strong style="font-size:14px">审批工单队列 ({{ orders.length }})</strong>
        <div v-for="o in orders" :key="o.orderNo" @click="selectOrder(o.orderNo)"
             style="cursor:pointer;padding:12px;border-radius:8px;border:1px solid"
             :style="{ borderColor: o.orderNo === selectedNo ? '#1677ff' : '#e5e7eb', background: o.orderNo === selectedNo ? '#eff6ff' : '#f9fafb' }">
          <div style="display:flex;justify-content:space-between;margin-bottom:4px">
            <span class="badge" :class="o.status === 'APPROVED' ? 'badge-green' : o.status === 'REJECTED' ? 'badge-red' : 'badge-amber'">{{ o.status }}</span>
            <span style="font-size:11px;color:#6b7280">{{ o.createdAt }}</span>
          </div>
          <div style="font-weight:600;font-size:13px">{{ o.title }}</div>
          <div style="font-size:11px;color:#6b7280;margin-top:2px">{{ o.orderNo }} · {{ o.applicantName }}</div>
          <div v-if="o.workflowName" style="font-size:11px;color:#1d4ed8;margin-top:4px">流程：{{ o.workflowName }} · 当前：{{ o.currentNodeName }}</div>
        </div>
      </div>

      <div class="card">
        <template v-if="curOrder">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
            <h3 style="font-size:16px">{{ curOrder.title }}</h3>
            <span class="badge" :class="curOrder.status === 'APPROVED' ? 'badge-green' : curOrder.status === 'REJECTED' ? 'badge-red' : 'badge-amber'">{{ curOrder.status }}</span>
          </div>
          <div style="font-size:12px;color:#6b7280;margin-bottom:14px">
            工单号：{{ curOrder.orderNo }} · MCP编码：{{ curOrder.mcpCode }} · 申请人：{{ curOrder.applicantName }}
          </div>

          <div v-if="trace" style="background:#f8fafc;border:1px solid #e5e7eb;border-radius:8px;padding:12px 14px;margin-bottom:16px">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
              <div style="display:flex;align-items:center;gap:8px">
                <strong style="font-size:13px">BPMN 2.0 实时审批进度</strong>
                <span class="badge badge-blue">{{ trace.processName }} · v{{ trace.processVersion }}</span>
                <span v-if="curNode" class="badge badge-amber">当前待办：{{ curNode.name }} ({{ curNode.assigneeValue }})</span>
              </div>
              <div style="font-size:11px;color:#6b7280">
                <span style="color:#10b981;font-weight:600">■ 已通过</span> &nbsp;
                <span style="color:#1677ff;font-weight:600">■ 当前待办</span> &nbsp;
                <span style="color:#ef4444;font-weight:600">■ 已驳回</span>
              </div>
            </div>
            <div ref="viewerEl" class="bpmn-viewer-box"></div>
            <div v-if="trace.logs?.length" style="margin-top:10px;border-top:1px dashed #e5e7eb;padding-top:8px">
              <div style="font-size:11px;font-weight:600;color:#4b5563;margin-bottom:4px">审批流转轨迹 ({{ trace.logs.length }})</div>
              <div v-for="lg in trace.logs" :key="lg.taskId" style="font-size:11px;color:#374151;display:flex;justify-content:space-between;margin-bottom:3px">
                <span>{{ lg.decision === 'REJECT' ? '✕' : '✓' }} <strong>{{ lg.nodeName }}</strong>（{{ lg.assigneeName }}）— {{ lg.comment }}</span>
                <span style="color:#9ca3af">{{ lg.createdAt }}</span>
              </div>
            </div>
          </div>

          <div v-if="curOrder.orderType === 'PUBLISH_VERIFY'" style="background:#f0fdf4;border:1px solid #86efac;border-radius:8px;padding:12px 14px;margin-bottom:16px">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
              <strong style="color:#166534">⚡ 网关一键连通性自动探测（4 步协议验证）</strong>
              <button class="btn btn-outline btn-sm" @click="runProbe">{{ curOrder.probeReport ? '重新探测' : '立即探测' }}</button>
            </div>
            <template v-if="curOrder.probeReport">
              <div v-for="s in curOrder.probeReport.steps" :key="s.step" style="font-size:12px;color:#14532d;margin-bottom:3px">
                ✓ {{ s.step }} — {{ s.detail }} ({{ s.latencyMs }}ms)
              </div>
            </template>
            <div v-else style="font-size:12px;color:#15803d">可手动探测，或由 BPMN 2.0 引擎流转至 GATEWAY_PROBE 节点时自动执行。</div>
          </div>

          <template v-if="curOrder.status === 'PENDING'">
            <div class="form-group"><label class="form-label">审核/验证意见</label><input v-model="comment" class="form-input" /></div>
            <div style="display:flex;justify-content:space-between;align-items:center">
              <label style="font-size:12.5px;display:flex;align-items:center;gap:6px"><input type="checkbox" v-model="setFeatured" /> 上架同时标记为「精选能力」</label>
              <div style="display:flex;gap:10px">
                <button class="btn btn-danger btn-sm" @click="decide('REJECT')">驳回</button>
                <button class="btn btn-success btn-sm" @click="decide('APPROVE')">{{ curNode ? `✓ 通过「${curNode.name}」并推进` : '✓ 审核通过并同步网关' }}</button>
              </div>
            </div>
          </template>
          <div v-else style="font-size:13px;color:#047857;font-weight:500">审批结论：{{ curOrder.comment || curOrder.status }}</div>
        </template>
      </div>
    </div>
  </ConsoleShell>
</template>

<script setup>
import { ref, computed, nextTick, onMounted, onBeforeUnmount } from "vue";
import { useRouter } from "vue-router";
import BpmnViewer from "bpmn-js/lib/NavigatedViewer";
import ConsoleShell from "../components/ConsoleShell.vue";
import { api, toast } from "../api.js";

const router = useRouter();
const orders = ref([]);
const selectedNo = ref("");
const trace = ref(null);
const viewerEl = ref(null);
const comment = ref("契约校验与安全审核通过，同意推进流程");
const setFeatured = ref(true);
let viewer = null;

const curOrder = computed(() => orders.value.find((o) => o.orderNo === selectedNo.value) || orders.value[0]);
const curNode = computed(() => trace.value?.currentNodes?.[0] || null);

async function renderBpmn() {
  if (viewer) { try { viewer.destroy(); } catch {} viewer = null; }
  await nextTick();
  if (!viewerEl.value || !trace.value?.bpmnXmlSnapshot) return;
  viewer = new BpmnViewer({ container: viewerEl.value });
  await viewer.importXML(trace.value.bpmnXmlSnapshot);
  const canvas = viewer.get("canvas");
  canvas.zoom("fit-viewport", "auto");
  (trace.value.completedNodeIds || []).forEach((id) => { try { canvas.addMarker(id, "bpmn-node-done"); } catch {} });
  (trace.value.currentNodeIds || []).forEach((id) => { try { canvas.addMarker(id, "bpmn-node-active"); } catch {} });
  (trace.value.rejectedNodeIds || []).forEach((id) => { try { canvas.addMarker(id, "bpmn-node-rejected"); } catch {} });
}

async function load() {
  const res = await api("/api/v1/console/orders");
  orders.value = res.items || [];
  if (!selectedNo.value || !orders.value.some((o) => o.orderNo === selectedNo.value)) {
    selectedNo.value = orders.value[0]?.orderNo || "";
  }
  await loadTrace();
}

async function selectOrder(no) {
  selectedNo.value = no;
  await loadTrace();
}

async function loadTrace() {
  if (!selectedNo.value) { trace.value = null; return; }
  const r = await api(`/api/v1/console/orders/${selectedNo.value}/workflow-trace`);
  trace.value = r.trace;
  await renderBpmn();
}

async function runProbe() {
  const r = await api(`/api/v1/console/orders/${curOrder.value.orderNo}/verify`, { method: "POST" });
  toast(r.message);
  await load();
}

async function decide(decision) {
  try {
    const r = await api(`/api/v1/console/orders/${curOrder.value.orderNo}/decision`, {
      method: "POST",
      body: { decision, comment: comment.value, setFeatured: setFeatured.value },
    });
    toast(r.message);
    await load();
  } catch (e) { toast(e.message); }
}

onMounted(load);
onBeforeUnmount(() => { if (viewer) viewer.destroy(); });
</script>
