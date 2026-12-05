<template>
  <div>
    <template v-if="!activeSkill">
      <section class="hero-skill">
        <div style="display:flex;justify-content:center;align-items:center;gap:10px;margin-bottom:8px">
          <h1 style="margin:0">企业级 Skill 连接器广场</h1>
          <span class="badge badge-violet">SKILL.md 渐进式披露标准</span>
        </div>
        <p>发现、审查与一键安装企业标准 AI 技能（兼容 Cursor / Claude Code / Antigravity / Dify，支持与企业 MCP 联动）</p>
        <div class="search-box">
          <input v-model="q" placeholder="搜索 Skill 名称、@org/slug、触发场景或适配客户端..." @keydown.enter="load" />
          <button class="btn btn-violet" @click="load">搜索技能</button>
        </div>
      </section>

      <div class="container">
        <div class="market-layout">
          <aside class="card" style="padding:14px">
            <div class="cat-list">
              <button class="cat-item" :class="{ 'active-violet': !categoryId }" @click="categoryId = ''; load()"><span>全部技能</span><span>{{ items.length }}</span></button>
              <button v-for="c in cats" :key="c.id" class="cat-item" :class="{ 'active-violet': categoryId === c.id }" @click="categoryId = c.id; load()">
                <span>{{ c.name }}</span>
              </button>
            </div>
          </aside>
          <main>
            <div class="card-grid">
              <div v-for="s in items" :key="s.skillCode" class="skill-card" @click="openSkill(s.skillCode)">
                <div style="display:flex;gap:12px;align-items:center">
                  <div class="mcp-icon" :style="{ background: s.iconBg, color: s.iconColor }">{{ s.iconText }}</div>
                  <div>
                    <div style="font-weight:700;font-size:15px">{{ s.nameCn }}</div>
                    <div class="skill-slug">{{ s.slug }}</div>
                  </div>
                </div>
                <div class="pill-group">
                  <span v-if="s.official" class="badge badge-green">官方认证</span>
                  <span v-if="s.featured" class="badge badge-amber">精选</span>
                  <span v-if="s.boundMcps?.length" class="badge badge-violet">⚡ MCP 联动</span>
                  <span v-if="s.installed" class="badge badge-blue">✓ 已安装</span>
                </div>
                <div class="mcp-card-desc">{{ s.summary }}</div>
                <div style="display:flex;justify-content:space-between;font-size:12px;color:#6b7280;padding-top:8px;border-top:1px solid #f3f4f6">
                  <span class="badge badge-gray">{{ s.categoryName }}</span>
                  <span>⬇ {{ s.installs }} &nbsp; <strong style="color:#d97706">★ {{ s.stars }}</strong></span>
                </div>
              </div>
            </div>
          </main>
        </div>
      </div>
    </template>

    <template v-else>
      <div class="container">
        <div style="font-size:12px;color:#6b7280;margin-bottom:14px">
          <button class="btn-link" @click="activeSkill = null">← 返回 Skill 广场</button> / <strong>{{ activeSkill.nameCn }}</strong>
        </div>
        <div class="detail-grid">
          <div class="card">
            <h2 style="font-size:20px;margin-bottom:6px">{{ activeSkill.nameCn }}</h2>
            <div style="font-size:12px;color:#6b7280;margin-bottom:14px"><code>{{ activeSkill.slug }}</code> · {{ activeSkill.version }} · {{ activeSkill.orgName }}</div>
            <p style="font-size:13px;line-height:1.7;margin-bottom:16px">{{ activeSkill.summary }}</p>
            <h3 style="font-size:14px;margin-bottom:8px">SKILL.md 规范源码</h3>
            <pre class="code-block">{{ activeSkill.files?.[0]?.content }}</pre>
          </div>
          <aside class="card">
            <h3 style="font-size:15px;margin-bottom:10px">一键安装至本地 Agent</h3>
            <pre class="code-block" style="margin-bottom:12px">ecp skills add {{ activeSkill.slug }}
# 或一键脚本
curl -fsSL http://127.0.0.1:8080/skills/install.sh | bash -s -- {{ activeSkill.slug }}</pre>
            <div style="display:flex;gap:8px">
              <button class="btn btn-violet btn-sm" style="flex:1" @click="install(activeSkill.skillCode)">{{ activeSkill.installed ? '✓ 已安装（重新同步）' : '一键安装至 Cursor' }}</button>
              <button class="btn btn-outline btn-sm" @click="star(activeSkill.skillCode)">{{ activeSkill.starred ? '★ 已收藏' : '☆ 收藏' }}</button>
            </div>
          </aside>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup>
import { ref, onMounted } from "vue";
import { api, toast } from "../api.js";

const items = ref([]);
const cats = ref([]);
const q = ref("");
const categoryId = ref("");
const activeSkill = ref(null);

async function load() {
  const [b, r] = await Promise.all([api("/api/v1/bootstrap"), api(`/api/v1/market/skills?q=${encodeURIComponent(q.value)}&categoryId=${categoryId.value}`)]);
  cats.value = b.skillCategories || [];
  items.value = r.items || [];
}

async function openSkill(code) {
  activeSkill.value = await api(`/api/v1/market/skills/${code}`);
}

async function install(code) {
  const r = await api(`/api/v1/market/skills/${code}/install`, { method: "POST", body: { targetAgent: "Cursor" } });
  toast(r.message);
  await openSkill(code);
  await load();
}

async function star(code) {
  const r = await api(`/api/v1/market/skills/${code}/star`, { method: "POST" });
  toast(r.message);
  await openSkill(code);
}

onMounted(load);
</script>
