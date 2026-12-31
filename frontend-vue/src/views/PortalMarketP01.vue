<template>
  <div>
    <section class="hero">
      <h1>{{ t('mcpHeroTitle') }}</h1>
      <p>{{ t('mcpHeroDesc') }}</p>
      <div class="search-box">
        <input v-model="q" :placeholder="t('mcpSearchPlaceholder')" @keydown.enter="load" />
        <button class="btn btn-primary" @click="load">{{ t('searchBtn') }}</button>
      </div>
    </section>

    <div class="container">
      <div class="market-layout">
        <aside class="card" style="padding:14px">
          <div class="cat-list">
            <button class="cat-item" :class="{ active: mine }" @click="setCat('MINE')">
              <span>{{ t('myServices') }}</span><span>{{ counts.myServices || 0 }}</span>
            </button>
            <button class="cat-item" :class="{ active: featured }" @click="setCat('FEATURED')">
              <span>{{ t('featuredServices') }}</span><span>{{ counts.featured || 0 }}</span>
            </button>
            <hr style="border:none;border-top:1px solid #e5e7eb;margin:6px 0" />
            <button class="cat-item" :class="{ active: !mine && !featured && !categoryId }" @click="setCat('ALL')">
              <span>{{ t('allServices') }}</span><span>{{ counts.totalListed || 0 }}</span>
            </button>
            <button v-for="c in categories" :key="c.id" class="cat-item" :class="{ active: categoryId === c.id }" @click="setCat(c.id)">
              <span>{{ c.name }}</span>
            </button>
          </div>
        </aside>

        <main>
          <div class="filter-bar">
            <div class="pill-group">
              <strong style="margin-right:6px">{{ t('matchedResults', { n: items.length }) }}</strong>
              <button class="pill" :class="{ active: !mode }" @click="mode = ''; load()">{{ t('allModes') }}</button>
              <button class="pill" :class="{ active: mode === 'REMOTE' }" @click="mode = 'REMOTE'; load()">Remote</button>
              <button class="pill" :class="{ active: mode === 'LOCAL' }" @click="mode = 'LOCAL'; load()">Local</button>
            </div>
            <div class="pill-group" style="display:flex;align-items:center;gap:6px;flex-wrap:wrap">
              <select v-model="appCode" class="form-select" style="width:auto;min-width:160px;padding:4px 10px;font-size:12px;height:30px" @change="load()">
                <option value="">全部应用</option>
                <option v-for="a in apps" :key="a.appCode" :value="a.appCode">{{ a.appName }} ({{ a.appCode }})</option>
              </select>
              <button class="pill" :class="{ active: !proto }" @click="proto = ''; load()">{{ t('allProtos') }}</button>
              <button class="pill" :class="{ active: proto === 'STREAMABLE_HTTP' }" @click="proto = 'STREAMABLE_HTTP'; load()">Streamable HTTP</button>
              <button class="pill" :class="{ active: proto === 'SSE' }" @click="proto = 'SSE'; load()">SSE</button>
              <button class="pill" :class="{ active: proto === 'STDIO' }" @click="proto = 'STDIO'; load()">STDIO</button>
              <button class="pill" style="border-color:#c7d2fe;color:#4338ca;background:#eef2ff" title="兼容 Official MCP Registry 标准只读目录接口" @click="copyRegistryApi">Registry API ↗</button>
            </div>
          </div>

          <div v-if="items.length === 0" class="card" style="text-align:center;padding:48px;color:#6b7280">
            {{ t('emptyMcp') }}
            <div style="margin-top:12px"><button class="btn btn-outline btn-sm" @click="reset">{{ t('resetFilters') }}</button></div>
          </div>
          <div v-else>
            <div class="card-grid">
              <div v-for="m in pagedItems" :key="m.mcpCode" class="mcp-card" @click="router.push(`/portal/mcp/${m.mcpCode}`)">
              <div style="display:flex;gap:12px;align-items:center">
                <div class="mcp-icon" :style="{ background: m.iconBg || '#dbeafe', color: m.iconColor || '#1d4ed8' }">{{ m.iconText || 'M' }}</div>
                <div style="min-width:0">
                  <div style="font-weight:700;font-size:15px;color:#111827;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">{{ m.nameCn }}</div>
                  <div style="font-size:12px;color:#6b7280">{{ m.orgName }}</div>
                  <div v-if="m.appCode" style="font-size:11px;color:#2563eb;margin-top:2px">🧩 归属应用：{{ m.appName || m.appCode }} ({{ m.appCode }})</div>
                </div>
              </div>
              <div class="pill-group">
                <span class="badge badge-violet">{{ m.version || 'v1.0.0' }}</span>
                <span v-if="m.featured" class="badge badge-amber">{{ t('badgeFeatured') }}</span>
                <span class="badge" :class="m.invokeMode === 'REMOTE' ? 'badge-blue' : 'badge-gray'">{{ m.invokeMode }}</span>
                <span class="badge badge-green">{{ (m.transport || []).join(' / ') }}</span>
              </div>
              <div class="mcp-card-desc">{{ m.summary }}</div>
              <div style="font-size:11px;color:#6b7280;display:flex;flex-wrap:wrap;gap:4px 10px;padding-top:4px">
                <span>创建人：{{ m.createdBy || '—' }}</span>
                <span>修改人：{{ m.updatedBy || '—' }}</span>
                <span>发布：{{ m.publishedAt || '—' }}</span>
              </div>
              <div style="font-size:11px;color:#9ca3af;display:flex;flex-wrap:wrap;gap:4px 10px">
                <span>创建：{{ m.createdAt || '—' }}</span>
                <span>更新：{{ m.updatedAt || '—' }}</span>
              </div>
              <div style="display:flex;justify-content:space-between;align-items:center;padding-top:6px;border-top:1px solid #f3f4f6;gap:6px;flex-wrap:wrap">
                <span class="badge badge-gray">{{ m.categoryName }}</span>
                <HealthBadgeSparkline v-if="m.healthScore" :score="m.healthScore" />
                <span v-else style="font-size:12px;color:#10b981;font-weight:500">{{ t('statusHealthy') }}</span>
              </div>
            </div>
            </div>
            <PaginationBar v-model:page="page" v-model:page-size="pageSize" :total="total" :page-sizes="pageSizes" />
          </div>
        </main>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from "vue";
import { useRouter } from "vue-router";
import { api, toast } from "../api.js";
import { t } from "../i18n.js";
import PaginationBar from "../components/PaginationBar.vue";
import HealthBadgeSparkline from "../components/HealthBadgeSparkline.vue";
import { usePagination } from "../composables/usePagination.js";

const router = useRouter();
const categories = ref([]);
const apps = ref([]);
const counts = ref({});
const items = ref([]);
const { page, pageSize, pageSizes, total, pagedItems, resetPage } = usePagination(items, { pageSize: 12, pageSizes: [6, 12, 24, 48] });
const q = ref("");
const mine = ref(false);
const featured = ref(false);
const categoryId = ref("");
const appCode = ref("");
const mode = ref("");
const proto = ref("");

function copyRegistryApi() {
  const url = `${window.location.origin}/v1/servers`;
  navigator.clipboard?.writeText(url);
  toast(`已复制官方标准 MCP Registry 目录地址：${url}`);
}

async function load() {
  const params = new URLSearchParams();
  if (q.value) params.set("q", q.value);
  if (mine.value) params.set("mine", "true");
  if (featured.value) params.set("featured", "true");
  if (categoryId.value) params.set("categoryId", categoryId.value);
  if (appCode.value) params.set("appCode", appCode.value);
  if (mode.value) params.set("invokeMode", mode.value);
  if (proto.value) params.set("transport", proto.value);
  const [b, r] = await Promise.all([api("/api/v1/bootstrap"), api(`/api/v1/market/mcps?${params}`)]);
  categories.value = b.categories || [];
  apps.value = b.apps || [];
  counts.value = b.counts || {};
  items.value = r.items || [];
  resetPage();
}

function setCat(v) {
  mine.value = v === "MINE";
  featured.value = v === "FEATURED";
  categoryId.value = ["MINE", "FEATURED", "ALL"].includes(v) ? "" : v;
  load();
}

function reset() {
  q.value = ""; mine.value = false; featured.value = false; categoryId.value = ""; appCode.value = ""; mode.value = ""; proto.value = "";
  load();
}

onMounted(load);
</script>
