<template>
  <ConsoleShell>
    <!-- I01 组织架构 -->
    <template v-if="mode === 'I01'">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:18px">
        <h2 style="font-size:20px">I01 企业级多级组织架构与服务机构映射</h2>
        <div style="display:flex;gap:10px">
          <button class="btn btn-outline btn-sm" @click="syncHr">⚡ 立即同步 OA / LDAP</button>
          <button class="btn btn-primary btn-sm" @click="showAddOrg = true">+ 新增子组织</button>
        </div>
      </div>
      <div style="display:grid;grid-template-columns:300px 1fr;gap:18px;align-items:start">
        <div class="card" style="padding:14px">
          <strong style="font-size:13px;display:block;margin-bottom:10px">企业行政组织树 ({{ orgUnits.length }})</strong>
          <div v-for="o in orgUnits" :key="o.orgId" @click="selectedOrgId = o.orgId"
               style="cursor:pointer;padding:9px 10px;border-radius:6px;margin-bottom:4px;font-size:12.5px;display:flex;justify-content:space-between"
               :style="{ background: selectedOrgId === o.orgId ? '#eff6ff' : 'transparent', color: selectedOrgId === o.orgId ? '#1d4ed8' : '#374151', fontWeight: selectedOrgId === o.orgId ? 600 : 400 }">
            <span>{{ o.parentId ? '└ ' : '' }}{{ o.orgName }}</span>
            <span class="badge badge-gray">{{ o.memberCount }}人</span>
          </div>
        </div>
        <div v-if="curOrg" class="card">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px">
            <h3>{{ curOrg.orgName }} (编码：{{ curOrg.orgCode }})</h3>
            <span class="badge badge-green">{{ curOrg.source }} · 同步于 {{ curOrg.lastSync }}</span>
          </div>
          <div style="font-size:12.5px;color:#4b5563;margin-bottom:14px">
            负责人：<strong>{{ curOrg.leader }}</strong> &nbsp;|&nbsp; 物化路径：<code>{{ curOrg.orgPath }}</code> &nbsp;|&nbsp; 关联服务机构：{{ (curOrg.linkedServiceOrgs || []).join(', ') || '暂无' }}
          </div>
          <button class="btn btn-outline btn-sm" @click="bindServiceOrg">+ 关联 5 位服务机构</button>
        </div>
      </div>

      <div v-if="showAddOrg" class="backdrop" @click.self="showAddOrg = false">
        <div class="modal">
          <h3 style="margin-bottom:12px">新增子组织</h3>
          <div class="form-group"><label class="form-label">* 组织编码</label><input v-model="newOrg.orgCode" class="form-input" placeholder="如：00604" /></div>
          <div class="form-group"><label class="form-label">* 组织名称</label><input v-model="newOrg.orgName" class="form-input" placeholder="如：AI 基础设施研发部" /></div>
          <div class="form-group"><label class="form-label">负责人</label><input v-model="newOrg.leader" class="form-input" /></div>
          <div style="display:flex;justify-content:flex-end;gap:10px">
            <button class="btn btn-secondary" @click="showAddOrg = false">取消</button>
            <button class="btn btn-primary" @click="submitOrg">确定创建</button>
          </div>
        </div>
      </div>
    </template>

    <!-- I02 账户与 4A 从账号 -->
    <template v-else-if="mode === 'I02'">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:18px">
        <h2 style="font-size:20px">I02 账户与 4A 主从账号全生命周期管理</h2>
        <button class="btn btn-primary btn-sm" @click="showAddUser = true">+ 新增账户 / 4A 开户</button>
      </div>
      <div class="card">
        <table class="data-table">
          <thead><tr><th>员工 / 工号</th><th>4A 主从账号</th><th>所属组织</th><th>角色</th><th>有效期</th><th>状态</th><th>操作</th></tr></thead>
          <tbody>
            <tr v-for="u in users" :key="u.userId">
              <td><strong>{{ u.name }}</strong><div style="font-size:11px;color:#9ca3af">{{ u.empNo }} · {{ u.phoneMasked }}</div></td>
              <td><code>{{ u.master4aId }}</code> / <code>{{ u.subAccount }}</code></td>
              <td>{{ u.orgName }}</td>
              <td><span v-for="r in u.roles" :key="r" class="badge badge-blue" style="margin-right:4px">{{ r }}</span></td>
              <td>{{ u.expireAt }}</td>
              <td><span class="badge" :class="u.status === 'ACTIVE' ? 'badge-green' : u.status === 'LOCKED' ? 'badge-red' : 'badge-amber'">{{ u.status }}</span></td>
              <td style="white-space:nowrap">
                <button class="btn-link" @click="userAct(u.userId, 'renew')">续期1年</button>
                <button class="btn-link" @click="userAct(u.userId, 'status', { status: u.status === 'LOCKED' ? 'ACTIVE' : 'LOCKED' })">{{ u.status === 'LOCKED' ? '解锁' : '冻结' }}</button>
                <button class="btn-link danger" @click="offboardUser(u.userId)">离职销户</button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <div v-if="showAddUser" class="backdrop" @click.self="showAddUser = false">
        <div class="modal">
          <h3 style="margin-bottom:12px">新增账户 / 4A 从账号开户（有效期 ≤ 1 年）</h3>
          <div class="form-group"><label class="form-label">* 姓名</label><input v-model="newUser.name" class="form-input" placeholder="如：刘洋" /></div>
          <div class="form-group"><label class="form-label">* 4A 主账号</label><input v-model="newUser.master4aId" class="form-input" placeholder="如：liuyang" /></div>
          <div style="display:flex;justify-content:flex-end;gap:10px">
            <button class="btn btn-secondary" @click="showAddUser = false">取消</button>
            <button class="btn btn-primary" @click="submitUser">提交开户</button>
          </div>
        </div>
      </div>
    </template>

    <!-- I03 角色权限与 SoD -->
    <template v-else-if="mode === 'I03'">
      <h2 style="font-size:20px;margin-bottom:18px">I03 角色权限矩阵（RBAC）与职责分离（SoD）</h2>
      <div style="display:grid;grid-template-columns:1fr 380px;gap:18px;align-items:start">
        <div class="card">
          <h3 style="font-size:15px;margin-bottom:12px">平台角色矩阵（可直接绑定至 C07 BPMN 审批节点）</h3>
          <table class="data-table">
            <thead><tr><th>角色编码</th><th>角色名称</th><th>数据域</th><th>说明</th></tr></thead>
            <tbody>
              <tr v-for="r in roles" :key="r.roleCode">
                <td><code>{{ r.roleCode }}</code></td>
                <td><strong>{{ r.roleName }}</strong></td>
                <td><span class="badge badge-blue">{{ r.dataScope }}</span></td>
                <td style="font-size:12px;color:#4b5563">{{ r.desc }}</td>
              </tr>
            </tbody>
          </table>
        </div>
        <div class="card">
          <h3 style="font-size:15px;margin-bottom:12px">职责分离 (SoD) 全局策略</h3>
          <div v-for="s in sodRules" :key="s.id" style="padding:12px;background:#f8fafc;border-radius:8px;margin-bottom:10px;border:1px solid #e5e7eb">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:4px">
              <strong>{{ s.id }} · {{ s.name }}</strong>
              <input type="checkbox" :checked="s.enabled" @change="toggleSod(s.id, $event.target.checked)" />
            </div>
            <div style="font-size:12px;color:#6b7280">{{ s.desc }}</div>
          </div>
        </div>
      </div>
    </template>

    <!-- I04 认证体系与 IdP -->
    <template v-else>
      <h2 style="font-size:20px;margin-bottom:18px">I04 企业认证体系（IdP / OAuth 2.1）与活跃会话管控</h2>
      <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:14px;margin-bottom:18px">
        <div v-for="p in providers" :key="p.id" class="card">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px">
            <strong>{{ p.name }}</strong>
            <span class="badge" :class="p.enabled ? 'badge-green' : 'badge-gray'">{{ p.enabled ? '已启用' : '已停用' }}</span>
          </div>
          <div style="font-size:12px;color:#6b7280;margin-bottom:8px">{{ p.protocol }} · {{ p.lastTest }}</div>
          <div style="display:flex;gap:8px">
            <button class="btn btn-outline btn-sm" @click="idpAct(p.id, 'test')">⚡ 测试连通</button>
            <button class="btn btn-secondary btn-sm" @click="idpAct(p.id, 'toggle')">{{ p.enabled ? '停用' : '启用' }}</button>
          </div>
        </div>
      </div>
      <div class="card">
        <h3 style="font-size:15px;margin-bottom:12px">全站活跃会话列表（强制踢出即时吊销）</h3>
        <table class="data-table">
          <thead><tr><th>会话 ID</th><th>用户</th><th>认证方式</th><th>IP / 设备</th><th>活跃状态</th><th>操作</th></tr></thead>
          <tbody>
            <tr v-for="s in sessions" :key="s.sessionId">
              <td><code>{{ s.sessionId }}</code></td><td><strong>{{ s.userName }}</strong></td><td>{{ s.loginType }}</td><td>{{ s.ip }} · {{ s.device }}</td><td>{{ s.lastActiveAt }}</td>
              <td><button class="btn-link danger" @click="kickSession(s.sessionId)">强制踢出</button></td>
            </tr>
          </tbody>
        </table>
      </div>
    </template>
  </ConsoleShell>
</template>

<script setup>
import { ref, reactive, computed, onMounted, watch } from "vue";
import { useRoute } from "vue-router";
import ConsoleShell from "../components/ConsoleShell.vue";
import { api, toast } from "../api.js";

const route = useRoute();
const mode = computed(() => route.meta.iamMode || "I01");
const orgUnits = ref([]);
const selectedOrgId = ref("00601");
const users = ref([]);
const roles = ref([]);
const sodRules = ref([]);
const providers = ref([]);
const sessions = ref([]);
const showAddOrg = ref(false);
const showAddUser = ref(false);
const newOrg = reactive({ orgCode: "", orgName: "", leader: "周工" });
const newUser = reactive({ name: "", master4aId: "" });

const curOrg = computed(() => orgUnits.value.find((o) => o.orgId === selectedOrgId.value) || orgUnits.value[0]);

async function load() {
  if (mode.value === "I01") {
    const r = await api("/api/v1/iam/orgs");
    orgUnits.value = r.orgUnits || [];
  } else if (mode.value === "I02") {
    const r = await api("/api/v1/iam/users");
    users.value = r.items || [];
  } else if (mode.value === "I03") {
    const r = await api("/api/v1/iam/roles");
    roles.value = r.roles || [];
    sodRules.value = r.sodRules || [];
  } else {
    const r = await api("/api/v1/iam/auth-config");
    providers.value = r.providers || [];
    sessions.value = r.sessions || [];
  }
}

async function syncHr() { const r = await api("/api/v1/iam/orgs/sync-hr", { method: "POST" }); toast(r.summary); await load(); }
async function submitOrg() { const r = await api("/api/v1/iam/orgs", { method: "POST", body: { parentId: selectedOrgId.value, ...newOrg } }); showAddOrg.value = false; toast(r.message); await load(); }
async function bindServiceOrg() { const r = await api(`/api/v1/iam/orgs/${selectedOrgId.value}/bind-service-org`, { method: "POST", body: { serviceOrgCode: "00602", serviceOrgName: "一级营销能力中心" } }); toast(r.message); await load(); }
async function submitUser() { const r = await api("/api/v1/iam/users", { method: "POST", body: newUser }); showAddUser.value = false; toast(r.message); await load(); }
async function userAct(uid, act, body = {}) { const r = await api(`/api/v1/iam/users/${uid}/${act}`, { method: "POST", body }); toast(r.message); await load(); }
async function offboardUser(uid) {
  try { await userAct(uid, "offboard", {}); }
  catch (e) { toast(e.message); }
}
async function toggleSod(id, enabled) { const r = await api("/api/v1/iam/sod-rules", { method: "PUT", body: { id, enabled } }); toast(r.message); await load(); }
async function idpAct(id, act) { const r = await api(`/api/v1/iam/providers/${id}/${act}`, { method: "POST" }); toast(r.message); await load(); }
async function kickSession(sid) { const r = await api(`/api/v1/iam/sessions/${sid}`, { method: "DELETE" }); toast(r.message); await load(); }

onMounted(load);
watch(mode, load);
</script>
