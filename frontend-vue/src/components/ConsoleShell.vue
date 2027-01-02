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
          已按角色隐藏管理员菜单（共 {{ visibleMenuCount }}/{{ totalMenuCount }} 项），切换超管「张伟」可查看全部
        </div>
      </div>

      <div
        v-for="(grp, gIdx) in visibleMenuGroups"
        :key="grp.id"
        class="side-group-block"
        :class="{ 'side-group-sep': gIdx > 0 }"
      >
        <div class="side-group-label">
          <span class="side-group-dot" :style="{ background: grp.dotColor }"></span>
          <span>{{ grp.labelKey ? t(grp.labelKey) : grp.label }}</span>
        </div>
        <button
          v-for="m in grp.items"
          :key="m.path"
          class="side-btn"
          :class="{ active: isMenuActive(m) }"
          @click="router.push(m.path)"
          style="display:flex;justify-content:space-between;align-items:center"
        >
          <span style="display:inline-flex;align-items:center;gap:8px;min-width:0">
            <span class="side-menu-icon">{{ m.icon }}</span>
            <span style="overflow:hidden;text-overflow:ellipsis;white-space:nowrap">{{ m.labelKey ? t(m.labelKey) : m.label }}</span>
          </span>
        </button>
      </div>
    </aside>
    <main class="console-main">
      <slot />
    </main>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { api } from "../api.js";
import { t } from "../i18n.js";

const route = useRoute();
const router = useRouter();
const userName = ref("张伟");
const userRoles = ref(["PLATFORM_ADMIN"]);
const userPermissions = ref([]);
const dbConsoleGroups = ref([]);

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
const GROUP_I18N_MAP = {
  IAM: "consoleGroupIam",
  ASSETS: "consoleGroupAssets",
  WORKFLOW: "consoleGroupWorkflow",
  SECOPS: "consoleGroupSecOps",
};
const MENU_I18N_MAP = {
  I01: "menuI01",
  I02: "menuI02",
  I03: "menuI03",
  I04: "menuI04",
  C01: "menuC01",
  C02: "menuC02",
  C03: "menuC03",
  C05: "menuC05",
  C06: "menuC06",
  C07: "menuC07",
  C14: "menuC14",
  C15: "menuC15",
  C08: "menuC08",
  C09: "menuC09",
  C10: "menuC10",
  C11: "menuC11",
  C12: "menuC12",
  C13: "menuC13",
  C16: "menuC16",
};

const roleLabels = computed(() => userRoles.value.map((r) => roleNameMap[r] || r));
const isFullAdmin = computed(() => userRoles.value.includes("PLATFORM_ADMIN"));

async function loadPending() {
  try {
    const b = await api("/api/v1/bootstrap");
    if (b?.user?.name) userName.value = b.user.name;
    if (b?.user?.roles) {
      userRoles.value = b.user.roles;
      localStorage.setItem("mcp_vue_roles", JSON.stringify(b.user.roles));
    }
    if (Array.isArray(b?.user?.permissions)) {
      userPermissions.value = b.user.permissions;
      localStorage.setItem("mcp_vue_permissions", JSON.stringify(b.user.permissions));
    }
    if (Array.isArray(b?.consoleMenuGroups) && b.consoleMenuGroups.length) {
      dbConsoleGroups.value = b.consoleMenuGroups;
    }
  } catch {}
}

onMounted(() => {
  loadPending();
  window.addEventListener("intellihub:refresh-counts", loadPending);
});
onUnmounted(() => {
  window.removeEventListener("intellihub:refresh-counts", loadPending);
});
watch(() => route.path, loadPending);

function hasRole(allowed) {
  if (!allowed || !allowed.length) return true;
  return userRoles.value.some((r) => allowed.includes(r));
}

const fallbackMenuGroups = [
  {
    id: "iam",
    labelKey: "consoleGroupIam",
    dotColor: "#38bdf8",
    items: [
      { code: "I01", path: "/console/i01", exact: true, icon: "🏢", labelKey: "menuI01", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "SECURITY_AUDITOR"] },
      { code: "I02", path: "/console/i02", exact: true, icon: "👤", labelKey: "menuI02", roles: ["PLATFORM_ADMIN", "ORG_ADMIN"] },
      { code: "I03", path: "/console/i03", exact: true, icon: "🛡", labelKey: "menuI03", roles: ["PLATFORM_ADMIN", "SECURITY_AUDITOR"] },
      { code: "C01", path: "/console/c01", exact: false, icon: "🧩", labelKey: "menuC01", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "PROVIDER"] },
    ],
  },
  {
    id: "assets",
    labelKey: "consoleGroupAssets",
    dotColor: "#a78bfa",
    items: [
      { code: "C02", path: "/console/c02", exact: false, icon: "⚡", labelKey: "menuC02", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "PROVIDER", "TECH_REVIEWER"] },
      { code: "C12", path: "/console/c12", exact: false, icon: "🎁", labelKey: "menuC12", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "PROVIDER", "TECH_REVIEWER", "SECURITY_AUDITOR"] },
      { code: "C03", path: "/console/c03", exact: false, icon: "🔌", labelKey: "menuC03", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "PROVIDER"] },
      { code: "C08", path: "/console/c08", exact: false, icon: "📦", labelKey: "menuC08", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "PROVIDER", "OPS_VERIFIER", "TECH_REVIEWER"] },
      { code: "C09", path: "/console/c09", exact: false, icon: "🤖", labelKey: "menuC09", roles: ["PLATFORM_ADMIN", "ORG_ADMIN"] },
      { code: "C10", path: "/console/c10", exact: false, icon: "💻", labelKey: "menuC10", roles: ["PLATFORM_ADMIN", "ORG_ADMIN"] },
      { code: "C11", path: "/console/c11", exact: false, icon: "⌨", labelKey: "menuC11", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "PROVIDER", "OPS_VERIFIER", "TECH_REVIEWER"] },
      { code: "C16", path: "/console/c16", exact: false, icon: "🧪", labelKey: "menuC16", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "PROVIDER", "TECH_REVIEWER", "OPS_VERIFIER", "SECURITY_AUDITOR"] },
    ],
  },
  {
    id: "workflow",
    labelKey: "consoleGroupWorkflow",
    dotColor: "#fbbf24",
    items: [
      { code: "C07", path: "/console/c07", exact: false, icon: "🔄", labelKey: "menuC07", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "TECH_REVIEWER", "OPS_VERIFIER"] },
      { code: "C14", path: "/console/c14", exact: false, icon: "🧩", labelKey: "menuC14", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "TECH_REVIEWER", "OPS_VERIFIER"] },
    ],
  },
  {
    id: "secops",
    labelKey: "consoleGroupSecOps",
    dotColor: "#34d399",
    items: [
      { code: "I04", path: "/console/i04", exact: true, icon: "🔐", labelKey: "menuI04", roles: ["PLATFORM_ADMIN", "SECURITY_AUDITOR"] },
      { code: "C05", path: "/console/c05", exact: false, icon: "🌐", labelKey: "menuC05", roles: ["PLATFORM_ADMIN", "OPS_VERIFIER", "TECH_REVIEWER"] },
      { code: "C13", path: "/console/c13", exact: false, icon: "🛡️", labelKey: "menuC13", roles: ["PLATFORM_ADMIN", "TECH_REVIEWER", "OPS_VERIFIER", "SECURITY_AUDITOR"] },
      { code: "C06", path: "/console/c06", exact: false, icon: "📊", labelKey: "menuC06", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "TECH_REVIEWER", "OPS_VERIFIER", "SECURITY_AUDITOR"] },
      { code: "C15", path: "/console/c15", exact: false, icon: "🛰️", labelKey: "menuC15", roles: ["PLATFORM_ADMIN", "OPS_VERIFIER", "SECURITY_AUDITOR", "TECH_REVIEWER"] },
    ],
  },
];

const normalizedGroups = computed(() => {
  if (dbConsoleGroups.value.length > 0) {
    return dbConsoleGroups.value.map((g) => ({
      id: g.groupCode,
      labelKey: GROUP_I18N_MAP[g.groupCode] || "",
      label: g.groupName,
      dotColor: g.dotColor || "#38bdf8",
      items: (g.items || []).map((m) => ({
        code: m.code,
        path: m.routePath || "",
        exact: String(m.routePath || "").startsWith("/console/i"),
        icon: m.icon || "•",
        labelKey: MENU_I18N_MAP[m.code] || "",
        label: m.name,
      })),
    }));
  }
  return fallbackMenuGroups;
});

function canSeeMenu(m) {
  if (isFullAdmin.value) return true;
  if (userPermissions.value.length > 0 && m.code) {
    return userPermissions.value.includes(m.code);
  }
  return hasRole(m.roles);
}

const visibleMenuGroups = computed(() =>
  normalizedGroups.value
    .map((g) => ({ ...g, items: g.items.filter((m) => canSeeMenu(m)) }))
    .filter((g) => g.items.length > 0)
);

const totalMenuCount = computed(() =>
  normalizedGroups.value.reduce((sum, g) => sum + g.items.length, 0)
);
const visibleMenuCount = computed(() =>
  visibleMenuGroups.value.reduce((sum, g) => sum + g.items.length, 0)
);

function isMenuActive(m) {
  return m.exact ? route.path === m.path : route.path.startsWith(m.path);
}
</script>

<style scoped>
.console-role-card {
  margin: 10px 0 12px;
  padding: 9px 10px;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.06);
  border: 1px solid rgba(148, 163, 184, 0.2);
}
.side-group-block {
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.side-group-sep {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px solid rgba(148, 163, 184, 0.14);
}
.side-group-label {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.03em;
  color: #93c5fd;
  padding: 2px 10px 4px;
}
.side-group-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  flex-shrink: 0;
}
.side-menu-icon {
  width: 16px;
  text-align: center;
  font-size: 13px;
  line-height: 1;
  flex-shrink: 0;
  opacity: 0.9;
}
</style>
