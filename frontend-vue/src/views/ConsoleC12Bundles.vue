<template>
  <ConsoleShell>
    <!-- ==================== VIEW 1: 岗位能力包列表主屏 ==================== -->
    <template v-if="viewMode === 'list'">
      <div class="page-head" style="display:flex;justify-content:space-between;align-items:flex-start;gap:14px;flex-wrap:wrap;margin-bottom:18px">
        <div>
          <h1 style="font-size:21px;font-weight:700;margin:0 0 4px">vMCP 能力包（虚拟聚合 MCP）</h1>
          <p style="font-size:13px;color:#64748b;margin:0">
            将分散在原生 MCP、存量 API 代理与 CLI 封装中的精选工具按岗位打包为单一网关入口（1 条 URL），支持工具裁剪、动态发现与全员热更新。
          </p>
        </div>
        <div style="display:flex;gap:10px;align-items:center">
          <button v-if="items.length" class="btn btn-outline" @click="openPreview(items[0])">👁 按员工视角预览</button>
          <button class="btn btn-primary" @click="openCreate">+ 新建 vMCP 能力包</button>
        </div>
      </div>

      <!-- 4 KPI Cards -->
      <div style="display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:14px;margin-bottom:16px">
        <div class="card" style="padding:14px 18px">
          <div style="font-size:12px;color:#64748b;font-weight:500">已发布 vMCP 能力包</div>
          <div style="font-size:26px;font-weight:800;color:#1677ff;margin:4px 0">{{ kpi.publishedCount }}</div>
          <div style="font-size:11.5px;color:#64748b">共 {{ kpi.totalCount }} 个 · 审批中 {{ kpi.pendingCount }} · 草稿 {{ kpi.draftCount }}</div>
        </div>
        <div class="card" style="padding:14px 18px">
          <div style="font-size:12px;color:#64748b;font-weight:500">精选工具 / 底层总工具</div>
          <div style="font-size:26px;font-weight:800;color:#059669;margin:4px 0">{{ kpi.selectedToolCount }} / {{ kpi.underlyingToolCount }}</div>
          <div style="font-size:11.5px;color:#059669">平均裁剪 {{ kpi.compressionPct }}% 冗余工具 · 告别超载</div>
        </div>
        <div class="card" style="padding:14px 18px">
          <div style="font-size:12px;color:#64748b;font-weight:500">已开启「动态工具发现」</div>
          <div style="font-size:26px;font-weight:800;color:#7c3aed;margin:4px 0">{{ kpi.dynamicSearchCount }} 个包</div>
          <div style="font-size:11.5px;color:#64748b">客户端仅占 2 个元工具位 · 省 65%+ Token</div>
        </div>
        <div class="card" style="padding:14px 18px">
          <div style="font-size:12px;color:#64748b;font-weight:500">已免配置覆盖在职员工</div>
          <div style="font-size:26px;font-weight:800;color:#0891b2;margin:4px 0">{{ kpi.coveredUserCount }} 人</div>
          <div style="font-size:11.5px;color:#64748b">联动组织与离职状态 · 权限自动生效/回收</div>
        </div>
      </div>

      <!-- Filter Bar -->
      <div class="card" style="padding:12px 16px;margin-bottom:14px;display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap">
        <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center">
          <button class="btn btn-sm" :class="statusFilter === 'ALL' && modeFilter === 'ALL' ? 'btn-primary' : 'btn-outline'" @click="statusFilter = 'ALL'; modeFilter = 'ALL'; load()">
            全部能力包 ({{ kpi.totalCount }})
          </button>
          <button class="btn btn-sm" :class="statusFilter === 'PUBLISHED' ? 'btn-primary' : 'btn-outline'" @click="statusFilter = 'PUBLISHED'; modeFilter = 'ALL'; load()">
            已发布运行 ({{ kpi.publishedCount }})
          </button>
          <button class="btn btn-sm" :class="statusFilter === 'PENDING_APPROVAL' ? 'btn-primary' : 'btn-outline'" @click="statusFilter = 'PENDING_APPROVAL'; modeFilter = 'ALL'; load()">
            审批中 ({{ kpi.pendingCount }})
          </button>
          <button class="btn btn-sm" :class="modeFilter === 'DYNAMIC_SEARCH' ? 'btn-primary' : 'btn-outline'" @click="statusFilter = 'ALL'; modeFilter = 'DYNAMIC_SEARCH'; load()">
            ⚡ 动态工具发现 ({{ kpi.dynamicSearchCount }})
          </button>
        </div>
        <div style="display:flex;gap:8px;align-items:center">
          <input v-model="keyword" class="form-input" style="width:240px" placeholder="搜索能力包名称、编码或角色..." @keyup.enter="load" />
          <button class="btn btn-outline btn-sm" @click="load">检索</button>
        </div>
      </div>

      <!-- Table -->
      <div class="card" style="padding:0;overflow:hidden">
        <table class="table">
          <thead>
            <tr>
              <th>能力包名称与聚合入口</th>
              <th>聚合来源与工具裁剪率</th>
              <th>暴露模式（防超载）</th>
              <th>适用角色 / 覆盖人数</th>
              <th>状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="b in pagedItems" :key="b.bundleCode">
              <td>
                <div style="font-weight:700;color:#0f172a;font-size:13.5px">{{ b.name }}</div>
                <div style="font-size:11.5px;color:#1d4ed8;margin-top:2px">
                  <code>{{ b.gatewayPath }}</code>
                </div>
              </td>
              <td>
                <div style="font-size:12.5px;color:#334155;font-weight:500">
                  聚合 {{ b.sourceCount }} 个服务
                  <span v-if="(b.linkedSkillCodes || []).length" style="color:#7c3aed"> · {{ b.linkedSkillCodes.length }} 配套 Skill</span>
                </div>
                <div style="font-size:11.5px;color:#059669;margin-top:2px">
                  精选 {{ b.selectedToolCount }} / {{ b.underlyingToolCount }} 工具（裁剪 {{ b.compressionPct }}%）
                </div>
              </td>
              <td>
                <span class="badge" :class="b.exposureMode === 'DYNAMIC_SEARCH' ? 'badge-violet' : 'badge-blue'">
                  {{ b.exposureMode === 'DYNAMIC_SEARCH' ? '⚡ 动态工具发现' : '标准直接暴露' }}
                </span>
                <div style="font-size:11px;color:#64748b;margin-top:4px">
                  {{ b.exposureMode === 'DYNAMIC_SEARCH' ? '客户端仅占 2 个元工具位' : `直接暴露 ${b.selectedToolCount} 个工具` }}
                  <span v-if="b.highRiskCount > 0" style="color:#dc2626"> · 含 {{ b.highRiskCount }} 高危 HITL</span>
                </div>
              </td>
              <td>
                <div style="font-size:12px;color:#334155">{{ formatRoles(b.targetRoleCodes) }}</div>
                <div style="font-size:11px;color:#64748b;margin-top:2px">覆盖 {{ b.eligibleUserCount }} 名在职员工</div>
              </td>
              <td>
                <span class="badge" :class="statusBadge(b.status)">{{ statusLabel(b.status) }}</span>
              </td>
              <td>
                <div style="display:flex;gap:10px;align-items:center;flex-wrap:wrap">
                  <button class="btn-link" @click="openEdit(b.bundleCode)">编排工具</button>
                  <button class="btn-link" style="color:#7c3aed" @click="openPreview(b)">视角预览</button>
                  <button
                    class="btn-link"
                    :style="{ color: evalBadges[b.bundleCode]?.gateDecision === 'BLOCK' ? '#dc2626' : '#059669', fontWeight: 600 }"
                    @click="goEval('VMCP', b.bundleCode, b.name)"
                  >
                    {{ evalBadges[b.bundleCode]?.latestScore != null ? `评测 ${evalBadges[b.bundleCode].latestScore}` : '去评测' }}
                  </button>
                  <button class="btn-link" @click="copyGatewayUrl(b)">复制地址</button>
                  <button v-if="b.status !== 'PUBLISHED' && b.status !== 'PENDING_APPROVAL'" class="btn-link" style="color:#059669" @click="publishRow(b)">发布</button>
                  <button v-if="b.status === 'PUBLISHED'" class="btn-link" style="color:#dc2626" @click="offlineRow(b)">下架</button>
                  <button v-if="b.status !== 'PUBLISHED'" class="btn-link" style="color:#dc2626" @click="deleteRow(b)">删除</button>
                </div>
              </td>
            </tr>
            <tr v-if="!pagedItems.length">
              <td colspan="6" style="text-align:center;color:#94a3b8;padding:36px">暂无匹配的岗位能力包，点击右上角「+ 新建岗位能力包」开始编排</td>
            </tr>
          </tbody>
        </table>
        <PaginationBar
          :total="items.length"
          :page="page"
          :page-size="pageSize"
          @update:page="page = $event"
          @update:page-size="pageSize = $event; page = 1"
        />
      </div>
    </template>

    <!-- ==================== VIEW 2: 跨服务工具裁剪与动态发现编排工作台 ==================== -->
    <template v-else>
      <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;margin-bottom:16px">
        <div style="display:flex;align-items:center;gap:10px">
          <button class="btn btn-outline btn-sm" @click="viewMode = 'list'">← 返回列表</button>
          <h2 style="font-size:18px;font-weight:700;margin:0">
            {{ isEditing ? `编排能力包：${form.name || form.bundleCode}` : '新建岗位能力包（虚拟聚合 MCP）' }}
          </h2>
          <span v-if="isEditing" class="badge" :class="statusBadge(form.status)">{{ statusLabel(form.status) }} · {{ form.version }}</span>
        </div>
        <div style="display:flex;gap:10px;align-items:center">
          <button class="btn btn-outline" :disabled="saving" @click="saveForm(false)">保存草稿</button>
          <button v-if="isEditing" class="btn btn-outline" style="color:#6d28d9;border-color:#ddd6fe;background:#f5f3ff" @click="openPreview({ bundleCode: form.bundleCode, name: form.name })">
            👁 按员工视角预览
          </button>
          <button class="btn btn-primary" :disabled="saving" @click="saveForm(true)">
            {{ hasWriteOrHighRiskSelected ? '提交 BPMN 审批并热更新' : '保存并发布（全员热更新）' }}
          </button>
        </div>
      </div>

      <div style="display:grid;grid-template-columns:420px minmax(0,1fr);gap:18px;align-items:start">
        <!-- Left Panel: Basic Info + Roles + Exposure Strategy -->
        <div class="card" style="display:flex;flex-direction:column;gap:14px">
          <h3 style="font-size:14.5px;margin:0">1. 基础信息与统一聚合入口</h3>
          <div class="form-group" style="margin:0">
            <label class="form-label">* 能力包名称</label>
            <input v-model="form.name" class="form-input" placeholder="例如：研发工程师全栈包 / 政企客服坐席标配包" />
          </div>
          <div class="form-group" style="margin:0">
            <label class="form-label">* 能力包编码（生成唯一聚合 URL）</label>
            <input v-model="form.bundleCode" class="form-input" :disabled="isEditing" placeholder="例如：vmcp-dev-fullstack（小写字母/数字/连字符）" />
            <div style="font-size:11.5px;color:#1d4ed8;margin-top:4px;background:#f8fafc;padding:6px 10px;border-radius:6px;border:1px solid #e2e8f0">
              聚合地址：<code>/mcp/bundle/{{ form.bundleCode || 'vmcp-custom' }}</code>
            </div>
          </div>
          <div class="form-group" style="margin:0">
            <label class="form-label">业务说明（面向普通员工展示）</label>
            <textarea v-model="form.description" class="form-textarea" rows="2" placeholder="用通俗语言描述该岗位能力包能让 AI 做什么..."></textarea>
          </div>

          <h3 style="font-size:14.5px;margin:4px 0 0">2. 适用岗位角色（联动 IAM 离职自动吊销）</h3>
          <div style="display:flex;flex-wrap:wrap;gap:8px">
            <label v-for="r in sourceCatalog.roles" :key="r.roleCode"
                   style="display:inline-flex;align-items:center;gap:6px;padding:5px 10px;border-radius:8px;border:1px solid #e2e8f0;font-size:12px;cursor:pointer"
                   :style="{ background: form.targetRoleCodes.includes(r.roleCode) ? '#eff6ff' : '#fff', borderColor: form.targetRoleCodes.includes(r.roleCode) ? '#3b82f6' : '#e2e8f0' }">
              <input type="checkbox" :value="r.roleCode" v-model="form.targetRoleCodes" />
              <span>{{ r.roleName }}</span>
            </label>
          </div>
          <div style="font-size:11px;color:#64748b">不勾选任何角色时，默认向全员在职员工开放。</div>

          <h3 style="font-size:14.5px;margin:4px 0 0">3. 工具暴露策略（防客户端超载）</h3>
          <div style="display:flex;flex-direction:column;gap:10px">
            <label style="padding:12px;border-radius:10px;border:1.5px solid;cursor:pointer;display:block"
                   :style="{ borderColor: form.exposureMode === 'DIRECT' ? '#1677ff' : '#e2e8f0', background: form.exposureMode === 'DIRECT' ? '#eff6ff' : '#fff' }">
              <div style="display:flex;align-items:center;gap:8px;font-weight:700;font-size:13px">
                <input type="radio" value="DIRECT" v-model="form.exposureMode" />
                <span>标准直接暴露（适合 ≤ 25 个精选工具）</span>
              </div>
              <div style="font-size:11.5px;color:#64748b;margin-top:4px;padding-left:22px">
                客户端 <code>tools/list</code> 直接返回右侧勾选的全部精选工具 Schema。
              </div>
            </label>
            <label style="padding:12px;border-radius:10px;border:1.5px solid;cursor:pointer;display:block"
                   :style="{ borderColor: form.exposureMode === 'DYNAMIC_SEARCH' ? '#7c3aed' : '#e2e8f0', background: form.exposureMode === 'DYNAMIC_SEARCH' ? '#f5f3ff' : '#fff' }">
              <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;font-weight:700;font-size:13px;color:#5b21b6">
                <span style="display:inline-flex;align-items:center;gap:8px">
                  <input type="radio" value="DYNAMIC_SEARCH" v-model="form.exposureMode" />
                  <span>⚡ 动态工具发现（Tool Search）</span>
                </span>
                <span class="badge badge-violet">省 65% Token</span>
              </div>
              <div style="font-size:11.5px;color:#5b21b6;margin-top:4px;padding-left:22px;line-height:1.5">
                仅向 WorkBuddy/Cursor 暴露 <code>intellihub_search_tools</code> 与 <code>intellihub_call_tool</code> 2 个元工具，并在描述中动态写入已聚合系统摘要，彻底告别「超 80 工具警告」。
              </div>
            </label>
          </div>

          <label style="display:flex;align-items:center;justify-content:space-between;padding:10px 12px;border-radius:8px;background:#f8fafc;border:1px solid #e2e8f0;font-size:12px;cursor:pointer">
            <span>跨服务同名工具自动加域前缀（如 <code>order__query</code>）</span>
            <input type="checkbox" v-model="form.namePrefixEnabled" />
          </label>
        </div>

        <!-- Right Panel: Cross-Service Tool Picker -->
        <div class="card" style="display:flex;flex-direction:column;gap:14px">
          <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px">
            <h3 style="font-size:14.5px;margin:0">4. 跨服务工具精选裁剪（原生 MCP / API 代理 / CLI 封装混排）</h3>
            <input v-model="sourceSearch" class="form-input" style="width:220px" placeholder="筛选来源服务或工具名..." />
          </div>

          <!-- Live Compression & >25 Auto-Recommendation Banner -->
          <div style="padding:10px 14px;border-radius:10px;background:#ecfdf5;border:1px solid #a7f3d0;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;font-size:12.5px;color:#065f46">
            <span>
              ✓ 已精选 <strong>{{ selectedToolsCount }}</strong> / {{ totalAvailableToolsCount }} 个工具
              （裁剪 <strong>{{ editorCompressionPct }}%</strong> 冗余工具） · 客户端实际占用：
              <strong>{{ form.exposureMode === 'DYNAMIC_SEARCH' ? '2 个元工具位' : `${selectedToolsCount} 个工具位` }}</strong>
            </span>
            <span v-if="hasWriteOrHighRiskSelected" class="badge badge-amber">含写操作/高危 · 发布触发 BPMN 审批</span>
            <span v-else class="badge badge-green">纯只读安全包 · 支持管理员直发</span>
          </div>

          <div v-if="selectedToolsCount > 25 && form.exposureMode === 'DIRECT'"
               style="padding:10px 14px;border-radius:10px;background:#fffbeb;border:1px solid #fde68a;display:flex;justify-content:space-between;align-items:center;gap:10px;font-size:12.5px;color:#92400e">
            <span>⚠ 当前已勾选超过 25 个工具，建议开启「⚡ 动态工具发现（Tool Search）」避免客户端上下文膨胀与 Token 浪费。</span>
            <button class="btn btn-sm btn-primary" style="background:#7c3aed" @click="form.exposureMode = 'DYNAMIC_SEARCH'">一键切换动态发现</button>
          </div>

          <!-- Source Groups -->
          <div style="display:flex;flex-direction:column;gap:12px;max-height:480px;overflow-y:auto;padding-right:4px">
            <div v-for="src in filteredSources" :key="src.mcpCode"
                 style="padding:12px 14px;border-radius:10px;background:#f8fafc;border:1px solid #e2e8f0">
              <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;gap:8px">
                <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
                  <strong style="font-size:13.5px">{{ src.nameCn }}</strong>
                  <span class="badge" :class="srcTypeBadge(src.sourceType)">{{ srcTypeLabel(src.sourceType) }}</span>
                  <code style="font-size:11px;color:#64748b">{{ src.domainPrefix }}__*</code>
                </div>
                <span style="font-size:12px;color:#1677ff;font-weight:600">
                  已选 {{ countSelectedInSource(src.mcpCode) }} / {{ (src.tools || []).length }}
                </span>
              </div>

              <div style="display:flex;flex-direction:column;gap:6px">
                <div v-for="t in src.tools || []" :key="src.mcpCode + '::' + t.name"
                     style="display:flex;justify-content:space-between;align-items:center;gap:10px;padding:8px 10px;border-radius:8px;border:1px solid"
                     :style="{
                       background: t.locked ? '#fef2f2' : '#fff',
                       borderColor: isToolSelected(src.mcpCode, t.name) ? '#93c5fd' : '#e2e8f0',
                       opacity: t.locked ? 0.85 : 1
                     }">
                  <label style="display:flex;align-items:center;gap:8px;flex:1;min-width:0;cursor:pointer">
                    <input type="checkbox" :disabled="t.locked" :checked="isToolSelected(src.mcpCode, t.name)"
                           @change="toggleTool(src, t, $event.target.checked)" />
                    <span style="font-weight:600;font-size:12.5px;white-space:nowrap">
                      {{ form.namePrefixEnabled ? `${src.domainPrefix}__${t.name}` : t.name }}
                    </span>
                    <span style="font-size:12px;color:#64748b;overflow:hidden;text-overflow:ellipsis;white-space:nowrap">{{ t.description }}</span>
                  </label>
                  <span class="badge" :class="riskBadge(t.riskLevel)">{{ riskLabel(t.riskLevel) }}</span>
                </div>
              </div>
            </div>
          </div>

          <!-- Accompanying Skills -->
          <div style="padding:12px 14px;border-radius:10px;background:#faf5ff;border:1px solid #e9d5ff">
            <div style="font-size:12.5px;font-weight:700;color:#6b21a8;margin-bottom:8px">🧩 随包联动推荐 Skill（员工接入能力包时可一键同步）</div>
            <div style="display:flex;flex-wrap:wrap;gap:8px">
              <label v-for="sk in sourceCatalog.skills" :key="sk.skillCode"
                     style="display:inline-flex;align-items:center;gap:6px;padding:5px 10px;border-radius:8px;background:#fff;border:1px solid #e9d5ff;font-size:12px;cursor:pointer">
                <input type="checkbox" :value="sk.skillCode" v-model="form.linkedSkillCodes" />
                <span>{{ sk.nameCn }} (<code>{{ sk.slug }}</code>)</span>
              </label>
              <span v-if="!sourceCatalog.skills.length" style="font-size:12px;color:#94a3b8">暂无已发布 Skill</span>
            </div>
          </div>
        </div>
      </div>
    </template>

    <!-- ==================== MODAL: 按员工视角预览 (Preview as User) + 安全策略拓扑 ==================== -->
    <div v-if="previewOpen" class="backdrop" @click.self="previewOpen = false">
      <div class="modal" style="max-width:1120px;width:95vw;max-height:90vh;overflow-y:auto;padding:0">
        <div style="padding:16px 22px;border-bottom:1px solid #e2e8f0;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px">
          <div style="display:flex;align-items:center;gap:10px">
            <strong style="font-size:16px">👁 按员工视角预览（Preview as User）— {{ previewBundle?.name }}</strong>
            <span class="badge badge-violet">{{ previewData?.exposureMode === 'DYNAMIC_SEARCH' ? '⚡ 动态发现模式' : '标准直接暴露' }}</span>
          </div>
          <div style="display:flex;align-items:center;gap:10px">
            <select v-model="previewUserId" class="form-select" style="width:260px" @change="runPreview">
              <option v-for="u in sourceCatalog.users" :key="u.userId" :value="u.userId">
                {{ u.name }}（{{ u.orgName || '未分组' }} · {{ u.status === 'ACTIVE' ? '在职' : u.status }}）
              </option>
            </select>
            <button class="btn btn-outline btn-sm" @click="previewOpen = false">关闭</button>
          </div>
        </div>

        <div v-if="previewData" style="padding:20px 22px;background:#f8fafc;display:grid;grid-template-columns:1fr 1.12fr;gap:18px">
          <!-- Left: Client tools/list preview & blocked list -->
          <div class="card" style="display:flex;flex-direction:column;gap:12px">
            <div style="display:flex;justify-content:space-between;align-items:center">
              <strong style="font-size:14px">客户端实际接收的 tools/list 结果</strong>
              <span class="badge" :class="previewData.eligible ? 'badge-green' : 'badge-red'">
                {{ previewData.eligible ? `✓ 允许接入 · 占 ${previewData.clientToolCount} 工具位` : '🚫 拒绝接入' }}
              </span>
            </div>

            <div v-if="!previewData.eligible" style="padding:12px;border-radius:8px;background:#fef2f2;border:1px solid #fecaca;color:#991b1b;font-size:12.5px">
              <strong>权限拦截：</strong>{{ previewData.denyReason }}
            </div>

            <template v-else>
              <div style="padding:10px 12px;border-radius:8px;background:#ecfdf5;border:1px solid #a7f3d0;font-size:12px;color:#065f46">
                ✓ {{ previewData.user?.name }} 在 WorkBuddy / Cursor 中仅加载 <strong>{{ previewData.clientToolCount }}</strong> 个工具
                （底层可用 {{ previewData.underlyingEnabledCount }} 个精选工具，远低于 80 工具警告红线）
              </div>
              <div style="display:flex;flex-direction:column;gap:8px;max-height:220px;overflow-y:auto">
                <div v-for="t in previewData.clientExposedTools" :key="t.name"
                     style="padding:10px 12px;border-radius:8px;background:#faf5ff;border:1px solid #e9d5ff">
                  <div style="font-weight:700;font-size:12.5px;color:#5b21b6"><code>{{ t.name }}</code></div>
                  <div style="font-size:11.5px;color:#475569;margin-top:3px;line-height:1.5">{{ t.description }}</div>
                </div>
              </div>
            </template>

            <div style="font-size:12.5px;font-weight:700;color:#334155;margin-top:4px">已裁剪 / 隐藏的高危与冗余工具（员工不可见）</div>
            <div style="display:flex;flex-direction:column;gap:6px;max-height:150px;overflow-y:auto">
              <div v-for="b in previewData.blockedOrHiddenTools" :key="b.toolName"
                   style="display:flex;justify-content:space-between;align-items:center;padding:8px 10px;border-radius:8px;background:#fef2f2;border:1px solid #fecaca;font-size:12px">
                <div>
                  <strong style="color:#991b1b">🚫 {{ b.toolName }}</strong>
                  <div style="font-size:11px;color:#7f1d1d">{{ b.reason }}</div>
                </div>
                <span class="badge badge-red">已隐藏</span>
              </div>
              <div v-if="!previewData.blockedOrHiddenTools.length" style="font-size:12px;color:#64748b">当前包内来源服务无额外隐藏工具。</div>
            </div>
          </div>

          <!-- Right: Visual Policy Topology & Simulation Trace -->
          <div class="card" style="display:flex;flex-direction:column;gap:14px">
            <div style="display:flex;justify-content:space-between;align-items:center">
              <strong style="font-size:14px">安全策略与流量路由可视化拓扑（Visualization）</strong>
              <span class="badge badge-green">零信任全链路审计</span>
            </div>

            <div style="padding:16px;border-radius:10px;background:#f8fafc;border:1px solid #cbd5e1;display:grid;grid-template-columns:1fr auto 1.2fr auto 1.2fr;gap:8px;align-items:center">
              <!-- Node 1: Client -->
              <div style="padding:10px;border-radius:9px;background:#fff;border:1.5px solid #93c5fd;font-size:11.5px">
                <span class="badge badge-blue" style="margin-bottom:6px">员工接入端</span>
                <div style="font-weight:700;color:#0f172a">💻 WorkBuddy / Cursor</div>
                <div style="color:#475569;margin-top:4px">{{ previewData.user?.name }}</div>
                <div style="color:#059669;margin-top:2px">• 仅配 1 条聚合 URL</div>
                <div style="color:#6d28d9">• 占 {{ previewData.clientToolCount }} 工具位</div>
              </div>
              <div style="font-weight:800;color:#3b82f6;font-size:16px">→</div>
              <!-- Node 2: vMCP Gateway -->
              <div style="padding:10px;border-radius:9px;background:#eff6ff;border:2px solid #1677ff;font-size:11px">
                <span class="badge badge-blue" style="background:#1677ff;color:#fff;margin-bottom:6px">智枢聚合网关</span>
                <div style="font-weight:700;color:#1e3a8a;word-break:break-all">{{ previewData.topology?.gatewayPath }}</div>
                <div v-for="g in previewData.topology?.guards || []" :key="g" style="color:#065f46;margin-top:3px">✓ {{ g }}</div>
              </div>
              <div style="font-weight:800;color:#3b82f6;font-size:16px">→</div>
              <!-- Node 3: Backends -->
              <div style="display:flex;flex-direction:column;gap:8px">
                <div v-for="bk in previewData.topology?.backends || []" :key="bk.mcpCode"
                     style="padding:8px 10px;border-radius:8px;background:#fff;border:1px solid #cbd5e1;font-size:11px">
                  <div style="font-weight:700;color:#0f172a">{{ bk.name }}</div>
                  <div style="color:#64748b;margin-top:2px">{{ srcTypeLabel(bk.sourceType) }} · {{ bk.selectedCount }}/{{ bk.totalCount }} 工具</div>
                </div>
              </div>
            </div>

            <!-- Interactive Query Simulator -->
            <div style="display:flex;gap:8px;align-items:center">
              <input v-model="previewQuery" class="form-input" placeholder="输入自然语言测试动态工具检索，如：查订单 / 合同审查" @keyup.enter="runPreview" />
              <button class="btn btn-primary btn-sm" style="white-space:nowrap" @click="runPreview">🧪 模拟检索验证</button>
            </div>

            <div style="padding:12px 14px;border-radius:10px;background:#0f172a;color:#e2e8f0;font-family:monospace;font-size:12px;line-height:1.7">
              <div style="color:#93c5fd;font-weight:700;margin-bottom:4px">模拟执行轨迹（无副作用 · 只读验证）</div>
              <div v-for="(line, i) in previewData.simulationTrace || []" :key="i"
                   :style="{ color: line.includes('DENY') ? '#fca5a5' : (line.includes('ALLOW') ? '#6ee7b7' : '#e2e8f0') }">
                {{ line }}
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </ConsoleShell>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from "vue";
import { useRouter } from "vue-router";
import ConsoleShell from "../components/ConsoleShell.vue";
import PaginationBar from "../components/PaginationBar.vue";
import { api, toast } from "../api.js";

const router = useRouter();

const viewMode = ref("list");
const isEditing = ref(false);
const saving = ref(false);
const keyword = ref("");
const statusFilter = ref("ALL");
const modeFilter = ref("ALL");
const page = ref(1);
const pageSize = ref(10);

const kpi = ref({
  totalCount: 0, publishedCount: 0, pendingCount: 0, draftCount: 0,
  dynamicSearchCount: 0, selectedToolCount: 0, underlyingToolCount: 0, compressionPct: 0, coveredUserCount: 0,
});
const items = ref([]);
const sourceCatalog = ref({ sources: [], skills: [], roles: [], orgs: [], users: [] });
const sourceSearch = ref("");

const form = reactive({
  bundleCode: "",
  name: "",
  description: "",
  exposureMode: "DIRECT",
  namePrefixEnabled: true,
  targetRoleCodes: [],
  targetOrgIds: [],
  linkedSkillCodes: [],
  status: "DRAFT",
  version: "v1.0.0",
  selectedTools: [],
});

const previewOpen = ref(false);
const previewBundle = ref(null);
const previewUserId = ref("");
const previewQuery = ref("查订单");
const previewData = ref(null);
const evalBadges = ref({});
function goEval(assetType, assetCode, assetName) {
  const b = evalBadges.value[assetCode];
  if (b?.suiteId) router.push({ path: "/console/c16", query: { suiteId: b.suiteId } });
  else router.push({ path: "/console/c16", query: { assetType, assetCode, assetName: assetName || "" } });
}

const pagedItems = computed(() => {
  const start = (page.value - 1) * pageSize.value;
  return items.value.slice(start, start + pageSize.value);
});

const filteredSources = computed(() => {
  const kw = sourceSearch.value.trim().toLowerCase();
  if (!kw) return sourceCatalog.value.sources || [];
  return (sourceCatalog.value.sources || []).filter((s) => {
    if ((s.nameCn || "").toLowerCase().includes(kw) || (s.mcpCode || "").toLowerCase().includes(kw)) return true;
    return (s.tools || []).some((t) => (t.name || "").toLowerCase().includes(kw) || (t.description || "").toLowerCase().includes(kw));
  });
});

const selectedToolsCount = computed(() => form.selectedTools.length);
const totalAvailableToolsCount = computed(() =>
  (sourceCatalog.value.sources || []).reduce((acc, s) => acc + (s.tools || []).length, 0)
);
const editorCompressionPct = computed(() => {
  if (!totalAvailableToolsCount.value) return 0;
  return Math.max(0, Math.min(99, Math.round((1 - selectedToolsCount.value / totalAvailableToolsCount.value) * 100)));
});
const hasWriteOrHighRiskSelected = computed(() =>
  form.selectedTools.some((t) => t.riskLevel === "WRITE" || t.riskLevel === "HIGH_RISK")
);

function isToolSelected(mcpCode, toolName) {
  return form.selectedTools.some((t) => t.sourceMcpCode === mcpCode && t.originalToolName === toolName);
}

function countSelectedInSource(mcpCode) {
  return form.selectedTools.filter((t) => t.sourceMcpCode === mcpCode).length;
}

function toggleTool(src, t, checked) {
  if (checked) {
    if (!isToolSelected(src.mcpCode, t.name)) {
      form.selectedTools.push({
        sourceMcpCode: src.mcpCode,
        sourceMcpName: src.nameCn,
        sourceType: src.sourceType || "NATIVE",
        domainPrefix: src.domainPrefix,
        originalToolName: t.name,
        toolDescription: t.description || "",
        inputSchema: t.inputSchema || { type: "object", properties: {} },
        riskLevel: t.riskLevel || "READ_ONLY",
        enabled: true,
      });
    }
  } else {
    form.selectedTools = form.selectedTools.filter((x) => !(x.sourceMcpCode === src.mcpCode && x.originalToolName === t.name));
  }
}

async function load() {
  const q = new URLSearchParams();
  if (keyword.value.trim()) q.set("keyword", keyword.value.trim());
  if (statusFilter.value !== "ALL") q.set("status", statusFilter.value);
  if (modeFilter.value !== "ALL") q.set("exposureMode", modeFilter.value);
  const [listRes, srcRes, eRes] = await Promise.all([
    api(`/api/v1/console/bundles?${q.toString()}`),
    api("/api/v1/console/bundles/sources"),
    api("/api/v1/eval/asset-badges?assetType=VMCP").catch(() => ({ items: {} })),
  ]);
  kpi.value = listRes.kpi || kpi.value;
  items.value = listRes.items || [];
  sourceCatalog.value = srcRes || sourceCatalog.value;
  evalBadges.value = eRes.items || {};
  if (!previewUserId.value && sourceCatalog.value.users?.length) {
    const wq = sourceCatalog.value.users.find((u) => u.userId === "u_wangqiang");
    previewUserId.value = wq ? wq.userId : sourceCatalog.value.users[0].userId;
  }
}

function openCreate() {
  isEditing.value = false;
  Object.assign(form, {
    bundleCode: "", name: "", description: "", exposureMode: "DIRECT",
    namePrefixEnabled: true, targetRoleCodes: ["CONSUMER"], targetOrgIds: [],
    linkedSkillCodes: [], status: "DRAFT", version: "v1.0.0", selectedTools: [],
  });
  viewMode.value = "editor";
}

async function openEdit(code) {
  const detail = await api(`/api/v1/console/bundles/${code}`);
  isEditing.value = true;
  Object.assign(form, {
    bundleCode: detail.bundleCode,
    name: detail.name,
    description: detail.description || "",
    exposureMode: detail.exposureMode || "DIRECT",
    namePrefixEnabled: detail.namePrefixEnabled !== false,
    targetRoleCodes: [...(detail.targetRoleCodes || [])],
    targetOrgIds: [...(detail.targetOrgIds || [])],
    linkedSkillCodes: [...(detail.linkedSkillCodes || [])],
    status: detail.status || "DRAFT",
    version: detail.version || "v1.0.0",
    selectedTools: (detail.tools || []).map((t) => ({
      sourceMcpCode: t.sourceMcpCode,
      sourceMcpName: t.sourceMcpName,
      sourceType: t.sourceType,
      domainPrefix: t.domainPrefix,
      originalToolName: t.originalToolName,
      toolDescription: t.toolDescription,
      inputSchemaJson: t.inputSchemaJson,
      riskLevel: t.riskLevel,
      enabled: t.enabled !== false,
    })),
  });
  viewMode.value = "editor";
}

async function saveForm(andPublish) {
  if (!form.name.trim()) return toast("请填写岗位能力包名称");
  saving.value = true;
  try {
    const payload = {
      bundleCode: form.bundleCode,
      name: form.name,
      description: form.description,
      exposureMode: form.exposureMode,
      namePrefixEnabled: form.namePrefixEnabled,
      targetRoleCodes: form.targetRoleCodes,
      targetOrgIds: form.targetOrgIds,
      linkedSkillCodes: form.linkedSkillCodes,
      version: form.version,
      tools: form.selectedTools,
    };
    const saved = isEditing.value
      ? await api(`/api/v1/console/bundles/${form.bundleCode}`, { method: "PUT", body: payload })
      : await api("/api/v1/console/bundles", { method: "POST", body: payload });
    form.bundleCode = saved.bundleCode;
    isEditing.value = true;
    if (andPublish) {
      const pubRes = await api(`/api/v1/console/bundles/${saved.bundleCode}/publish`, { method: "POST", body: {} });
      toast(pubRes.message || "✓ 发布成功");
      viewMode.value = "list";
    } else {
      toast("✓ 岗位能力包草稿已保存");
    }
    await load();
  } catch (e) {
    toast(e.message || "保存失败");
  } finally {
    saving.value = false;
  }
}

async function publishRow(b) {
  try {
    const res = await api(`/api/v1/console/bundles/${b.bundleCode}/publish`, { method: "POST", body: {} });
    toast(res.message || "✓ 发布操作成功");
    await load();
  } catch (e) {
    toast(e.message);
  }
}

async function offlineRow(b) {
  await api(`/api/v1/console/bundles/${b.bundleCode}/offline`, { method: "POST" });
  toast(`已下架岗位能力包「${b.name}」`);
  await load();
}

async function deleteRow(b) {
  await api(`/api/v1/console/bundles/${b.bundleCode}`, { method: "DELETE" });
  toast(`已删除岗位能力包「${b.name}」`);
  await load();
}

function copyGatewayUrl(b) {
  const full = `${window.location.origin}/mcp/bundle/${b.bundleCode}`;
  navigator.clipboard?.writeText(full);
  toast(`✓ 已复制聚合网关地址：${full}`);
}

async function openPreview(b) {
  previewBundle.value = b;
  previewOpen.value = true;
  await runPreview();
}

async function runPreview() {
  if (!previewBundle.value?.bundleCode) return;
  previewData.value = await api(`/api/v1/console/bundles/${previewBundle.value.bundleCode}/preview`, {
    method: "POST",
    body: { userId: previewUserId.value, query: previewQuery.value },
  });
}

function formatRoles(codes) {
  if (!codes || !codes.length) return "全员在职员工";
  const map = Object.fromEntries((sourceCatalog.value.roles || []).map((r) => [r.roleCode, r.roleName]));
  return codes.slice(0, 2).map((c) => map[c] || c).join(" · ") + (codes.length > 2 ? ` 等${codes.length}角色` : "");
}

function statusLabel(s) {
  return { PUBLISHED: "已发布", PENDING_APPROVAL: "审批中", DRAFT: "草稿", OFFLINE: "已下架" }[s] || s;
}
function statusBadge(s) {
  return { PUBLISHED: "badge-green", PENDING_APPROVAL: "badge-blue", DRAFT: "badge-gray", OFFLINE: "badge-red" }[s] || "badge-gray";
}
function srcTypeLabel(t) {
  return { NATIVE: "原生 MCP", API_WRAPPER: "存量 API 代理", CLI_WRAPPER: "CLI 封装沙箱" }[t] || t;
}
function srcTypeBadge(t) {
  return { NATIVE: "badge-blue", API_WRAPPER: "badge-green", CLI_WRAPPER: "badge-violet" }[t] || "badge-gray";
}
function riskLabel(r) {
  return { READ_ONLY: "只读", WRITE: "写操作", HIGH_RISK: "高危 · HITL", FORBIDDEN: "红线禁止" }[r] || r;
}
function riskBadge(r) {
  return { READ_ONLY: "badge-green", WRITE: "badge-blue", HIGH_RISK: "badge-red", FORBIDDEN: "badge-red" }[r] || "badge-gray";
}

onMounted(load);
</script>
