<template>
  <div>
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:16px">
      <div>
        <h2 style="font-size:20px">P01 MCP 能力广场</h2>
        <div style="font-size:12px;color:#6b7280;margin-top:2px">企业级统一 MCP 服务目录 · 数据来自 Spring Boot 3 + MySQL</div>
      </div>
      <input v-model="q" class="form-input" style="width:260px" placeholder="搜索 MCP 服务名称..." @input="load" />
    </div>

    <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:16px">
      <div v-for="m in items" :key="m.mcpCode" class="card" style="display:flex;flex-direction:column;gap:10px">
        <div style="display:flex;align-items:center;gap:10px">
          <div :style="{ width:'38px',height:'38px',borderRadius:'8px',background:m.iconBg||'#dbeafe',color:m.iconColor||'#1d4ed8',display:'flex',alignItems:'center',justifyContent:'center',fontWeight:700 }">
            {{ m.iconText || 'M' }}
          </div>
          <div>
            <strong>{{ m.nameCn }}</strong>
            <div style="font-size:11px;color:#6b7280">{{ m.mcpCode }} · {{ m.orgName }}</div>
          </div>
        </div>
        <p style="font-size:12px;color:#4b5563;line-height:1.5;flex:1">{{ m.summary }}</p>
        <div style="display:flex;justify-content:space-between;align-items:center">
          <span class="badge badge-blue">{{ m.invokeMode }} · {{ (m.tools || []).length }} Tools</span>
          <div style="display:flex;gap:8px">
            <button class="btn btn-outline btn-sm" @click="applyTrial(m.mcpCode)">自助试用</button>
            <button class="btn btn-primary btn-sm" @click="invokeDemo(m)">在线单测</button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from "vue";
import { api, toast } from "../api.js";

const items = ref([]);
const q = ref("");

async function load() {
  const res = await api(`/api/v1/market/mcps?q=${encodeURIComponent(q.value)}`);
  items.value = res.items || [];
}

async function applyTrial(mcpCode) {
  const r = await api("/api/v1/subscriptions/trial", { method: "POST", body: { mcpCode } });
  toast(r.message);
}

async function invokeDemo(m) {
  const toolName = m.tools?.[0]?.toolName || "default_tool";
  const r = await api("/api/v1/inspector/invoke", { method: "POST", body: { mcpCode: m.mcpCode, toolName, arguments: { demo: true } } });
  toast(`✓ 调用 ${toolName} 成功 (${r.latencyMs}ms · msgId: ${r.messageId})`);
}

onMounted(load);
</script>
