<template>
  <div>
    <section class="hero">
      <h1>企业级 MCP 能力广场</h1>
      <p>统一发现、安全授权、零代码接入企业内部 AI 工具与数据能力（支持 Streamable HTTP &amp; OAuth 2.1）</p>
      <div class="search-box">
        <input v-model="q" placeholder="搜索 MCP 服务名称、编码、工具名或业务场景..." @keydown.enter="load" />
        <button class="btn btn-primary" @click="load">搜索</button>
      </div>
    </section>

    <div class="container">
      <div class="market-layout">
        <aside class="card" style="padding:14px">
          <div class="cat-list">
            <button class="cat-item" :class="{ active: mine }" @click="setCat('MINE')">
              <span>我的服务</span><span>{{ counts.myServices || 0 }}</span>
            </button>
            <button class="cat-item" :class="{ active: featured }" @click="setCat('FEATURED')">
              <span>精选服务</span><span>{{ counts.featured || 0 }}</span>
            </button>
            <hr style="border:none;border-top:1px solid #e5e7eb;margin:6px 0" />
            <button class="cat-item" :class="{ active: !mine && !featured && !categoryId }" @click="setCat('ALL')">
              <span>全部服务</span><span>{{ counts.totalListed || 0 }}</span>
            </button>
            <button v-for="c in categories" :key="c.id" class="cat-item" :class="{ active: categoryId === c.id }" @click="setCat(c.id)">
              <span>{{ c.name }}</span>
            </button>
          </div>
        </aside>

        <main>
          <div class="filter-bar">
            <div class="pill-group">
              <strong style="margin-right:6px">匹配结果 ({{ items.length }})</strong>
              <button class="pill" :class="{ active: !mode }" @click="mode = ''; load()">全部模式</button>
              <button class="pill" :class="{ active: mode === 'REMOTE' }" @click="mode = 'REMOTE'; load()">Remote</button>
              <button class="pill" :class="{ active: mode === 'LOCAL' }" @click="mode = 'LOCAL'; load()">Local</button>
            </div>
            <div class="pill-group">
              <button class="pill" :class="{ active: !proto }" @click="proto = ''; load()">全部协议</button>
              <button class="pill" :class="{ active: proto === 'STREAMABLE_HTTP' }" @click="proto = 'STREAMABLE_HTTP'; load()">Streamable HTTP</button>
              <button class="pill" :class="{ active: proto === 'SSE' }" @click="proto = 'SSE'; load()">SSE</button>
            </div>
          </div>

          <div v-if="items.length === 0" class="card" style="text-align:center;padding:48px;color:#6b7280">
            暂无匹配的 MCP 服务
            <div style="margin-top:12px"><button class="btn btn-outline btn-sm" @click="reset">清空筛选条件</button></div>
          </div>
          <div v-else class="card-grid">
            <div v-for="m in items" :key="m.mcpCode" class="mcp-card" @click="router.push(`/portal/mcp/${m.mcpCode}`)">
              <div style="display:flex;gap:12px;align-items:center">
                <div class="mcp-icon" :style="{ background: m.iconBg || '#dbeafe', color: m.iconColor || '#1d4ed8' }">{{ m.iconText || 'M' }}</div>
                <div style="min-width:0">
                  <div style="font-weight:700;font-size:15px;color:#111827;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">{{ m.nameCn }}</div>
                  <div style="font-size:12px;color:#6b7280">{{ m.orgName }}</div>
                </div>
              </div>
              <div class="pill-group">
                <span v-if="m.featured" class="badge badge-amber">精选</span>
                <span class="badge" :class="m.invokeMode === 'REMOTE' ? 'badge-blue' : 'badge-gray'">{{ m.invokeMode }}</span>
                <span class="badge badge-green">{{ (m.transport || []).join(' / ') }}</span>
              </div>
              <div class="mcp-card-desc">{{ m.summary }}</div>
              <div style="display:flex;justify-content:space-between;align-items:center;padding-top:6px;border-top:1px solid #f3f4f6">
                <span class="badge badge-gray">{{ m.categoryName }}</span>
                <span style="font-size:12px;color:#10b981;font-weight:500">● 服务正常</span>
              </div>
            </div>
          </div>
        </main>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from "vue";
import { useRouter } from "vue-router";
import { api } from "../api.js";

const router = useRouter();
const categories = ref([]);
const counts = ref({});
const items = ref([]);
const q = ref("");
const mine = ref(false);
const featured = ref(false);
const categoryId = ref("");
const mode = ref("");
const proto = ref("");

async function load() {
  const params = new URLSearchParams();
  if (q.value) params.set("q", q.value);
  if (mine.value) params.set("mine", "true");
  if (featured.value) params.set("featured", "true");
  if (categoryId.value) params.set("categoryId", categoryId.value);
  if (mode.value) params.set("invokeMode", mode.value);
  if (proto.value) params.set("transport", proto.value);
  const [b, r] = await Promise.all([api("/api/v1/bootstrap"), api(`/api/v1/market/mcps?${params}`)]);
  categories.value = b.categories || [];
  counts.value = b.counts || {};
  items.value = r.items || [];
}

function setCat(v) {
  mine.value = v === "MINE";
  featured.value = v === "FEATURED";
  categoryId.value = ["MINE", "FEATURED", "ALL"].includes(v) ? "" : v;
  load();
}

function reset() {
  q.value = ""; mine.value = false; featured.value = false; categoryId.value = ""; mode.value = ""; proto.value = "";
  load();
}

onMounted(load);
</script>
