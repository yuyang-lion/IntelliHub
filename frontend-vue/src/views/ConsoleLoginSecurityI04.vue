<template>
  <div class="ls-root">
    <!-- 顶部标题栏 -->
    <div class="ls-header">
      <div>
        <h2 class="ls-title">登录与安全</h2>
        <div class="ls-subtitle">
          管理员工登录方式与企业单点登录（SSO）、账号与网关安全策略，以及全站在线会话
        </div>
      </div>
      <div class="ls-header-actions">
        <button
          v-if="activeTab === 'sso' && canManage"
          type="button"
          class="btn btn-primary btn-sm"
          @click="openCreateProvider"
        >
          + 添加单点登录
        </button>
        <button
          v-else-if="activeTab === 'policy' && canManage"
          type="button"
          class="btn btn-primary btn-sm"
          :disabled="savingPolicy"
          @click="savePolicy"
        >
          {{ savingPolicy ? '保存中...' : '保存策略更改' }}
        </button>
      </div>
    </div>

    <!-- 3 下划线 Tab -->
    <div class="ls-tabs">
      <button type="button" class="ls-tab" :class="{ active: activeTab === 'sso' }" @click="activeTab = 'sso'">
        登录方式与单点登录
        <span class="ls-tab-badge">{{ enabledWebSsoCount }}</span>
      </button>
      <button type="button" class="ls-tab" :class="{ active: activeTab === 'policy' }" @click="activeTab = 'policy'">
        安全与令牌策略
      </button>
      <button type="button" class="ls-tab" :class="{ active: activeTab === 'sessions' }" @click="activeTab = 'sessions'">
        在线会话管理
        <span class="ls-tab-badge">{{ sessions.length }}</span>
      </button>
    </div>

    <!-- ==================== Tab 1：登录方式与单点登录 ==================== -->
    <template v-if="activeTab === 'sso'">
      <!-- 区块 A：基础登录方式与准入控制 -->
      <div class="ls-card">
        <div class="ls-card-head">
          <div>
            <h3 class="ls-card-title">基础登录方式与准入控制</h3>
            <div class="ls-card-desc">实时控制智枢登录页展示的认证方式与准入规则，修改即时同步至登录页</div>
          </div>
          <span v-if="authCfg.enforceSsoOnly" class="ls-pill warn">🛡 已开启强制单点登录管控</span>
          <span v-else class="ls-pill blue">混合登录模式</span>
        </div>

        <div class="ls-method-list">
          <!-- 1. 账号密码登录 -->
          <div class="ls-method-row">
            <div class="ls-method-left">
              <div class="ls-method-title-row">
                <strong>账号密码登录</strong>
                <span class="ls-pill" :class="authCfg.passwordLoginEnabled ? 'green' : 'neutral'">
                  {{ authCfg.passwordLoginEnabled ? '已启用' : '已停用' }}
                </span>
                <span class="ls-pill blue">保留超管应急登录</span>
              </div>
              <div class="ls-method-desc">
                允许员工使用 4A 主账号 / 工号与密码登录；支持连续输错 {{ authCfg.maxFailedAttempts }} 次自动锁定保护。
              </div>
            </div>
            <label class="ls-switch">
              <input
                type="checkbox"
                v-model="authCfg.passwordLoginEnabled"
                :disabled="!canManage"
                @change="saveQuickToggle('passwordLoginEnabled')"
              />
              <span class="ls-slider"></span>
            </label>
          </div>

          <!-- 2. 启用 SSO 后禁用普通员工本地密码 -->
          <div class="ls-method-row" :class="{ highlight: authCfg.enforceSsoOnly }">
            <div class="ls-method-left">
              <div class="ls-method-title-row">
                <strong>强制使用企业单点登录（禁用普通员工本地密码与短信）</strong>
                <span class="ls-pill" :class="authCfg.enforceSsoOnly ? 'warn' : 'neutral'">
                  {{ authCfg.enforceSsoOnly ? '已强制生效' : '未强制' }}
                </span>
              </div>
              <div class="ls-method-desc">
                开启后，登录页自动隐藏普通账密与短信入口，仅允许通过下方已启用的企业 SSO 登录；同时保留默认折叠的「平台超级管理员应急通道」防止 IdP 故障锁死。
              </div>
            </div>
            <label class="ls-switch">
              <input
                type="checkbox"
                v-model="authCfg.enforceSsoOnly"
                :disabled="!canManage || enabledWebSsoCount === 0"
                @change="saveQuickToggle('enforceSsoOnly')"
              />
              <span class="ls-slider"></span>
            </label>
          </div>

          <!-- 3. 手机短信验证码登录 -->
          <div class="ls-method-row">
            <div class="ls-method-left">
              <div class="ls-method-title-row">
                <strong>手机短信验证码登录</strong>
                <span class="ls-pill" :class="authCfg.smsLoginEnabled ? 'green' : 'neutral'">
                  {{ authCfg.smsLoginEnabled ? '已启用' : '已停用' }}
                </span>
              </div>
              <div class="ls-method-desc">
                允许员工输入企业手机号并获取动态短信验证码快捷登录平台。
              </div>
            </div>
            <label class="ls-switch">
              <input
                type="checkbox"
                v-model="authCfg.smsLoginEnabled"
                :disabled="!canManage"
                @change="saveQuickToggle('smsLoginEnabled')"
              />
              <span class="ls-slider"></span>
            </label>
          </div>

          <!-- 4. 首次 SSO 自动建号 -->
          <div class="ls-method-row">
            <div class="ls-method-left">
              <div class="ls-method-title-row">
                <strong>首次单点登录自动建号</strong>
                <span class="ls-pill" :class="authCfg.ssoAutoProvision ? 'green' : 'neutral'">
                  {{ authCfg.ssoAutoProvision ? '自动开户' : '仅限已录入员工' }}
                </span>
              </div>
              <div class="ls-method-desc">
                新员工首次通过企业单点登录进入智枢时自动创建平台账号，并赋予指定默认岗位角色。
              </div>
            </div>
            <div style="display:flex;align-items:center;gap:12px;flex-shrink:0">
              <select
                v-if="authCfg.ssoAutoProvision"
                v-model="authCfg.ssoDefaultRole"
                class="form-select"
                style="width:auto;min-width:140px;padding:5px 10px;font-size:12px"
                :disabled="!canManage"
                @change="saveQuickToggle('ssoDefaultRole')"
              >
                <option value="CONSUMER">默认：普通消费者</option>
                <option value="PROVIDER">默认：能力提供者</option>
                <option value="TECH_REVIEWER">默认：技术审核员</option>
              </select>
              <label class="ls-switch">
                <input
                  type="checkbox"
                  v-model="authCfg.ssoAutoProvision"
                  :disabled="!canManage"
                  @change="saveQuickToggle('ssoAutoProvision')"
                />
                <span class="ls-slider"></span>
              </label>
            </div>
          </div>
        </div>
      </div>

      <!-- 区块 B：企业单点登录（SSO）连接列表 -->
      <div class="ls-card">
        <div class="ls-card-head">
          <div>
            <h3 class="ls-card-title">企业单点登录（SSO）与目录连接（{{ providers.length }}）</h3>
            <div class="ls-card-desc">
              开启「登录页显示」且状态为「已启用」的连接会自动出现在智枢登录页；目录同步类（如 LDAP）可仅用于后台组织同步。
            </div>
          </div>
          <button v-if="canManage" type="button" class="btn btn-outline btn-sm" @click="openCreateProvider">
            + 添加单点登录
          </button>
        </div>

        <div class="ls-sso-list">
          <div v-for="p in providers" :key="p.id" class="ls-sso-row" :class="{ disabled: !p.enabled }">
            <div class="ls-sso-left">
              <div class="ls-sso-title-row">
                <strong style="font-size:14px;color:#0f172a">{{ p.name }}</strong>
                <span class="ls-pill neutral">{{ p.protocol }}</span>
                <span v-if="p.isPrimary" class="ls-pill blue">推荐主入口</span>
                <span class="ls-pill" :class="p.enabled ? 'green' : 'neutral'">
                  {{ p.enabled ? '已启用' : '已停用' }}
                </span>
                <span class="ls-pill" :class="p.webLoginEnabled ? 'indigo' : 'neutral'">
                  {{ p.webLoginEnabled ? '登录页可见' : '仅后台目录同步' }}
                </span>
              </div>
              <div class="ls-sso-meta">
                <span>发现地址 / 端点：<code>{{ p.issuerUrl || '未配置' }}</code></span>
                <span>·</span>
                <span>最近探测：{{ p.lastTest || '尚未测试' }}</span>
              </div>
            </div>
            <div class="ls-sso-actions">
              <button v-if="canManage" type="button" class="btn btn-outline btn-sm" @click="openEditProvider(p)">配置</button>
              <button v-if="canManage" type="button" class="btn btn-outline btn-sm" @click="testProvider(p.id)">⚡ 测试</button>
              <button v-if="canManage" type="button" class="btn btn-outline btn-sm" @click="toggleProvider(p.id)">
                {{ p.enabled ? '停用' : '启用' }}
              </button>
              <button
                v-if="canManage && !p.builtin"
                type="button"
                class="btn-link danger"
                style="font-size:12px;margin-left:4px"
                @click="deleteProvider(p)"
              >
                删除
              </button>
            </div>
          </div>
        </div>
      </div>
    </template>

    <!-- ==================== Tab 2：安全与令牌策略 ==================== -->
    <template v-else-if="activeTab === 'policy'">
      <!-- 卡片 1：账号登录与会话安全 -->
      <div class="ls-split-card">
        <div class="ls-split-left">
          <span class="ls-pill blue" style="margin-bottom:8px">面向员工网页登录</span>
          <h3 class="ls-card-title" style="margin-bottom:6px">账号登录与会话安全</h3>
          <div class="ls-card-desc">
            控制员工登录智枢门户与管控台的会话保持时长与防密码爆破阈值。离职或停用账号的会话会实时失效。
          </div>
        </div>

        <div class="ls-split-right">
          <div class="ls-field-label">登录保持方式</div>
          <div class="ls-radio-grid">
            <div
              class="ls-radio-card"
              :class="{ selected: authCfg.persistentSession }"
              @click="canManage && (authCfg.persistentSession = true)"
            >
              <span class="ls-radio-dot" :class="{ checked: authCfg.persistentSession }"></span>
              <div>
                <div class="ls-radio-title">保持登录状态（推荐）</div>
                <div class="ls-radio-desc">关闭浏览器后在有效期内免重复登录</div>
              </div>
            </div>
            <div
              class="ls-radio-card"
              :class="{ selected: !authCfg.persistentSession }"
              @click="canManage && (authCfg.persistentSession = false)"
            >
              <span class="ls-radio-dot" :class="{ checked: !authCfg.persistentSession }"></span>
              <div>
                <div class="ls-radio-title">仅本次浏览器会话有效</div>
                <div class="ls-radio-desc">关闭浏览器窗口后下次打开需重新认证</div>
              </div>
            </div>
          </div>

          <div class="ls-two-col">
            <div>
              <div class="ls-field-label">登录有效时长</div>
              <div class="ls-inline-ctrl">
                <input
                  v-model.number="authCfg.sessionTtlHours"
                  type="number"
                  min="1"
                  max="720"
                  class="form-input"
                  style="width:76px;padding:6px 10px"
                  :disabled="!canManage"
                />
                <span style="font-size:12.5px;color:#475569">小时</span>
                <button
                  v-for="opt in [{ l: '2h', v: 2 }, { l: '8h', v: 8 }, { l: '24h', v: 24 }, { l: '7天', v: 168 }]"
                  :key="opt.v"
                  type="button"
                  class="ls-chip"
                  :class="{ active: authCfg.sessionTtlHours === opt.v }"
                  :disabled="!canManage"
                  @click="authCfg.sessionTtlHours = opt.v"
                >
                  {{ opt.l }}
                </button>
              </div>
              <div class="ls-field-hint">超过有效时长后自动跳转重新登录（同步展示在登录页）</div>
            </div>

            <div>
              <div class="ls-field-label">密码连续输错锁定</div>
              <div class="ls-inline-ctrl">
                <input
                  v-model.number="authCfg.maxFailedAttempts"
                  type="number"
                  min="3"
                  max="20"
                  class="form-input"
                  style="width:68px;padding:6px 10px"
                  :disabled="!canManage"
                />
                <span style="font-size:12.5px;color:#475569">次失败后自动锁定 15 分钟</span>
              </div>
              <div class="ls-field-hint">防止暴力破解攻击，管理员可在「账户管理」提前解锁</div>
            </div>
          </div>
        </div>
      </div>

      <!-- 卡片 2：MCP 网关调用与密钥安全 -->
      <div class="ls-split-card">
        <div class="ls-split-left">
          <span class="ls-pill indigo" style="margin-bottom:8px">面向 AI 客户端与网关调用</span>
          <h3 class="ls-card-title" style="margin-bottom:6px">MCP 网关调用与密钥安全</h3>
          <div class="ls-card-desc">
            控制企业应用主 API Key 与个人访问令牌（PAT）的轮换过渡窗口，以及高危写操作工具调用的人工二次确认规则。
          </div>
        </div>

        <div class="ls-split-right">
          <!-- 密钥轮换双活过渡期 -->
          <div class="ls-sub-box">
            <div class="ls-sub-box-head">
              <div>
                <strong style="font-size:13px;color:#0f172a">密钥轮换双活过渡期（应用主 Key 与个人 PAT 通用默认策略）</strong>
                <div style="font-size:11.5px;color:#64748b;margin-top:2px">
                  轮换密钥后，旧密钥在过渡期内仍可正常调用，保障业务平滑切换零中断
                </div>
              </div>
              <label class="ls-switch">
                <input type="checkbox" v-model="authCfg.keyRotationEnabled" :disabled="!canManage" />
                <span class="ls-slider"></span>
              </label>
            </div>
            <div class="ls-inline-ctrl" style="margin-top:10px;flex-wrap:wrap">
              <span style="font-size:12px;color:#475569">旧密钥保留有效：</span>
              <input
                v-model.number="authCfg.keyRotationGraceHours"
                type="number"
                min="0"
                max="168"
                class="form-input"
                style="width:72px;padding:5px 8px"
                :disabled="!canManage || !authCfg.keyRotationEnabled"
              />
              <span style="font-size:12px;color:#64748b">小时（最大 168h）</span>
              <button
                type="button"
                class="ls-chip"
                :class="{ active: !authCfg.keyRotationEnabled || authCfg.keyRotationGraceHours === 0 }"
                :disabled="!canManage"
                @click="authCfg.keyRotationEnabled = false; authCfg.keyRotationGraceHours = 0"
              >
                立即失效
              </button>
              <button
                v-for="h in [12, 24, 48, 72]"
                :key="h"
                type="button"
                class="ls-chip"
                :class="{ active: authCfg.keyRotationEnabled && authCfg.keyRotationGraceHours === h }"
                :disabled="!canManage"
                @click="authCfg.keyRotationEnabled = true; authCfg.keyRotationGraceHours = h"
              >
                {{ h }}h
              </button>
            </div>
          </div>

          <!-- 高危工具人工二次确认 -->
          <div class="ls-method-row" style="background:#fff">
            <div class="ls-method-left">
              <div class="ls-method-title-row">
                <strong>高危工具调用强制人工二次确认（HITL）</strong>
              </div>
              <div class="ls-method-desc">
                当 AI 调用标记为「高危写操作」的 MCP 工具时，网关自动挂起并弹出确认框，由操作人审批后才放行执行。
              </div>
            </div>
            <label class="ls-switch">
              <input type="checkbox" v-model="authCfg.requireMfaHighRisk" :disabled="!canManage" />
              <span class="ls-slider"></span>
            </label>
          </div>

          <!-- 默认折叠的高级协议与合规选项 -->
          <div class="ls-adv-box">
            <button type="button" class="ls-adv-toggle" @click="showAdvanced = !showAdvanced">
              <span style="font-weight:700;color:#475569">
                {{ showAdvanced ? '▾' : '▸' }} 高级协议与合规选项（默认折叠，仅供安全架构师调整）
              </span>
              <span class="ls-pill neutral">OAuth 2.1 · OBO · RFC 9728</span>
            </button>
            <div v-if="showAdvanced" class="ls-adv-body">
              <div style="display:flex;gap:24px;flex-wrap:wrap;font-size:12.5px;color:#334155">
                <label style="display:flex;align-items:center;gap:6px;cursor:pointer">
                  <input type="checkbox" v-model="authCfg.enforcePkce" :disabled="!canManage" />
                  强制 OAuth 2.1 PKCE (S256)
                </label>
                <label style="display:flex;align-items:center;gap:6px;cursor:pointer">
                  <input type="checkbox" v-model="authCfg.defaultObo" :disabled="!canManage" />
                  默认启用 OBO 身份透传隔离
                </label>
              </div>
              <div>
                <div class="ls-field-label" style="margin-bottom:4px">受保护资源元数据地址 (RFC 9728)</div>
                <input
                  v-model="authCfg.rfc9728Endpoint"
                  class="form-input"
                  style="font-size:12.5px"
                  :disabled="!canManage"
                />
              </div>
            </div>
          </div>

          <div v-if="canManage" style="display:flex;justify-content:flex-end;padding-top:4px">
            <button type="button" class="btn btn-primary" :disabled="savingPolicy" @click="savePolicy">
              {{ savingPolicy ? '保存中...' : '保存策略更改' }}
            </button>
          </div>
        </div>
      </div>
    </template>

    <!-- ==================== Tab 3：在线会话管理 ==================== -->
    <template v-else>
      <div class="ls-filter-bar">
        <div class="ls-filter-left">
          <input
            v-model="sessionKeyword"
            class="form-input"
            style="width:250px;padding:7px 11px;font-size:12.5px"
            placeholder="🔍 搜索用户姓名、工号、IP 或设备..."
          />
          <select v-model="sessionMethodFilter" class="form-select" style="width:auto;padding:7px 10px;font-size:12.5px">
            <option value="">登录方式：全部</option>
            <option v-for="m in sessionLoginTypes" :key="m" :value="m">{{ m }}</option>
          </select>
          <select v-model="sessionClientFilter" class="form-select" style="width:auto;padding:7px 10px;font-size:12.5px">
            <option value="">客户端：全部</option>
            <option value="BROWSER">桌面 / 移动浏览器</option>
            <option value="API_SCRIPT">API / 脚本客户端</option>
            <option value="MCP_CLIENT">MCP 客户端</option>
          </select>
        </div>
        <div class="ls-filter-right">
          <span class="ls-pill blue">在线 {{ sessions.length }} 会话 · {{ distinctOnlineUsers }} 位员工</span>
          <button
            v-if="canManage && scriptSessionCount > 0"
            type="button"
            class="btn btn-outline btn-sm"
            style="color:#dc2626;border-color:#fecaca;background:#fef2f2"
            @click="cleanupScripts"
          >
            一键清理脚本会话 ({{ scriptSessionCount }})
          </button>
        </div>
      </div>

      <div class="card" style="padding:0;overflow:hidden">
        <table class="data-table">
          <thead>
            <tr>
              <th>用户</th>
              <th>登录方式</th>
              <th>设备与客户端</th>
              <th>登录 IP</th>
              <th>最近活跃时间</th>
              <th>状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="s in sessionsPager.pagedItems.value"
              :key="s.sessionId"
              :style="s.isCurrent ? 'background:#f8fbff' : ''"
            >
              <td>
                <div style="font-weight:700;color:#0f172a">{{ s.userName }}</div>
                <div style="font-size:11px;color:#64748b">{{ s.empNo || s.userId }}</div>
              </td>
              <td>
                <span class="ls-pill" :class="loginTypeClass(s.loginType)">{{ s.loginType }}</span>
              </td>
              <td>
                <span style="font-size:12.5px;color:#334155">
                  {{ s.clientCategory === 'API_SCRIPT' ? '⚙' : s.clientCategory === 'MCP_CLIENT' ? '⚡' : '💻' }}
                  {{ s.clientDisplay || s.device }}
                </span>
              </td>
              <td><code>{{ s.ip }}</code></td>
              <td style="font-size:12px;color:#64748b">{{ s.lastActiveAt }}</td>
              <td>
                <span v-if="s.isCurrent" class="ls-pill blue">● 当前会话</span>
                <span v-else class="ls-pill green">● 活跃中</span>
              </td>
              <td>
                <div style="display:flex;gap:10px;align-items:center">
                  <button type="button" class="btn-link" @click="detailSession = s">详情</button>
                  <span v-if="s.isCurrent" style="font-size:12px;color:#94a3b8" title="当前正在使用的会话受保护不可误踢">受保护</span>
                  <button
                    v-else-if="canManage"
                    type="button"
                    class="btn-link danger"
                    @click="kickSession(s.sessionId)"
                  >
                    强制下线
                  </button>
                </div>
              </td>
            </tr>
            <tr v-if="!sessionsPager.pagedItems.value.length">
              <td colspan="7" style="text-align:center;color:#94a3b8;padding:32px">暂无匹配的在线会话</td>
            </tr>
          </tbody>
        </table>
        <PaginationBar
          v-model:page="sessionsPager.page.value"
          v-model:page-size="sessionsPager.pageSize.value"
          :total="sessionsPager.total.value"
          :page-sizes="sessionsPager.pageSizes"
        />
      </div>
    </template>

    <!-- ==================== SSO 配置抽屉（580px） ==================== -->
    <div v-if="drawerOpen" class="ls-drawer-backdrop" @click.self="drawerOpen = false">
      <div class="ls-drawer">
        <div class="ls-drawer-head">
          <div>
            <div style="display:flex;align-items:center;gap:8px">
              <h3 style="margin:0;font-size:16px;color:#0f172a">
                {{ drawerMode === 'CREATE' ? '添加企业单点登录（SSO）' : `配置单点登录 · ${providerForm.name}` }}
              </h3>
              <span v-if="drawerMode === 'EDIT'" class="ls-pill" :class="providerForm.enabled ? 'green' : 'neutral'">
                {{ providerForm.enabled ? '已启用' : '已停用' }}
              </span>
            </div>
            <div style="font-size:11.5px;color:#64748b;margin-top:3px">
              支持 OIDC / SAML 2.0 / 4A SSO / 飞书 / 钉钉 / LDAPS 实时连通测试与字段映射
            </div>
          </div>
          <button type="button" class="ls-close-btn" @click="drawerOpen = false">✕</button>
        </div>

        <div class="ls-drawer-body">
          <!-- 回调地址一键复制 -->
          <div v-if="providerForm.webLoginEnabled" class="ls-cb-box">
            <div style="font-size:11.5px;font-weight:700;color:#0369a1;margin-bottom:6px">
              智枢平台回调地址（复制到企业 IdP 应用配置中）
            </div>
            <div style="display:flex;align-items:center;justify-content:space-between;gap:8px">
              <code style="font-size:11.5px;color:#0f172a;word-break:break-all">{{ computedCallbackUrl }}</code>
              <button type="button" class="btn btn-outline btn-sm" style="flex-shrink:0" @click="copyCallback">复制</button>
            </div>
          </div>

          <div class="form-group">
            <label class="form-label">* 连接显示名称</label>
            <input v-model="providerForm.name" class="form-input" placeholder="如：飞书企业单点登录 / 企业 OIDC" />
          </div>

          <div class="ls-two-col" style="gap:12px">
            <div class="form-group">
              <label class="form-label">* 认证协议类型</label>
              <select v-model="providerForm.protocol" class="form-select">
                <option value="OIDC">OIDC / OAuth 2.0</option>
                <option value="SAML 2.0">SAML 2.0</option>
                <option value="4A SSO">4A SSO</option>
                <option value="飞书 SSO">飞书 SSO</option>
                <option value="钉钉 SSO">钉钉 SSO</option>
                <option value="LDAPS">LDAPS（目录同步）</option>
              </select>
            </div>
            <div class="form-group">
              <label class="form-label">* Client ID / 应用标识</label>
              <input v-model="providerForm.clientId" class="form-input" placeholder="如：intellihub-enterprise" />
            </div>
          </div>

          <div class="form-group">
            <label class="form-label">* Issuer / 发现地址（Discovery URL 或目录地址）</label>
            <input
              v-model="providerForm.issuerUrl"
              class="form-input"
              placeholder="如：https://sso.corp.internal/realms/enterprise/.well-known/openid-configuration"
            />
          </div>

          <div class="form-group">
            <label class="form-label">
              Client Secret（后端 AES-256 加密托管）
              <span v-if="providerForm.hasClientSecret" style="color:#059669;font-weight:500;margin-left:6px">✓ 已安全存储</span>
            </label>
            <input
              v-model="providerForm.clientSecret"
              type="password"
              class="form-input"
              :placeholder="providerForm.hasClientSecret ? '留空表示保持原密钥不变，输入新值即覆盖' : '输入客户端密钥（可选）'"
            />
          </div>

          <div style="display:flex;gap:20px;flex-wrap:wrap;padding:10px 12px;background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;font-size:12.5px">
            <label style="display:flex;align-items:center;gap:6px;cursor:pointer">
              <input type="checkbox" v-model="providerForm.webLoginEnabled" />
              在登录页展示为单点登录按钮
            </label>
            <label style="display:flex;align-items:center;gap:6px;cursor:pointer">
              <input type="checkbox" v-model="providerForm.isPrimary" />
              设为登录页默认推荐入口
            </label>
          </div>

          <!-- 用户字段映射 -->
          <div class="ls-sub-box">
            <div style="font-size:12px;font-weight:700;color:#334155;margin-bottom:10px">
              用户身份字段映射（IdP 返回字段 → 智枢账户字段）
            </div>
            <div class="ls-two-col" style="gap:10px">
              <div>
                <div style="font-size:11px;color:#64748b;margin-bottom:3px">账号 / 工号字段</div>
                <input v-model="providerForm.attrMapping.username" class="form-input" style="font-size:12px;padding:6px 9px" />
              </div>
              <div>
                <div style="font-size:11px;color:#64748b;margin-bottom:3px">姓名字段</div>
                <input v-model="providerForm.attrMapping.name" class="form-input" style="font-size:12px;padding:6px 9px" />
              </div>
              <div>
                <div style="font-size:11px;color:#64748b;margin-bottom:3px">企业邮箱字段</div>
                <input v-model="providerForm.attrMapping.email" class="form-input" style="font-size:12px;padding:6px 9px" />
              </div>
              <div>
                <div style="font-size:11px;color:#64748b;margin-bottom:3px">组织机构编码字段</div>
                <input v-model="providerForm.attrMapping.orgCode" class="form-input" style="font-size:12px;padding:6px 9px" />
              </div>
            </div>
          </div>
        </div>

        <div class="ls-drawer-foot">
          <button
            v-if="drawerMode === 'EDIT'"
            type="button"
            class="btn btn-outline btn-sm"
            @click="testProvider(providerForm.id)"
          >
            ⚡ 测试连接连通性
          </button>
          <span v-else></span>
          <div style="display:flex;gap:10px">
            <button type="button" class="btn btn-outline btn-sm" @click="drawerOpen = false">取消</button>
            <button type="button" class="btn btn-primary btn-sm" :disabled="savingProvider" @click="saveProvider">
              {{ savingProvider ? '保存中...' : '保存配置' }}
            </button>
          </div>
        </div>
      </div>
    </div>

    <!-- ==================== 会话详情弹窗 ==================== -->
    <div v-if="detailSession" class="backdrop" @click.self="detailSession = null">
      <div class="modal" style="max-width:560px">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px">
          <div style="display:flex;align-items:center;gap:8px">
            <h3 style="margin:0;font-size:16px">
              会话详情 · {{ detailSession.userName }}
              <span v-if="detailSession.empNo" style="font-size:12.5px;font-weight:500;color:#64748b">({{ detailSession.empNo }})</span>
            </h3>
            <span v-if="detailSession.isCurrent" class="ls-pill blue">● 当前会话</span>
            <span v-else class="ls-pill green">● 活跃中</span>
          </div>
          <button type="button" class="ls-close-btn" @click="detailSession = null">✕</button>
        </div>

        <div class="ls-dev-banner">
          <div class="ls-dev-icon">
            {{ detailSession.clientCategory === 'API_SCRIPT' ? '⚙' : detailSession.clientCategory === 'MCP_CLIENT' ? '⚡' : '💻' }}
          </div>
          <div>
            <div style="font-size:14px;font-weight:700;color:#0f172a">{{ detailSession.clientDisplay || detailSession.device }}</div>
            <div style="font-size:12px;color:#64748b;margin-top:2px">
              登录方式：{{ detailSession.loginType }} · 登录 IP：{{ detailSession.ip }}
            </div>
          </div>
        </div>

        <div class="ls-meta-grid">
          <div class="ls-meta-row"><span>会话编号</span><code>{{ detailSession.sessionId }}</code></div>
          <div class="ls-meta-row"><span>所属机构</span><span>{{ detailSession.orgName || '未关联组织' }}</span></div>
          <div class="ls-meta-row"><span>最近活跃时间</span><span>{{ detailSession.lastActiveAt }}</span></div>
          <div class="ls-meta-row"><span>登录有效策略</span><span>遵循全站 {{ authCfg.sessionTtlHours || 24 }} 小时有效时长</span></div>
          <div class="ls-meta-row"><span>原始 User-Agent</span><code style="word-break:break-all;font-size:11px">{{ detailSession.device || '-' }}</code></div>
        </div>

        <div style="display:flex;justify-content:space-between;align-items:center;margin-top:18px;padding-top:14px;border-top:1px solid #f1f5f9">
          <button
            v-if="canManage && countUserOtherSessions(detailSession.userId) > 0"
            type="button"
            class="btn btn-outline btn-sm"
            style="color:#dc2626;border-color:#fecaca;background:#fef2f2"
            @click="kickUserAll(detailSession.userId)"
          >
            下线该用户其他会话 ({{ countUserOtherSessions(detailSession.userId) }})
          </button>
          <span v-else></span>
          <div style="display:flex;gap:10px">
            <button type="button" class="btn btn-outline btn-sm" @click="detailSession = null">关闭</button>
            <button
              v-if="canManage && !detailSession.isCurrent"
              type="button"
              class="btn btn-sm"
              style="background:#dc2626;color:#fff;border-color:#dc2626"
              @click="kickSession(detailSession.sessionId); detailSession = null"
            >
              强制下线此会话
            </button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from "vue";
import { api, toast } from "../api.js";
import PaginationBar from "../components/PaginationBar.vue";
import { usePagination } from "../composables/usePagination.js";

const activeTab = ref("sso");
const providers = ref([]);
const sessions = ref([]);
const canManage = ref(true);
const showAdvanced = ref(false);
const savingPolicy = ref(false);
const savingProvider = ref(false);

const authCfg = reactive({
  passwordLoginEnabled: true,
  smsLoginEnabled: true,
  enforceSsoOnly: false,
  ssoAutoProvision: true,
  ssoDefaultRole: "CONSUMER",
  persistentSession: true,
  sessionTtlHours: 24,
  jwtTtlMin: 15,
  maxFailedAttempts: 5,
  lockMinutes: 15,
  keyRotationEnabled: true,
  keyRotationGraceHours: 24,
  requireMfaHighRisk: true,
  enforcePkce: true,
  defaultObo: true,
  rfc9728Endpoint: "https://mcp.corp.internal/.well-known/oauth-protected-resource",
});

// Session filters
const sessionKeyword = ref("");
const sessionMethodFilter = ref("");
const sessionClientFilter = ref("");
const detailSession = ref(null);

// SSO Drawer
const drawerOpen = ref(false);
const drawerMode = ref("EDIT");
const providerForm = reactive({
  id: "",
  name: "",
  protocol: "OIDC",
  issuerUrl: "",
  clientId: "",
  clientSecret: "",
  hasClientSecret: false,
  callbackUrl: "",
  webLoginEnabled: true,
  isPrimary: false,
  enabled: true,
  attrMapping: { username: "preferred_username", name: "name", email: "email", orgCode: "dept_code" },
});

const enabledWebSsoCount = computed(() =>
  providers.value.filter((p) => p.enabled && p.webLoginEnabled).length
);

const computedCallbackUrl = computed(() => {
  if (providerForm.callbackUrl) return providerForm.callbackUrl;
  const slug = providerForm.id || "new-sso";
  return `https://intellihub.corp.internal/api/v1/auth/sso/callback/${slug}`;
});

const sessionLoginTypes = computed(() =>
  Array.from(new Set(sessions.value.map((s) => s.loginType).filter(Boolean)))
);

const distinctOnlineUsers = computed(() =>
  new Set(sessions.value.map((s) => s.userId || s.userName)).size
);

const scriptSessionCount = computed(() =>
  sessions.value.filter((s) => s.clientCategory === "API_SCRIPT" && !s.isCurrent).length
);

const filteredSessions = computed(() => {
  const kw = sessionKeyword.value.trim().toLowerCase();
  return sessions.value.filter((s) => {
    if (sessionMethodFilter.value && s.loginType !== sessionMethodFilter.value) return false;
    if (sessionClientFilter.value && s.clientCategory !== sessionClientFilter.value) return false;
    if (kw) {
      const hay = `${s.userName || ""} ${s.empNo || ""} ${s.ip || ""} ${s.device || ""} ${s.clientDisplay || ""} ${s.sessionId || ""}`.toLowerCase();
      if (!hay.includes(kw)) return false;
    }
    return true;
  });
});

const sessionsPager = usePagination(filteredSessions, { defaultPageSize: 10, pageSizes: [10, 20, 50] });

function loginTypeClass(t) {
  const low = String(t || "").toLowerCase();
  if (low.includes("sso") || low.includes("4a")) return "blue";
  if (low.includes("oidc") || low.includes("oauth")) return "indigo";
  if (low.includes("应急")) return "warn";
  return "neutral";
}

function countUserOtherSessions(userId) {
  return sessions.value.filter((s) => s.userId === userId && !s.isCurrent).length;
}

async function load() {
  try {
    const r = await api("/api/v1/iam/auth-config");
    providers.value = r.providers || [];
    sessions.value = r.sessions || [];
    if (typeof r.canManage === "boolean") canManage.value = r.canManage;
    if (r.gatewayAuthConfig) {
      Object.assign(authCfg, r.gatewayAuthConfig);
    }
  } catch (e) {
    toast(e.message);
  }
}

async function saveQuickToggle(field) {
  if (field === "enforceSsoOnly" && authCfg.enforceSsoOnly && enabledWebSsoCount.value === 0) {
    authCfg.enforceSsoOnly = false;
    toast("请先启用至少 1 个登录页可见的企业单点登录连接");
    return;
  }
  await savePolicy();
}

async function savePolicy() {
  savingPolicy.value = true;
  try {
    const r = await api("/api/v1/iam/auth-config", { method: "PUT", body: { ...authCfg } });
    if (r.gatewayAuthConfig) Object.assign(authCfg, r.gatewayAuthConfig);
    toast("✓ " + (r.message || "登录与安全策略已保存并实时生效"));
  } catch (e) {
    toast(e.message);
  } finally {
    savingPolicy.value = false;
  }
}

function openCreateProvider() {
  drawerMode.value = "CREATE";
  Object.assign(providerForm, {
    id: "",
    name: "",
    protocol: "OIDC",
    issuerUrl: "",
    clientId: "",
    clientSecret: "",
    hasClientSecret: false,
    callbackUrl: "",
    webLoginEnabled: true,
    isPrimary: false,
    enabled: true,
    attrMapping: { username: "preferred_username", name: "name", email: "email", orgCode: "dept_code" },
  });
  drawerOpen.value = true;
}

function normalizeProtocol(raw) {
  const s = String(raw || "").toUpperCase();
  if (s.includes("4A")) return "4A SSO";
  if (s.includes("LDAP")) return "LDAPS";
  if (s.includes("SAML")) return "SAML 2.0";
  if (s.includes("飞书") || s.includes("FEISHU")) return "飞书 SSO";
  if (s.includes("钉钉") || s.includes("DING")) return "钉钉 SSO";
  return "OIDC";
}

function openEditProvider(p) {
  drawerMode.value = "EDIT";
  Object.assign(providerForm, {
    id: p.id,
    name: p.name || "",
    protocol: normalizeProtocol(p.protocol),
    issuerUrl: p.issuerUrl || "",
    clientId: p.clientId || "",
    clientSecret: "",
    hasClientSecret: Boolean(p.hasClientSecret),
    callbackUrl: p.callbackUrl || "",
    webLoginEnabled: p.webLoginEnabled !== false,
    isPrimary: Boolean(p.isPrimary),
    enabled: Boolean(p.enabled),
    attrMapping: {
      username: p.attrMapping?.username || "preferred_username",
      name: p.attrMapping?.name || "name",
      email: p.attrMapping?.email || "email",
      orgCode: p.attrMapping?.orgCode || "dept_code",
    },
  });
  drawerOpen.value = true;
}

async function saveProvider() {
  if (!providerForm.name.trim()) {
    toast("请填写连接显示名称");
    return;
  }
  savingProvider.value = true;
  try {
    const payload = {
      name: providerForm.name.trim(),
      protocol: providerForm.protocol,
      issuerUrl: providerForm.issuerUrl.trim(),
      clientId: providerForm.clientId.trim(),
      clientSecret: providerForm.clientSecret.trim(),
      webLoginEnabled: providerForm.webLoginEnabled,
      isPrimary: providerForm.isPrimary,
      enabled: providerForm.enabled,
      attrMapping: { ...providerForm.attrMapping },
    };
    const r = drawerMode.value === "CREATE"
      ? await api("/api/v1/iam/providers", { method: "POST", body: payload })
      : await api(`/api/v1/iam/providers/${providerForm.id}`, { method: "PUT", body: payload });
    toast("✓ " + r.message);
    drawerOpen.value = false;
    await load();
  } catch (e) {
    toast(e.message);
  } finally {
    savingProvider.value = false;
  }
}

async function testProvider(id) {
  try {
    const r = await api(`/api/v1/iam/providers/${id}/test`, { method: "POST" });
    toast("✓ " + r.message);
    await load();
  } catch (e) {
    toast(e.message);
  }
}

async function toggleProvider(id) {
  try {
    const r = await api(`/api/v1/iam/providers/${id}/toggle`, { method: "POST" });
    toast("✓ " + r.message);
    await load();
  } catch (e) {
    toast(e.message);
  }
}

async function deleteProvider(p) {
  if (!window.confirm(`确认删除单点登录连接「${p.name}」吗？`)) return;
  try {
    const r = await api(`/api/v1/iam/providers/${p.id}`, { method: "DELETE" });
    toast("✓ " + r.message);
    await load();
  } catch (e) {
    toast(e.message);
  }
}

async function copyCallback() {
  try {
    await navigator.clipboard.writeText(computedCallbackUrl.value);
    toast("✓ 平台回调地址已复制");
  } catch {
    toast("请手动复制回调地址");
  }
}

async function kickSession(sid) {
  try {
    const r = await api(`/api/v1/iam/sessions/${sid}`, { method: "DELETE" });
    toast("✓ " + r.message);
    await load();
  } catch (e) {
    toast(e.message);
  }
}

async function kickUserAll(userId) {
  try {
    const r = await api(`/api/v1/iam/sessions/user/${userId}`, { method: "DELETE" });
    toast("✓ " + r.message);
    detailSession.value = null;
    await load();
  } catch (e) {
    toast(e.message);
  }
}

async function cleanupScripts() {
  try {
    const r = await api("/api/v1/iam/sessions/cleanup-scripts", { method: "POST" });
    toast("✓ " + r.message);
    await load();
  } catch (e) {
    toast(e.message);
  }
}

onMounted(load);
</script>

<style scoped>
.ls-root { display: flex; flex-direction: column; gap: 16px; min-width: 0; max-width: 100%; }
.ls-header { display: flex; justify-content: space-between; align-items: flex-start; gap: 16px; flex-wrap: wrap; }
.ls-title { font-size: 21px; font-weight: 700; color: #0f172a; margin: 0 0 4px; }
.ls-subtitle { font-size: 13px; color: #64748b; }
.ls-header-actions { display: flex; gap: 10px; align-items: center; }

.ls-tabs { display: flex; gap: 28px; border-bottom: 1px solid #e2e8f0; }
.ls-tab {
  background: none; border: none; border-bottom: 2.5px solid transparent;
  padding: 8px 2px 10px; font-size: 14px; font-weight: 500; color: #475569;
  cursor: pointer; display: inline-flex; align-items: center; gap: 7px; margin-bottom: -1px;
}
.ls-tab:hover { color: #0f172a; }
.ls-tab.active { color: #2563eb; font-weight: 700; border-bottom-color: #2563eb; }
.ls-tab-badge {
  font-size: 11px; font-weight: 700; padding: 1px 7px; border-radius: 999px;
  background: #f1f5f9; color: #475569;
}
.ls-tab.active .ls-tab-badge { background: #eff6ff; color: #2563eb; }

.ls-card {
  background: #fff; border: 1px solid #e2e8f0; border-radius: 12px; padding: 20px 22px;
  display: flex; flex-direction: column; gap: 14px;
}
.ls-card-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 12px; flex-wrap: wrap; }
.ls-card-title { font-size: 15.5px; font-weight: 700; color: #0f172a; margin: 0; }
.ls-card-desc { font-size: 12.5px; color: #64748b; margin-top: 3px; line-height: 1.5; }

.ls-method-list, .ls-sso-list { display: flex; flex-direction: column; gap: 10px; }
.ls-method-row, .ls-sso-row {
  display: flex; justify-content: space-between; align-items: center; gap: 16px;
  padding: 13px 16px; border: 1px solid #e2e8f0; border-radius: 10px; background: #f8fafc;
}
.ls-method-row.highlight { background: #fffbeb; border-color: #fde68a; }
.ls-sso-row { background: #fff; }
.ls-sso-row.disabled { opacity: 0.72; background: #fafbfc; }
.ls-method-left, .ls-sso-left { flex: 1; min-width: 0; }
.ls-method-title-row, .ls-sso-title-row { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.ls-method-desc, .ls-sso-meta { font-size: 12px; color: #64748b; margin-top: 4px; line-height: 1.45; display: flex; gap: 8px; flex-wrap: wrap; }
.ls-sso-actions { display: flex; align-items: center; gap: 6px; flex-shrink: 0; }

.ls-pill {
  display: inline-flex; align-items: center; padding: 2px 9px; border-radius: 999px;
  font-size: 11px; font-weight: 600; white-space: nowrap;
}
.ls-pill.blue { background: #eff6ff; color: #1d4ed8; }
.ls-pill.green { background: #dcfce7; color: #15803d; }
.ls-pill.warn { background: #fef3c7; color: #b45309; }
.ls-pill.indigo { background: #f3e8ff; color: #6d28d9; }
.ls-pill.neutral { background: #f1f5f9; color: #475569; }

/* Toggle Switch */
.ls-switch { position: relative; display: inline-block; width: 38px; height: 22px; flex-shrink: 0; cursor: pointer; }
.ls-switch input { opacity: 0; width: 0; height: 0; }
.ls-slider {
  position: absolute; inset: 0; background: #cbd5e1; border-radius: 999px; transition: background 0.16s ease;
}
.ls-slider::before {
  content: ""; position: absolute; width: 16px; height: 16px; left: 3px; top: 3px;
  background: #fff; border-radius: 50%; transition: transform 0.16s ease; box-shadow: 0 1px 3px rgba(0,0,0,0.2);
}
.ls-switch input:checked + .ls-slider { background: #2563eb; }
.ls-switch input:checked + .ls-slider::before { transform: translateX(16px); }
.ls-switch input:disabled + .ls-slider { opacity: 0.5; cursor: not-allowed; }

/* Split Cards (Tab 2) */
.ls-split-card {
  background: #fff; border: 1px solid #e2e8f0; border-radius: 12px; padding: 22px 24px;
  display: grid; grid-template-columns: 280px 1fr; gap: 28px; align-items: start;
}
@media (max-width: 960px) { .ls-split-card { grid-template-columns: 1fr; } }
.ls-split-right { display: flex; flex-direction: column; gap: 16px; }
.ls-field-label { font-size: 12.5px; font-weight: 700; color: #334155; margin-bottom: 6px; }
.ls-field-hint { font-size: 11.5px; color: #64748b; margin-top: 5px; }
.ls-radio-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; }
@media (max-width: 720px) { .ls-radio-grid { grid-template-columns: 1fr; } }
.ls-radio-card {
  display: flex; gap: 10px; align-items: flex-start; padding: 12px 14px;
  border: 1.5px solid #cbd5e1; border-radius: 10px; background: #fff; cursor: pointer;
}
.ls-radio-card.selected { border-color: #2563eb; background: #eff6ff; }
.ls-radio-dot {
  width: 16px; height: 16px; border-radius: 50%; border: 2px solid #94a3b8;
  flex-shrink: 0; margin-top: 2px; background: #fff;
}
.ls-radio-dot.checked { border-color: #2563eb; background: #2563eb; box-shadow: inset 0 0 0 3px #fff; }
.ls-radio-title { font-size: 13px; font-weight: 700; color: #0f172a; }
.ls-radio-desc { font-size: 11.5px; color: #64748b; margin-top: 2px; }

.ls-two-col { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 20px; }
@media (max-width: 720px) { .ls-two-col { grid-template-columns: 1fr; } }
.ls-inline-ctrl { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.ls-chip {
  border: 1px solid #cbd5e1; background: #f8fafc; color: #475569; font-size: 11.5px; font-weight: 600;
  padding: 4px 10px; border-radius: 999px; cursor: pointer;
}
.ls-chip:hover { border-color: #2563eb; color: #2563eb; }
.ls-chip.active { background: #2563eb; border-color: #2563eb; color: #fff; }

.ls-sub-box { padding: 14px 16px; background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 10px; }
.ls-sub-box-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 12px; }

.ls-adv-box { border: 1px solid #cbd5e1; border-radius: 10px; background: #f8fafc; overflow: hidden; }
.ls-adv-toggle {
  width: 100%; border: none; background: transparent; padding: 12px 16px; cursor: pointer;
  display: flex; justify-content: space-between; align-items: center; font-size: 12.5px; font-family: inherit;
}
.ls-adv-body { padding: 0 16px 14px; display: flex; flex-direction: column; gap: 12px; border-top: 1px solid #e2e8f0; padding-top: 12px; }

/* Filter Bar (Tab 3) */
.ls-filter-bar {
  display: flex; justify-content: space-between; align-items: center; gap: 12px; flex-wrap: wrap;
  background: #fff; border: 1px solid #e2e8f0; border-radius: 12px; padding: 12px 16px;
}
.ls-filter-left, .ls-filter-right { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }

/* Slide-over Drawer */
.ls-drawer-backdrop {
  position: fixed; inset: 0; background: rgba(15, 23, 42, 0.35); z-index: 300;
  display: flex; justify-content: flex-end;
}
.ls-drawer {
  width: 580px; max-width: 96vw; height: 100dvh; max-height: 100vh;
  background: #fff; display: flex; flex-direction: column;
  box-shadow: -12px 0 36px rgba(15, 23, 42, 0.18);
}
.ls-drawer-head {
  padding: 18px 24px; border-bottom: 1px solid #e2e8f0;
  display: flex; justify-content: space-between; align-items: flex-start; gap: 12px;
}
.ls-drawer-body { flex: 1; overflow-y: auto; padding: 18px 24px; display: flex; flex-direction: column; gap: 14px; }
.ls-drawer-foot {
  padding: 14px 24px; border-top: 1px solid #e2e8f0; background: #f8fafc;
  display: flex; justify-content: space-between; align-items: center;
}
.ls-close-btn { border: none; background: transparent; font-size: 16px; color: #64748b; cursor: pointer; padding: 4px 8px; border-radius: 6px; }
.ls-close-btn:hover { background: #f1f5f9; color: #0f172a; }
.ls-cb-box { padding: 12px 14px; background: #f0f9ff; border: 1px solid #bae6fd; border-radius: 10px; }

/* Session Detail Modal */
.ls-dev-banner {
  display: flex; align-items: center; gap: 14px; padding: 14px 16px;
  background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 12px; margin-bottom: 16px;
}
.ls-dev-icon {
  width: 44px; height: 44px; border-radius: 10px; background: #eff6ff;
  display: grid; place-items: center; font-size: 22px; flex-shrink: 0;
}
.ls-meta-grid { display: flex; flex-direction: column; gap: 10px; font-size: 12.5px; }
.ls-meta-row { display: grid; grid-template-columns: 112px 1fr; gap: 12px; align-items: start; }
.ls-meta-row > span:first-child { color: #64748b; font-weight: 500; }
</style>
