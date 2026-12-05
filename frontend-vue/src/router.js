import { createRouter, createWebHistory } from "vue-router";
import LoginA01 from "./views/LoginA01.vue";
import PortalMarketP01 from "./views/PortalMarketP01.vue";
import PortalDetailP02P03 from "./views/PortalDetailP02P03.vue";
import SkillsMarketS01S02 from "./views/SkillsMarketS01S02.vue";
import PlaygroundP04 from "./views/PlaygroundP04.vue";
import MyServicesP05 from "./views/MyServicesP05.vue";
import ConsoleC01 from "./views/ConsoleC01.vue";
import ConsoleMcpsView from "./views/ConsoleMcpsView.vue";
import ConsoleC03 from "./views/ConsoleC03.vue";
import ConsoleOrdersView from "./views/ConsoleOrdersView.vue";
import ConsoleC05 from "./views/ConsoleC05.vue";
import ConsoleC06 from "./views/ConsoleC06.vue";
import WorkflowListView from "./views/WorkflowListView.vue";
import WorkflowDesignerView from "./views/WorkflowDesignerView.vue";
import ConsoleC08Skills from "./views/ConsoleC08Skills.vue";
import IamViews from "./views/IamViews.vue";

export default createRouter({
  history: createWebHistory(),
  routes: [
    { path: "/", redirect: "/portal/mcp" },
    { path: "/login", component: LoginA01 },
    { path: "/portal/mcp", component: PortalMarketP01 },
    { path: "/portal/mcp/:code", component: PortalDetailP02P03 },
    { path: "/portal/skills", component: SkillsMarketS01S02 },
    { path: "/portal/playground", component: PlaygroundP04 },
    { path: "/portal/mine", component: MyServicesP05 },
    { path: "/console/i01", component: IamViews, meta: { iamMode: "I01" } },
    { path: "/console/i02", component: IamViews, meta: { iamMode: "I02" } },
    { path: "/console/i03", component: IamViews, meta: { iamMode: "I03" } },
    { path: "/console/i04", component: IamViews, meta: { iamMode: "I04" } },
    { path: "/console/c01", component: ConsoleC01 },
    { path: "/console/c02", component: ConsoleMcpsView },
    { path: "/console/c03", component: ConsoleC03 },
    { path: "/console/c04", component: ConsoleOrdersView },
    { path: "/console/c05", component: ConsoleC05 },
    { path: "/console/c06", component: ConsoleC06 },
    { path: "/console/c07", component: WorkflowListView },
    { path: "/console/c07/:id", component: WorkflowDesignerView },
    { path: "/console/c08", component: ConsoleC08Skills },
  ],
});
