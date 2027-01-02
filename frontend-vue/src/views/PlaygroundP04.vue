<template>
  <div class="playground-shell">
    <aside class="chat-sidebar" style="overflow-y:auto">
      <button class="btn btn-primary" @click="messages = []">{{ t('pgNewChat') }}</button>
      <div style="font-size:11px;color:#9ca3af;margin-top:8px">{{ t('pgQuickPrompts') }}</div>
      <button class="cat-item" @click="sendPreset('按企业数仓口径汇总 2026 核心业务线调用量，并生成 BI 柱状图洞察报告')">📊 BI 洞察 Skill + 图表 MCP</button>
      <button class="cat-item" @click="sendPreset('请帮我查询 13800138000 已订购的业务套餐')">🔍 综合业务套餐查询</button>
      <button class="cat-item" @click="sendPreset('请帮我给 13800138000 发起 200 元重复扣费退费调账')">⚠ 高危调账 (触发 HITL)</button>

      <div style="font-size:11px;color:#6d28d9;font-weight:700;margin-top:10px">{{ t('pgMountedSkills', { n: mountedSkills.length }) }}</div>
      <div style="display:flex;flex-direction:column;gap:5px">
        <label v-for="s in skills" :key="s.skillCode"
               style="display:flex;align-items:center;gap:8px;font-size:12px;padding:6px 8px;border-radius:6px;cursor:pointer"
               :style="{ background: mountedSkills.includes(s.skillCode) ? '#f5f3ff' : '#f9fafb', border: mountedSkills.includes(s.skillCode) ? '1px solid #ddd6fe' : '1px solid transparent' }">
          <input type="checkbox" :value="s.skillCode" v-model="mountedSkills" />
          <span :style="{ color: mountedSkills.includes(s.skillCode) ? '#5b21b6' : '#374151' }">{{ s.nameCn }}</span>
        </label>
      </div>

      <div style="font-size:11px;color:#1d4ed8;font-weight:700;margin-top:10px">{{ t('pgMountedMcps', { n: mountedMcps.length }) }}</div>
      <div style="display:flex;flex-direction:column;gap:5px">
        <label v-for="m in remoteMcps" :key="m.mcpCode"
               style="display:flex;align-items:center;gap:8px;font-size:12px;padding:6px 8px;border-radius:6px;cursor:pointer"
               :style="{ background: mountedMcps.includes(m.mcpCode) ? '#eff6ff' : '#f9fafb', border: mountedMcps.includes(m.mcpCode) ? '1px solid #bfdbfe' : '1px solid transparent' }">
          <input type="checkbox" :value="m.mcpCode" v-model="mountedMcps" />
          <span>{{ m.nameCn }}</span>
        </label>
      </div>
    </aside>

    <main class="chat-main">
      <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px">
        <h2 style="font-size:16px">{{ t('pgTitle') }}</h2>
        <div class="pill-group">
          <span v-for="code in mountedSkills" :key="code" class="badge badge-violet">✦ {{ skillName(code) }}</span>
          <span v-for="code in mountedMcps" :key="code" class="badge badge-blue">✓ {{ mcpName(code) }}</span>
        </div>
      </div>

      <div class="chat-messages">
        <template v-for="(msg, idx) in messages" :key="idx">
          <div v-if="msg.role === 'user'" class="msg-user">{{ msg.text }}</div>
          <div v-else class="msg-ai">
            <template v-if="msg.toolCalls && msg.toolCalls.length">
              <details v-for="(tc, tIdx) in msg.toolCalls" :key="tIdx" class="tool-call-card">
                <summary style="cursor:pointer;display:flex;justify-content:space-between;font-weight:600;color:#0369a1">
                  <span>⚙ [Tool #{{ tIdx + 1 }}] 已调用 MCP 工具：{{ tc.mcpName }} → {{ tc.toolName }}</span>
                  <span style="color:#047857">✓ {{ tc.latencyMs || 120 }}ms · 展开入参/出参</span>
                </summary>
                <pre class="code-block" style="margin-top:8px">{{ JSON.stringify({ arguments: tc.arguments, result: tc.result }, null, 2) }}</pre>
              </details>
            </template>
            <details v-else-if="msg.toolCall" class="tool-call-card">
              <summary style="cursor:pointer;display:flex;justify-content:space-between;font-weight:600;color:#0369a1">
                <span>⚙ 已调用 MCP 工具：{{ msg.toolCall.mcpName }} → {{ msg.toolCall.toolName }}</span>
                <span style="color:#047857">✓ {{ msg.toolCall.latencyMs || 120 }}ms · 展开入参/出参</span>
              </summary>
              <pre class="code-block" style="margin-top:8px">{{ JSON.stringify({ arguments: msg.toolCall.arguments, result: msg.toolCall.result }, null, 2) }}</pre>
            </details>

            <div v-if="msg.hitlRequired && !msg.hitlHandled" class="hitl-card">
              <strong>{{ t('pgHitlTitle') }}</strong>
              <div style="font-size:12px">网关已挂起高危工具 <code>{{ msg.toolName }}</code>（入参：<code>{{ JSON.stringify(msg.args) }}</code>），请确认是否放行执行：</div>
              <div style="display:flex;gap:10px;justify-content:flex-end">
                <button class="btn btn-secondary btn-sm" @click="rejectHitl(msg)">{{ t('pgHitlReject') }}</button>
                <button class="btn btn-danger btn-sm" @click="approveHitl(msg)">{{ t('pgHitlApprove') }}</button>
              </div>
            </div>

            <div>{{ msg.text }}</div>

            <div v-if="msg.chart" style="background:#f9fafb;border:1px solid #e5e7eb;border-radius:8px;padding:14px">
              <div style="font-weight:700;font-size:13px;margin-bottom:10px">{{ msg.chart.title }}</div>
              <div v-for="b in msg.chart.bars" :key="b.label" style="display:flex;align-items:center;gap:10px;margin-bottom:8px;font-size:12px">
                <span style="width:100px;color:#374151">{{ b.label }}</span>
                <div :style="{ height:'18px', borderRadius:'4px', background: b.color, width: Math.round((b.value / 150) * 360) + 'px' }"></div>
                <strong>{{ b.value }} 万</strong>
              </div>
            </div>
          </div>
        </template>
      </div>

      <div class="card" style="padding:12px 16px">
        <textarea v-model="input" class="form-textarea" rows="2" style="border:none;padding:0;resize:none"
                  :placeholder="t('pgInputPlaceholder')"
                  @keydown.enter.exact.prevent="send"></textarea>
        <div style="display:flex;justify-content:space-between;align-items:center;margin-top:10px;gap:10px;flex-wrap:wrap">
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
            <select v-if="configuredModels.length" v-model="model" class="form-select" style="width:auto;min-width:260px">
              <optgroup v-for="grp in groupedModels" :key="grp.providerName" :label="grp.providerName">
                <option v-for="item in grp.models" :key="item.configId + '::' + item.modelId" :value="item.label">
                  {{ item.modelId }}{{ item.isDefault ? ' (默认)' : '' }}
                </option>
              </optgroup>
            </select>
            <span v-else style="font-size:12px;color:#b45309">{{ t('pgNoModels') }}</span>
            <button v-if="canConfigModels" type="button" class="btn-link" style="font-size:12px" @click="router.push('/console/c09')">{{ t('pgModelConfig') }}</button>
          </div>
          <button class="btn btn-primary btn-sm" :disabled="!configuredModels.length" @click="send">{{ t('pgSend') }}</button>
        </div>
      </div>
    </main>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from "vue";
import { useRoute, useRouter } from "vue-router";
import { api, toast } from "../api.js";
import { t } from "../i18n.js";

const route = useRoute();
const router = useRouter();
const canConfigModels = computed(() => {
  try {
    const roles = JSON.parse(localStorage.getItem("mcp_vue_roles") || "[]");
    return Array.isArray(roles) && roles.some((r) => ["PLATFORM_ADMIN", "ORG_ADMIN"].includes(r));
  } catch {
    return false;
  }
});
const model = ref("");
const configuredModels = ref([]);
const input = ref("");
const remoteMcps = ref([]);
const skills = ref([]);
const mountedMcps = ref(["M0060100045", "M0060100021"]);
const mountedSkills = ref(["S0060100001"]);

const groupedModels = computed(() => {
  const map = new Map();
  for (const item of configuredModels.value) {
    if (!map.has(item.providerName)) map.set(item.providerName, []);
    map.get(item.providerName).push(item);
  }
  return Array.from(map.entries()).map(([providerName, models]) => ({ providerName, models }));
});

const messages = ref([
  { role: "user", text: "请汇总 2026 年核心业务线的 MCP 调用量数据，并调用图表处理 MCP 生成柱状图展示。" },
  {
    role: "ai",
    toolCall: { mcpName: "智能图表处理 MCP", toolName: "generate_bar_chart", latencyMs: 186, arguments: { title: "2026 核心业务线调用量对比" }, result: { status: "success", chartType: "bar" } },
    chart: {
      title: "各核心业务线 MCP 月均调用量对比（万次）",
      bars: [
        { label: "智慧办公协同", value: 146.7, color: "#1677FF" },
        { label: "营销业务支撑", value: 118.2, color: "#0EA5E9" },
        { label: "云网运维排障", value: 89.5, color: "#10B981" },
        { label: "数据可视化分析", value: 67.4, color: "#8B5CF6" },
      ],
    },
    text: "已通过模型 Qwen3-Coder-480B 调用「智能图表处理 MCP」生成柱状图。您也可以点击左侧「⚠ 高危调账 (触发 HITL)」体验人工二次确认拦截。",
  },
]);

const mcpName = (code) => remoteMcps.value.find((m) => m.mcpCode === code)?.nameCn || code;
const skillName = (code) => skills.value.find((s) => s.skillCode === code)?.nameCn || code;

async function load() {
  const [mRes, sRes, mdlRes] = await Promise.all([
    api("/api/v1/market/mcps"),
    api("/api/v1/market/skills"),
    api("/api/v1/playground/models"),
  ]);
  remoteMcps.value = (mRes.items || []).filter((m) => m.invokeMode === "REMOTE");
  skills.value = sRes.items || [];
  configuredModels.value = mdlRes.items || [];
  if (configuredModels.value.length) {
    const def = configuredModels.value.find((x) => x.isDefault) || configuredModels.value[0];
    model.value = def.label;
  }
  // Support deep-links from Employee Workbench (?mcp=, ?skill=, ?q=)
  const qMcp = typeof route.query.mcp === "string" ? route.query.mcp.trim() : "";
  if (qMcp && !mountedMcps.value.includes(qMcp)) {
    mountedMcps.value = [...mountedMcps.value, qMcp];
  }
  const qSkill = typeof route.query.skill === "string" ? route.query.skill.trim() : "";
  if (qSkill && !mountedSkills.value.includes(qSkill)) {
    mountedSkills.value = [...mountedSkills.value, qSkill];
  }
  const qPrompt = typeof route.query.q === "string" ? route.query.q.trim() : "";
  if (qPrompt) {
    input.value = qPrompt;
    if (configuredModels.value.length) {
      await send();
    }
  }
}

async function sendPreset(text) {
  input.value = text;
  await send();
}

async function send() {
  const prompt = input.value.trim();
  if (!prompt) return;
  messages.value.push({ role: "user", text: prompt });
  input.value = "";
  const r = await api("/api/v1/playground/chat", {
    method: "POST",
    body: { prompt, model: model.value, mountedMcps: mountedMcps.value, mountedSkills: mountedSkills.value },
  });
  messages.value.push({ role: "ai", ...r, originalPrompt: prompt });
}

async function approveHitl(msg) {
  msg.hitlHandled = true;
  const r = await api("/api/v1/playground/chat", {
    method: "POST",
    body: {
      prompt: msg.originalPrompt,
      model: model.value,
      mountedMcps: mountedMcps.value,
      mountedSkills: mountedSkills.value,
      hitlApproved: true,
    },
  });
  messages.value.push({ role: "ai", ...r });
  toast("✓ 已人工确认放行高危工具调用");
}

function rejectHitl(msg) {
  msg.hitlHandled = true;
  messages.value.push({ role: "ai", text: "已按您的指令拦截本次高危调账操作，未向业务系统发起任何变更。" });
  toast("已人工拦截高危调用");
}

onMounted(load);
</script>
