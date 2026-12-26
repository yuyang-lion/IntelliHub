<template>
  <ConsoleShell>
    <div class="net-page">
      <!-- ===================== 极简页头（Databricks 风格） ===================== -->
      <div class="net-header">
        <div>
          <h2 class="net-title">网络与外联安全</h2>
          <p class="net-subtitle">管理本平台向外调用外部系统的允许范围、平台对外接入域名与证书，以及网络开通申请</p>
        </div>
        <div class="net-header-actions">
          <button
            v-if="egress.observedCount > 0"
            class="net-audit-pill warn"
            @click="router.push('/console/c06')"
          >
            <svg class="net-svg-14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M10.29 3.86 1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>
            <span>灰度提醒</span>
            <span class="net-pill-count warn">{{ egress.observedCount }}</span>
            <svg class="net-svg-12 net-muted-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M7 17 17 7"/><path d="M7 7h10v10"/></svg>
          </button>
          <button class="net-audit-pill" @click="router.push('/console/c06')">
            <svg class="net-svg-14 net-muted-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
            <span>拦截日志</span>
            <span class="net-pill-count" :class="{ danger: egress.blockedCount > 0 }">{{ egress.blockedCount }}</span>
            <svg class="net-svg-12 net-muted-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M7 17 17 7"/><path d="M7 7h10v10"/></svg>
          </button>
        </div>
      </div>

      <!-- ===================== 3-Tab 下划线导航 ===================== -->
      <div class="net-tabs" role="tablist">
        <button
          role="tab"
          :aria-selected="activeTab === 'egress'"
          class="net-tab"
          :class="{ active: activeTab === 'egress' }"
          @click="activeTab = 'egress'"
        >
          允许平台调用的外部系统
          <span class="net-tab-count">{{ egress.enabledRuleCount }}/{{ egress.totalRuleCount }}</span>
        </button>
        <button
          role="tab"
          :aria-selected="activeTab === 'domains'"
          class="net-tab"
          :class="{ active: activeTab === 'domains' }"
          @click="activeTab = 'domains'"
        >
          平台域名与证书
          <span class="net-tab-count">{{ domains.length }}</span>
        </button>
        <button
          role="tab"
          :aria-selected="activeTab === 'policies'"
          class="net-tab"
          :class="{ active: activeTab === 'policies' }"
          @click="activeTab = 'policies'"
        >
          网络开通申请单
          <span class="net-tab-count">{{ policies.length }}</span>
        </button>
      </div>

      <!-- ===================== TAB 1：允许平台调用的外部系统 ===================== -->
      <template v-if="activeTab === 'egress'">
        <!-- Section 1: 方案 A · 紧凑单行策略条（极简高密度 + 防误触） -->
        <section class="net-policy-section">
          <div class="net-policy-bar" :class="{ observe: egress.enforcement === 'OBSERVE' }">
            <div class="net-policy-left">
              <span class="net-policy-ico" :class="egress.enforcement === 'OBSERVE' ? 'warn' : 'blue'">
                <svg v-if="egress.enforcement === 'OBSERVE'" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M10.29 3.86 1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>
                <svg v-else viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/><path d="m9 12 2 2 4-4"/></svg>
              </span>
              <div class="net-policy-info">
                <div class="net-policy-title-row">
                  <strong class="net-policy-mode">
                    {{ egress.mode === 'STRICT_WHITELIST_ONLY' ? '仅限名单内地址（高安全）' : '默认安全（推荐）' }}
                  </strong>
                  <span class="net-policy-badge" :class="egress.enforcement === 'OBSERVE' ? 'warn' : 'ok'">
                    {{ egress.enforcement === 'OBSERVE' ? '灰度试跑 · 仅记录提醒' : '直接拦截' }}
                  </span>
                </div>
                <div class="net-policy-desc">
                  <template v-if="egress.enforcement === 'OBSERVE'">
                    未加入名单的地址将先放行并在审计中心记录提醒（云主机敏感地址与本机回环仍严格拦截）
                  </template>
                  <template v-else-if="egress.mode === 'STRICT_WHITELIST_ONLY'">
                    仅下方名单内的公网与内网外部系统允许平台调用 · 4 项安全底线永久生效
                  </template>
                  <template v-else>
                    公开网站可直接调用，公司内网系统须先加入下方允许名单 · 4 项安全底线永久生效
                  </template>
                </div>
              </div>
            </div>

            <div class="net-policy-actions">
              <button type="button" class="net-btn net-btn-ghost" @click="openCheckDrawer">
                <svg class="net-svg-14 net-muted-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="11" cy="11" r="8"/><path d="m21 21-4.3-4.3"/></svg>
                <span>测试网址</span>
              </button>
              <button type="button" class="net-btn net-btn-ghost" @click="showBaselineDrawer = true">
                安全底线
              </button>
              <button
                v-if="egress.canManage"
                type="button"
                class="net-btn net-btn-soft-blue"
                @click="openPolicyModal"
              >
                修改策略
              </button>
            </div>
          </div>
        </section>

        <!-- Section 2: 允许平台调用的外部地址 -->
        <section class="net-section net-section-last">
          <div class="net-list-header">
            <div>
              <div class="net-list-title-row">
                <h3 class="net-section-title" style="margin:0">允许平台调用的外部地址</h3>
                <span class="net-muted-count">{{ filteredRules.length }} 条</span>
              </div>
              <p class="net-section-desc" style="margin-top:3px">
                仅控制智枢平台向外发起请求的目标，不影响外部客户端接入本平台。支持单个网址、泛域名或内网 IP 网段，变更实时生效。
              </p>
            </div>
            <div class="net-toolbar">
              <input
                v-model="searchKeyword"
                class="net-input net-search"
                placeholder="搜索系统名称或地址..."
              />
              <select v-model="statusFilter" class="net-select">
                <option value="ALL">全部状态</option>
                <option value="ENABLED">已启用</option>
                <option value="DISABLED">已停用</option>
              </select>
              <button
                v-if="egress.canManage"
                class="net-btn net-btn-ghost"
                @click="openDiscoverModal"
              >
                发现待放行数据源
                <span v-if="egress.unmanagedSourceCount > 0" class="net-badge-num">{{ egress.unmanagedSourceCount }}</span>
              </button>
              <button
                v-if="egress.canManage"
                class="net-btn net-btn-primary"
                @click="openRuleModal(null)"
              >
                + 添加外部地址
              </button>
            </div>
          </div>

          <div class="net-table-wrap">
            <table class="net-table">
              <thead>
                <tr>
                  <th style="width:26%">系统名称与说明</th>
                  <th style="width:26%">允许调用的外部地址</th>
                  <th style="width:17%">调用协议与端口</th>
                  <th style="width:15%">关联数据源</th>
                  <th style="width:16%;text-align:right">状态与操作</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="r in rulesPager.pagedItems.value" :key="r.id" :class="{ 'row-muted': r.status !== 'ENABLED' }">
                  <td>
                    <div class="cell-primary">{{ r.ruleName }}</div>
                    <div class="cell-sub">{{ r.remark || r.scopeApp || '未填写说明' }}</div>
                  </td>
                  <td>
                    <div class="cell-addr">
                      <code class="net-code">{{ r.targetPattern }}</code>
                    </div>
                    <div class="cell-sub">{{ matchTypeLabel(r.matchType) }}</div>
                  </td>
                  <td>
                    <div class="cell-primary-sm">{{ protocolLabel(r.protocol) }}</div>
                    <div class="cell-sub">端口 {{ r.allowedPorts }}</div>
                  </td>
                  <td style="position:relative">
                    <button
                      v-if="(r.linkedSourceCount || 0) > 0"
                      type="button"
                      class="net-linked-btn"
                      @click.stop="toggleLinkedPopover(r.id)"
                    >
                      {{ r.linkedSourceCount }} 个数据源 ▾
                    </button>
                    <span v-else class="cell-muted">暂未关联</span>

                    <div v-if="openPopoverId === r.id" class="net-popover" @click.stop>
                      <div class="net-popover-title">正在使用此规则的数据源</div>
                      <div v-for="src in r.linkedSources" :key="src.sourceId" class="net-popover-item">
                        <div class="cell-primary-sm">{{ src.sourceName }}</div>
                        <div class="cell-sub">
                          <code class="net-code-sm">{{ src.baseUrl }}</code>
                          <span v-if="src.publishedMcpCount > 0"> · {{ src.publishedMcpCount }} 个已发布服务</span>
                        </div>
                      </div>
                    </div>
                  </td>
                  <td style="text-align:right;white-space:nowrap">
                    <div class="net-row-actions">
                      <button
                        v-if="egress.canManage"
                        type="button"
                        role="switch"
                        :aria-checked="r.status === 'ENABLED'"
                        :title="r.status === 'ENABLED' ? '点击停用' : '点击启用'"
                        class="net-switch"
                        :class="{ on: r.status === 'ENABLED' }"
                        @click="requestToggleRule(r)"
                      >
                        <span class="net-switch-thumb"></span>
                      </button>
                      <span v-else class="net-status-text" :class="{ on: r.status === 'ENABLED' }">
                        {{ r.status === 'ENABLED' ? '已启用' : '已停用' }}
                      </span>
                      <template v-if="egress.canManage">
                        <button class="net-row-link" @click="openRuleModal(r)">编辑</button>
                        <button class="net-row-link danger" @click="requestDeleteRule(r)">删除</button>
                      </template>
                    </div>
                  </td>
                </tr>
                <tr v-if="!filteredRules.length">
                  <td colspan="5" class="net-empty">
                    <template v-if="searchKeyword || statusFilter !== 'ALL'">
                      没有找到匹配的允许地址，请调整搜索条件
                    </template>
                    <template v-else>
                      暂无允许调用的外部地址，点击右上角「+ 添加外部地址」即可粘贴网址快速添加
                    </template>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
          <PaginationBar v-model:page="rulesPager.page.value" v-model:page-size="rulesPager.pageSize.value" :total="rulesPager.total.value" :page-sizes="rulesPager.pageSizes" />
        </section>
      </template>

      <!-- ===================== TAB 2：平台域名与证书 ===================== -->
      <template v-else-if="activeTab === 'domains'">
        <section class="net-section net-section-last">
          <div class="net-list-header">
            <div>
              <h3 class="net-section-title" style="margin:0">平台域名与 HTTPS 证书</h3>
              <p class="net-section-desc" style="margin-top:3px">
                管理本平台对外提供服务的接入域名、绑定应用及证书有效期，临期 30 天内自动标黄提醒。支持上传自有证书自动解析到期日，或复用平台泛域名证书。
              </p>
            </div>
            <button
              v-if="egress.canManage"
              class="net-btn net-btn-primary"
              @click="openDomainModal(null, 'CREATE')"
            >
              + 添加域名与证书
            </button>
          </div>

          <div class="net-domain-grid">
            <div v-for="d in domainsPager.pagedItems.value" :key="d.id" class="net-domain-card">
              <div class="net-domain-top">
                <strong class="net-domain-name">{{ d.domain }}</strong>
                <span
                  class="net-cert-pill"
                  :class="d.daysLeft < 0 ? 'err' : d.daysLeft <= 30 ? 'warn' : 'ok'"
                >
                  {{ d.daysLeft < 0 ? `已过期 ${Math.abs(d.daysLeft)} 天` : d.daysLeft <= 30 ? `${d.daysLeft} 天后到期` : `有效 · 剩 ${d.daysLeft} 天` }}
                </span>
              </div>
              <div class="net-domain-meta">绑定应用：{{ d.appCode }} · {{ d.appName }}</div>
              <div class="net-domain-meta">后端地址：<code class="net-code-sm">{{ d.ip }}</code></div>
              <div class="net-domain-meta">
                证书：{{ d.certType }}（{{ d.algo }} · 至 {{ d.expireAt }}）
                <span v-if="d.issuer"> · 签发方：{{ d.issuer }}</span>
              </div>
              <div class="net-domain-foot">
                <div style="display:flex;gap:6px;align-items:center;flex-wrap:wrap">
                  <span v-if="d.hasPrivateKey" class="net-key-tag">私钥已加密托管</span>
                  <span v-else-if="d.certMode === 'PLATFORM_WILDCARD'" class="net-key-tag neutral">平台泛域名托管</span>
                </div>
                <div v-if="egress.canManage" class="net-row-actions">
                  <button class="net-row-link" @click="openDomainModal(d, 'RENEW')">更换/续期证书</button>
                  <button class="net-row-link" @click="openDomainModal(d, 'EDIT')">编辑</button>
                  <button class="net-row-link danger" @click="confirmDeleteDomain(d)">删除</button>
                </div>
              </div>
            </div>
            <div v-if="!domains.length" class="net-empty" style="grid-column:1 / -1">
              暂无平台域名与证书记录，点击右上角「+ 添加域名与证书」即可上传证书或绑定平台泛域名
            </div>
          </div>
          <PaginationBar v-model:page="domainsPager.page.value" v-model:page-size="domainsPager.pageSize.value" :total="domainsPager.total.value" :page-sizes="domainsPager.pageSizes" />
        </section>
      </template>

      <!-- ===================== TAB 3：网络开通申请单 ===================== -->
      <template v-else>
        <section class="net-section net-section-last">
          <div class="net-list-header">
            <div>
              <h3 class="net-section-title" style="margin:0">网络开通申请单</h3>
              <p class="net-section-desc" style="margin-top:3px">
                线上提交外部系统网络开通工单并走审批流程，审批通过后将自动加入「允许平台调用的外部地址」。
              </p>
            </div>
            <button class="net-btn net-btn-primary" @click="showNet = true">+ 提交网络开通申请</button>
          </div>

          <div class="net-table-wrap">
            <table class="net-table">
              <thead>
                <tr>
                  <th>申请单号</th>
                  <th>所属机构 / 申请人</th>
                  <th>目标系统与网络流向</th>
                  <th>协议端口</th>
                  <th>审批状态</th>
                  <th>提交日期</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="n in policiesPager.pagedItems.value" :key="n.policyNo">
                  <td>
                    <code class="net-code">{{ n.policyNo }}</code>
                    <div v-if="n.orderNo" class="cell-sub">
                      <button class="net-linked-btn" style="padding:0;font-size:11.5px" @click="router.push('/portal/process-center')">
                        查看审批单 ({{ n.orderNo }}) →
                      </button>
                    </div>
                  </td>
                  <td>
                    <div class="cell-primary-sm">{{ n.orgName }}</div>
                    <div v-if="n.applicantName" class="cell-sub">申请人：{{ n.applicantName }}</div>
                  </td>
                  <td>
                    <div class="cell-primary-sm">{{ n.systemName || n.route }}</div>
                    <div class="cell-sub">{{ n.route }}</div>
                  </td>
                  <td><code class="net-code">{{ n.port }}</code></td>
                  <td>
                    <span class="net-cert-pill" :class="n.status === 'APPROVED' ? 'ok' : n.status === 'REJECTED' ? 'err' : 'warn'">
                      {{ n.status === 'APPROVED' ? '已审批' : n.status === 'REJECTED' ? '已驳回' : '审批中' }}
                    </span>
                    <div v-if="n.egressRuleId" class="cell-sub" style="color:#047857">已自动加入允许名单</div>
                  </td>
                  <td class="cell-sub">{{ n.createdAt }}</td>
                </tr>
                <tr v-if="!policies.length">
                  <td colspan="6" class="net-empty">暂无网络开通申请单</td>
                </tr>
              </tbody>
            </table>
          </div>
          <PaginationBar v-model:page="policiesPager.page.value" v-model:page-size="policiesPager.pageSize.value" :total="policiesPager.total.value" :page-sizes="policiesPager.pageSizes" />
        </section>
      </template>
    </div>

    <!-- ===================== 弹窗 0：修改外部调用策略（方案 A 防误触确认弹窗） ===================== -->
    <div v-if="showPolicyModal" class="backdrop" @click.self="showPolicyModal = false">
      <div class="modal net-modal" style="max-width:520px">
        <div class="net-modal-head" style="margin-bottom:4px">
          <h3>修改外部调用策略</h3>
          <button class="net-close-btn" @click="showPolicyModal = false">✕</button>
        </div>
        <p class="net-modal-desc" style="font-size:12px;color:#6b7280;margin-bottom:16px">
          仅控制智枢平台向外发起代理转发、导入接口文档或连通测试的目标地址，不影响外部客户端接入本平台。
        </p>

        <div class="net-field-label">1. 允许平台调用范围</div>
        <div class="net-policy-modal-stack">
          <label
            class="net-radio-card"
            :class="{ selected: policyDraft.mode === 'BLOCK_PRIVATE_ALLOW_WHITELIST' }"
            @click.prevent="selectDraftMode('BLOCK_PRIVATE_ALLOW_WHITELIST')"
          >
            <span class="net-radio-dot" :class="{ checked: policyDraft.mode === 'BLOCK_PRIVATE_ALLOW_WHITELIST' }"></span>
            <div class="net-radio-body">
              <div class="net-radio-title">默认安全（推荐）</div>
              <div class="net-radio-desc">公开网站可直接调用，公司内网系统须先加入下方允许名单。</div>
            </div>
          </label>
          <label
            class="net-radio-card"
            :class="{ selected: policyDraft.mode === 'STRICT_WHITELIST_ONLY' }"
            @click.prevent="selectDraftMode('STRICT_WHITELIST_ONLY')"
          >
            <span class="net-radio-dot" :class="{ checked: policyDraft.mode === 'STRICT_WHITELIST_ONLY' }"></span>
            <div class="net-radio-body">
              <div class="net-radio-title">仅限名单内地址（高安全）</div>
              <div class="net-radio-desc">无论是公开网站还是公司内网，只有加入名单的系统才允许平台调用。</div>
            </div>
          </label>
        </div>

        <div class="net-field-label" style="margin-top:16px">2. 调用未允许地址时的处理方式</div>
        <div class="net-radio-stack">
          <label
            class="net-radio-card"
            :class="{ selected: policyDraft.enforcement === 'ENFORCE' }"
            @click.prevent="policyDraft.enforcement = 'ENFORCE'"
          >
            <span class="net-radio-dot" :class="{ checked: policyDraft.enforcement === 'ENFORCE' }"></span>
            <div class="net-radio-body">
              <div class="net-radio-title">直接拦截（推荐）</div>
              <div class="net-radio-desc">未允许地址立即阻断并写审计日志。</div>
            </div>
          </label>
          <label
            class="net-radio-card"
            :class="{ selected: policyDraft.enforcement === 'OBSERVE' }"
            @click.prevent="policyDraft.enforcement = 'OBSERVE'"
          >
            <span class="net-radio-dot" :class="{ checked: policyDraft.enforcement === 'OBSERVE' }"></span>
            <div class="net-radio-body">
              <div class="net-radio-title">灰度试跑（仅提醒）</div>
              <div class="net-radio-desc">先放行并记录告警，确认无误再切回拦截。</div>
            </div>
          </label>
        </div>

        <div
          v-if="policyDraft.mode === 'STRICT_WHITELIST_ONLY' && policyDraftImpact.length"
          class="net-impact-box"
          style="margin-top:14px"
        >
          <div class="net-impact-title">
            注意：当前有 {{ policyDraftImpact.length }} 个三方数据源尚未加入允许名单
          </div>
          <div v-for="s in policyDraftImpact" :key="s.sourceId" class="net-impact-item">
            <div class="cell-primary-sm">{{ s.sourceName }}</div>
            <div class="cell-sub"><code class="net-code-sm">{{ s.baseUrl }}</code></div>
          </div>
          <div v-if="policyDraft.enforcement === 'ENFORCE'" class="cell-sub" style="color:#92400e;margin-top:6px">
            建议先选择「灰度试跑」观察后再切换直接拦截，避免影响现有数据源连通。
          </div>
        </div>

        <div v-else-if="policyDraft.enforcement === 'OBSERVE'" class="net-impact-safe" style="margin-top:14px">
          灰度试跑期间，云主机敏感地址与本机回环地址仍保持严格拦截，底线防护不会降级。
        </div>

        <div class="net-modal-foot">
          <button class="net-btn net-btn-ghost" @click="showPolicyModal = false">取消</button>
          <button class="net-btn net-btn-primary" @click="savePolicyModal">保存并生效</button>
        </div>
      </div>
    </div>

    <!-- ===================== 弹窗 1：智能粘贴 · 添加 / 编辑允许地址 ===================== -->
    <div v-if="showRuleModal" class="backdrop" @click.self="showRuleModal = false">
      <div class="modal net-modal">
        <div class="net-modal-head" style="margin-bottom:4px">
          <h3>{{ ruleForm.id ? '编辑允许平台调用的地址' : '添加允许平台调用的地址' }}</h3>
          <button class="net-close-btn" @click="showRuleModal = false">✕</button>
        </div>
        <p class="net-modal-desc" style="font-size:12px;color:#6b7280;margin-bottom:14px">
          仅控制智枢平台向外发起请求的目标，不影响外部客户端接入本平台。
        </p>

        <div v-if="!ruleForm.id" class="net-smart-box">
          <label class="net-label">直接粘贴平台要调用的外部网址或地址</label>
          <input
            v-model="smartInput"
            class="net-input net-mono"
            placeholder="例如：https://erp.fin.internal:8443/api/v1 或 *.corp.internal 或 10.248.51.0/24"
            @input="parseSmartInput"
          />
          <div v-if="smartError" class="net-inline-err">{{ smartError }}</div>
          <div v-else-if="smartSummary" class="net-inline-ok">{{ smartSummary }}</div>
          <div v-else class="net-hint">直接粘贴完整接口网址即可，系统会自动提取域名、协议和端口。</div>
        </div>

        <div class="net-form-group">
          <label class="net-label">* 系统名称</label>
          <input v-model="ruleForm.ruleName" class="net-input" placeholder="例如：财务 ERP 系统" />
        </div>

        <div class="net-form-group">
          <label class="net-label">备注说明（选填）</label>
          <input v-model="ruleForm.remark" class="net-input" placeholder="简述该系统的用途，方便后续审计识别" />
        </div>

        <button type="button" class="net-collapse-btn" @click="showAdvanced = !showAdvanced">
          <span>{{ showAdvanced ? '▾' : '▸' }}</span>
          <span>高级选项（匹配方式、协议与端口）</span>
          <span v-if="!showAdvanced && ruleForm.targetPattern" class="net-collapse-preview">
            {{ ruleForm.targetPattern }} · {{ protocolLabel(ruleForm.protocol) }} · 端口 {{ ruleForm.allowedPorts }}
          </span>
        </button>

        <div v-if="showAdvanced" class="net-advanced-box">
          <div class="net-grid-2">
            <div class="net-form-group">
              <label class="net-label">* 匹配方式</label>
              <select v-model="ruleForm.matchType" class="net-select-full">
                <option value="EXACT_HOST">单个地址</option>
                <option value="WILDCARD_HOST">整个域名的所有子地址</option>
                <option value="CIDR">公司内网 IP 网段</option>
              </select>
            </div>
            <div class="net-form-group">
              <label class="net-label">* 地址内容</label>
              <input v-model="ruleForm.targetPattern" class="net-input net-mono" placeholder="如 *.corp.internal 或 10.248.51.0/24" />
            </div>
          </div>

          <div class="net-grid-3">
            <div class="net-form-group">
              <label class="net-label">* 访问协议</label>
              <select v-model="ruleForm.protocol" class="net-select-full">
                <option value="HTTPS_ONLY">仅允许加密访问 (HTTPS)</option>
                <option value="HTTP_AND_HTTPS">允许 HTTP 和 HTTPS</option>
              </select>
            </div>
            <div class="net-form-group">
              <label class="net-label">* 允许端口</label>
              <input v-model="ruleForm.allowedPorts" class="net-input net-mono" placeholder="443,8443" />
            </div>
            <div class="net-form-group">
              <label class="net-label">启用状态</label>
              <select v-model="ruleForm.status" class="net-select-full">
                <option value="ENABLED">立即启用</option>
                <option value="DISABLED">暂时停用</option>
              </select>
            </div>
          </div>

          <div class="net-form-group" style="margin-bottom:0">
            <label class="net-label">归属业务或团队（选填）</label>
            <input v-model="ruleForm.scopeApp" class="net-input" placeholder="例如：能力交付中心 / 财务部" />
          </div>
        </div>

        <div class="net-modal-foot">
          <button class="net-btn net-btn-ghost" @click="showRuleModal = false">取消</button>
          <button class="net-btn net-btn-primary" :disabled="Boolean(smartError)" @click="saveRule">
            {{ ruleForm.id ? '保存修改' : '确认添加' }}
          </button>
        </div>
      </div>
    </div>

    <!-- ===================== 弹窗 2：变更影响确认 ===================== -->
    <div v-if="impactModal.open" class="backdrop" @click.self="impactModal.open = false">
      <div class="modal net-modal" style="max-width:480px">
        <div class="net-modal-head">
          <h3>{{ impactModal.title }}</h3>
          <button class="net-close-btn" @click="impactModal.open = false">✕</button>
        </div>
        <p class="net-modal-desc">{{ impactModal.desc }}</p>

        <div v-if="impactModal.affectedSources.length" class="net-impact-box">
          <div class="net-impact-title">
            以下 {{ impactModal.affectedSources.length }} 个数据源当前依赖此访问权限，变更后可能无法继续连接：
          </div>
          <div v-for="s in impactModal.affectedSources" :key="s.sourceId" class="net-impact-item">
            <div class="cell-primary-sm">{{ s.sourceName }}</div>
            <div class="cell-sub">
              <code class="net-code-sm">{{ s.baseUrl }}</code>
              <span v-if="s.publishedMcpCount > 0"> · 关联 {{ s.publishedMcpCount }} 个已发布服务</span>
            </div>
          </div>
        </div>
        <div v-else class="net-impact-safe">
          当前没有正在使用该权限的数据源，操作不会中断已有业务。
        </div>

        <div class="net-modal-foot">
          <button class="net-btn net-btn-ghost" @click="impactModal.open = false">取消</button>
          <button
            v-if="impactModal.action === 'SWITCH_MODE' && impactModal.affectedSources.length"
            class="net-btn net-btn-ghost"
            @click="confirmImpactAction(true)"
          >
            先以灰度试跑模式切换
          </button>
          <button
            class="net-btn"
            :class="impactModal.action === 'DELETE_RULE' ? 'net-btn-danger' : 'net-btn-primary'"
            @click="confirmImpactAction(false)"
          >
            {{ impactModal.confirmLabel }}
          </button>
        </div>
      </div>
    </div>

    <!-- ===================== 弹窗 3：发现待放行数据源 ===================== -->
    <div v-if="showDiscoverModal" class="backdrop" @click.self="showDiscoverModal = false">
      <div class="modal net-modal" style="max-width:560px">
        <div class="net-modal-head">
          <h3>发现待放行的数据源</h3>
          <button class="net-close-btn" @click="showDiscoverModal = false">✕</button>
        </div>
        <p class="net-modal-desc">
          已扫描系统中所有已接入的三方数据源，以下目标地址尚未加入允许调用名单，勾选后可一键放行：
        </p>

        <div v-if="discoverList.length" class="net-discover-list">
          <label v-for="item in discoverList" :key="item.sourceId" class="net-discover-item">
            <input type="checkbox" v-model="selectedDiscoverIds" :value="item.sourceId" />
            <div style="flex:1;min-width:0">
              <div class="cell-primary-sm">{{ item.sourceName }}</div>
              <div class="cell-sub" style="word-break:break-all">原地址：<code class="net-code-sm">{{ item.baseUrl }}</code></div>
              <div class="cell-sub">
                将添加为：<code class="net-code-sm">{{ item.targetPattern }}</code>（{{ protocolLabel(item.protocol) }} · 端口 {{ item.allowedPorts }}）
              </div>
            </div>
          </label>
        </div>
        <div v-else class="net-impact-safe">
          当前所有合规数据源均已被允许访问名单覆盖，无需额外添加。
        </div>

        <div class="net-modal-foot">
          <button class="net-btn net-btn-ghost" @click="showDiscoverModal = false">关闭</button>
          <button
            v-if="discoverList.length"
            class="net-btn net-btn-primary"
            :disabled="!selectedDiscoverIds.length"
            @click="addDiscoveredSources"
          >
            添加选中地址 ({{ selectedDiscoverIds.length }})
          </button>
        </div>
      </div>
    </div>

    <!-- ===================== 弹窗 4：提交网络开通申请 ===================== -->
    <div v-if="showNet" class="backdrop" @click.self="showNet = false">
      <div class="modal net-modal" style="max-width:480px">
        <div class="net-modal-head">
          <h3>提交网络开通申请</h3>
          <button class="net-close-btn" @click="showNet = false">✕</button>
        </div>
        <div style="background:#f8fbff;border:1px solid #dbeafe;color:#1e40af;border-radius:8px;padding:9px 12px;font-size:12px;margin-bottom:14px;line-height:1.5">
          <strong>BPMN 2.0 审批流程</strong>：提交申请 → 运维网络核验 → 技术安全复核 → 在流程中心审批通过后自动加入允许名单
        </div>
        <div class="net-form-group">
          <label class="net-label">* 目标系统名称</label>
          <input v-model="form.systemName" class="net-input" placeholder="例如：财务 ERP 报销系统" />
        </div>
        <div class="net-grid-2">
          <div class="net-form-group">
            <label class="net-label">* 目标域名或服务器 IP</label>
            <input v-model="form.targetPattern" class="net-input net-mono" placeholder="如 erp.fin.internal 或 10.248.55.102" />
          </div>
          <div class="net-form-group">
            <label class="net-label">* 端口</label>
            <input v-model="form.allowedPorts" class="net-input net-mono" placeholder="8443" />
          </div>
        </div>
        <div class="net-grid-2">
          <div class="net-form-group">
            <label class="net-label">* 访问协议</label>
            <select v-model="form.protocol" class="net-select-full">
              <option value="HTTPS_ONLY">仅允许加密访问 (HTTPS)</option>
              <option value="HTTP_AND_HTTPS">允许 HTTP 和 HTTPS</option>
            </select>
          </div>
          <div class="net-form-group">
            <label class="net-label">* 网络平面</label>
            <select v-model="form.plane" class="net-select-full"><option>内网</option><option>IP承载网</option></select>
          </div>
        </div>
        <div class="net-form-group" style="margin-bottom:0">
          <label class="net-label">申请理由（选填）</label>
          <input v-model="form.reason" class="net-input" placeholder="简述业务场景，方便审批人快速确认" />
        </div>
        <div class="net-modal-foot">
          <button class="net-btn net-btn-ghost" @click="showNet = false">取消</button>
          <button class="net-btn net-btn-primary" @click="submitPolicy">提交申请</button>
        </div>
      </div>
    </div>

    <!-- ===================== 弹窗 5：添加 / 编辑 / 更换平台域名与证书 ===================== -->
    <div v-if="showDomainModal" class="backdrop" @click.self="showDomainModal = false">
      <div class="modal net-modal" style="max-width:580px">
        <div class="net-modal-head" style="margin-bottom:4px">
          <h3>
            {{ domainModalMode === 'RENEW' ? '更换 / 续期 HTTPS 证书' : domainForm.id ? '编辑平台域名与证书' : '添加平台域名与证书' }}
          </h3>
          <button class="net-close-btn" @click="showDomainModal = false">✕</button>
        </div>
        <p class="net-modal-desc" style="font-size:12px;color:#6b7280;margin-bottom:14px">
          用于配置外部客户端接入本平台的 HTTPS 域名与证书，支持上传自有证书自动解析到期日，或直接复用平台泛域名证书。
        </p>

        <div class="net-field-label">证书来源方式</div>
        <div class="net-radio-stack" style="margin-bottom:14px">
          <label
            class="net-radio-card"
            :class="{ selected: domainForm.certMode === 'CUSTOM_PEM' }"
            @click.prevent="domainForm.certMode = 'CUSTOM_PEM'"
          >
            <span class="net-radio-dot" :class="{ checked: domainForm.certMode === 'CUSTOM_PEM' }"></span>
            <div class="net-radio-body">
              <div class="net-radio-title">上传自有证书（.pem / .crt）</div>
              <div class="net-radio-desc">自动识别域名、算法与到期日；私钥加密托管。</div>
            </div>
          </label>
          <label
            class="net-radio-card"
            :class="{ selected: domainForm.certMode === 'PLATFORM_WILDCARD' }"
            @click.prevent="domainForm.certMode = 'PLATFORM_WILDCARD'"
          >
            <span class="net-radio-dot" :class="{ checked: domainForm.certMode === 'PLATFORM_WILDCARD' }"></span>
            <div class="net-radio-body">
              <div class="net-radio-title">复用平台泛域名证书</div>
              <div class="net-radio-desc">免上传文件，直接绑定 *.app.corp.internal 证书。</div>
            </div>
          </label>
        </div>

        <!-- 方式 A：上传自有证书 -->
        <div v-if="domainForm.certMode === 'CUSTOM_PEM'" class="net-smart-box">
          <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;margin-bottom:6px;flex-wrap:wrap">
            <label class="net-label" style="margin:0">
              {{ domainModalMode === 'RENEW' ? '* 上传或粘贴新证书内容 (.pem / .crt)' : '上传或粘贴证书内容 (.pem / .crt)' }}
            </label>
            <div style="display:flex;gap:8px;align-items:center">
              <label class="net-file-btn">
                选择证书文件
                <input type="file" accept=".pem,.crt,.cer,.txt" style="display:none" @change="onCertFilePick" />
              </label>
              <button type="button" class="net-link-btn" style="color:#2563eb;font-weight:500" @click="parseCertNow">
                解析证书
              </button>
            </div>
          </div>
          <textarea
            v-model="domainForm.certPem"
            class="net-textarea net-mono"
            rows="4"
            placeholder="-----BEGIN CERTIFICATE-----&#10;粘贴 X.509 证书内容，或点击右上角「选择证书文件」&#10;-----END CERTIFICATE-----"
            @blur="domainForm.certPem.trim() && parseCertNow()"
          ></textarea>
          <div v-if="certParseErr" class="net-inline-err">{{ certParseErr }}</div>
          <div v-else-if="certParsed" class="net-cert-parsed-box">
            <strong>已自动识别证书信息</strong>：
            域名 <code class="net-code-sm">{{ certParsed.domain || '—' }}</code>
            · 算法 <strong>{{ certParsed.algo }}</strong>
            · 有效期至 <strong>{{ certParsed.expireAt }}</strong>（{{ certParsed.daysLeft >= 0 ? `剩 ${certParsed.daysLeft} 天` : `已过期 ${Math.abs(certParsed.daysLeft)} 天` }}）
            <div v-if="certParsed.issuer" style="margin-top:2px;opacity:0.9">签发机构：{{ certParsed.issuer }}</div>
          </div>

          <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;margin:12px 0 6px;flex-wrap:wrap">
            <label class="net-label" style="margin:0">私钥内容 (.key，选填 · AES-256 加密托管)</label>
            <label class="net-file-btn">
              选择私钥文件
              <input type="file" accept=".key,.pem,.txt" style="display:none" @change="onKeyFilePick" />
            </label>
          </div>
          <textarea
            v-model="domainForm.privateKeyPem"
            class="net-textarea net-mono"
            rows="2"
            :placeholder="domainForm.hasPrivateKey ? '当前已加密托管私钥，留空则保持原私钥不变；粘贴新私钥将覆盖更新' : '-----BEGIN PRIVATE KEY-----（选填，保存后仅加密存储、永不明文回显）'"
          ></textarea>
        </div>

        <div class="net-form-group">
          <label class="net-label">* 接入域名</label>
          <input
            v-model="domainForm.domain"
            class="net-input net-mono"
            :placeholder="domainForm.certMode === 'PLATFORM_WILDCARD' ? '例如：crm-00601001.app.corp.internal' : '上传证书后自动识别，或手动填写如 api.corp.internal'"
          />
        </div>

        <div class="net-grid-2">
          <div class="net-form-group" style="margin-bottom:0">
            <label class="net-label">* 绑定应用</label>
            <select v-model="domainForm.appCode" class="net-select-full">
              <option v-for="a in apps" :key="a.appCode" :value="a.appCode">
                {{ a.appCode }} · {{ a.appName }}
              </option>
              <option v-if="!apps.length" value="00601001">00601001 · 能力交付中心</option>
            </select>
          </div>
          <div class="net-form-group" style="margin-bottom:0">
            <label class="net-label">* 后端服务器地址</label>
            <input v-model="domainForm.ip" class="net-input net-mono" placeholder="例如：10.248.51.129:8443" />
          </div>
        </div>

        <div class="net-modal-foot">
          <button class="net-btn net-btn-ghost" @click="showDomainModal = false">取消</button>
          <button class="net-btn net-btn-primary" @click="saveDomain">
            {{ domainModalMode === 'RENEW' ? '确认更换证书' : domainForm.id ? '保存修改' : '确认添加' }}
          </button>
        </div>
      </div>
    </div>

    <!-- ===================== 弹窗 6：删除平台域名确认 ===================== -->
    <div v-if="deleteDomainTarget" class="backdrop" @click.self="deleteDomainTarget = null">
      <div class="modal net-modal" style="max-width:440px">
        <div class="net-modal-head">
          <h3>确认删除域名「{{ deleteDomainTarget.domain }}」？</h3>
          <button class="net-close-btn" @click="deleteDomainTarget = null">✕</button>
        </div>
        <p class="net-modal-desc">
          删除后该接入域名及其托管证书配置将被移除且无法恢复，请确认已无业务客户端通过该域名访问平台。
        </p>
        <div class="net-modal-foot">
          <button class="net-btn net-btn-ghost" @click="deleteDomainTarget = null">取消</button>
          <button class="net-btn net-btn-danger" @click="doDeleteDomain">确认删除</button>
        </div>
      </div>
    </div>

    <!-- ===================== 右侧抽屉 1：测试外部网址能否调用 ===================== -->
    <div v-if="showCheckDrawer" class="net-drawer-backdrop" @click.self="showCheckDrawer = false">
      <div class="net-drawer">
        <div class="net-drawer-head">
          <div class="net-drawer-title-wrap">
            <span class="net-tool-icon blue lg">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><circle cx="11" cy="11" r="8"/><path d="m21 21-4.3-4.3"/><path d="M11 8v6"/><path d="M8 11h6"/></svg>
            </span>
            <div>
              <h3 class="net-drawer-title">测试外部网址能否调用</h3>
              <p class="net-section-desc" style="margin-top:2px">仅做策略预演，不发起真实业务请求。</p>
            </div>
          </div>
          <button class="net-close-btn" @click="showCheckDrawer = false">✕</button>
        </div>

        <div class="net-drawer-body">
          <div class="net-check-bar">
            <input
              v-model="checkUrl"
              class="net-input net-mono"
              style="flex:1;height:38px"
              placeholder="输入要测试的网址，如 https://api.partner.com/v1"
              @keyup.enter="runPrecheck"
            />
            <button class="net-btn net-btn-primary" style="height:38px;padding:0 16px" @click="runPrecheck">立即测试</button>
          </div>

          <div class="net-quick-section">
            <div class="net-field-label" style="margin-bottom:7px">一键填入常见场景</div>
            <div class="net-quick-chips">
              <button type="button" class="net-chip" @click="quickCheck('http://127.0.0.1:8080/api/v1/auth/users')">
                <span class="net-chip-dot err"></span>本机地址
              </button>
              <button type="button" class="net-chip" @click="quickCheck('http://169.254.169.254/latest/meta-data/')">
                <span class="net-chip-dot err"></span>云主机敏感地址
              </button>
              <button type="button" class="net-chip" @click="quickCheck('http://10.248.52.88:8443/api/health')">
                <span class="net-chip-dot warn"></span>未登记的公司内网
              </button>
              <button type="button" class="net-chip" @click="quickCheck('https://10.248.51.129:8443/api/v1/orders')">
                <span class="net-chip-dot ok"></span>已登记的公司网段
              </button>
              <button type="button" class="net-chip" @click="quickCheck('https://api.github.com/repos')">
                <span class="net-chip-dot ok"></span>常见公开网站
              </button>
            </div>
          </div>

          <div v-if="checkResult" class="net-check-result">
            <div
              class="net-verdict"
              :class="checkResult.allowed ? (checkResult.observed ? 'warn' : 'ok') : 'err'"
            >
              <div class="net-verdict-head">
                <svg v-if="checkResult.allowed && !checkResult.observed" class="net-verdict-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                <svg v-else-if="checkResult.allowed && checkResult.observed" class="net-verdict-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M10.29 3.86 1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>
                <svg v-else class="net-verdict-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>
                <div class="net-verdict-title">
                  {{ checkResult.allowed ? (checkResult.observed ? '灰度放行（仅记录提醒）' : '允许平台调用') : '已拦截（禁止调用）' }}
                </div>
              </div>
              <div class="net-verdict-msg">{{ checkResult.message }}</div>
              <div v-if="(checkResult.resolvedIps || []).length" class="net-verdict-ip">
                目标解析地址：<code class="net-verdict-code">{{ checkResult.resolvedIps.join(', ') }}</code>
              </div>
            </div>

            <div v-if="(checkResult.steps || []).length" class="net-steps">
              <div class="net-field-label" style="margin-bottom:10px">逐项检查过程</div>
              <div class="net-timeline">
                <div v-for="(st, idx) in checkResult.steps" :key="idx" class="net-step-row">
                  <span class="net-step-badge" :class="stepStatusClass(st)">
                    <svg v-if="stepStatusClass(st) === 'pass'" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"><polyline points="20 6 9 17 4 12"/></svg>
                    <svg v-else-if="stepStatusClass(st) === 'warn'" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                    <svg v-else viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>
                  </span>
                  <div class="net-step-text">{{ formatStepText(st) }}</div>
                </div>
              </div>
            </div>

            <div v-if="egress.canManage && checkResult.canWhitelist && checkResult.suggestedRule" class="net-whitelist-cta">
              <div class="cell-sub" style="margin-bottom:10px">
                如果这是您信任的外部业务系统，可以直接将其加入允许平台调用名单：
              </div>
              <button class="net-btn net-btn-primary" style="width:100%;height:38px" @click="addFromPrecheck">
                + 一键加入允许调用名单（{{ checkResult.suggestedRule.targetPattern }}）
              </button>
            </div>
          </div>
          <div v-else class="net-check-empty">
            输入任意网址或点击上方快捷场景，即可查看平台如何一步步判定该地址是否允许调用。
          </div>
        </div>
      </div>
    </div>

    <!-- ===================== 右侧抽屉 2：默认安全底线 ===================== -->
    <div v-if="showBaselineDrawer" class="net-drawer-backdrop" @click.self="showBaselineDrawer = false">
      <div class="net-drawer">
        <div class="net-drawer-head">
          <div class="net-drawer-title-wrap">
            <span class="net-tool-icon green lg">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/><path d="m9 12 2 2 4-4"/></svg>
            </span>
            <div>
              <div style="display:flex;align-items:center;gap:8px">
                <h3 class="net-drawer-title">平台默认安全底线</h3>
                <span class="net-cert-pill ok" style="font-size:11px">永久生效</span>
              </div>
              <p class="net-section-desc" style="margin-top:2px">以下 4 项防护始终生效，无法通过名单或灰度模式绕过。</p>
            </div>
          </div>
          <button class="net-close-btn" @click="showBaselineDrawer = false">✕</button>
        </div>

        <div class="net-drawer-body">
          <div class="net-guard-cards">
            <div class="net-guard-card">
              <span class="net-guard-ico">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M22.61 16.95A5 5 0 0 0 18 10h-1.26a8 8 0 0 0-7.05-6M5 5a8 8 0 0 0 4 15h9a5 5 0 0 0 1.7-.3"/><line x1="1" y1="1" x2="23" y2="23"/></svg>
              </span>
              <div class="net-guard-body">
                <div class="net-guard-head">
                  <span class="cell-primary-sm">禁止访问云主机内部敏感地址</span>
                  <span class="net-guard-tag ok">始终拦截</span>
                </div>
                <p class="cell-sub" style="margin:4px 0 0">永久拦截云平台元数据接口及无效全零地址，防止服务器身份凭据泄露。</p>
              </div>
            </div>

            <div class="net-guard-card">
              <span class="net-guard-ico">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="2" y="3" width="20" height="14" rx="2"/><line x1="8" y1="21" x2="16" y2="21"/><line x1="12" y1="17" x2="12" y2="21"/></svg>
              </span>
              <div class="net-guard-body">
                <div class="net-guard-head">
                  <span class="cell-primary-sm">禁止访问平台本机及回环服务</span>
                  <span class="net-guard-tag" :class="egress.envBaseline?.allowLoopback ? 'warn' : 'ok'">
                    {{ egress.envBaseline?.allowLoopback ? '测试已临时开启' : '已关闭（安全）' }}
                  </span>
                </div>
                <p class="cell-sub" style="margin:4px 0 0">默认阻断指向平台本机与内部管理端口的探测请求，防止借代理访问内部服务。</p>
              </div>
            </div>

            <div class="net-guard-card">
              <span class="net-guard-ico">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><polyline points="15 14 20 9 15 4"/><path d="M4 20v-7a4 4 0 0 1 4-4h12"/></svg>
              </span>
              <div class="net-guard-body">
                <div class="net-guard-head">
                  <span class="cell-primary-sm">禁止自动跳转至其他未知网站</span>
                  <span class="net-guard-tag ok">已禁用跳转</span>
                </div>
                <p class="cell-sub" style="margin:4px 0 0">外部接口返回重定向跳转时立即中止，避免携带加密账号密码跳转至不受信任的地址。</p>
              </div>
            </div>

            <div class="net-guard-card">
              <span class="net-guard-ico">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M12 2v4"/><path d="m16.24 7.76 2.83-2.83"/><path d="M20 12h2"/><path d="M12 12 8.5 8.5"/><circle cx="12" cy="12" r="9"/></svg>
              </span>
              <div class="net-guard-body">
                <div class="net-guard-head">
                  <span class="cell-primary-sm">限制单次响应体积与等待时长</span>
                  <span class="net-guard-tag neutral">
                    ≤ {{ Math.round((egress.envBaseline?.maxProxyBytes || 2097152) / 1048576) }}MB · 20s
                  </span>
                </div>
                <p class="cell-sub" style="margin:4px 0 0">
                  单次调用返回上限 {{ Math.round((egress.envBaseline?.maxProxyBytes || 2097152) / 1048576) }} MB（超时 20 秒），接口文档导入上限 {{ Math.round((egress.envBaseline?.maxOpenApiBytes || 5242880) / 1048576) }} MB，防止超大报文耗尽内存。
                </p>
              </div>
            </div>

            <div v-if="envWhitelistLabel !== '未配置'" class="net-guard-card">
              <span class="net-guard-ico">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>
              </span>
              <div class="net-guard-body">
                <div class="net-guard-head">
                  <span class="cell-primary-sm">部署级预设放行范围</span>
                  <span class="net-guard-tag neutral">运维预置</span>
                </div>
                <p class="cell-sub" style="margin:4px 0 0">已额外放行：<code class="net-code-sm">{{ envWhitelistLabel }}</code></p>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </ConsoleShell>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onBeforeUnmount, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import ConsoleShell from "../components/ConsoleShell.vue";
import { api, toast } from "../api.js";
import PaginationBar from "../components/PaginationBar.vue";
import { usePagination } from "../composables/usePagination.js";

const route = useRoute();
const router = useRouter();

const activeTab = ref("egress");
const domains = ref([]);
const policies = ref([]);
const apps = ref([]);
const showNet = ref(false);
const form = reactive({
  systemName: "",
  targetPattern: "10.248.55.102",
  allowedPorts: "8443",
  protocol: "HTTPS_ONLY",
  plane: "内网",
  reason: "",
});

// Domain & TLS cert modal state
const showDomainModal = ref(false);
const domainModalMode = ref("CREATE"); // CREATE | EDIT | RENEW
const certParsed = ref(null);
const certParseErr = ref("");
const deleteDomainTarget = ref(null);
const domainForm = reactive({
  id: "",
  domain: "",
  appCode: "00601001",
  ip: "",
  certMode: "CUSTOM_PEM",
  certPem: "",
  privateKeyPem: "",
  hasPrivateKey: false,
});

const egress = reactive({
  mode: "BLOCK_PRIVATE_ALLOW_WHITELIST",
  enforcement: "ENFORCE",
  rules: [],
  enabledRuleCount: 0,
  totalRuleCount: 0,
  blockedCount: 0,
  observedCount: 0,
  unmanagedSourceCount: 0,
  envBaseline: {},
  canManage: false,
});

const searchKeyword = ref("");
const statusFilter = ref("ALL");
const openPopoverId = ref("");

// Add / Edit Rule modal
const showRuleModal = ref(false);
const showAdvanced = ref(false);
const smartInput = ref("");
const smartSummary = ref("");
const smartError = ref("");
const ruleForm = reactive({
  id: "",
  ruleName: "",
  matchType: "EXACT_HOST",
  targetPattern: "",
  protocol: "HTTPS_ONLY",
  allowedPorts: "443,8443",
  scopeApp: "",
  status: "ENABLED",
  remark: "",
});

// Policy Edit Modal (Scheme A)
const showPolicyModal = ref(false);
const policyDraft = reactive({
  mode: "BLOCK_PRIVATE_ALLOW_WHITELIST",
  enforcement: "ENFORCE",
});
const policyDraftImpact = ref([]);

// Impact confirmation modal
const impactModal = reactive({
  open: false,
  action: "",
  targetMode: "",
  rule: null,
  title: "",
  desc: "",
  confirmLabel: "确认",
  affectedSources: [],
});

// Discover unmanaged sources modal
const showDiscoverModal = ref(false);
const discoverList = ref([]);
const selectedDiscoverIds = ref([]);

// Drawers
const showCheckDrawer = ref(false);
const showBaselineDrawer = ref(false);
const checkUrl = ref("http://10.248.52.88:8443/api/health");
const checkResult = ref(null);

const envWhitelistLabel = computed(() => {
  const hosts = egress.envBaseline?.allowedHosts || [];
  const cidrs = egress.envBaseline?.allowedCidrs || [];
  const all = [...hosts, ...cidrs];
  return all.length ? all.join(", ") : "未配置";
});

const filteredRules = computed(() => {
  const kw = searchKeyword.value.trim().toLowerCase();
  return (egress.rules || []).filter((r) => {
    if (statusFilter.value !== "ALL" && r.status !== statusFilter.value) return false;
    if (!kw) return true;
    return (
      (r.ruleName || "").toLowerCase().includes(kw) ||
      (r.targetPattern || "").toLowerCase().includes(kw) ||
      (r.remark || "").toLowerCase().includes(kw) ||
      (r.scopeApp || "").toLowerCase().includes(kw)
    );
  });
});

const rulesPager = usePagination(filteredRules, { pageSize: 10 });
const domainsPager = usePagination(domains, { pageSize: 8, pageSizes: [8, 16, 32] });
const policiesPager = usePagination(policies, { pageSize: 10 });
watch([searchKeyword, statusFilter], () => rulesPager.resetPage());

function matchTypeLabel(mt) {
  if (mt === "WILDCARD_HOST") return "整个域名的所有子地址";
  if (mt === "CIDR") return "公司内网 IP 网段";
  return "单个地址";
}

function protocolLabel(p) {
  return p === "HTTP_AND_HTTPS" ? "HTTP / HTTPS" : "仅加密 HTTPS";
}

function stepStatusClass(st) {
  const s = typeof st === "string" ? st : (st?.status || "");
  if (s.startsWith("❌") || s === "BLOCK") return "block";
  if (s.startsWith("⚠") || s === "WARN") return "warn";
  return "pass";
}

function formatStepText(st) {
  if (typeof st !== "string") return `${st?.label || ""} ${st?.detail || ""}`.trim();
  return st.replace(/^[✓⚠❌]\s*/, "");
}

function toggleLinkedPopover(id) {
  openPopoverId.value = openPopoverId.value === id ? "" : id;
}

function closePopoverOnOutside() {
  openPopoverId.value = "";
}

async function load() {
  const [netRes, egRes] = await Promise.all([
    api("/api/v1/console/network"),
    api("/api/v1/console/network/egress"),
  ]);
  domains.value = netRes.domains || [];
  policies.value = netRes.netPolicies || [];
  apps.value = netRes.apps || [];
  egress.mode = egRes.mode || "BLOCK_PRIVATE_ALLOW_WHITELIST";
  egress.enforcement = egRes.enforcement || "ENFORCE";
  egress.rules = egRes.rules || [];
  egress.enabledRuleCount = egRes.enabledRuleCount || 0;
  egress.totalRuleCount = egRes.totalRuleCount || 0;
  egress.blockedCount = egRes.blockedCount || 0;
  egress.observedCount = egRes.observedCount || 0;
  egress.unmanagedSourceCount = egRes.unmanagedSourceCount || 0;
  egress.envBaseline = egRes.envBaseline || {};
  egress.canManage = Boolean(egRes.canManage);
}

async function openPolicyModal() {
  policyDraft.mode = egress.mode;
  policyDraft.enforcement = egress.enforcement;
  policyDraftImpact.value = [];
  showPolicyModal.value = true;
  if (policyDraft.mode === "STRICT_WHITELIST_ONLY") {
    await refreshPolicyDraftImpact();
  }
}

async function selectDraftMode(nextMode) {
  policyDraft.mode = nextMode;
  if (nextMode === "STRICT_WHITELIST_ONLY") {
    await refreshPolicyDraftImpact();
  } else {
    policyDraftImpact.value = [];
  }
}

async function refreshPolicyDraftImpact() {
  try {
    const impact = await api("/api/v1/console/network/egress/impact", {
      method: "POST",
      body: { action: "SWITCH_MODE", targetMode: "STRICT_WHITELIST_ONLY" },
    });
    policyDraftImpact.value = impact.affectedSources || [];
  } catch {
    policyDraftImpact.value = [];
  }
}

async function savePolicyModal() {
  showPolicyModal.value = false;
  await applyModeChange(policyDraft.mode, policyDraft.enforcement);
}

async function requestSwitchMode(nextMode) {
  if (egress.mode === nextMode) return;
  if (nextMode === "STRICT_WHITELIST_ONLY") {
    try {
      const impact = await api("/api/v1/console/network/egress/impact", {
        method: "POST",
        body: { action: "SWITCH_MODE", targetMode: nextMode },
      });
      if ((impact.affectedCount || 0) > 0) {
        impactModal.action = "SWITCH_MODE";
        impactModal.targetMode = nextMode;
        impactModal.rule = null;
        impactModal.title = "确认切换为「仅限名单内地址」？";
        impactModal.desc = "开启后，未在下方名单内的公开网站和内网地址都将被拒绝访问。";
        impactModal.confirmLabel = "仍然直接切换";
        impactModal.affectedSources = impact.affectedSources || [];
        impactModal.open = true;
        return;
      }
    } catch (e) {
      toast(e.message);
      return;
    }
  }
  await applyModeChange(nextMode, egress.enforcement);
}

async function switchEnforcement(nextEnf) {
  if (egress.enforcement === nextEnf) return;
  await applyModeChange(egress.mode, nextEnf);
}

async function applyModeChange(mode, enforcement) {
  try {
    const r = await api("/api/v1/console/network/egress/mode", {
      method: "PUT",
      body: { mode, enforcement },
    });
    toast("✓ " + r.message);
    await load();
    if (checkResult.value) await runPrecheck();
  } catch (e) {
    toast(e.message);
  }
}

function parseSmartInput() {
  smartError.value = "";
  smartSummary.value = "";
  const raw = smartInput.value.trim();
  if (!raw) return;

  const lower = raw.toLowerCase();
  const forbidden = ["169.254.169.254", "100.100.100.200", "metadata.google.internal", "127.0.0.1", "localhost", "0.0.0.0", "[::1]"];
  if (forbidden.some((f) => lower.includes(f))) {
    smartError.value = "该地址属于平台安全底线（云主机敏感地址或本机地址），出于安全考虑无法加入允许名单。";
    return;
  }

  // Case 1: Wildcard domain e.g. *.corp.internal
  if (raw.startsWith("*.")) {
    ruleForm.matchType = "WILDCARD_HOST";
    ruleForm.targetPattern = raw.toLowerCase();
    ruleForm.protocol = "HTTPS_ONLY";
    ruleForm.allowedPorts = "443,8443";
    if (!ruleForm.ruleName.trim()) ruleForm.ruleName = raw.slice(2);
    smartSummary.value = `已自动识别：允许通过加密 HTTPS 访问 ${ruleForm.targetPattern} 下的所有子地址（端口 443, 8443）`;
    return;
  }

  // Case 2: CIDR e.g. 10.248.51.0/24
  if (/^\d{1,3}(\.\d{1,3}){3}\/\d{1,2}$/.test(raw)) {
    ruleForm.matchType = "CIDR";
    ruleForm.targetPattern = raw;
    ruleForm.protocol = "HTTPS_ONLY";
    ruleForm.allowedPorts = "443,8443";
    if (!ruleForm.ruleName.trim()) ruleForm.ruleName = `内网网段 ${raw}`;
    smartSummary.value = `已自动识别：允许通过加密 HTTPS 访问 IP 网段 ${raw}（端口 443, 8443）`;
    return;
  }

  // Case 3: Full URL or bare host[:port]
  let urlStr = raw;
  if (!/^https?:\/\//i.test(urlStr)) {
    urlStr = "https://" + urlStr;
  }
  try {
    const u = new URL(urlStr);
    const host = u.hostname.toLowerCase();
    if (!host) return;
    if (forbidden.some((f) => host === f || host.startsWith("127."))) {
      smartError.value = "该地址属于平台安全底线，无法加入允许名单。";
      return;
    }
    const isHttps = u.protocol === "https:";
    const port = u.port || (isHttps ? "443" : "80");
    ruleForm.matchType = /^\d{1,3}(\.\d{1,3}){3}$/.test(host) ? "CIDR" : "EXACT_HOST";
    ruleForm.targetPattern = ruleForm.matchType === "CIDR" ? `${host}/32` : host;
    ruleForm.protocol = isHttps ? "HTTPS_ONLY" : "HTTP_AND_HTTPS";
    ruleForm.allowedPorts = port;
    if (!ruleForm.ruleName.trim()) ruleForm.ruleName = host;
    smartSummary.value = `已自动识别：允许通过 ${isHttps ? "加密 HTTPS" : "HTTP / HTTPS"} 访问 ${ruleForm.targetPattern}（端口 ${port}）`;
  } catch {
    smartError.value = "未能识别该地址格式，请粘贴完整网址或展开下方高级选项手动填写。";
  }
}

function openRuleModal(r, prefill = null) {
  smartInput.value = "";
  smartSummary.value = "";
  smartError.value = "";
  if (r) {
    ruleForm.id = r.id;
    ruleForm.ruleName = r.ruleName || "";
    ruleForm.matchType = r.matchType || "EXACT_HOST";
    ruleForm.targetPattern = r.targetPattern || "";
    ruleForm.protocol = r.protocol || "HTTPS_ONLY";
    ruleForm.allowedPorts = r.allowedPorts || "443,8443";
    ruleForm.scopeApp = r.scopeApp || "";
    ruleForm.status = r.status || "ENABLED";
    ruleForm.remark = r.remark || "";
    showAdvanced.value = true;
  } else {
    ruleForm.id = "";
    ruleForm.ruleName = prefill?.ruleName || "";
    ruleForm.matchType = prefill?.matchType || "EXACT_HOST";
    ruleForm.targetPattern = prefill?.targetPattern || "";
    ruleForm.protocol = prefill?.protocol || "HTTPS_ONLY";
    ruleForm.allowedPorts = prefill?.allowedPorts || "443,8443";
    ruleForm.scopeApp = prefill?.scopeApp || "";
    ruleForm.status = "ENABLED";
    ruleForm.remark = prefill?.remark || "";
    showAdvanced.value = false;
    if (prefill?.rawUrl) {
      smartInput.value = prefill.rawUrl;
      parseSmartInput();
      if (prefill.ruleName) ruleForm.ruleName = prefill.ruleName;
    } else if (prefill?.targetPattern) {
      smartInput.value = prefill.targetPattern;
      smartSummary.value = `已自动填充：${prefill.targetPattern}（${protocolLabel(ruleForm.protocol)} · 端口 ${ruleForm.allowedPorts}）`;
    }
  }
  showRuleModal.value = true;
}

async function saveRule() {
  if (!ruleForm.ruleName.trim() || !ruleForm.targetPattern.trim()) {
    toast("请先粘贴网址或填写系统名称与地址内容");
    return;
  }
  try {
    const r = ruleForm.id
      ? await api(`/api/v1/console/network/egress/rules/${ruleForm.id}`, { method: "PUT", body: { ...ruleForm } })
      : await api("/api/v1/console/network/egress/rules", { method: "POST", body: { ...ruleForm } });
    showRuleModal.value = false;
    toast("✓ " + r.message);
    await load();
    if (checkResult.value) await runPrecheck();
  } catch (e) {
    toast(e.message);
  }
}

async function requestToggleRule(r) {
  if (r.status !== "ENABLED") {
    try {
      const res = await api(`/api/v1/console/network/egress/rules/${r.id}`, { method: "PUT", body: { status: "ENABLED" } });
      toast("✓ " + res.message);
      await load();
      if (checkResult.value) await runPrecheck();
    } catch (e) {
      toast(e.message);
    }
    return;
  }
  try {
    const impact = await api("/api/v1/console/network/egress/impact", {
      method: "POST",
      body: { action: "DISABLE_RULE", ruleId: r.id },
    });
    impactModal.action = "DISABLE_RULE";
    impactModal.rule = r;
    impactModal.title = `确认停用「${r.ruleName}」？`;
    impactModal.desc = `停用后，平台将不再按此规则放行 ${r.targetPattern}。`;
    impactModal.confirmLabel = "确认停用";
    impactModal.affectedSources = impact.affectedSources || [];
    impactModal.open = true;
  } catch (e) {
    toast(e.message);
  }
}

async function requestDeleteRule(r) {
  try {
    const impact = await api("/api/v1/console/network/egress/impact", {
      method: "POST",
      body: { action: "DELETE_RULE", ruleId: r.id },
    });
    impactModal.action = "DELETE_RULE";
    impactModal.rule = r;
    impactModal.title = `确认删除「${r.ruleName}」？`;
    impactModal.desc = `删除后不可恢复，地址 ${r.targetPattern} 将从允许名单中移除。`;
    impactModal.confirmLabel = "确认删除";
    impactModal.affectedSources = impact.affectedSources || [];
    impactModal.open = true;
  } catch (e) {
    toast(e.message);
  }
}

async function confirmImpactAction(useObserve = false) {
  impactModal.open = false;
  try {
    if (impactModal.action === "SWITCH_MODE") {
      await applyModeChange(impactModal.targetMode, useObserve ? "OBSERVE" : egress.enforcement);
    } else if (impactModal.action === "DISABLE_RULE" && impactModal.rule) {
      const res = await api(`/api/v1/console/network/egress/rules/${impactModal.rule.id}`, {
        method: "PUT",
        body: { status: "DISABLED" },
      });
      toast("✓ " + res.message);
      await load();
    } else if (impactModal.action === "DELETE_RULE" && impactModal.rule) {
      const res = await api(`/api/v1/console/network/egress/rules/${impactModal.rule.id}`, { method: "DELETE" });
      toast("✓ " + res.message);
      await load();
    }
    if (checkResult.value) await runPrecheck();
  } catch (e) {
    toast(e.message);
  }
}

async function openDiscoverModal() {
  try {
    const res = await api("/api/v1/console/network/egress/discover-sources");
    discoverList.value = res.items || [];
    selectedDiscoverIds.value = discoverList.value.map((x) => x.sourceId);
    showDiscoverModal.value = true;
  } catch (e) {
    toast(e.message);
  }
}

async function addDiscoveredSources() {
  const chosen = discoverList.value.filter((x) => selectedDiscoverIds.value.includes(x.sourceId));
  let ok = 0;
  for (const item of chosen) {
    try {
      await api("/api/v1/console/network/egress/rules", {
        method: "POST",
        body: {
          ruleName: item.ruleName || item.sourceName,
          matchType: item.matchType,
          targetPattern: item.targetPattern,
          protocol: item.protocol,
          allowedPorts: item.allowedPorts,
          scopeApp: item.sourceName,
          sourceRef: "DATA_SOURCE",
          status: "ENABLED",
          remark: `由已接入数据源「${item.sourceName}」自动发现`,
        },
      });
      ok++;
    } catch (e) {
      toast(e.message);
    }
  }
  showDiscoverModal.value = false;
  if (ok > 0) toast(`✓ 已添加 ${ok} 条数据源地址至允许访问名单`);
  await load();
}

function openCheckDrawer() {
  showCheckDrawer.value = true;
}

async function runPrecheck() {
  if (!checkUrl.value.trim()) {
    toast("请输入要测试的网址");
    return;
  }
  try {
    checkResult.value = await api("/api/v1/console/network/egress/check", {
      method: "POST",
      body: { url: checkUrl.value.trim(), recordAudit: false },
    });
  } catch (e) {
    toast(e.message);
  }
}

async function quickCheck(url) {
  checkUrl.value = url;
  await runPrecheck();
}

function addFromPrecheck() {
  const sug = checkResult.value?.suggestedRule;
  if (!sug) return;
  showCheckDrawer.value = false;
  openRuleModal(null, { ...sug, rawUrl: checkUrl.value.trim() });
}

function openDomainModal(d, mode = "CREATE") {
  domainModalMode.value = mode;
  certParsed.value = null;
  certParseErr.value = "";
  if (d) {
    domainForm.id = d.id;
    domainForm.domain = d.domain || "";
    domainForm.appCode = d.appCode || apps.value[0]?.appCode || "00601001";
    domainForm.ip = d.ip || "";
    domainForm.certMode = mode === "RENEW" ? "CUSTOM_PEM" : (d.certMode || "PLATFORM_WILDCARD");
    domainForm.certPem = "";
    domainForm.privateKeyPem = "";
    domainForm.hasPrivateKey = Boolean(d.hasPrivateKey);
  } else {
    domainForm.id = "";
    domainForm.domain = "";
    domainForm.appCode = apps.value[0]?.appCode || "00601001";
    domainForm.ip = "";
    domainForm.certMode = "CUSTOM_PEM";
    domainForm.certPem = "";
    domainForm.privateKeyPem = "";
    domainForm.hasPrivateKey = false;
  }
  showDomainModal.value = true;
}

async function onCertFilePick(e) {
  const f = e.target?.files?.[0];
  if (!f) return;
  domainForm.certPem = await f.text();
  e.target.value = "";
  await parseCertNow();
}

async function onKeyFilePick(e) {
  const f = e.target?.files?.[0];
  if (!f) return;
  domainForm.privateKeyPem = await f.text();
  e.target.value = "";
  toast(`已读取私钥文件 ${f.name}，保存后将自动加密托管`);
}

async function parseCertNow() {
  certParsed.value = null;
  certParseErr.value = "";
  if (!domainForm.certPem.trim()) {
    certParseErr.value = "请先上传或粘贴证书内容";
    return;
  }
  try {
    const res = await api("/api/v1/console/network/domains/parse-cert", {
      method: "POST",
      body: { certPem: domainForm.certPem.trim() },
    });
    certParsed.value = res;
    if (!domainForm.domain.trim() && res.domain) {
      domainForm.domain = res.domain;
    }
  } catch (e) {
    certParseErr.value = e.message || "证书解析失败，请确认格式为 X.509 PEM/CRT";
  }
}

async function saveDomain() {
  if (domainModalMode.value === "RENEW" && domainForm.certMode === "CUSTOM_PEM" && !domainForm.certPem.trim()) {
    toast("请上传或粘贴新的证书文件内容");
    return;
  }
  if (!domainForm.domain.trim() || !domainForm.ip.trim()) {
    toast("请填写接入域名和后端服务器地址");
    return;
  }
  const appObj = apps.value.find((a) => a.appCode === domainForm.appCode);
  const payload = {
    domain: domainForm.domain.trim(),
    appCode: domainForm.appCode,
    appName: appObj?.appName || "",
    ip: domainForm.ip.trim(),
    certMode: domainForm.certMode,
    certPem: domainForm.certMode === "CUSTOM_PEM" ? domainForm.certPem.trim() : "",
    privateKeyPem: domainForm.certMode === "CUSTOM_PEM" ? domainForm.privateKeyPem.trim() : "",
  };
  try {
    const r = domainForm.id
      ? await api(`/api/v1/console/network/domains/${domainForm.id}`, { method: "PUT", body: payload })
      : await api("/api/v1/console/network/domains", { method: "POST", body: payload });
    showDomainModal.value = false;
    toast("✓ " + r.message);
    await load();
  } catch (e) {
    toast(e.message);
  }
}

function confirmDeleteDomain(d) {
  deleteDomainTarget.value = d;
}

async function doDeleteDomain() {
  if (!deleteDomainTarget.value) return;
  try {
    const r = await api(`/api/v1/console/network/domains/${deleteDomainTarget.value.id}`, { method: "DELETE" });
    deleteDomainTarget.value = null;
    toast("✓ " + r.message);
    await load();
  } catch (e) {
    toast(e.message);
  }
}

async function submitPolicy() {
  if (!form.targetPattern.trim()) {
    toast("请填写需要开通的目标域名或服务器 IP");
    return;
  }
  try {
    const r = await api("/api/v1/console/net-policies", { method: "POST", body: form });
    showNet.value = false;
    form.systemName = "";
    form.reason = "";
    toast("✓ " + r.message);
    await load();
  } catch (e) {
    toast(e.message);
  }
}

function handleRoutePrefill() {
  const addUrl = typeof route.query.addUrl === "string" ? route.query.addUrl.trim() : "";
  const addName = typeof route.query.addName === "string" ? route.query.addName.trim() : "";
  if (addUrl) {
    activeTab.value = "egress";
    openRuleModal(null, { rawUrl: addUrl, ruleName: addName });
    router.replace({ path: route.path, query: {} });
  }
}

watch(() => route.query.addUrl, handleRoutePrefill);

onMounted(async () => {
  document.addEventListener("click", closePopoverOnOutside);
  await load();
  handleRoutePrefill();
});

onBeforeUnmount(() => {
  document.removeEventListener("click", closePopoverOnOutside);
});
</script>

<style scoped>
.net-page {
  background: #ffffff;
  border: 1px solid #e5e7eb;
  border-radius: 10px;
  padding: 24px 28px 28px;
  color: #111827;
}
.net-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 18px;
}
.net-title {
  margin: 0;
  font-size: 21px;
  font-weight: 700;
  color: #111827;
  letter-spacing: -0.01em;
}
.net-subtitle {
  margin: 4px 0 0;
  font-size: 13px;
  color: #6b7280;
}
.net-header-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  padding-top: 4px;
}
.net-link-btn {
  border: none;
  background: transparent;
  color: #374151;
  font-size: 12.5px;
  padding: 4px 6px;
  border-radius: 6px;
  cursor: pointer;
}
.net-link-btn:hover {
  background: #f3f4f6;
  color: #111827;
}
.net-dot-sep {
  color: #d1d5db;
  font-size: 12px;
}
.net-num-danger { color: #dc2626; }
.net-num-warn { color: #b45309; }

.net-tabs {
  display: flex;
  gap: 24px;
  border-bottom: 1px solid #e5e7eb;
  margin-bottom: 24px;
}
.net-tab {
  position: relative;
  border: none;
  background: transparent;
  padding: 10px 2px 11px;
  font-size: 13.5px;
  font-weight: 500;
  color: #6b7280;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.net-tab:hover { color: #111827; }
.net-tab.active {
  color: #111827;
  font-weight: 600;
}
.net-tab.active::after {
  content: "";
  position: absolute;
  left: 0;
  right: 0;
  bottom: -1px;
  height: 2px;
  background: #2563eb;
}
.net-tab-count {
  font-size: 11.5px;
  color: #6b7280;
  background: #f3f4f6;
  padding: 1px 7px;
  border-radius: 999px;
}
.net-tab.active .net-tab-count {
  background: #eff6ff;
  color: #1d4ed8;
}

.net-section {
  padding-bottom: 24px;
  margin-bottom: 24px;
  border-bottom: 1px solid #e5e7eb;
}
.net-section-last {
  padding-bottom: 0;
  margin-bottom: 0;
  border-bottom: none;
}

.net-split {
  display: grid;
  grid-template-columns: 276px 1fr;
  gap: 28px;
  align-items: start;
}
@media (max-width: 860px) {
  .net-split { grid-template-columns: 1fr; gap: 14px; }
}
.net-section-title {
  margin: 0 0 6px;
  font-size: 14.5px;
  font-weight: 600;
  color: #111827;
}
.net-section-desc {
  margin: 0;
  font-size: 12.5px;
  color: #6b7280;
  line-height: 1.55;
}
.net-field-label {
  font-size: 12px;
  font-weight: 600;
  color: #374151;
  margin-bottom: 8px;
}

.net-radio-stack {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}
@media (max-width: 760px) {
  .net-radio-stack { grid-template-columns: 1fr; }
}
.net-radio-card {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 12px 14px;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #ffffff;
  cursor: pointer;
  transition: border-color 0.15s, background-color 0.15s;
}
.net-radio-card:hover:not(.disabled) {
  border-color: #cbd5e1;
  background: #f9fafb;
}
.net-radio-card.selected {
  border-color: #2563eb;
  background: #f8fbff;
}
.net-radio-card.disabled {
  cursor: default;
  opacity: 0.85;
}
.net-radio-dot {
  width: 16px;
  height: 16px;
  border-radius: 50%;
  border: 1.5px solid #cbd5e1;
  margin-top: 2px;
  flex-shrink: 0;
  position: relative;
}
.net-radio-dot.checked {
  border-color: #2563eb;
}
.net-radio-dot.checked::after {
  content: "";
  position: absolute;
  inset: 3px;
  border-radius: 50%;
  background: #2563eb;
}
.net-radio-title {
  font-size: 13.5px;
  font-weight: 600;
  color: #111827;
}
.net-radio-desc {
  font-size: 12px;
  color: #6b7280;
  margin-top: 3px;
  line-height: 1.5;
}

.net-segment-row {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.net-seg-btn {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 7px 13px;
  border: 1px solid #e5e7eb;
  border-radius: 7px;
  background: #ffffff;
  color: #374151;
  font-size: 12.5px;
  font-weight: 500;
  cursor: pointer;
}
.net-seg-btn:hover:not(:disabled) { background: #f9fafb; }
.net-seg-btn.active {
  border-color: #2563eb;
  background: #f8fbff;
  color: #1d4ed8;
  font-weight: 600;
}
.net-seg-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #d1d5db;
}
.net-seg-dot.active { background: #2563eb; }
.net-seg-dot.warn.active { background: #d97706; }

.net-observe-banner {
  margin-top: 12px;
  padding: 10px 14px;
  border-radius: 8px;
  background: #fffbeb;
  border: 1px solid #fde68a;
  color: #92400e;
  font-size: 12.5px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.net-banner-action {
  border: 1px solid #fcd34d;
  background: #ffffff;
  color: #92400e;
  font-size: 12px;
  font-weight: 600;
  padding: 4px 10px;
  border-radius: 6px;
  cursor: pointer;
  white-space: nowrap;
}
.net-banner-action:hover { background: #fef3c7; }

.net-list-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: 14px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}
.net-list-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
}
.net-muted-count {
  font-size: 12px;
  color: #6b7280;
}
.net-toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.net-input, .net-select, .net-select-full {
  height: 34px;
  padding: 0 10px;
  border: 1px solid #d1d5db;
  border-radius: 7px;
  font-size: 12.5px;
  color: #111827;
  background: #ffffff;
  outline: none;
}
.net-input:focus, .net-select:focus, .net-select-full:focus {
  border-color: #2563eb;
}
.net-search { width: 200px; }
.net-select-full { width: 100%; }
.net-mono { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; }

.net-btn {
  height: 34px;
  padding: 0 13px;
  border-radius: 7px;
  font-size: 12.5px;
  font-weight: 500;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  border: 1px solid transparent;
  white-space: nowrap;
}
.net-btn:disabled { opacity: 0.5; cursor: not-allowed; }
.net-btn-primary {
  background: #2563eb;
  color: #ffffff;
}
.net-btn-primary:hover:not(:disabled) { background: #1d4ed8; }
.net-btn-ghost {
  background: #ffffff;
  color: #374151;
  border-color: #d1d5db;
}
.net-btn-ghost:hover:not(:disabled) { background: #f9fafb; }
.net-btn-danger {
  background: #dc2626;
  color: #ffffff;
}
.net-btn-danger:hover:not(:disabled) { background: #b91c1c; }

.net-badge-num {
  background: #eff6ff;
  color: #1d4ed8;
  font-size: 11px;
  font-weight: 700;
  padding: 0 6px;
  border-radius: 999px;
}

.net-table-wrap {
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  overflow: visible;
}
.net-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}
.net-table th {
  text-align: left;
  padding: 10px 14px;
  font-size: 12px;
  font-weight: 600;
  color: #6b7280;
  background: #f9fafb;
  border-bottom: 1px solid #e5e7eb;
}
.net-table td {
  padding: 13px 14px;
  border-bottom: 1px solid #f3f4f6;
  vertical-align: middle;
}
.net-table tbody tr:last-child td { border-bottom: none; }
.net-table tbody tr:hover { background: #fafafa; }
.net-table tbody tr.row-muted { opacity: 0.62; }

.cell-primary { font-weight: 600; color: #111827; font-size: 13.5px; }
.cell-primary-sm { font-weight: 500; color: #111827; font-size: 12.5px; }
.cell-sub { font-size: 12px; color: #6b7280; margin-top: 2px; line-height: 1.45; }
.cell-muted { font-size: 12px; color: #9ca3af; }
.net-code {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12.5px;
  color: #111827;
  background: #f3f4f6;
  padding: 2px 6px;
  border-radius: 5px;
}
.net-code-sm {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 11.5px;
  color: #374151;
}

.net-linked-btn {
  border: none;
  background: transparent;
  color: #2563eb;
  font-size: 12.5px;
  font-weight: 500;
  padding: 2px 4px;
  cursor: pointer;
}
.net-linked-btn:hover { text-decoration: underline; }
.net-popover {
  position: absolute;
  top: calc(100% - 6px);
  left: 14px;
  z-index: 60;
  width: 280px;
  background: #ffffff;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  box-shadow: 0 10px 26px rgba(15, 23, 42, 0.12);
  padding: 10px 12px;
}
.net-popover-title {
  font-size: 11.5px;
  font-weight: 600;
  color: #6b7280;
  padding-bottom: 6px;
  margin-bottom: 6px;
  border-bottom: 1px solid #f3f4f6;
}
.net-popover-item {
  padding: 5px 0;
}
.net-popover-item + .net-popover-item {
  border-top: 1px solid #f9fafb;
}

.net-row-actions {
  display: inline-flex;
  align-items: center;
  gap: 12px;
}
.net-switch {
  width: 34px;
  height: 19px;
  border-radius: 999px;
  border: none;
  background: #d1d5db;
  position: relative;
  cursor: pointer;
  padding: 0;
  transition: background-color 0.15s;
}
.net-switch.on { background: #2563eb; }
.net-switch-thumb {
  position: absolute;
  top: 2px;
  left: 2px;
  width: 15px;
  height: 15px;
  border-radius: 50%;
  background: #ffffff;
  transition: transform 0.15s;
}
.net-switch.on .net-switch-thumb { transform: translateX(15px); }
.net-status-text { font-size: 12px; color: #6b7280; }
.net-status-text.on { color: #059669; font-weight: 500; }

.net-row-link {
  border: none;
  background: transparent;
  color: #374151;
  font-size: 12.5px;
  cursor: pointer;
  padding: 2px 4px;
}
.net-row-link:hover { color: #2563eb; }
.net-row-link.danger:hover { color: #dc2626; }

.net-empty {
  text-align: center;
  color: #9ca3af;
  padding: 32px 16px;
  font-size: 13px;
}

.net-domain-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}
@media (max-width: 820px) {
  .net-domain-grid { grid-template-columns: 1fr; }
}
.net-domain-card {
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  padding: 14px 16px;
  background: #ffffff;
}
.net-domain-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}
.net-domain-name { font-size: 14px; color: #111827; }
.net-domain-meta { font-size: 12px; color: #6b7280; margin-top: 3px; }
.net-cert-pill {
  font-size: 11.5px;
  padding: 2px 8px;
  border-radius: 999px;
  font-weight: 500;
}
.net-cert-pill.ok { background: #ecfdf5; color: #047857; }
.net-cert-pill.warn { background: #fffbeb; color: #b45309; }
.net-cert-pill.err { background: #fef2f2; color: #dc2626; }
.net-domain-foot {
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px solid #f3f4f6;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.net-key-tag {
  font-size: 11px;
  color: #047857;
  background: #ecfdf5;
  padding: 2px 7px;
  border-radius: 999px;
}
.net-key-tag.neutral {
  color: #4b5563;
  background: #f3f4f6;
}
.net-textarea {
  width: 100%;
  box-sizing: border-box;
  padding: 8px 10px;
  border: 1px solid #d1d5db;
  border-radius: 7px;
  font-size: 11.5px;
  color: #111827;
  background: #ffffff;
  resize: vertical;
  outline: none;
  line-height: 1.45;
}
.net-textarea:focus { border-color: #2563eb; }
.net-file-btn {
  display: inline-flex;
  align-items: center;
  padding: 3px 9px;
  border: 1px solid #d1d5db;
  border-radius: 6px;
  background: #ffffff;
  color: #374151;
  font-size: 11.5px;
  font-weight: 500;
  cursor: pointer;
}
.net-file-btn:hover { background: #f9fafb; border-color: #9ca3af; }
.net-cert-parsed-box {
  margin-top: 8px;
  padding: 8px 10px;
  border-radius: 7px;
  background: #ecfdf5;
  border: 1px solid #a7f3d0;
  color: #065f46;
  font-size: 12px;
  line-height: 1.5;
}

/* Modals */
.net-modal {
  max-width: 520px;
  padding: 22px 24px;
  border-radius: 10px;
}
.net-modal-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 14px;
}
.net-modal-head h3 {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  color: #111827;
}
.net-close-btn {
  border: none;
  background: transparent;
  color: #6b7280;
  font-size: 15px;
  cursor: pointer;
  padding: 4px 6px;
  border-radius: 6px;
}
.net-close-btn:hover { background: #f3f4f6; color: #111827; }
.net-modal-desc {
  margin: 0 0 14px;
  font-size: 13px;
  color: #4b5563;
  line-height: 1.55;
}
.net-smart-box {
  background: #f9fafb;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  padding: 12px 14px;
  margin-bottom: 14px;
}
.net-smart-box .net-input { width: 100%; box-sizing: border-box; }
.net-label {
  display: block;
  font-size: 12px;
  font-weight: 600;
  color: #374151;
  margin-bottom: 6px;
}
.net-form-group { margin-bottom: 12px; }
.net-form-group .net-input { width: 100%; box-sizing: border-box; }
.net-hint { font-size: 11.5px; color: #6b7280; margin-top: 6px; }
.net-inline-ok { font-size: 12px; color: #047857; margin-top: 7px; font-weight: 500; }
.net-inline-err { font-size: 12px; color: #dc2626; margin-top: 7px; font-weight: 500; }

.net-collapse-btn {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 6px;
  border: none;
  background: transparent;
  color: #374151;
  font-size: 12.5px;
  font-weight: 500;
  padding: 8px 0;
  cursor: pointer;
  text-align: left;
}
.net-collapse-btn:hover { color: #111827; }
.net-collapse-preview {
  margin-left: auto;
  font-size: 11.5px;
  color: #6b7280;
  font-weight: 400;
}
.net-advanced-box {
  border-top: 1px solid #e5e7eb;
  padding-top: 12px;
  margin-top: 4px;
  margin-bottom: 6px;
}
.net-grid-2 { display: grid; grid-template-columns: 1fr 1.3fr; gap: 10px; }
.net-grid-3 { display: grid; grid-template-columns: 1.2fr 0.9fr 0.9fr; gap: 10px; }
.net-modal-foot {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 18px;
  padding-top: 14px;
  border-top: 1px solid #f3f4f6;
}

.net-impact-box {
  background: #fffbeb;
  border: 1px solid #fde68a;
  border-radius: 8px;
  padding: 12px 14px;
}
.net-impact-title {
  font-size: 12.5px;
  font-weight: 600;
  color: #92400e;
  margin-bottom: 8px;
}
.net-impact-item {
  padding: 6px 0;
  border-top: 1px solid #fef3c7;
}
.net-impact-safe {
  background: #f9fafb;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  padding: 11px 14px;
  font-size: 12.5px;
  color: #4b5563;
}

.net-discover-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 300px;
  overflow-y: auto;
}
.net-discover-item {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 10px 12px;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  cursor: pointer;
}
.net-discover-item:hover { background: #f9fafb; }

/* Slide-over Drawers */
.net-drawer-backdrop {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.28);
  z-index: 300;
  display: flex;
  justify-content: flex-end;
}
.net-drawer {
  width: 460px;
  max-width: 92vw;
  height: 100%;
  background: #ffffff;
  border-left: 1px solid #e5e7eb;
  display: flex;
  flex-direction: column;
  box-shadow: -8px 0 28px rgba(15, 23, 42, 0.12);
}
.net-drawer-head {
  padding: 20px 22px 16px;
  border-bottom: 1px solid #e5e7eb;
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
}
.net-drawer-body {
  padding: 18px 22px;
  overflow-y: auto;
  flex: 1;
}
.net-quick-chips {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
  align-items: center;
  margin-top: 10px;
}
.net-chip {
  border: 1px solid #e5e7eb;
  background: #f9fafb;
  color: #374151;
  font-size: 11.5px;
  padding: 4px 9px;
  border-radius: 999px;
  cursor: pointer;
}
.net-chip:hover { background: #f3f4f6; color: #111827; }

.net-check-result { margin-top: 16px; }
.net-verdict {
  padding: 12px 14px;
  border-radius: 8px;
  border: 1px solid #e5e7eb;
}
.net-verdict.ok { background: #ecfdf5; border-color: #a7f3d0; color: #065f46; }
.net-verdict.warn { background: #fffbeb; border-color: #fde68a; color: #92400e; }
.net-verdict.err { background: #fef2f2; border-color: #fecaca; color: #991b1b; }
.net-verdict-title { font-size: 14px; font-weight: 700; }
.net-verdict-msg { font-size: 12.5px; margin-top: 4px; line-height: 1.5; }
.net-verdict-ip { font-size: 11.5px; margin-top: 6px; opacity: 0.9; }

.net-steps {
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid #e5e7eb;
}
.net-step-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 7px 0;
}
.net-step-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  margin-top: 5px;
  flex-shrink: 0;
  background: #d1d5db;
}
.net-step-dot.pass { background: #10b981; }
.net-step-dot.warn { background: #f59e0b; }
.net-step-dot.block { background: #ef4444; }

.net-whitelist-cta {
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid #e5e7eb;
}

.net-baseline-list {
  display: flex;
  flex-direction: column;
}
.net-baseline-item {
  padding: 14px 0;
  border-bottom: 1px solid #f3f4f6;
}
.net-baseline-item:last-child { border-bottom: none; }

/* Header Audit Pill */
.net-audit-pill {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  height: 34px;
  padding: 0 11px;
  border-radius: 8px;
  border: 1px solid #e5e7eb;
  background: #ffffff;
  color: #374151;
  font-size: 12.5px;
  font-weight: 500;
  cursor: pointer;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.03);
  transition: border-color 0.15s, background-color 0.15s, box-shadow 0.15s;
}
.net-audit-pill:hover {
  border-color: #d1d5db;
  background: #f9fafb;
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.06);
}
.net-audit-pill.warn {
  border-color: #fde68a;
  background: #fffbeb;
  color: #92400e;
}
.net-pill-count {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 20px;
  height: 19px;
  padding: 0 6px;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 600;
  background: #f3f4f6;
  color: #4b5563;
}
.net-pill-count.danger {
  background: #fef2f2;
  color: #dc2626;
}
.net-pill-count.warn {
  background: #fef3c7;
  color: #b45309;
}
.net-svg-14 { width: 14px; height: 14px; flex-shrink: 0; }
.net-svg-12 { width: 12px; height: 12px; flex-shrink: 0; }
.net-muted-ico { color: #9ca3af; }

/* Tab 1 Left-Column Grouped Quick-Tool Card */
.net-tool-group {
  margin-top: 14px;
  border: 1px solid #e5e7eb;
  border-radius: 10px;
  background: #ffffff;
  overflow: hidden;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.03);
}
.net-tool-item {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 11px 12px;
  border: none;
  background: #ffffff;
  text-align: left;
  cursor: pointer;
  transition: background-color 0.15s;
}
.net-tool-item + .net-tool-item {
  border-top: 1px solid #f3f4f6;
}
.net-tool-item:hover {
  background: #f9fafb;
}
.net-tool-item:hover .net-tool-chevron {
  color: #374151;
  transform: translateX(2px);
}
.net-tool-icon {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.net-tool-icon.lg {
  width: 36px;
  height: 36px;
  border-radius: 9px;
}
.net-tool-icon svg {
  width: 16px;
  height: 16px;
}
.net-tool-icon.lg svg {
  width: 18px;
  height: 18px;
}
.net-tool-icon.blue {
  background: #eff6ff;
  color: #2563eb;
}
.net-tool-icon.green {
  background: #ecfdf5;
  color: #059669;
}
.net-tool-text {
  display: flex;
  flex-direction: column;
  min-width: 0;
  flex: 1;
}
.net-tool-title {
  font-size: 13px;
  font-weight: 600;
  color: #111827;
  line-height: 1.35;
}
.net-tool-sub {
  font-size: 11.5px;
  color: #6b7280;
  margin-top: 2px;
  line-height: 1.35;
}
.net-tool-chevron {
  width: 15px;
  height: 15px;
  color: #9ca3af;
  flex-shrink: 0;
  transition: transform 0.15s, color 0.15s;
}

/* Elevated Drawers */
.net-drawer-title-wrap {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}
.net-drawer-title {
  margin: 0;
  font-size: 15.5px;
  font-weight: 600;
  color: #111827;
}
.net-check-bar {
  display: flex;
  gap: 8px;
}
.net-check-bar .net-input:focus {
  box-shadow: 0 0 0 3px rgba(37, 99, 235, 0.12);
}
.net-quick-section {
  margin-top: 14px;
  padding-bottom: 14px;
  border-bottom: 1px solid #f3f4f6;
}
.net-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  border: 1px solid #e5e7eb;
  background: #ffffff;
  color: #374151;
  font-size: 12px;
  padding: 5px 10px;
  border-radius: 999px;
  cursor: pointer;
  transition: border-color 0.15s, background-color 0.15s;
}
.net-chip:hover {
  border-color: #d1d5db;
  background: #f9fafb;
  color: #111827;
}
.net-chip-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
}
.net-chip-dot.ok { background: #10b981; }
.net-chip-dot.warn { background: #f59e0b; }
.net-chip-dot.err { background: #ef4444; }

.net-check-empty {
  margin-top: 20px;
  padding: 24px 18px;
  border: 1px dashed #e5e7eb;
  border-radius: 10px;
  text-align: center;
  font-size: 12.5px;
  color: #6b7280;
  line-height: 1.6;
}
.net-verdict-head {
  display: flex;
  align-items: center;
  gap: 8px;
}
.net-verdict-ico {
  width: 18px;
  height: 18px;
  flex-shrink: 0;
}
.net-verdict-code {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 11.5px;
  background: rgba(255, 255, 255, 0.65);
  padding: 1px 6px;
  border-radius: 4px;
}

.net-timeline {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding-left: 2px;
}
.net-timeline::before {
  content: "";
  position: absolute;
  left: 11px;
  top: 12px;
  bottom: 12px;
  width: 1.5px;
  background: #e5e7eb;
}
.net-step-row {
  position: relative;
  display: flex;
  align-items: flex-start;
  gap: 11px;
  padding: 0;
}
.net-step-badge {
  position: relative;
  z-index: 1;
  width: 20px;
  height: 20px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  margin-top: 1px;
}
.net-step-badge svg { width: 11px; height: 11px; }
.net-step-badge.pass { background: #ecfdf5; color: #059669; border: 1px solid #a7f3d0; }
.net-step-badge.warn { background: #fffbeb; color: #d97706; border: 1px solid #fde68a; }
.net-step-badge.block { background: #fef2f2; color: #dc2626; border: 1px solid #fecaca; }
.net-step-text {
  font-size: 12.5px;
  color: #374151;
  line-height: 1.55;
}

.net-guard-cards {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.net-guard-card {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 13px 14px;
  border: 1px solid #e5e7eb;
  border-radius: 10px;
  background: #ffffff;
}
.net-guard-ico {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  background: #f9fafb;
  border: 1px solid #f3f4f6;
  color: #4b5563;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.net-guard-ico svg { width: 16px; height: 16px; }
.net-guard-body { flex: 1; min-width: 0; }
.net-guard-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.net-guard-tag {
  font-size: 11px;
  font-weight: 500;
  padding: 2px 7px;
  border-radius: 999px;
  white-space: nowrap;
}
.net-guard-tag.ok { background: #ecfdf5; color: #047857; }
.net-guard-tag.warn { background: #fffbeb; color: #b45309; }
.net-guard-tag.neutral { background: #f3f4f6; color: #4b5563; }

/* Scheme A: Compact Single-Line Policy Bar */
.net-policy-section {
  padding-bottom: 20px;
  margin-bottom: 20px;
  border-bottom: 1px solid #e5e7eb;
}
.net-policy-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
  padding: 14px 18px;
  border-radius: 10px;
  border: 1px solid #e5e7eb;
  background: #f8fafc;
}
.net-policy-bar.observe {
  border-color: #fde68a;
  background: #fffbeb;
}
.net-policy-left {
  display: flex;
  align-items: center;
  gap: 13px;
  min-width: 0;
  flex: 1;
}
.net-policy-ico {
  width: 38px;
  height: 38px;
  border-radius: 9px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.net-policy-ico svg { width: 18px; height: 18px; }
.net-policy-ico.blue { background: #eff6ff; color: #2563eb; }
.net-policy-ico.warn { background: #fef3c7; color: #b45309; }
.net-policy-info { min-width: 0; }
.net-policy-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.net-policy-mode {
  font-size: 14px;
  font-weight: 700;
  color: #111827;
}
.net-policy-badge {
  font-size: 11.5px;
  font-weight: 600;
  padding: 2px 9px;
  border-radius: 999px;
}
.net-policy-badge.ok { background: #ecfdf5; color: #047857; }
.net-policy-badge.warn { background: #fef3c7; color: #92400e; }
.net-policy-desc {
  font-size: 12px;
  color: #6b7280;
  margin-top: 3px;
  line-height: 1.5;
}
.net-policy-bar.observe .net-policy-desc { color: #92400e; }
.net-policy-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.net-btn-soft-blue {
  background: #eff6ff;
  color: #1d4ed8;
  border-color: #bfdbfe;
  font-weight: 600;
}
.net-btn-soft-blue:hover:not(:disabled) {
  background: #dbeafe;
  border-color: #93c5fd;
}
.net-policy-modal-stack {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
</style>
