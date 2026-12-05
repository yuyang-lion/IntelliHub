<template>
  <div style="display:flex;flex-direction:column;gap:18px">
    <h2 style="font-size:20px">企业治理总览（C01 机构应用 / C06 审计 / IAM 角色与 SoD）</h2>

    <div style="display:grid;grid-template-columns:1fr 1fr;gap:16px">
      <div class="card">
        <h3 style="font-size:15px;margin-bottom:10px">C01 多租户应用列表</h3>
        <table class="table">
          <thead><tr><th>应用编码</th><th>应用名称</th><th>QPS</th><th>主密钥管理员</th></tr></thead>
          <tbody>
            <tr v-for="a in apps" :key="a.appCode">
              <td><code>{{ a.appCode }}</code></td><td><strong>{{ a.appName }}</strong></td><td>{{ a.maxQps }}</td><td>{{ a.keyAdmin }}</td>
            </tr>
          </tbody>
        </table>
      </div>

      <div class="card">
        <h3 style="font-size:15px;margin-bottom:10px">I03 IAM 角色矩阵（供 BPMN 节点绑定）</h3>
        <table class="table">
          <thead><tr><th>角色编码</th><th>角色名称</th><th>数据域</th></tr></thead>
          <tbody>
            <tr v-for="r in roles" :key="r.roleCode">
              <td><code>{{ r.roleCode }}</code></td><td><strong>{{ r.roleName }}</strong></td><td><span class="badge badge-blue">{{ r.dataScope }}</span></td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <div class="card">
      <h3 style="font-size:15px;margin-bottom:10px">C06 全链路审计日志（MySQL `mcp_audit_log` 实时落库）</h3>
      <table class="table">
        <thead><tr><th>时间</th><th>Trace ID</th><th>MCP 服务 / 工具</th><th>调用方</th><th>耗时</th><th>状态</th></tr></thead>
        <tbody>
          <tr v-for="l in logs" :key="l.id || l.messageId">
            <td>{{ l.time }}</td>
            <td><code>{{ l.traceId }}</code></td>
            <td><strong>{{ l.mcpName }}</strong> · <code>{{ l.toolName }}</code></td>
            <td>{{ l.caller }} ({{ l.agent }})</td>
            <td>{{ l.latencyMs }}ms</td>
            <td><span class="badge badge-green">{{ l.status }}</span></td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from "vue";
import { api } from "../api.js";

const apps = ref([]);
const roles = ref([]);
const logs = ref([]);

onMounted(async () => {
  const [aRes, rRes, lRes] = await Promise.all([
    api("/api/v1/console/orgs-apps"),
    api("/api/v1/iam/roles"),
    api("/api/v1/console/audit/logs"),
  ]);
  apps.value = aRes.apps || [];
  roles.value = rRes.roles || [];
  logs.value = lRes.items || [];
});
</script>
