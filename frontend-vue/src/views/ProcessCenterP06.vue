<template>
  <div class="pc-shell">
    <!-- 左侧白色导航卡片（可折叠） -->
    <aside class="pc-sidebar" :style="{ width: collapsed ? '68px' : '220px' }">
      <div>
        <button
          class="pc-new-btn"
          :class="{ active: activeTab === 'new' }"
          @click="switchTab('new')"
        >
          <span v-if="!collapsed">+ 新建事项</span>
          <span v-else>+</span>
        </button>

        <div class="pc-menu">
          <button
            v-for="m in navItems"
            :key="m.id"
            class="pc-menu-item"
            :class="{ active: activeTab === m.id }"
            :title="m.label"
            @click="switchTab(m.id)"
          >
            <div style="display:flex;align-items:center;gap:10px;min-width:0">
              <span class="pc-icon-dot" :style="{ background: m.bg, color: m.dot }">
                <!-- 我的待办：待办清单图标 -->
                <svg v-if="m.id === 'todo'" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
                  <rect x="8" y="2" width="8" height="4" rx="1" ry="1" />
                  <path d="M16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2" />
                  <path d="M9 12h6" />
                  <path d="M9 16h4" />
                </svg>
                <!-- 抄送我的：信封抄送图标 -->
                <svg v-else-if="m.id === 'cc'" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
                  <rect x="2" y="4" width="20" height="16" rx="2" />
                  <path d="m22 7-8.97 5.7a1.94 1.94 0 0 1-2.06 0L2 7" />
                </svg>
                <!-- 我的已办：完成对勾图标 -->
                <svg v-else-if="m.id === 'done'" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
                  <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14" />
                  <polyline points="22 4 12 14.01 9 11.01" />
                </svg>
                <!-- 我发起的：纸飞机发起图标 -->
                <svg v-else-if="m.id === 'initiated'" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
                  <line x1="22" y1="2" x2="11" y2="13" />
                  <polygon points="22 2 15 22 11 13 2 9 22 2" />
                </svg>
                <!-- 委托设置：人员代理授权图标 -->
                <svg v-else width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
                  <path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2" />
                  <circle cx="9" cy="7" r="4" />
                  <polyline points="16 11 18 13 22 9" />
                </svg>
              </span>
              <span v-if="!collapsed" style="white-space:nowrap">{{ m.label }}</span>
            </div>
            <span v-if="!collapsed && m.badge > 0" class="pc-red-badge">{{ m.badge > 99 ? '99+' : m.badge }}</span>
          </button>
        </div>
      </div>

      <button class="pc-collapse-btn" @click="collapsed = !collapsed">
        <span>☰</span>
        <span v-if="!collapsed">收起导航</span>
      </button>
    </aside>

    <!-- 右侧主工作区白卡 -->
    <main class="pc-main">
      <!-- ==================== 视图 1：新建事项分类网格 (6-4) ==================== -->
      <template v-if="activeTab === 'new'">
        <div class="pc-toolbar">
          <div style="display:flex;gap:16px;align-items:center;flex-wrap:wrap">
            <button
              v-for="cat in matterCats"
              :key="cat"
              class="btn-link"
              style="font-size:13px;padding:4px 0"
              :style="{ color: activeMatterCat === cat ? '#1d4ed8' : '#6b7280', fontWeight: activeMatterCat === cat ? 700 : 500, borderBottom: activeMatterCat === cat ? '2px solid #2563eb' : '2px solid transparent' }"
              @click="activeMatterCat = cat"
            >{{ cat }}</button>
          </div>
          <input v-model="matterSearch" class="form-input" style="width:220px;padding:6px 10px;font-size:12.5px" placeholder="🔍 搜索事项名称..." />
        </div>

        <div v-for="grp in filteredMatterGroups" :key="grp.cat" style="margin-bottom:20px">
          <div style="font-size:13px;font-weight:700;color:#374151;margin-bottom:10px">{{ grp.cat }}</div>
          <div style="display:grid;grid-template-columns:repeat(auto-fill,minmax(230px,1fr));gap:12px">
            <div
              v-for="item in grp.items"
              :key="item.id"
              class="pc-matter-card"
              @click="launchMatter(item)"
            >
              <div style="display:flex;align-items:center;gap:10px;min-width:0">
                <span class="pc-matter-ic" :style="{ background: item.bg, color: item.fg }">{{ item.ic }}</span>
                <span style="font-size:13px;font-weight:500;color:#1f2937">{{ item.name }}</span>
              </div>
              <button
                type="button"
                class="btn-link"
                style="font-size:15px;text-decoration:none"
                :style="{ color: favoriteMatters.includes(item.id) ? '#f59e0b' : '#d1d5db' }"
                title="收藏至常用流程"
                @click.stop="toggleFavorite(item.id)"
              >★</button>
            </div>
          </div>
        </div>
      </template>

      <!-- ==================== 视图 2：委托设置 (6-5 + 新建委托弹窗) ==================== -->
      <template v-else-if="activeTab === 'delegation'">
        <div class="pc-toolbar">
          <strong style="font-size:16px;color:#111827">委托设置（个人审批代理规则）</strong>
          <button class="btn btn-primary btn-sm" @click="showDelegationModal = true">+ 新建委托</button>
        </div>

        <div style="overflow-x:auto">
          <table class="data-table">
            <thead>
              <tr>
                <th>代理简称</th>
                <th>代理给</th>
                <th>代理类型</th>
                <th>开始时间</th>
                <th>结束时间</th>
                <th>状态</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="d in dlgPager.pagedItems.value" :key="d.id">
                <td><strong>{{ d.name }}</strong><div style="font-size:11px;color:#9ca3af">{{ d.description }}</div></td>
                <td><span class="pc-user-pill"><span class="pc-av">{{ (d.delegateeName || '代').slice(0, 1) }}</span>{{ d.delegateeName }}</span></td>
                <td><span class="badge badge-blue">{{ d.delegateType === 'PARTIAL' ? '部分流程' : '全部流程' }}</span></td>
                <td>{{ d.startAt }}</td>
                <td>{{ d.endAt }}</td>
                <td><span class="badge" :class="d.enabled ? 'badge-green' : 'badge-gray'">{{ d.enabled ? '启动中' : '已禁用' }}</span></td>
                <td style="white-space:nowrap">
                  <button class="btn-link" @click="toggleDelegation(d.id)">{{ d.enabled ? '禁用' : '启动' }}</button>
                  <button class="btn-link danger" @click="deleteDelegation(d.id)">删除</button>
                </td>
              </tr>
              <tr v-if="!delegations.length">
                <td colspan="7" style="text-align:center;color:#9ca3af;padding:30px">暂无审批委托规则，点击右上角「+ 新建委托」添加</td>
              </tr>
            </tbody>
          </table>
          <PaginationBar v-model:page="dlgPager.page.value" v-model:page-size="dlgPager.pageSize.value" :total="dlgPager.total.value" :page-sizes="dlgPager.pageSizes" />
        </div>
      </template>

      <!-- ==================== 视图 3：我的待办 / 抄送我的 / 我的已办 / 我发起的 ==================== -->
      <template v-else>
        <!-- v4.9 融合：审批人个人 IM 待办提醒开关 + 移动 H5 入口 -->
        <div v-if="activeTab === 'todo'" style="background:#f5f3ff;border:1px solid #ddd6fe;border-radius:10px;padding:10px 14px;margin-bottom:12px;display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap">
          <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap">
            <label style="display:inline-flex;align-items:center;gap:7px;font-size:12.5px;font-weight:700;color:#4c1d95;cursor:pointer">
              <input type="checkbox" v-model="imPref.enabled" @change="saveImPref" />
              <span>🔔 在 Slack / MS Teams / 飞书 / 企微 接收我的待审批提醒</span>
            </label>
            <span style="font-size:11.5px;color:#6d28d9">匹配标识：{{ imPref.mentionIdentity || '自动继承企业邮箱' }}</span>
          </div>
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
            <button class="btn btn-outline btn-sm" style="font-size:11.5px;border-color:#c4b5fd;color:#5b21b6;background:#fff" @click="copyH5TodoUrl">
              📋 复制移动 H5 待办链接
            </button>
            <router-link to="/m/approve" class="btn btn-primary btn-sm" style="font-size:11.5px;text-decoration:none">
              📱 打开移动 H5 审批页 ↗
            </router-link>
          </div>
        </div>

        <div class="pc-toolbar">
          <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap">
            <select v-model="groupBy" class="form-select" style="width:auto;padding:6px 10px;font-size:12.5px">
              <option value="default">默认分组</option>
              <option value="process">按流程分组</option>
              <option value="creator">按创建人分组</option>
              <option value="dept">按申请人部门分组</option>
            </select>
            <select v-if="activeTab === 'todo' || activeTab === 'cc'" v-model="readStatus" class="form-select" style="width:auto;padding:6px 10px;font-size:12.5px" @change="loadList">
              <option value="all">全部类型</option>
              <option value="unread">仅看未读</option>
              <option value="read">仅看已读</option>
            </select>
            <select v-if="activeTab === 'done'" v-model="doneStatusFilter" class="form-select" style="width:auto;padding:6px 10px;font-size:12.5px">
              <option value="">全部状态</option>
              <option value="已同意">已同意</option>
              <option value="已驳回">已驳回</option>
              <option value="已撤回">已撤回</option>
              <option value="已转办">已转办</option>
            </select>
          </div>

          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
            <button class="btn btn-outline btn-sm" @click="showAdvSearch = true">⧨ 高级搜索</button>
            <input v-model="q" class="form-input" style="width:200px;padding:6px 10px;font-size:12px" placeholder="🔍 搜索标题、流程、申请人" @keydown.enter="loadList" />
            <template v-if="activeTab === 'todo'">
              <button class="btn btn-secondary btn-sm" :disabled="!selectedNos.length" @click="openTransferModal(selectedNos, true)">批量转办</button>
              <button class="btn btn-secondary btn-sm" :disabled="!selectedNos.length" @click="runBatch('REJECT')">批量驳回</button>
              <button class="btn btn-primary btn-sm" :disabled="!selectedNos.length" @click="runBatch('APPROVE')">批量通过 ({{ selectedNos.length }})</button>
            </template>
          </div>
        </div>

        <div style="overflow-x:auto;flex:1">
          <table class="data-table pc-table">
            <thead>
              <tr>
                <th style="width:38px;text-align:center">
                  <input type="checkbox" :checked="allSelected" @change="toggleAll($event.target.checked)" />
                </th>
                <th>标题（已拼接单号）</th>
                <th v-if="activeTab === 'cc'">抄送人 / 抄送时间</th>
                <th v-else-if="activeTab === 'done'">审批节点 / 状态</th>
                <th v-else-if="activeTab === 'initiated'">当前节点 / 流程状态</th>
                <th v-else>操作类型 / 当前节点</th>
                <th>{{ activeTab === 'done' ? '处理时间' : activeTab === 'initiated' ? '结束时间' : '创建时间' }}</th>
                <th>发起人</th>
                <th>{{ activeTab === 'initiated' ? '操作' : '审批人 / 快捷操作' }}</th>
              </tr>
            </thead>
            <tbody>
              <template v-for="grp in groupedRows" :key="grp.key">
                <tr v-if="groupBy !== 'default'" style="background:#f8fafc">
                  <td colspan="6" style="padding:8px 12px;cursor:pointer" @click="toggleGroup(grp.key)">
                    <span style="margin-right:8px;color:#6b7280">{{ collapsedGroups[grp.key] ? '▸' : '▾' }}</span>
                    <span class="badge" :class="grp.badgeClass" style="font-size:12px;padding:3px 10px">{{ grp.label }} · {{ grp.rows.length }}</span>
                  </td>
                </tr>
                <template v-if="!collapsedGroups[grp.key]">
                  <tr
                    v-for="(row, idx) in grp.rows"
                    :key="row.orderNo + '_' + idx"
                    class="pc-row"
                    @click="openDetail(row)"
                  >
                    <td style="text-align:center" @click.stop>
                      <input type="checkbox" :value="row.orderNo" v-model="selectedNos" />
                    </td>
                    <td>
                      <div style="display:flex;align-items:center;gap:7px">
                        <span v-if="row.isUnread && (activeTab === 'todo' || activeTab === 'cc')" class="pc-unread-dot" title="未读"></span>
                        <span :style="{ fontWeight: row.isUnread && (activeTab === 'todo' || activeTab === 'cc') ? 600 : 400, color: '#1f2937' }">{{ row.title }}</span>
                      </div>
                      <div style="font-size:11px;color:#9ca3af;margin-top:2px">{{ row.processName }} · {{ row.applicantDept }}</div>
                    </td>

                    <td v-if="activeTab === 'cc'">
                      <div>{{ row.ccFromName }}</div>
                      <div style="font-size:11px;color:#9ca3af">{{ row.ccAt }}</div>
                    </td>
                    <td v-else-if="activeTab === 'done'">
                      <span class="badge" :class="row.actionLabel === '已同意' ? 'badge-green' : row.actionLabel === '已驳回' ? 'badge-red' : 'badge-blue'">{{ row.actionLabel }}</span>
                      <div style="font-size:11px;color:#6b7280;margin-top:2px">{{ row.handledNode || row.currentNodeName }}</div>
                    </td>
                    <td v-else-if="activeTab === 'initiated'">
                      <span class="badge" :class="row.flowStatus === 'COMPLETED' ? 'badge-green' : row.flowStatus === 'WITHDRAWN' ? 'badge-amber' : row.flowStatus === 'VOIDED' ? 'badge-gray' : 'badge-blue'">{{ row.flowStatusLabel }}</span>
                      <div style="font-size:11px;color:#6b7280;margin-top:2px">{{ row.currentNodeName }}</div>
                    </td>
                    <td v-else>
                      <span class="badge badge-blue">{{ row.actionLabel }}</span>
                      <div style="font-size:11px;color:#6b7280;margin-top:2px">{{ row.currentNodeName }}</div>
                    </td>

                    <td style="font-size:12px;color:#6b7280;white-space:nowrap">
                      {{ activeTab === 'done' ? row.handledAt : activeTab === 'initiated' ? row.endedAt : row.createdAt }}
                    </td>

                    <td @click.stop="openUserCard(row.applicantId, row.applicantName)">
                      <span class="pc-user-pill" style="cursor:pointer" title="点击查看人员只读名片">
                        <span class="pc-av">{{ (row.applicantName || '人').slice(0, 1) }}</span>
                        <span>{{ row.applicantName }}</span>
                      </span>
                    </td>

                    <td style="white-space:nowrap" @click.stop>
                      <template v-if="activeTab === 'initiated'">
                        <button v-if="row.flowStatus === 'RUNNING' && row.status === 'PENDING'" class="btn-link" @click="doAction(row.orderNo, 'URGE')">催办</button>
                        <button v-if="row.canWithdraw" class="btn-link danger" @click="doAction(row.orderNo, 'WITHDRAW')">撤销</button>
                        <button v-if="(row.status === 'REJECTED' && row.flowStatus !== 'VOIDED') || row.flowStatus === 'WITHDRAWN' || row.flowStatus === 'DRAFT'" class="btn-link" @click="doAction(row.orderNo, 'RESUBMIT')">提交</button>
                        <button v-if="row.canVoid" class="btn-link danger" @click="doAction(row.orderNo, 'VOID')">作废</button>
                        <button class="btn-link" @click="doAction(row.orderNo, 'CC')">抄送</button>
                        <button class="btn-link" @click="openDetail(row)">跟踪</button>
                      </template>
                      <template v-else>
                        <div class="pc-assignee-cell">
                          <span class="pc-user-pill" @click="openUserCard(row.assignees?.[0]?.userId || 'u_zhangwei', row.assignees?.[0]?.name || '张伟')">
                            <span class="pc-av" style="background:#d1fae5;color:#047857">{{ (row.assignees?.[0]?.name || '审').slice(0, 1) }}</span>
                            <span>{{ row.assignees?.length > 1 ? row.assignees[0].name + '等' + row.assignees.length + '人' : (row.assignees?.[0]?.name || '待分配') }}</span>
                          </span>
                          <span class="pc-hover-ops">
                            <button v-if="activeTab === 'todo'" class="btn-link" @click="doAction(row.orderNo, 'APPROVE')">通过</button>
                            <button v-if="activeTab === 'todo'" class="btn-link" @click="openTransferModal([row.orderNo], false, row.applicantId)">转办</button>
                            <button class="btn-link" @click="openDetail(row)">表单详情</button>
                          </span>
                        </div>
                      </template>
                    </td>
                  </tr>
                </template>
              </template>
              <tr v-if="!displayRows.length">
                <td colspan="6" style="text-align:center;color:#9ca3af;padding:36px">当前视图下暂无与您相关的流程记录</td>
              </tr>
            </tbody>
          </table>
        </div>

        <div style="padding:0 16px 12px">
          <PaginationBar v-model:page="ordersPager.page.value" v-model:page-size="ordersPager.pageSize.value" :total="ordersPager.total.value" :page-sizes="ordersPager.pageSizes" />
        </div>
      </template>
    </main>

    <!-- ==================== P06-C 流程表单详情弹窗（支持全屏 + 可收起审批历史 + 审批进度条） ==================== -->
    <div v-if="detailRow" class="backdrop" style="z-index:120" @click.self="detailRow = null">
      <div class="pc-form-modal" :class="{ fullscreen: formFullscreen }">
        <!-- 浅蓝渐变头部 -->
        <div class="pc-form-head">
          <div style="font-size:15px;font-weight:700;color:#111827;overflow:hidden;text-overflow:ellipsis;white-space:nowrap">
            {{ detailRow.title }}
          </div>
          <div style="display:flex;align-items:center;gap:8px;flex-shrink:0">
            <button v-if="detailRow.flowStatus === 'WITHDRAWN' || detailRow.flowStatus === 'DRAFT'" class="btn btn-primary btn-sm" @click="doAction(detailRow.orderNo, 'RESUBMIT', true)">重新提交</button>
            <button class="btn btn-secondary btn-sm" @click="formFullscreen = !formFullscreen">{{ formFullscreen ? '退出全屏' : '⤢ 全屏' }}</button>
            <button class="btn btn-secondary btn-sm" @click="detailRow = null">✕</button>
          </div>
        </div>

        <!-- 主体双栏 -->
        <div class="pc-form-body">
          <!-- 左侧结构化双列表单区 -->
          <div class="pc-form-left">
            <div style="margin-bottom:12px;display:flex;justify-content:space-between;align-items:center">
              <span class="badge badge-gray">单号：{{ detailRow.orderNo }}</span>
              <button v-if="historyCollapsed" class="btn btn-outline btn-sm" @click="historyCollapsed = false">⇤ 展开审批记录</button>
            </div>

            <!-- 申请人抬头 + 印章 + 二维码 -->
            <div style="display:flex;justify-content:space-between;align-items:center;gap:16px;margin-bottom:18px;flex-wrap:wrap">
              <div style="display:flex;align-items:center;gap:14px">
                <div style="width:50px;height:50px;border-radius:50%;background:#dbeafe;color:#1d4ed8;display:flex;align-items:center;justify-content:center;font-size:20px;font-weight:700">
                  {{ (detailRow.applicantName || '张').slice(0, 1) }}
                </div>
                <div>
                  <div style="font-size:16px;font-weight:700;color:#111827">{{ detailRow.applicantName }}</div>
                  <div style="font-size:12px;color:#4b5563;margin:3px 0">🏛 {{ detailRow.applicantDept }} &nbsp;·&nbsp; 组织编码：{{ detailRow.orgCode }}</div>
                  <span style="display:inline-block;background:#1f2937;color:#fff;font-size:11px;padding:2px 8px;border-radius:5px">集团总部 · 集团数智化部 · {{ detailRow.applicantDept }}</span>
                </div>
              </div>
              <div style="display:flex;align-items:center;gap:16px">
                <div class="pc-seal" :class="detailRow.status === 'APPROVED' ? 'approved' : detailRow.status === 'REJECTED' ? 'rejected' : 'pending'">
                  {{ detailRow.status === 'APPROVED' ? '已通过' : detailRow.status === 'REJECTED' ? '已驳回' : '审批中' }}
                </div>
              </div>
            </div>

            <!-- 分节表格 1：申请基本信息（网络开通单专属展示 vs MCP/Skill 展示） -->
            <template v-if="detailRow.orderType === 'NET_POLICY'">
              <div class="pc-sec-title">▎ 网络开通与外联放行申请信息</div>
              <table class="pc-kv-table">
                <tbody>
                  <tr>
                    <th>目标系统名称</th><td>{{ detailRow.formInfo?.systemName || detailRow.mcpName }}</td>
                    <th>申请单号</th><td><code>{{ detailRow.formInfo?.policyNo || detailRow.mcpCode }}</code></td>
                  </tr>
                  <tr>
                    <th>目标地址 / 网段</th><td><code>{{ detailRow.formInfo?.targetPattern || '—' }}</code></td>
                    <th>允许协议与端口</th><td><code>{{ detailRow.formInfo?.port || detailRow.formInfo?.allowedPorts || '—' }}</code></td>
                  </tr>
                  <tr>
                    <th>网络流向与平面</th><td>{{ detailRow.formInfo?.route || '—' }}</td>
                    <th>流程类型</th><td>{{ detailRow.processName }}</td>
                  </tr>
                  <tr>
                    <th>申请理由与用途</th>
                    <td colspan="3">{{ detailRow.reason || '按企业网络安全规范申请开通外联访问通道。' }}</td>
                  </tr>
                </tbody>
              </table>

              <div class="pc-sec-title" style="margin-top:16px">▎ 审批生效与安全基线</div>
              <table class="pc-kv-table">
                <tbody>
                  <tr>
                    <th>审批通过后动作</th>
                    <td>
                      <span v-if="detailRow.formInfo?.egressRuleId" class="badge badge-green">
                        已自动加入外联允许名单（{{ detailRow.formInfo.egressRuleId }}）
                      </span>
                      <span v-else style="color:#1d4ed8">审批通过后将自动加入「允许平台调用的外部系统」名单</span>
                    </td>
                    <th>匹配 BPMN 流程</th><td>{{ detailRow.workflowName }}</td>
                  </tr>
                  <tr>
                    <th>创建时间</th><td>{{ detailRow.createdAt }}</td>
                    <th>职责分离校验</th><td><span class="badge badge-green">SOD-001 生效中</span></td>
                  </tr>
                </tbody>
              </table>
            </template>

            <template v-else-if="detailRow.orderType === 'CLI_HITL'">
              <div class="pc-sec-title" style="color:#b91c1c">▎ 高危 CLI 本地终端执行确认单（HITL 异步挂起）</div>
              <table class="pc-kv-table">
                <tbody>
                  <tr>
                    <th>CLI 工具与编码</th>
                    <td><strong>{{ detailRow.appName }}</strong> (<code>{{ detailRow.formInfo?.cliCode || detailRow.mcpCode }}</code>)</td>
                    <th>高危子命令</th>
                    <td><code style="color:#b91c1c;font-weight:700">{{ detailRow.formInfo?.commandName }} {{ detailRow.formInfo?.subcommand }}</code></td>
                  </tr>
                  <tr>
                    <th>脱敏参数摘要</th>
                    <td colspan="3"><code>{{ detailRow.formInfo?.maskedArgs || '（无额外参数）' }}</code></td>
                  </tr>
                  <tr>
                    <th>发起终端宿主</th><td>{{ detailRow.formInfo?.clientHost || 'ih-wrapper' }} <span v-if="detailRow.formInfo?.clientCliVersion">({{ detailRow.formInfo.clientCliVersion }})</span></td>
                    <th>追踪 TraceID</th><td><code>{{ detailRow.formInfo?.traceId || '—' }}</code></td>
                  </tr>
                  <tr>
                    <th>放行后安全动作</th>
                    <td colspan="3">
                      <span v-if="detailRow.formInfo?.claimed" class="badge badge-green">
                        ✓ 本地终端已一次性领取 60s 零落盘凭据并继续执行（{{ detailRow.formInfo.claimedAt }}）
                      </span>
                      <span v-else-if="detailRow.status === 'APPROVED'" class="badge badge-blue">
                        已放行 · 等待本地 ih 终端轮询领取一次性 60s 零落盘执行票据
                      </span>
                      <span v-else-if="detailRow.status === 'REJECTED'" class="badge badge-red">
                        已驳回 · 终端挂起进程将自动终止（退出码 43）
                      </span>
                      <span v-else style="color:#b45309;font-weight:600">
                        ⏳ 本地 ih 启动器正在轮询等待中；点击「同意」后将在 2 秒内自动下发一次性 60s 内存态凭据并继续执行
                      </span>
                    </td>
                  </tr>
                  <tr>
                    <th>职责分离与有效期</th>
                    <td><span class="badge badge-green">SOD-001 禁止自审</span> · 挂起超时 300s</td>
                    <th>触发详情</th><td>{{ detailRow.reason }}</td>
                  </tr>
                </tbody>
              </table>
            </template>

            <template v-else>
              <div class="pc-sec-title">▎ 申请基本信息</div>
              <table class="pc-kv-table">
                <tbody>
                  <tr>
                    <th>目标能力服务</th><td>{{ detailRow.mcpName }}</td>
                    <th>服务编码</th><td><code>{{ detailRow.mcpCode }}</code></td>
                  </tr>
                  <tr>
                    <th>订购应用名称</th><td>{{ detailRow.appName }}</td>
                    <th>流程类型</th><td>{{ detailRow.processName }}</td>
                  </tr>
                  <tr>
                    <th>调用模式</th><td>{{ detailRow.formInfo?.invokeMode || 'REMOTE' }}</td>
                    <th>所属分类</th><td>{{ detailRow.formInfo?.categoryName || 'AI 智能与大模型' }}</td>
                  </tr>
                  <tr>
                    <th>申请理由与备注</th>
                    <td colspan="3">{{ detailRow.reason || '按企业标准规范发起申请与接入审批。' }}</td>
                  </tr>
                </tbody>
              </table>

              <!-- 分节表格 2：授权能力与安全基线 -->
              <div class="pc-sec-title" style="margin-top:16px">▎ 授权能力与安全基线</div>
              <table class="pc-kv-table">
                <tbody>
                  <tr>
                    <th>网关 Endpoint</th><td><code>{{ detailRow.formInfo?.endpoint || '—' }}</code></td>
                    <th>鉴权模式</th><td>{{ detailRow.formInfo?.authMode || 'OAUTH21_OR_BEARER' }}</td>
                  </tr>
                  <tr>
                    <th>令牌隔离机制</th><td>{{ detailRow.formInfo?.identityMode || 'OBO_TOKEN_EXCHANGE' }}</td>
                    <th>匹配 BPMN 流程</th><td>{{ detailRow.workflowName }}</td>
                  </tr>
                  <tr>
                    <th>创建时间</th><td>{{ detailRow.createdAt }}</td>
                    <th>职责分离校验</th><td><span class="badge badge-green">SOD-001 生效中</span></td>
                  </tr>
                </tbody>
              </table>
            </template>

            <!-- 网关/Skill 4 步安全核验探测（原 C04 独有能力已整合进 P06） -->
            <div v-if="['PUBLISH_VERIFY','SKILL_PUBLISH','MCP_VERSION_PUBLISH','SKILL_VERSION_PUBLISH'].includes(detailRow.orderType)" style="background:#f0fdf4;border:1px solid #86efac;border-radius:8px;padding:12px 14px;margin-top:16px">
              <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;gap:8px;flex-wrap:wrap">
                <strong style="color:#166534;font-size:13px">{{ ['SKILL_PUBLISH','SKILL_VERSION_PUBLISH'].includes(detailRow.orderType) ? '🛡️ Skill 4 步安全规范自动核验（SKILL.md 扫描）' : '⚡ 网关一键连通性自动探测（4 步协议验证）' }}</strong>
                <button class="btn btn-outline btn-sm" :disabled="probingOrder" @click="runOrderProbe">
                  {{ probingOrder ? '核验中...' : (detailRow.probeReport ? '重新核验' : '立即核验') }}
                </button>
              </div>
              <template v-if="detailRow.probeReport?.steps?.length">
                <div v-for="s in detailRow.probeReport.steps" :key="s.step" style="font-size:12px;color:#14532d;margin-bottom:3px">
                  ✓ {{ s.step }} — {{ s.detail }} ({{ s.latencyMs }}ms)
                </div>
              </template>
              <div v-else style="font-size:12px;color:#15803d">可手动探测，或由 BPMN 2.0 引擎流转至 GATEWAY_PROBE 节点时自动执行。</div>
            </div>
          </div>

          <!-- 右侧可收起审批历史侧栏（含审批记录 & BPMN 2.0 流程图） -->
          <aside v-if="!historyCollapsed" class="pc-form-right" :class="{ wide: rightTab === 'bpmn' }">
            <div style="display:flex;flex-direction:column;flex:1;min-height:0">
              <div style="display:flex;justify-content:space-between;align-items:center;padding-bottom:10px;border-bottom:1px solid #e5e7eb;margin-bottom:12px">
                <div style="display:flex;gap:14px;align-items:center">
                  <button class="btn-link" style="color:#6b7280;font-weight:700" title="收起右侧栏" @click="historyCollapsed = true">⇥</button>
                  <button class="btn-link" :style="{ color: rightTab === 'history' ? '#1d4ed8' : '#6b7280', fontWeight: rightTab === 'history' ? 700 : 400 }" @click="switchRightTab('history')">审批记录</button>
                  <button class="btn-link" :style="{ color: rightTab === 'bpmn' ? '#1d4ed8' : '#6b7280', fontWeight: rightTab === 'bpmn' ? 700 : 400 }" @click="switchRightTab('bpmn')">流程图</button>
                </div>
                <span v-if="rightTab === 'bpmn'" class="badge badge-blue" style="font-size:10.5px">BPMN 2.0</span>
              </div>

              <!-- Tab 1: 审批记录 -->
              <template v-if="rightTab === 'history'">
                <!-- 顶部审批进度条 -->
                <div style="margin-bottom:12px">
                  <div style="display:flex;justify-content:space-between;font-size:11.5px;margin-bottom:5px">
                    <span style="color:#4b5563;font-weight:600">当前审批进度</span>
                    <strong style="color:#2563eb">{{ detailRow.progressDone }} / {{ detailRow.progressTotal }} 节点 ({{ detailRow.progressPct }}%)</strong>
                  </div>
                  <div style="height:6px;background:#e5e7eb;border-radius:999px;overflow:hidden">
                    <div :style="{ width: detailRow.progressPct + '%', height:'100%', background: detailRow.status === 'REJECTED' ? '#ef4444' : detailRow.status === 'APPROVED' ? '#10b981' : '#3370ff', borderRadius:'999px', transition:'width 0.3s' }"></div>
                  </div>
                </div>

                <!-- 提交后下个节点审批人卡片 -->
                <div v-if="detailRow.status === 'PENDING' && detailRow.flowStatus === 'RUNNING' && detailRow.assignees?.length"
                     style="background:#eff6ff;border:1px solid #bfdbfe;border-radius:8px;padding:10px 12px;margin-bottom:14px">
                  <div style="font-size:11px;color:#1d4ed8;font-weight:700;margin-bottom:6px">
                    下个节点审批人 · {{ detailRow.currentNodeName }}
                  </div>
                  <div style="display:flex;flex-wrap:wrap;gap:6px">
                    <span v-for="ap in detailRow.assignees" :key="ap.userId"
                          class="pc-user-pill" style="background:#fff;border:1px solid #dbeafe;cursor:pointer"
                          @click="openUserCard(ap.userId, ap.name)">
                      <span class="pc-av" style="background:#d1fae5;color:#047857">{{ (ap.name || '审').slice(0, 1) }}</span>
                      <span><strong>{{ ap.name }}</strong> · {{ ap.role }}</span>
                    </span>
                  </div>
                </div>

                <!-- 纵向状态节点进度轴 -->
                <div class="pc-timeline">
                  <div v-for="(step, idx) in detailRow.timeline || []" :key="idx" class="pc-tl-row">
                    <div class="pc-tl-rail">
                      <span class="pc-tl-ring" :class="step.status === 'PENDING' ? 'blue' : (step.status === 'APPROVE' || step.status === 'AUTO_PASS') ? 'green' : step.status === 'REJECT' ? 'red' : 'gray'">
                        <span class="pc-tl-core"></span>
                      </span>
                      <span v-if="idx < (detailRow.timeline || []).length - 1" class="pc-tl-line" :class="step.status === 'PENDING' ? 'blue' : (step.status === 'APPROVE' || step.status === 'AUTO_PASS') ? 'green' : 'gray'"></span>
                    </div>
                    <div class="pc-tl-card" :style="{ borderColor: step.status === 'PENDING' ? '#93c5fd' : '#e5e7eb' }">
                      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px">
                        <span class="badge" :class="step.status === 'PENDING' ? 'badge-blue' : (step.status === 'APPROVE' || step.status === 'AUTO_PASS') ? 'badge-green' : step.status === 'REJECT' ? 'badge-red' : 'badge-gray'">{{ step.statusLabel }}</span>
                        <span style="font-size:10.5px;color:#9ca3af">{{ step.time }}</span>
                      </div>
                      <div style="display:flex;align-items:center;gap:6px;margin-bottom:4px;font-size:12px">
                        <span class="pc-av" style="width:20px;height:20px;font-size:10px">{{ (step.operator || '审').slice(0, 1) }}</span>
                        <strong>{{ step.operator }}</strong>
                        <span style="color:#6b7280;font-size:11px">· {{ step.role }}</span>
                      </div>
                      <div class="pc-tl-comment" v-html="sanitizeRichHtml(step.comment)"></div>
                    </div>
                  </div>
                </div>
              </template>

              <!-- Tab 2: BPMN 2.0 流程图 -->
              <template v-else>
                <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;flex-wrap:wrap;gap:6px">
                  <div style="font-size:12px;font-weight:700;color:#111827">{{ detailRow.workflowName || 'BPMN 2.0 审批流程图' }}</div>
                  <div style="display:flex;align-items:center;gap:6px">
                    <button class="btn btn-outline btn-sm" style="padding:2px 8px;font-size:11px" @click="fitBpmn">自适应</button>
                    <button class="btn btn-outline btn-sm" style="padding:2px 8px;font-size:11px" @click="zoomBpmn(0.2)">+</button>
                    <button class="btn btn-outline btn-sm" style="padding:2px 8px;font-size:11px" @click="zoomBpmn(-0.2)">-</button>
                  </div>
                </div>
                <div style="display:flex;gap:10px;font-size:11px;color:#4b5563;margin-bottom:8px;flex-wrap:wrap">
                  <span style="display:inline-flex;align-items:center;gap:4px"><span style="width:10px;height:10px;border-radius:3px;background:#d1fae5;border:1.5px solid #10b981;display:inline-block"></span>已完成</span>
                  <span style="display:inline-flex;align-items:center;gap:4px"><span style="width:10px;height:10px;border-radius:3px;background:#dbeafe;border:1.5px solid #2563eb;display:inline-block"></span>当前节点</span>
                  <span style="display:inline-flex;align-items:center;gap:4px"><span style="width:10px;height:10px;border-radius:3px;background:#fee2e2;border:1.5px solid #ef4444;display:inline-block"></span>已驳回</span>
                  <span style="color:#9ca3af">· 支持拖拽与滚轮缩放</span>
                </div>
                <div ref="bpmnContainerRef" class="pc-bpmn-canvas"></div>
              </template>
            </div>

            <!-- 我发起的 · 审批中：显示撤销按钮 -->
            <div v-if="activeTab === 'initiated' && detailRow.status === 'PENDING' && detailRow.flowStatus === 'RUNNING'" style="padding-top:12px;border-top:1px solid #e5e7eb">
              <div style="display:flex;gap:10px;justify-content:flex-end">
                <button class="btn btn-outline btn-sm" style="flex:1" @click="doAction(detailRow.orderNo, 'URGE', false)">催办</button>
                <button v-if="detailRow.canWithdraw" class="btn btn-danger btn-sm" style="flex:1" @click="doAction(detailRow.orderNo, 'WITHDRAW', true)">撤销</button>
              </div>
            </div>
            <!-- 待我审批：显示驳回 / 转办 / 审批通过 -->
            <div v-else-if="detailRow.status === 'PENDING' && detailRow.flowStatus === 'RUNNING'" style="padding-top:12px;border-top:1px solid #e5e7eb">
              <RichCommentEditor v-model="actionComment" placeholder="填写审批意见（选填，支持加粗/列表/标红）..." />
              <div style="display:flex;gap:8px;justify-content:flex-end">
                <button class="btn btn-danger btn-sm" style="flex:1" @click="doAction(detailRow.orderNo, 'REJECT', true)">驳回</button>
                <button class="btn btn-secondary btn-sm" style="flex:1" @click="openTransferModal([detailRow.orderNo], false, detailRow.applicantId)">转办</button>
                <button class="btn btn-success btn-sm" style="flex:1" @click="doAction(detailRow.orderNo, 'APPROVE', true)">审批通过</button>
              </div>
            </div>
            <!-- 已驳回态：没有撤销按钮，只有提交按钮 -->
            <div v-else-if="detailRow.status === 'REJECTED' && detailRow.flowStatus !== 'VOIDED'" style="padding-top:12px;border-top:1px solid #e5e7eb">
              <RichCommentEditor v-model="actionComment" placeholder="填写修改说明后重新提交（选填）..." />
              <button class="btn btn-primary btn-sm" style="width:100%" @click="doAction(detailRow.orderNo, 'RESUBMIT', true)">提交</button>
            </div>
            <!-- 草稿 / 已撤销态：显示作废与提交 -->
            <div v-else-if="detailRow.flowStatus === 'WITHDRAWN' || detailRow.flowStatus === 'DRAFT'" style="padding-top:12px;border-top:1px solid #e5e7eb">
              <RichCommentEditor v-model="actionComment" placeholder="填写修改说明后重新提交（选填）..." />
              <div style="display:flex;gap:10px;justify-content:flex-end">
                <button class="btn btn-danger btn-sm" style="flex:1" @click="doAction(detailRow.orderNo, 'VOID', true)">作废</button>
                <button class="btn btn-primary btn-sm" style="flex:1" @click="doAction(detailRow.orderNo, 'RESUBMIT', true)">提交</button>
              </div>
            </div>
          </aside>
        </div>
      </div>
    </div>

    <!-- 高级搜索弹窗 -->
    <div v-if="showAdvSearch" class="backdrop" style="z-index:130" @click.self="showAdvSearch = false">
      <div class="modal" style="max-width:560px">
        <h3 style="margin-bottom:14px">▎ 高级搜索</h3>
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px">
          <div class="form-group"><label class="form-label">单号</label><input v-model="adv.orderNo" class="form-input" placeholder="如：MAU9361936" /></div>
          <div class="form-group"><label class="form-label">流程名称</label><input v-model="adv.processName" class="form-input" placeholder="如：MCP 正式授权" /></div>
          <div class="form-group"><label class="form-label">发起人</label><input v-model="adv.applicant" class="form-input" placeholder="如：张伟" /></div>
          <div class="form-group"><label class="form-label">创建人部门</label><input v-model="adv.dept" class="form-input" placeholder="如：信息技术中心" /></div>
        </div>
        <div style="display:flex;justify-content:flex-end;gap:10px;margin-top:8px">
          <button class="btn btn-secondary" @click="resetAdv">重置</button>
          <button class="btn btn-primary" @click="showAdvSearch = false; loadList()">确定搜索</button>
        </div>
      </div>
    </div>

    <!-- 新建委托弹窗（1:1 参照参考图） -->
    <div v-if="showDelegationModal" class="backdrop" style="z-index:130" @click.self="showDelegationModal = false">
      <div class="modal" style="max-width:580px">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:16px">
          <h3 style="margin:0">▎ 新建委托</h3>
          <button class="btn-link" @click="showDelegationModal = false">✕</button>
        </div>
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px">
          <div class="form-group"><label class="form-label">* 名称</label><input v-model="dlgForm.name" class="form-input" placeholder="如：出差期间审批代理" /></div>
          <div class="form-group">
            <label class="form-label">* 代理人</label>
            <select v-model="dlgForm.delegateeId" class="form-select">
              <option value="u_chengong">陈工 (E5710088)</option>
              <option value="u_lina">李娜 (E0013042)</option>
              <option value="u_wangqiang">王强 (E0013099)</option>
            </select>
          </div>
          <div class="form-group"><label class="form-label">* 开始时间</label><input v-model="dlgForm.startAt" type="date" class="form-input" /></div>
          <div class="form-group"><label class="form-label">* 结束时间</label><input v-model="dlgForm.endAt" type="date" class="form-input" /></div>
          <div class="form-group">
            <label class="form-label">* 代理类型</label>
            <div style="display:flex;gap:16px;padding-top:6px;font-size:13px">
              <label><input type="radio" value="ALL" v-model="dlgForm.delegateType" /> 全部</label>
              <label><input type="radio" value="PARTIAL" v-model="dlgForm.delegateType" /> 部分</label>
            </div>
          </div>
          <div class="form-group">
            <label class="form-label">* 状态</label>
            <div style="display:flex;gap:16px;padding-top:6px;font-size:13px">
              <label><input type="radio" :value="true" v-model="dlgForm.enabled" /> 启动</label>
              <label><input type="radio" :value="false" v-model="dlgForm.enabled" /> 禁用</label>
            </div>
          </div>
        </div>
        <div class="form-group">
          <label class="form-label">描述 ({{ dlgForm.description.length }}/100)</label>
          <textarea v-model="dlgForm.description" maxlength="100" class="form-textarea" rows="3" placeholder="请输入委托说明..."></textarea>
        </div>
        <div style="display:flex;justify-content:flex-end;gap:10px">
          <button class="btn btn-secondary" @click="resetDlgForm">重置</button>
          <button class="btn btn-primary" @click="submitDelegation">确定</button>
        </div>
      </div>
    </div>

    <!-- 转办选人弹窗 -->
    <div v-if="transferModal.open" class="backdrop" style="z-index:132" @click.self="transferModal.open = false">
      <div class="modal" style="max-width:460px">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px">
          <h3 style="margin:0">▎ 转办指定审批人</h3>
          <button class="btn-link" @click="transferModal.open = false">✕</button>
        </div>
        <div style="font-size:12px;color:#4b5563;margin-bottom:12px">
          待转办工单：<strong>{{ transferModal.orderNos.join('、') }}</strong>（共 {{ transferModal.orderNos.length }} 条）
        </div>
        <div class="form-group">
          <label class="form-label">* 选择目标审批人（已自动遵循 SOD-001 排除发起人）</label>
          <select v-model="transferModal.targetUserId" class="form-select">
            <option v-for="u in transferCandidatesFiltered" :key="u.userId" :value="u.userId">
              {{ u.name }}（{{ u.empNo }} · {{ u.orgName }}）
            </option>
          </select>
        </div>
        <div class="form-group">
          <label class="form-label">转办说明（选填）</label>
          <textarea v-model="transferModal.comment" rows="3" class="form-textarea" placeholder="如：请协助核验该能力的接口安全规范..."></textarea>
        </div>
        <div style="display:flex;justify-content:flex-end;gap:10px;margin-top:8px">
          <button class="btn btn-secondary" @click="transferModal.open = false">取消</button>
          <button class="btn btn-primary" :disabled="!transferModal.targetUserId" @click="confirmTransfer">确认转办</button>
        </div>
      </div>
    </div>

    <!-- 人员只读个人名片弹窗 -->
    <div v-if="userCard" class="backdrop" style="z-index:135" @click.self="userCard = null">
      <div class="modal" style="max-width:380px">
        <div style="display:flex;align-items:center;gap:12px;margin-bottom:14px">
          <div style="width:46px;height:46px;border-radius:50%;background:#dbeafe;color:#1d4ed8;display:flex;align-items:center;justify-content:center;font-size:18px;font-weight:700">
            {{ (userCard.name || '员').slice(0, 1) }}
          </div>
          <div>
            <strong style="font-size:16px">{{ userCard.name }}</strong>
            <div style="font-size:12px;color:#6b7280">{{ userCard.orgName }}</div>
          </div>
        </div>
        <div style="font-size:12.5px;color:#374151;display:flex;flex-direction:column;gap:8px;margin-bottom:14px">
          <div><strong>签名：</strong>{{ userCard.signature }}</div>
          <div><strong>账号：</strong><code>{{ userCard.account }}</code></div>
          <div><strong>邮箱：</strong>{{ userCard.email }}</div>
        </div>
        <div style="display:flex;justify-content:flex-end">
          <button class="btn btn-primary btn-sm" @click="userCard = null">关闭</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, nextTick, watch, onMounted, onBeforeUnmount } from "vue";
import { useRoute, useRouter } from "vue-router";
import BpmnViewer from "bpmn-js/lib/NavigatedViewer";
import RichCommentEditor from "../components/RichCommentEditor.vue";
import PaginationBar from "../components/PaginationBar.vue";
import { usePagination } from "../composables/usePagination.js";
import { api, toast } from "../api.js";

const route = useRoute();
const router = useRouter();
const collapsed = ref(false);
const activeTab = ref("todo");
const counts = reactive({ todo: 0, ccUnread: 0, done: 0, initiated: 0, delegations: 0 });
const rows = ref([]);
const delegations = ref([]);
const selectedNos = ref([]);
const groupBy = ref("default");
const readStatus = ref("all");
const doneStatusFilter = ref("");
const q = ref("");
const collapsedGroups = reactive({});

const showAdvSearch = ref(false);
const adv = reactive({ orderNo: "", processName: "", applicant: "", dept: "" });
const imPref = reactive({ enabled: true, mentionIdentity: "", h5TodoUrl: "" });

async function loadImPref() {
  try {
    const r = await api("/api/v1/portal/process-center/im-pref");
    if (r?.pref) {
      imPref.enabled = r.pref.enabled !== false;
      imPref.mentionIdentity = r.pref.mentionIdentity || "";
      imPref.h5TodoUrl = r.pref.h5TodoUrl || `${window.location.origin}/m/approve`;
    }
  } catch {}
}

async function saveImPref() {
  try {
    const r = await api("/api/v1/portal/process-center/im-pref", {
      method: "PUT",
      body: { enabled: imPref.enabled, mentionIdentity: imPref.mentionIdentity },
    });
    toast("✓ " + (r.message || "个人 IM 提醒偏好已更新"));
  } catch (e) {
    toast(e.message);
  }
}

function copyH5TodoUrl() {
  const url = `${window.location.origin}/m/approve`;
  navigator.clipboard?.writeText(url).then(() => toast("✓ 已复制移动 H5 待办链接：" + url)).catch(() => toast(url));
}

const detailRow = ref(null);
const formFullscreen = ref(false);
const historyCollapsed = ref(false);
const rightTab = ref("history");
const bpmnContainerRef = ref(null);
let bpmnViewer = null;
const actionComment = ref("");
const userCard = ref(null);

const showDelegationModal = ref(false);
const dlgForm = reactive({ name: "", delegateeId: "u_chengong", startAt: "2026-12-08", endAt: "2026-12-15", delegateType: "ALL", enabled: true, description: "" });

const transferCandidates = ref([]);
const transferModal = reactive({
  open: false,
  isBatch: false,
  orderNos: [],
  excludeApplicantId: "",
  targetUserId: "",
  comment: "",
});
const transferCandidatesFiltered = computed(() =>
  transferCandidates.value.filter((u) => !transferModal.excludeApplicantId || u.userId !== transferModal.excludeApplicantId)
);

const activeMatterCat = ref("常用流程");
const matterSearch = ref("");
const favoriteMatters = ref(["m_sub", "m_pub", "m_skill"]);
const matterCats = ["常用流程", "MCP 能力治理", "Skill 连接器", "网络与安全", "IAM 权限"];
const allMatters = [
  { id: "m_sub", cat: "MCP 能力治理", name: "MCP 正式授权申请", ic: "授", bg: "#dbeafe", fg: "#1d4ed8", to: "/portal/mcp" },
  { id: "m_pub", cat: "MCP 能力治理", name: "MCP 服务发布审批", ic: "发", bg: "#d1fae5", fg: "#047857", to: "/console/c02" },
  { id: "m_chg", cat: "MCP 能力治理", name: "MCP 参数变更审核", ic: "变", bg: "#fef3c7", fg: "#b45309", to: "/console/c02" },
  { id: "m_wrap", cat: "MCP 能力治理", name: "存量 API 零代码封装", ic: "封", bg: "#e0e7ff", fg: "#4338ca", to: "/console/c03" },
  { id: "m_skill", cat: "Skill 连接器", name: "Skill 上架安全审批", ic: "技", bg: "#ede9fe", fg: "#6d28d9", to: "/console/c08" },
  { id: "m_net", cat: "网络与安全", name: "线上网络策略开通", ic: "网", bg: "#cffafe", fg: "#0e7490", to: "/console/c05" },
  { id: "m_iam", cat: "IAM 权限", name: "4A 从账号与角色授权", ic: "权", bg: "#fce7f3", fg: "#be185d", to: "/console/i02" },
];

const navItems = computed(() => [
  { id: "todo", label: "我的待办", dot: "#f43f5e", bg: "#ffe4e6", badge: counts.todo },
  { id: "cc", label: "抄送我的", dot: "#f59e0b", bg: "#fef3c7", badge: counts.ccUnread },
  { id: "done", label: "我的已办", dot: "#10b981", bg: "#d1fae5", badge: counts.done },
  { id: "initiated", label: "我发起的", dot: "#3b82f6", bg: "#dbeafe", badge: 0 },
  { id: "delegation", label: "委托设置", dot: "#06b6d4", bg: "#cffafe", badge: 0 },
]);

const filteredMatterGroups = computed(() => {
  const kw = matterSearch.value.trim().toLowerCase();
  const list = allMatters.filter((m) => !kw || m.name.toLowerCase().includes(kw));
  if (activeMatterCat.value === "常用流程") {
    return [{ cat: "常用流程（点击星标 ★ 可收藏/取消）", items: list.filter((m) => favoriteMatters.value.includes(m.id)) }];
  }
  return [{ cat: activeMatterCat.value, items: list.filter((m) => m.cat === activeMatterCat.value) }];
});

const displayRows = computed(() => {
  if (activeTab.value === "done" && doneStatusFilter.value) {
    return rows.value.filter((r) => r.actionLabel === doneStatusFilter.value);
  }
  return rows.value;
});

const ordersPager = usePagination(displayRows, { pageSize: 10 });
const dlgPager = usePagination(delegations, { pageSize: 10 });
watch([activeTab, doneStatusFilter, readStatus, q], () => ordersPager.resetPage());

const groupedRows = computed(() => {
  const pageList = ordersPager.pagedItems.value;
  if (groupBy.value === "default") {
    return [{ key: "all", label: "全部", badgeClass: "badge-blue", rows: pageList }];
  }
  const map = new Map();
  for (const r of pageList) {
    const k = groupBy.value === "process" ? r.processName : groupBy.value === "creator" ? r.applicantName : r.applicantDept;
    if (!map.has(k)) map.set(k, []);
    map.get(k).push(r);
  }
  const palette = ["badge-blue", "badge-green", "badge-violet", "badge-amber"];
  let idx = 0;
  return Array.from(map.entries()).map(([label, list]) => ({
    key: label,
    label,
    badgeClass: palette[idx++ % palette.length],
    rows: list,
  }));
});

const allSelected = computed(() => displayRows.value.length > 0 && selectedNos.value.length === displayRows.value.length);

function toggleAll(checked) {
  selectedNos.value = checked ? displayRows.value.map((r) => r.orderNo) : [];
}

function toggleGroup(k) {
  collapsedGroups[k] = !collapsedGroups[k];
}

function toggleFavorite(id) {
  if (favoriteMatters.value.includes(id)) favoriteMatters.value = favoriteMatters.value.filter((x) => x !== id);
  else favoriteMatters.value.push(id);
}

function launchMatter(item) {
  router.push(item.to);
}

async function loadCounts() {
  const c = await api("/api/v1/portal/process-center/counts");
  Object.assign(counts, c);
  window.dispatchEvent(new Event("intellihub:refresh-counts"));
}

async function loadList() {
  selectedNos.value = [];
  if (activeTab.value === "delegation") {
    const r = await api("/api/v1/portal/process-center/delegations");
    delegations.value = r.items || [];
    return;
  }
  if (activeTab.value === "new") return;
  const params = new URLSearchParams({
    tab: activeTab.value,
    readStatus: readStatus.value,
    q: q.value,
    orderNo: adv.orderNo,
    processName: adv.processName,
    applicant: adv.applicant,
    dept: adv.dept,
  });
  const r = await api(`/api/v1/portal/process-center/list?${params.toString()}`);
  rows.value = r.items || [];
}

async function switchTab(tab) {
  activeTab.value = tab;
  await loadList();
}

function sanitizeRichHtml(raw) {
  if (!raw) return "";
  const doc = new DOMParser().parseFromString(String(raw), "text/html");
  const allowedTags = new Set(["B", "STRONG", "I", "EM", "U", "BR", "P", "DIV", "UL", "OL", "LI", "SPAN", "FONT"]);
  const walk = (node) => {
    if (node.nodeType === Node.TEXT_NODE) {
      return node.textContent.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
    }
    if (node.nodeType !== Node.ELEMENT_NODE) return "";
    const tag = node.tagName.toUpperCase();
    const inner = Array.from(node.childNodes).map(walk).join("");
    if (!allowedTags.has(tag)) return inner;
    if (tag === "BR") return "<br>";
    let styleAttr = "";
    const color = node.getAttribute("color") || node.style?.color || "";
    if (/^(#[0-9a-fA-F]{3,6}|rgb\(\s*\d+\s*,\s*\d+\s*,\s*\d+\s*\))$/.test(color.trim())) {
      styleAttr = ` style="color:${color.trim()}"`;
    }
    const outTag = tag === "FONT" ? "span" : tag.toLowerCase();
    return `<${outTag}${styleAttr}>${inner}</${outTag}>`;
  };
  return Array.from(doc.body.childNodes).map(walk).join("");
}

function destroyBpmnViewer() {
  if (bpmnViewer) {
    try { bpmnViewer.destroy(); } catch {}
    bpmnViewer = null;
  }
}

async function renderBpmnDiagram() {
  destroyBpmnViewer();
  await nextTick();
  if (!bpmnContainerRef.value || !detailRow.value?.bpmnXmlSnapshot) return;
  bpmnViewer = new BpmnViewer({ container: bpmnContainerRef.value });
  try {
    await bpmnViewer.importXML(detailRow.value.bpmnXmlSnapshot);
    const canvas = bpmnViewer.get("canvas");
    canvas.zoom("fit-viewport", "auto");
    (detailRow.value.completedNodeIds || []).forEach((id) => {
      try { canvas.addMarker(id, "bpmn-node-done"); } catch {}
    });
    (detailRow.value.currentNodeIds || []).forEach((id) => {
      try { canvas.addMarker(id, "bpmn-node-active"); } catch {}
    });
    (detailRow.value.rejectedNodeIds || []).forEach((id) => {
      try { canvas.addMarker(id, "bpmn-node-rejected"); } catch {}
    });
  } catch (e) {
    toast("BPMN 流程图渲染失败：" + e.message);
  }
}

function fitBpmn() {
  if (!bpmnViewer) return;
  try { bpmnViewer.get("canvas").zoom("fit-viewport", "auto"); } catch {}
}

function zoomBpmn(delta) {
  if (!bpmnViewer) return;
  try {
    const canvas = bpmnViewer.get("canvas");
    const cur = canvas.zoom();
    canvas.zoom(Math.max(0.3, Math.min(2.5, cur + delta)));
  } catch {}
}

async function switchRightTab(tab) {
  rightTab.value = tab;
  if (tab === "bpmn") {
    await renderBpmnDiagram();
  } else {
    destroyBpmnViewer();
  }
}

watch(detailRow, async (val) => {
  if (!val) {
    destroyBpmnViewer();
  } else if (rightTab.value === "bpmn") {
    await renderBpmnDiagram();
  }
});

watch(formFullscreen, async () => {
  if (rightTab.value === "bpmn" && bpmnViewer) {
    await nextTick();
    setTimeout(fitBpmn, 60);
  }
});

async function openDetail(row) {
  detailRow.value = { ...row };
  actionComment.value = "";
  if (rightTab.value === "bpmn") {
    await renderBpmnDiagram();
  }
  if (row.isUnread) {
    await api(`/api/v1/portal/process-center/${row.orderNo}/read`, { method: "POST" }).catch(() => {});
    row.isUnread = false;
    await loadCounts();
  }
}

async function doAction(orderNo, action, closeModal = false) {
  try {
    const r = await api(`/api/v1/portal/process-center/${orderNo}/action`, {
      method: "POST",
      body: { action, comment: actionComment.value },
    });
    toast("✓ " + r.message);
    if (closeModal) detailRow.value = null;
    await Promise.all([loadCounts(), loadList()]);
  } catch (e) {
    toast(e.message);
  }
}

async function updateSecurityLevel() {
  if (!detailRow.value) return;
  const r = await api(`/api/v1/portal/process-center/${detailRow.value.orderNo}/action`, {
    method: "POST",
    body: { action: "SET_SECURITY_LEVEL", securityLevel: detailRow.value.securityLevel },
  });
  toast("✓ " + r.message);
}

async function runBatch(action) {
  const r = await api("/api/v1/portal/process-center/batch-action", {
    method: "POST",
    body: { orderNos: selectedNos.value, action },
  });
  toast("✓ " + r.message);
  await Promise.all([loadCounts(), loadList()]);
}

function resetAdv() {
  adv.orderNo = ""; adv.processName = ""; adv.applicant = ""; adv.dept = "";
}

function resetDlgForm() {
  dlgForm.name = ""; dlgForm.description = ""; dlgForm.delegateType = "ALL"; dlgForm.enabled = true;
}

async function submitDelegation() {
  if (!dlgForm.name.trim()) { toast("请输入委托名称"); return; }
  const nameMap = { u_chengong: "陈工", u_lina: "李娜", u_wangqiang: "王强" };
  const r = await api("/api/v1/portal/process-center/delegations", {
    method: "POST",
    body: { ...dlgForm, delegateeName: nameMap[dlgForm.delegateeId] || "陈工" },
  });
  showDelegationModal.value = false;
  resetDlgForm();
  toast("✓ " + r.message);
  await Promise.all([loadCounts(), loadList()]);
}

async function toggleDelegation(id) {
  const r = await api(`/api/v1/portal/process-center/delegations/${id}/toggle`, { method: "POST" });
  toast(r.message);
  await loadList();
}

async function deleteDelegation(id) {
  const r = await api(`/api/v1/portal/process-center/delegations/${id}`, { method: "DELETE" });
  toast(r.message);
  await Promise.all([loadCounts(), loadList()]);
}

async function openUserCard(uid, fallbackName) {
  try {
    userCard.value = await api(`/api/v1/portal/users/${uid}/card`);
  } catch {
    userCard.value = { name: fallbackName, orgName: "信息技术中心", account: uid, email: `${uid}@corp.internal`, signature: "只读名片" };
  }
}

async function loadTransferCandidates() {
  try {
    const r = await api("/api/v1/portal/process-center/transfer-candidates");
    transferCandidates.value = r.items || [];
  } catch {
    transferCandidates.value = [];
  }
}

async function openTransferModal(orderNos, isBatch = false, excludeApplicantId = "") {
  if (!transferCandidates.value.length) await loadTransferCandidates();
  transferModal.orderNos = [...orderNos];
  transferModal.isBatch = isBatch;
  transferModal.excludeApplicantId = excludeApplicantId || "";
  transferModal.comment = actionComment.value || "";
  const first = transferCandidatesFiltered.value[0];
  transferModal.targetUserId = first ? first.userId : "";
  transferModal.open = true;
}

async function confirmTransfer() {
  const picked = transferCandidates.value.find((u) => u.userId === transferModal.targetUserId);
  if (!picked) { toast("请选择目标审批人"); return; }
  try {
    if (transferModal.isBatch || transferModal.orderNos.length > 1) {
      const r = await api("/api/v1/portal/process-center/batch-action", {
        method: "POST",
        body: {
          orderNos: transferModal.orderNos,
          action: "TRANSFER",
          targetUserId: picked.userId,
          targetUserName: picked.name,
          comment: transferModal.comment,
        },
      });
      toast("✓ " + r.message);
    } else {
      const r = await api(`/api/v1/portal/process-center/${transferModal.orderNos[0]}/action`, {
        method: "POST",
        body: {
          action: "TRANSFER",
          targetUserId: picked.userId,
          targetUserName: picked.name,
          comment: transferModal.comment,
        },
      });
      toast("✓ " + r.message);
    }
    transferModal.open = false;
    detailRow.value = null;
    await Promise.all([loadCounts(), loadList()]);
  } catch (e) {
    toast(e.message);
  }
}

const probingOrder = ref(false);

async function runOrderProbe() {
  if (!detailRow.value?.orderNo) return;
  probingOrder.value = true;
  try {
    const r = await api(`/api/v1/console/orders/${detailRow.value.orderNo}/verify`, { method: "POST" });
    detailRow.value = { ...detailRow.value, probeReport: r.probeReport };
    toast("✓ " + (r.message || "4 步网关连通性探测全部通过"));
    await loadList();
  } catch (e) {
    toast(e.message);
  } finally {
    probingOrder.value = false;
  }
}

onMounted(async () => {
  const qTab = typeof route.query.tab === "string" ? route.query.tab.trim().toLowerCase() : "";
  if (["todo", "cc", "done", "initiated", "delegation"].includes(qTab)) {
    activeTab.value = qTab;
  }
  await Promise.all([loadCounts(), loadList(), loadTransferCandidates(), loadImPref()]);
  const qOrderNo = typeof route.query.orderNo === "string" ? route.query.orderNo.trim() : "";
  if (qOrderNo) {
    let matched = rows.value.find((r) => r.orderNo === qOrderNo);
    if (!matched) {
      try {
        const res = await api(`/api/v1/portal/process-center/order/${encodeURIComponent(qOrderNo)}`);
        if (res?.order) matched = res.order;
      } catch {}
    }
    if (matched) {
      await openDetail(matched);
    }
  }
});

onBeforeUnmount(() => {
  destroyBpmnViewer();
});
</script>

<style scoped>
.pc-shell { display:flex; gap:16px; padding:16px 20px; background:#f5f7fb; min-height:calc(100vh - 56px); align-items:stretch; }
.pc-sidebar { background:#fff; border-radius:12px; border:1px solid #e5e7eb; padding:16px 12px; display:flex; flex-direction:column; justify-content:space-between; flex-shrink:0; transition:width 0.2s; }
.pc-new-btn { width:100%; padding:10px; border-radius:8px; border:none; background:#eff4ff; color:#3370ff; font-weight:700; font-size:13px; cursor:pointer; margin-bottom:14px; }
.pc-new-btn.active, .pc-new-btn:hover { background:#3370ff; color:#fff; }
.pc-menu { display:flex; flex-direction:column; gap:5px; }
.pc-menu-item { display:flex; align-items:center; justify-content:space-between; padding:10px; border-radius:8px; border:none; background:transparent; cursor:pointer; font-size:13px; color:#374151; font-weight:500; }
.pc-menu-item:hover { background:#f8fafc; }
.pc-menu-item.active { background:#f0f5ff; color:#1d4ed8; font-weight:700; }
.pc-icon-dot { width:26px; height:26px; border-radius:8px; display:inline-flex; align-items:center; justify-content:center; flex-shrink:0; }
.pc-red-badge { background:#f43f5e; color:#fff; font-size:10px; font-weight:700; padding:1px 7px; border-radius:999px; }
.pc-collapse-btn { border:none; border-top:1px solid #f3f4f6; background:transparent; padding-top:12px; color:#6b7280; font-size:12px; cursor:pointer; display:flex; align-items:center; gap:8px; }
.pc-main { flex:1; min-width:0; background:#fff; border-radius:12px; border:1px solid #e5e7eb; padding:18px 20px; display:flex; flex-direction:column; }
.pc-toolbar { display:flex; justify-content:space-between; align-items:center; gap:10px; flex-wrap:wrap; margin-bottom:14px; }
.pc-row { cursor:pointer; transition:background 0.12s; }
.pc-row:hover { background:#f5f8ff; }
.pc-unread-dot { width:7px; height:7px; border-radius:50%; background:#3370ff; flex-shrink:0; display:inline-block; }
.pc-user-pill { display:inline-flex; align-items:center; gap:6px; background:#f3f4f6; padding:3px 10px 3px 4px; border-radius:999px; font-size:12px; color:#374151; }
.pc-av { width:20px; height:20px; border-radius:50%; background:#dbeafe; color:#1d4ed8; font-size:10px; font-weight:700; display:inline-flex; align-items:center; justify-content:center; flex-shrink:0; }
.pc-assignee-cell { display:flex; align-items:center; gap:8px; }
.pc-hover-ops { display:none; gap:8px; }
.pc-row:hover .pc-hover-ops { display:inline-flex; }
.pc-row:hover .pc-assignee-cell .pc-user-pill { display:none; }
.pc-pager { display:flex; justify-content:space-between; align-items:center; padding-top:12px; margin-top:12px; border-top:1px solid #f3f4f6; font-size:12px; color:#6b7280; }
.pc-matter-card { border:1px solid #e5e7eb; border-radius:8px; padding:14px; display:flex; justify-content:space-between; align-items:center; cursor:pointer; transition:all 0.15s; }
.pc-matter-card:hover { border-color:#3370ff; background:#f8faff; }
.pc-matter-ic { width:28px; height:28px; border-radius:6px; display:inline-flex; align-items:center; justify-content:center; font-size:12px; font-weight:700; flex-shrink:0; }

/* P06-C Form Detail Modal */
.pc-form-modal { background:#fff; width:92vw; max-width:1280px; height:86vh; border-radius:12px; overflow:hidden; display:flex; flex-direction:column; box-shadow:0 20px 60px rgba(15,23,42,0.22); }
.pc-form-modal.fullscreen { width:100vw; max-width:100vw; height:100vh; border-radius:0; }
.pc-form-head { padding:12px 20px; background:linear-gradient(90deg,#e8f0fe,#f0f7ff); border-bottom:1px solid #e5e7eb; display:flex; justify-content:space-between; align-items:center; gap:12px; }
.pc-form-body { flex:1; display:flex; min-height:0; overflow:hidden; }
.pc-form-left { flex:1; padding:20px 26px; overflow-y:auto; }
.pc-form-right { width:330px; flex-shrink:0; background:#fafbfc; border-left:1px solid #e5e7eb; padding:16px; display:flex; flex-direction:column; justify-content:space-between; overflow-y:auto; transition:width 0.2s; }
.pc-form-right.wide { width:540px; }
.pc-bpmn-canvas { flex:1; min-height:380px; background:#fff; border:1px solid #e5e7eb; border-radius:8px; overflow:hidden; position:relative; }
.pc-bpmn-canvas :deep(.bjs-powered-by) { display:none; }
.pc-seal { width:62px; height:62px; border-radius:50%; display:flex; align-items:center; justify-content:center; font-size:13px; font-weight:700; transform:rotate(-14deg); }
.pc-seal.pending { background:#fffbeb; border:2px solid #f59e0b; color:#d97706; }
.pc-seal.approved { background:#ecfdf5; border:2px solid #10b981; color:#047857; }
.pc-seal.rejected { background:#fef2f2; border:2px solid #ef4444; color:#dc2626; }
.pc-sec-title { font-size:14px; font-weight:700; color:#1d4ed8; margin-bottom:8px; }
.pc-kv-table { width:100%; table-layout:fixed; border-collapse:collapse; font-size:12.5px; border:1px solid #e5e7eb; }
.pc-kv-table th { width:130px; background:#f8fafc; color:#4b5563; font-weight:600; text-align:left; padding:10px 12px; border:1px solid #e5e7eb; }
.pc-kv-table td { padding:10px 12px; color:#111827; border:1px solid #e5e7eb; background:#fff; word-break:break-all; }

/* Vertical Timeline Stepper */
.pc-timeline { display:flex; flex-direction:column; }
.pc-tl-row { display:flex; gap:10px; align-items:stretch; }
.pc-tl-rail { width:18px; display:flex; flex-direction:column; align-items:center; padding-top:10px; flex-shrink:0; }
.pc-tl-ring { width:16px; height:16px; border-radius:50%; display:flex; align-items:center; justify-content:center; flex-shrink:0; }
.pc-tl-core { width:8px; height:8px; border-radius:50%; display:block; }
.pc-tl-ring.blue { background:#dbeafe; } .pc-tl-ring.blue .pc-tl-core { background:#3370ff; }
.pc-tl-ring.green { background:#d1fae5; } .pc-tl-ring.green .pc-tl-core { background:#10b981; }
.pc-tl-ring.red { background:#fee2e2; } .pc-tl-ring.red .pc-tl-core { background:#ef4444; }
.pc-tl-ring.gray { background:#e5e7eb; } .pc-tl-ring.gray .pc-tl-core { background:#9ca3af; }
.pc-tl-line { width:2px; flex:1; min-height:24px; margin-top:2px; }
.pc-tl-line.blue { background:#bfdbfe; }
.pc-tl-line.green { background:#a7f3d0; }
.pc-tl-line.gray { background:#e5e7eb; }
.pc-tl-card { flex:1; background:#fff; border:1px solid #e5e7eb; border-radius:8px; padding:10px 12px; margin-bottom:12px; }
.pc-tl-comment { font-size:11.5px; color:#4b5563; line-height:1.55; word-break:break-word; }
.pc-tl-comment :deep(ul), .pc-tl-comment :deep(ol) { padding-left:16px; margin:4px 0; }
</style>
