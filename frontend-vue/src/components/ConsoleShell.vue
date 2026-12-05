<template>
  <div class="console-shell">
    <aside class="console-sidebar">
      <div class="console-side-title">MCP 管控运营中心</div>
      <div class="console-side-sub">Control Plane · Registry v2.2</div>

      <div class="side-group-label">组织与身份认证 (IAM)</div>
      <button v-for="m in iamMenus" :key="m.path" class="side-btn" :class="{ active: route.path === m.path }" @click="router.push(m.path)">
        {{ m.label }}
      </button>

      <div class="side-group-label" style="margin-top:8px">MCP &amp; Skill 能力治理</div>
      <button v-for="m in govMenus" :key="m.path" class="side-btn" :class="{ active: route.path.startsWith(m.path) }" @click="router.push(m.path)">
        {{ m.label }}
      </button>
    </aside>
    <main class="console-main">
      <slot />
    </main>
  </div>
</template>

<script setup>
import { useRoute, useRouter } from "vue-router";
const route = useRoute();
const router = useRouter();

const iamMenus = [
  { path: "/console/i01", label: "I01 企业级组织架构" },
  { path: "/console/i02", label: "I02 账户与4A从账号" },
  { path: "/console/i03", label: "I03 角色权限与SoD" },
  { path: "/console/i04", label: "I04 认证体系与IdP" },
];

const govMenus = [
  { path: "/console/c01", label: "C01 机构与应用管理" },
  { path: "/console/c02", label: "C02 MCP 服务管理" },
  { path: "/console/c03", label: "C03 存量 API 零代码封装" },
  { path: "/console/c04", label: "C04 审批与验证工作台" },
  { path: "/console/c05", label: "C05 域名证书与网络策略" },
  { path: "/console/c06", label: "C06 监控与全链路审计" },
  { path: "/console/c07", label: "C07 审批流程设计器" },
  { path: "/console/c08", label: "C08 Skill 连接器管理" },
];
</script>
