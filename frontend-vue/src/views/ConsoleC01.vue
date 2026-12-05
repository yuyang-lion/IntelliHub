<template>
  <ConsoleShell>
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:18px">
      <h2 style="font-size:20px">机构与应用管理（多租户与职责分离）</h2>
      <button class="btn btn-primary" @click="showAdd = true">+ 新增应用</button>
    </div>
    <div class="card" style="margin-bottom:18px">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px">
        <strong style="color:#0f3d8a">当前服务机构：00601 · 信息技术中心能力运营中心（归属组织：006 集团数智化部）</strong>
        <span class="badge badge-green">已入驻 · 生产可用</span>
      </div>
      <div style="font-size:12px;color:#6b7280">职责分离约束（SoD）：应用创建申请提交人与审批人不可为同一账号；每个应用必须绑定唯一主密钥管理员。</div>
    </div>
    <div class="card">
      <table class="data-table">
        <thead><tr><th>应用编码</th><th>应用名称</th><th>所属网关 / 数据中心</th><th>峰值 QPS / 超时</th><th>主密钥管理员</th><th>状态</th></tr></thead>
        <tbody>
          <tr v-for="a in apps" :key="a.appCode">
            <td><code>{{ a.appCode }}</code></td>
            <td><strong>{{ a.appName }}</strong></td>
            <td>{{ a.gateway }}</td>
            <td>{{ a.maxQps }} QPS / {{ (a.timeoutMs || 15000) / 1000 }}s</td>
            <td>{{ a.keyAdmin }}</td>
            <td><span class="badge" :class="a.status === 'CREATED' ? 'badge-blue' : 'badge-amber'">{{ a.status }}</span></td>
          </tr>
        </tbody>
      </table>
    </div>

    <div v-if="showAdd" class="backdrop" @click.self="showAdd = false">
      <div class="modal">
        <h3 style="margin-bottom:14px">新增接入应用（必须指定唯一主密钥管理员）</h3>
        <div class="form-group"><label class="form-label">* 应用名称</label><input v-model="form.appName" class="form-input" placeholder="如：智能客服 Agent 平台" /></div>
        <div class="form-group"><label class="form-label">* 峰值 QPS 上限</label><input v-model="form.maxQps" type="number" class="form-input" /></div>
        <div class="form-group"><label class="form-label">* 主密钥管理员</label><input v-model="form.keyAdmin" class="form-input" /></div>
        <div style="display:flex;justify-content:flex-end;gap:10px">
          <button class="btn btn-secondary" @click="showAdd = false">取消</button>
          <button class="btn btn-primary" @click="createApp">提交创建</button>
        </div>
      </div>
    </div>
  </ConsoleShell>
</template>

<script setup>
import { ref, reactive, onMounted } from "vue";
import ConsoleShell from "../components/ConsoleShell.vue";
import { api, toast } from "../api.js";

const apps = ref([]);
const showAdd = ref(false);
const form = reactive({ appName: "", maxQps: 500, keyAdmin: "张伟 (138****8001)" });

async function load() {
  const r = await api("/api/v1/console/orgs-apps");
  apps.value = r.apps || [];
}
async function createApp() {
  const r = await api("/api/v1/console/apps", { method: "POST", body: form });
  showAdd.value = false;
  toast(r.message);
  await load();
}
onMounted(load);
</script>
