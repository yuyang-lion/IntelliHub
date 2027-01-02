<template>
  <div class="lg-shell">
    <!-- 左侧企业品牌价值面板 -->
    <div class="lg-hero">
      <div class="lg-hero-glow"></div>
      <div class="lg-brand">
        <div class="lg-logo">枢</div>
        <div>
          <div class="lg-brand-name">智枢 IntelliHub</div>
          <div class="lg-brand-sub">企业级 MCP 与技能管理平台</div>
        </div>
      </div>

      <div class="lg-hero-center">
        <span class="lg-hero-pill">企业统一 AI 能力入口 · v4.2</span>
        <h1 class="lg-hero-h1">安全可控的企业级<br />AI 能力与技能中枢</h1>
        <p class="lg-hero-desc">
          统一接入企业 MCP 工具与标准 AI 技能，让每一位员工与智能体在清晰的权限边界与安全护栏内高效协同。
        </p>

        <div class="lg-val-list">
          <div class="lg-val-card">
            <strong>⚡ 统一能力广场</strong>
            <span>一站式发现、试用与接入企业 MCP 服务及标准 AI 技能包</span>
          </div>
          <div class="lg-val-card">
            <strong>🛡 零信任安全治理</strong>
            <span>企业单点登录、细粒度角色隔离与高危操作人工二次确认</span>
          </div>
          <div class="lg-val-card">
            <strong>🔄 全流程合规审计</strong>
            <span>可视化审批流编排与全链路调用留痕，满足企业合规要求</span>
          </div>
        </div>
      </div>

      <div class="lg-hero-foot">© 2026 智枢 IntelliHub · 企业级 AI 能力治理平台</div>
    </div>

    <!-- 右侧动态联动登录区 -->
    <div class="lg-stage">
      <div class="lg-topbar">
        <LanguageSwitcher />
      </div>

      <div class="lg-card">
        <div v-if="ssoErrorNotice" class="lg-info-banner" style="background:#fef2f2;border-color:#fecaca;color:#991b1b">
          <span>✕</span>
          <span>{{ ssoErrorNotice }}</span>
        </div>
        <div v-if="sessionExpiredNotice" class="lg-info-banner" style="background:#fef3c7;border-color:#fde68a;color:#92400e">
          <span>⚠</span>
          <span>您的登录会话已过期、被管理员强制下线或已在其他标签页退出，请重新登录。</span>
        </div>

        <!-- ==================== 态 B：强制企业 SSO 管控态 ==================== -->
        <template v-if="isEnforceSsoMode">
          <div class="lg-card-head">
            <h2>使用企业单点登录</h2>
            <p>请选择贵司已接入的统一身份系统完成安全认证</p>
          </div>

          <div class="lg-info-banner">
            <span>🛡</span>
            <span>管理员已开启统一单点登录管控，普通员工账号密码与短信登录已停用。</span>
          </div>

          <div class="lg-sso-stack">
            <button
              v-for="p in ssoProviders"
              :key="p.id"
              type="button"
              class="lg-sso-big"
              :class="{ primary: p.isPrimary }"
              :disabled="submitting"
              @click="doSsoLogin(p)"
            >
              <div class="lg-sso-big-left">
                <strong>{{ p.isPrimary ? '🏢' : '🔑' }} {{ p.name }}</strong>
                <span>{{ p.isPrimary ? '企业默认统一认证入口 · 支持免密单点登录' : `${p.protocol} 企业身份认证` }}</span>
              </div>
              <span class="lg-sso-arrow">进入 →</span>
            </button>
          </div>

          <!-- 默认折叠的超级管理员应急登录通道 -->
          <div class="lg-emg-box">
            <button type="button" class="lg-emg-toggle" @click="showEmergency = !showEmergency">
              <span>{{ showEmergency ? '▾' : '▸' }} 超级管理员应急登录通道</span>
              <span class="lg-emg-badge">防 IdP 故障锁死</span>
            </button>
            <div v-if="showEmergency" class="lg-emg-body">
              <div class="lg-emg-warn">
                仅限平台超级管理员在企业 SSO 故障时应急使用，所有应急登录将触发高风险安全审计记录。
              </div>
              <input
                v-model="emgAccount"
                class="form-input"
                placeholder="超级管理员 4A 账号 / 工号"
                @keyup.enter="doEmergencyLogin"
              />
              <div class="lg-pwd-wrap">
                <input
                  v-model="emgPassword"
                  :type="showEmgPwd ? 'text' : 'password'"
                  class="form-input"
                  placeholder="应急登录密码"
                  @keyup.enter="doEmergencyLogin"
                />
                <button type="button" class="lg-eye-btn" @click="showEmgPwd = !showEmgPwd">
                  {{ showEmgPwd ? '🙈' : '👁' }}
                </button>
              </div>
              <button
                type="button"
                class="lg-emg-submit"
                :disabled="submitting"
                @click="doEmergencyLogin"
              >
                {{ submitting ? '验证中...' : '验证超级管理员身份并应急登录' }}
              </button>
            </div>
          </div>
        </template>

        <!-- ==================== 态 A：标准混合登录态 ==================== -->
        <template v-else>
          <div class="lg-card-head">
            <h2>{{ t('loginWelcome') }}</h2>
            <p>{{ ssoProviders.length ? '推荐使用企业统一单点登录，无需记忆额外密码' : t('loginPrompt') }}</p>
          </div>

          <!-- 动态企业单点登录按钮区 -->
          <div v-if="ssoProviders.length" class="lg-sso-stack">
            <button
              v-for="p in ssoProviders"
              :key="p.id"
              type="button"
              class="lg-sso-btn"
              :class="{ primary: p.isPrimary }"
              :disabled="submitting"
              @click="doSsoLogin(p)"
            >
              <span>{{ p.isPrimary ? '🏢' : '🔑' }} 使用 {{ p.name }} 登录</span>
              <span class="lg-sso-tag" :class="{ primary: p.isPrimary }">
                {{ p.isPrimary ? '推荐' : p.protocol }}
              </span>
            </button>
          </div>

          <!-- 分隔线 -->
          <div v-if="ssoProviders.length && hasAnyLocalMethod" class="lg-divider">
            <span>或使用本地账号登录</span>
          </div>

          <!-- 动态本地登录表单（根据后台开关显隐） -->
          <template v-if="hasAnyLocalMethod">
            <div v-if="loginMethods.passwordEnabled && loginMethods.smsEnabled" class="lg-seg-tabs">
              <button type="button" class="lg-seg-btn" :class="{ active: tab === 'PWD' }" @click="tab = 'PWD'">
                账号密码登录
              </button>
              <button type="button" class="lg-seg-btn" :class="{ active: tab === 'SMS' }" @click="tab = 'SMS'">
                手机短信验证码
              </button>
            </div>

            <template v-if="activeLocalTab === 'PWD'">
              <div class="lg-field">
                <label>企业账号 / 工号</label>
                <input v-model="account" class="form-input" placeholder="输入 4A 主账号、工号或姓名" @keyup.enter="doLocalLogin('PWD')" />
              </div>
              <div class="lg-field">
                <label>登录密码</label>
                <div class="lg-pwd-wrap">
                  <input
                    v-model="password"
                    :type="showPwd ? 'text' : 'password'"
                    class="form-input"
                    placeholder="输入登录密码"
                    @keyup.enter="doLocalLogin('PWD')"
                  />
                  <button type="button" class="lg-eye-btn" @click="showPwd = !showPwd">
                    {{ showPwd ? '🙈' : '👁' }}
                  </button>
                </div>
              </div>
            </template>

            <template v-else>
              <div class="lg-field">
                <label>企业手机号</label>
                <input v-model="phone" class="form-input" placeholder="输入企业绑定手机号" @keyup.enter="doLocalLogin('SMS')" />
              </div>
              <div class="lg-field">
                <label>短信验证码</label>
                <div style="display:flex;gap:8px">
                  <input v-model="sms" class="form-input" placeholder="6 位验证码" @keyup.enter="doLocalLogin('SMS')" />
                  <button type="button" class="btn btn-outline btn-sm" style="white-space:nowrap" @click="requestSmsCode">
                    获取验证码
                  </button>
                </div>
              </div>
            </template>

            <div class="lg-policy-row">
              <label style="display:flex;align-items:center;gap:6px;cursor:pointer">
                <input type="checkbox" v-model="keepSignedIn" />
                <span>
                  {{ sessionPolicy.persistentSession ? `保持登录状态（${sessionPolicy.sessionTtlHours} 小时内免重复登录）` : '仅本次浏览器会话有效' }}
                </span>
              </label>
              <span class="lg-lock-hint">连续输错 {{ sessionPolicy.maxFailedAttempts }} 次锁定</span>
            </div>

            <button
              type="button"
              class="lg-submit-btn"
              :disabled="submitting"
              @click="doLocalLogin(activeLocalTab)"
            >
              {{ submitting ? '登录中...' : '登录进入平台' }}
            </button>
          </template>
        </template>

        <!-- 演示模式快捷体验条（仅 APP_DEMO_MODE=true 显示） -->
        <div v-if="demoMode" class="lg-demo-box">
          <div class="lg-demo-head">
            <span>演示环境 · 快捷体验不同角色视角</span>
            <span class="lg-demo-tag">生产环境自动隐藏</span>
          </div>
          <div class="lg-demo-grid">
            <button type="button" class="btn btn-outline btn-sm" @click="quickLogin('u_admin')">admin (默认超管)</button>
            <button type="button" class="btn btn-outline btn-sm" @click="quickLogin('u_chengong')">陈工 (审核)</button>
            <button type="button" class="btn btn-outline btn-sm" @click="quickLogin('u_lina')">李娜 (提供)</button>
            <button type="button" class="btn btn-outline btn-sm" @click="quickLogin('u_wangqiang')">王强 (消费)</button>
          </div>
        </div>
      </div>
    </div>

    <!-- 重置密码后首次登录强制改密弹窗 -->
    <div v-if="showForcePwdModal" class="backdrop">
      <div class="modal" style="max-width:420px">
        <h3 style="margin-bottom:8px">安全合规提示：请修改默认密码</h3>
        <div style="background:#fffbeb;border:1px solid #fde68a;color:#92400e;padding:10px 12px;border-radius:6px;font-size:12px;margin-bottom:14px">
          您的账户密码刚被管理员重置为默认密码，根据企业安全基线要求，首次登录必须设置新密码（≥ 8 位且同时包含字母和数字）。
        </div>
        <div class="form-group">
          <label class="form-label">* 新密码</label>
          <input v-model="newPassword" type="password" class="form-input" placeholder="至少 8 位，包含字母和数字" />
        </div>
        <div class="form-group">
          <label class="form-label">* 确认新密码</label>
          <input v-model="confirmPassword" type="password" class="form-input" placeholder="再次输入新密码" />
        </div>
        <div style="display:flex;justify-content:flex-end;gap:10px">
          <button class="btn btn-primary" style="width:100%" @click="submitForceChangePwd">保存新密码并进入平台</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from "vue";
import { useRoute, useRouter } from "vue-router";
import { api, toast } from "../api.js";
import { t } from "../i18n.js";
import LanguageSwitcher from "../components/LanguageSwitcher.vue";

const route = useRoute();
const router = useRouter();
const sessionExpiredNotice = computed(() => route.query.reason === "expired");
const ssoErrorNotice = ref("");

function resolvePostLoginPath(defaultPath = "/portal/workbench") {
  const redir = typeof route.query.redirect === "string" ? route.query.redirect : "";
  if (redir && redir.startsWith("/") && !redir.startsWith("//") && !redir.startsWith("/login")) {
    return redir;
  }
  return defaultPath;
}
const tab = ref("PWD");
const phone = ref("");
const sms = ref("");
const account = ref("");
const password = ref("");
const showPwd = ref(false);
const keepSignedIn = ref(true);
const submitting = ref(false);

// Emergency admin login
const showEmergency = ref(false);
const emgAccount = ref("");
const emgPassword = ref("");
const showEmgPwd = ref(false);

// Dynamic config from /api/v1/auth/config
const demoMode = ref(false);
const ssoProviders = ref([]);
const loginMethods = reactive({
  passwordEnabled: true,
  smsEnabled: true,
  enforceSsoOnly: false,
  ssoAutoProvision: true,
});
const sessionPolicy = reactive({
  persistentSession: true,
  sessionTtlHours: 24,
  maxFailedAttempts: 5,
});

// Force password change modal
const showForcePwdModal = ref(false);
const newPassword = ref("");
const confirmPassword = ref("");

const isEnforceSsoMode = computed(() =>
  Boolean(loginMethods.enforceSsoOnly) && ssoProviders.value.length > 0
);

const hasAnyLocalMethod = computed(() =>
  Boolean(loginMethods.passwordEnabled) || Boolean(loginMethods.smsEnabled)
);

const activeLocalTab = computed(() => {
  if (tab.value === "PWD" && loginMethods.passwordEnabled) return "PWD";
  if (tab.value === "SMS" && loginMethods.smsEnabled) return "SMS";
  return loginMethods.passwordEnabled ? "PWD" : "SMS";
});

function persistAuthSession(r) {
  localStorage.setItem("mcp_vue_token", r.sessionToken);
  if (r.user?.roles) localStorage.setItem("mcp_vue_roles", JSON.stringify(r.user.roles));
  if (Array.isArray(r.user?.permissions)) localStorage.setItem("mcp_vue_permissions", JSON.stringify(r.user.permissions));
  else localStorage.removeItem("mcp_vue_permissions");
}

async function loadPublicConfig() {
  try {
    const cfg = await api("/api/v1/auth/config");
    demoMode.value = Boolean(cfg.demoMode);
    if (demoMode.value) {
      if (!account.value) account.value = "admin";
      if (!password.value) password.value = "Abcd1234!";
      if (!phone.value) phone.value = "13800138001";
      if (!sms.value) sms.value = "123456";
    }
    if (Array.isArray(cfg.ssoProviders)) ssoProviders.value = cfg.ssoProviders;
    if (cfg.loginMethods) Object.assign(loginMethods, cfg.loginMethods);
    if (cfg.sessionPolicy) {
      Object.assign(sessionPolicy, cfg.sessionPolicy);
      keepSignedIn.value = Boolean(cfg.sessionPolicy.persistentSession);
    }
    if (!loginMethods.passwordEnabled && loginMethods.smsEnabled) {
      tab.value = "SMS";
    }
  } catch {
    // Graceful fallback if auth config fails
  }
}

function requestSmsCode() {
  if (demoMode.value) {
    toast("演示验证码：123456");
  } else {
    toast("生产模式尚未接入企业短信网关，请使用账号密码或企业单点登录");
  }
}

async function doSsoLogin(provider) {
  submitting.value = true;
  ssoErrorNotice.value = "";
  try {
    if (demoMode.value) {
      const r = await api("/api/v1/auth/login", {
        method: "POST",
        body: { loginType: "SSO", providerId: provider.id },
      });
      persistAuthSession(r);
      toast(`✓ 已通过「${provider.name}」登录`);
      router.push(resolvePostLoginPath("/portal/workbench"));
      return;
    }
    // Production mode: initiate real OIDC Authorization Code + PKCE (S256) handshake
    const target = encodeURIComponent(resolvePostLoginPath("/portal/workbench"));
    const r = await api(`/api/v1/auth/sso/${encodeURIComponent(provider.id)}/authorize?mode=json&redirect=${target}`);
    if (r?.authorizeUrl) {
      toast(`正在前往「${provider.name}」完成企业单点认证...`);
      window.location.href = r.authorizeUrl;
      return;
    }
    throw new Error("未获取到有效的企业单点登录跳转地址");
  } catch (e) {
    ssoErrorNotice.value = e.message;
    toast(e.message);
  } finally {
    submitting.value = false;
  }
}

async function doLocalLogin(type) {
  if (type === "PWD" && (!account.value.trim() || !password.value.trim())) {
    toast("请输入企业账号与登录密码");
    return;
  }
  if (type === "SMS" && (!phone.value.trim() || !sms.value.trim())) {
    toast("请输入企业手机号与短信验证码");
    return;
  }
  submitting.value = true;
  try {
    const r = await api("/api/v1/auth/login", {
      method: "POST",
      body: {
        loginType: type,
        phone: phone.value.trim(),
        smsCode: sms.value.trim(),
        account: account.value.trim(),
        password: password.value,
        keepSignedIn: keepSignedIn.value,
      },
    });
    persistAuthSession(r);
    if (r.mustChangePassword) {
      showForcePwdModal.value = true;
      toast("密码已重置，请先设置新密码");
      return;
    }
    toast(r.message);
    router.push(resolvePostLoginPath("/portal/workbench"));
  } catch (e) {
    toast(e.message);
  } finally {
    submitting.value = false;
  }
}

async function doEmergencyLogin() {
  if (!emgAccount.value.trim()) {
    toast("请输入超级管理员账号或工号");
    return;
  }
  if (!emgPassword.value.trim()) {
    toast("请输入应急登录密码");
    return;
  }
  submitting.value = true;
  try {
    const r = await api("/api/v1/auth/login", {
      method: "POST",
      body: {
        loginType: "PWD",
        account: emgAccount.value.trim(),
        password: emgPassword.value,
        emergencyAdmin: true,
      },
    });
    persistAuthSession(r);
    if (r.mustChangePassword) {
      showForcePwdModal.value = true;
      toast("密码已重置，请先设置新密码");
      return;
    }
    toast("⚠ 已通过超级管理员应急通道登录（已记录安全审计）");
    router.push("/console/i04");
  } catch (e) {
    toast(e.message);
  } finally {
    submitting.value = false;
  }
}

async function submitForceChangePwd() {
  if (!newPassword.value || newPassword.value !== confirmPassword.value) {
    toast("两次输入的新密码不一致");
    return;
  }
  try {
    const r = await api("/api/v1/auth/change-password", { method: "POST", body: { newPassword: newPassword.value } });
    toast("✓ " + r.message);
    showForcePwdModal.value = false;
    router.push(resolvePostLoginPath("/portal/workbench"));
  } catch (e) {
    toast(e.message);
  }
}

async function quickLogin(userId) {
  submitting.value = true;
  try {
    const r = await api("/api/v1/auth/login", { method: "POST", body: { userId } });
    persistAuthSession(r);
    toast(r.message);
    router.push("/portal/process-center");
  } catch (e) {
    toast(e.message);
  } finally {
    submitting.value = false;
  }
}

async function handleOidcReturn() {
  if (typeof route.query.ssoError === "string" && route.query.ssoError.trim()) {
    ssoErrorNotice.value = route.query.ssoError.trim();
  }
  const ticket = typeof route.query.ssoTicket === "string" ? route.query.ssoTicket.trim() : "";
  if (!ticket) return;
  submitting.value = true;
  try {
    const r = await api("/api/v1/auth/sso/exchange", {
      method: "POST",
      body: { ticket },
    });
    persistAuthSession(r);
    toast(r.message || "✓ 企业单点登录成功");
    router.replace(r.redirect || "/portal/workbench");
  } catch (e) {
    ssoErrorNotice.value = e.message;
    toast(e.message);
    router.replace("/login");
  } finally {
    submitting.value = false;
  }
}

onMounted(async () => {
  await loadPublicConfig();
  await handleOidcReturn();
});
</script>

<style scoped>
.lg-shell {
  min-height: 100vh;
  display: grid;
  grid-template-columns: minmax(420px, 44%) 1fr;
  background: #f8fafc;
}
@media (max-width: 960px) {
  .lg-shell { grid-template-columns: 1fr; }
  .lg-hero { display: none; }
}

.lg-hero {
  position: relative;
  overflow: hidden;
  padding: 44px 48px 36px;
  background: linear-gradient(145deg, #0d1c3d 0%, #142d63 55%, #1c4594 100%);
  color: #fff;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}
.lg-hero-glow {
  position: absolute;
  width: 440px;
  height: 440px;
  right: -110px;
  top: -110px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(59, 130, 246, 0.28) 0%, transparent 70%);
  pointer-events: none;
}
.lg-brand { position: relative; z-index: 2; display: flex; align-items: center; gap: 12px; }
.lg-logo {
  width: 40px; height: 40px; border-radius: 10px; background: #2563eb;
  display: grid; place-items: center; font-size: 20px; font-weight: 800; color: #fff;
}
.lg-brand-name { font-size: 18px; font-weight: 700; }
.lg-brand-sub { font-size: 12px; color: #93c5fd; margin-top: 1px; }

.lg-hero-center { position: relative; z-index: 2; max-width: 520px; }
.lg-hero-pill {
  display: inline-flex; padding: 4px 12px; border-radius: 999px;
  background: rgba(30, 58, 138, 0.7); border: 1px solid rgba(96, 165, 250, 0.45);
  font-size: 11.5px; font-weight: 600; color: #bfdbfe; margin-bottom: 16px;
}
.lg-hero-h1 { font-size: 34px; line-height: 1.28; font-weight: 800; margin: 0 0 14px; letter-spacing: -0.01em; }
.lg-hero-desc { font-size: 14.5px; line-height: 1.68; color: #cbd5e1; margin: 0 0 32px; }

.lg-val-list { display: flex; flex-direction: column; gap: 12px; }
.lg-val-card {
  padding: 13px 16px; border-radius: 12px;
  background: rgba(255, 255, 255, 0.08); border: 1px solid rgba(147, 197, 253, 0.2);
  display: flex; flex-direction: column; gap: 3px;
}
.lg-val-card strong { font-size: 13.5px; color: #fff; }
.lg-val-card span { font-size: 12px; color: #bfdbfe; }
.lg-hero-foot { position: relative; z-index: 2; font-size: 11.5px; color: #93c5fd; }

.lg-stage {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 64px 24px 36px;
}
.lg-topbar { position: absolute; top: 24px; right: 28px; }

.lg-card {
  width: 100%;
  max-width: 470px;
  background: #fff;
  border: 1px solid #e2e8f0;
  border-radius: 16px;
  padding: 28px 32px 26px;
  box-shadow: 0 12px 32px rgba(15, 23, 42, 0.08);
  display: flex;
  flex-direction: column;
  gap: 15px;
}
.lg-card-head h2 { font-size: 22px; font-weight: 700; color: #0f172a; margin: 0 0 4px; }
.lg-card-head p { font-size: 12.5px; color: #64748b; margin: 0; }

.lg-sso-stack { display: flex; flex-direction: column; gap: 10px; }
.lg-sso-btn {
  width: 100%; height: 43px; padding: 0 15px; border-radius: 10px;
  border: 1px solid #cbd5e1; background: #fff; color: #0f172a;
  font-size: 13px; font-weight: 600; font-family: inherit;
  display: flex; align-items: center; justify-content: space-between; cursor: pointer;
  transition: all 0.14s ease;
}
.lg-sso-btn:hover { border-color: #2563eb; background: #f8fbff; }
.lg-sso-btn.primary { background: #2563eb; border-color: #2563eb; color: #fff; }
.lg-sso-btn.primary:hover { background: #1d4ed8; }
.lg-sso-tag {
  font-size: 10.5px; font-weight: 700; padding: 2px 8px; border-radius: 999px;
  background: #f1f5f9; color: #475569;
}
.lg-sso-tag.primary { background: #1d4ed8; color: #dbeafe; }

.lg-info-banner {
  display: flex; align-items: flex-start; gap: 8px; padding: 10px 13px;
  border-radius: 10px; background: #eff6ff; border: 1px solid #bfdbfe;
  font-size: 12px; color: #1e40af; line-height: 1.5;
}
.lg-sso-big {
  width: 100%; padding: 14px 18px; border-radius: 12px;
  border: 1px solid #cbd5e1; background: #fff; color: #0f172a;
  display: flex; align-items: center; justify-content: space-between; gap: 12px;
  text-align: left; cursor: pointer; font-family: inherit; transition: all 0.14s ease;
}
.lg-sso-big:hover { border-color: #2563eb; background: #f8fbff; }
.lg-sso-big.primary { background: #2563eb; border-color: #2563eb; color: #fff; }
.lg-sso-big.primary:hover { background: #1d4ed8; }
.lg-sso-big-left { display: flex; flex-direction: column; gap: 2px; }
.lg-sso-big-left strong { font-size: 14px; }
.lg-sso-big-left span { font-size: 11.5px; color: #64748b; }
.lg-sso-big.primary .lg-sso-big-left span { color: #dbeafe; }
.lg-sso-arrow { font-size: 13px; font-weight: 700; color: #2563eb; flex-shrink: 0; }
.lg-sso-big.primary .lg-sso-arrow { color: #fff; }

.lg-divider {
  display: flex; align-items: center; gap: 12px; color: #94a3b8; font-size: 11.5px;
}
.lg-divider::before, .lg-divider::after { content: ""; flex: 1; height: 1px; background: #e2e8f0; }

.lg-seg-tabs {
  display: grid; grid-template-columns: 1fr 1fr; gap: 4px; padding: 4px;
  background: #f1f5f9; border-radius: 9px;
}
.lg-seg-btn {
  border: none; background: transparent; padding: 7px 10px; border-radius: 7px;
  font-size: 12.5px; font-weight: 500; color: #64748b; cursor: pointer; font-family: inherit;
}
.lg-seg-btn.active { background: #fff; color: #0f172a; font-weight: 700; box-shadow: 0 1px 3px rgba(15, 23, 42, 0.08); }

.lg-field { display: flex; flex-direction: column; gap: 5px; }
.lg-field label { font-size: 12px; font-weight: 700; color: #334155; }
.lg-pwd-wrap { position: relative; display: flex; align-items: center; }
.lg-pwd-wrap .form-input { width: 100%; padding-right: 38px; }
.lg-eye-btn {
  position: absolute; right: 8px; border: none; background: transparent; cursor: pointer;
  font-size: 14px; color: #64748b; padding: 4px;
}

.lg-policy-row {
  display: flex; justify-content: space-between; align-items: center; gap: 8px; flex-wrap: wrap;
  font-size: 11.5px; color: #475569;
}
.lg-lock-hint { color: #94a3b8; font-size: 11px; }

.lg-submit-btn {
  width: 100%; height: 42px; border: none; border-radius: 10px;
  background: #0f172a; color: #fff; font-size: 13.5px; font-weight: 700;
  cursor: pointer; font-family: inherit; transition: background 0.14s ease;
}
.lg-submit-btn:hover { background: #1e293b; }
.lg-submit-btn:disabled { opacity: 0.6; cursor: not-allowed; }

/* Emergency Admin Access */
.lg-emg-box {
  border: 1px solid #fde68a; border-radius: 12px; background: #fffbeb; overflow: hidden;
}
.lg-emg-toggle {
  width: 100%; border: none; background: transparent; padding: 12px 14px;
  display: flex; justify-content: space-between; align-items: center;
  font-size: 12.5px; font-weight: 700; color: #92400e; cursor: pointer; font-family: inherit;
}
.lg-emg-badge {
  font-size: 10.5px; font-weight: 700; padding: 2px 8px; border-radius: 999px;
  background: #fef3c7; color: #b45309;
}
.lg-emg-body {
  padding: 0 14px 14px; display: flex; flex-direction: column; gap: 10px;
  border-top: 1px solid #fde68a; padding-top: 12px;
}
.lg-emg-warn { font-size: 11.5px; color: #92400e; line-height: 1.5; }
.lg-emg-submit {
  width: 100%; height: 38px; border: none; border-radius: 8px;
  background: #b45309; color: #fff; font-size: 12.5px; font-weight: 700;
  cursor: pointer; font-family: inherit;
}
.lg-emg-submit:hover { background: #92400e; }

/* Demo Accounts Bar */
.lg-demo-box {
  padding: 11px 12px; border-radius: 10px; background: #f8fafc; border: 1px solid #e2e8f0;
  display: flex; flex-direction: column; gap: 8px;
}
.lg-demo-head {
  display: flex; justify-content: space-between; align-items: center;
  font-size: 11px; font-weight: 700; color: #475569;
}
.lg-demo-tag {
  font-size: 10px; font-weight: 700; padding: 1px 7px; border-radius: 999px;
  background: #fef3c7; color: #b45309;
}
.lg-demo-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 6px; }
@media (max-width: 480px) { .lg-demo-grid { grid-template-columns: repeat(2, 1fr); } }
.lg-demo-grid .btn { padding: 6px 4px; font-size: 11px; justify-content: center; }
</style>
