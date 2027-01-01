<template>
  <ConsoleShell>
    <!-- ===================== 视图 1：C03 存量 API 封装列表页 ===================== -->
    <template v-if="viewMode === 'list'">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:16px;gap:12px;flex-wrap:wrap">
        <div>
          <h2 style="font-size:20px;margin:0">存量 API 零代码封装引擎</h2>
          <div style="font-size:12px;color:#64748b;margin-top:4px">
            纳管三方系统 REST API（OpenAPI / 手工录入 / 网关同步），零代码封装为标准 MCP 并强制接入 BPMN 审批、多版本与网关真实 HTTP 代理
          </div>
        </div>
        <div style="display:flex;gap:10px;flex-wrap:wrap">
          <button class="btn btn-outline" @click="viewMode = 'nacos'">⇄ Nacos 双向同步</button>
          <button class="btn btn-outline" @click="openSourcesView">⚙ 三方 API 数据源管理 ({{ sources.length }})</button>
          <button class="btn btn-primary" @click="openCreateWizard">+ 新建 API 封装</button>
        </div>
      </div>

      <div class="card" style="padding:10px 14px;margin-bottom:14px;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap">
        <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center">
          <button class="pill" :class="{ active: statusFilter === 'ALL' }" @click="statusFilter = 'ALL'">全部封装 ({{ wrappers.length }})</button>
          <button class="pill" :class="{ active: statusFilter === 'DRAFT' }" @click="statusFilter = 'DRAFT'">设计中 ({{ wrappers.filter(x => x.status === 'DRAFT' || x.draftStatus === 'DRAFT').length }})</button>
          <button class="pill" :class="{ active: statusFilter === 'PUBLISHING' }" @click="statusFilter = 'PUBLISHING'">审批中 ({{ wrappers.filter(x => x.status === 'PUBLISHING' || x.draftStatus === 'PUBLISHING').length }})</button>
          <button class="pill" :class="{ active: statusFilter === 'PUBLISHED' }" @click="statusFilter = 'PUBLISHED'">已发布运行 ({{ wrappers.filter(x => x.status === 'PUBLISHED').length }})</button>
          <select v-model="sourceFilter" class="form-select" style="width:auto;padding:5px 10px;font-size:12px">
            <option value="">全部三方数据源 ({{ sources.length }})</option>
            <option v-for="s in sources" :key="s.sourceId" :value="s.sourceId">{{ s.sourceName }} ({{ s.sourceType }})</option>
          </select>
        </div>
        <span style="font-size:12px;color:#64748b">封装生成的 MCP 将同步至「MCP 服务管理」（带「API 封装」标签），支持统一版本管理</span>
      </div>

      <div class="card" style="padding:0;overflow-x:auto">
        <table class="data-table">
          <thead>
            <tr>
              <th>服务编码</th>
              <th>封装 MCP 名称与来源</th>
              <th>封装模式 / API数</th>
              <th>版本状态（运行中 / 在研 / 历史）</th>
              <th>创建 / 修改人</th>
              <th>创建 / 更新 / 发布时间</th>
              <th>状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="w in wrappersPager.pagedItems.value" :key="w.mcpCode">
              <td><code>{{ w.mcpCode }}</code></td>
              <td>
                <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap">
                  <strong>{{ w.nameCn }}</strong>
                  <span class="badge" style="background:#ecfeff;color:#0e7490;border:1px solid #a5f3fc">API 封装</span>
                </div>
                <div style="font-size:11px;color:#64748b;margin-top:2px">
                  数据源：{{ w.wrapperConfig?.sourceName || '三方数据源' }} · <code>{{ w.nameEn }}</code>
                </div>
              </td>
              <td>
                <span class="badge" :class="w.wrapperConfig?.wrapMode === 'ARTIFACT_PKG' ? 'badge-violet' : 'badge-blue'">
                  {{ w.wrapperConfig?.wrapMode === 'ARTIFACT_PKG' ? '模式B · 独立制品包' : '模式A · 真实HTTP代理' }}
                </span>
                <div style="font-size:11px;color:#64748b;margin-top:3px">
                  已映射 {{ (w.wrapperConfig?.mappings || []).length }} 个 API
                </div>
              </td>
              <td>
                <div style="display:flex;gap:4px;flex-wrap:wrap">
                  <span v-if="w.status === 'PUBLISHED'" class="badge badge-green">运行中 {{ w.activeVersion || w.version }}</span>
                  <span v-else-if="w.status === 'PUBLISHING'" class="badge badge-violet">审批中 {{ w.version }}</span>
                  <span v-else class="badge badge-amber">设计中 {{ w.version }}</span>
                  <span v-if="w.draftVersion && w.status === 'PUBLISHED'" class="badge" :class="w.draftStatus === 'PUBLISHING' ? 'badge-violet' : 'badge-amber'">
                    {{ w.draftStatus === 'PUBLISHING' ? '审批中' : '设计中' }} {{ w.draftVersion }}
                  </span>
                  <span v-if="(w.historyCount || 0) > 0" class="badge badge-gray">历史 ({{ w.historyCount }})</span>
                </div>
              </td>
              <td style="font-size:12px;white-space:nowrap">
                <div>创：{{ w.createdBy || '—' }}</div>
                <div style="color:#6b7280">改：{{ w.updatedBy || '—' }}</div>
              </td>
              <td style="font-size:11.5px;color:#4b5563;white-space:nowrap">
                <div>创：{{ w.createdAt || '—' }}</div>
                <div>更：{{ w.updatedAt || '—' }}</div>
                <div :style="{ color: w.publishedAt ? '#059669' : '#b45309' }">发：{{ w.publishedAt || (w.status === 'PUBLISHING' ? '待 BPMN 审批' : '未发布') }}</div>
              </td>
              <td>
                <span v-if="w.status === 'PUBLISHING'" class="badge badge-amber">审批中</span>
                <span v-else-if="w.status === 'DRAFT'" class="badge badge-gray">草稿</span>
                <span v-else class="badge" :class="w.marketStatus === 'LISTED' ? 'badge-green' : 'badge-gray'">
                  {{ w.marketStatus === 'LISTED' ? '已上架' : '已下架' }}
                </span>
              </td>
              <td style="white-space:nowrap">
                <button class="btn-link" @click="router.push(`/portal/mcp/${w.mcpCode}`)">查看</button>
                <button class="btn-link" style="margin-left:8px" :disabled="w.status === 'PUBLISHING'" :style="w.status === 'PUBLISHING' ? { color: '#94a3b8', cursor: 'not-allowed' } : null" @click="w.status !== 'PUBLISHING' && openEditWizard(w)">编辑</button>
                <button v-if="w.status === 'DRAFT'" class="btn-link" style="margin-left:8px;color:#059669;font-weight:600" @click="mcpAct(w.mcpCode, 'publish')">提交审批</button>
                <button v-else-if="w.status === 'PUBLISHING'" class="btn-link" style="margin-left:8px;color:#b45309" @click="router.push('/portal/process-center')">查看审批单</button>
                <button v-else-if="w.marketStatus === 'LISTED'" class="btn-link danger" style="margin-left:8px" @click="mcpAct(w.mcpCode, 'unlist')">下架</button>
                <button v-else class="btn-link" style="margin-left:8px" @click="mcpAct(w.mcpCode, 'list')">上架</button>
                <button class="btn-link" style="margin-left:8px;color:#6d28d9;font-weight:600" @click="router.push(`/console/versions/MCP/${w.mcpCode}`)">版本管理 →</button>
              </td>
            </tr>
            <tr v-if="!filteredWrappers.length">
              <td colspan="8" style="text-align:center;color:#64748b;padding:34px">
                暂无已创建的 API 封装记录，请点击右上角 <strong>「+ 新建 API 封装」</strong> 或先在 <strong>「⚙ 三方 API 数据源管理」</strong> 导入三方系统接口。
              </td>
            </tr>
          </tbody>
        </table>
        <div style="padding:0 16px 12px">
          <PaginationBar v-model:page="wrappersPager.page.value" v-model:page-size="wrappersPager.pageSize.value" :total="wrappersPager.total.value" :page-sizes="wrappersPager.pageSizes" />
        </div>
      </div>
    </template>

    <!-- ===================== 视图 1.5：Nacos 服务 / OpenAPI 双向同步 ===================== -->
    <template v-else-if="viewMode === 'nacos'">
      <NacosSyncWorkbench
        :apps="apps"
        :categories="categories"
        @back="viewMode = 'list'; loadAll()"
        @changed="loadAll"
        @wrapped="(code) => router.push(`/portal/mcp/${code}`)"
      />
    </template>

    <!-- ===================== 视图 2：三方 API 数据源管理（三合一） ===================== -->
    <template v-else-if="viewMode === 'sources'">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:16px;gap:12px;flex-wrap:wrap">
        <div>
          <div style="font-size:12px;color:#64748b;margin-bottom:4px">
            <button class="btn-link" @click="viewMode = 'list'">← 返回存量 API 封装列表</button> / 三方 API 数据源接入中心
          </div>
          <h2 style="font-size:20px;margin:0">⚙ 三方 API 数据源管理（OpenAPI 导入 · 手工登记 · 网关同步三合一）</h2>
        </div>
        <button class="btn btn-primary" @click="showNewSourceModal = true">+ 新增三方数据源</button>
      </div>

      <!-- 外联安全态势条（联动「网络与外联安全」） -->
      <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;background:#f9fafb;border:1px solid #e5e7eb;border-radius:8px;padding:10px 14px;margin-bottom:14px;font-size:12.5px">
        <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;color:#374151">
          <span style="width:8px;height:8px;border-radius:50%;display:inline-block" :style="{ background: egressInfo.enforcement === 'OBSERVE' ? '#d97706' : '#10b981' }"></span>
          <span>
            {{ egressInfo.enforcement === 'OBSERVE' ? '外联保护灰度试跑中' : '外联安全保护已开启' }}：
            <strong>{{ egressInfo.mode === 'STRICT_WHITELIST_ONLY' ? '仅限名单内地址（高安全）' : '默认安全（内网需先加入允许名单）' }}</strong>
            · 已启用 <strong>{{ egressInfo.enabledRuleCount }}</strong> 条允许地址
          </span>
        </div>
        <button class="btn-link" style="color:#2563eb;font-size:12.5px;font-weight:500" @click="router.push('/console/c05')">
          管理允许调用名单 →
        </button>
      </div>

      <!-- 已被安全策略拦截（大白话引导卡片 + 一键加入允许名单） -->
      <div v-if="ssrfAlert" style="background:#fef2f2;border:1px solid #fecaca;border-radius:10px;padding:14px 16px;margin-bottom:14px">
        <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:6px">
          <strong style="color:#991b1b;font-size:14px">无法连接该地址：已被外联安全策略拦截</strong>
          <button class="btn-link" style="color:#6b7280" @click="ssrfAlert = null">✕ 关闭</button>
        </div>
        <div style="font-size:13px;color:#7f1d1d;margin-bottom:10px;line-height:1.5">{{ ssrfAlert.message }}</div>
        <div style="display:grid;grid-template-columns:1.5fr 1fr;gap:8px;margin-bottom:12px;font-size:12px">
          <div style="background:#fff;border:1px solid #fecaca;border-radius:7px;padding:8px 10px">
            <div style="color:#6b7280;font-size:11.5px">目标地址</div>
            <div style="color:#991b1b;font-weight:600;word-break:break-all;margin-top:2px"><code>{{ ssrfAlert.targetUrl || srcForm.baseUrl || '—' }}</code></div>
          </div>
          <div style="background:#fff;border:1px solid #fecaca;border-radius:7px;padding:8px 10px">
            <div style="color:#6b7280;font-size:11.5px">审计追踪编号</div>
            <div style="color:#991b1b;font-weight:600;margin-top:2px"><code>{{ ssrfAlert.traceId || '已记录至安全审计' }}</code></div>
          </div>
        </div>
        <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;font-size:12px;color:#6b7280">
          <span>请求已在发出前中止，您配置的账号密钥安全无泄露。</span>
          <div style="display:flex;gap:8px">
            <button class="btn btn-outline btn-sm" style="background:#fff;border-color:#e5e7eb;color:#374151" @click="router.push('/console/c06')">查看审计记录</button>
            <button
              v-if="ssrfAlert.canWhitelist !== false && !['METADATA_DENIED','LOOPBACK_DENIED','SCHEME_OR_PORT_DENIED'].includes(ssrfAlert.blockCategory)"
              class="btn btn-primary btn-sm"
              @click="router.push({ path: '/console/c05', query: { addUrl: ssrfAlert.targetUrl || srcForm.baseUrl, addName: activeSource?.sourceName || '' } })"
            >
              一键加入允许调用名单 →
            </button>
            <button v-else class="btn btn-outline btn-sm" style="background:#fff" @click="router.push('/console/c05')">前往网络与外联安全 →</button>
          </div>
        </div>
      </div>

      <div style="display:grid;grid-template-columns:300px 1fr;gap:16px;align-items:start">
        <!-- 左侧数据源列表 -->
        <div class="card" style="padding:14px">
          <div style="font-weight:700;font-size:13.5px;margin-bottom:10px">已接入三方系统数据源 ({{ sources.length }})</div>
          <div style="display:flex;flex-direction:column;gap:8px">
            <div
              v-for="s in sources"
              :key="s.sourceId"
              @click="selectSource(s)"
              style="padding:11px;border-radius:10px;cursor:pointer"
              :style="{
                border: activeSource?.sourceId === s.sourceId ? '2px solid #2563eb' : '1px solid #e2e8f0',
                background: activeSource?.sourceId === s.sourceId ? '#eff6ff' : '#f8fafc'
              }"
            >
              <div style="display:flex;justify-content:space-between;align-items:center;gap:6px">
                <strong :style="{ color: activeSource?.sourceId === s.sourceId ? '#1d4ed8' : '#0f172a' }">{{ s.sourceName }}</strong>
                <span class="badge" :class="s.sourceType === 'OPENAPI' ? 'badge-blue' : s.sourceType === 'MANUAL' ? 'badge-amber' : 'badge-violet'">{{ s.sourceType }}</span>
              </div>
              <div style="font-size:11px;color:#475569;margin-top:4px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap"><code>{{ s.baseUrl }}</code></div>
              <div style="font-size:11px;margin-top:3px" :style="{ color: s.healthStatus === 'HEALTHY' ? '#059669' : '#dc2626' }">
                {{ s.healthStatus === 'BLOCKED' ? '⛔ 已被外联策略拦截' : (s.healthStatus === 'HEALTHY' ? '● 连通正常' : '● 连接异常') }} · 已纳管 {{ s.apiCount }} 个 API · {{ s.authType }}
              </div>
            </div>
          </div>
        </div>

        <!-- 右侧配置与三合一导入 -->
        <div v-if="activeSource" style="display:flex;flex-direction:column;gap:14px">
          <div class="card">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;gap:8px;flex-wrap:wrap">
              <strong style="font-size:15px">数据源配置 · {{ activeSource.sourceName }}（凭据 AES-256 加密托管，网关转发时自动注入）</strong>
              <div style="display:flex;gap:8px">
                <button class="btn btn-outline btn-sm" @click="testActiveSource">⚡ 测试连通性</button>
                <button class="btn btn-primary btn-sm" @click="saveActiveSource">保存数据源配置</button>
                <button class="btn btn-secondary btn-sm" style="color:#b91c1c" @click="deleteActiveSource">删除数据源</button>
              </div>
            </div>
            <div style="display:grid;grid-template-columns:1fr 1.4fr 1fr;gap:10px;margin-bottom:10px">
              <div class="form-group" style="margin:0"><label class="form-label">* 数据源名称</label><input v-model="srcForm.sourceName" class="form-input" /></div>
              <div class="form-group" style="margin:0">
                <label class="form-label">* Base URL</label>
                <div style="display:flex;gap:6px">
                  <input v-model="srcForm.baseUrl" class="form-input" style="flex:1" />
                  <button type="button" class="btn btn-outline btn-sm" @click="precheckUrl(srcForm.baseUrl)">测试地址</button>
                </div>
              </div>
              <div class="form-group" style="margin:0">
                <label class="form-label">* 后端认证方式</label>
                <select v-model="srcForm.authType" class="form-select" @change="onAuthTypeChange(srcForm)">
                  <option value="NONE">无认证 (NONE)</option>
                  <option value="BEARER">Bearer Token (Header 自动注入)</option>
                  <option value="API_KEY">API Key (自定义 Header)</option>
                  <option value="BASIC">Basic Auth (用户名 + 密码)</option>
                </select>
              </div>
            </div>

            <!-- 动态联动认证配置区 -->
            <div v-if="srcForm.authType === 'NONE'" style="background:#f8fafc;border:1px dashed #cbd5e1;border-radius:8px;padding:10px 12px;font-size:12px;color:#64748b">
              🔓 当前选择「无认证 (NONE)」，网关代理转发至该三方系统时不注入额外认证 Header。
            </div>

            <div v-else-if="srcForm.authType === 'BEARER'" style="background:#eff6ff;border:1px solid #bfdbfe;border-radius:8px;padding:10px 12px">
              <div class="form-group" style="margin:0">
                <label class="form-label">* Bearer Token（AES-256 加密托管）</label>
                <div style="display:flex;gap:6px;align-items:center">
                  <input v-model="srcForm.authSecret" :type="showSrcSecret ? 'text' : 'password'" class="form-input" style="font-family:monospace" placeholder="输入三方系统的 Bearer Token（无需写 Bearer 前缀）" />
                  <button type="button" class="btn btn-outline btn-sm" title="显示/隐藏" @click="showSrcSecret = !showSrcSecret">{{ showSrcSecret ? '🙈' : '👁️' }}</button>
                  <button type="button" class="btn btn-outline btn-sm" title="复制" @click="copyVal(srcForm.authSecret, '已复制 Bearer Token')">📋</button>
                </div>
                <div style="font-size:11px;color:#1e40af;margin-top:4px">网关转发时自动注入：<code>Authorization: Bearer &lt;已加密 Token&gt;</code></div>
              </div>
            </div>

            <div v-else-if="srcForm.authType === 'API_KEY'" style="background:#f5f3ff;border:1px solid #ddd6fe;border-radius:8px;padding:10px 12px">
              <div style="display:grid;grid-template-columns:220px 1fr;gap:10px">
                <div class="form-group" style="margin:0">
                  <label class="form-label">* Header 名称</label>
                  <input v-model="srcForm.authHeaderName" class="form-input" style="font-family:monospace" placeholder="如：X-API-Key" />
                </div>
                <div class="form-group" style="margin:0">
                  <label class="form-label">* API Key 密钥值（AES-256 加密托管）</label>
                  <div style="display:flex;gap:6px;align-items:center">
                    <input v-model="srcForm.authSecret" :type="showSrcSecret ? 'text' : 'password'" class="form-input" style="font-family:monospace" placeholder="输入三方系统颁发的 API Key" />
                    <button type="button" class="btn btn-outline btn-sm" title="显示/隐藏" @click="showSrcSecret = !showSrcSecret">{{ showSrcSecret ? '🙈' : '👁️' }}</button>
                    <button type="button" class="btn btn-outline btn-sm" title="复制" @click="copyVal(srcForm.authSecret, '已复制 API Key')">📋</button>
                  </div>
                </div>
              </div>
              <div style="font-size:11px;color:#5b21b6;margin-top:4px">网关转发时自动注入：<code>{{ srcForm.authHeaderName || 'X-API-Key' }}: &lt;已加密 API Key&gt;</code></div>
            </div>

            <div v-else-if="srcForm.authType === 'BASIC'" style="background:#fffbeb;border:1px solid #fde68a;border-radius:8px;padding:10px 12px">
              <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px">
                <div class="form-group" style="margin:0">
                  <label class="form-label">* Basic 用户名 (Username)</label>
                  <input v-model="srcForm.basicUser" class="form-input" placeholder="输入三方系统服务账号" />
                </div>
                <div class="form-group" style="margin:0">
                  <label class="form-label">* Basic 密码 (Password · AES-256 加密)</label>
                  <div style="display:flex;gap:6px;align-items:center">
                    <input v-model="srcForm.basicPass" :type="showSrcSecret ? 'text' : 'password'" class="form-input" placeholder="输入对应密码" />
                    <button type="button" class="btn btn-outline btn-sm" title="显示/隐藏" @click="showSrcSecret = !showSrcSecret">{{ showSrcSecret ? '🙈' : '👁️' }}</button>
                  </div>
                </div>
              </div>
              <div style="font-size:11px;color:#92400e;margin-top:4px">网关转发时自动 Base64 编码注入：<code>Authorization: Basic Base64({{ srcForm.basicUser || 'user' }}:***)</code></div>
            </div>

            <div v-if="precheckOk" style="margin-top:10px;padding:8px 12px;border-radius:8px;background:#ecfdf5;border:1px solid #86efac;color:#166534;font-size:12px">
              ✓ <strong>出网预检通过</strong>：{{ precheckOk.message }}（DNS：<code>{{ (precheckOk.resolvedIps || []).join(', ') || '待运行时解析' }}</code>）
            </div>
          </div>

          <div class="card">
            <div style="display:flex;gap:8px;margin-bottom:12px;border-bottom:1px solid #e5e7eb;padding-bottom:10px;flex-wrap:wrap">
              <button class="pill" :class="{ active: importTab === 'openapi' }" @click="importTab = 'openapi'">① OpenAPI / Swagger 一键导入</button>
              <button class="pill" :class="{ active: importTab === 'manual' }" @click="importTab = 'manual'">② 手工登记单条 HTTP API</button>
              <button class="pill" :class="{ active: importTab === 'gateway' }" @click="importTab = 'gateway'">③ 企业网关目录同步</button>
            </div>

            <!-- Tab 1: OpenAPI -->
            <div v-if="importTab === 'openapi'" style="margin-bottom:14px">
              <div style="display:flex;gap:8px;margin-bottom:8px">
                <input v-model="openapiForm.url" class="form-input" style="flex:1" placeholder="输入 OpenAPI 3.0 / Swagger JSON URL（如 https://crm.corp.internal/v3/api-docs）..." />
                <label class="btn btn-outline btn-sm" style="cursor:pointer;margin:0">
                  ⬆ 上传 openapi.json
                  <input type="file" accept=".json" style="display:none" @change="handleOpenApiFile" />
                </label>
                <button class="btn btn-primary btn-sm" @click="runImportOpenApi">⚡ 解析并导入接口</button>
              </div>
              <textarea v-model="openapiForm.jsonText" class="form-textarea" rows="3" style="font-family:monospace;font-size:11.5px" placeholder="或直接粘贴 OpenAPI 3.0 JSON 内容（含 paths 字段）..."></textarea>
            </div>

            <!-- Tab 2: Manual HTTP API (完整 新建 / 编辑 / 删除 闭环) -->
            <div v-else-if="importTab === 'manual'" style="margin-bottom:14px;display:flex;justify-content:space-between;align-items:center;background:#f8fafc;padding:10px 14px;border-radius:8px;border:1px solid #e2e8f0;gap:10px;flex-wrap:wrap">
              <div style="font-size:12.5px;color:#475569">
                支持手工维护该数据源下的 HTTP 接口（共 <strong>{{ (activeSource.apis || []).length }}</strong> 个），点击下方列表行可进行试调、编辑或删除。
              </div>
              <div style="display:flex;gap:8px">
                <button class="btn btn-primary btn-sm" @click="openApiModal(null)">+ 新建 API</button>
                <button v-if="selectedApiCodes.length" class="btn btn-secondary btn-sm" style="color:#b91c1c" @click="batchDeleteApis">删除选中 ({{ selectedApiCodes.length }})</button>
              </div>
            </div>

            <!-- Tab 3: Gateway Sync -->
            <div v-else style="margin-bottom:14px;display:flex;justify-content:space-between;align-items:center;background:#f5f3ff;border:1px solid #ddd6fe;border-radius:8px;padding:12px">
              <div style="font-size:12.5px;color:#4c1d95">一键从企业 API 网关（AMG / APISIX / Kong）拉取已发布存量接口目录并同步至此数据源。</div>
              <button class="btn btn-violet btn-sm" @click="runSyncGateway">🔄 立即同步网关 API</button>
            </div>

            <table class="data-table">
              <thead><tr><th style="width:36px"><input type="checkbox" :checked="allApisChecked" @change="toggleAllApis" /></th><th>API 编码</th><th>HTTP Method & Path</th><th>默认映射 Tool 名与说明</th><th>风险等级</th><th>操作</th></tr></thead>
              <tbody>
                <tr v-for="a in sourceApisPager.pagedItems.value" :key="a.apiCode">
                  <td><input type="checkbox" :value="a.apiCode" v-model="selectedApiCodes" /></td>
                  <td><code>{{ a.apiCode }}</code></td>
                  <td><span class="badge" :class="a.method === 'GET' ? 'badge-green' : a.method === 'DELETE' ? 'badge-red' : 'badge-blue'">{{ a.method }}</span> <code>{{ a.path }}</code></td>
                  <td><strong>{{ a.defaultTool }}</strong><div style="font-size:11px;color:#64748b">{{ a.cnName }} — {{ a.description }}</div></td>
                  <td><span class="badge" :class="a.risk === 'HIGH_RISK' ? 'badge-red' : a.risk === 'WRITE' ? 'badge-amber' : 'badge-green'">{{ a.risk }}</span></td>
                  <td style="white-space:nowrap">
                    <button class="btn-link" @click="testApiCall(activeSource.sourceId, a.method, a.path)">⚡ 试调</button>
                    <button class="btn-link" style="margin-left:8px" @click="openApiModal(a)">编辑</button>
                    <button class="btn-link danger" style="margin-left:8px" @click="removeApi(activeSource.sourceId, a.apiCode)">删除</button>
                  </td>
                </tr>
                <tr v-if="!(activeSource.apis || []).length">
                  <td colspan="6" style="text-align:center;color:#94a3b8;padding:20px">该数据源下暂无 API，请点击上方「+ 新建 API」、OpenAPI 导入或网关同步添加</td>
                </tr>
              </tbody>
            </table>
            <PaginationBar v-model:page="sourceApisPager.page.value" v-model:page-size="sourceApisPager.pageSize.value" :total="sourceApisPager.total.value" :page-sizes="sourceApisPager.pageSizes" />
          </div>
        </div>
      </div>

      <!-- 新增三方数据源弹窗 -->
      <div v-if="showNewSourceModal" class="backdrop" @click.self="showNewSourceModal = false">
        <div class="modal" style="max-width:520px">
          <h3 style="margin-bottom:12px">新增三方 API 数据源</h3>
          <div class="form-group"><label class="form-label">* 数据源名称</label><input v-model="newSrc.sourceName" class="form-input" placeholder="如：财务 ERP 系统 / 本地测试接口" /></div>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px">
            <div class="form-group">
              <label class="form-label">* 接入类型</label>
              <select v-model="newSrc.sourceType" class="form-select"><option value="OPENAPI">OpenAPI / Swagger</option><option value="MANUAL">手工登记</option><option value="GATEWAY_SYNC">企业网关同步</option></select>
            </div>
            <div class="form-group">
              <label class="form-label">* 认证方式</label>
              <select v-model="newSrc.authType" class="form-select"><option value="NONE">无认证</option><option value="BEARER">Bearer Token</option><option value="API_KEY">API Key</option><option value="BASIC">Basic Auth</option></select>
            </div>
          </div>
          <div class="form-group"><label class="form-label">* Base URL</label><input v-model="newSrc.baseUrl" class="form-input" placeholder="如：https://crm.corp.internal 或 https://api.partner.com（内网地址需先加入允许调用名单）" /></div>
          <div v-if="newSrc.authType === 'BEARER'" class="form-group">
            <label class="form-label">* Bearer Token（AES-256 加密）</label>
            <input v-model="newSrc.authSecret" class="form-input" type="password" placeholder="输入 Bearer Token" />
          </div>
          <div v-else-if="newSrc.authType === 'API_KEY'" style="display:grid;grid-template-columns:160px 1fr;gap:10px">
            <div class="form-group"><label class="form-label">* Header 名</label><input v-model="newSrc.authHeaderName" class="form-input" placeholder="X-API-Key" /></div>
            <div class="form-group"><label class="form-label">* API Key（AES-256 加密）</label><input v-model="newSrc.authSecret" class="form-input" type="password" /></div>
          </div>
          <div v-else-if="newSrc.authType === 'BASIC'" style="display:grid;grid-template-columns:1fr 1fr;gap:10px">
            <div class="form-group"><label class="form-label">* 用户名</label><input v-model="newSrc.basicUser" class="form-input" /></div>
            <div class="form-group"><label class="form-label">* 密码</label><input v-model="newSrc.basicPass" class="form-input" type="password" /></div>
          </div>
          <div style="display:flex;justify-content:flex-end;gap:10px">
            <button class="btn btn-secondary" @click="showNewSourceModal = false">取消</button>
            <button class="btn btn-primary" @click="createNewSource">确定创建</button>
          </div>
        </div>
      </div>

      <!-- 新建 / 编辑单条 HTTP API 弹窗 -->
      <div v-if="showApiModal" class="backdrop" @click.self="showApiModal = false">
        <div class="modal" style="max-width:560px">
          <h3 style="margin-bottom:12px">{{ manualApi.apiCode ? `编辑 HTTP API (${manualApi.apiCode})` : '新建 HTTP API 接口' }}</h3>
          <div style="display:grid;grid-template-columns:120px 1fr;gap:10px">
            <div class="form-group">
              <label class="form-label">* Method</label>
              <select v-model="manualApi.method" class="form-select"><option>GET</option><option>POST</option><option>PUT</option><option>DELETE</option></select>
            </div>
            <div class="form-group">
              <label class="form-label">* 接口路径 (Path)</label>
              <input v-model="manualApi.path" class="form-input" style="font-family:monospace" placeholder="如：/api/crm/order/query" />
            </div>
          </div>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px">
            <div class="form-group">
              <label class="form-label">* 中文名称</label>
              <input v-model="manualApi.cnName" class="form-input" placeholder="如：客户订单查询" />
            </div>
            <div class="form-group">
              <label class="form-label">默认映射 Tool 名</label>
              <input v-model="manualApi.defaultTool" class="form-input" style="font-family:monospace" placeholder="留空自动按路径生成" />
            </div>
          </div>
          <div style="display:grid;grid-template-columns:1fr 120px;gap:10px">
            <div class="form-group">
              <label class="form-label">接口描述（供大模型理解）</label>
              <input v-model="manualApi.description" class="form-input" placeholder="简述用途与入参说明..." />
            </div>
            <div class="form-group">
              <label class="form-label">* 风险等级</label>
              <select v-model="manualApi.risk" class="form-select"><option value="READ_ONLY">READ_ONLY</option><option value="WRITE">WRITE</option><option value="HIGH_RISK">HIGH_RISK</option></select>
            </div>
          </div>
          <div style="display:flex;justify-content:flex-end;gap:10px">
            <button class="btn btn-secondary" @click="showApiModal = false">取消</button>
            <button class="btn btn-primary" @click="saveApiModal">{{ manualApi.apiCode ? '保存修改' : '确认新建' }}</button>
          </div>
        </div>
      </div>
    </template>

    <!-- ===================== 视图 3：新建 / 编辑 API 封装向导 ===================== -->
    <template v-else>
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px;gap:12px;flex-wrap:wrap">
        <div>
          <div style="font-size:12px;color:#64748b;margin-bottom:4px">
            <button class="btn-link" @click="viewMode = 'list'">← 返回存量 API 封装列表</button> / {{ editingCode ? `编辑封装 (${editingCode})` : '新建 API-to-MCP 封装' }}
          </div>
          <h2 style="font-size:20px;margin:0">{{ editingCode ? '编辑存量 API 封装配置' : '新建存量 API 封装向导' }}（自动接入 BPMN 2.0 审批与真实 HTTP 代理）</h2>
        </div>
        <div style="display:flex;gap:10px">
          <button class="btn btn-secondary" @click="saveWizard('DRAFT')">保存草稿</button>
          <button class="btn btn-violet" @click="saveWizard('SUBMIT')">提交 BPMN 审批 →</button>
        </div>
      </div>

      <!-- 实时 BPMN 审批流命中预览条 -->
      <div style="background:#eff6ff;border:1px solid #bfdbfe;border-radius:10px;padding:12px 16px;margin-bottom:14px;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap">
        <div style="font-size:12.5px;color:#0f3d8a">
          <span class="badge badge-blue">命中 BPMN 2.0 审批流</span>
          <strong style="margin-left:8px">{{ previewWf?.workflow?.name || '企业默认审批流' }}</strong>
          <span v-if="hasSelectedHighRisk" class="badge badge-red" style="margin-left:8px">含 HIGH_RISK 接口 · 强制技术安全复核</span>
          <div style="margin-top:4px">审批链路：<strong>{{ previewWf?.workflow?.chainPreview || '机构管理员初审 → 4步网关探测 → 技术安全复核 → 原子发布' }}</strong></div>
        </div>
        <span class="badge badge-green">已接入 v4.1 多版本管理</span>
      </div>

      <!-- Step 1 基础信息 -->
      <div class="card" style="margin-bottom:14px">
        <div style="font-weight:700;font-size:14px;margin-bottom:10px">Step 1 · 基础信息、归属应用与封装模式</div>
        <div style="display:grid;grid-template-columns:1.2fr 1.2fr 1fr 1fr 110px;gap:10px;margin-bottom:12px">
          <div class="form-group" style="margin:0"><label class="form-label">* 封装后 MCP 中文名</label><input v-model="wiz.nameCn" class="form-input" placeholder="如：存量 CRM 订单 MCP" /></div>
          <div class="form-group" style="margin:0"><label class="form-label">* 封装后 MCP 英文名</label><input v-model="wiz.nameEn" class="form-input" placeholder="如：crm-zero-code-mcp" /></div>
          <div class="form-group" style="margin:0">
            <label class="form-label">* 归属应用</label>
            <select v-model="wiz.appCode" class="form-select" @change="refreshPreview">
              <option v-for="a in apps" :key="a.appCode" :value="a.appCode">{{ a.appCode }} · {{ a.appName }}</option>
            </select>
          </div>
          <div class="form-group" style="margin:0">
            <label class="form-label">* 能力分类</label>
            <select v-model="wiz.categoryId" class="form-select" @change="refreshPreview">
              <option v-for="c in categories" :key="c.id" :value="c.id">{{ c.name }}</option>
            </select>
          </div>
          <div class="form-group" style="margin:0"><label class="form-label">* 版本号</label><input v-model="wiz.version" class="form-input" placeholder="v1.0.0" /></div>
        </div>
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px">
          <div @click="wiz.wrapMode = 'GATEWAY_PROXY'" style="cursor:pointer;padding:10px 14px;border-radius:8px;border:1.5px solid" :style="{ borderColor: wiz.wrapMode === 'GATEWAY_PROXY' ? '#2563eb' : '#e2e8f0', background: wiz.wrapMode === 'GATEWAY_PROXY' ? '#eff6ff' : '#f8fafc' }">
            <strong style="font-size:13px" :style="{ color: wiz.wrapMode === 'GATEWAY_PROXY' ? '#1d4ed8' : '#334155' }">● 模式 A：网关零代码真实代理（推荐 · 免部署）</strong>
            <div style="font-size:11.5px;color:#475569;margin-top:3px">/mcp/v1/{mcpCode} 收到 tools/call 后，网关自动注入加密三方凭据并真实转发 HTTP 请求至目标系统。</div>
          </div>
          <div @click="wiz.wrapMode = 'ARTIFACT_PKG'" style="cursor:pointer;padding:10px 14px;border-radius:8px;border:1.5px solid" :style="{ borderColor: wiz.wrapMode === 'ARTIFACT_PKG' ? '#2563eb' : '#e2e8f0', background: wiz.wrapMode === 'ARTIFACT_PKG' ? '#eff6ff' : '#f8fafc' }">
            <strong style="font-size:13px" :style="{ color: wiz.wrapMode === 'ARTIFACT_PKG' ? '#1d4ed8' : '#334155' }">○ 模式 B：导出标准引擎制品包（内网独立部署）</strong>
            <div style="font-size:11.5px;color:#64748b;margin-top:3px">自动生成独立 MCP Proxy 容器配置包与安全扫描报告，供业务方私有化部署。</div>
          </div>
        </div>
      </div>

      <!-- Step 2 选取三方数据源 & 勾选 API + 映射 -->
      <div class="card">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;gap:10px;flex-wrap:wrap">
          <strong style="font-size:14px">Step 2 · 选取三方数据源、勾选 API 并自定义 Tool 映射与风险等级</strong>
          <div style="display:flex;gap:8px;align-items:center">
            <select v-model="wiz.sourceId" class="form-select" style="width:280px;padding:6px 10px;font-size:12px" @change="loadSourceMappings">
              <option v-for="s in sources" :key="s.sourceId" :value="s.sourceId">{{ s.sourceName }} ({{ s.baseUrl }})</option>
            </select>
            <button class="btn btn-outline btn-sm" @click="openSourcesView">+ 去数据源导入更多 API</button>
          </div>
        </div>
        <table class="data-table">
          <thead><tr><th style="width:42px">选</th><th>源 HTTP 接口</th><th>映射 MCP Tool 名（可改）</th><th>Tool 中文描述（供大模型理解）</th><th>风险等级</th><th>在线试调</th></tr></thead>
          <tbody>
            <tr v-for="row in wizRows" :key="row.apiCode" :style="row.checked && row.riskLevel === 'HIGH_RISK' ? { background: '#fef2f2' } : null">
              <td><input type="checkbox" v-model="row.checked" /></td>
              <td style="white-space:nowrap">
                <span class="badge" :class="row.method === 'GET' ? 'badge-green' : row.method === 'DELETE' ? 'badge-red' : 'badge-blue'">{{ row.method }}</span>
                <code style="margin-left:4px">{{ row.path }}</code>
              </td>
              <td><input v-model="row.toolName" class="form-input" style="padding:4px 8px;font-size:12px;font-family:monospace" /></td>
              <td><input v-model="row.desc" class="form-input" style="padding:4px 8px;font-size:12px" /></td>
              <td>
                <select v-model="row.riskLevel" class="form-select" style="padding:4px 8px;font-size:12px">
                  <option value="READ_ONLY">READ_ONLY</option>
                  <option value="WRITE">WRITE</option>
                  <option value="HIGH_RISK">HIGH_RISK</option>
                </select>
              </td>
              <td><button class="btn btn-outline btn-sm" @click="testApiCall(wiz.sourceId, row.method, row.path)">⚡ 试调源 API</button></td>
            </tr>
            <tr v-if="!wizRows.length">
              <td colspan="6" style="text-align:center;color:#94a3b8;padding:20px">当前数据源暂无接口，请点击右上角「+ 去数据源导入更多 API」</td>
            </tr>
          </tbody>
        </table>
      </div>
    </template>

    <!-- 在线试调结果弹窗 -->
    <div v-if="testResult" class="backdrop" @click.self="testResult = null">
      <div class="modal" style="max-width:640px">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px">
          <h3 style="margin:0">⚡ 源 API 在线试调结果</h3>
          <button class="btn-link" @click="testResult = null">✕ 关闭</button>
        </div>
        <div style="display:flex;gap:8px;margin-bottom:10px;font-size:12px">
          <span class="badge" :class="testResult.ok ? 'badge-green' : 'badge-red'">HTTP {{ testResult.status }}</span>
          <span class="badge badge-blue">耗时 {{ testResult.latencyMs }}ms</span>
          <code style="overflow:hidden;text-overflow:ellipsis;white-space:nowrap">{{ testResult.method }} {{ testResult.url }}</code>
        </div>
        <pre class="code-block" style="max-height:320px;overflow:auto">{{ testResult.body || testResult.error }}</pre>
      </div>
    </div>
  </ConsoleShell>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted } from "vue";
import { useRouter } from "vue-router";
import ConsoleShell from "../components/ConsoleShell.vue";
import PaginationBar from "../components/PaginationBar.vue";
import NacosSyncWorkbench from "../components/NacosSyncWorkbench.vue";
import { usePagination } from "../composables/usePagination.js";
import { api, toast } from "../api.js";

const router = useRouter();
const viewMode = ref("list"); // list | sources | wizard
const wrappers = ref([]);
const sources = ref([]);
const apps = ref([]);
const categories = ref([]);
const statusFilter = ref("ALL");
const sourceFilter = ref("");

// Data source state
const activeSource = ref(null);
const showSrcSecret = ref(false);
const importTab = ref("openapi");
const srcForm = reactive({ sourceName: "", baseUrl: "", authType: "NONE", authHeaderName: "Authorization", authSecret: "", basicUser: "", basicPass: "" });
const openapiForm = reactive({ url: "", jsonText: "" });
const showApiModal = ref(false);
const selectedApiCodes = ref([]);
const manualApi = reactive({ apiCode: "", method: "GET", path: "", cnName: "", description: "", defaultTool: "", risk: "READ_ONLY" });
const showNewSourceModal = ref(false);
const newSrc = reactive({ sourceName: "", sourceType: "OPENAPI", baseUrl: "", authType: "NONE", authHeaderName: "X-API-Key", authSecret: "", basicUser: "", basicPass: "" });
const egressInfo = reactive({ mode: "BLOCK_PRIVATE_ALLOW_WHITELIST", enforcement: "ENFORCE", enabledRuleCount: 0 });
const ssrfAlert = ref(null);
const precheckOk = ref(null);

// Wizard state
const editingCode = ref("");
const previewWf = ref(null);
const wiz = reactive({ nameCn: "", nameEn: "", appCode: "00601001", categoryId: "marketing", version: "v1.0.0", wrapMode: "GATEWAY_PROXY", sourceId: "" });
const wizRows = ref([]);
const testResult = ref(null);

const filteredWrappers = computed(() => {
  return wrappers.value.filter((w) => {
    if (statusFilter.value === "DRAFT" && w.status !== "DRAFT" && w.draftStatus !== "DRAFT") return false;
    if (statusFilter.value === "PUBLISHING" && w.status !== "PUBLISHING" && w.draftStatus !== "PUBLISHING") return false;
    if (statusFilter.value === "PUBLISHED" && w.status !== "PUBLISHED") return false;
    if (sourceFilter.value && w.wrapperConfig?.sourceId !== sourceFilter.value) return false;
    return true;
  });
});

const activeSourceApis = computed(() => activeSource.value?.apis || []);
const wrappersPager = usePagination(filteredWrappers, { pageSize: 10 });
const sourceApisPager = usePagination(activeSourceApis, { pageSize: 10 });
watch([statusFilter, sourceFilter], () => wrappersPager.resetPage());
watch(() => activeSource.value?.sourceId, () => sourceApisPager.resetPage());

const hasSelectedHighRisk = computed(() => wizRows.value.some((r) => r.checked && r.riskLevel === "HIGH_RISK"));

async function loadAll() {
  const [wRes, sRes, aRes, cRes, eRes] = await Promise.all([
    api("/api/v1/console/wrappers"),
    api("/api/v1/console/api-sources"),
    api("/api/v1/console/orgs-apps"),
    api("/api/v1/console/categories?scope=MCP"),
    api("/api/v1/console/network/egress").catch(() => ({ mode: "BLOCK_PRIVATE_ALLOW_WHITELIST", enabledRuleCount: 0 })),
  ]);
  wrappers.value = wRes.items || [];
  sources.value = sRes.items || [];
  apps.value = aRes.apps || [];
  categories.value = cRes.items || [];
  egressInfo.mode = eRes.mode || "BLOCK_PRIVATE_ALLOW_WHITELIST";
  egressInfo.enforcement = eRes.enforcement || "ENFORCE";
  egressInfo.enabledRuleCount = eRes.enabledRuleCount || 0;
  if (activeSource.value) {
    const refreshed = sources.value.find((x) => x.sourceId === activeSource.value.sourceId);
    if (refreshed) selectSource(refreshed);
  } else if (sources.value.length) {
    selectSource(sources.value[0]);
  }
}

function handleEgressErr(e) {
  if (e?.data?.errorCode === "SSRF_EGRESS_BLOCKED") {
    precheckOk.value = null;
    ssrfAlert.value = e.data;
  }
  toast(e.message);
}

async function precheckUrl(url) {
  if (!url || !url.trim()) { toast("请先填写 Base URL"); return; }
  ssrfAlert.value = null;
  precheckOk.value = null;
  try {
    const r = await api("/api/v1/console/network/egress/check", { method: "POST", body: { url: url.trim() } });
    if (r.allowed) {
      precheckOk.value = r;
      toast("✓ " + r.message);
    } else {
      ssrfAlert.value = r;
      toast(r.message);
    }
  } catch (e) { handleEgressErr(e); }
}

function selectSource(s) {
  activeSource.value = s;
  selectedApiCodes.value = [];
  showSrcSecret.value = false;
  srcForm.sourceName = s.sourceName || "";
  srcForm.baseUrl = s.baseUrl || "";
  srcForm.authType = s.authType || "NONE";
  srcForm.authHeaderName = s.authHeaderName || (srcForm.authType === "API_KEY" ? "X-API-Key" : "Authorization");
  srcForm.authSecret = s.authSecret || "";
  if (srcForm.authType === "BASIC" && srcForm.authSecret.includes(":")) {
    const idx = srcForm.authSecret.indexOf(":");
    srcForm.basicUser = srcForm.authSecret.slice(0, idx);
    srcForm.basicPass = srcForm.authSecret.slice(idx + 1);
  } else {
    srcForm.basicUser = "";
    srcForm.basicPass = "";
  }
  openapiForm.url = s.openapiUrl || "";
  openapiForm.jsonText = "";
}

function onAuthTypeChange(target) {
  if (target.authType === "API_KEY" && (!target.authHeaderName || target.authHeaderName === "Authorization")) {
    target.authHeaderName = "X-API-Key";
  } else if (target.authType === "BEARER" || target.authType === "BASIC") {
    target.authHeaderName = "Authorization";
  }
}

async function copyVal(val, msg) {
  if (!val) { toast("当前无内容可复制"); return; }
  try { await navigator.clipboard.writeText(val); toast("✓ " + msg); } catch { toast("复制失败"); }
}

function openSourcesView() {
  if (!activeSource.value && sources.value.length) selectSource(sources.value[0]);
  viewMode.value = "sources";
}

async function createNewSource() {
  if (!newSrc.sourceName.trim() || !newSrc.baseUrl.trim()) { toast("请填写数据源名称和 Base URL"); return; }
  const payload = { ...newSrc };
  if (payload.authType === "BASIC") {
    payload.authHeaderName = "Authorization";
    payload.authSecret = `${payload.basicUser || ""}:${payload.basicPass || ""}`;
  } else if (payload.authType === "NONE") {
    payload.authSecret = "";
  }
  try {
    const r = await api("/api/v1/console/api-sources", { method: "POST", body: payload });
    showNewSourceModal.value = false;
    newSrc.sourceName = ""; newSrc.baseUrl = ""; newSrc.authSecret = ""; newSrc.basicUser = ""; newSrc.basicPass = "";
    toast("✓ " + r.message);
    await loadAll();
    const created = sources.value.find((x) => x.sourceId === r.source.sourceId);
    if (created) selectSource(created);
  } catch (e) {
    if (e?.data?.errorCode === "SSRF_EGRESS_BLOCKED") showNewSourceModal.value = false;
    handleEgressErr(e);
  }
}

async function saveActiveSource() {
  const payload = { ...srcForm };
  if (payload.authType === "BASIC") {
    payload.authHeaderName = "Authorization";
    payload.authSecret = `${payload.basicUser || ""}:${payload.basicPass || ""}`;
  } else if (payload.authType === "NONE") {
    payload.authSecret = "";
  }
  try {
    ssrfAlert.value = null;
    const r = await api(`/api/v1/console/api-sources/${activeSource.value.sourceId}`, { method: "PUT", body: payload });
    toast("✓ " + r.message);
    await loadAll();
  } catch (e) { handleEgressErr(e); }
}

async function deleteActiveSource() {
  if (!activeSource.value) return;
  try {
    const r = await api(`/api/v1/console/api-sources/${activeSource.value.sourceId}`, { method: "DELETE" });
    toast("✓ " + r.message);
    activeSource.value = null;
    await loadAll();
  } catch (e) { toast(e.message); }
}

const allApisChecked = computed(() => {
  const list = activeSource.value?.apis || [];
  return list.length > 0 && selectedApiCodes.value.length === list.length;
});

function toggleAllApis(e) {
  selectedApiCodes.value = e.target.checked ? (activeSource.value?.apis || []).map((x) => x.apiCode) : [];
}

function openApiModal(a) {
  if (a) {
    manualApi.apiCode = a.apiCode;
    manualApi.method = a.method || "GET";
    manualApi.path = a.path || "";
    manualApi.cnName = a.cnName || "";
    manualApi.description = a.description || "";
    manualApi.defaultTool = a.defaultTool || "";
    manualApi.risk = a.risk || "READ_ONLY";
  } else {
    manualApi.apiCode = "";
    manualApi.method = "GET";
    manualApi.path = "";
    manualApi.cnName = "";
    manualApi.description = "";
    manualApi.defaultTool = "";
    manualApi.risk = "READ_ONLY";
  }
  showApiModal.value = true;
}

async function saveApiModal() {
  if (!manualApi.path.trim() || !manualApi.cnName.trim()) { toast("请填写接口路径和中文名称"); return; }
  try {
    const r = await api(`/api/v1/console/api-sources/${activeSource.value.sourceId}/apis`, { method: "POST", body: { ...manualApi } });
    showApiModal.value = false;
    toast("✓ " + r.message);
    await loadAll();
  } catch (e) { toast(e.message); }
}

async function batchDeleteApis() {
  for (const code of selectedApiCodes.value) {
    await api(`/api/v1/console/api-sources/${activeSource.value.sourceId}/apis/${code}`, { method: "DELETE" });
  }
  toast(`✓ 已批量删除 ${selectedApiCodes.value.length} 个接口`);
  selectedApiCodes.value = [];
  await loadAll();
}

async function testActiveSource() {
  try {
    ssrfAlert.value = null;
    const r = await api(`/api/v1/console/api-sources/${activeSource.value.sourceId}/test`, { method: "POST" });
    toast(r.message);
    await loadAll();
  } catch (e) {
    handleEgressErr(e);
    await loadAll();
  }
}

async function handleOpenApiFile(e) {
  const f = e.target?.files?.[0];
  if (!f) return;
  openapiForm.jsonText = await f.text();
  toast(`已加载文件 ${f.name}，点击「解析并导入接口」即可导入`);
}

async function runImportOpenApi() {
  try {
    ssrfAlert.value = null;
    const r = await api(`/api/v1/console/api-sources/${activeSource.value.sourceId}/import-openapi`, {
      method: "POST",
      body: { openapiUrl: openapiForm.url.trim(), openapiJson: openapiForm.jsonText.trim() },
    });
    toast("✓ " + r.message);
    openapiForm.jsonText = "";
    await loadAll();
  } catch (e) { handleEgressErr(e); }
}

async function addManualApi() {
  try {
    const r = await api(`/api/v1/console/api-sources/${activeSource.value.sourceId}/apis`, { method: "POST", body: { ...manualApi } });
    toast("✓ " + r.message);
    manualApi.path = ""; manualApi.cnName = ""; manualApi.defaultTool = "";
    await loadAll();
  } catch (e) { toast(e.message); }
}

async function removeApi(sourceId, apiCode) {
  try {
    const r = await api(`/api/v1/console/api-sources/${sourceId}/apis/${apiCode}`, { method: "DELETE" });
    toast("✓ " + r.message);
    await loadAll();
  } catch (e) { toast(e.message); }
}

async function runSyncGateway() {
  try {
    const r = await api(`/api/v1/console/api-sources/${activeSource.value.sourceId}/sync-gateway`, { method: "POST" });
    toast("✓ " + r.message);
    await loadAll();
  } catch (e) { toast(e.message); }
}

async function testApiCall(sourceId, method, path) {
  try {
    ssrfAlert.value = null;
    testResult.value = await api(`/api/v1/console/api-sources/${sourceId}/test-api`, { method: "POST", body: { method, path, arguments: {} } });
  } catch (e) { handleEgressErr(e); }
}

function loadSourceMappings(existingMappings = []) {
  const src = sources.value.find((s) => s.sourceId === wiz.sourceId);
  const byCode = new Map(existingMappings.map((m) => [m.apiCode, m]));
  wizRows.value = (src?.apis || []).map((a) => {
    const old = byCode.get(a.apiCode);
    return {
      checked: existingMappings.length ? Boolean(old) : true,
      apiCode: a.apiCode,
      sourceId: src.sourceId,
      method: a.method,
      path: a.path,
      toolName: old?.toolName || a.defaultTool,
      toolCnName: old?.toolCnName || a.cnName,
      desc: old?.desc || a.description || a.cnName,
      riskLevel: old?.riskLevel || a.risk || "READ_ONLY",
    };
  });
}

async function refreshPreview() {
  previewWf.value = await api("/api/v1/workflows/preview-match", {
    method: "POST",
    body: { appCode: wiz.appCode, categoryId: wiz.categoryId, invokeMode: "REMOTE" },
  }).catch(() => null);
}

async function openCreateWizard() {
  editingCode.value = "";
  wiz.nameCn = "";
  wiz.nameEn = "";
  wiz.appCode = apps.value[0]?.appCode || "00601001";
  wiz.categoryId = categories.value[0]?.id || "marketing";
  wiz.version = "v1.0.0";
  wiz.wrapMode = "GATEWAY_PROXY";
  wiz.sourceId = sources.value[0]?.sourceId || "";
  loadSourceMappings([]);
  viewMode.value = "wizard";
  await refreshPreview();
}

async function openEditWizard(w) {
  editingCode.value = w.mcpCode;
  wiz.nameCn = w.nameCn || "";
  wiz.nameEn = w.nameEn || "";
  wiz.appCode = w.appCode || apps.value[0]?.appCode || "00601001";
  wiz.categoryId = w.categoryId || categories.value[0]?.id || "marketing";
  wiz.version = w.version || "v1.0.0";
  wiz.wrapMode = w.wrapperConfig?.wrapMode || "GATEWAY_PROXY";
  wiz.sourceId = w.wrapperConfig?.sourceId || sources.value[0]?.sourceId || "";
  loadSourceMappings(w.wrapperConfig?.mappings || []);
  viewMode.value = "wizard";
  await refreshPreview();
}

async function saveWizard(action) {
  const chosen = wizRows.value.filter((r) => r.checked).map(({ checked, ...rest }) => rest);
  if (!wiz.nameCn.trim() || !wiz.nameEn.trim()) { toast("请填写封装后 MCP 中英文名称"); return; }
  if (!chosen.length) { toast("请至少勾选 1 个三方 API 接口"); return; }
  const payload = { ...wiz, mappings: chosen, action };
  try {
    const r = editingCode.value
      ? await api(`/api/v1/console/wrappers/${editingCode.value}`, { method: "PUT", body: payload })
      : await api("/api/v1/console/wrappers", { method: "POST", body: payload });
    toast("✓ " + r.message);
    viewMode.value = "list";
    await loadAll();
  } catch (e) { toast(e.message); }
}

async function mcpAct(code, a) {
  try {
    const r = await api(`/api/v1/console/mcps/${code}/${a}`, { method: "POST" });
    toast("✓ " + r.message);
    await loadAll();
  } catch (e) { toast(e.message); }
}

onMounted(loadAll);
</script>
