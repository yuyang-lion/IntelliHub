<template>
  <ConsoleShell>
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:18px;gap:10px;flex-wrap:wrap">
      <h2 style="font-size:20px;margin:0">机构与应用管理（多租户与职责分离）</h2>
      <button class="btn btn-primary" @click="showAdd = true">+ 新增应用</button>
    </div>
    <div class="card" style="margin-bottom:18px">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px;gap:8px;flex-wrap:wrap">
        <strong style="color:#0f3d8a">当前服务机构：00601 · 信息技术中心能力运营中心（归属组织：006 集团数智化部）</strong>
        <span class="badge badge-green">已入驻 · 生产可用</span>
      </div>
      <div style="font-size:12px;color:#6b7280">职责分离约束（SoD）：应用创建申请提交人与审批人不可为同一账号；每个应用必须绑定唯一主密钥管理员。业务应用在此登记后，可作为消费方通过网关调用广场 MCP，也可作为提供方托管 MCP 服务。</div>
    </div>
    <div class="card" style="overflow-x:auto">
      <table class="data-table">
        <thead>
          <tr>
            <th>应用编码</th>
            <th>应用名称</th>
            <th>所属网关 / 数据中心</th>
            <th>峰值 QPS / 超时</th>
            <th>主密钥管理员</th>
            <th>托管 MCP</th>
            <th>已订购 MCP</th>
            <th>状态</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="a in apps" :key="a.appCode">
            <td><code>{{ a.appCode }}</code></td>
            <td><strong>{{ a.appName }}</strong></td>
            <td>{{ a.gateway }}</td>
            <td>{{ a.maxQps }} QPS / {{ (a.timeoutMs || 15000) / 1000 }}s</td>
            <td>{{ a.keyAdmin }}</td>
            <td><span class="badge badge-blue">{{ a.providedMcpCount || 0 }} 个</span></td>
            <td><span class="badge badge-green">{{ a.subscribedMcpCount || 0 }} 个</span></td>
            <td><span class="badge" :class="a.status === 'CREATED' ? 'badge-blue' : 'badge-amber'">{{ a.status }}</span></td>
            <td><button class="btn-link" @click="activeApp = a">关联详情</button></td>
          </tr>
        </tbody>
      </table>
    </div>

    <!-- 新增应用弹窗 -->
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

    <!-- 应用 ↔ MCP 关联明细抽屉 -->
    <div v-if="activeApp" class="drawer-backdrop" @click.self="activeApp = null">
      <div class="drawer" style="width:560px;max-width:95vw">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px">
          <h3 style="margin:0">应用关联 MCP 明细 · {{ activeApp.appName }}</h3>
          <button class="btn-link" @click="activeApp = null">✕ 关闭</button>
        </div>
        <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;padding:10px 12px;margin-bottom:16px;font-size:12.5px;display:flex;flex-direction:column;gap:4px">
          <div><strong>应用编码：</strong><code>{{ activeApp.appCode }}</code> &nbsp;|&nbsp; <strong>网关：</strong>{{ activeApp.gateway }}</div>
          <div><strong>限流配额：</strong>{{ activeApp.maxQps }} QPS / {{ (activeApp.timeoutMs || 15000) / 1000 }}s &nbsp;|&nbsp; <strong>主密钥管理员：</strong>{{ activeApp.keyAdmin }}</div>
        </div>

        <h4 style="font-size:13.5px;margin-bottom:8px">作为提供方托管的 MCP 服务 ({{ activeApp.providedMcps?.length || 0 }})</h4>
        <div v-if="activeApp.providedMcps?.length" style="display:flex;flex-direction:column;gap:8px;margin-bottom:18px">
          <div v-for="m in activeApp.providedMcps" :key="m.mcpCode"
               style="display:flex;justify-content:space-between;align-items:center;padding:9px 12px;background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;font-size:12.5px">
            <div>
              <strong>{{ m.nameCn }}</strong>
              <div style="font-size:11px;color:#6b7280"><code>{{ m.mcpCode }}</code> · {{ m.invokeMode }}</div>
            </div>
            <div style="display:flex;align-items:center;gap:8px">
              <span class="badge badge-green">{{ m.marketStatus }}</span>
              <button class="btn-link" @click="goMcp(m.mcpCode)">查看 →</button>
            </div>
          </div>
        </div>
        <div v-else style="font-size:12px;color:#9ca3af;margin-bottom:18px">该应用暂未托管对外发布的 MCP 服务</div>

        <h4 style="font-size:13.5px;margin-bottom:8px">作为消费方已订购的 MCP 授权 ({{ activeApp.subscribedMcps?.length || 0 }})</h4>
        <div v-if="activeApp.subscribedMcps?.length" style="display:flex;flex-direction:column;gap:8px">
          <div v-for="s in activeApp.subscribedMcps" :key="s.mcpCode + s.grantType"
               style="display:flex;justify-content:space-between;align-items:center;padding:9px 12px;background:#ecfdf5;border:1px solid #a7f3d0;border-radius:8px;font-size:12.5px">
            <div>
              <strong>{{ s.mcpName }}</strong>
              <div style="font-size:11px;color:#065f46"><code>{{ s.mcpCode }}</code> · 有效期至 {{ s.expireAt }}</div>
            </div>
            <div style="display:flex;align-items:center;gap:8px">
              <span class="badge badge-blue">{{ s.grantType }}</span>
              <button class="btn-link" @click="goMcp(s.mcpCode)">查看 →</button>
            </div>
          </div>
        </div>
        <div v-else style="font-size:12px;color:#9ca3af">该应用暂未订购任何 MCP 正式或试用授权</div>
      </div>
    </div>
  </ConsoleShell>
</template>

<script setup>
import { ref, reactive, onMounted } from "vue";
import { useRouter } from "vue-router";
import ConsoleShell from "../components/ConsoleShell.vue";
import { api, toast } from "../api.js";

const router = useRouter();
const apps = ref([]);
const activeApp = ref(null);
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
function goMcp(code) {
  activeApp.value = null;
  router.push(`/portal/mcp/${code}`);
}
onMounted(load);
</script>
