<template>
  <div class="wb-page">
    <!-- ==================== Layer 1: Frameless Airy Greeting + ⌘K Command Search ==================== -->
    <section class="wb-hero">
      <h1 class="wb-greeting">{{ greetingText }}，{{ profile.name || '同事' }}</h1>

      <div class="wb-status-strip">
        <template v-if="hasAnyReminder">
          <span class="wb-status-prefix">今天有</span>
          <button
            v-if="stats.todoApprovalCount > 0"
            type="button"
            class="wb-pill pill-red"
            @click="scrollToSection('wb-approvals')"
          >
            {{ stats.todoApprovalCount }} 条待我审批
          </button>
          <button
            v-if="stats.cliUpdateCount > 0"
            type="button"
            class="wb-pill pill-amber"
            @click="jumpCapTab('CLI')"
          >
            {{ stats.cliUpdateCount }} 个本机 CLI 可升级
          </button>
          <button
            v-if="stats.expiringTrialCount > 0"
            type="button"
            class="wb-pill pill-slate"
            @click="jumpCapTab('MCP')"
          >
            {{ stats.expiringTrialCount }} 个试用 24h 内到期
          </button>
        </template>
        <span v-else class="wb-pill pill-green">当前无待处理审批或到期提醒，一切就绪</span>
      </div>

      <!-- ⌘K Global Command & Search Bar -->
      <div class="wb-cmd-wrap" @click.stop>
        <div class="wb-cmd-bar" :class="{ focused: cmdFocused }">
          <span class="wb-cmd-icon" aria-hidden="true">🔍</span>
          <input
            ref="cmdInputRef"
            v-model="cmdQuery"
            type="text"
            class="wb-cmd-input"
            placeholder="搜索我的 vMCP 能力包 / MCP / Skill / CLI、审批单，或直接提问..."
            @focus="cmdFocused = true"
            @keydown.enter.prevent="submitCommand"
            @keydown.esc="closeCommand"
          />
          <kbd class="wb-kbd">⌘K</kbd>
          <button type="button" class="wb-cmd-ai-btn" @click="askPlayground">
            问 AI 实验场
          </button>
        </div>

        <!-- Live Instant Search Dropdown -->
        <div v-if="cmdFocused && cmdQuery.trim()" class="wb-cmd-dropdown">
          <div v-if="searchHits.length" class="wb-cmd-list">
            <button
              v-for="hit in searchHits"
              :key="hit.key"
              type="button"
              class="wb-cmd-item"
              @click="executeHit(hit)"
            >
              <span class="wb-hit-tag" :class="hit.tagClass">{{ hit.tag }}</span>
              <div class="wb-hit-body">
                <strong>{{ hit.title }}</strong>
                <span>{{ hit.sub }}</span>
              </div>
              <span class="wb-hit-arrow">进入 →</span>
            </button>
          </div>
          <div class="wb-cmd-ai-row" @click="askPlayground">
            <span>✨ 直接将「<strong>{{ cmdQuery.trim() }}</strong>」发送至 AI 实验场对话</span>
            <span class="wb-hit-arrow">回车 ↵</span>
          </div>
        </div>
      </div>
    </section>

    <!-- ==================== Layer 2: Two-Column Personal Workspace (Left 284px + Right 874px) ==================== -->
    <div v-if="loading" class="wb-loading">正在加载你的个人工作台...</div>
    <div v-else class="wb-grid">
      <!-- Left Fixed Rail: Profile + PAT + 7-Day Personal Stats + Preferences & Security -->
      <aside class="wb-rail">
        <!-- 1. Employee Identity -->
        <div class="wb-prof-head">
          <div class="wb-avatar">{{ (profile.name || '员').slice(0, 1) }}</div>
          <div class="wb-prof-meta">
            <div class="wb-prof-name">{{ profile.name }}</div>
            <div class="wb-prof-org">{{ profile.orgName }}</div>
          </div>
        </div>
        <div v-if="profile.email || profile.username" class="wb-prof-email">
          {{ profile.email || profile.username }}
        </div>
        <div class="wb-role-list">
          <span
            v-for="(lbl, idx) in profile.roleLabels"
            :key="lbl"
            class="wb-role-tag"
            :class="idx === 0 ? 'role-slate' : 'role-blue'"
          >
            {{ lbl }}
          </span>
        </div>

        <hr class="wb-sep" />

        <!-- 2. Personal Access Token (PAT) -->
        <div class="wb-rail-sec">
          <div class="wb-rail-sec-head">
            <span class="wb-rail-sec-title">个人访问令牌 (PAT)</span>
            <span class="badge" :class="profile.pat?.status === 'ACTIVE' ? 'badge-green' : 'badge-red'">
              {{ profile.pat?.status === 'ACTIVE' ? '生效中' : '已吊销' }}
            </span>
          </div>
          <div class="wb-pat-box">
            <SecretKeyField
              v-if="profile.pat?.patMasked"
              :masked="profile.pat.patMasked"
              :raw="profile.pat.patToken"
              compact
            />
            <span v-else class="wb-muted-xs">已吊销，请重新签发</span>
          </div>
          <div class="wb-rail-btn-row">
            <button type="button" class="wb-mini-btn" @click="rotatePat">
              {{ profile.pat?.status === 'ACTIVE' ? '轮换 PAT' : '重新签发' }}
            </button>
            <button
              v-if="profile.pat?.status === 'ACTIVE'"
              type="button"
              class="wb-mini-btn"
              @click="copyIdeConfig"
            >
              复制 IDE 配置
            </button>
          </div>
        </div>

        <hr class="wb-sep" />

        <!-- 3. Real 7-Day Personal Usage Stats -->
        <div class="wb-rail-sec">
          <div class="wb-rail-sec-title">近 7 日个人数据</div>
          <div class="wb-stat-hero">
            <div>
              <div class="wb-stat-num-row">
                <span class="wb-stat-num">{{ stats.calls7d }}</span>
                <span class="wb-stat-unit">次调用</span>
              </div>
              <div class="wb-stat-sub">
                <template v-if="stats.calls7d > 0">
                  成功率 {{ stats.successRate7d }}% · {{ stats.avgLatencyMs7d }}ms
                </template>
                <template v-else>暂无近 7 日调用记录</template>
              </div>
            </div>
            <div class="wb-bars" title="近 7 日个人调用趋势">
              <div
                v-for="(pt, idx) in stats.dailyCalls7d"
                :key="pt.date"
                class="wb-bar"
                :class="{ latest: idx === stats.dailyCalls7d.length - 1 }"
                :style="{ height: barHeight(pt.count) + 'px' }"
                :title="`${pt.date}：${pt.count} 次调用`"
              ></div>
            </div>
          </div>

          <div class="wb-kv-list">
            <button type="button" class="wb-kv-row" @click="activeCapTab = 'BUNDLE'">
              <span>已分配 vMCP 能力包</span>
              <strong>{{ stats.bundleCount }}</strong>
            </button>
            <button type="button" class="wb-kv-row" @click="activeCapTab = 'MCP'">
              <span>已开通 MCP 服务</span>
              <strong>{{ stats.mcpCount }}</strong>
            </button>
            <button type="button" class="wb-kv-row" @click="activeCapTab = 'SKILL'">
              <span>已安装 Skill 技能</span>
              <strong>{{ stats.skillCount }}</strong>
            </button>
            <button type="button" class="wb-kv-row" @click="activeCapTab = 'CLI'">
              <span>已登记本机 CLI</span>
              <strong>
                {{ stats.cliCount }}<span v-if="stats.cliUpdateCount > 0" class="wb-kv-warn">（{{ stats.cliUpdateCount }} 待更）</span>
              </strong>
            </button>
          </div>
        </div>

        <hr class="wb-sep" />

        <!-- 4. Personal Preferences & Security -->
        <div class="wb-rail-sec">
          <div class="wb-rail-sec-title">个人偏好与安全</div>
          <div class="wb-kv-list">
            <button type="button" class="wb-kv-row" @click="openSettings('IM')">
              <span>IM 审批通知</span>
              <span class="wb-link-val">{{ profile.imPref?.enabled ? '已开启' : '去开启' }}</span>
            </button>
            <button type="button" class="wb-kv-row" @click="router.push({ path: '/portal/process-center', query: { tab: 'delegation' } })">
              <span>审批代理委托</span>
              <span class="wb-link-val">
                {{ profile.activeDelegationCount > 0 ? `${profile.activeDelegationCount} 条生效` : '去设置' }}
              </span>
            </button>
            <button type="button" class="wb-kv-row" @click="openSettings('PWD')">
              <span>账号密码安全</span>
              <span class="wb-link-val">去修改</span>
            </button>
          </div>
        </div>
      </aside>

      <!-- Right Wide Main Workspace (874px) -->
      <main class="wb-main">
        <!-- Block 1: Pending Approvals / My Submitted Orders -->
        <section id="wb-approvals" class="wb-card">
          <div class="wb-card-head">
            <div class="wb-inline-tabs">
              <button
                type="button"
                class="wb-inline-tab"
                :class="{ active: approvalTab === 'TODO' }"
                @click="approvalTab = 'TODO'"
              >
                <span>需要我审批</span>
                <span class="wb-count-pill" :class="stats.todoApprovalCount > 0 ? 'cnt-red' : 'cnt-gray'">
                  {{ stats.todoApprovalCount }}
                </span>
              </button>
              <button
                type="button"
                class="wb-inline-tab"
                :class="{ active: approvalTab === 'MINE' }"
                @click="approvalTab = 'MINE'"
              >
                <span>我发起的</span>
                <span class="wb-count-pill cnt-gray">{{ stats.mySubmittedCount }}</span>
              </button>
            </div>
            <button type="button" class="wb-more-link" @click="router.push('/portal/process-center')">
              前往流程中心 →
            </button>
          </div>

          <div v-if="activeApprovalList.length" class="wb-row-list">
            <div
              v-for="ord in activeApprovalList"
              :key="ord.orderNo"
              class="wb-list-row wb-row-clickable"
              title="点击打开完整审批详情页"
              @click="openApprovalDetail(ord)"
            >
              <div class="wb-row-main">
                <div class="wb-row-title-line">
                  <span class="badge" :class="orderBadgeClass(ord)">{{ ord.orderTypeLabel }}</span>
                  <strong class="wb-row-title">{{ ord.title }}</strong>
                </div>
                <div class="wb-row-sub">
                  申请人：{{ ord.applicantName }} · 当前节点：{{ ord.currentNodeName }} · {{ ord.createdAt }}
                </div>
              </div>
              <div class="wb-row-actions" @click.stop>
                <template v-if="approvalTab === 'TODO'">
                  <button type="button" class="wb-act-btn act-danger" @click="openApproveModal(ord, 'REJECT')">
                    驳回
                  </button>
                  <button type="button" class="wb-act-btn act-green" @click="openApproveModal(ord, 'APPROVE')">
                    批准
                  </button>
                </template>
                <button v-else type="button" class="wb-act-btn" @click="openApprovalDetail(ord)">
                  查看详情
                </button>
              </div>
            </div>
          </div>
          <div v-else class="wb-empty-inline">
            {{ approvalTab === 'TODO' ? '暂无需要你审批的事项' : '当前没有进行中的申请单' }}
          </div>
        </section>

        <!-- Block 2: My Authorized Capabilities (4 Tabs: vMCP 能力包 / MCP / Skill / CLI) -->
        <section id="wb-capabilities" class="wb-card">
          <div class="wb-card-head wb-cap-head">
            <div class="wb-cap-tabs" role="tablist">
              <button
                type="button"
                class="wb-cap-tab"
                :class="{ active: activeCapTab === 'BUNDLE' }"
                @click="activeCapTab = 'BUNDLE'"
              >
                <span>vMCP 能力包</span>
                <span class="wb-count-pill" :class="activeCapTab === 'BUNDLE' ? 'cnt-blue' : 'cnt-gray'">
                  {{ capabilities.bundles.length }}
                </span>
              </button>
              <button
                type="button"
                class="wb-cap-tab"
                :class="{ active: activeCapTab === 'MCP' }"
                @click="activeCapTab = 'MCP'"
              >
                <span>MCP 服务</span>
                <span class="wb-count-pill" :class="activeCapTab === 'MCP' ? 'cnt-blue' : 'cnt-gray'">
                  {{ capabilities.mcps.length }}
                </span>
              </button>
              <button
                type="button"
                class="wb-cap-tab"
                :class="{ active: activeCapTab === 'SKILL' }"
                @click="activeCapTab = 'SKILL'"
              >
                <span>Skill 技能</span>
                <span class="wb-count-pill" :class="activeCapTab === 'SKILL' ? 'cnt-blue' : 'cnt-gray'">
                  {{ capabilities.skills.length }}
                </span>
              </button>
              <button
                type="button"
                class="wb-cap-tab"
                :class="{ active: activeCapTab === 'CLI' }"
                @click="activeCapTab = 'CLI'"
              >
                <span>CLI 工具</span>
                <span class="wb-count-pill" :class="activeCapTab === 'CLI' ? 'cnt-blue' : 'cnt-gray'">
                  {{ capabilities.clis.length }}
                </span>
                <span v-if="stats.cliUpdateCount > 0" class="wb-count-pill cnt-amber">
                  {{ stats.cliUpdateCount }} 可更新
                </span>
              </button>
            </div>
            <button type="button" class="wb-more-link" @click="goManageAll">
              {{ manageAllLabel }}
            </button>
          </div>

          <!-- Tab 1: vMCP 能力包 -->
          <div v-if="activeCapTab === 'BUNDLE'" class="wb-row-list">
            <div v-for="b in capabilities.bundles.slice(0, 5)" :key="b.bundleCode" class="wb-list-row">
              <div class="wb-row-with-icon">
                <span class="wb-app-icon" style="background:#2563eb">{{ (b.name || '包').slice(0, 1) }}</span>
                <div class="wb-row-main">
                  <strong class="wb-row-title">{{ b.name }} · {{ b.version }}</strong>
                  <div class="wb-row-sub">
                    聚合 {{ b.sourceCount }} 个系统能力
                    <template v-if="b.exposureMode === 'DYNAMIC_SEARCH'"> · 动态工具发现（仅占 2 工具位）</template>
                    <template v-else> · {{ b.selectedToolCount }} 个精选工具</template>
                    <template v-if="b.description"> · {{ b.description }}</template>
                  </div>
                </div>
              </div>
              <div class="wb-row-actions">
                <button type="button" class="wb-act-btn act-dark" @click="copyBundleConfig(b)">
                  复制 1 条配置
                </button>
                <button type="button" class="wb-act-btn" @click="router.push('/portal/playground')">
                  去实验场
                </button>
              </div>
            </div>
            <div v-if="!capabilities.bundles.length" class="wb-empty-inline">
              暂未分配已发布的 vMCP 能力包，<button type="button" class="btn-link" @click="router.push('/portal/bundles')">前往查看详情 →</button>
            </div>
          </div>

          <!-- Tab 2: MCP 服务 -->
          <div v-else-if="activeCapTab === 'MCP'" class="wb-row-list">
            <div v-for="m in capabilities.mcps.slice(0, 5)" :key="m.id" class="wb-list-row">
              <div class="wb-row-main" style="min-width:210px">
                <div class="wb-row-title-line">
                  <strong class="wb-row-title">{{ m.mcpName }}</strong>
                  <span class="badge" :class="m.grantType === 'FORMAL' ? 'badge-blue' : 'badge-amber'">{{ m.grantType }}</span>
                </div>
                <div class="wb-row-sub">{{ m.appName }} · 近 7 日 {{ m.calls7d || 0 }} 次调用</div>
              </div>
              <div class="wb-token-col">
                <SecretKeyField :masked="m.tokenMasked" :raw="m.token" compact />
              </div>
              <div class="wb-row-actions">
                <button type="button" class="wb-act-btn" @click="copyMcpConfig(m)">复制配置</button>
                <button
                  type="button"
                  class="wb-act-btn act-dark"
                  @click="router.push({ path: '/portal/playground', query: { mcp: m.mcpCode } })"
                >
                  去调试
                </button>
              </div>
            </div>
            <div v-if="!capabilities.mcps.length" class="wb-empty-inline">
              暂未开通任何 MCP 服务，<button type="button" class="btn-link" @click="router.push('/portal/mcp')">前往 MCP 广场申请 →</button>
            </div>
          </div>

          <!-- Tab 3: Skill 技能 -->
          <div v-else-if="activeCapTab === 'SKILL'" class="wb-row-list">
            <div v-for="sk in capabilities.skills.slice(0, 5)" :key="sk.skillCode" class="wb-list-row">
              <div class="wb-row-with-icon">
                <span class="wb-app-icon" style="background:#7c3aed">{{ (sk.nameCn || 'S').slice(0, 1) }}</span>
                <div class="wb-row-main">
                  <div class="wb-row-title-line">
                    <strong class="wb-row-title">{{ sk.nameCn }}</strong>
                    <span class="badge badge-violet">{{ sk.targetAgent }}</span>
                  </div>
                  <div class="wb-row-sub"><code>{{ sk.slug }}</code> · {{ sk.installPath }}</div>
                </div>
              </div>
              <div class="wb-row-actions">
                <button
                  type="button"
                  class="wb-act-btn"
                  @click="router.push({ path: '/portal/playground', query: { skill: sk.skillCode } })"
                >
                  去实验场
                </button>
              </div>
            </div>
            <div v-if="!capabilities.skills.length" class="wb-empty-inline">
              暂未安装 Skill 技能，<button type="button" class="btn-link" @click="router.push('/portal/skills')">前往 Skill 广场安装 →</button>
            </div>
          </div>

          <!-- Tab 4: CLI 工具 -->
          <div v-else class="wb-row-list">
            <div v-for="ci in capabilities.clis.slice(0, 5)" :key="ci.id || ci.cliCode" class="wb-list-row">
              <div class="wb-row-with-icon">
                <span class="wb-app-icon" style="background:#059669">{{ (ci.commandName || 'C').slice(0, 1).toUpperCase() }}</span>
                <div class="wb-row-main">
                  <div class="wb-row-title-line">
                    <strong class="wb-row-title">{{ ci.nameCn }}</strong>
                    <code class="wb-cli-cmd">{{ ci.commandName }}</code>
                    <span v-if="ci.forceUpgrade" class="badge badge-red">安全强更</span>
                    <span v-else-if="ci.hasUpdate" class="badge badge-amber">发现新版本</span>
                    <span v-else class="badge badge-green">已是最新</span>
                  </div>
                  <div class="wb-row-sub">
                    本机 {{ ci.installedVersion }} → 最新 {{ ci.latestVersion }} · {{ ci.osArch }}
                  </div>
                </div>
              </div>
              <div class="wb-row-actions">
                <template v-if="ci.hasUpdate || ci.forceUpgrade">
                  <button type="button" class="wb-act-btn act-green" @click="copyCliUpgrade(ci)">
                    复制更新命令
                  </button>
                  <button type="button" class="wb-act-btn" @click="markCliUpgraded(ci)">
                    标记已更新
                  </button>
                </template>
                <button v-else type="button" class="wb-act-btn" @click="router.push({ path: '/portal/cli', query: { code: ci.cliCode } })">
                  查看详情
                </button>
              </div>
            </div>
            <div v-if="!capabilities.clis.length" class="wb-empty-inline">
              暂未登记本机 CLI，<button type="button" class="btn-link" @click="router.push('/portal/cli')">前往 CLI 广场接入 →</button>
            </div>
          </div>
        </section>

        <!-- Block 3: Recommendations ("What You Might Need") -->
        <section v-if="recommendations.length" class="wb-rec-section">
          <div class="wb-rec-head">
            <h3>猜你需要 · 岗位高频复用</h3>
            <button type="button" class="wb-more-link" @click="router.push('/portal/mcp')">
              逛逛能力广场 →
            </button>
          </div>
          <div class="wb-rec-grid">
            <div v-for="rec in recommendations" :key="rec.assetType + rec.code" class="wb-rec-card">
              <div class="wb-rec-top">
                <span class="badge" :class="recBadgeClass(rec.assetType)">{{ rec.assetType }}</span>
                <button type="button" class="wb-act-btn" @click="handleRecommendation(rec)">
                  {{ rec.actionLabel }}
                </button>
              </div>
              <strong class="wb-rec-title">{{ rec.name }}</strong>
              <p class="wb-rec-desc">{{ rec.description }}</p>
              <span class="wb-rec-meta">{{ rec.meta }}</span>
            </div>
          </div>
        </section>
      </main>
    </div>

    <!-- ==================== In-Place Full Approval Order Detail Modal ==================== -->
    <ApprovalOrderDetailModal
      :order-no="detailOrderNo"
      :mode="detailOrderMode"
      @close="detailOrderNo = ''"
      @acted="load"
    />

    <!-- ==================== Quick Approve / Reject Modal ==================== -->
    <div v-if="approveModal.open" class="backdrop" @click.self="approveModal.open = false">
      <div class="modal" style="max-width:440px">
        <h3 style="margin:0 0 8px;font-size:16px">
          {{ approveModal.action === 'APPROVE' ? '确认批准该申请单' : '确认驳回该申请单' }}
        </h3>
        <div style="font-size:13px;color:#334155;margin-bottom:12px">
          <strong>{{ approveModal.order?.title }}</strong>
          <div style="font-size:12px;color:#64748b;margin-top:3px">
            单号：{{ approveModal.order?.orderNo }} · 申请人：{{ approveModal.order?.applicantName }}
          </div>
        </div>
        <textarea
          v-model="approveModal.comment"
          class="form-textarea"
          rows="3"
          :placeholder="approveModal.action === 'APPROVE' ? '填写审批意见（可选，默认：同意）' : '请填写驳回原因（建议必填）'"
        ></textarea>
        <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:14px">
          <button type="button" class="btn btn-outline btn-sm" @click="approveModal.open = false">取消</button>
          <button
            type="button"
            class="btn btn-sm"
            :class="approveModal.action === 'APPROVE' ? 'btn-primary' : 'btn-danger'"
            :disabled="approveModal.submitting"
            @click="confirmApproveAction"
          >
            {{ approveModal.submitting ? '提交中...' : (approveModal.action === 'APPROVE' ? '确认批准' : '确认驳回') }}
          </button>
        </div>
      </div>
    </div>

    <!-- ==================== Personal Settings Slide-Over Drawer (420px) ==================== -->
    <div v-if="settingsDrawer.open" class="wb-scrim" @click.self="settingsDrawer.open = false">
      <div class="wb-drawer">
        <div class="wb-drawer-head">
          <div>
            <div class="wb-drawer-title">个人偏好与安全</div>
            <div class="wb-drawer-sub">{{ profile.name }} · {{ profile.orgName }}</div>
          </div>
          <button type="button" class="wb-close" @click="settingsDrawer.open = false">×</button>
        </div>

        <div class="wb-drawer-body">
          <!-- IM Notification Pref -->
          <div class="wb-set-block" :class="{ highlight: settingsDrawer.focus === 'IM' }">
            <div class="wb-set-head">
              <strong>IM 审批通知提醒</strong>
              <label class="wb-toggle-inline">
                <input v-model="imForm.enabled" type="checkbox" />
                <span>{{ imForm.enabled ? '已开启' : '未开启' }}</span>
              </label>
            </div>
            <p class="wb-set-desc">开启后，待你审批的工单与高危 HITL 放行通知将同步推送至企业 IM 客户端。</p>
            <div class="wb-field">
              <label>IM 接收身份标识（邮箱 / 手机号 / 工号）</label>
              <input v-model="imForm.mentionIdentity" type="text" class="form-input" placeholder="如：zhangwei@corp.internal" />
            </div>
            <button type="button" class="btn btn-primary btn-sm" :disabled="imForm.saving" @click="saveImPref">
              {{ imForm.saving ? '保存中...' : '保存通知偏好' }}
            </button>
          </div>

          <!-- Change Password -->
          <div class="wb-set-block" :class="{ highlight: settingsDrawer.focus === 'PWD' }">
            <div class="wb-set-head">
              <strong>修改登录密码</strong>
            </div>
            <p class="wb-set-desc">密码至少 8 位且须同时包含字母和数字，采用 PBKDF2-SHA256 加盐加密保存。</p>
            <div class="wb-field">
              <label>新密码</label>
              <input v-model="pwdForm.newPassword" type="password" class="form-input" placeholder="至少 8 位，包含字母和数字" />
            </div>
            <div class="wb-field">
              <label>确认新密码</label>
              <input v-model="pwdForm.confirmPassword" type="password" class="form-input" placeholder="再次输入新密码" />
            </div>
            <button type="button" class="btn btn-outline btn-sm" :disabled="pwdForm.saving" @click="savePassword">
              {{ pwdForm.saving ? '更新中...' : '更新密码' }}
            </button>
          </div>
        </div>
      </div>
    </div>

    <!-- ==================== New PAT Plaintext Modal ==================== -->
    <div v-if="newPatModal" class="backdrop" @click.self="newPatModal = ''">
      <div class="modal" style="max-width:480px">
        <h3 style="margin-bottom:10px">新个人访问令牌签发成功（仅本次明文展示）</h3>
        <p style="font-size:12.5px;color:#4b5563;margin-bottom:12px">
          {{ lastRotateInfo.graceHours > 0
              ? `旧 PAT 已进入 ${lastRotateInfo.graceHours} 小时双活过渡期（截止 ${lastRotateInfo.graceExpireAt || '按策略计算'}），本机客户端切换零中断。`
              : '按当前安全策略，旧 PAT 已立即失效，请尽快更新客户端配置。' }}
        </p>
        <pre class="code-block" style="margin-bottom:14px">{{ newPatModal }}</pre>
        <div style="text-align:right">
          <button type="button" class="btn btn-primary btn-sm" @click="copyNewPat">复制新令牌并关闭</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onUnmounted } from "vue";
import { useRouter } from "vue-router";
import { api, toast } from "../api.js";
import SecretKeyField from "../components/SecretKeyField.vue";
import ApprovalOrderDetailModal from "../components/ApprovalOrderDetailModal.vue";

const router = useRouter();
const loading = ref(false);
const cmdInputRef = ref(null);
const cmdQuery = ref("");
const cmdFocused = ref(false);

const approvalTab = ref("TODO"); // 'TODO' | 'MINE'
const activeCapTab = ref("BUNDLE"); // 'BUNDLE' | 'MCP' | 'SKILL' | 'CLI'

const profile = ref({
  userId: "",
  username: "",
  name: "",
  email: "",
  orgName: "",
  roles: [],
  roleLabels: [],
  pat: { status: "ACTIVE", patMasked: "", patToken: "" },
  imPref: { enabled: false, mentionIdentity: "" },
  activeDelegationCount: 0,
});

const stats = ref({
  bundleCount: 0,
  mcpCount: 0,
  skillCount: 0,
  cliCount: 0,
  cliUpdateCount: 0,
  expiringTrialCount: 0,
  todoApprovalCount: 0,
  mySubmittedCount: 0,
  calls7d: 0,
  successRate7d: 100,
  avgLatencyMs7d: 0,
  dailyCalls7d: [],
});

const todoApprovals = ref([]);
const mySubmitted = ref([]);
const capabilities = ref({ bundles: [], mcps: [], skills: [], clis: [] });
const recommendations = ref([]);
const keyRotationPolicy = ref({ enabled: true, graceHours: 24 });

const approveModal = reactive({ open: false, order: null, action: "APPROVE", comment: "", submitting: false });
const detailOrderNo = ref("");
const detailOrderMode = ref("todo");
const settingsDrawer = reactive({ open: false, focus: "IM" });
const imForm = reactive({ enabled: false, mentionIdentity: "", saving: false });
const pwdForm = reactive({ newPassword: "", confirmPassword: "", saving: false });
const newPatModal = ref("");
const lastRotateInfo = reactive({ graceHours: 24, graceExpireAt: "" });

const greetingText = computed(() => {
  const h = new Date().getHours();
  if (h < 12) return "早上好";
  if (h < 18) return "下午好";
  return "晚上好";
});

const hasAnyReminder = computed(() =>
  stats.value.todoApprovalCount > 0 || stats.value.cliUpdateCount > 0 || stats.value.expiringTrialCount > 0
);

const manageAllLabel = computed(() => {
  switch (activeCapTab.value) {
    case "BUNDLE":
      return "前往 vMCP 能力包 →";
    case "MCP":
      return "前往 MCP 广场 →";
    case "SKILL":
      return "前往 Skill 广场 →";
    case "CLI":
      return "前往 CLI 广场 →";
    default:
      return "前往 MCP 广场 →";
  }
});

const activeApprovalList = computed(() =>
  approvalTab.value === "TODO" ? todoApprovals.value : mySubmitted.value
);

const maxDailyCalls = computed(() => {
  const vals = (stats.value.dailyCalls7d || []).map((d) => Number(d.count || 0));
  return Math.max(1, ...vals);
});

function barHeight(cnt) {
  const v = Number(cnt || 0);
  if (v <= 0) return 4;
  return Math.max(6, Math.round((v / maxDailyCalls.value) * 30));
}

// Live ⌘K search across user's bundles, MCPs, Skills, CLIs, and approvals
const searchHits = computed(() => {
  const q = cmdQuery.value.trim().toLowerCase();
  if (!q) return [];
  const hits = [];
  for (const b of capabilities.value.bundles) {
    if (`${b.name} ${b.bundleCode} ${b.description || ""}`.toLowerCase().includes(q)) {
      hits.push({ key: "B-" + b.bundleCode, tag: "vMCP 能力包", tagClass: "hit-blue", title: b.name, sub: b.description || b.bundleCode, route: "/portal/bundles" });
    }
  }
  for (const m of capabilities.value.mcps) {
    if (`${m.mcpName} ${m.mcpCode} ${m.appName || ""}`.toLowerCase().includes(q)) {
      hits.push({ key: "M-" + m.id, tag: "MCP", tagClass: "hit-blue", title: m.mcpName, sub: `${m.grantType} · ${m.appName}`, route: `/portal/mcp/${m.mcpCode}` });
    }
  }
  for (const sk of capabilities.value.skills) {
    if (`${sk.nameCn} ${sk.slug} ${sk.targetAgent || ""}`.toLowerCase().includes(q)) {
      hits.push({ key: "S-" + sk.skillCode, tag: "Skill", tagClass: "hit-violet", title: sk.nameCn, sub: `${sk.slug} · ${sk.targetAgent}`, route: { path: "/portal/skills", query: { code: sk.skillCode } } });
    }
  }
  for (const ci of capabilities.value.clis) {
    if (`${ci.nameCn} ${ci.commandName}`.toLowerCase().includes(q)) {
      hits.push({ key: "C-" + ci.cliCode, tag: "CLI", tagClass: "hit-green", title: ci.nameCn, sub: `${ci.commandName} · ${ci.installedVersion}`, route: { path: "/portal/cli", query: { code: ci.cliCode } } });
    }
  }
  for (const ord of [...todoApprovals.value, ...mySubmitted.value]) {
    if (`${ord.title} ${ord.orderNo} ${ord.applicantName}`.toLowerCase().includes(q)) {
      const isTodo = todoApprovals.value.some((t) => t.orderNo === ord.orderNo);
      hits.push({
        key: "O-" + ord.orderNo,
        tag: "审批单",
        tagClass: "hit-red",
        title: ord.title,
        sub: `${ord.orderNo} · ${ord.currentNodeName}`,
        orderNo: ord.orderNo,
        orderMode: isTodo ? "todo" : "initiated",
      });
    }
  }
  return hits.slice(0, 6);
});

async function load() {
  loading.value = true;
  try {
    const r = await api("/api/v1/portal/workbench");
    if (r?.profile) profile.value = r.profile;
    if (r?.stats) stats.value = r.stats;
    todoApprovals.value = r?.todoApprovals || [];
    mySubmitted.value = r?.mySubmitted || [];
    capabilities.value = r?.capabilities || { bundles: [], mcps: [], skills: [], clis: [] };
    recommendations.value = r?.recommendations || [];
    if (r?.keyRotationPolicy) keyRotationPolicy.value = r.keyRotationPolicy;

    // Smart default tab: prefer vMCP bundles if assigned, else MCP
    if (!capabilities.value.bundles.length && capabilities.value.mcps.length) {
      activeCapTab.value = "MCP";
    }
    imForm.enabled = Boolean(profile.value.imPref?.enabled);
    imForm.mentionIdentity = profile.value.imPref?.mentionIdentity || profile.value.email || "";
  } catch (e) {
    toast(e.message || "加载个人工作台失败");
  } finally {
    loading.value = false;
  }
}

function submitCommand() {
  if (searchHits.value.length === 1) {
    executeHit(searchHits.value[0]);
    return;
  }
  askPlayground();
}

function executeHit(hit) {
  cmdFocused.value = false;
  if (hit.orderNo) {
    detailOrderMode.value = hit.orderMode || "todo";
    detailOrderNo.value = hit.orderNo;
    return;
  }
  router.push(hit.route);
}

function askPlayground() {
  const q = cmdQuery.value.trim();
  cmdFocused.value = false;
  if (q) {
    router.push({ path: "/portal/playground", query: { q } });
  } else {
    router.push("/portal/playground");
  }
}

function closeCommand() {
  cmdFocused.value = false;
  cmdInputRef.value?.blur();
}

function onGlobalKeydown(e) {
  if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === "k") {
    e.preventDefault();
    cmdInputRef.value?.focus();
    cmdFocused.value = true;
  }
}

function onWindowClick() {
  cmdFocused.value = false;
}

function scrollToSection(id) {
  document.getElementById(id)?.scrollIntoView({ behavior: "smooth", block: "start" });
}

function jumpCapTab(tab) {
  activeCapTab.value = tab;
  scrollToSection("wb-capabilities");
}

function goManageAll() {
  switch (activeCapTab.value) {
    case "BUNDLE":
      router.push("/portal/bundles");
      break;
    case "MCP":
      router.push("/portal/mcp");
      break;
    case "SKILL":
      router.push("/portal/skills");
      break;
    case "CLI":
      router.push("/portal/cli");
      break;
    default:
      router.push("/portal/mcp");
  }
}

function orderBadgeClass(ord) {
  if (ord.highRisk) return "badge-red";
  if (ord.orderType === "CLI_PUBLISH") return "badge-green";
  if (ord.orderType === "SKILL_PUBLISH") return "badge-violet";
  return "badge-blue";
}

function recBadgeClass(type) {
  if (type === "SKILL") return "badge-violet";
  if (type === "CLI") return "badge-green";
  return "badge-blue";
}

function openApprovalDetail(ord) {
  if (!ord?.orderNo) return;
  detailOrderMode.value = approvalTab.value === "TODO" ? "todo" : "initiated";
  detailOrderNo.value = ord.orderNo;
}

function openApproveModal(order, action) {
  approveModal.order = order;
  approveModal.action = action;
  approveModal.comment = "";
  approveModal.open = true;
}

async function confirmApproveAction() {
  if (!approveModal.order) return;
  approveModal.submitting = true;
  try {
    const comment = approveModal.comment.trim() || (approveModal.action === "APPROVE" ? "工作台快捷批准" : "工作台快捷驳回");
    const r = await api(`/api/v1/portal/process-center/${approveModal.order.orderNo}/action`, {
      method: "POST",
      body: { action: approveModal.action, comment },
    });
    toast(r?.message || (approveModal.action === "APPROVE" ? "已批准该工单" : "已驳回该工单"));
    approveModal.open = false;
    window.dispatchEvent(new CustomEvent("intellihub:refresh-counts"));
    await load();
  } catch (e) {
    toast(e.message || "审批操作失败");
  } finally {
    approveModal.submitting = false;
  }
}

async function rotatePat() {
  try {
    const r = await api("/api/v1/pat/rotate", { method: "POST" });
    newPatModal.value = r.newToken;
    lastRotateInfo.graceHours = Number(r.graceHours ?? keyRotationPolicy.value.graceHours);
    lastRotateInfo.graceExpireAt = r.graceExpireAt || "";
    toast(r.message || "PAT 轮换成功");
    await load();
  } catch (e) {
    toast(e.message || "PAT 轮换失败");
  }
}

function copyNewPat() {
  navigator.clipboard?.writeText(newPatModal.value);
  newPatModal.value = "";
  toast("新 PAT 令牌已复制");
}

function copyIdeConfig() {
  const servers = {};
  for (const m of capabilities.value.mcps.filter((x) => x.status === "ACTIVE")) {
    servers[m.mcpCode] = {
      transport: "streamable-http",
      url: `${window.location.origin}/mcp/v1/${m.mcpCode}`,
      headers: { Authorization: `Bearer ${profile.value.pat?.patToken || profile.value.pat?.patMasked || ""}` },
    };
  }
  navigator.clipboard?.writeText(JSON.stringify({ mcpServers: servers }, null, 2));
  toast("已复制 IDE 统一 MCP 接入配置");
}

function copyBundleConfig(b) {
  navigator.clipboard?.writeText(b.configJson || b.configJsonMasked || "");
  toast(`已复制「${b.name}」的 1 条聚合配置`);
}

function copyMcpConfig(m) {
  const cfg = {
    mcpServers: {
      [m.mcpCode]: {
        transport: "streamable-http",
        url: `${window.location.origin}/mcp/v1/${m.mcpCode}`,
        headers: { Authorization: `Bearer ${m.token || m.tokenMasked}` },
      },
    },
  };
  navigator.clipboard?.writeText(JSON.stringify(cfg, null, 2));
  toast(`已复制「${m.mcpName}」接入配置`);
}

function copyCliUpgrade(ci) {
  const cmd = ci.ihUpgradeCmd || `ih cli upgrade ${ci.commandName}`;
  navigator.clipboard?.writeText(cmd);
  toast(`已复制升级命令：${cmd}`);
}

async function markCliUpgraded(ci) {
  try {
    const r = await api(`/api/v1/cli-installs/${ci.cliCode}/mark-upgraded`, { method: "POST" });
    toast(r?.message || "已标记更新完成");
    await load();
  } catch (e) {
    toast(e.message || "标记失败");
  }
}

async function handleRecommendation(rec) {
  if (rec.assetType === "MCP" && rec.trialEnabled) {
    try {
      const r = await api("/api/v1/subscriptions/trial", {
        method: "POST",
        body: { mcpCode: rec.code },
      });
      toast(r?.message || `已开通「${rec.name}」自助试用`);
      await load();
      activeCapTab.value = "MCP";
      return;
    } catch (e) {
      toast(e.message || "开通试用失败");
    }
  }
  router.push(rec.route || "/portal/mcp");
}

function openSettings(focus) {
  settingsDrawer.focus = focus;
  settingsDrawer.open = true;
}

async function saveImPref() {
  imForm.saving = true;
  try {
    await api("/api/v1/portal/process-center/im-pref", {
      method: "PUT",
      body: { enabled: imForm.enabled, mentionIdentity: imForm.mentionIdentity.trim() },
    });
    toast("已保存个人 IM 审批通知偏好");
    await load();
  } catch (e) {
    toast(e.message || "保存通知偏好失败");
  } finally {
    imForm.saving = false;
  }
}

async function savePassword() {
  if (!pwdForm.newPassword || pwdForm.newPassword.length < 8) {
    toast("新密码至少 8 位且须包含字母和数字");
    return;
  }
  if (pwdForm.newPassword !== pwdForm.confirmPassword) {
    toast("两次输入的密码不一致");
    return;
  }
  pwdForm.saving = true;
  try {
    const r = await api("/api/v1/auth/change-password", {
      method: "POST",
      body: { newPassword: pwdForm.newPassword },
    });
    toast(r?.message || "密码已更新");
    pwdForm.newPassword = "";
    pwdForm.confirmPassword = "";
  } catch (e) {
    toast(e.message || "修改密码失败");
  } finally {
    pwdForm.saving = false;
  }
}

onMounted(() => {
  load();
  window.addEventListener("keydown", onGlobalKeydown);
  window.addEventListener("click", onWindowClick);
});

onUnmounted(() => {
  window.removeEventListener("keydown", onGlobalKeydown);
  window.removeEventListener("click", onWindowClick);
});
</script>

<style scoped>
.wb-page {
  max-width: 1220px;
  margin: 0 auto;
  padding: 26px 20px 48px;
}

/* ==================== Layer 1: Airy Centered Greeting & ⌘K Command Bar ==================== */
.wb-hero {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  margin-bottom: 26px;
}
.wb-greeting {
  margin: 0;
  font-size: 25px;
  font-weight: 700;
  color: #0f172a;
  letter-spacing: -0.01em;
}
.wb-status-strip {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  flex-wrap: wrap;
}
.wb-status-prefix {
  font-size: 13px;
  color: #64748b;
}
.wb-pill {
  border: 1px solid transparent;
  border-radius: 999px;
  padding: 3px 10px;
  font-size: 12px;
  font-weight: 500;
  cursor: pointer;
  transition: opacity 0.15s;
}
.wb-pill:hover {
  opacity: 0.85;
}
.pill-red {
  background: #fef2f2;
  color: #dc2626;
  border-color: #fecaca;
}
.pill-amber {
  background: #fef3c7;
  color: #b45309;
  border-color: #fde68a;
}
.pill-slate {
  background: #ffffff;
  color: #475569;
  border-color: #e2e8f0;
}
.pill-green {
  background: #ecfdf5;
  color: #059669;
  border-color: #a7f3d0;
  cursor: default;
}

.wb-cmd-wrap {
  position: relative;
  width: 100%;
  max-width: 740px;
  margin-top: 2px;
}
.wb-cmd-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 48px;
  padding: 0 8px 0 16px;
  background: #ffffff;
  border: 1.5px solid #cbd5e1;
  border-radius: 14px;
  box-shadow: 0 2px 10px rgba(15, 23, 42, 0.03);
  transition: border-color 0.15s, box-shadow 0.15s;
}
.wb-cmd-bar.focused {
  border-color: #2563eb;
  box-shadow: 0 4px 16px rgba(37, 99, 235, 0.1);
}
.wb-cmd-icon {
  font-size: 14px;
  opacity: 0.65;
}
.wb-cmd-input {
  flex: 1;
  border: none;
  outline: none;
  background: transparent;
  font-size: 13.5px;
  color: #0f172a;
}
.wb-cmd-input::placeholder {
  color: #94a3b8;
}
.wb-kbd {
  padding: 2px 7px;
  border-radius: 6px;
  background: #f1f5f9;
  border: 1px solid #e2e8f0;
  font-size: 11px;
  color: #64748b;
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
}
.wb-cmd-ai-btn {
  height: 32px;
  padding: 0 13px;
  border: none;
  border-radius: 9px;
  background: #2563eb;
  color: #ffffff;
  font-size: 12.5px;
  font-weight: 500;
  cursor: pointer;
  white-space: nowrap;
  transition: background 0.15s;
}
.wb-cmd-ai-btn:hover {
  background: #1d4ed8;
}
.wb-cmd-dropdown {
  position: absolute;
  top: 54px;
  left: 0;
  right: 0;
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  box-shadow: 0 14px 36px rgba(15, 23, 42, 0.12);
  overflow: hidden;
  z-index: 60;
}
.wb-cmd-list {
  display: flex;
  flex-direction: column;
  padding: 6px;
}
.wb-cmd-item {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  text-align: left;
  padding: 9px 10px;
  border: none;
  border-radius: 8px;
  background: transparent;
  cursor: pointer;
}
.wb-cmd-item:hover {
  background: #f8fafc;
}
.wb-hit-tag {
  padding: 2px 7px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 600;
  white-space: nowrap;
}
.hit-blue { background: #eff6ff; color: #2563eb; }
.hit-violet { background: #f5f3ff; color: #6d28d9; }
.hit-green { background: #ecfdf5; color: #059669; }
.hit-red { background: #fef2f2; color: #dc2626; }
.wb-hit-body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.wb-hit-body strong {
  font-size: 13px;
  color: #0f172a;
}
.wb-hit-body span {
  font-size: 11.5px;
  color: #64748b;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.wb-hit-arrow {
  font-size: 11.5px;
  color: #2563eb;
  white-space: nowrap;
}
.wb-cmd-ai-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 11px 16px;
  background: #f8fbff;
  border-top: 1px solid #e2e8f0;
  font-size: 12.5px;
  color: #334155;
  cursor: pointer;
}
.wb-cmd-ai-row:hover {
  background: #eff6ff;
}

/* ==================== Layer 2: Two-Column Workspace ==================== */
.wb-loading {
  text-align: center;
  padding: 64px 0;
  color: #64748b;
  font-size: 13.5px;
}
.wb-grid {
  display: grid;
  grid-template-columns: 284px minmax(0, 1fr);
  gap: 22px;
  align-items: start;
}
@media (max-width: 960px) {
  .wb-grid {
    grid-template-columns: 1fr;
  }
}

/* Left Rail */
.wb-rail {
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  padding: 20px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.wb-prof-head {
  display: flex;
  align-items: center;
  gap: 12px;
}
.wb-avatar {
  width: 44px;
  height: 44px;
  border-radius: 999px;
  background: #0f172a;
  color: #ffffff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 17px;
  font-weight: 700;
  flex-shrink: 0;
}
.wb-prof-name {
  font-size: 16.5px;
  font-weight: 700;
  color: #0f172a;
}
.wb-prof-org {
  font-size: 12px;
  color: #64748b;
  margin-top: 2px;
}
.wb-prof-email {
  font-size: 11.5px;
  color: #94a3b8;
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  word-break: break-all;
}
.wb-role-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.wb-role-tag {
  padding: 3px 8px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 500;
}
.role-slate { background: #f1f5f9; color: #334155; }
.role-blue { background: #eff6ff; color: #2563eb; }
.wb-sep {
  border: none;
  border-top: 1px solid #f1f5f9;
  margin: 0;
}
.wb-rail-sec {
  display: flex;
  flex-direction: column;
  gap: 9px;
}
.wb-rail-sec-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.wb-rail-sec-title {
  font-size: 12px;
  font-weight: 700;
  color: #334155;
}
.wb-pat-box {
  padding: 7px 10px;
  border-radius: 8px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
}
.wb-muted-xs {
  font-size: 11.5px;
  color: #94a3b8;
}
.wb-rail-btn-row {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.wb-mini-btn {
  padding: 5px 10px;
  border-radius: 7px;
  border: 1px solid #cbd5e1;
  background: #ffffff;
  font-size: 11.5px;
  font-weight: 500;
  color: #334155;
  cursor: pointer;
}
.wb-mini-btn:hover {
  border-color: #94a3b8;
  background: #f8fafc;
}

.wb-stat-hero {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: 10px;
}
.wb-stat-num-row {
  display: flex;
  align-items: baseline;
  gap: 4px;
}
.wb-stat-num {
  font-size: 23px;
  font-weight: 700;
  color: #0f172a;
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  line-height: 1.1;
}
.wb-stat-unit {
  font-size: 12px;
  color: #64748b;
  font-weight: 500;
}
.wb-stat-sub {
  font-size: 11px;
  color: #059669;
  margin-top: 3px;
}
.wb-bars {
  display: flex;
  align-items: flex-end;
  gap: 4px;
  height: 32px;
}
.wb-bar {
  width: 6px;
  border-radius: 2px;
  background: #cbd5e1;
}
.wb-bar.latest {
  background: #2563eb;
}

.wb-kv-list {
  display: flex;
  flex-direction: column;
  gap: 5px;
}
.wb-kv-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  width: 100%;
  padding: 4px 2px;
  border: none;
  border-radius: 6px;
  background: transparent;
  font-size: 12px;
  color: #64748b;
  cursor: pointer;
}
.wb-kv-row:hover {
  background: #f8fafc;
  color: #0f172a;
}
.wb-kv-row strong {
  color: #0f172a;
  font-weight: 700;
}
.wb-kv-warn {
  color: #b45309;
  font-weight: 600;
  font-size: 11px;
}
.wb-link-val {
  color: #2563eb;
  font-weight: 500;
}

/* Right Main Workspace */
.wb-main {
  display: flex;
  flex-direction: column;
  gap: 18px;
  min-width: 0;
}
.wb-card {
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  overflow: hidden;
}
.wb-card-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  padding: 14px 20px;
  border-bottom: 1px solid #f1f5f9;
}
.wb-cap-head {
  padding-top: 0;
  padding-bottom: 0;
}
.wb-inline-tabs {
  display: flex;
  align-items: center;
  gap: 18px;
}
.wb-inline-tab {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  border: none;
  background: transparent;
  padding: 0;
  font-size: 14px;
  font-weight: 500;
  color: #64748b;
  cursor: pointer;
}
.wb-inline-tab.active {
  color: #0f172a;
  font-weight: 700;
}
.wb-cap-tabs {
  display: flex;
  align-items: stretch;
  gap: 20px;
  flex-wrap: wrap;
}
.wb-cap-tab {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 14px 2px 12px;
  border: none;
  border-bottom: 2px solid transparent;
  background: transparent;
  font-size: 13.5px;
  font-weight: 500;
  color: #64748b;
  cursor: pointer;
}
.wb-cap-tab.active {
  color: #2563eb;
  font-weight: 700;
  border-bottom-color: #2563eb;
}
.wb-count-pill {
  padding: 1px 7px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
}
.cnt-red { background: #fef2f2; color: #dc2626; }
.cnt-blue { background: #eff6ff; color: #2563eb; }
.cnt-amber { background: #fef3c7; color: #b45309; }
.cnt-gray { background: #f1f5f9; color: #64748b; }

.wb-more-link {
  border: none;
  background: transparent;
  font-size: 12px;
  font-weight: 500;
  color: #2563eb;
  cursor: pointer;
  white-space: nowrap;
}
.wb-more-link:hover {
  text-decoration: underline;
}

.wb-row-list {
  display: flex;
  flex-direction: column;
}
.wb-list-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 14px;
  padding: 13px 20px;
  border-bottom: 1px solid #f1f5f9;
  flex-wrap: wrap;
}
.wb-list-row:last-child {
  border-bottom: none;
}
.wb-row-clickable {
  cursor: pointer;
  transition: background 0.15s;
}
.wb-row-clickable:hover {
  background: #f8fafc;
}
.wb-row-clickable:hover .wb-row-title {
  color: #2563eb;
}
.wb-row-with-icon {
  display: flex;
  align-items: center;
  gap: 12px;
  flex: 1;
  min-width: 240px;
}
.wb-app-icon {
  width: 34px;
  height: 34px;
  border-radius: 8px;
  color: #ffffff;
  font-size: 14px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.wb-row-main {
  flex: 1;
  min-width: 0;
}
.wb-row-title-line {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.wb-row-title {
  font-size: 13.5px;
  color: #0f172a;
}
.wb-row-sub {
  font-size: 12px;
  color: #64748b;
  margin-top: 3px;
}
.wb-cli-cmd {
  font-size: 11.5px;
  color: #059669;
  background: #ecfdf5;
  padding: 1px 6px;
  border-radius: 5px;
}
.wb-token-col {
  flex-shrink: 0;
}
.wb-row-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}
.wb-act-btn {
  padding: 5px 11px;
  border-radius: 8px;
  border: 1px solid #cbd5e1;
  background: #ffffff;
  font-size: 12px;
  font-weight: 500;
  color: #334155;
  cursor: pointer;
  white-space: nowrap;
}
.wb-act-btn:hover {
  background: #f8fafc;
}
.act-dark {
  background: #0f172a;
  border-color: #0f172a;
  color: #ffffff;
}
.act-dark:hover {
  background: #1e293b;
}
.act-green {
  background: #ecfdf5;
  border-color: #a7f3d0;
  color: #059669;
}
.act-green:hover {
  background: #d1fae5;
}
.act-danger {
  background: #ffffff;
  border-color: #fecaca;
  color: #dc2626;
}
.act-danger:hover {
  background: #fef2f2;
}
.wb-empty-inline {
  padding: 20px;
  text-align: center;
  font-size: 12.5px;
  color: #94a3b8;
}

/* Recommendations Section */
.wb-rec-section {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.wb-rec-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.wb-rec-head h3 {
  margin: 0;
  font-size: 14px;
  font-weight: 700;
  color: #334155;
}
.wb-rec-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}
@media (max-width: 780px) {
  .wb-rec-grid {
    grid-template-columns: 1fr;
  }
}
.wb-rec-card {
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  padding: 15px 16px;
  display: flex;
  flex-direction: column;
  gap: 7px;
  transition: border-color 0.15s;
}
.wb-rec-card:hover {
  border-color: #cbd5e1;
}
.wb-rec-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.wb-rec-title {
  font-size: 13.5px;
  color: #0f172a;
}
.wb-rec-desc {
  margin: 0;
  font-size: 12px;
  color: #64748b;
  line-height: 1.5;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.wb-rec-meta {
  font-size: 11px;
  color: #94a3b8;
  margin-top: auto;
}

/* Personal Settings Drawer */
.wb-scrim {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.35);
  display: flex;
  justify-content: flex-end;
  z-index: 300;
}
.wb-drawer {
  width: 420px;
  max-width: 100%;
  height: 100%;
  background: #ffffff;
  display: flex;
  flex-direction: column;
  box-shadow: -8px 0 32px rgba(15, 23, 42, 0.12);
}
.wb-drawer-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 20px 22px;
  border-bottom: 1px solid #e2e8f0;
}
.wb-drawer-title {
  font-size: 16px;
  font-weight: 700;
  color: #0f172a;
}
.wb-drawer-sub {
  font-size: 12px;
  color: #64748b;
  margin-top: 2px;
}
.wb-close {
  border: none;
  background: transparent;
  font-size: 22px;
  color: #64748b;
  cursor: pointer;
}
.wb-drawer-body {
  padding: 20px 22px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 18px;
}
.wb-set-block {
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  padding: 16px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.wb-set-block.highlight {
  border-color: #93c5fd;
  background: #f8fbff;
}
.wb-set-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 14px;
  color: #0f172a;
}
.wb-set-desc {
  margin: 0;
  font-size: 12px;
  color: #64748b;
  line-height: 1.5;
}
.wb-toggle-inline {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  color: #334155;
  cursor: pointer;
}
.wb-field {
  display: flex;
  flex-direction: column;
  gap: 5px;
}
.wb-field label {
  font-size: 12px;
  font-weight: 500;
  color: #475569;
}
</style>
