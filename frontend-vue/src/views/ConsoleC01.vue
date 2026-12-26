<template>
  <ConsoleShell>
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:18px;gap:10px;flex-wrap:wrap">
      <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap">
        <h2 style="font-size:20px;margin:0">机构与应用管理（应用级主 API Key 与双活轮换）</h2>
        <span class="badge badge-blue">全局默认双活：{{ globalPolicy.enabled ? `${globalPolicy.graceHours}h (I04)` : '立即失效 (I04)' }}</span>
      </div>
      <button class="btn btn-primary" @click="showAdd = true">+ 新增应用</button>
    </div>
    <div class="card" style="margin-bottom:18px">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px;gap:8px;flex-wrap:wrap">
        <strong style="color:#0f3d8a">当前服务机构：00601 · 信息技术中心能力运营中心（归属组织：006 集团数智化部）</strong>
        <span class="badge badge-green">已入驻 · 生产可用</span>
      </div>
      <div style="font-size:12px;color:#6b7280;line-height:1.6">
        💡 <strong>应用主 API Key（<code>app_live_*</code>）适用场景</strong>：专用于 <strong>企业豆包 / Dify / 自研后端 / 团队共享机器人</strong> 等线上或多人共用系统（不绑定个人账号，人员离职/改密不中断服务，网关按应用 ACL 隔离 MCP 权限）。<br />
        员工本机桌面端（<strong>Cursor / Claude Code / WorkBuddy / 个人豆包</strong>）请统一使用门户 <code>P05</code> 个人 PAT（<code>ih_pat_*</code>）。
      </div>
    </div>
    <div class="card" style="overflow-x:auto">
      <table class="data-table">
        <thead>
          <tr>
            <th>应用编码 / 名称</th>
            <th>应用主 API Key (脱敏)</th>
            <th>双活过渡策略</th>
            <th>峰值 QPS / 管理员</th>
            <th>托管 / 订购 MCP</th>
            <th>状态</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="a in appsPager.pagedItems.value" :key="a.appCode">
            <td>
              <strong>{{ a.appName }}</strong>
              <div style="font-size:11px;color:#9ca3af"><code>{{ a.appCode }}</code> · {{ a.gateway }}</div>
            </td>
            <td>
              <template v-if="a.hasApiKey">
                <SecretKeyField :masked="a.apiKeyMasked" :raw="a.apiKey" />
                <div v-if="a.graceOldKeyMasked" style="font-size:11px;color:#d97706;margin-top:4px;display:flex;align-items:center;gap:4px;flex-wrap:wrap">
                  <span>过渡旧钥：</span>
                  <SecretKeyField :masked="a.graceOldKeyMasked" :raw="a.graceOldKey" compact color="#d97706" />
                  <span>(双活至 {{ a.graceExpireAt }})</span>
                </div>
              </template>
              <span v-else style="font-size:12px;color:#9ca3af">未签发 / 已吊销</span>
            </td>
            <td>
              <span class="badge" :class="a.customGraceHours !== null && a.customGraceHours !== undefined ? 'badge-violet' : 'badge-gray'">
                {{ a.customGraceHours !== null && a.customGraceHours !== undefined ? `自定义 ${a.customGraceHours}h` : `继承 I04 (${a.effectiveGraceHours}h)` }}
              </span>
            </td>
            <td>
              <div>{{ a.maxQps }} QPS / {{ (a.timeoutMs || 15000) / 1000 }}s</div>
              <div style="font-size:11px;color:#6b7280">{{ a.keyAdmin }}</div>
            </td>
            <td>
              <span class="badge badge-blue">提供 {{ a.providedMcpCount || 0 }}</span>
              <span class="badge badge-green" style="margin-left:4px">订阅 {{ a.subscribedMcpCount || 0 }}</span>
            </td>
            <td><span class="badge" :class="a.status === 'CREATED' ? 'badge-blue' : 'badge-amber'">{{ a.status }}</span></td>
            <td>
              <div style="display:flex;gap:8px;flex-wrap:wrap">
                <button class="btn-link" @click="openKeyModal(a)">密钥/双活</button>
                <button class="btn-link" @click="activeApp = a">关联详情</button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
      <PaginationBar v-model:page="appsPager.page.value" v-model:page-size="appsPager.pageSize.value" :total="appsPager.total.value" :page-sizes="appsPager.pageSizes" />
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

    <!-- C01-M1 应用主 API Key 与双活策略弹窗 -->
    <div v-if="keyModalApp" class="backdrop" @click.self="keyModalApp = null">
      <div class="modal" style="max-width:580px">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px">
          <h3 style="margin:0">应用主 API Key 与双活轮换策略 · {{ keyModalApp.appName }}</h3>
          <button class="btn-link" @click="keyModalApp = null">✕ 关闭</button>
        </div>
        <p style="font-size:12px;color:#64748b;margin-bottom:12px;line-height:1.55">
          💡 <strong>企业线上 / 团队共享专用</strong>（如企业豆包、Dify、自研 Agent 后端）：1 把 <code>app_live_*</code> 通调该应用已获批的所有 MCP，权限由网关 ACL 隔离。员工本机 WorkBuddy / Cursor 请用 <code>P05</code> 个人 PAT。
        </p>

        <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;padding:12px;margin-bottom:12px;font-size:12.5px">
          <div style="margin-bottom:6px;display:flex;align-items:center;gap:6px;flex-wrap:wrap">
            <strong>当前主密钥：</strong>
            <SecretKeyField v-if="keyModalApp.hasApiKey" :masked="keyModalApp.apiKeyMasked" :raw="keyModalApp.apiKey" />
            <span v-else style="color:#9ca3af">已吊销 / 未签发</span>
          </div>
          <div v-if="keyModalApp.graceOldKeyMasked" style="color:#d97706;font-size:12px;display:flex;align-items:center;gap:6px;flex-wrap:wrap">
            <span>过渡旧钥：</span>
            <SecretKeyField :masked="keyModalApp.graceOldKeyMasked" :raw="keyModalApp.graceOldKey" compact color="#d97706" />
            <span>（双活截止 {{ keyModalApp.graceExpireAt }}）</span>
          </div>
        </div>

        <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;padding:12px;margin-bottom:14px;font-size:12.5px">
          <div style="font-weight:600;margin-bottom:8px">双活过渡窗口策略</div>
          <label style="display:flex;align-items:center;gap:6px;margin-bottom:8px;cursor:pointer">
            <input type="radio" :value="false" v-model="policyDraft.useCustom" />
            继承 I04 全局默认策略（当前：{{ globalPolicy.enabled ? `${globalPolicy.graceHours} 小时双活` : '立即失效' }}）
          </label>
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
            <label style="display:flex;align-items:center;gap:6px;cursor:pointer">
              <input type="radio" :value="true" v-model="policyDraft.useCustom" />
              应用级自定义覆盖：
            </label>
            <input v-model.number="policyDraft.customHours" type="number" min="0" max="168" :disabled="!policyDraft.useCustom" class="form-input" style="width:76px;padding:4px 8px" />
            <span>小时</span>
            <button v-for="h in [12, 24, 48, 72, 0]" :key="h" type="button" class="btn btn-outline btn-sm" style="padding:2px 7px;font-size:11px"
                    @click="policyDraft.useCustom = true; policyDraft.customHours = h">{{ h === 0 ? '0h立即失效' : `${h}h` }}</button>
          </div>
        </div>

        <div v-if="freshAppKey" style="background:#ecfdf5;border:1px solid #a7f3d0;border-radius:8px;padding:12px;margin-bottom:14px">
          <div style="font-size:12px;font-weight:700;color:#047857;margin-bottom:6px">✓ 新主 API Key 签发成功（点击图标可切换明文或一键复制）</div>
          <SecretKeyField :masked="freshAppKey" :raw="freshAppKey" color="#065f46" />
        </div>

        <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap">
          <button v-if="keyModalApp.hasApiKey" class="btn btn-secondary btn-sm" style="color:#dc2626;border-color:#fecaca" @click="revokeKey">立即吊销全部密钥</button>
          <div style="display:flex;gap:8px;margin-left:auto">
            <button class="btn btn-outline btn-sm" @click="saveKeyPolicy">仅保存双活策略</button>
            <button class="btn btn-primary btn-sm" @click="rotateKey">{{ keyModalApp.hasApiKey ? '轮换主 API Key' : '签发新 API Key' }}</button>
          </div>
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
import SecretKeyField from "../components/SecretKeyField.vue";
import PaginationBar from "../components/PaginationBar.vue";
import { usePagination } from "../composables/usePagination.js";
import { api, toast } from "../api.js";

const router = useRouter();
const apps = ref([]);
const appsPager = usePagination(apps, { pageSize: 10 });
const globalPolicy = reactive({ enabled: true, graceHours: 24 });
const activeApp = ref(null);
const keyModalApp = ref(null);
const freshAppKey = ref("");
const policyDraft = reactive({ useCustom: false, customHours: 72 });
const showAdd = ref(false);
const form = reactive({ appName: "", maxQps: 500, keyAdmin: "张伟 (138****8001)" });

async function load() {
  const r = await api("/api/v1/console/orgs-apps");
  apps.value = r.apps || [];
  if (r.globalKeyRotationPolicy) {
    globalPolicy.enabled = Boolean(r.globalKeyRotationPolicy.enabled);
    globalPolicy.graceHours = Number(r.globalKeyRotationPolicy.graceHours ?? 24);
  }
  if (keyModalApp.value) {
    const updated = apps.value.find((x) => x.appCode === keyModalApp.value.appCode);
    if (updated) keyModalApp.value = updated;
  }
}
function openKeyModal(a) {
  keyModalApp.value = a;
  freshAppKey.value = "";
  const hasCustom = a.customGraceHours !== null && a.customGraceHours !== undefined;
  policyDraft.useCustom = hasCustom;
  policyDraft.customHours = hasCustom ? Number(a.customGraceHours) : 72;
}
async function saveKeyPolicy() {
  const body = { customGraceHours: policyDraft.useCustom ? policyDraft.customHours : null };
  const r = await api(`/api/v1/console/apps/${keyModalApp.value.appCode}/key/policy`, { method: "PUT", body });
  toast("✓ " + r.message);
  await load();
}
async function rotateKey() {
  const r = await api(`/api/v1/console/apps/${keyModalApp.value.appCode}/key/rotate`, { method: "POST" });
  freshAppKey.value = r.newKey;
  toast("✓ " + r.message);
  await load();
}
async function revokeKey() {
  const r = await api(`/api/v1/console/apps/${keyModalApp.value.appCode}/key/revoke`, { method: "POST" });
  freshAppKey.value = "";
  toast("✓ " + r.message);
  await load();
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
