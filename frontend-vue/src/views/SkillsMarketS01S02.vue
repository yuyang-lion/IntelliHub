<template>
  <div>
    <template v-if="!activeSkill">
      <section class="hero-skill">
        <div style="display:flex;justify-content:center;align-items:center;gap:10px;margin-bottom:8px">
          <h1 style="margin:0">{{ t('skillHeroTitle') }}</h1>
          <span class="badge badge-violet">{{ t('skillHeroBadge') }}</span>
        </div>
        <p>{{ t('skillHeroDesc') }}</p>
        <div class="search-box">
          <input v-model="q" :placeholder="t('skillSearchPlaceholder')" @keydown.enter="load" />
          <button class="btn btn-violet" @click="load">{{ t('skillSearchBtn') }}</button>
        </div>
      </section>

      <div class="container">
        <div class="market-layout">
          <aside class="card" style="padding:14px">
            <div class="cat-list">
              <button class="cat-item" :class="{ 'active-violet': !categoryId }" @click="categoryId = ''; load()"><span>{{ t('allSkills') }}</span><span>{{ items.length }}</span></button>
              <button v-for="c in cats" :key="c.id" class="cat-item" :class="{ 'active-violet': categoryId === c.id }" @click="categoryId = c.id; load()">
                <span>{{ c.name }}</span>
              </button>
            </div>
          </aside>
          <main>
            <div class="card-grid">
              <div v-for="s in pagedItems" :key="s.skillCode" class="skill-card" @click="openSkill(s.skillCode)">
                <div style="display:flex;gap:12px;align-items:center">
                  <div class="mcp-icon" :style="{ background: s.iconBg, color: s.iconColor }">{{ s.iconText }}</div>
                  <div>
                    <div style="font-weight:700;font-size:15px">{{ s.nameCn }}</div>
                    <div class="skill-slug">{{ s.slug }}</div>
                  </div>
                </div>
                <div class="pill-group">
                  <span class="badge badge-violet">{{ s.version || 'v1.0.0' }}</span>
                  <span v-if="s.official" class="badge badge-green">{{ t('badgeOfficial') }}</span>
                  <span v-if="s.featured" class="badge badge-amber">{{ t('badgeFeatured') }}</span>
                  <span v-if="s.boundMcps?.length" class="badge badge-violet">{{ t('badgeMcpLinked') }}</span>
                  <span v-if="s.installed" class="badge badge-blue">{{ t('badgeInstalled') }}</span>
                </div>
                <div class="mcp-card-desc">{{ s.summary }}</div>
                <div style="font-size:11px;color:#6b7280;display:flex;flex-wrap:wrap;gap:4px 10px;padding-top:4px">
                  <span>创建人：{{ s.createdBy || s.author || '—' }}</span>
                  <span>修改人：{{ s.updatedBy || s.author || '—' }}</span>
                  <span>发布：{{ s.publishedAt || '—' }}</span>
                </div>
                <div style="font-size:11px;color:#9ca3af;display:flex;flex-wrap:wrap;gap:4px 10px">
                  <span>创建：{{ s.createdAt || '—' }}</span>
                  <span>更新：{{ s.updatedAt || '—' }}</span>
                </div>
                <div style="display:flex;justify-content:space-between;align-items:center;font-size:12px;color:#6b7280;padding-top:8px;border-top:1px solid #f3f4f6;gap:6px;flex-wrap:wrap">
                  <span class="badge badge-gray">{{ s.categoryName }}</span>
                  <HealthBadgeSparkline v-if="s.healthScore" :score="s.healthScore" />
                  <span>⬇ {{ s.installs }} &nbsp; <strong style="color:#d97706">★ {{ s.stars }}</strong></span>
                </div>
              </div>
            </div>
            <PaginationBar v-model:page="page" v-model:page-size="pageSize" :total="total" :page-sizes="pageSizes" />
          </main>
        </div>
      </div>
    </template>

    <template v-else>
      <div class="container">
        <div style="font-size:12px;color:#6b7280;margin-bottom:14px">
          <button class="btn-link" @click="activeSkill = null">{{ t('backSkillMarket') }}</button> / {{ activeSkill.categoryName }} / <strong>{{ activeSkill.nameCn }}</strong>
        </div>

        <div class="card" style="margin-bottom:18px;display:flex;justify-content:space-between;align-items:center;gap:14px;flex-wrap:wrap">
          <div style="display:flex;gap:14px;align-items:center">
            <div class="mcp-icon" style="width:52px;height:52px;font-size:22px" :style="{ background: activeSkill.iconBg, color: activeSkill.iconColor }">{{ activeSkill.iconText }}</div>
            <div>
              <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
                <h2 style="font-size:20px;margin:0">{{ activeSkill.nameCn }}</h2>
                <span class="badge badge-violet">{{ activeSkill.version }}</span>
                <span v-if="activeSkill.official" class="badge badge-green">官方认证</span>
              </div>
              <div style="font-size:12px;color:#6b7280;margin-top:4px">
                <code>{{ activeSkill.slug }}</code> · {{ activeSkill.orgName }} · ⬇ {{ activeSkill.installs }} 次安装 · ★ {{ activeSkill.stars }}
              </div>
              <div style="font-size:11.5px;color:#64748b;margin-top:6px;display:flex;flex-wrap:wrap;gap:6px 14px">
                <span>版本号：<code>{{ activeSkill.version || 'v1.0.0' }}</code></span>
                <span>创建人：<strong>{{ activeSkill.createdBy || activeSkill.author || '—' }}</strong></span>
                <span>修改人：<strong>{{ activeSkill.updatedBy || activeSkill.author || '—' }}</strong></span>
                <span>创建时间：{{ activeSkill.createdAt || '—' }}</span>
                <span>更新时间：{{ activeSkill.updatedAt || '—' }}</span>
                <span>发布时间：<strong style="color:#059669">{{ activeSkill.publishedAt || '未发布' }}</strong></span>
              </div>
            </div>
          </div>
          <div style="display:flex;gap:8px">
            <button class="btn btn-outline btn-sm" @click="star(activeSkill.skillCode)">{{ activeSkill.starred ? '★ 已收藏' : '☆ 收藏' }}</button>
            <button class="btn btn-violet btn-sm" @click="install(activeSkill.skillCode)">{{ activeSkill.installed ? '✓ 已安装（同步更新）' : '一键安装至 ' + targetAgent }}</button>
          </div>
        </div>

        <AssetHealthReportCard v-if="activeSkill.healthScore" :score="activeSkill.healthScore" />

        <div class="detail-grid">
          <div>
            <div class="card" style="margin-bottom:16px">
              <h3 style="font-size:15px;margin-bottom:8px">技能简介与触发场景</h3>
              <p style="font-size:13px;line-height:1.7;color:#374151;margin-bottom:10px">{{ activeSkill.summary }}</p>
              <div v-if="activeSkill.triggerDesc" style="background:#f5f3ff;border:1px solid #ddd6fe;border-radius:8px;padding:10px 12px;font-size:12.5px;color:#4c1d95">
                <strong>自动触发边界：</strong>{{ activeSkill.triggerDesc }}
              </div>
              <div v-if="activeSkill.boundMcps?.length" style="margin-top:12px;display:flex;align-items:center;gap:8px;flex-wrap:wrap">
                <span style="font-size:12px;color:#6b7280">联动企业 MCP 能力：</span>
                <button v-for="mc in activeSkill.boundMcps" :key="mc" class="badge badge-blue" style="border:none;cursor:pointer" @click="router.push(`/portal/mcp/${mc}`)">
                  ⚡ {{ mc }} →
                </button>
              </div>
            </div>

            <!-- 左侧多文件目录树 + 右侧源码预览 -->
            <div class="card" style="padding:0;overflow:hidden;margin-bottom:16px">
              <div style="padding:12px 16px;border-bottom:1px solid #e5e7eb;display:flex;justify-content:space-between;align-items:center;background:#f8fafc">
                <strong style="font-size:14px">📁 Skill 技能包目录树（渐进式披露文件预览）</strong>
                <button class="btn-link" @click="copyText(currentFile?.content || '', '已复制当前文件源码')">复制当前文件</button>
              </div>
              <div style="display:grid;grid-template-columns:220px 1fr;min-height:300px">
                <div style="border-right:1px solid #e5e7eb;background:#fafafa;padding:10px">
                  <div style="font-size:11px;color:#9ca3af;margin-bottom:6px;padding:0 6px">{{ activeSkill.slug }}/</div>
                  <div
                    v-for="f in activeSkill.files || []"
                    :key="f.path"
                    @click="selectedFilePath = f.path"
                    style="cursor:pointer;padding:7px 8px;border-radius:6px;font-size:12px;margin-bottom:3px;display:flex;justify-content:space-between;align-items:center"
                    :style="{
                      background: selectedFilePath === f.path ? '#ede9fe' : 'transparent',
                      color: selectedFilePath === f.path ? '#5b21b6' : '#374151',
                      fontWeight: selectedFilePath === f.path ? 600 : 400
                    }"
                  >
                    <span style="overflow:hidden;text-overflow:ellipsis;white-space:nowrap;min-width:0">
                      {{ f.path.includes('/') ? '📄 ' + f.path : '📘 ' + f.path }}
                    </span>
                    <span style="font-size:10px;color:#9ca3af;white-space:nowrap;flex-shrink:0;margin-left:6px">{{ f.size || '' }}</span>
                  </div>
                </div>
                <div style="padding:14px;overflow-x:auto">
                  <div style="font-size:12px;color:#6b7280;margin-bottom:8px">
                    当前文件：<code>{{ currentFile?.path || 'SKILL.md' }}</code>
                  </div>
                  <pre class="code-block" style="margin:0;max-height:420px;overflow:auto">{{ currentFile?.content || '' }}</pre>
                </div>
              </div>
            </div>

            <div v-if="activeSkill.securityScan && Object.keys(activeSkill.securityScan).length" class="card">
              <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
                <h3 style="font-size:14px">🛡 安全扫描与版本历史</h3>
                <span class="badge badge-green">{{ activeSkill.securityScan.promptInjectionRisk || '0 高危 · 通过' }}</span>
              </div>
              <div style="font-size:12px;color:#4b5563;margin-bottom:10px">
                扫描引擎：{{ activeSkill.securityScan.engine }} &nbsp;|&nbsp; 脚本风险：{{ activeSkill.securityScan.scriptRisk || '通过' }} &nbsp;|&nbsp; SHA-256：<code>{{ activeSkill.securityScan.sha256 }}</code>
              </div>
              <div v-for="v in activeSkill.versions || []" :key="v.version" style="font-size:12px;padding:6px 0;border-top:1px solid #f3f4f6;display:flex;justify-content:space-between">
                <span><strong>{{ v.version }}</strong> — {{ v.notes }}</span>
                <span style="color:#9ca3af">{{ v.date }}</span>
              </div>
            </div>
          </div>

          <!-- 右侧 4 种安装方式 Tab 切换 -->
          <aside class="card" style="position:sticky;top:74px">
            <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;margin-bottom:10px">
              <h3 style="font-size:15px;margin:0">{{ t('installPanelTitle') }}</h3>
              <button
                v-if="canManageClients"
                type="button"
                class="btn-link"
                style="font-size:12px;white-space:nowrap"
                @click="router.push('/console/c10')"
              >
                ⚙ 管理客户端 →
              </button>
            </div>
            <div style="display:grid;grid-template-columns:repeat(4,1fr);gap:4px;margin-bottom:12px;background:#f3f4f6;padding:3px;border-radius:8px">
              <button v-for="t in installTabs" :key="t.id" class="btn btn-sm"
                      style="padding:5px 4px;font-size:11.5px;border:none"
                      :class="installTab === t.id ? 'btn-violet' : 'btn-secondary'"
                      @click="installTab = t.id">{{ t.label }}</button>
            </div>

            <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;margin-bottom:10px">
              <div>
                <label class="form-label" style="font-size:11.5px">目标客户端</label>
                <select v-model="selectedClientCode" class="form-select" style="padding:6px 8px;font-size:12px">
                  <option v-for="c in availableClients" :key="c.clientCode" :value="c.clientCode">
                    {{ c.name }}{{ c.recommended ? ' · 推荐' : (!c.builtin ? ' · 自定义' : '') }}
                  </option>
                </select>
              </div>
              <div>
                <label class="form-label" style="font-size:11.5px">安装作用域</label>
                <select v-model="installMode" class="form-select" style="padding:6px 8px;font-size:12px">
                  <option value="GLOBAL">全局 ({{ selectedClient?.globalPath || '~/.agents/skills' }})</option>
                  <option v-if="selectedClient?.projectPath" value="PROJECT">当前项目 ({{ selectedClient.projectPath }})</option>
                </select>
              </div>
            </div>

            <template v-if="installTab === 'cli'">
              <div style="font-size:12px;color:#4b5563;margin-bottom:6px">使用企业 ECP CLI 或一键 Shell 脚本安装：</div>
              <pre class="code-block" style="margin-bottom:10px">{{ cliSnippet }}</pre>
              <button class="btn btn-outline btn-sm" style="width:100%;margin-bottom:8px" @click="copyText(cliSnippet, '已复制 CLI 安装命令')">复制 CLI 命令</button>
            </template>

            <template v-else-if="installTab === 'ide'">
              <div style="font-size:12px;color:#4b5563;margin-bottom:6px">粘贴至 {{ targetAgent }} 技能配置文件：</div>
              <pre class="code-block" style="margin-bottom:10px">{{ ideSnippet }}</pre>
              <button class="btn btn-outline btn-sm" style="width:100%;margin-bottom:8px" @click="copyText(ideSnippet, '已复制 IDE 配置 JSON')">复制 IDE 配置</button>
            </template>

            <template v-else-if="installTab === 'git'">
              <div style="font-size:12px;color:#4b5563;margin-bottom:6px">通过内网 Git 仓库拉取至本地技能目录：</div>
              <pre class="code-block" style="margin-bottom:10px">{{ gitSnippet }}</pre>
              <button class="btn btn-outline btn-sm" style="width:100%;margin-bottom:8px" @click="copyText(gitSnippet, '已复制 Git 拉取命令')">复制 Git 命令</button>
            </template>

            <template v-else>
              <div style="font-size:12px;color:#4b5563;margin-bottom:8px">适用于物理隔离网段，下载签名 Zip 包解压即可：</div>
              <div style="background:#f8fafc;border:1px solid #e5e7eb;border-radius:8px;padding:10px;font-size:12px;margin-bottom:10px">
                <div><strong>{{ activeSkill.skillCode }}-{{ activeSkill.version }}.zip</strong></div>
                <div style="color:#6b7280;margin-top:4px">包含 {{ (activeSkill.files || []).length }} 个文件 · SHA-256 已签名</div>
              </div>
              <button class="btn btn-outline btn-sm" style="width:100%;margin-bottom:8px" @click="toast(`✓ 已开始下载离线技能包 ${activeSkill.skillCode}-${activeSkill.version}.zip`)">⬇ 下载离线 Zip 技能包</button>
            </template>

            <button class="btn btn-violet btn-sm" style="width:100%" @click="install(activeSkill.skillCode)">
              {{ activeSkill.installed ? '✓ 已安装（同步至当前客户端）' : '一键登记并安装至 ' + targetAgent }}
            </button>
          </aside>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup>
import { ref, computed, watch, onMounted } from "vue";
import { useRoute, useRouter } from "vue-router";
import { api, toast } from "../api.js";
import { t } from "../i18n.js";
import PaginationBar from "../components/PaginationBar.vue";
import HealthBadgeSparkline from "../components/HealthBadgeSparkline.vue";
import AssetHealthReportCard from "../components/AssetHealthReportCard.vue";
import { usePagination } from "../composables/usePagination.js";
import {
  resolveClientInstallDir,
  renderClientCliSnippet,
  renderClientIdeSnippet,
  renderClientGitSnippet,
} from "../utils/clientTemplate.js";

const FALLBACK_CLIENTS = [
  { clientCode: "cursor", name: "Cursor", globalPath: "~/.agents/skills", projectPath: ".cursor/skills", builtin: true },
  { clientCode: "workbuddy", name: "WorkBuddy", globalPath: "~/.workbuddy/skills", projectPath: ".workbuddy/skills", recommended: true, builtin: true },
  { clientCode: "claude-code", name: "Claude Code", globalPath: "~/.claude/skills", projectPath: ".claude/skills", builtin: true },
  { clientCode: "antigravity", name: "Antigravity", globalPath: "~/.agents/skills", projectPath: ".agents/skills", builtin: true },
];

const route = useRoute();
const router = useRouter();
const items = ref([]);
const { page, pageSize, pageSizes, total, pagedItems, resetPage } = usePagination(items, { pageSize: 12, pageSizes: [6, 12, 24, 48] });
const cats = ref([]);
const q = ref("");
const categoryId = ref("");
const activeSkill = ref(null);
const selectedFilePath = ref("SKILL.md");
const installTab = ref("cli");
const targetClients = ref([]);
const canManageClients = ref(false);
const selectedClientCode = ref("cursor");
const installMode = ref("GLOBAL");

const availableClients = computed(() =>
  targetClients.value.length > 0 ? targetClients.value : FALLBACK_CLIENTS
);

const selectedClient = computed(
  () => availableClients.value.find((c) => c.clientCode === selectedClientCode.value) || availableClients.value[0]
);

const targetAgent = computed(() => selectedClient.value?.name || "Cursor");

watch(selectedClient, (c) => {
  if (!c?.projectPath && installMode.value === "PROJECT") {
    installMode.value = "GLOBAL";
  }
});

const installTabs = [
  { id: "cli", label: "CLI" },
  { id: "ide", label: "IDE" },
  { id: "git", label: "Git" },
  { id: "zip", label: "离线Zip" },
];

const currentFile = computed(() => {
  const files = activeSkill.value?.files || [];
  return files.find((f) => f.path === selectedFilePath.value) || files[0] || null;
});

const cliSnippet = computed(() => {
  if (!activeSkill.value) return "";
  return renderClientCliSnippet(selectedClient.value, activeSkill.value, installMode.value);
});

const ideSnippet = computed(() => {
  if (!activeSkill.value) return "";
  return renderClientIdeSnippet(selectedClient.value, activeSkill.value, installMode.value);
});

const gitSnippet = computed(() => {
  if (!activeSkill.value) return "";
  return renderClientGitSnippet(selectedClient.value, activeSkill.value, installMode.value);
});

function copyText(txt, msg) {
  navigator.clipboard?.writeText(txt);
  toast("✓ " + msg);
}

async function loadClients() {
  try {
    const res = await api("/api/v1/clients?capability=SKILL");
    if (Array.isArray(res?.items) && res.items.length > 0) {
      targetClients.value = res.items;
      if (!res.items.some((c) => c.clientCode === selectedClientCode.value)) {
        selectedClientCode.value = res.items[0].clientCode;
      }
    }
    canManageClients.value = Boolean(res?.canManage);
  } catch {
    // Fallback to default list silently if endpoint unavailable
  }
}

async function load() {
  const [b, r] = await Promise.all([
    api("/api/v1/bootstrap"),
    api(`/api/v1/market/skills?q=${encodeURIComponent(q.value)}&categoryId=${categoryId.value}`),
    loadClients(),
  ]);
  cats.value = b.skillCategories || [];
  items.value = r.items || [];
  resetPage();
}

async function openSkill(code) {
  const [detail] = await Promise.all([
    api(`/api/v1/market/skills/${code}`),
    loadClients(),
  ]);
  activeSkill.value = detail;
  selectedFilePath.value = activeSkill.value?.files?.[0]?.path || "SKILL.md";
  if (!availableClients.value.some((c) => c.clientCode === selectedClientCode.value)) {
    selectedClientCode.value = availableClients.value[0]?.clientCode || "cursor";
  }
}

async function install(code) {
  const dir = resolveClientInstallDir(selectedClient.value, installMode.value, code);
  const r = await api(`/api/v1/market/skills/${code}/install`, {
    method: "POST",
    body: {
      targetAgent: targetAgent.value,
      installMode: installMode.value,
      installPath: dir,
    },
  });
  toast(r.message);
  await openSkill(code);
  await load();
}

async function star(code) {
  const r = await api(`/api/v1/market/skills/${code}/star`, { method: "POST" });
  toast(r.message);
  await openSkill(code);
}

onMounted(async () => {
  await load();
  const qCode = typeof route.query.code === "string" ? route.query.code.trim() : "";
  if (qCode) {
    try {
      await openSkill(qCode);
    } catch {}
  }
});
</script>
