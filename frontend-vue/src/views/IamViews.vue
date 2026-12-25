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
      <div class="iam-org-grid">
        <div class="card" style="padding:14px">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
            <strong style="font-size:13px">企业行政组织树 ({{ orgUnits.length }})</strong>
            <span class="badge badge-green" style="font-size:10.5px">DB 实时聚合</span>
          </div>
          <div style="font-size:11px;color:#1e40af;background:#eff6ff;border:1px solid #bfdbfe;border-radius:6px;padding:6px 8px;margin-bottom:10px">
            统计口径：iam_user 真实成员数（含下级汇总 / 直属）
          </div>
          <div v-for="o in orgUnits" :key="o.orgId" @click="selectedOrgId = o.orgId"
               style="cursor:pointer;padding:8px 10px;border-radius:6px;margin-bottom:4px;font-size:12.5px;display:flex;justify-content:space-between;align-items:center;gap:6px"
               :style="{
                 paddingLeft: (10 + orgDepth(o) * 18) + 'px',
                 background: selectedOrgId === o.orgId ? '#eff6ff' : 'transparent',
                 color: selectedOrgId === o.orgId ? '#1d4ed8' : '#374151',
                 fontWeight: selectedOrgId === o.orgId ? 600 : 400
               }">
            <span>{{ orgDepth(o) === 0 ? '🏢 ' : orgDepth(o) === 1 ? '├─ 🏛 ' : '└─ 👥 ' }}{{ o.orgName }}</span>
            <span class="badge" :class="selectedOrgId === o.orgId ? 'badge-blue' : 'badge-gray'" style="white-space:nowrap">
              {{ o.directMemberCount !== undefined && o.memberCount !== o.directMemberCount ? `${o.memberCount}人 (直属${o.directMemberCount})` : `${o.memberCount}人` }}
            </span>
          </div>
        </div>
        <div v-if="curOrg">
          <div class="card" style="margin-bottom:16px">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px">
              <h3>{{ curOrg.orgName }} (编码：{{ curOrg.orgCode }})</h3>
              <span class="badge badge-green">{{ curOrg.source }} · 同步于 {{ curOrg.lastSync }}</span>
            </div>
            <div style="font-size:12.5px;color:#4b5563;margin-bottom:14px">
              负责人：<strong>{{ curOrg.leader }}</strong> &nbsp;|&nbsp; 物化路径：<code>{{ curOrg.orgPath }}</code> &nbsp;|&nbsp; 直属成员：<strong>{{ curOrg.directMemberCount ?? curOrg.memberCount }}人</strong> &nbsp;|&nbsp; 关联服务机构：
              <span v-for="so in curOrg.linkedServiceOrgs || []" :key="so" class="badge badge-blue" style="margin-right:4px">{{ so }}</span>
              <span v-if="!curOrg.linkedServiceOrgs?.length">暂无</span>
            </div>
            <button class="btn btn-outline btn-sm" @click="bindServiceOrg">+ 关联 5 位服务机构</button>
          </div>

          <div class="card" style="overflow-x:auto">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;gap:10px;flex-wrap:wrap">
              <h3 style="font-size:15px;margin:0">本组织成员列表 ({{ curOrgMembers.length }})</h3>
              <button class="btn btn-primary btn-sm" @click="openAddUserModal(curOrg.orgId)">+ 新建账户</button>
            </div>
            <table class="data-table">
              <thead><tr><th>姓名 / 工号</th><th>4A 主从账号</th><th>角色</th><th>状态</th><th>操作</th></tr></thead>
              <tbody>
                <tr v-for="u in curOrgMembers" :key="u.userId" :style="isResigned(u) ? { opacity: 0.58, background: '#f8fafc' } : null">
                  <td><strong>{{ u.name }}</strong> <span style="font-size:11px;color:#9ca3af">{{ u.empNo }}</span></td>
                  <td><code>{{ u.master4aId }}</code> / <code>{{ u.subAccount }}</code></td>
                  <td><span v-for="r in u.roles" :key="r" class="badge" :class="isResigned(u) ? 'badge-gray' : 'badge-blue'" style="margin-right:4px">{{ r }}</span></td>
                  <td><span class="badge" :class="statusBadgeClass(u.status)">{{ statusLabel(u.status) }}</span></td>
                  <td>
                    <div style="display:flex;gap:10px;white-space:nowrap">
                      <button class="btn-link" :disabled="isResigned(u)" :style="isResigned(u) ? { color: '#9ca3af', cursor: 'not-allowed' } : { fontWeight: 600 }" @click="!isResigned(u) && openEditUserModal(u)">编辑</button>
                      <button class="btn-link" :disabled="isResigned(u)" :style="isResigned(u) ? { color: '#9ca3af', cursor: 'not-allowed' } : null" @click="!isResigned(u) && openOrgModal(u)">变更组织</button>
                      <button class="btn-link" :class="isResigned(u) ? '' : 'danger'" :style="isResigned(u) ? { color: '#059669', fontWeight: 600 } : null" @click="toggleResign(u)">{{ isResigned(u) ? '激活' : '离职' }}</button>
                    </div>
                  </td>
                </tr>
                <tr v-if="!curOrgMembers.length">
                  <td colspan="5" style="text-align:center;color:#9ca3af;padding:20px">当前节点下暂无成员，可点击右上角「+ 新建账户」直接开户</td>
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
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px;gap:10px;flex-wrap:wrap">
        <h2 style="font-size:20px">I02 账户与 4A 主从账号全生命周期管理</h2>
        <button class="btn btn-primary btn-sm" @click="openAddUserModal(filterOrgId && filterOrgId !== '__UNASSIGNED__' ? filterOrgId : '')">+ 新增账户 / 4A 开户</button>
      </div>
      <div class="card" style="padding:12px 14px;margin-bottom:14px;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap">
        <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap">
          <select v-model="filterOrgId" class="form-select" style="width:auto;min-width:220px;padding:6px 10px;font-size:12.5px">
            <option value="">全部组织 ({{ activeUserCount }}人)</option>
            <option v-for="o in orgUnits" :key="o.orgId" :value="o.orgId">
              {{ '　'.repeat(orgDepth(o)) }}{{ o.orgCode }} · {{ o.orgName }} ({{ o.memberCount }}人)
            </option>
            <option value="__UNASSIGNED__">未关联组织</option>
          </select>
          <input v-model="userKeyword" class="form-input" style="width:240px;padding:6px 10px;font-size:12.5px" placeholder="搜索姓名 / 工号 / 4A 主从账号..." />
        </div>
        <span class="badge badge-green">共 {{ filteredUsers.length }} 个账户 · 与 I01 组织树实时同步</span>
      </div>
      <div class="card" style="overflow-x:auto">
        <table class="data-table">
          <thead><tr><th>员工 / 工号</th><th>4A 主从账号</th><th>所属组织</th><th>角色</th><th>有效期</th><th>状态</th><th>操作</th></tr></thead>
          <tbody>
            <tr v-for="u in filteredUsers" :key="u.userId" :style="isResigned(u) ? { opacity: 0.58, background: '#f8fafc' } : null">
              <td><strong>{{ u.name }}</strong><div style="font-size:11px;color:#9ca3af">{{ u.empNo }} · {{ u.phoneMasked }}</div></td>
              <td><code>{{ u.master4aId }}</code> / <code>{{ u.subAccount }}</code></td>
              <td><span class="badge badge-gray">{{ u.orgName || '未关联组织' }}</span></td>
              <td><span v-for="r in u.roles" :key="r" class="badge" :class="isResigned(u) ? 'badge-gray' : 'badge-blue'" style="margin-right:4px">{{ r }}</span></td>
              <td>{{ u.expireAt }}</td>
              <td><span class="badge" :class="statusBadgeClass(u.status)">{{ statusLabel(u.status) }}</span></td>
              <td>
                <div style="display:flex;flex-wrap:wrap;gap:4px 8px;min-width:170px">
                  <button class="btn-link" :disabled="isResigned(u)" :style="isResigned(u) ? { color: '#9ca3af', cursor: 'not-allowed' } : { fontWeight: 600 }" @click="!isResigned(u) && openEditUserModal(u)">编辑</button>
                  <button class="btn-link" :disabled="isResigned(u)" :style="isResigned(u) ? { color: '#9ca3af', cursor: 'not-allowed' } : { fontWeight: 600 }" @click="!isResigned(u) && openOrgModal(u)">关联组织</button>
                  <button class="btn-link" :disabled="isResigned(u)" :style="isResigned(u) ? { color: '#9ca3af', cursor: 'not-allowed' } : null" @click="!isResigned(u) && openRoleModal(u)">分配角色</button>
                  <button class="btn-link" :disabled="isResigned(u)" :style="isResigned(u) ? { color: '#9ca3af', cursor: 'not-allowed' } : null" @click="!isResigned(u) && openResetPwdModal(u)">重置密码</button>
                  <button class="btn-link" :disabled="isResigned(u)" :style="isResigned(u) ? { color: '#9ca3af', cursor: 'not-allowed' } : null" @click="!isResigned(u) && userAct(u.userId, 'renew')">续期1年</button>
                  <button class="btn-link" :disabled="isResigned(u)" :style="isResigned(u) ? { color: '#9ca3af', cursor: 'not-allowed' } : null" @click="!isResigned(u) && userAct(u.userId, 'kick')">踢下线</button>
                  <button class="btn-link" :class="isResigned(u) ? '' : 'danger'" :style="isResigned(u) ? { color: '#059669', fontWeight: 600 } : null" @click="toggleResign(u)">{{ isResigned(u) ? '激活' : '离职' }}</button>
                </div>
              </td>
            </tr>
            <tr v-if="!filteredUsers.length">
              <td colspan="7" style="text-align:center;color:#9ca3af;padding:24px">暂无匹配的账户记录</td>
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
        <div style="display:grid;grid-template-columns:1.2fr 1.8fr;gap:12px;margin-bottom:10px;padding:10px 12px;background:#f8fafc;border:1px solid #e5e7eb;border-radius:8px;align-items:center">
          <label style="display:flex;align-items:center;gap:8px;font-size:12.5px;font-weight:600;color:#1e3a8a;cursor:pointer">
            <input type="checkbox" v-model="authCfg.keyRotationEnabled" />
            启用 MCP 密钥轮换双活过渡期（P05 联动）
          </label>
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;font-size:12.5px">
            <span style="color:#4b5563">双活过渡窗口：</span>
            <input v-model.number="authCfg.keyRotationGraceHours" type="number" min="0" max="168" :disabled="!authCfg.keyRotationEnabled" class="form-input" style="width:84px;padding:4px 8px" />
            <span style="color:#6b7280">小时（0 表示立即失效，最大 168h）</span>
            <button v-for="h in [12, 24, 48, 72]" :key="h" type="button" class="btn btn-outline btn-sm" style="padding:2px 8px;font-size:11px" @click="authCfg.keyRotationEnabled = true; authCfg.keyRotationGraceHours = h">{{ h }}h</button>
          </div>
        </div>
        <div style="display:flex;gap:20px;font-size:12.5px;padding-top:6px;flex-wrap:wrap">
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

    <!-- 共享弹窗 1：新建账户 / 4A 开户（I01 & I02 共用） -->
    <div v-if="showAddUser" class="backdrop" @click.self="showAddUser = false">
      <div class="modal" style="max-width:560px">
        <h3 style="margin-bottom:12px">新建账户 / 4A 开户</h3>
        <div v-if="selectedAddOrg" style="background:#eff6ff;border:1px solid #bfdbfe;color:#1e40af;padding:8px 12px;border-radius:6px;font-size:12px;margin-bottom:12px;display:flex;justify-content:space-between;align-items:center">
          <span>归属组织：<strong>{{ selectedAddOrg.orgName }} ({{ selectedAddOrg.orgCode }})</strong> · <code>{{ selectedAddOrg.orgPath }}</code></span>
          <span class="badge badge-blue">自动带入</span>
        </div>
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px">
          <div class="form-group"><label class="form-label">* 姓名</label><input v-model="newUser.name" class="form-input" placeholder="如：刘洋" /></div>
          <div class="form-group"><label class="form-label">工号（留空自动生成）</label><input v-model="newUser.empNo" class="form-input" placeholder="如：E0013108" /></div>
        </div>
        <div class="form-group"><label class="form-label">* 4A 主账号</label><input v-model="newUser.master4aId" class="form-input" placeholder="如：liuyang" /></div>
        <div class="form-group">
          <label class="form-label">* 所属行政组织</label>
          <select v-model="newUser.orgId" class="form-select">
            <option v-for="o in orgUnits" :key="o.orgId" :value="o.orgId">
              {{ '　'.repeat(orgDepth(o)) }}{{ o.orgCode }} · {{ o.orgName }} ({{ o.memberCount }}人)
            </option>
          </select>
        </div>
        <div class="form-group">
          <label class="form-label">初始角色授权（支持多选，实时校验 SoD-003 互斥）</label>
          <div v-if="newUserSodConflict" style="background:#fef2f2;border:1px solid #fecaca;color:#b91c1c;padding:6px 10px;border-radius:6px;font-size:11.5px;margin-bottom:8px">
            ⚠ 触发 SOD-003 互斥策略：安全审计员严禁兼任平台超级管理员或服务提供者！
          </div>
          <div style="display:flex;flex-wrap:wrap;gap:8px">
            <label v-for="r in roles" :key="r.roleCode" style="display:inline-flex;align-items:center;gap:5px;padding:5px 9px;background:#f8fafc;border:1px solid #e2e8f0;border-radius:6px;cursor:pointer;font-size:12px">
              <input type="checkbox" :value="r.roleCode" v-model="newUser.roles" />
              <span>{{ r.roleName }}</span>
            </label>
          </div>
        </div>
        <div class="form-group">
          <label class="form-label">账号有效期（合规上限 ≤ 1 年）</label>
          <input v-model="newUser.expireAt" type="date" :max="maxExpireDate" class="form-input" />
        </div>
        <div style="background:#ecfdf5;border:1px solid #a7f3d0;color:#065f46;padding:8px 12px;border-radius:6px;font-size:11.5px;margin-bottom:14px">
          提交后将写入 <code>iam_user</code> 并自动生成 4A 从账号，同时实时刷新组织树真实成员人数。
        </div>
        <div style="display:flex;justify-content:flex-end;gap:10px">
          <button class="btn btn-secondary" @click="showAddUser = false">取消</button>
          <button class="btn btn-primary" :disabled="newUserSodConflict" @click="submitUser">确认新建并关联组织</button>
        </div>
      </div>
    </div>

    <!-- 共享弹窗 2：账户与 4A 账号关联 / 变更组织（I01 & I02 共用） -->
    <div v-if="orgModalUser" class="backdrop" @click.self="orgModalUser = null">
      <div class="modal" style="max-width:560px">
        <h3 style="margin-bottom:10px">账户与 4A 账号关联 / 变更组织</h3>
        <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;padding:10px 12px;margin-bottom:12px;font-size:12.5px">
          <div style="display:flex;align-items:center;gap:8px;margin-bottom:4px">
            <strong>{{ orgModalUser.name }}</strong>
            <span class="badge badge-gray">{{ orgModalUser.empNo }}</span>
            <span class="badge badge-blue">4A：{{ orgModalUser.master4aId }} / {{ orgModalUser.subAccount }}</span>
          </div>
          <div style="color:#4b5563">当前归属组织：<strong>{{ orgModalUser.orgName || '未关联组织' }}</strong></div>
        </div>
        <div class="form-group">
          <label class="form-label">* 选择目标行政组织（展示数据库实时人数）</label>
          <div style="border:1px solid #cbd5e1;border-radius:8px;padding:8px;max-height:240px;overflow-y:auto">
            <div v-for="o in orgUnits" :key="o.orgId" @click="orgDraftId = o.orgId"
                 style="cursor:pointer;padding:7px 10px;border-radius:6px;margin-bottom:4px;font-size:12.5px;display:flex;justify-content:space-between;align-items:center"
                 :style="{
                   paddingLeft: (10 + orgDepth(o) * 18) + 'px',
                   background: orgDraftId === o.orgId ? '#eff6ff' : 'transparent',
                   border: orgDraftId === o.orgId ? '1px solid #3b82f6' : '1px solid transparent',
                   color: orgDraftId === o.orgId ? '#1d4ed8' : '#334155',
                   fontWeight: orgDraftId === o.orgId ? 600 : 400
                 }">
              <span>{{ orgDepth(o) === 0 ? '🏢 ' : orgDepth(o) === 1 ? '├─ 🏛 ' : '└─ 👥 ' }}{{ o.orgName }} ({{ o.orgCode }})</span>
              <span style="display:inline-flex;gap:6px;align-items:center">
                <span v-if="orgModalUser.orgId === o.orgId" class="badge badge-gray">当前</span>
                <span v-if="orgDraftId === o.orgId" class="badge badge-blue">已选择 ✓</span>
                <span class="badge badge-gray">{{ o.memberCount }}人</span>
              </span>
            </div>
          </div>
        </div>
        <div v-if="orgDraftId && orgDraftId !== orgModalUser.orgId" style="background:#eff6ff;border:1px solid #bfdbfe;color:#1e40af;padding:8px 12px;border-radius:6px;font-size:11.5px;margin-bottom:14px">
          变更后实时人数联动：原组织（{{ orgModalUser.orgName || '未关联组织' }}）成员数 -1，目标组织（{{ targetDraftOrg?.orgName }}）成员数 +1，4A 从账号 <code>{{ orgModalUser.subAccount }}</code> 归属同步更新。
        </div>
        <div style="display:flex;justify-content:flex-end;gap:10px">
          <button class="btn btn-secondary" @click="orgModalUser = null">取消</button>
          <button class="btn btn-primary" :disabled="!orgDraftId" @click="saveUserOrg">确认关联组织</button>
        </div>
      </div>
    </div>

    <!-- 共享弹窗 3：编辑账户信息（I01 & I02 共用） -->
    <div v-if="editUserModal" class="backdrop" @click.self="editUserModal = null">
      <div class="modal" style="max-width:580px">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px">
          <h3 style="margin:0">编辑账户信息 · {{ editUserModal.name }} ({{ editUserModal.empNo }})</h3>
          <button class="btn-link" @click="editUserModal = null">✕ 关闭</button>
        </div>
        <div v-if="editSodConflict" style="background:#fef2f2;border:1px solid #fecaca;color:#b91c1c;padding:8px 10px;border-radius:6px;font-size:12px;margin-bottom:10px">
          ⚠ 触发 SOD-003 互斥策略：安全审计员严禁兼任平台超级管理员或服务提供者！
        </div>
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px">
          <div class="form-group"><label class="form-label">* 姓名</label><input v-model="editUserForm.name" class="form-input" /></div>
          <div class="form-group"><label class="form-label">* 工号</label><input v-model="editUserForm.empNo" class="form-input" /></div>
          <div class="form-group"><label class="form-label">* 4A 主账号</label><input v-model="editUserForm.master4aId" class="form-input" /></div>
          <div class="form-group"><label class="form-label">手机号</label><input v-model="editUserForm.phoneMasked" class="form-input" placeholder="如：138****8001" /></div>
          <div class="form-group"><label class="form-label">企业邮箱</label><input v-model="editUserForm.email" class="form-input" placeholder="user@corp.internal" /></div>
          <div class="form-group">
            <label class="form-label">所属组织</label>
            <select v-model="editUserForm.orgId" class="form-select">
              <option value="">未关联组织</option>
              <option v-for="o in orgUnits" :key="o.orgId" :value="o.orgId">
                {{ '　'.repeat(orgDepth(o)) }}{{ o.orgCode }} · {{ o.orgName }}
              </option>
            </select>
          </div>
        </div>
        <div class="form-group">
          <label class="form-label">角色授权（含 SoD-003 校验）</label>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:6px">
            <label v-for="r in roles" :key="r.roleCode" style="display:flex;align-items:center;gap:6px;padding:6px 8px;background:#f8fafc;border-radius:6px;cursor:pointer;font-size:12px">
              <input type="checkbox" :value="r.roleCode" v-model="editUserForm.roles" />
              <span><strong>{{ r.roleName }}</strong> <code style="font-size:11px">{{ r.roleCode }}</code></span>
            </label>
          </div>
        </div>
        <div style="display:flex;justify-content:flex-end;gap:10px">
          <button class="btn btn-secondary" @click="editUserModal = null">取消</button>
          <button class="btn btn-primary" :disabled="editSodConflict" @click="saveEditUser">保存修改</button>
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
const authCfg = reactive({ rfc9728Endpoint: "", enforcePkce: true, defaultObo: true, jwtTtlMin: 15, maxFailedAttempts: 5, requireMfaHighRisk: true, keyRotationEnabled: true, keyRotationGraceHours: 24 });

const showAddOrg = ref(false);
const showAddUser = ref(false);
const showAddRole = ref(false);
const roleModalUser = ref(null);
const roleDraft = ref([]);
const orgModalUser = ref(null);
const orgDraftId = ref("");
const editUserModal = ref(null);
const editUserForm = reactive({ name: "", empNo: "", master4aId: "", phoneMasked: "", email: "", orgId: "", roles: [] });
const editSodConflict = computed(() =>
  editUserForm.roles.includes("SECURITY_AUDITOR") &&
  (editUserForm.roles.includes("PROVIDER") || editUserForm.roles.includes("PLATFORM_ADMIN"))
);

function openEditUserModal(u) {
  editUserModal.value = u;
  editUserForm.name = u.name || "";
  editUserForm.empNo = u.empNo || "";
  editUserForm.master4aId = u.master4aId || "";
  editUserForm.phoneMasked = u.phoneMasked || "";
  editUserForm.email = u.email || "";
  editUserForm.orgId = u.orgId || "";
  editUserForm.roles = [...(u.roles || [])];
}

async function saveEditUser() {
  if (!editUserModal.value) return;
  try {
    const r = await api(`/api/v1/iam/users/${editUserModal.value.userId}`, {
      method: "PUT",
      body: { ...editUserForm },
    });
    editUserModal.value = null;
    toast("✓ " + r.message);
    await load();
  } catch (e) {
    toast(e.message);
  }
}
const filterOrgId = ref("");
const userKeyword = ref("");
const resetPwdUser = ref(null);
const resetPwdValue = ref("12345678");
const offboardModalUser = ref(null);
const handoverTo = ref("");
const selectedRole = ref(null);
const rolePermDraft = ref([]);

const maxExpireDate = new Date(Date.now() + 365 * 86400000).toISOString().slice(0, 10);
const newOrg = reactive({ orgCode: "", orgName: "", leader: "周工" });
const newUser = reactive({ name: "", empNo: "", master4aId: "", orgId: "00601", roles: ["CONSUMER"], expireAt: maxExpireDate });
const newRole = reactive({ roleName: "", dataScope: "SERVICE_ORG" });

const permTree = [
  { group: "门户广场 (Portal)", items: [{ code: "P01", name: "MCP 广场" }, { code: "P02", name: "服务详情" }, { code: "P03", name: "在线测试" }, { code: "P04", name: "AI 实验场" }, { code: "P05", name: "我的服务" }] },
  { group: "管控运营台 (Console)", items: [{ code: "C01", name: "机构与应用" }, { code: "C02", name: "MCP 生命周期" }, { code: "C03", name: "零代码封装" }, { code: "C04", name: "审批工作台" }, { code: "C05", name: "域名与网络" }, { code: "C06", name: "监控与审计" }, { code: "C07", name: "BPMN 流程" }] },
  { group: "企业 IAM 治理", items: [{ code: "I01", name: "组织架构" }, { code: "I02", name: "账户 4A" }, { code: "I03", name: "角色与 SoD" }, { code: "I04", name: "认证源会话" }] },
];

const orgPathMap = computed(() => {
  const m = {};
  for (const o of orgUnits.value) m[o.orgId] = o.orgPath || "";
  return m;
});

const curOrg = computed(() => orgUnits.value.find((o) => o.orgId === selectedOrgId.value) || orgUnits.value[0]);
const selectedAddOrg = computed(() => orgUnits.value.find((o) => o.orgId === newUser.orgId) || null);
const targetDraftOrg = computed(() => orgUnits.value.find((o) => o.orgId === orgDraftId.value) || null);
const activeUserCount = computed(() => users.value.filter((u) => u.status !== "CLOSED").length);

function userBelongsToOrg(u, orgId) {
  if (!orgId) return true;
  if (orgId === "__UNASSIGNED__") return !u.orgId;
  if (!u.orgId) return false;
  if (u.orgId === orgId) return true;
  const targetPath = orgPathMap.value[orgId] || "";
  const userPath = orgPathMap.value[u.orgId] || "";
  return !!(targetPath && userPath && userPath.startsWith(targetPath));
}

const curOrgMembers = computed(() => {
  if (!curOrg.value) return [];
  return users.value.filter((u) => u.status !== "CLOSED" && userBelongsToOrg(u, curOrg.value.orgId));
});

const filteredUsers = computed(() => {
  const kw = userKeyword.value.trim().toLowerCase();
  return users.value.filter((u) => {
    if (filterOrgId.value && !userBelongsToOrg(u, filterOrgId.value)) return false;
    if (!kw) return true;
    return [u.name, u.empNo, u.master4aId, u.subAccount, u.orgName].some((v) => String(v || "").toLowerCase().includes(kw));
  });
});

const sodConflict = computed(() => roleDraft.value.includes("SECURITY_AUDITOR") && (roleDraft.value.includes("PROVIDER") || roleDraft.value.includes("PLATFORM_ADMIN")));
const newUserSodConflict = computed(() => newUser.roles.includes("SECURITY_AUDITOR") && (newUser.roles.includes("PROVIDER") || newUser.roles.includes("PLATFORM_ADMIN")));

function orgDepth(o) {
  const parts = String(o.orgPath || "").split("/").filter(Boolean);
  return Math.max(0, parts.length - 1);
}

async function load() {
  if (mode.value === "I01") {
    const [oRes, uRes, rRes] = await Promise.all([api("/api/v1/iam/orgs"), api("/api/v1/iam/users"), api("/api/v1/iam/roles")]);
    orgUnits.value = oRes.orgUnits || [];
    users.value = uRes.items || [];
    roles.value = rRes.roles || [];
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

function openAddUserModal(defaultOrgId = "") {
  newUser.name = "";
  newUser.empNo = "";
  newUser.master4aId = "";
  newUser.orgId = defaultOrgId || selectedOrgId.value || orgUnits.value[0]?.orgId || "00601";
  newUser.roles = ["CONSUMER"];
  newUser.expireAt = maxExpireDate;
  showAddUser.value = true;
}

async function submitUser() {
  try {
    const r = await api("/api/v1/iam/users", { method: "POST", body: { ...newUser } });
    showAddUser.value = false;
    toast(r.message);
    await load();
  } catch (e) {
    toast(e.message);
  }
}

function openOrgModal(u) {
  orgModalUser.value = u;
  orgDraftId.value = u.orgId || orgUnits.value[0]?.orgId || "";
}

async function saveUserOrg() {
  try {
    const r = await api(`/api/v1/iam/users/${orgModalUser.value.userId}/org`, { method: "POST", body: { orgId: orgDraftId.value } });
    orgModalUser.value = null;
    toast(r.message);
    await load();
  } catch (e) {
    toast(e.message);
  }
}

function isResigned(u) {
  return u?.status === "RESIGNED" || u?.status === "CLOSED";
}

function statusBadgeClass(st) {
  if (st === "RESIGNED" || st === "CLOSED") return "badge-gray";
  if (st === "ACTIVE") return "badge-green";
  if (st === "LOCKED") return "badge-red";
  return "badge-amber";
}

function statusLabel(st) {
  if (st === "RESIGNED" || st === "CLOSED") return "已离职";
  return st || "ACTIVE";
}

async function toggleResign(u) {
  try {
    const nextStatus = isResigned(u) ? "ACTIVE" : "RESIGNED";
    const r = await api(`/api/v1/iam/users/${u.userId}/status`, { method: "POST", body: { status: nextStatus } });
    toast(r.message);
    await load();
  } catch (e) {
    toast(e.message);
  }
}

async function userAct(uid, act, body = {}) {
  try {
    const r = await api(`/api/v1/iam/users/${uid}/${act}`, { method: "POST", body });
    toast(r.message);
    await load();
  } catch (e) {
    toast(e.message);
  }
}
async function toggleSod(id, enabled) { const r = await api("/api/v1/iam/sod-rules", { method: "PUT", body: { id, enabled } }); toast(r.message); await load(); }
async function idpAct(id, act) { const r = await api(`/api/v1/iam/providers/${id}/${act}`, { method: "POST" }); toast(r.message); await load(); }
async function kickSession(sid) { const r = await api(`/api/v1/iam/sessions/${sid}`, { method: "DELETE" }); toast(r.message); await load(); }

onMounted(load);
watch(mode, load);
</script>
