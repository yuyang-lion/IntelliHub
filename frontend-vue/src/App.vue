<template>
  <template v-if="route.path === '/login'">
    <RouterView />
  </template>
  <template v-else>
    <header class="topnav">
      <div class="topnav-left">
        <div class="brand" @click="router.push('/portal/mcp')">
          <div class="logo-box">连</div>
          <span class="brand-name">企业连接器平台</span>
        </div>
        <nav class="nav-links">
          <button class="nav-link" :class="{ active: route.path.startsWith('/portal/mcp') }" @click="router.push('/portal/mcp')">MCP 广场</button>
          <button class="nav-link" :class="{ 'active-violet': route.path.startsWith('/portal/skills') }" @click="router.push('/portal/skills')">Skill 广场</button>
          <button class="nav-link" :class="{ active: route.path === '/portal/playground' }" @click="router.push('/portal/playground')">AI 实验场</button>
          <button class="nav-link" :class="{ active: route.path === '/portal/mine' }" @click="router.push('/portal/mine')">我的服务与凭证</button>
        </nav>
      </div>
      <div class="topnav-right">
        <button v-if="route.path.startsWith('/portal')" class="btn btn-outline btn-sm" @click="router.push('/console/c02')">
          进入管控台
          <span v-if="pendingOrders" class="badge badge-amber">{{ pendingOrders }}</span>
        </button>
        <button v-else class="btn btn-outline btn-sm" @click="router.push('/portal/mcp')">← 返回连接器广场</button>
        <div class="avatar" title="张伟">张</div>
        <button class="btn-link" style="color:#6b7280" @click="logout">退出登录</button>
      </div>
    </header>
    <RouterView />
  </template>

  <div id="toast-root">
    <div v-for="t in toastState.list" :key="t.id" class="toast">{{ t.msg }}</div>
  </div>
</template>

<script setup>
import { ref, onMounted, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { api, toast, toastState } from "./api.js";

const route = useRoute();
const router = useRouter();
const pendingOrders = ref(0);

async function refreshCounts() {
  try {
    const b = await api("/api/v1/bootstrap");
    pendingOrders.value = b?.counts?.pendingOrders || 0;
  } catch {}
}

async function logout() {
  await api("/api/v1/auth/logout", { method: "POST" }).catch(() => {});
  localStorage.removeItem("mcp_vue_token");
  toast("已安全退出登录");
  router.push("/login");
}

onMounted(refreshCounts);
watch(() => route.path, refreshCounts);
</script>
