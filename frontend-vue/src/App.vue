<template>
  <template v-if="route.path === '/login'">
    <RouterView />
  </template>
  <template v-else>
    <header class="topnav">
      <div class="topnav-left">
        <div class="brand" @click="router.push('/portal/workbench')">
          <div class="logo-box">枢</div>
          <span class="brand-name" style="white-space:nowrap">{{ t('brandName') }} <span style="font-size:12px;font-weight:500;color:#64748b;margin-left:3px">{{ t('brandSub') }}</span></span>
        </div>
        <nav v-if="route.path.startsWith('/portal')" class="nav-links">
          <button class="nav-link" :class="{ active: route.path.startsWith('/portal/workbench') }" @click="router.push('/portal/workbench')">{{ t('navWorkbench') }}</button>
          <button class="nav-link" :class="{ active: route.path.startsWith('/portal/mcp') }" @click="router.push('/portal/mcp')">{{ t('navMcp') }}</button>
          <button class="nav-link" :class="{ 'active-violet': route.path.startsWith('/portal/skills') }" @click="router.push('/portal/skills')">{{ t('navSkill') }}</button>
          <button class="nav-link" :class="{ 'active-emerald': route.path.startsWith('/portal/cli') }" @click="router.push('/portal/cli')">{{ t('navCli') }}</button>
          <button class="nav-link" :class="{ active: route.path.startsWith('/portal/bundles') }" @click="router.push('/portal/bundles')">{{ t('navBundles') }}</button>
          <button class="nav-link" :class="{ active: route.path === '/portal/playground' }" @click="router.push('/portal/playground')">{{ t('navPlayground') }}</button>
          <button class="nav-link" :class="{ active: route.path === '/portal/mine' }" @click="router.push('/portal/mine')">{{ t('navMine') }}</button>
          <button class="nav-link" :class="{ active: route.path.startsWith('/portal/process-center') }" @click="router.push('/portal/process-center')" style="display:inline-flex;align-items:center;gap:6px;white-space:nowrap">
            <span>{{ t('navProcess') }}</span>
            <span v-if="myTodoCount > 0" style="background:#ef4444;color:#fff;font-size:10px;font-weight:700;padding:1px 6px;border-radius:999px;line-height:1.4">{{ myTodoCount }}</span>
          </button>
        </nav>
        <div v-else style="display:inline-flex;align-items:center;gap:8px;padding-left:10px;border-left:1px solid #e5e7eb">
          <span class="badge badge-blue" style="font-size:11.5px;padding:3px 10px">{{ t('consoleTitle') }}</span>
        </div>
      </div>
      <div class="topnav-right">
        <LanguageSwitcher />
        <button v-if="route.path.startsWith('/portal') && canAccessConsole" class="btn btn-outline btn-sm" @click="enterConsole">
          {{ t('enterConsole') }}
          <span v-if="pendingOrders" class="badge badge-amber">{{ pendingOrders }}</span>
        </button>
        <button v-else-if="route.path.startsWith('/console')" class="btn btn-outline btn-sm" @click="router.push('/portal/workbench')">{{ t('backPortal') }}</button>
        <div style="position:relative">
          <button class="btn btn-outline btn-sm" style="position:relative;padding:5px 9px" title="站内消息通知" @click="toggleNotifications">
            🔔
            <span v-if="unreadNotifications > 0" style="position:absolute;top:-5px;right:-5px;background:#ef4444;color:#fff;font-size:10px;font-weight:700;padding:0 5px;border-radius:999px;line-height:1.5">{{ unreadNotifications }}</span>
          </button>
          <div v-if="showNotifMenu" style="position:absolute;right:0;top:40px;width:320px;background:#fff;border:1px solid #e5e7eb;border-radius:10px;box-shadow:0 12px 32px rgba(15,23,42,0.16);padding:10px;z-index:210">
            <div style="display:flex;justify-content:space-between;align-items:center;padding-bottom:8px;border-bottom:1px solid #f3f4f6;margin-bottom:8px">
              <strong style="font-size:13px">消息通知（{{ unreadNotifications }} 未读）</strong>
              <button v-if="unreadNotifications > 0" class="btn-link" style="font-size:11.5px" @click="markAllNotifRead">全部已读</button>
            </div>
            <div style="max-height:280px;overflow-y:auto;display:flex;flex-direction:column;gap:8px">
              <div v-for="n in notifications" :key="n.id"
                   style="padding:8px;border-radius:8px;border:1px solid #f1f5f9;cursor:pointer"
                   :style="{ background: n.isRead ? '#fff' : '#eff6ff' }"
                   @click="markNotifRead(n)">
                <div style="display:flex;justify-content:space-between;font-size:12px;margin-bottom:3px">
                  <strong>{{ n.title }}</strong>
                  <span style="color:#9ca3af;font-size:10.5px">{{ n.createdAt }}</span>
                </div>
                <div style="font-size:11.5px;color:#4b5563;line-height:1.4">{{ n.content }}</div>
              </div>
              <div v-if="!notifications.length" style="text-align:center;color:#9ca3af;font-size:12px;padding:18px 0">暂无站内消息</div>
            </div>
          </div>
        </div>
        <div style="position:relative">
          <div class="avatar" :title="demoMode ? currentUser.name + '（点击切换账号）' : currentUser.name" style="cursor:pointer" @click="showUserMenu = !showUserMenu">
            {{ (currentUser.name || '张').slice(0, 1) }}
          </div>
          <div v-if="showUserMenu" style="position:absolute;right:0;top:40px;width:220px;background:#fff;border:1px solid #e5e7eb;border-radius:10px;box-shadow:0 10px 30px rgba(15,23,42,0.14);padding:8px;z-index:200">
            <div style="padding:6px 8px;border-bottom:1px solid #f3f4f6;margin-bottom:6px">
              <strong style="font-size:13px">{{ currentUser.name }}</strong>
              <div style="font-size:11px;color:#6b7280">{{ currentUser.orgName }}</div>
            </div>
            <template v-if="demoMode">
              <div style="font-size:11px;color:#9ca3af;padding:2px 8px;margin-bottom:4px">演示模式 · 快捷切换账号</div>
              <button v-for="acc in demoAccounts" :key="acc.userId"
                      style="width:100%;text-align:left;border:none;background:transparent;padding:7px 8px;border-radius:6px;cursor:pointer;font-size:12.5px;display:flex;justify-content:space-between;align-items:center"
                      :style="{ background: currentUser.userId === acc.userId ? '#eff6ff' : 'transparent', color: currentUser.userId === acc.userId ? '#1d4ed8' : '#374151', fontWeight: currentUser.userId === acc.userId ? 700 : 400 }"
                      @click="switchAccount(acc.userId)">
                <span>{{ acc.name }} · {{ acc.role }}</span>
                <span v-if="currentUser.userId === acc.userId">✓</span>
              </button>
            </template>
            <div v-else style="padding:6px 8px;font-size:11.5px;color:#64748b">
              生产认证模式已启用，请通过退出登录切换账号
            </div>
          </div>
        </div>
        <button class="btn-link" style="color:#6b7280;white-space:nowrap" @click="logout">{{ t('logout') }}</button>
      </div>
    </header>
    <RouterView :key="userVersion" />
  </template>

  <div id="toast-root">
    <div v-for="t in toastState.list" :key="t.id" class="toast">{{ t.msg }}</div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { api, clearLocalAuthSession, toast, toastState } from "./api.js";
import { t } from "./i18n.js";
import { getFirstAllowedConsolePath } from "./router.js";
import LanguageSwitcher from "./components/LanguageSwitcher.vue";

const CONSOLE_PERM_SET = new Set(["I01", "I02", "I03", "I04", "C01", "C02", "C03", "C05", "C06", "C07", "C08", "C09", "C10", "C11", "C12", "C13", "C14"]);

const route = useRoute();
const router = useRouter();
const pendingOrders = ref(0);
const myTodoCount = ref(0);
const currentUser = ref({ userId: "u_admin", name: "系统管理员", orgName: "000 · 集团总部", roles: ["PLATFORM_ADMIN"], permissions: [] });
const canAccessConsole = computed(() => {
  const roles = currentUser.value?.roles || [];
  if (roles.includes("PLATFORM_ADMIN")) return true;
  const perms = currentUser.value?.permissions;
  if (Array.isArray(perms) && perms.length > 0) {
    return perms.some((p) => CONSOLE_PERM_SET.has(p));
  }
  return roles.some((r) => ["ORG_ADMIN", "TECH_REVIEWER", "OPS_VERIFIER", "PROVIDER", "SECURITY_AUDITOR"].includes(r));
});

function enterConsole() {
  router.push(getFirstAllowedConsolePath(currentUser.value?.roles, currentUser.value?.permissions));
}
const showUserMenu = ref(false);
const showNotifMenu = ref(false);
const notifications = ref([]);
const unreadNotifications = ref(0);
const userVersion = ref(0);
const demoMode = ref(false);
const demoAccounts = [
  { userId: "u_admin", name: "系统管理员 (admin)", role: "默认超管" },
  { userId: "u_zhangwei", name: "张伟", role: "超管" },
  { userId: "u_chengong", name: "陈工", role: "审核员" },
  { userId: "u_lina", name: "李娜", role: "提供者" },
  { userId: "u_wangqiang", name: "王强", role: "消费者" },
  { userId: "u_auditor", name: "林审计", role: "审计员" },
];

async function refreshCounts() {
  if (route.path === "/login") return;
  try {
    const [b, pc, nf] = await Promise.all([
      api("/api/v1/bootstrap"),
      api("/api/v1/portal/process-center/counts").catch(() => null),
      api("/api/v1/notifications").catch(() => null),
    ]);
    if (b?.user) {
      currentUser.value = b.user;
      if (Array.isArray(b.user.roles)) {
        localStorage.setItem("mcp_vue_roles", JSON.stringify(b.user.roles));
      }
      if (Array.isArray(b.user.permissions)) {
        localStorage.setItem("mcp_vue_permissions", JSON.stringify(b.user.permissions));
      }
    }
    demoMode.value = Boolean(b?.demoMode);
    pendingOrders.value = b?.counts?.pendingOrders || 0;
    myTodoCount.value = pc?.todo || 0;
    if (nf) {
      notifications.value = nf.items || [];
      unreadNotifications.value = nf.unreadCount || 0;
    }
  } catch {}
}

function toggleNotifications() {
  showNotifMenu.value = !showNotifMenu.value;
  if (showNotifMenu.value) showUserMenu.value = false;
}

async function markNotifRead(n) {
  if (!n.isRead) {
    await api(`/api/v1/notifications/${n.id}/read`, { method: "POST" }).catch(() => {});
    n.isRead = true;
    unreadNotifications.value = Math.max(0, unreadNotifications.value - 1);
  }
  if (n.relatedOrderNo) {
    showNotifMenu.value = false;
    router.push("/portal/process-center");
  }
}

async function markAllNotifRead() {
  await api("/api/v1/notifications/read-all", { method: "POST" }).catch(() => {});
  notifications.value.forEach((n) => (n.isRead = true));
  unreadNotifications.value = 0;
  toast("✓ 通知已全部标为已读");
}

async function switchAccount(userId) {
  showUserMenu.value = false;
  try {
    const r = await api("/api/v1/auth/switch-user", { method: "POST", body: { userId } });
    if (r?.sessionToken) localStorage.setItem("mcp_vue_token", r.sessionToken);
    if (r?.user) {
      currentUser.value = r.user;
      if (Array.isArray(r.user.roles)) localStorage.setItem("mcp_vue_roles", JSON.stringify(r.user.roles));
      if (Array.isArray(r.user.permissions)) localStorage.setItem("mcp_vue_permissions", JSON.stringify(r.user.permissions));
      else localStorage.removeItem("mcp_vue_permissions");
    }
    toast("✓ " + r.message);
    await refreshCounts();
    userVersion.value++;
  } catch (e) {
    toast(e.message);
  }
}

async function logout() {
  await api("/api/v1/auth/logout", { method: "POST" }).catch(() => {});
  clearLocalAuthSession("LOGOUT");
  toast("已安全退出登录");
  router.push("/login");
}

let lastVisibilityCheckAt = 0;

function onStorageSync(e) {
  if (e.key === "mcp_vue_auth_event" && e.newValue) {
    try {
      const evt = JSON.parse(e.newValue);
      if ((evt.type === "SESSION_REVOKED" || evt.type === "LOGOUT") && route.path !== "/login") {
        toast(evt.type === "SESSION_REVOKED"
          ? "当前会话已失效或被管理员强制下线，请重新登录"
          : "已在其他标签页退出登录");
        router.replace({
          path: "/login",
          query: evt.type === "SESSION_REVOKED"
            ? { reason: "expired", redirect: route.fullPath }
            : {},
        });
      }
    } catch {
      // Ignore malformed cross-tab payload
    }
  } else if (e.key === "mcp_vue_token") {
    if (!e.newValue && route.path !== "/login") {
      router.replace({ path: "/login", query: { reason: "expired", redirect: route.fullPath } });
    } else if (e.newValue && e.newValue !== e.oldValue && route.path !== "/login") {
      refreshCounts();
      userVersion.value++;
    }
  }
}

function onVisibilityChange() {
  if (document.visibilityState !== "visible" || route.path === "/login") return;
  if (!localStorage.getItem("mcp_vue_token")) {
    router.replace({ path: "/login", query: { reason: "expired", redirect: route.fullPath } });
    return;
  }
  const now = Date.now();
  if (now - lastVisibilityCheckAt < 15000) return;
  lastVisibilityCheckAt = now;
  // Quietly verify session validity when returning to an idle tab (triggers 401 cross-tab recovery if kicked/expired)
  api("/api/v1/auth/me").catch(() => {});
}

onMounted(() => {
  refreshCounts();
  window.addEventListener("intellihub:refresh-counts", refreshCounts);
  window.addEventListener("storage", onStorageSync);
  document.addEventListener("visibilitychange", onVisibilityChange);
});

onUnmounted(() => {
  window.removeEventListener("intellihub:refresh-counts", refreshCounts);
  window.removeEventListener("storage", onStorageSync);
  document.removeEventListener("visibilitychange", onVisibilityChange);
});
watch(() => route.path, refreshCounts);
</script>
