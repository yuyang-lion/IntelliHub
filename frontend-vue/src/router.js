import { createRouter, createWebHistory } from "vue-router";
import { toast } from "./api.js";
import LoginA01 from "./views/LoginA01.vue";
import PortalMarketP01 from "./views/PortalMarketP01.vue";
import SkillsMarketS01S02 from "./views/SkillsMarketS01S02.vue";
import PlaygroundP04 from "./views/PlaygroundP04.vue";
import MyServicesP05 from "./views/MyServicesP05.vue";

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: "/", redirect: "/portal/mcp" },
    { path: "/login", component: LoginA01, meta: { public: true } },
    { path: "/portal/mcp", component: PortalMarketP01 },
    { path: "/portal/mcp/:code", component: () => import("./views/PortalDetailP02P03.vue") },
    { path: "/portal/skills", component: SkillsMarketS01S02 },
    { path: "/portal/playground", component: PlaygroundP04 },
    { path: "/portal/mine", component: MyServicesP05 },
    { path: "/portal/process-center", component: () => import("./views/ProcessCenterP06.vue") },
    { path: "/console/i01", component: () => import("./views/IamViews.vue"), meta: { iamMode: "I01" } },
    { path: "/console/i02", component: () => import("./views/IamViews.vue"), meta: { iamMode: "I02" } },
    { path: "/console/i03", component: () => import("./views/IamViews.vue"), meta: { iamMode: "I03" } },
    { path: "/console/i04", component: () => import("./views/IamViews.vue"), meta: { iamMode: "I04" } },
    { path: "/console/c01", component: () => import("./views/ConsoleC01.vue") },
    { path: "/console/c02", component: () => import("./views/ConsoleMcpsView.vue") },
    { path: "/console/c03", component: () => import("./views/ConsoleC03.vue") },
    { path: "/console/c04", redirect: "/portal/process-center" },
    { path: "/console/c05", component: () => import("./views/ConsoleC05.vue") },
    { path: "/console/c06", component: () => import("./views/ConsoleC06.vue") },
    { path: "/console/c07", component: () => import("./views/WorkflowListView.vue") },
    { path: "/console/c07/:id", component: () => import("./views/WorkflowDesignerView.vue") },
    { path: "/console/c08", component: () => import("./views/ConsoleC08Skills.vue") },
    { path: "/console/c09", component: () => import("./views/ConsoleC09Models.vue") },
    { path: "/console/versions/:type/:code", component: () => import("./views/AssetVersionWorkbench.vue") },
  ],
});

const CONSOLE_ROLES = new Set([
  "PLATFORM_ADMIN",
  "ORG_ADMIN",
  "PROVIDER",
  "TECH_REVIEWER",
  "OPS_VERIFIER",
  "SECURITY_AUDITOR",
]);

router.beforeEach((to) => {
  if (to.meta?.public) return true;
  const token = localStorage.getItem("mcp_vue_token");
  if (!token) {
    return { path: "/login", query: { redirect: to.fullPath } };
  }
  if (to.path.startsWith("/console")) {
    try {
      const raw = localStorage.getItem("mcp_vue_roles");
      if (raw) {
        const roles = JSON.parse(raw);
        if (Array.isArray(roles) && !roles.some((r) => CONSOLE_ROLES.has(r))) {
          toast("RBAC 拦截：当前账号（普通消费者）无权访问管控台");
          return "/portal/mcp";
        }
      }
    } catch {
      // ignore malformed cache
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
