import { createRouter, createWebHistory } from "vue-router";
import { toast } from "./api.js";
import LoginA01 from "./views/LoginA01.vue";
import PortalWorkbench from "./views/PortalWorkbench.vue";
import PortalMarketP01 from "./views/PortalMarketP01.vue";
import SkillsMarketS01S02 from "./views/SkillsMarketS01S02.vue";
import PlaygroundP04 from "./views/PlaygroundP04.vue";
import MyServicesP05 from "./views/MyServicesP05.vue";

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: "/", redirect: "/portal/workbench" },
    { path: "/login", component: LoginA01, meta: { public: true } },
    { path: "/portal/workbench", component: PortalWorkbench },
    { path: "/portal/mcp", component: PortalMarketP01 },
    { path: "/portal/mcp/:code", component: () => import("./views/PortalDetailP02P03.vue") },
    { path: "/portal/detail/:code", redirect: (to) => `/portal/mcp/${to.params.code}` },
    { path: "/portal/skills", component: SkillsMarketS01S02 },
    { path: "/portal/cli", component: () => import("./views/CliMarketL01L02.vue") },
    { path: "/portal/bundles", component: () => import("./views/PortalBundlesB01.vue") },
    { path: "/portal/playground", component: PlaygroundP04 },
    { path: "/portal/mine", component: MyServicesP05 },
    { path: "/portal/process-center", component: () => import("./views/ProcessCenterP06.vue") },
    { path: "/m/approve", component: () => import("./views/MobileApproveH5.vue") },
    { path: "/m/approve/:orderNo", component: () => import("./views/MobileApproveH5.vue") },
    { path: "/console/i01", component: () => import("./views/IamViews.vue"), meta: { iamMode: "I01", permCode: "I01" } },
    { path: "/console/i02", component: () => import("./views/IamViews.vue"), meta: { iamMode: "I02", permCode: "I02" } },
    { path: "/console/i03", component: () => import("./views/IamViews.vue"), meta: { iamMode: "I03", permCode: "I03" } },
    { path: "/console/i04", component: () => import("./views/IamViews.vue"), meta: { iamMode: "I04", permCode: "I04" } },
    { path: "/console/c01", component: () => import("./views/ConsoleC01.vue"), meta: { permCode: "C01" } },
    { path: "/console/c02", component: () => import("./views/ConsoleMcpsView.vue"), meta: { permCode: "C02" } },
    { path: "/console/c03", component: () => import("./views/ConsoleC03.vue"), meta: { permCode: "C03" } },
    { path: "/console/c04", redirect: "/portal/process-center" },
    { path: "/console/c05", component: () => import("./views/ConsoleC05.vue"), meta: { permCode: "C05" } },
    { path: "/console/c06", component: () => import("./views/ConsoleC06.vue"), meta: { permCode: "C06" } },
    { path: "/console/c07", component: () => import("./views/WorkflowListView.vue"), meta: { permCode: "C07" } },
    { path: "/console/c07/:id", component: () => import("./views/WorkflowDesignerView.vue"), meta: { permCode: "C07" } },
    { path: "/console/c14", component: () => import("./views/ConsoleC14Connectors.vue"), meta: { permCodes: ["C14", "C07"] } },
    { path: "/console/c08", component: () => import("./views/ConsoleC08Skills.vue"), meta: { permCode: "C08" } },
    { path: "/console/c09", component: () => import("./views/ConsoleC09Models.vue"), meta: { permCode: "C09" } },
    { path: "/console/c10", component: () => import("./views/ConsoleC10Clients.vue"), meta: { permCode: "C10" } },
    { path: "/console/c11", component: () => import("./views/ConsoleC11Cli.vue"), meta: { permCode: "C11" } },
    { path: "/console/c12", component: () => import("./views/ConsoleC12Bundles.vue"), meta: { permCode: "C12" } },
    { path: "/console/c13", component: () => import("./views/ConsoleC13RuntimeGuard.vue"), meta: { permCode: "C13" } },
    { path: "/console/c15", component: () => import("./views/ConsoleC15ClusterHa.vue"), meta: { permCodes: ["C15", "C06"] } },
    { path: "/console/c16", component: () => import("./views/ConsoleC16EvalBench.vue"), meta: { permCodes: ["C16", "C02", "C08", "C11", "C12"] } },
    { path: "/console/versions/:type/:code", component: () => import("./views/AssetVersionWorkbench.vue"), meta: { permCodes: ["C02", "C03", "C08", "C11"] } },
  ],
});

const CONSOLE_ROUTE_ORDER = [
  { code: "C02", path: "/console/c02" },
  { code: "C12", path: "/console/c12" },
  { code: "C01", path: "/console/c01" },
  { code: "C03", path: "/console/c03" },
  { code: "C08", path: "/console/c08" },
  { code: "C09", path: "/console/c09" },
  { code: "C10", path: "/console/c10" },
  { code: "C11", path: "/console/c11" },
  { code: "C16", path: "/console/c16" },
  { code: "C07", path: "/console/c07" },
  { code: "C14", path: "/console/c14" },
  { code: "C05", path: "/console/c05" },
  { code: "C13", path: "/console/c13" },
  { code: "C06", path: "/console/c06" },
  { code: "C15", path: "/console/c15" },
  { code: "I01", path: "/console/i01" },
  { code: "I02", path: "/console/i02" },
  { code: "I03", path: "/console/i03" },
  { code: "I04", path: "/console/i04" },
];
const CONSOLE_PERM_CODES = new Set(CONSOLE_ROUTE_ORDER.map((r) => r.code));
const LEGACY_CONSOLE_ROLES = new Set([
  "PLATFORM_ADMIN",
  "ORG_ADMIN",
  "PROVIDER",
  "TECH_REVIEWER",
  "OPS_VERIFIER",
  "SECURITY_AUDITOR",
]);

function readCachedArray(key) {
  try {
    const raw = localStorage.getItem(key);
    const parsed = raw ? JSON.parse(raw) : null;
    return Array.isArray(parsed) ? parsed : null;
  } catch {
    return null;
  }
}

export function getFirstAllowedConsolePath(roles, permissions) {
  if (Array.isArray(roles) && roles.includes("PLATFORM_ADMIN")) return "/console/c02";
  if (Array.isArray(permissions)) {
    for (const item of CONSOLE_ROUTE_ORDER) {
      if (permissions.includes(item.code)) return item.path;
    }
  }
  return "/console/c02";
}

router.beforeEach((to) => {
  if (to.meta?.public) return true;
  const token = localStorage.getItem("mcp_vue_token");
  if (!token) {
    return { path: "/login", query: { redirect: to.fullPath } };
  }
  if (to.path.startsWith("/console")) {
    const roles = readCachedArray("mcp_vue_roles") || [];
    if (roles.includes("PLATFORM_ADMIN")) return true;
    const perms = readCachedArray("mcp_vue_permissions");
    if (perms !== null) {
      const hasAnyConsolePerm = perms.some((p) => CONSOLE_PERM_CODES.has(p));
      if (!hasAnyConsolePerm) {
        toast("权限拦截：当前账号无管控台访问权限");
        return "/portal/workbench";
      }
      const requiredList = Array.isArray(to.meta?.permCodes)
        ? to.meta.permCodes
        : to.meta?.permCode
          ? [to.meta.permCode]
          : [];
      if (requiredList.length > 0 && !requiredList.some((c) => perms.includes(c))) {
        const fallback = getFirstAllowedConsolePath(roles, perms);
        if (fallback !== to.path) {
          toast("权限拦截：当前账号无权访问该模块，已跳转至已授权页面");
          return fallback;
        }
        return "/portal/workbench";
      }
      return true;
    }
    if (roles.length > 0 && !roles.some((r) => LEGACY_CONSOLE_ROLES.has(r))) {
      toast("权限拦截：当前账号无管控台访问权限");
      return "/portal/workbench";
    }
  }
  return true;
});

// Recover automatically if a lazy-loaded route chunk is invalidated after a redeploy/rebuild
router.onError((error, to) => {
  const msg = String(error?.message || error || "");
  const isChunkError =
    /Failed to fetch dynamically imported module|Importing a module script failed|error loading dynamically imported module|ChunkLoadError/i.test(
      msg
    );
  if (isChunkError && to?.fullPath) {
    const key = "mcp_chunk_reload_ts";
    const last = Number(sessionStorage.getItem(key) || "0");
    if (Date.now() - last > 15000) {
      sessionStorage.setItem(key, String(Date.now()));
      window.location.assign(to.fullPath);
      return;
    }
  }
  console.error("[Router Error]", error);
  toast("页面资源已更新或加载失败，请刷新页面重试");
});

export default router;
