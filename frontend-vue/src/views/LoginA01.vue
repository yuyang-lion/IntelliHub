<template>
  <div class="login-shell">
    <div class="login-hero">
      <div class="login-hero-grid"></div>
      <div style="position:relative;z-index:2;display:flex;align-items:center;gap:12px">
        <div class="logo-box" style="width:40px;height:40px;font-size:19px">枢</div>
        <div>
          <div style="font-size:18px;font-weight:700">智枢 IntelliHub</div>
          <div style="font-size:12px;color:#93c5fd">企业级 MCP 与技能管理平台 · MCP &amp; Skills · BPMN 2.0</div>
        </div>
      </div>

      <div class="login-visual-stage">
        <div class="float-anim" style="text-align:center;max-width:460px">
          <h1 style="font-size:30px;line-height:1.35;margin-bottom:14px">统一发现、零信任鉴权<br />与可视编排的企业级 MCP 与技能中枢</h1>
          <p style="font-size:13.5px;color:#bfdbfe;line-height:1.7">
            Vue 3 + Spring Boot 3 + MyBatis-Plus + MySQL + bpmn-js，支持 4A 单点登录、OAuth 2.1 + OBO 令牌隔离、高危 HITL 确认与多租户 BPMN 2.0 审批编排。
          </p>
        </div>
      </div>

      <div>
        <div class="glass-cards">
          <div class="glass-card"><strong>OAuth 2.1 + OBO</strong><span>三层零信任网关鉴权</span></div>
          <div class="glass-card"><strong>BPMN 2.0 引擎</strong><span>多机构动态审批流编排</span></div>
          <div class="glass-card"><strong>全链路可观测</strong><span>DLP 脱敏与 OpenTelemetry</span></div>
        </div>
        <div style="position:relative;z-index:2;font-size:11px;color:#93c5fd">© 2026 集团数智化部 · 信息技术中心能力运营中心</div>
      </div>
    </div>

    <div class="login-right">
      <div class="login-card">
        <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:10px">
          <div>
            <h2 style="font-size:22px;margin-bottom:4px">{{ t('loginWelcome') }}</h2>
            <div style="font-size:12px;color:#6b7280">{{ t('loginPrompt') }}</div>
          </div>
          <LanguageSwitcher />
        </div>

        <button class="btn btn-primary" style="width:100%;padding:10px" @click="doLogin('4A_SSO')">
          {{ t('loginSso') }}
        </button>

        <div class="tabs" style="margin-bottom:4px">
          <button class="tab-btn" :class="{ active: tab === 'SMS' }" @click="tab = 'SMS'">{{ t('loginSms') }}</button>
          <button class="tab-btn" :class="{ active: tab === 'PWD' }" @click="tab = 'PWD'">{{ t('loginPwd') }}</button>
        </div>

        <template v-if="tab === 'SMS'">
          <div class="form-group" style="margin-bottom:0"><label class="form-label">企业手机号</label><input v-model="phone" class="form-input" /></div>
          <div class="form-group" style="margin-bottom:0">
            <label class="form-label">短信验证码</label>
            <div style="display:flex;gap:8px">
              <input v-model="sms" class="form-input" />
              <button class="btn btn-outline btn-sm" style="white-space:nowrap" @click="toast('演示验证码：123456')">获取验证码</button>
            </div>
          </div>
        </template>
        <template v-else>
          <div class="form-group" style="margin-bottom:0"><label class="form-label">4A 主账号 / 工号</label><input v-model="account" class="form-input" /></div>
          <div class="form-group" style="margin-bottom:0"><label class="form-label">登录密码</label><input v-model="password" type="password" class="form-input" /></div>
        </template>

        <button class="btn btn-primary" style="width:100%;padding:10px" @click="doLogin(tab)">登录进入平台</button>
        <div style="border-top:1px solid #f3f4f6;padding-top:10px">
          <div style="font-size:11px;color:#6b7280;margin-bottom:6px;text-align:center">快捷切换演示账号（验证多角色审批与 SOD 隔离）</div>
          <div class="demo-login-grid">
            <button class="btn btn-outline btn-sm" @click="quickLogin('u_zhangwei')">张伟 (超管)</button>
            <button class="btn btn-outline btn-sm" @click="quickLogin('u_chengong')">陈工 (审核员)</button>
            <button class="btn btn-outline btn-sm" @click="quickLogin('u_lina')">李娜 (提供者)</button>
            <button class="btn btn-outline btn-sm" @click="quickLogin('u_wangqiang')">王强 (消费者)</button>
          </div>
        </div>
        <div style="text-align:center;font-size:11px;color:#9ca3af">已启用连续失败 5 次锁定 15 分钟与高危操作 MFA 二次核验</div>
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
import { ref } from "vue";
import { useRouter } from "vue-router";
import { api, toast } from "../api.js";
import { t } from "../i18n.js";
import LanguageSwitcher from "../components/LanguageSwitcher.vue";

const router = useRouter();
const tab = ref("SMS");
const phone = ref("13800138001");
const sms = ref("123456");
const account = ref("zhangwei");
const password = ref("Admin@2026");
const showForcePwdModal = ref(false);
const newPassword = ref("");
const confirmPassword = ref("");

async function doLogin(type) {
  try {
    const r = await api("/api/v1/auth/login", { method: "POST", body: { loginType: type, phone: phone.value, account: account.value, password: password.value } });
    localStorage.setItem("mcp_vue_token", r.sessionToken);
    if (r.user?.roles) localStorage.setItem("mcp_vue_roles", JSON.stringify(r.user.roles));
    if (Array.isArray(r.user?.permissions)) localStorage.setItem("mcp_vue_permissions", JSON.stringify(r.user.permissions));
    else localStorage.removeItem("mcp_vue_permissions");
    if (r.mustChangePassword) {
      showForcePwdModal.value = true;
      toast("密码已重置，请先设置新密码");
      return;
    }
    toast(r.message);
    router.push("/portal/mcp");
  } catch (e) { toast(e.message); }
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
    router.push("/portal/mcp");
  } catch (e) { toast(e.message); }
}

async function quickLogin(userId) {
  try {
    const r = await api("/api/v1/auth/login", { method: "POST", body: { userId } });
    localStorage.setItem("mcp_vue_token", r.sessionToken);
    if (r.user?.roles) localStorage.setItem("mcp_vue_roles", JSON.stringify(r.user.roles));
    if (Array.isArray(r.user?.permissions)) localStorage.setItem("mcp_vue_permissions", JSON.stringify(r.user.permissions));
    else localStorage.removeItem("mcp_vue_permissions");
    toast(r.message);
    router.push("/portal/process-center");
  } catch (e) { toast(e.message); }
}
</script>
