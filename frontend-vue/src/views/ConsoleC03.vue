<template>
  <ConsoleShell>
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:18px">
      <h2 style="font-size:20px">存量 API 零代码封装引擎（API-to-MCP）</h2>
      <span class="badge badge-blue">支持网关零代码实时协议转换</span>
    </div>
    <div class="card" style="margin-bottom:16px">
      <div style="display:grid;grid-template-columns:1fr 1fr;gap:14px;margin-bottom:14px">
        <div class="form-group"><label class="form-label">* 封装后 MCP 英文名</label><input v-model="nameEn" class="form-input" /></div>
        <div class="form-group"><label class="form-label">* 封装后 MCP 中文名</label><input v-model="nameCn" class="form-input" /></div>
      </div>
      <div style="display:grid;grid-template-columns:1fr 1fr;gap:14px">
        <div @click="wrapMode = 'GATEWAY_PROXY'" style="cursor:pointer;padding:14px;border-radius:8px;border:1.5px solid" :style="{ borderColor: wrapMode === 'GATEWAY_PROXY' ? '#1677ff' : '#e5e7eb', background: wrapMode === 'GATEWAY_PROXY' ? '#eff6ff' : '#fff' }">
          <strong>● 模式 A：网关零代码托管代理（推荐 · 免部署）</strong>
          <div style="font-size:12px;color:#4b5563;margin-top:4px">MCP Gateway 自动编译路由并完成 JSON-RPC ↔ REST 协议转换，提交后立即可用。</div>
        </div>
        <div @click="wrapMode = 'ARTIFACT_PKG'" style="cursor:pointer;padding:14px;border-radius:8px;border:1.5px solid" :style="{ borderColor: wrapMode === 'ARTIFACT_PKG' ? '#1677ff' : '#e5e7eb', background: wrapMode === 'ARTIFACT_PKG' ? '#eff6ff' : '#fff' }">
          <strong>○ 模式 B：导出标准引擎制品包（独立部署）</strong>
          <div style="font-size:12px;color:#4b5563;margin-top:4px">自动构建容器镜像 + 配置文件 + 安全扫描报告，供提供方私有环境部署。</div>
        </div>
      </div>
    </div>
    <div class="card">
      <h3 style="font-size:15px;margin-bottom:12px">勾选企业网关（AMG）已发布 API（自动生成 Tool Schema）</h3>
      <table class="data-table">
        <thead><tr><th style="width:40px">选择</th><th>API 编码 : 版本</th><th>HTTP 路径</th><th>自动映射 Tool 名</th><th>风险等级</th></tr></thead>
        <tbody>
          <tr v-for="a in apis" :key="a.apiCode">
            <td><input type="checkbox" :value="a.apiCode" v-model="selected" /></td>
            <td><code>{{ a.apiCode }}:{{ a.version }}</code></td>
            <td><span class="badge badge-gray">{{ a.method }}</span> <code>{{ a.path }}</code></td>
            <td><strong>{{ a.defaultTool }}</strong><div style="font-size:11px;color:#6b7280">{{ a.cnName }} — {{ a.desc }}</div></td>
            <td><span class="badge" :class="a.risk === 'WRITE' ? 'badge-blue' : 'badge-green'">{{ a.risk }}</span></td>
          </tr>
        </tbody>
      </table>
      <div style="display:flex;justify-content:flex-end;margin-top:16px">
        <button class="btn btn-primary" @click="submitWrap">⚡ 一键提交封装并同步至 MCP 广场 →</button>
      </div>
    </div>
  </ConsoleShell>
</template>

<script setup>
import { ref, onMounted } from "vue";
import { useRouter } from "vue-router";
import ConsoleShell from "../components/ConsoleShell.vue";
import { api, toast } from "../api.js";

const router = useRouter();
const apis = ref([]);
const selected = ref(["S10060105227", "S10060105277"]);
const wrapMode = ref("GATEWAY_PROXY");
const nameEn = ref("crm-zero-code-mcp");
const nameCn = ref("存量CRM零代码封装 MCP");

async function load() {
  const r = await api("/api/v1/console/legacy-apis");
  apis.value = r.items || [];
}
async function submitWrap() {
  const r = await api("/api/v1/console/wrappers", { method: "POST", body: { nameEn: nameEn.value, nameCn: nameCn.value, wrapMode: wrapMode.value, apiCodes: selected.value } });
  toast(r.message);
  router.push(`/portal/mcp/${r.mcp.mcpCode}`);
}
onMounted(load);
</script>
