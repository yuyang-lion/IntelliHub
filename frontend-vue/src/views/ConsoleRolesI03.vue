<template>
  <div class="rbac-page">
    <!-- 顶部标题栏 -->
    <div class="rbac-header">
      <div>
        <h2 class="rbac-title">角色与权限</h2>
        <p class="rbac-subtitle">管理平台岗位角色、菜单可见范围，以及防止同一账号同时持有冲突权限的互斥规则</p>
      </div>
      <div class="rbac-header-actions">
        <button v-if="activeTab === 'roles'" class="rbac-btn rbac-btn-primary" @click="openCreateRole">
          + 新建角色
        </button>
        <button v-else class="rbac-btn rbac-btn-primary" @click="openSodModal(null)">
          + 新增互斥规则
        </button>
      </div>
    </div>

    <!-- 双 Tab 导航 -->
    <div class="rbac-tabs">
      <button class="rbac-tab" :class="{ active: activeTab === 'roles' }" @click="activeTab = 'roles'">
        <span>角色管理</span>
        <span class="rbac-tab-count">{{ roles.length }}</span>
      </button>
      <button class="rbac-tab" :class="{ active: activeTab === 'conflicts' }" @click="activeTab = 'conflicts'">
        <span>权限互斥规则</span>
        <span class="rbac-tab-count">{{ enabledSodCount }}/{{ sodRules.length }}</span>
        <span v-if="totalViolations > 0" class="rbac-tab-alert">{{ totalViolations }} 冲突</span>
      </button>
    </div>

    <!-- ===================== TAB 1：角色管理 ===================== -->
    <template v-if="activeTab === 'roles'">
      <div class="rbac-toolbar">
        <div class="rbac-toolbar-left">
          <input
            v-model="roleKeyword"
            class="rbac-input rbac-search"
            placeholder="搜索角色名称或职责说明..."
          />
          <select v-model="roleTypeFilter" class="rbac-select">
            <option value="ALL">全部角色类型</option>
            <option value="BUILTIN">系统内置</option>
            <option value="CUSTOM">自定义角色</option>
          </select>
          <select v-model="roleScopeFilter" class="rbac-select">
            <option value="ALL">全部数据范围</option>
            <option value="ALL_SCOPE">全平台范围</option>
            <option value="SERVICE_ORG">仅本机构及下级</option>
          </select>
        </div>
        <div class="rbac-toolbar-meta">
          共 <strong>{{ filteredRoles.length }}</strong> 个角色 · 权限菜单实时同步自数据库（{{ totalPermCount }} 项）
        </div>
      </div>

      <div class="rbac-table-wrap">
        <table class="rbac-table">
          <thead>
            <tr>
              <th style="min-width:280px">角色名称与职责说明</th>
              <th style="width:150px">数据范围</th>
              <th style="width:160px">菜单权限</th>
              <th style="width:110px">关联成员</th>
              <th style="width:180px;text-align:right">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="r in rolesPager.pagedItems.value"
              :key="r.roleCode"
              class="rbac-row"
              @click="openRoleDrawer(r, 'perms')"
            >
              <td>
                <div class="rbac-role-name-row">
                  <strong class="rbac-role-name">{{ r.roleName }}</strong>
                  <span v-if="r.roleCode === 'SECURITY_AUDITOR'" class="rbac-tag warn">只读锁定</span>
                  <span v-else-if="r.builtin" class="rbac-tag neutral">系统内置</span>
                  <span v-else class="rbac-tag blue">自定义</span>
                </div>
                <div class="rbac-role-desc">{{ r.desc || '未填写职责说明' }}</div>
              </td>
              <td>
                <span class="rbac-scope-pill" :class="r.dataScope === 'ALL' ? 'global' : 'org'">
                  {{ scopeLabel(r.dataScope) }}
                </span>
              </td>
              <td>
                <div class="rbac-perm-cell">
                  <span class="rbac-perm-num">{{ (r.permissions || []).length }} / {{ totalPermCount }} 项</span>
                  <div class="rbac-perm-bar">
                    <div
                      class="rbac-perm-bar-fill"
                      :style="{ width: totalPermCount ? Math.min(100, Math.round(((r.permissions || []).length / totalPermCount) * 100)) + '%' : '0%' }"
                    ></div>
                  </div>
                </div>
              </td>
              <td @click.stop>
                <button type="button" class="rbac-member-btn" @click="openRoleDrawer(r, 'members')">
                  {{ r.memberCount || 0 }} 人
                </button>
              </td>
              <td style="text-align:right;white-space:nowrap" @click.stop>
                <div class="rbac-row-ops">
                  <button type="button" class="rbac-link" @click="openRoleDrawer(r, 'perms')">
                    {{ r.roleCode === 'SECURITY_AUDITOR' ? '查看权限' : '配置权限' }}
                  </button>
                  <button type="button" class="rbac-link" @click="cloneFromRole(r)">复制</button>
                  <button
                    v-if="!r.builtin"
                    type="button"
                    class="rbac-link danger"
                    @click="deleteRoleTarget = r"
                  >
                    删除
                  </button>
                </div>
              </td>
            </tr>
            <tr v-if="!filteredRoles.length">
              <td colspan="5" class="rbac-empty">没有找到符合条件的角色，请调整搜索或筛选条件</td>
            </tr>
          </tbody>
        </table>
      </div>
      <PaginationBar
        v-model:page="rolesPager.page.value"
        v-model:page-size="rolesPager.pageSize.value"
        :total="rolesPager.total.value"
        :page-sizes="rolesPager.pageSizes"
      />
    </template>

    <!-- ===================== TAB 2：权限互斥规则 ===================== -->
    <template v-else>
      <!-- 紧凑单行状态条（与网络与外联安全方案 A 统一风格） -->
      <div class="rbac-status-strip">
        <div class="rbac-status-left">
          <span class="rbac-status-dot" :class="totalViolations > 0 ? 'err' : 'ok'"></span>
          <span class="rbac-status-text">
            互斥防线运行中 · 已启用 <strong>{{ enabledSodCount }} / {{ sodRules.length }}</strong> 条规则
          </span>
          <span class="rbac-status-sep">·</span>
          <span v-if="totalViolations === 0" class="rbac-status-pill ok">✓ 当前全站 0 人存在权限冲突</span>
          <span v-else class="rbac-status-pill err">⚠ 检测到 {{ totalViolations }} 处账号权限冲突</span>
        </div>
        <div class="rbac-status-right">
          <button type="button" class="rbac-btn rbac-btn-ghost" @click="rescanConflicts">
            重新扫描冲突
          </button>
        </div>
      </div>

      <div class="rbac-sod-list">
        <div
          v-for="s in sodPager.pagedItems.value"
          :key="s.id"
          class="rbac-sod-card"
          :class="{ disabled: !s.enabled }"
        >
          <div class="rbac-sod-top">
            <div class="rbac-sod-title-wrap">
              <strong class="rbac-sod-title">{{ s.name }}</strong>
              <span v-if="s.builtin" class="rbac-tag neutral">系统内置</span>
              <span v-else class="rbac-tag blue">自定义</span>
              <span class="rbac-tag" :class="actionTagClass(s.action)">{{ actionLabel(s.action) }}</span>
              <span
                v-if="s.enabled && s.ruleType === 'ROLE_CONFLICT'"
                class="rbac-tag"
                :class="(s.violationCount || 0) > 0 ? 'err' : 'ok'"
              >
                {{ (s.violationCount || 0) > 0 ? `⚠ ${s.violationCount} 人冲突` : '✓ 0 人冲突' }}
              </span>
            </div>
            <div class="rbac-sod-controls">
              <button
                type="button"
                role="switch"
                :aria-checked="s.enabled"
                class="rbac-switch"
                :class="{ on: s.enabled }"
                :title="s.enabled ? '点击停用规则' : '点击启用规则'"
                @click="toggleSod(s)"
              >
                <span class="rbac-switch-thumb"></span>
              </button>
              <button type="button" class="rbac-link" @click="openSodModal(s)">编辑</button>
              <button v-if="!s.builtin" type="button" class="rbac-link danger" @click="deleteSodTarget = s">删除</button>
            </div>
          </div>

          <p class="rbac-sod-desc">{{ s.desc || '未填写规则说明' }}</p>

          <!-- 可视化互斥关系公式（Okta OIG 风格） -->
          <div class="rbac-formula-box">
            <template v-if="s.ruleType === 'WORKFLOW_SELF_APPROVAL'">
              <span class="rbac-formula-op">审批防线</span>
              <span class="rbac-formula-pill">工单发起人</span>
              <span class="rbac-formula-x">✕ 不可同时担任</span>
              <span class="rbac-formula-pill">同一工单审批人</span>
            </template>
            <template v-else>
              <span class="rbac-formula-op">组 A（任选其一）</span>
              <div class="rbac-formula-pills">
                <span v-for="rn in s.leftRoleNames || []" :key="'l_' + rn" class="rbac-formula-pill">{{ rn }}</span>
              </div>
              <span class="rbac-formula-x">✕ 不可兼任</span>
              <span class="rbac-formula-op">组 B（任选其一）</span>
              <div class="rbac-formula-pills">
                <span v-for="rn in s.rightRoleNames || []" :key="'r_' + rn" class="rbac-formula-pill right">{{ rn }}</span>
              </div>
            </template>
          </div>

          <!-- 实时检测到的冲突账号明细 -->
          <div v-if="s.enabled && (s.violations || []).length" class="rbac-violation-box">
            <div class="rbac-violation-title">当前命中该规则的存量账号（{{ s.violations.length }} 人）：</div>
            <div v-for="v in s.violations" :key="v.userId" class="rbac-violation-item">
              <span>
                <strong>{{ v.name }}</strong>
                <span class="rbac-muted">（{{ v.empNo }} · {{ v.orgName || '未关联组织' }}）</span>
              </span>
              <span class="rbac-violation-detail">
                同时持有「{{ (v.leftMatchedNames || []).join('、') }}」与「{{ (v.rightMatchedNames || []).join('、') }}」
              </span>
            </div>
          </div>
        </div>

        <div v-if="!sodRules.length" class="rbac-empty" style="border:1px solid #e2e8f0;border-radius:10px">
          暂无权限互斥规则，点击右上角「+ 新增互斥规则」即可配置冲突角色组合
        </div>
      </div>

      <PaginationBar
        v-model:page="sodPager.page.value"
        v-model:page-size="sodPager.pageSize.value"
        :total="sodPager.total.value"
        :page-sizes="sodPager.pageSizes"
      />
    </template>

    <!-- ===================== 右侧宽抽屉：角色详情 / 权限配置 / 成员管理 ===================== -->
    <div v-if="drawerOpen" class="rbac-drawer-backdrop" @click.self="closeRoleDrawer">
      <div class="rbac-drawer">
        <div class="rbac-drawer-head">
          <div style="min-width:0">
            <div class="rbac-role-name-row">
              <h3 class="rbac-drawer-title">
                {{ drawerMode === 'CREATE' ? '新建自定义角色' : drawerForm.roleName }}
              </h3>
              <span v-if="isDrawerLocked" class="rbac-tag warn">只读锁定</span>
              <span v-else-if="drawerMode === 'CREATE'" class="rbac-tag blue">新建</span>
              <span v-else-if="drawerForm.builtin" class="rbac-tag neutral">系统内置</span>
              <span v-else class="rbac-tag blue">自定义</span>
            </div>
            <div class="rbac-drawer-sub">
              已选 {{ drawerForm.permissions.length }} / {{ totalPermCount }} 项菜单权限
              <template v-if="drawerMode === 'EDIT'"> · 关联 {{ activeRoleMembers.length }} 位成员</template>
            </div>
          </div>
          <button type="button" class="rbac-close-btn" @click="closeRoleDrawer">✕</button>
        </div>

        <!-- 抽屉内 3 子 Tab：基本信息与数据范围 → 功能权限 → 角色成员 -->
        <div class="rbac-drawer-tabs">
          <button
            type="button"
            class="rbac-dtab"
            :class="{ active: drawerTab === 'info' }"
            @click="drawerTab = 'info'"
          >
            基本信息与数据范围
          </button>
          <button
            type="button"
            class="rbac-dtab"
            :class="{ active: drawerTab === 'perms' }"
            @click="drawerTab = 'perms'"
          >
            功能权限（{{ drawerForm.permissions.length }}/{{ totalPermCount }}）
          </button>
          <button
            v-if="drawerMode === 'EDIT'"
            type="button"
            class="rbac-dtab"
            :class="{ active: drawerTab === 'members' }"
            @click="drawerTab = 'members'"
          >
            角色成员（{{ activeRoleMembers.length }}）
          </button>
        </div>

        <!-- 抽屉内容区 -->
        <div class="rbac-drawer-body">
          <!-- 子 Tab 1：功能权限 -->
          <template v-if="drawerTab === 'perms'">
            <div v-if="isDrawerLocked" class="rbac-lock-banner">
              安全审计员为合规只读角色，权限范围受安全策略强制锁定，不可修改。
            </div>

            <div class="rbac-perm-tools">
              <input
                v-model="permSearch"
                class="rbac-input"
                style="flex:1;min-width:180px"
                placeholder="搜索菜单名称或功能说明..."
              />
              <select
                v-if="!isDrawerLocked"
                v-model="copySourceCode"
                class="rbac-select"
                style="min-width:170px"
                @change="applyCopyTemplate"
              >
                <option value="">从已有角色复制权限...</option>
                <option
                  v-for="r in roles.filter(x => x.roleCode !== drawerForm.roleCode)"
                  :key="r.roleCode"
                  :value="r.roleCode"
                >
                  复制「{{ r.roleName }}」({{ (r.permissions || []).length }}项)
                </option>
              </select>
              <div v-if="!isDrawerLocked" style="display:flex;gap:10px;align-items:center">
                <button type="button" class="rbac-link" @click="selectAllPerms">全选</button>
                <button type="button" class="rbac-link muted" @click="clearAllPerms">清空</button>
              </div>
            </div>

            <div v-if="!filteredPermGroups.length" class="rbac-empty">
              未找到匹配的菜单权限项
            </div>

            <div v-for="grp in filteredPermGroups" :key="grp.groupCode" class="rbac-perm-group">
              <div class="rbac-perm-group-head">
                <label class="rbac-group-check" :class="{ disabled: isDrawerLocked }">
                  <input
                    type="checkbox"
                    :checked="isGroupAllSelected(grp)"
                    :indeterminate.prop="isGroupIndeterminate(grp)"
                    :disabled="isDrawerLocked"
                    @change="toggleGroupPerms(grp)"
                  />
                  <span class="rbac-group-dot" :style="{ background: grp.dotColor || '#38bdf8' }"></span>
                  <span class="rbac-group-name">{{ grp.groupName }}</span>
                </label>
                <span class="rbac-group-count">
                  已选 {{ groupSelectedCount(grp) }} / {{ (grp.items || []).length }}
                </span>
              </div>

              <div class="rbac-perm-grid">
                <label
                  v-for="p in grp.items"
                  :key="p.code"
                  class="rbac-perm-item"
                  :class="{ checked: drawerForm.permissions.includes(p.code), disabled: isDrawerLocked }"
                >
                  <input
                    type="checkbox"
                    :value="p.code"
                    v-model="drawerForm.permissions"
                    :disabled="isDrawerLocked"
                  />
                  <div class="rbac-perm-item-text">
                    <div class="rbac-perm-item-name">{{ p.name }}</div>
                    <div class="rbac-perm-item-desc">{{ p.description || p.routePath }}</div>
                  </div>
                </label>
              </div>
            </div>
          </template>

          <!-- 子 Tab 2：基本信息与数据范围 -->
          <template v-else-if="drawerTab === 'info'">
            <div class="rbac-field">
              <label class="rbac-label">* 角色名称</label>
              <input
                v-model="drawerForm.roleName"
                class="rbac-input"
                :disabled="isDrawerLocked"
                placeholder="如：省分运营专员、AI 资产审核员"
              />
            </div>

            <div class="rbac-field">
              <label class="rbac-label">职责说明</label>
              <textarea
                v-model="drawerForm.desc"
                class="rbac-textarea"
                rows="3"
                :disabled="isDrawerLocked"
                placeholder="简要说明该角色的适用岗位与主要职责..."
              ></textarea>
            </div>

            <div class="rbac-field">
              <label class="rbac-label">* 数据可见与管理范围</label>
              <div class="rbac-radio-stack">
                <label
                  class="rbac-radio-card"
                  :class="{ selected: drawerForm.dataScope === 'ALL', disabled: isDrawerLocked }"
                  @click="!isDrawerLocked && (drawerForm.dataScope = 'ALL')"
                >
                  <span class="rbac-radio-dot" :class="{ checked: drawerForm.dataScope === 'ALL' }"></span>
                  <div>
                    <div class="rbac-radio-title">全平台范围</div>
                    <div class="rbac-radio-desc">可跨机构查看和管理全平台的组织、能力、工单或审计数据。</div>
                  </div>
                </label>
                <label
                  class="rbac-radio-card"
                  :class="{ selected: drawerForm.dataScope === 'SERVICE_ORG', disabled: isDrawerLocked }"
                  @click="!isDrawerLocked && (drawerForm.dataScope = 'SERVICE_ORG')"
                >
                  <span class="rbac-radio-dot" :class="{ checked: drawerForm.dataScope === 'SERVICE_ORG' }"></span>
                  <div>
                    <div class="rbac-radio-title">仅本机构及下级</div>
                    <div class="rbac-radio-desc">仅限查看和管理账号所属服务机构及其下属组织内的成员、应用与能力。</div>
                  </div>
                </label>
              </div>
            </div>

            <div v-if="drawerMode === 'EDIT'" class="rbac-meta-note">
              系统角色标识：<code>{{ drawerForm.roleCode }}</code>（创建后不可更改，用于接口与审计追踪）
            </div>
          </template>

          <!-- 子 Tab 3：角色成员 -->
          <template v-else>
            <div class="rbac-member-add-bar">
              <input
                v-model="memberKeyword"
                class="rbac-input"
                style="flex:1"
                placeholder="搜索已关联成员姓名、工号或组织..."
              />
              <button
                type="button"
                class="rbac-btn rbac-btn-primary"
                @click="showMemberPicker = true; memberConflictCard = null"
              >
                + 从组织架构添加成员
              </button>
            </div>

            <!-- Okta 风格实时互斥冲突拦截卡片 -->
            <div v-if="memberConflictCard" class="rbac-conflict-card">
              <div class="rbac-conflict-head">
                <strong>⚠ 权限互斥拦截：无法添加该成员</strong>
                <button type="button" class="rbac-close-btn" @click="memberConflictCard = null">✕</button>
              </div>
              <p class="rbac-conflict-msg">{{ memberConflictCard.message }}</p>
              <div v-if="memberConflictCard.conflicts?.length" class="rbac-conflict-list">
                <div v-for="c in memberConflictCard.conflicts" :key="c.ruleId" class="rbac-conflict-row">
                  命中规则：<strong>{{ c.ruleName }}</strong>
                </div>
              </div>
              <div class="rbac-conflict-tip">如需继续分配，请先在「账户与 4A 从账号」中移出该成员已持有的冲突角色。</div>
            </div>

            <div class="rbac-table-wrap">
              <table class="rbac-table">
                <thead>
                  <tr>
                    <th>成员姓名 / 工号</th>
                    <th>所属组织</th>
                    <th style="width:90px;text-align:right">操作</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="m in drawerMembersPager.pagedItems.value" :key="m.userId">
                    <td>
                      <strong>{{ m.name }}</strong>
                      <span v-if="m.builtin" class="rbac-tag neutral" style="margin-left:6px">系统内置</span>
                      <span class="rbac-muted" style="margin-left:6px">{{ m.empNo }}</span>
                    </td>
                    <td class="rbac-muted">{{ m.orgName || '未关联组织' }}</td>
                    <td style="text-align:right">
                      <span v-if="m.builtin && drawerForm.roleCode === 'PLATFORM_ADMIN'" class="rbac-muted" style="font-size:11.5px">不可移出</span>
                      <button v-else type="button" class="rbac-link danger" @click="removeMemberFromRole(m)">移出</button>
                    </td>
                  </tr>
                  <tr v-if="!activeRoleMembers.length">
                    <td colspan="3" class="rbac-empty">当前角色下暂无关联成员，可在上方选择成员直接加入</td>
                  </tr>
                </tbody>
              </table>
            </div>
            <PaginationBar
              v-model:page="drawerMembersPager.page.value"
              v-model:page-size="drawerMembersPager.pageSize.value"
              :total="drawerMembersPager.total.value"
              :page-sizes="drawerMembersPager.pageSizes"
              compact
            />
          </template>
        </div>

        <!-- 抽屉底部操作条 -->
        <div v-if="drawerTab !== 'members'" class="rbac-drawer-foot">
          <div class="rbac-dirty-hint">
            <template v-if="drawerDirty && !isDrawerLocked">
              <span class="rbac-dirty-dot"></span> 有未保存的更改
            </template>
            <template v-else-if="isDrawerLocked">
              只读锁定状态
            </template>
            <template v-else>
              所有更改已同步
            </template>
          </div>
          <div style="display:flex;gap:8px">
            <button type="button" class="rbac-btn rbac-btn-ghost" @click="closeRoleDrawer">取消</button>
            <button
              v-if="!isDrawerLocked"
              type="button"
              class="rbac-btn rbac-btn-primary"
              @click="saveRoleDrawer"
            >
              {{ drawerMode === 'CREATE' ? '创建角色' : '保存更改' }}
            </button>
          </div>
        </div>
      </div>
    </div>

    <!-- ===================== 弹窗：从组织架构批量选择角色成员 ===================== -->
    <OrgMemberTreePicker
      :open="showMemberPicker"
      :role-code="drawerForm.roleCode"
      :role-name="drawerForm.roleName"
      :existing-member-ids="activeRoleMembers.map(m => m.userId)"
      :org-units="orgUnits"
      :users="allUsers"
      :sod-rules="sodRules"
      :submitting="addingMembers"
      @close="showMemberPicker = false"
      @confirm="confirmAddMembersBatch"
    />

    <!-- ===================== 弹窗：删除自定义角色确认 ===================== -->
    <div v-if="deleteRoleTarget" class="backdrop" @click.self="deleteRoleTarget = null">
      <div class="modal" style="max-width:440px">
        <h3 style="margin:0 0 10px;color:#b91c1c">删除自定义角色</h3>
        <p style="font-size:13px;color:#475569;line-height:1.6;margin:0 0 16px">
          确认删除角色 <strong>「{{ deleteRoleTarget.roleName }}」</strong>？
          <template v-if="(deleteRoleTarget.memberCount || 0) > 0">
            当前有 <strong>{{ deleteRoleTarget.memberCount }}</strong> 位成员关联该角色，删除后将自动解除他们的该角色授权。
          </template>
          <template v-else>
            当前暂无成员关联此角色，删除后不可恢复。
          </template>
        </p>
        <div style="display:flex;justify-content:flex-end;gap:10px">
          <button class="btn btn-secondary" @click="deleteRoleTarget = null">取消</button>
          <button class="btn btn-danger" @click="confirmDeleteRole">确认删除</button>
        </div>
      </div>
    </div>

    <!-- ===================== 弹窗：新增 / 编辑互斥规则 ===================== -->
    <div v-if="showSodModal" class="backdrop" @click.self="showSodModal = false">
      <div class="modal" style="max-width:640px">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px">
          <h3 style="margin:0">{{ sodForm.id ? '编辑权限互斥规则' : '新增权限互斥规则' }}</h3>
          <button type="button" class="rbac-close-btn" @click="showSodModal = false">✕</button>
        </div>

        <div class="rbac-field">
          <label class="rbac-label">* 规则名称</label>
          <input v-model="sodForm.name" class="rbac-input" placeholder="如：能力提供者与技术审核员互斥" />
        </div>

        <div class="rbac-field">
          <label class="rbac-label">规则说明</label>
          <input v-model="sodForm.desc" class="rbac-input" placeholder="说明为什么要禁止同时持有这两组角色..." />
        </div>

        <div v-if="sodForm.ruleType !== 'WORKFLOW_SELF_APPROVAL'" class="rbac-field">
          <label class="rbac-label">* 互斥角色组合（同一账号不可同时拥有组 A 与组 B 中的任意角色）</label>
          <div class="rbac-dual-picker">
            <div class="rbac-picker-col">
              <div class="rbac-picker-head">角色组 A（任选其一）</div>
              <label
                v-for="rc in selectableSodRoles"
                :key="'a_' + rc.roleCode"
                class="rbac-picker-item"
                :class="{ disabled: sodForm.rightRoles.includes(rc.roleCode) }"
              >
                <input
                  type="checkbox"
                  :value="rc.roleCode"
                  v-model="sodForm.leftRoles"
                  :disabled="sodForm.rightRoles.includes(rc.roleCode)"
                />
                <span>{{ rc.roleName }}</span>
              </label>
            </div>
            <div class="rbac-picker-mid">✕<br />互斥</div>
            <div class="rbac-picker-col">
              <div class="rbac-picker-head">角色组 B（任选其一）</div>
              <label
                v-for="rc in selectableSodRoles"
                :key="'b_' + rc.roleCode"
                class="rbac-picker-item"
                :class="{ disabled: sodForm.leftRoles.includes(rc.roleCode) }"
              >
                <input
                  type="checkbox"
                  :value="rc.roleCode"
                  v-model="sodForm.rightRoles"
                  :disabled="sodForm.leftRoles.includes(rc.roleCode)"
                />
                <span>{{ rc.roleName }}</span>
              </label>
            </div>
          </div>
        </div>

        <div class="rbac-field">
          <label class="rbac-label">* 命中冲突时的处理方式</label>
          <div class="rbac-radio-stack">
            <label
              class="rbac-radio-card"
              :class="{ selected: sodForm.action === 'BLOCK' }"
              @click="sodForm.action = 'BLOCK'"
            >
              <span class="rbac-radio-dot" :class="{ checked: sodForm.action === 'BLOCK' }"></span>
              <div>
                <div class="rbac-radio-title">直接拦截（推荐）</div>
                <div class="rbac-radio-desc">禁止为同一账号分配冲突角色，实时阻断风险授权并记录安全审计。</div>
              </div>
            </label>
            <label
              class="rbac-radio-card"
              :class="{ selected: sodForm.action === 'WARN' }"
              @click="sodForm.action = 'WARN'"
            >
              <span class="rbac-radio-dot" :class="{ checked: sodForm.action === 'WARN' }"></span>
              <div>
                <div class="rbac-radio-title">告警并记录审计</div>
                <div class="rbac-radio-desc">允许继续分配，但同步触发高危安全告警并在本页高亮标记存量冲突。</div>
              </div>
            </label>
            <label
              class="rbac-radio-card"
              :class="{ selected: sodForm.action === 'APPROVAL' }"
              @click="sodForm.action = 'APPROVAL'"
            >
              <span class="rbac-radio-dot" :class="{ checked: sodForm.action === 'APPROVAL' }"></span>
              <div>
                <div class="rbac-radio-title">需特批确认</div>
                <div class="rbac-radio-desc">提示风险原因并记录审计，适用于临时应急或双人复核场景。</div>
              </div>
            </label>
          </div>
        </div>

        <div style="display:flex;justify-content:flex-end;gap:10px;margin-top:14px">
          <button class="btn btn-secondary" @click="showSodModal = false">取消</button>
          <button class="btn btn-primary" @click="saveSodRule">保存规则</button>
        </div>
      </div>
    </div>

    <!-- ===================== 弹窗：删除互斥规则确认 ===================== -->
    <div v-if="deleteSodTarget" class="backdrop" @click.self="deleteSodTarget = null">
      <div class="modal" style="max-width:420px">
        <h3 style="margin:0 0 10px;color:#b91c1c">删除自定义互斥规则</h3>
        <p style="font-size:13px;color:#475569;line-height:1.6;margin:0 0 16px">
          确认删除互斥规则 <strong>「{{ deleteSodTarget.name }}」</strong>？删除后系统将不再拦截该角色组合。
        </p>
        <div style="display:flex;justify-content:flex-end;gap:10px">
          <button class="btn btn-secondary" @click="deleteSodTarget = null">取消</button>
          <button class="btn btn-danger" @click="confirmDeleteSod">确认删除</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted } from "vue";
import PaginationBar from "../components/PaginationBar.vue";
import OrgMemberTreePicker from "../components/OrgMemberTreePicker.vue";
import { usePagination } from "../composables/usePagination.js";
import { api, toast } from "../api.js";

const activeTab = ref("roles");
const roles = ref([]);
const sodRules = ref([]);
const permissionGroups = ref([]);
const allUsers = ref([]);
const orgUnits = ref([]);
const totalViolations = ref(0);

// Tab 1 filters
const roleKeyword = ref("");
const roleTypeFilter = ref("ALL");
const roleScopeFilter = ref("ALL");

// Role Drawer
const drawerOpen = ref(false);
const drawerMode = ref("EDIT"); // EDIT | CREATE
const drawerTab = ref("perms"); // perms | info | members
const permSearch = ref("");
const copySourceCode = ref("");
const drawerSnapshot = ref("");
const drawerForm = reactive({
  roleCode: "",
  roleName: "",
  desc: "",
  dataScope: "SERVICE_ORG",
  builtin: false,
  permissions: [],
});
const memberKeyword = ref("");
const showMemberPicker = ref(false);
const addingMembers = ref(false);
const memberConflictCard = ref(null);
const deleteRoleTarget = ref(null);

// Tab 2 SoD Modal
const showSodModal = ref(false);
const deleteSodTarget = ref(null);
const sodForm = reactive({
  id: "",
  name: "",
  desc: "",
  ruleType: "ROLE_CONFLICT",
  leftRoles: [],
  rightRoles: [],
  action: "BLOCK",
  enabled: true,
});

const totalPermCount = computed(() =>
  permissionGroups.value.reduce((sum, g) => sum + (g.items || []).length, 0)
);
const enabledSodCount = computed(() => sodRules.value.filter((s) => s.enabled).length);

const filteredRoles = computed(() => {
  const kw = roleKeyword.value.trim().toLowerCase();
  return roles.value.filter((r) => {
    if (roleTypeFilter.value === "BUILTIN" && !r.builtin) return false;
    if (roleTypeFilter.value === "CUSTOM" && r.builtin) return false;
    if (roleScopeFilter.value === "ALL_SCOPE" && r.dataScope !== "ALL") return false;
    if (roleScopeFilter.value === "SERVICE_ORG" && r.dataScope !== "SERVICE_ORG") return false;
    if (!kw) return true;
    return [r.roleName, r.desc, r.roleCode].some((v) => String(v || "").toLowerCase().includes(kw));
  });
});

const rolesPager = usePagination(filteredRoles, { pageSize: 10 });
const sodPager = usePagination(sodRules, { pageSize: 10 });
watch([roleKeyword, roleTypeFilter, roleScopeFilter], () => rolesPager.resetPage());

const isDrawerLocked = computed(() => drawerMode.value === "EDIT" && drawerForm.roleCode === "SECURITY_AUDITOR");

const currentSnapshot = computed(() =>
  JSON.stringify({
    roleName: drawerForm.roleName,
    desc: drawerForm.desc,
    dataScope: drawerForm.dataScope,
    permissions: [...drawerForm.permissions].sort(),
  })
);
const drawerDirty = computed(() => drawerOpen.value && currentSnapshot.value !== drawerSnapshot.value);

const filteredPermGroups = computed(() => {
  const kw = permSearch.value.trim().toLowerCase();
  if (!kw) return permissionGroups.value;
  return permissionGroups.value
    .map((g) => ({
      ...g,
      items: (g.items || []).filter(
        (p) =>
          String(p.name || "").toLowerCase().includes(kw) ||
          String(p.description || "").toLowerCase().includes(kw) ||
          String(g.groupName || "").toLowerCase().includes(kw)
      ),
    }))
    .filter((g) => g.items.length > 0);
});

const activeRoleObj = computed(() => roles.value.find((r) => r.roleCode === drawerForm.roleCode) || null);
const activeRoleMembers = computed(() => activeRoleObj.value?.members || []);
const filteredRoleMembers = computed(() => {
  const kw = memberKeyword.value.trim().toLowerCase();
  if (!kw) return activeRoleMembers.value;
  return activeRoleMembers.value.filter((m) =>
    [m.name, m.empNo, m.orgName].some((v) => String(v || "").toLowerCase().includes(kw))
  );
});
const drawerMembersPager = usePagination(filteredRoleMembers, { pageSize: 8, pageSizes: [8, 16, 32] });
watch(memberKeyword, () => drawerMembersPager.resetPage());

const selectableSodRoles = computed(() => {
  const list = roles.value.map((r) => ({ roleCode: r.roleCode, roleName: r.roleName }));
  if (!list.some((x) => x.roleCode === "KEY_ADMIN")) {
    list.push({ roleCode: "KEY_ADMIN", roleName: "密钥管理员" });
  }
  return list;
});

function scopeLabel(scope) {
  return scope === "ALL" ? "全平台范围" : "仅本机构及下级";
}

function actionLabel(act) {
  if (act === "WARN") return "告警并记录审计";
  if (act === "APPROVAL") return "需特批确认";
  return "直接拦截";
}

function actionTagClass(act) {
  if (act === "WARN") return "warn";
  if (act === "APPROVAL") return "blue";
  return "err";
}

function groupSelectedCount(grp) {
  const set = new Set(drawerForm.permissions);
  return (grp.items || []).filter((p) => set.has(p.code)).length;
}

function isGroupAllSelected(grp) {
  const items = grp.items || [];
  return items.length > 0 && groupSelectedCount(grp) === items.length;
}

function isGroupIndeterminate(grp) {
  const cnt = groupSelectedCount(grp);
  const len = (grp.items || []).length;
  return cnt > 0 && cnt < len;
}

function toggleGroupPerms(grp) {
  const codes = (grp.items || []).map((p) => p.code);
  const set = new Set(drawerForm.permissions);
  if (isGroupAllSelected(grp)) {
    codes.forEach((c) => set.delete(c));
  } else {
    codes.forEach((c) => set.add(c));
  }
  drawerForm.permissions = Array.from(set);
}

function selectAllPerms() {
  const all = [];
  for (const g of permissionGroups.value) {
    for (const p of g.items || []) all.push(p.code);
  }
  drawerForm.permissions = all;
}

function clearAllPerms() {
  drawerForm.permissions = [];
}

function applyCopyTemplate() {
  if (!copySourceCode.value) return;
  const src = roles.value.find((r) => r.roleCode === copySourceCode.value);
  if (src) {
    drawerForm.permissions = [...(src.permissions || [])];
    toast(`已复制「${src.roleName}」的 ${drawerForm.permissions.length} 项权限`);
  }
  copySourceCode.value = "";
}

async function load() {
  const [r, u, o] = await Promise.all([
    api("/api/v1/iam/roles"),
    api("/api/v1/iam/users"),
    api("/api/v1/iam/orgs"),
  ]);
  roles.value = r.roles || [];
  sodRules.value = r.sodRules || [];
  totalViolations.value = Number(r.totalViolations || 0);
  allUsers.value = u.items || [];
  orgUnits.value = o.orgUnits || [];
  if (Array.isArray(r.permissionGroups) && r.permissionGroups.length) {
    permissionGroups.value = r.permissionGroups;
  } else {
    const m = await api("/api/v1/iam/permission-menus").catch(() => ({}));
    permissionGroups.value = m.groups || [];
  }
}

function captureSnapshot() {
  drawerSnapshot.value = JSON.stringify({
    roleName: drawerForm.roleName,
    desc: drawerForm.desc,
    dataScope: drawerForm.dataScope,
    permissions: [...drawerForm.permissions].sort(),
  });
}

function openRoleDrawer(r, tab = "perms") {
  drawerMode.value = "EDIT";
  drawerTab.value = tab;
  permSearch.value = "";
  copySourceCode.value = "";
  memberKeyword.value = "";
  showMemberPicker.value = false;
  memberConflictCard.value = null;
  drawerForm.roleCode = r.roleCode;
  drawerForm.roleName = r.roleName || "";
  drawerForm.desc = r.desc || "";
  drawerForm.dataScope = r.dataScope || "SERVICE_ORG";
  drawerForm.builtin = Boolean(r.builtin);
  drawerForm.permissions = [...(r.permissions || [])];
  captureSnapshot();
  drawerOpen.value = true;
}

function openCreateRole() {
  drawerMode.value = "CREATE";
  drawerTab.value = "info";
  permSearch.value = "";
  copySourceCode.value = "";
  memberConflictCard.value = null;
  drawerForm.roleCode = "";
  drawerForm.roleName = "";
  drawerForm.desc = "";
  drawerForm.dataScope = "SERVICE_ORG";
  drawerForm.builtin = false;
  drawerForm.permissions = ["P01", "S01"];
  captureSnapshot();
  drawerOpen.value = true;
}

function cloneFromRole(r) {
  drawerMode.value = "CREATE";
  drawerTab.value = "info";
  permSearch.value = "";
  copySourceCode.value = "";
  memberConflictCard.value = null;
  drawerForm.roleCode = "";
  drawerForm.roleName = `${r.roleName}（副本）`;
  drawerForm.desc = r.desc || "";
  drawerForm.dataScope = r.dataScope || "SERVICE_ORG";
  drawerForm.builtin = false;
  drawerForm.permissions = [...(r.permissions || [])];
  captureSnapshot();
  drawerOpen.value = true;
  toast(`已基于「${r.roleName}」复制 ${drawerForm.permissions.length} 项权限，确认信息后点击创建即可`);
}

function closeRoleDrawer() {
  drawerOpen.value = false;
  memberConflictCard.value = null;
}

async function saveRoleDrawer() {
  if (!drawerForm.roleName.trim()) {
    drawerTab.value = "info";
    toast("请填写角色名称");
    return;
  }
  try {
    if (drawerMode.value === "CREATE") {
      const r = await api("/api/v1/iam/roles", {
        method: "POST",
        body: {
          roleName: drawerForm.roleName.trim(),
          desc: drawerForm.desc.trim(),
          dataScope: drawerForm.dataScope,
          permissions: drawerForm.permissions,
        },
      });
      toast("✓ " + r.message);
      drawerOpen.value = false;
    } else {
      const r = await api(`/api/v1/iam/roles/${drawerForm.roleCode}`, {
        method: "PUT",
        body: {
          roleName: drawerForm.roleName.trim(),
          desc: drawerForm.desc.trim(),
          dataScope: drawerForm.dataScope,
          permissions: drawerForm.permissions,
        },
      });
      toast("✓ " + r.message);
      captureSnapshot();
      drawerOpen.value = false;
    }
    window.dispatchEvent(new Event("intellihub:refresh-counts"));
    await load();
  } catch (e) {
    toast(e.message);
  }
}

async function confirmDeleteRole() {
  if (!deleteRoleTarget.value) return;
  try {
    const r = await api(`/api/v1/iam/roles/${deleteRoleTarget.value.roleCode}`, { method: "DELETE" });
    toast("✓ " + r.message);
    deleteRoleTarget.value = null;
    await load();
  } catch (e) {
    toast(e.message);
  }
}

async function confirmAddMembersBatch(userIds) {
  if (!userIds?.length || !drawerForm.roleCode) return;
  memberConflictCard.value = null;
  addingMembers.value = true;
  try {
    const r = await api(`/api/v1/iam/roles/${drawerForm.roleCode}/members`, {
      method: "POST",
      body: { userIds },
    });
    toast("✓ " + r.message);
    showMemberPicker.value = false;
    if (Array.isArray(r.blocked) && r.blocked.length) {
      memberConflictCard.value = {
        message: r.blocked.map((b) => `${b.name}：${b.message}`).join("；"),
        conflicts: r.blocked.flatMap((b) => b.conflicts || []),
      };
    }
    await load();
  } catch (e) {
    showMemberPicker.value = false;
    if (e?.data?.error === "SOD_CONFLICT" || e?.data?.conflicts) {
      memberConflictCard.value = {
        message: e.message,
        conflicts: e.data.conflicts || [],
      };
    } else {
      toast(e.message);
    }
  } finally {
    addingMembers.value = false;
  }
}

async function removeMemberFromRole(member) {
  try {
    const r = await api(`/api/v1/iam/roles/${drawerForm.roleCode}/members/${member.userId}`, {
      method: "DELETE",
    });
    toast("✓ " + r.message);
    await load();
  } catch (e) {
    toast(e.message);
  }
}

async function rescanConflicts() {
  await load();
  toast(
    totalViolations.value === 0
      ? "✓ 存量冲突扫描完成：全站 0 人存在权限互斥冲突"
      : `⚠ 存量冲突扫描完成：检测到 ${totalViolations.value} 处冲突，请核查处理`
  );
}

async function toggleSod(s) {
  try {
    const r = await api("/api/v1/iam/sod-rules", {
      method: "PUT",
      body: { id: s.id, enabled: !s.enabled },
    });
    toast("✓ " + r.message);
    await load();
  } catch (e) {
    toast(e.message);
  }
}

function openSodModal(rule) {
  if (rule) {
    sodForm.id = rule.id;
    sodForm.name = rule.name || "";
    sodForm.desc = rule.desc || "";
    sodForm.ruleType = rule.ruleType || "ROLE_CONFLICT";
    sodForm.leftRoles = [...(rule.leftRoles || [])];
    sodForm.rightRoles = [...(rule.rightRoles || [])];
    sodForm.action = rule.action || "BLOCK";
    sodForm.enabled = Boolean(rule.enabled);
  } else {
    sodForm.id = "";
    sodForm.name = "";
    sodForm.desc = "";
    sodForm.ruleType = "ROLE_CONFLICT";
    sodForm.leftRoles = [];
    sodForm.rightRoles = [];
    sodForm.action = "BLOCK";
    sodForm.enabled = true;
  }
  showSodModal.value = true;
}

async function saveSodRule() {
  if (!sodForm.name.trim()) {
    toast("请填写规则名称");
    return;
  }
  try {
    if (sodForm.id) {
      const r = await api(`/api/v1/iam/sod-rules/${sodForm.id}`, {
        method: "PUT",
        body: {
          name: sodForm.name.trim(),
          desc: sodForm.desc.trim(),
          leftRoles: sodForm.leftRoles,
          rightRoles: sodForm.rightRoles,
          action: sodForm.action,
          enabled: sodForm.enabled,
        },
      });
      toast("✓ " + r.message);
    } else {
      const r = await api("/api/v1/iam/sod-rules", {
        method: "POST",
        body: {
          name: sodForm.name.trim(),
          desc: sodForm.desc.trim(),
          leftRoles: sodForm.leftRoles,
          rightRoles: sodForm.rightRoles,
          action: sodForm.action,
          enabled: true,
        },
      });
      toast("✓ " + r.message);
    }
    showSodModal.value = false;
    await load();
  } catch (e) {
    toast(e.message);
  }
}

async function confirmDeleteSod() {
  if (!deleteSodTarget.value) return;
  try {
    const r = await api(`/api/v1/iam/sod-rules/${deleteSodTarget.value.id}`, { method: "DELETE" });
    toast("✓ " + r.message);
    deleteSodTarget.value = null;
    await load();
  } catch (e) {
    toast(e.message);
  }
}

onMounted(load);
</script>

<style scoped>
.rbac-page {
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  padding: 26px 30px;
}
.rbac-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 18px;
}
.rbac-title {
  font-size: 22px;
  font-weight: 700;
  color: #0f172a;
  margin: 0 0 4px;
  letter-spacing: -0.01em;
}
.rbac-subtitle {
  font-size: 13px;
  color: #64748b;
  margin: 0;
}
.rbac-btn {
  height: 36px;
  padding: 0 16px;
  border-radius: 8px;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  border: 1px solid transparent;
  transition: all 0.14s ease;
}
.rbac-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}
.rbac-btn-primary {
  background: #2563eb;
  color: #ffffff;
}
.rbac-btn-primary:hover:not(:disabled) {
  background: #1d4ed8;
}
.rbac-btn-ghost {
  background: #ffffff;
  color: #334155;
  border-color: #cbd5e1;
}
.rbac-btn-ghost:hover:not(:disabled) {
  background: #f8fafc;
  border-color: #94a3b8;
}

/* Tabs */
.rbac-tabs {
  display: flex;
  gap: 24px;
  border-bottom: 1px solid #e2e8f0;
  margin-bottom: 18px;
}
.rbac-tab {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 0 2px 12px;
  background: none;
  border: none;
  font-size: 14px;
  font-weight: 500;
  color: #64748b;
  cursor: pointer;
}
.rbac-tab.active {
  color: #0f172a;
  font-weight: 600;
}
.rbac-tab.active::after {
  content: "";
  position: absolute;
  left: 0;
  right: 0;
  bottom: -1px;
  height: 2px;
  background: #2563eb;
  border-radius: 2px;
}
.rbac-tab-count {
  font-size: 11.5px;
  padding: 1px 7px;
  border-radius: 999px;
  background: #f1f5f9;
  color: #475569;
  font-weight: 600;
}
.rbac-tab.active .rbac-tab-count {
  background: #eff6ff;
  color: #1d4ed8;
}
.rbac-tab-alert {
  font-size: 11px;
  padding: 1px 7px;
  border-radius: 999px;
  background: #fef2f2;
  color: #dc2626;
  font-weight: 600;
}

/* Toolbar & Inputs */
.rbac-toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}
.rbac-toolbar-left {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  align-items: center;
}
.rbac-toolbar-meta {
  font-size: 12.5px;
  color: #64748b;
}
.rbac-toolbar-meta strong {
  color: #0f172a;
}
.rbac-input,
.rbac-select,
.rbac-textarea {
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  padding: 7px 11px;
  font-size: 13px;
  color: #0f172a;
  background: #ffffff;
  width: 100%;
  box-sizing: border-box;
}
.rbac-input:focus,
.rbac-select:focus,
.rbac-textarea:focus {
  outline: none;
  border-color: #2563eb;
  box-shadow: 0 0 0 3px rgba(37, 99, 235, 0.1);
}
.rbac-search {
  width: 240px;
}
.rbac-toolbar-left .rbac-select {
  width: auto;
  min-width: 136px;
}

/* Table */
.rbac-table-wrap {
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  overflow-x: auto;
}
.rbac-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}
.rbac-table th {
  text-align: left;
  padding: 11px 16px;
  font-size: 12px;
  font-weight: 600;
  color: #64748b;
  background: #f8fafc;
  border-bottom: 1px solid #e2e8f0;
}
.rbac-table td {
  padding: 13px 16px;
  border-bottom: 1px solid #f1f5f9;
  vertical-align: middle;
  color: #1e293b;
}
.rbac-table tr:last-child td {
  border-bottom: none;
}
.rbac-row {
  cursor: pointer;
  transition: background 0.12s ease;
}
.rbac-row:hover {
  background: #f8fafc;
}
.rbac-role-name-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.rbac-role-name {
  font-size: 14px;
  font-weight: 600;
  color: #0f172a;
}
.rbac-role-desc {
  font-size: 12px;
  color: #64748b;
  margin-top: 3px;
}
.rbac-tag {
  font-size: 11px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 999px;
}
.rbac-tag.neutral {
  background: #f1f5f9;
  color: #475569;
}
.rbac-tag.blue {
  background: #eff6ff;
  color: #1d4ed8;
}
.rbac-tag.warn {
  background: #fef3c7;
  color: #b45309;
}
.rbac-tag.ok {
  background: #ecfdf5;
  color: #047857;
}
.rbac-tag.err {
  background: #fef2f2;
  color: #dc2626;
}
.rbac-scope-pill {
  display: inline-block;
  font-size: 12px;
  padding: 3px 9px;
  border-radius: 6px;
  font-weight: 500;
}
.rbac-scope-pill.global {
  background: #f1f5f9;
  color: #334155;
}
.rbac-scope-pill.org {
  background: #eff6ff;
  color: #1d4ed8;
}
.rbac-perm-cell {
  display: flex;
  flex-direction: column;
  gap: 5px;
}
.rbac-perm-num {
  font-size: 12.5px;
  font-weight: 600;
  color: #334155;
}
.rbac-perm-bar {
  width: 96px;
  height: 4px;
  background: #e2e8f0;
  border-radius: 999px;
  overflow: hidden;
}
.rbac-perm-bar-fill {
  height: 100%;
  background: #2563eb;
  border-radius: 999px;
}
.rbac-member-btn {
  border: 1px solid #e2e8f0;
  background: #ffffff;
  color: #1d4ed8;
  font-size: 12.5px;
  font-weight: 600;
  padding: 4px 10px;
  border-radius: 6px;
  cursor: pointer;
}
.rbac-member-btn:hover {
  border-color: #93c5fd;
  background: #eff6ff;
}
.rbac-row-ops {
  display: inline-flex;
  align-items: center;
  gap: 12px;
}
.rbac-link {
  border: none;
  background: none;
  color: #2563eb;
  font-size: 12.5px;
  font-weight: 500;
  cursor: pointer;
  padding: 0;
}
.rbac-link:hover {
  text-decoration: underline;
}
.rbac-link.danger {
  color: #dc2626;
}
.rbac-link.muted {
  color: #64748b;
}
.rbac-empty {
  text-align: center;
  padding: 32px 16px;
  color: #94a3b8;
  font-size: 13px;
}
.rbac-muted {
  color: #64748b;
  font-size: 12px;
}

/* Tab 2: Status strip & SoD cards */
.rbac-status-strip {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  padding: 12px 16px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  margin-bottom: 16px;
}
.rbac-status-left {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  font-size: 13px;
  color: #334155;
}
.rbac-status-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
}
.rbac-status-dot.ok {
  background: #10b981;
}
.rbac-status-dot.err {
  background: #ef4444;
}
.rbac-status-sep {
  color: #cbd5e1;
}
.rbac-status-pill {
  font-size: 12px;
  font-weight: 600;
  padding: 2px 9px;
  border-radius: 999px;
}
.rbac-status-pill.ok {
  background: #ecfdf5;
  color: #047857;
}
.rbac-status-pill.err {
  background: #fef2f2;
  color: #dc2626;
}
.rbac-sod-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.rbac-sod-card {
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  padding: 16px 18px;
  background: #ffffff;
  transition: opacity 0.15s ease;
}
.rbac-sod-card.disabled {
  background: #f8fafc;
  opacity: 0.72;
}
.rbac-sod-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 6px;
}
.rbac-sod-title-wrap {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.rbac-sod-title {
  font-size: 14.5px;
  color: #0f172a;
}
.rbac-sod-controls {
  display: flex;
  align-items: center;
  gap: 14px;
}
.rbac-sod-desc {
  font-size: 12.5px;
  color: #64748b;
  margin: 0 0 12px;
  line-height: 1.5;
}
.rbac-formula-box {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  padding: 10px 12px;
  background: #f8fafc;
  border: 1px solid #eef2f6;
  border-radius: 8px;
}
.rbac-formula-op {
  font-size: 11.5px;
  font-weight: 600;
  color: #64748b;
  background: #ffffff;
  border: 1px solid #e2e8f0;
  padding: 2px 8px;
  border-radius: 6px;
}
.rbac-formula-pills {
  display: inline-flex;
  gap: 6px;
  flex-wrap: wrap;
}
.rbac-formula-pill {
  font-size: 12px;
  font-weight: 600;
  color: #1e40af;
  background: #eff6ff;
  border: 1px solid #bfdbfe;
  padding: 2px 9px;
  border-radius: 6px;
}
.rbac-formula-pill.right {
  color: #6d28d9;
  background: #f5f3ff;
  border-color: #ddd6fe;
}
.rbac-formula-x {
  font-size: 12px;
  font-weight: 700;
  color: #dc2626;
  padding: 0 4px;
}
.rbac-violation-box {
  margin-top: 10px;
  padding: 10px 12px;
  background: #fef2f2;
  border: 1px solid #fecaca;
  border-radius: 8px;
  font-size: 12px;
  color: #991b1b;
}
.rbac-violation-title {
  font-weight: 600;
  margin-bottom: 6px;
}
.rbac-violation-item {
  display: flex;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  padding: 4px 0;
  border-top: 1px dashed #fecaca;
}
.rbac-violation-detail {
  font-weight: 500;
}

/* Switch */
.rbac-switch {
  position: relative;
  width: 36px;
  height: 20px;
  border-radius: 999px;
  border: none;
  background: #cbd5e1;
  cursor: pointer;
  padding: 0;
  transition: background 0.15s ease;
}
.rbac-switch.on {
  background: #2563eb;
}
.rbac-switch-thumb {
  position: absolute;
  top: 2px;
  left: 2px;
  width: 16px;
  height: 16px;
  border-radius: 50%;
  background: #ffffff;
  transition: transform 0.15s ease;
}
.rbac-switch.on .rbac-switch-thumb {
  transform: translateX(16px);
}

/* Right Wide Drawer */
.rbac-drawer-backdrop {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.36);
  z-index: 220;
  display: flex;
  justify-content: flex-end;
}
.rbac-drawer {
  width: 680px;
  max-width: 96vw;
  height: 100dvh;
  max-height: 100vh;
  background: #ffffff;
  box-shadow: -12px 0 36px rgba(15, 23, 42, 0.16);
  display: flex;
  flex-direction: column;
}
.rbac-drawer-head {
  padding: 20px 24px 14px;
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
}
.rbac-drawer-title {
  font-size: 18px;
  font-weight: 700;
  color: #0f172a;
  margin: 0;
}
.rbac-drawer-sub {
  font-size: 12.5px;
  color: #64748b;
  margin-top: 4px;
}
.rbac-close-btn {
  border: none;
  background: none;
  font-size: 16px;
  color: #64748b;
  cursor: pointer;
  padding: 4px 6px;
  border-radius: 6px;
}
.rbac-close-btn:hover {
  background: #f1f5f9;
  color: #0f172a;
}
.rbac-drawer-tabs {
  display: flex;
  gap: 20px;
  padding: 0 24px;
  border-bottom: 1px solid #e2e8f0;
}
.rbac-dtab {
  position: relative;
  border: none;
  background: none;
  padding: 10px 2px;
  font-size: 13px;
  font-weight: 500;
  color: #64748b;
  cursor: pointer;
}
.rbac-dtab.active {
  color: #2563eb;
  font-weight: 600;
}
.rbac-dtab.active::after {
  content: "";
  position: absolute;
  left: 0;
  right: 0;
  bottom: -1px;
  height: 2px;
  background: #2563eb;
}
.rbac-drawer-body {
  flex: 1;
  overflow-y: auto;
  padding: 18px 24px 24px;
}
.rbac-drawer-foot {
  padding: 14px 24px;
  border-top: 1px solid #e2e8f0;
  background: #f8fafc;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
}
.rbac-dirty-hint {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: #64748b;
}
.rbac-dirty-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #f59e0b;
}
.rbac-lock-banner {
  background: #fffbeb;
  border: 1px solid #fde68a;
  color: #92400e;
  padding: 10px 12px;
  border-radius: 8px;
  font-size: 12.5px;
  margin-bottom: 14px;
}
.rbac-perm-tools {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}
.rbac-perm-tools .rbac-select {
  width: auto;
}
.rbac-perm-group {
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  margin-bottom: 12px;
  overflow: hidden;
}
.rbac-perm-group-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 10px 14px;
  background: #f8fafc;
  border-bottom: 1px solid #eef2f6;
}
.rbac-group-check {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
}
.rbac-group-check.disabled {
  cursor: not-allowed;
}
.rbac-group-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
}
.rbac-group-name {
  font-size: 13px;
  font-weight: 700;
  color: #0f172a;
}
.rbac-group-count {
  font-size: 11.5px;
  color: #64748b;
}
.rbac-perm-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
  padding: 12px;
}
.rbac-perm-item {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 9px 10px;
  border: 1px solid #eef2f6;
  border-radius: 8px;
  cursor: pointer;
  transition: all 0.12s ease;
}
.rbac-perm-item:hover:not(.disabled) {
  border-color: #cbd5e1;
  background: #f8fafc;
}
.rbac-perm-item.checked {
  border-color: #bfdbfe;
  background: #f8fbff;
}
.rbac-perm-item.disabled {
  cursor: not-allowed;
  opacity: 0.78;
}
.rbac-perm-item input {
  margin-top: 2px;
}
.rbac-perm-item-text {
  min-width: 0;
}
.rbac-perm-item-name {
  font-size: 13px;
  font-weight: 600;
  color: #0f172a;
}
.rbac-perm-item-desc {
  font-size: 11.5px;
  color: #64748b;
  margin-top: 2px;
  line-height: 1.4;
}

/* Info form & radio cards */
.rbac-field {
  margin-bottom: 16px;
}
.rbac-label {
  display: block;
  font-size: 12.5px;
  font-weight: 600;
  color: #334155;
  margin-bottom: 6px;
}
.rbac-radio-stack {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.rbac-radio-card {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 11px 13px;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  cursor: pointer;
  transition: all 0.12s ease;
}
.rbac-radio-card.selected {
  border-color: #2563eb;
  background: #f8fbff;
}
.rbac-radio-card.disabled {
  cursor: not-allowed;
  opacity: 0.7;
}
.rbac-radio-dot {
  width: 16px;
  height: 16px;
  border-radius: 50%;
  border: 1.5px solid #cbd5e1;
  margin-top: 2px;
  flex-shrink: 0;
  position: relative;
}
.rbac-radio-dot.checked {
  border-color: #2563eb;
}
.rbac-radio-dot.checked::after {
  content: "";
  position: absolute;
  inset: 3px;
  border-radius: 50%;
  background: #2563eb;
}
.rbac-radio-title {
  font-size: 13px;
  font-weight: 600;
  color: #0f172a;
}
.rbac-radio-desc {
  font-size: 12px;
  color: #64748b;
  margin-top: 2px;
}
.rbac-meta-note {
  font-size: 12px;
  color: #64748b;
  background: #f8fafc;
  border: 1px solid #eef2f6;
  border-radius: 8px;
  padding: 10px 12px;
}

/* Members tab */
.rbac-member-add-bar {
  display: flex;
  gap: 8px;
  margin-bottom: 14px;
}
.rbac-conflict-card {
  background: #fef2f2;
  border: 1px solid #fecaca;
  border-radius: 10px;
  padding: 12px 14px;
  margin-bottom: 14px;
  color: #991b1b;
}
.rbac-conflict-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 6px;
  font-size: 13px;
}
.rbac-conflict-msg {
  font-size: 12.5px;
  margin: 0 0 6px;
  line-height: 1.5;
}
.rbac-conflict-row {
  font-size: 12px;
  padding: 4px 8px;
  background: #ffffff;
  border: 1px solid #fecaca;
  border-radius: 6px;
  margin-bottom: 6px;
}
.rbac-conflict-tip {
  font-size: 11.5px;
  color: #b91c1c;
}

/* Dual Role Picker in SoD Modal */
.rbac-dual-picker {
  display: grid;
  grid-template-columns: 1fr 56px 1fr;
  gap: 8px;
  align-items: stretch;
}
.rbac-picker-col {
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  padding: 10px;
  background: #f8fafc;
  max-height: 200px;
  overflow-y: auto;
}
.rbac-picker-head {
  font-size: 12px;
  font-weight: 700;
  color: #334155;
  margin-bottom: 8px;
}
.rbac-picker-item {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 12.5px;
  color: #1e293b;
  padding: 4px 2px;
  cursor: pointer;
}
.rbac-picker-item.disabled {
  opacity: 0.4;
  cursor: not-allowed;
}
.rbac-picker-mid {
  display: flex;
  align-items: center;
  justify-content: center;
  text-align: center;
  font-size: 12px;
  font-weight: 700;
  color: #dc2626;
}
</style>
