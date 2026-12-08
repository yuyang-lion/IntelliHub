<template>
  <div class="console-shell">
    <aside class="console-sidebar">
      <div class="console-side-title">{{ t('consoleTitle') }}</div>
      <div class="console-side-sub">{{ t('consoleSub') }}</div>
      <div class="console-role-card">
        <div style="display:flex;justify-content:space-between;align-items:center;gap:6px">
          <strong style="font-size:12px;color:#f8fafc">{{ userName }}</strong>
          <span style="font-size:10px;padding:1px 6px;border-radius:999px;background:rgba(59,130,246,0.22);color:#93c5fd">
            {{ isFullAdmin ? t('consoleFullAdmin') : t('consoleRbacView') }}
          </span>
        </div>
        <div style="font-size:10.5px;color:#94a3b8;margin-top:4px;line-height:1.4">
          {{ roleLabels.join(' · ') }}
        </div>
        <div v-if="!isFullAdmin" style="font-size:10.5px;color:#fbbf24;margin-top:5px;line-height:1.4">
          已按角色隐藏管理员菜单（共 {{ visibleIamMenus.length + visibleGovMenus.length }}/{{ iamMenus.length + govMenus.length }} 项），切换超管「张伟」可查看全部
        </div>
      </div>

      <template v-if="visibleIamMenus.length">
        <div class="side-group-label">{{ t('consoleGroupIam') }}</div>
        <button v-for="m in visibleIamMenus" :key="m.path" class="side-btn" :class="{ active: route.path === m.path }" @click="router.push(m.path)">
          {{ t(m.labelKey) }}
        </button>
      </template>

      <div class="side-group-label" style="margin-top:8px">{{ t('consoleGroupGov') }}</div>
      <button v-for="m in visibleGovMenus" :key="m.path" class="side-btn" :class="{ active: route.path.startsWith(m.path) }" @click="router.push(m.path)"
              style="display:flex;justify-content:space-between;align-items:center">
        <span>{{ t(m.labelKey) }}</span>
        <span v-if="m.path === '/console/c04' && pendingOrders > 0" class="badge badge-amber" style="font-size:11px;padding:1px 6px">{{ pendingOrders }}</span>
      </button>
    </aside>
    <main class="console-main">
      <slot />
    </main>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { api } from "../api.js";
import { t } from "../i18n.js";

const route = useRoute();
const router = useRouter();
const pendingOrders = ref(0);
const userName = ref("张伟");
const userRoles = ref(["PLATFORM_ADMIN"]);

const roleNameMap = {
  PLATFORM_ADMIN: "平台超管",
  ORG_ADMIN: "机构管理员",
  TECH_REVIEWER: "技术审核员",
  OPS_VERIFIER: "运维验证员",
  PROVIDER: "服务提供者",
  SECURITY_AUDITOR: "安全审计员",
  KEY_ADMIN: "密钥管理员",
  CONSUMER: "消费者",
};
const roleLabels = computed(() => userRoles.value.map((r) => roleNameMap[r] || r));
const isFullAdmin = computed(() => userRoles.value.includes("PLATFORM_ADMIN"));

async function loadPending() {
  try {
    const b = await api("/api/v1/bootstrap");
    pendingOrders.value = b?.counts?.pendingOrders || 0;
    if (b?.user?.name) userName.value = b.user.name;
    if (b?.user?.roles) userRoles.value = b.user.roles;
  } catch {}
}

onMounted(loadPending);
watch(() => route.path, loadPending);

function hasRole(allowed) {
  if (!allowed || !allowed.length) return true;
  return userRoles.value.some((r) => allowed.includes(r));
}

const iamMenus = [
  { path: "/console/i01", labelKey: "menuI01", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "SECURITY_AUDITOR"] },
  { path: "/console/i02", labelKey: "menuI02", roles: ["PLATFORM_ADMIN", "ORG_ADMIN"] },
  { path: "/console/i03", labelKey: "menuI03", roles: ["PLATFORM_ADMIN", "SECURITY_AUDITOR"] },
  { path: "/console/i04", labelKey: "menuI04", roles: ["PLATFORM_ADMIN", "SECURITY_AUDITOR"] },
];

const govMenus = [
  { path: "/console/c01", labelKey: "menuC01", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "PROVIDER"] },
  { path: "/console/c02", labelKey: "menuC02", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "PROVIDER", "TECH_REVIEWER"] },
  { path: "/console/c03", labelKey: "menuC03", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "PROVIDER"] },
  { path: "/console/c04", labelKey: "menuC04", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "TECH_REVIEWER", "OPS_VERIFIER"] },
  { path: "/console/c05", labelKey: "menuC05", roles: ["PLATFORM_ADMIN", "OPS_VERIFIER", "TECH_REVIEWER"] },
  { path: "/console/c06", labelKey: "menuC06", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "TECH_REVIEWER", "OPS_VERIFIER", "SECURITY_AUDITOR"] },
  { path: "/console/c07", labelKey: "menuC07", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "TECH_REVIEWER", "OPS_VERIFIER"] },
  { path: "/console/c08", labelKey: "menuC08", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "PROVIDER", "OPS_VERIFIER", "TECH_REVIEWER"] },
  { path: "/console/c09", labelKey: "menuC09", roles: ["PLATFORM_ADMIN", "ORG_ADMIN"] },
];

const visibleIamMenus = computed(() => iamMenus.filter((m) => hasRole(m.roles)));
const visibleGovMenus = computed(() => govMenus.filter((m) => hasRole(m.roles)));
</script>

<style scoped>
.console-role-card {
  margin: 10px 0 12px;
  padding: 9px 10px;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.06);
  border: 1px solid rgba(148, 163, 184, 0.2);
}
</style>
