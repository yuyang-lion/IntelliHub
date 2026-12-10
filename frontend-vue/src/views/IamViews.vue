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
      <div style="display:grid;grid-template-columns:320px 1fr;gap:18px;align-items:start">
        <div class="card" style="padding:14px">
          <strong style="font-size:13px;display:block;margin-bottom:10px">企业行政组织树 ({{ orgUnits.length }})</strong>
          <div v-for="o in orgUnits" :key="o.orgId" @click="selectedOrgId = o.orgId"
               style="cursor:pointer;padding:8px 10px;border-radius:6px;margin-bottom:4px;font-size:12.5px;display:flex;justify-content:space-between;align-items:center"
               :style="{
                 paddingLeft: (10 + orgDepth(o) * 18) + 'px',
                 background: selectedOrgId === o.orgId ? '#eff6ff' : 'transparent',
                 color: selectedOrgId === o.orgId ? '#1d4ed8' : '#374151',
                 fontWeight: selectedOrgId === o.orgId ? 600 : 400
               }">
            <span>{{ orgDepth(o) === 0 ? '🏢 ' : orgDepth(o) === 1 ? '├─ 🏛 ' : '└─ 👥 ' }}{{ o.orgName }}</span>
            <span class="badge badge-gray">{{ o.memberCount }}人</span>
          </div>
        </div>
        <div v-if="curOrg">
          <div class="card" style="margin-bottom:16px">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px">
              <h3>{{ curOrg.orgName }} (编码：{{ curOrg.orgCode }})</h3>
              <span class="badge badge-green">{{ curOrg.source }} · 同步于 {{ curOrg.lastSync }}</span>
            </div>
            <div style="font-size:12.5px;color:#4b5563;margin-bottom:14px">
              负责人：<strong>{{ curOrg.leader }}</strong> &nbsp;|&nbsp; 物化路径：<code>{{ curOrg.orgPath }}</code> &nbsp;|&nbsp; 关联服务机构：
              <span v-for="so in curOrg.linkedServiceOrgs || []" :key="so" class="badge badge-blue" style="margin-right:4px">{{ so }}</span>
              <span v-if="!curOrg.linkedServiceOrgs?.length">暂无</span>
            </div>
            <div style="display:flex;gap:8px">
              <button class="btn btn-primary btn-sm" @click="openAddUser(curOrg.orgId)">+ 新增成员</button>
              <button class="btn btn-outline btn-sm" @click="bindServiceOrg">+ 关联 5 位服务机构</button>
            </div>
          </div>

          <div class="card">
            <h3 style="font-size:15px;margin-bottom:12px">本组织成员列表 ({{ curOrgMembers.length }})</h3>
            <table class="data-table">
              <thead><tr><th>姓名 / 工号</th><th>4A 主从账号</th><th>角色</th><th>状态</th></tr></thead>
              <tbody>
                <tr v-for="u in curOrgMembers" :key="u.userId">
                  <td><strong>{{ u.name }}</strong> <span style="font-size:11px;color:#9ca3af">{{ u.empNo }}</span></td>
                  <td><code>{{ u.master4aId }}</code> / <code>{{ u.subAccount }}</code></td>
                  <td><span v-for="r in u.roles" :key="r" class="badge badge-blue" style="margin-right:4px">{{ r }}</span></td>
                  <td><span class="badge" :class="u.status === 'ACTIVE' ? 'badge-green' : u.status === 'LOCKED' ? 'badge-red' : 'badge-amber'">{{ u.status }}</span></td>
                </tr>
                <tr v-if="!curOrgMembers.length">
                  <td colspan="4" style="text-align:center;color:#9ca3af;padding:20px">当前节点下暂无直属登记成员</td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>
      </div>

      <div v-if="showAddOrg" class="backdrop" @click.self="showAddOrg = false">
        <div class="modal">
          <h3 style="margin-bottom:12px">新增子组织（上级：{{ curOrg?.orgName }}）</h3>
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
        <button class="btn btn-primary btn-sm" @click="openAddUser()">+ 新增账户 / 4A 开户</button>
      </div>
      <div class="card" style="overflow-x:auto">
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
                <button class="btn-link" @click="openRoleModal(u)">分配角色</button>
                <button class="btn-link" @click="openOrgModal(u)">调整组织</button>
                <button class="btn-link" @click="openResetPwdModal(u)">重置密码</button>
                <button class="btn-link" @click="userAct(u.userId, 'renew')">续期1年</button>
                <button class="btn-link" @click="userAct(u.userId, 'status', { status: u.status === 'LOCKED' ? 'ACTIVE' : 'LOCKED' })">{{ u.status === 'LOCKED' ? '解锁' : '冻结' }}</button>
                <button class="btn-link" @click="userAct(u.userId, 'kick')">踢下线</button>
                <button class="btn-link danger" @click="openOffboardModal(u)">离职销户</button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <!-- 角色勾选弹窗（含 SoD-003 实时冲突预警） -->
      <div v-if="roleModalUser" class="backdrop" @click.self="roleModalUser = null">
        <div class="modal">
          <h3 style="margin-bottom:8px">分配角色 · {{ roleModalUser.name }} ({{ roleModalUser.empNo }})</h3>
          <div v-if="sodConflict" style="background:#fef2f2;border:1px solid #fecaca;color:#b91c1c;padding:8px 10px;border-radius:6px;font-size:12px;margin-bottom:10px">
            ⚠ 触发 SOD-003 互斥策略：安全审计员严禁兼任平台超级管理员或服务提供者！
          </div>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;margin-bottom:14px">
            <label v-for="r in roles" :key="r.roleCode" style="display:flex;align-items:flex-start;gap:8px;padding:8px;background:#f8fafc;border-radius:6px;cursor:pointer;font-size:12.5px">
              <input type="checkbox" :value="r.roleCode" v-model="roleDraft" />
              <div><strong>{{ r.roleName }}</strong><div style="font-size:11px;color:#6b7280">{{ r.roleCode }}</div></div>
            </label>
          </div>
          <div style="display:flex;justify-content:flex-end;gap:10px">
            <button class="btn btn-secondary" @click="roleModalUser = null">取消</button>
            <button class="btn btn-primary" @click="saveUserRoles">保存角色授权</button>
          </div>
        </div>
      </div>

      <!-- 重置密码确认弹窗 -->
      <div v-if="resetPwdUser" class="backdrop" @click.self="resetPwdUser = null">
        <div class="modal">
          <h3 style="margin-bottom:10px">重置账户密码 · {{ resetPwdUser.name }} ({{ resetPwdUser.master4aId }})</h3>
          <div style="background:#eff6ff;border:1px solid #bfdbfe;color:#1e40af;padding:10px 12px;border-radius:6px;font-size:12.5px;margin-bottom:14px">
            重置后该账户密码将恢复为默认密码 <strong>12345678</strong>，并同步强制下线其当前在线会话。
          </div>
          <div class="form-group">
            <label class="form-label">重置后密码（默认 12345678）</label>
            <input v-model="resetPwdValue" class="form-input" placeholder="12345678" />
          </div>
          <div style="display:flex;justify-content:flex-end;gap:10px">
            <button class="btn btn-secondary" @click="resetPwdUser = null">取消</button>
            <button class="btn btn-primary" @click="confirmResetPwd">确认重置密码</button>
          </div>
        </div>
      </div>

      <!-- 离职交接与销户弹窗 -->
      <div v-if="offboardModalUser" class="backdrop" @click.self="offboardModalUser = null">
        <div class="modal">
          <h3 style="color:#b91c1c;margin-bottom:10px">离职交接与 4A 销户 · {{ offboardModalUser.name }}</h3>
          <div v-if="offboardModalUser.userId === 'u_zhangwei'" style="background:#fffbeb;border:1px solid #fde68a;color:#92400e;padding:10px;border-radius:6px;font-size:12px;margin-bottom:12px">
            ⚠ 该账号为「能力交付中心」主密钥管理员，销户前必须指定交接人以防生产密钥失控。
          </div>
          <div class="form-group">
            <label class="form-label">密钥与应用资产交接人</label>
            <select v-model="handoverTo" class="form-select">
              <option value="">不指定交接人（测试主密钥管理员拦截）</option>
              <option v-for="cand in users.filter(x => x.userId !== offboardModalUser.userId && x.status === 'ACTIVE')" :key="cand.userId" :value="cand.userId">
                {{ cand.name }} ({{ cand.empNo }} · {{ cand.orgName }})
              </option>
            </select>
          </div>
          <div style="display:flex;justify-content:flex-end;gap:10px">
            <button class="btn btn-secondary" @click="offboardModalUser = null">取消</button>
            <button class="btn btn-danger" @click="confirmOffboard">确认执行离职销户</button>
          </div>
        </div>
      </div>
    </template>

    <!-- I03 角色权限与 SoD -->
    <template v-else-if="mode === 'I03'">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:18px">
        <h2 style="font-size:20px">I03 角色权限矩阵（RBAC）与职责分离（SoD）</h2>
        <button class="btn btn-primary btn-sm" @click="showAddRole = true">+ 新建自定义角色</button>
      </div>
      <div style="display:grid;grid-template-columns:minmax(0,1fr) 360px;gap:16px;align-items:start">
        <div style="min-width:0">
          <div class="card" style="margin-bottom:16px;overflow-x:auto">
            <h3 style="font-size:15px;margin-bottom:12px">平台角色矩阵（点击行配置细粒度菜单/按钮权限）</h3>
            <table class="data-table">
              <thead><tr><th>角色编码</th><th>角色名称</th><th>数据域</th><th>权限数</th></tr></thead>
              <tbody>
                <tr v-for="r in roles" :key="r.roleCode" @click="selectRole(r)"
                    style="cursor:pointer"
                    :style="{ background: selectedRole?.roleCode === r.roleCode ? '#eff6ff' : '' }">
                  <td><code>{{ r.roleCode }}</code></td>
                  <td><strong>{{ r.roleName }}</strong><div style="font-size:11px;color:#6b7280">{{ r.desc }}</div></td>
                  <td><span class="badge badge-blue">{{ r.dataScope }}</span></td>
                  <td><span class="badge badge-gray">{{ (r.permissions || []).length }} 项</span></td>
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

        <!-- 右侧菜单/按钮细粒度权限勾选树 -->
        <div v-if="selectedRole" class="card" style="position:sticky;top:74px">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px">
            <h3 style="font-size:15px">权限树 · {{ selectedRole.roleName }}</h3>
            <span v-if="selectedRole.roleCode === 'SECURITY_AUDITOR'" class="badge badge-red">只读锁定</span>
          </div>
          <div v-for="grp in permTree" :key="grp.group" style="margin-bottom:12px;padding:10px;background:#f8fafc;border-radius:8px">
            <div style="font-size:12px;font-weight:700;color:#1e3a8a;margin-bottom:6px">{{ grp.group }}</div>
            <div style="display:grid;grid-template-columns:1fr 1fr;gap:6px">
              <label v-for="p in grp.items" :key="p.code" style="display:flex;align-items:center;gap:6px;font-size:12px;cursor:pointer">
                <input type="checkbox" :value="p.code" v-model="rolePermDraft" :disabled="selectedRole.roleCode === 'SECURITY_AUDITOR'" />
                <span><code>{{ p.code }}</code> {{ p.name }}</span>
              </label>
            </div>
          </div>
          <button class="btn btn-primary btn-sm" style="width:100%" :disabled="selectedRole.roleCode === 'SECURITY_AUDITOR'" @click="saveRolePerms">
            保存权限矩阵并实时下发
          </button>
        </div>
      </div>

      <div v-if="showAddRole" class="backdrop" @click.self="showAddRole = false">
        <div class="modal">
          <h3 style="margin-bottom:12px">新建自定义角色</h3>
          <div class="form-group"><label class="form-label">* 角色名称</label><input v-model="newRole.roleName" class="form-input" placeholder="如：省分运营专员" /></div>
          <div class="form-group">
            <label class="form-label">* 数据域</label>
            <select v-model="newRole.dataScope" class="form-select">
              <option value="SERVICE_ORG">本服务机构 (SERVICE_ORG)</option>
              <option value="ALL">平台全局 (ALL)</option>
            </select>
          </div>
          <div style="display:flex;justify-content:flex-end;gap:10px">
            <button class="btn btn-secondary" @click="showAddRole = false">取消</button>
            <button class="btn btn-primary" @click="submitRole">确定创建</button>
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

      <div class="card" style="margin-bottom:18px">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px">
          <h3 style="font-size:15px">MCP 网关 OAuth 2.1 与全局安全基线</h3>
          <button class="btn btn-primary btn-sm" @click="saveAuthCfg">保存并热更新基线</button>
        </div>
        <div style="display:grid;grid-template-columns:2fr 1fr 1fr;gap:12px;margin-bottom:10px">
          <div class="form-group" style="margin-bottom:0"><label class="form-label">RFC 9728 Protected Resource Metadata</label><input v-model="authCfg.rfc9728Endpoint" class="form-input" /></div>
          <div class="form-group" style="margin-bottom:0"><label class="form-label">JWT 令牌有效期 (分钟)</label><input v-model.number="authCfg.jwtTtlMin" type="number" class="form-input" /></div>
          <div class="form-group" style="margin-bottom:0"><label class="form-label">密码连续失败锁定次数</label><input v-model.number="authCfg.maxFailedAttempts" type="number" class="form-input" /></div>
        </div>
        <div style="display:flex;gap:20px;font-size:12.5px;padding-top:6px">
          <label style="display:flex;align-items:center;gap:6px"><input type="checkbox" v-model="authCfg.enforcePkce" /> 强制 OAuth 2.1 PKCE (S256)</label>
          <label style="display:flex;align-items:center;gap:6px"><input type="checkbox" v-model="authCfg.defaultObo" /> 默认启用 OBO 令牌隔离</label>
          <label style="display:flex;align-items:center;gap:6px"><input type="checkbox" v-model="authCfg.requireMfaHighRisk" /> 高危工具强制 MFA/HITL 二次确认</label>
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

    <!-- 开户弹窗（I01 / I02 共用，支持指定所属公司/组织/部门） -->
    <div v-if="showAddUser" class="backdrop" @click.self="showAddUser = false">
      <div class="modal">
        <h3 style="margin-bottom:12px">新增账户 / 4A 从账号开户（有效期 ≤ 1 年）</h3>
        <div class="form-group"><label class="form-label">* 姓名</label><input v-model="newUser.name" class="form-input" placeholder="如：刘洋" /></div>
        <div class="form-group"><label class="form-label">* 4A 主账号</label><input v-model="newUser.master4aId" class="form-input" placeholder="如：liuyang" /></div>
        <div class="form-group">
          <label class="form-label">* 所属公司 / 组织 / 部门</label>
          <select v-model="newUser.orgId" class="form-select">
            <option v-for="o in orgOptions" :key="o.orgId" :value="o.orgId">
              {{ '　'.repeat(orgDepth(o)) }}{{ o.orgName }}（{{ o.orgCode }}）
            </option>
          </select>
          <div style="font-size:11px;color:#6b7280;margin-top:4px">开户后该人员将归属所选组织，组织人数会实时重新统计。</div>
        </div>
        <div style="display:flex;justify-content:flex-end;gap:10px">
          <button class="btn btn-secondary" @click="showAddUser = false">取消</button>
          <button class="btn btn-primary" @click="submitUser">提交开户</button>
        </div>
      </div>
    </div>

    <!-- 调整人员所属组织弹窗 -->
    <div v-if="orgModalUser" class="backdrop" @click.self="orgModalUser = null">
      <div class="modal">
        <h3 style="margin-bottom:12px">调整所属组织 · {{ orgModalUser.name }} ({{ orgModalUser.empNo }})</h3>
        <div style="font-size:12px;color:#6b7280;margin-bottom:10px">
          当前归属：<strong>{{ orgModalUser.orgName }}</strong>
        </div>
        <div class="form-group">
          <label class="form-label">* 迁入公司 / 组织 / 部门</label>
          <select v-model="orgDraft" class="form-select">
            <option v-for="o in orgOptions" :key="o.orgId" :value="o.orgId">
              {{ '　'.repeat(orgDepth(o)) }}{{ o.orgName }}（{{ o.orgCode }}）
            </option>
          </select>
        </div>
        <div style="display:flex;justify-content:flex-end;gap:10px">
          <button class="btn btn-secondary" @click="orgModalUser = null">取消</button>
          <button class="btn btn-primary" @click="confirmMoveOrg">确认迁移</button>
        </div>
      </div>
    </div>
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
const authCfg = reactive({ rfc9728Endpoint: "", enforcePkce: true, defaultObo: true, jwtTtlMin: 15, maxFailedAttempts: 5, requireMfaHighRisk: true });

const showAddOrg = ref(false);
const showAddUser = ref(false);
const showAddRole = ref(false);
const roleModalUser = ref(null);
const roleDraft = ref([]);
const resetPwdUser = ref(null);
const resetPwdValue = ref("12345678");
const offboardModalUser = ref(null);
const handoverTo = ref("");
const orgModalUser = ref(null);
const orgDraft = ref("00601");
const selectedRole = ref(null);
const rolePermDraft = ref([]);

const newOrg = reactive({ orgCode: "", orgName: "", leader: "周工" });
const newUser = reactive({ name: "", master4aId: "", orgId: "00601" });
const newRole = reactive({ roleName: "", dataScope: "SERVICE_ORG" });

const permTree = [
  { group: "门户广场 (Portal)", items: [{ code: "P01", name: "MCP 广场" }, { code: "P02", name: "服务详情" }, { code: "P03", name: "在线测试" }, { code: "P04", name: "AI 实验场" }, { code: "P05", name: "我的服务" }] },
  { group: "管控运营台 (Console)", items: [{ code: "C01", name: "机构与应用" }, { code: "C02", name: "MCP 生命周期" }, { code: "C03", name: "零代码封装" }, { code: "C04", name: "审批工作台" }, { code: "C05", name: "域名与网络" }, { code: "C06", name: "监控与审计" }, { code: "C07", name: "BPMN 流程" }] },
  { group: "企业 IAM 治理", items: [{ code: "I01", name: "组织架构" }, { code: "I02", name: "账户 4A" }, { code: "I03", name: "角色与 SoD" }, { code: "I04", name: "认证源会话" }] },
];

const curOrg = computed(() => orgUnits.value.find((o) => o.orgId === selectedOrgId.value) || orgUnits.value[0]);
const curOrgMembers = computed(() => {
  if (!curOrg.value) return [];
  const id = curOrg.value.orgId;
  if (id === "000") return users.value;
  return users.value.filter((u) => u.orgId === id || (u.orgId && u.orgId.startsWith(id)));
});
const sodConflict = computed(() => roleDraft.value.includes("SECURITY_AUDITOR") && (roleDraft.value.includes("PROVIDER") || roleDraft.value.includes("PLATFORM_ADMIN")));
const orgOptions = computed(() => [...orgUnits.value].sort((a, b) => String(a.orgPath || "").localeCompare(String(b.orgPath || ""))));

function orgDepth(o) {
  const parts = String(o.orgPath || "").split("/").filter(Boolean);
  return Math.max(0, parts.length - 1);
}

async function load() {
  if (mode.value === "I01") {
    const [oRes, uRes] = await Promise.all([api("/api/v1/iam/orgs"), api("/api/v1/iam/users")]);
    orgUnits.value = oRes.orgUnits || [];
    users.value = uRes.items || [];
  } else if (mode.value === "I02") {
    const [oRes, uRes, rRes] = await Promise.all([api("/api/v1/iam/orgs"), api("/api/v1/iam/users"), api("/api/v1/iam/roles")]);
    orgUnits.value = oRes.orgUnits || [];
    users.value = uRes.items || [];
    roles.value = rRes.roles || [];
  } else if (mode.value === "I03") {
    const r = await api("/api/v1/iam/roles");
    roles.value = r.roles || [];
    sodRules.value = r.sodRules || [];
    if (!selectedRole.value && roles.value.length) selectRole(roles.value[0]);
    else if (selectedRole.value) {
      const updated = roles.value.find((x) => x.roleCode === selectedRole.value.roleCode);
      if (updated) selectRole(updated);
    }
  } else {
    const r = await api("/api/v1/iam/auth-config");
    providers.value = r.providers || [];
    sessions.value = r.sessions || [];
    if (r.gatewayAuthConfig) Object.assign(authCfg, r.gatewayAuthConfig);
  }
}

function selectRole(r) {
  selectedRole.value = r;
  rolePermDraft.value = [...(r.permissions || [])];
}

function openRoleModal(u) {
  roleModalUser.value = u;
  roleDraft.value = [...(u.roles || [])];
}

async function saveUserRoles() {
  try {
    const r = await api(`/api/v1/iam/users/${roleModalUser.value.userId}/roles`, { method: "POST", body: { roles: roleDraft.value } });
    toast(r.message);
    roleModalUser.value = null;
    await load();
  } catch (e) {
    toast(e.message);
  }
}

function openResetPwdModal(u) {
  resetPwdUser.value = u;
  resetPwdValue.value = "12345678";
}

async function confirmResetPwd() {
  try {
    const pwd = (resetPwdValue.value || "").trim() || "12345678";
    const r = await api(`/api/v1/iam/users/${resetPwdUser.value.userId}/reset-password`, { method: "POST", body: { password: pwd } });
    toast(r.message);
    resetPwdUser.value = null;
    await load();
  } catch (e) {
    toast(e.message);
  }
}

function openOffboardModal(u) {
  offboardModalUser.value = u;
  handoverTo.value = "";
}

async function confirmOffboard() {
  try {
    const r = await api(`/api/v1/iam/users/${offboardModalUser.value.userId}/offboard`, { method: "POST", body: { handoverTo: handoverTo.value } });
    toast(r.message);
    offboardModalUser.value = null;
    await load();
  } catch (e) {
    toast(e.message);
  }
}

async function saveRolePerms() {
  try {
    const r = await api(`/api/v1/iam/roles/${selectedRole.value.roleCode}`, { method: "PUT", body: { permissions: rolePermDraft.value } });
    toast(r.message);
    await load();
  } catch (e) {
    toast(e.message);
  }
}

async function submitRole() {
  const r = await api("/api/v1/iam/roles", { method: "POST", body: newRole });
  showAddRole.value = false;
  newRole.roleName = "";
  toast(r.message);
  await load();
}

async function saveAuthCfg() {
  const r = await api("/api/v1/iam/auth-config", { method: "PUT", body: authCfg });
  toast(r.message);
}

async function syncHr() { const r = await api("/api/v1/iam/orgs/sync-hr", { method: "POST" }); toast(r.summary); await load(); }
async function submitOrg() { const r = await api("/api/v1/iam/orgs", { method: "POST", body: { parentId: selectedOrgId.value, ...newOrg } }); showAddOrg.value = false; toast(r.message); await load(); }
async function bindServiceOrg() { const r = await api(`/api/v1/iam/orgs/${selectedOrgId.value}/bind-service-org`, { method: "POST", body: { serviceOrgCode: "00602", serviceOrgName: "一级营销能力中心" } }); toast(r.message); await load(); }
function openAddUser(orgId = "00601") {
  newUser.name = "";
  newUser.master4aId = "";
  newUser.orgId = orgId || "00601";
  showAddUser.value = true;
}

async function submitUser() {
  try {
    if (!newUser.name.trim() || !newUser.master4aId.trim() || !newUser.orgId) {
      toast("请填写姓名、4A 主账号并选择所属组织");
      return;
    }
    const r = await api("/api/v1/iam/users", { method: "POST", body: newUser });
    showAddUser.value = false;
    toast(r.message);
    await load();
  } catch (e) {
    toast(e.message);
  }
}

function openOrgModal(u) {
  orgModalUser.value = u;
  orgDraft.value = u.orgId || "00601";
}

async function confirmMoveOrg() {
  try {
    const r = await api(`/api/v1/iam/users/${orgModalUser.value.userId}/org`, { method: "POST", body: { orgId: orgDraft.value } });
    orgModalUser.value = null;
    toast(r.message);
    await load();
  } catch (e) {
    toast(e.message);
  }
}
async function userAct(uid, act, body = {}) { const r = await api(`/api/v1/iam/users/${uid}/${act}`, { method: "POST", body }); toast(r.message); await load(); }
async function toggleSod(id, enabled) { const r = await api("/api/v1/iam/sod-rules", { method: "PUT", body: { id, enabled } }); toast(r.message); await load(); }
async function idpAct(id, act) { const r = await api(`/api/v1/iam/providers/${id}/${act}`, { method: "POST" }); toast(r.message); await load(); }
async function kickSession(sid) { const r = await api(`/api/v1/iam/sessions/${sid}`, { method: "DELETE" }); toast(r.message); await load(); }

onMounted(load);
watch(mode, load);
</script>
