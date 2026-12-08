<template>
  <div class="console-shell">
    <aside class="console-sidebar">
      <div class="console-side-title">{{ t('consoleTitle') }}</div>
      <div class="console-side-sub">{{ t('consoleSub') }}</div>
      <div class="console-role-card">
        <div style="display:flex;justify-content:space-between;align-items:center;gap:6px">
          <strong style="font-size:12px;color:#f8fafc">{{ userName }}</strong>
          <span style="font-size:10px;padding:1px 6px;border-radius:999px;background:rgba(59,130,246,0.22);color:#93c5fd">
            {{ isFullAdmin ? '全量管理权限' : 'RBAC 受限视图' }}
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
        <div class="side-group-label">组织与身份认证 (IAM)</div>
        <button v-for="m in visibleIamMenus" :key="m.path" class="side-btn" :class="{ active: route.path === m.path }" @click="router.push(m.path)">
          {{ m.label }}
        </button>
      </template>

      <div class="side-group-label" style="margin-top:8px">MCP &amp; Skill 能力治理</div>
      <button v-for="m in visibleGovMenus" :key="m.path" class="side-btn" :class="{ active: route.path.startsWith(m.path) }" @click="router.push(m.path)"
              style="display:flex;justify-content:space-between;align-items:center">
        <span>{{ m.label }}</span>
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
  { path: "/console/i01", label: "I01 企业级组织架构", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "SECURITY_AUDITOR"] },
  { path: "/console/i02", label: "I02 账户与4A从账号", roles: ["PLATFORM_ADMIN", "ORG_ADMIN"] },
  { path: "/console/i03", label: "I03 角色权限与SoD", roles: ["PLATFORM_ADMIN", "SECURITY_AUDITOR"] },
  { path: "/console/i04", label: "I04 认证体系与IdP", roles: ["PLATFORM_ADMIN", "SECURITY_AUDITOR"] },
];

const govMenus = [
  { path: "/console/c01", label: "C01 机构与应用管理", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "PROVIDER"] },
  { path: "/console/c02", label: "C02 MCP 服务管理", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "PROVIDER", "TECH_REVIEWER"] },
  { path: "/console/c03", label: "C03 存量 API 零代码封装", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "PROVIDER"] },
  { path: "/console/c04", label: "C04 审批与验证工作台", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "TECH_REVIEWER", "OPS_VERIFIER"] },
  { path: "/console/c05", label: "C05 域名证书与网络策略", roles: ["PLATFORM_ADMIN", "OPS_VERIFIER", "TECH_REVIEWER"] },
  { path: "/console/c06", label: "C06 监控与全链路审计", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "TECH_REVIEWER", "OPS_VERIFIER", "SECURITY_AUDITOR"] },
  { path: "/console/c07", label: "C07 审批流程设计器", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "TECH_REVIEWER", "OPS_VERIFIER"] },
  { path: "/console/c08", label: "C08 Skill 连接器管理", roles: ["PLATFORM_ADMIN", "ORG_ADMIN", "PROVIDER", "OPS_VERIFIER", "TECH_REVIEWER"] },
  { path: "/console/c09", label: "C09 模型管理", roles: ["PLATFORM_ADMIN", "ORG_ADMIN"] },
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
