<template>
  <ConsoleShell>
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:18px;gap:10px;flex-wrap:wrap">
      <h2 style="font-size:20px;margin:0">Skill 连接器管控管理（SKILL.md 标准规范）</h2>
      <div style="display:flex;gap:10px">
        <button class="btn btn-outline" @click="router.push('/console/c10')">💻 客户端管理</button>
        <button class="btn btn-outline" @click="openCatModal">⚙ 分类管理</button>
        <button class="btn btn-violet" @click="openAdd">+ 发布新 Skill</button>
      </div>
    </div>
    <div class="card" style="padding:10px 14px;margin-bottom:12px;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap">
      <div style="display:flex;gap:8px;flex-wrap:wrap">
        <button class="pill" :class="{ active: verFilter === 'ALL' }" @click="verFilter = 'ALL'">全部 ({{ items.length }})</button>
        <button class="pill" :class="{ active: verFilter === 'DRAFT' }" @click="verFilter = 'DRAFT'">有设计中版本 ({{ items.filter(x => x.draftStatus === 'DRAFT').length }})</button>
        <button class="pill" :class="{ active: verFilter === 'PUBLISHING' }" @click="verFilter = 'PUBLISHING'">有审批中版本 ({{ items.filter(x => x.draftStatus === 'PUBLISHING').length }})</button>
        <button class="pill" :class="{ active: verFilter === 'HISTORY' }" @click="verFilter = 'HISTORY'">含历史归档 ({{ items.filter(x => (x.historyCount || 0) > 0).length }})</button>
      </div>
      <span style="font-size:12px;color:#64748b">一能力一行 · 点击「版本管理 →」进入多版本工作台</span>
    </div>

    <div class="card" style="overflow-x:auto">
      <table class="data-table">
        <thead><tr><th>Skill 编码</th><th>名称与 Slug</th><th>分类</th><th>版本状态（运行中 / 在研 / 历史）</th><th>安装 / 收藏</th><th>创建 / 修改人</th><th>创建 / 更新 / 发布时间</th><th>状态</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="s in skillsPager.pagedItems.value" :key="s.skillCode">
            <td><code>{{ s.skillCode }}</code></td>
            <td><strong>{{ s.nameCn }}</strong><div style="font-size:11px;color:#6d28d9"><code>{{ s.slug }}</code></div></td>
            <td>{{ s.categoryName }}</td>
            <td>
              <div style="display:flex;gap:4px;flex-wrap:wrap;align-items:center">
                <span class="badge badge-green">运行中 {{ s.activeVersion || s.version || 'v1.0.0' }}</span>
                <span v-if="s.draftVersion" class="badge" :class="s.draftStatus === 'PUBLISHING' ? 'badge-violet' : 'badge-amber'">
                  {{ s.draftStatus === 'PUBLISHING' ? '审批中' : '设计中' }} {{ s.draftVersion }}
                </span>
                <span v-if="(s.historyCount || 0) > 0" class="badge badge-gray">历史 ({{ s.historyCount }})</span>
              </div>
            </td>
            <td style="white-space:nowrap">⬇ {{ s.installs }} / ★ {{ s.stars }}</td>
            <td style="font-size:12px;white-space:nowrap">
              <div>创：{{ s.createdBy || s.author || '—' }}</div>
              <div style="color:#6b7280">改：{{ s.updatedBy || s.author || '—' }}</div>
            </td>
            <td style="font-size:11.5px;color:#4b5563;white-space:nowrap">
              <div>创：{{ s.createdAt || '—' }}</div>
              <div>更：{{ s.updatedAt || '—' }}</div>
              <div style="color:#059669">发：{{ s.publishedAt || '未发布' }}</div>
            </td>
            <td>
              <span v-if="s.status === 'PUBLISHING'" class="badge badge-amber">审批中</span>
              <span v-else-if="s.status === 'DRAFT'" class="badge badge-gray">草稿</span>
              <span v-else class="badge" :class="s.marketStatus === 'LISTED' ? 'badge-green' : 'badge-gray'">{{ s.marketStatus === 'LISTED' ? '已上架' : '已下架' }}</span>
            </td>
            <td>
              <div style="display:flex;gap:8px;flex-wrap:wrap;white-space:nowrap">
                <button class="btn-link" @click="router.push('/portal/skills')">查看</button>
                <button class="btn-link" @click="router.push(`/console/versions/SKILL/${s.skillCode}`)">编辑</button>
                <template v-if="s.status === 'DRAFT'">
                  <button class="btn-link" @click="act(s.skillCode, 'publish')">提交审批</button>
                </template>
                <template v-else-if="s.status === 'PUBLISHING'">
                  <span style="font-size:12px;color:#b45309">待审批</span>
                </template>
                <template v-else>
                  <button class="btn-link" :class="s.marketStatus === 'LISTED' ? 'danger' : ''" @click="act(s.skillCode, s.marketStatus === 'LISTED' ? 'unlist' : 'list')">{{ s.marketStatus === 'LISTED' ? '下架' : '上架' }}</button>
                </template>
                <button class="btn-link" style="color:#6d28d9;font-weight:600" @click="router.push(`/console/versions/SKILL/${s.skillCode}`)">版本管理 →</button>
                <button
                  class="btn-link"
                  :style="{ color: evalBadges[s.skillCode]?.gateDecision === 'BLOCK' ? '#dc2626' : '#059669', fontWeight: 600 }"
                  @click="goEval('SKILL', s.skillCode, s.nameCn)"
                >
                  {{ evalBadges[s.skillCode]?.latestScore != null ? `评测 ${evalBadges[s.skillCode].latestScore}` : '去评测' }}
                </button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
      <PaginationBar v-model:page="skillsPager.page.value" v-model:page-size="skillsPager.pageSize.value" :total="skillsPager.total.value" :page-sizes="skillsPager.pageSizes" />
    </div>

    <!-- 发布新 Skill 弹窗 -->
    <div v-if="showAdd" class="backdrop" @click.self="showAdd = false">
      <div class="modal">
        <h3 style="margin-bottom:12px">发布企业级 Skill 连接器</h3>
        <div class="form-group"><label class="form-label">* Skill 名称</label><input v-model="form.nameCn" class="form-input" placeholder="如：SQL 性能优化专家 Skill" /></div>
        <div style="display:grid;grid-template-columns:1fr 1fr 120px;gap:12px">
          <div class="form-group"><label class="form-label">* Slug (@org/name)</label><input v-model="form.slug" class="form-input" placeholder="@data/sql-optimizer" /></div>
          <div class="form-group">
            <label class="form-label">* 能力分类</label>
            <select v-model="form.categoryId" class="form-select">
              <option v-for="c in skillCategories" :key="c.id" :value="c.id">{{ c.name }}</option>
            </select>
          </div>
          <div class="form-group"><label class="form-label">* 初始版本</label><input v-model="form.version" class="form-input" placeholder="v1.0.0" /></div>
        </div>
        <div class="form-group"><label class="form-label">* 能力摘要</label><input v-model="form.summary" class="form-input" /></div>
        <div class="form-group"><label class="form-label">SKILL.md 正文</label><textarea v-model="form.skillMd" class="form-textarea" rows="4"></textarea></div>
        <div style="display:flex;justify-content:flex-end;gap:10px">
          <button class="btn btn-secondary" @click="showAdd = false">取消</button>
          <button class="btn btn-outline" @click="submitSkill(true)">保存草稿</button>
          <button class="btn btn-violet" @click="submitSkill(false)">提交审批发布</button>
        </div>
      </div>
    </div>

    <!-- 版本管理弹窗 -->
    <div v-if="showVersionModal && activeSkill" class="backdrop" @click.self="showVersionModal = false">
      <div class="modal" style="max-width:600px">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px">
          <h3 style="margin:0">版本管理 · {{ activeSkill.nameCn }} (<code>{{ activeSkill.version }}</code>)</h3>
          <button class="btn-link" @click="showVersionModal = false">✕ 关闭</button>
        </div>
        <div style="font-size:12px;color:#64748b;margin-bottom:12px">
          遵循语义化版本规范 <code>vMajor.Minor.Patch</code>（主版本.次版本.修订号），发布新版本将记录变更历史并更新当前生效版本。
        </div>
        <div style="display:grid;grid-template-columns:140px 1fr;gap:10px;margin-bottom:10px">
          <div class="form-group" style="margin:0"><label class="form-label">* 新版本号</label><input v-model="verForm.version" class="form-input" placeholder="v1.5.0" /></div>
          <div class="form-group" style="margin:0"><label class="form-label">* 变更说明</label><input v-model="verForm.notes" class="form-input" placeholder="简述本版本新增能力或修复内容..." /></div>
        </div>
        <div class="form-group"><label class="form-label">更新 SKILL.md 正文（可选，留空沿用当前内容）</label><textarea v-model="verForm.skillMd" class="form-textarea" rows="3"></textarea></div>
        <div style="display:flex;justify-content:flex-end;margin-bottom:14px">
          <button class="btn btn-violet btn-sm" @click="submitNewVersion">+ 发布新版本</button>
        </div>
        <div style="font-size:12.5px;font-weight:600;margin-bottom:6px">历史版本记录 ({{ (activeSkill.versions || []).length }})</div>
        <div style="max-height:200px;overflow-y:auto;border:1px solid #e5e7eb;border-radius:8px">
          <table class="data-table">
            <thead><tr><th>版本号</th><th>发布日期</th><th>变更说明</th></tr></thead>
            <tbody>
              <tr v-for="v in (activeSkill.versions || [])" :key="v.version + v.date">
                <td><code>{{ v.version }}</code></td>
                <td style="white-space:nowrap">{{ v.date }}</td>
                <td>{{ v.notes }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </div>

    <!-- 分类管理弹窗（支持切换 Skill 分类 / MCP 分类） -->
    <div v-if="showCatModal" class="backdrop" @click.self="showCatModal = false">
      <div class="modal" style="max-width:640px">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px">
          <h3 style="margin:0">能力分类管理（支持 Skill / MCP 双域维护）</h3>
          <button class="btn-link" @click="showCatModal = false">✕ 关闭</button>
        </div>
        <div style="display:flex;gap:8px;margin-bottom:12px">
          <button class="pill" :class="{ active: catScope === 'SKILL' }" @click="switchCatScope('SKILL')">Skill 分类 ({{ skillCategories.length }})</button>
          <button class="pill" :class="{ active: catScope === 'MCP' }" @click="switchCatScope('MCP')">MCP 分类 ({{ mcpCategories.length }})</button>
        </div>
        <div style="display:flex;gap:8px;margin-bottom:14px">
          <input v-model="newCat.name" class="form-input" placeholder="输入新分类名称..." style="flex:1" />
          <input v-model="newCat.code" class="form-input" placeholder="编码(可选)" style="width:100px" />
          <button class="btn btn-primary btn-sm" @click="addCategory">+ 新增分类</button>
        </div>
        <div style="max-height:300px;overflow-y:auto;border:1px solid #e5e7eb;border-radius:8px">
          <table class="data-table">
            <thead><tr><th>编码</th><th>分类名称</th><th>排序</th><th>操作</th></tr></thead>
            <tbody>
              <tr v-for="c in activeCategories" :key="c.id">
                <td><code>{{ c.code || c.id }}</code></td>
                <td><input v-model="c.name" class="form-input" style="padding:4px 8px;font-size:12.5px" /></td>
                <td><input v-model.number="c.sortOrder" type="number" class="form-input" style="width:70px;padding:4px 8px;font-size:12.5px" /></td>
                <td style="white-space:nowrap">
                  <button class="btn-link" @click="saveCategory(c)">保存</button>
                  <button class="btn-link danger" style="margin-left:8px" @click="removeCategory(c)">删除</button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </div>
  </ConsoleShell>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted } from "vue";
import { useRouter } from "vue-router";
import ConsoleShell from "../components/ConsoleShell.vue";
import PaginationBar from "../components/PaginationBar.vue";
import { usePagination } from "../composables/usePagination.js";
import { api, toast } from "../api.js";

const router = useRouter();
const items = ref([]);
const evalBadges = ref({});
function goEval(assetType, assetCode, assetName) {
  const b = evalBadges.value[assetCode];
  if (b?.suiteId) router.push({ path: "/console/c16", query: { suiteId: b.suiteId } });
  else router.push({ path: "/console/c16", query: { assetType, assetCode, assetName: assetName || "" } });
}
const verFilter = ref("ALL");
const filteredItems = computed(() => {
  if (verFilter.value === "DRAFT") return items.value.filter((x) => x.draftStatus === "DRAFT");
  if (verFilter.value === "PUBLISHING") return items.value.filter((x) => x.draftStatus === "PUBLISHING");
  if (verFilter.value === "HISTORY") return items.value.filter((x) => (x.historyCount || 0) > 0);
  return items.value;
});
const skillsPager = usePagination(filteredItems, { pageSize: 10 });
watch(verFilter, () => skillsPager.resetPage());
const skillCategories = ref([]);
const mcpCategories = ref([]);
const showAdd = ref(false);
const showCatModal = ref(false);
const showVersionModal = ref(false);
const activeSkill = ref(null);
const verForm = reactive({ version: "", notes: "", skillMd: "" });
const catScope = ref("SKILL");
const newCat = reactive({ name: "", code: "" });
const form = reactive({
  nameCn: "",
  slug: "",
  categoryId: "skill_dev",
  version: "v1.0.0",
  summary: "企业级标准 Agent Skill 技能包",
  skillMd: "---\nname: new-skill\n---\n# 执行步骤\n1. 分析需求并遵循企业规范。",
});

const activeCategories = computed(() => (catScope.value === "SKILL" ? skillCategories.value : mcpCategories.value));

async function load() {
  const [r, sc, mc, eRes] = await Promise.all([
    api("/api/v1/console/skills"),
    api("/api/v1/console/categories?scope=SKILL"),
    api("/api/v1/console/categories?scope=MCP"),
    api("/api/v1/eval/asset-badges?assetType=SKILL").catch(() => ({ items: {} })),
  ]);
  items.value = r.items || [];
  skillCategories.value = sc.items || [];
  mcpCategories.value = mc.items || [];
  evalBadges.value = eRes.items || {};
  if (skillCategories.value.length && !skillCategories.value.some((c) => c.id === form.categoryId)) {
    form.categoryId = skillCategories.value[0].id;
  }
}

function openAdd() {
  if (skillCategories.value.length) form.categoryId = skillCategories.value[0].id;
  showAdd.value = true;
}

function openCatModal() {
  catScope.value = "SKILL";
  showCatModal.value = true;
}

function switchCatScope(sc) {
  catScope.value = sc;
}

async function addCategory() {
  if (!newCat.name.trim()) { toast("请输入分类名称"); return; }
  try {
    const r = await api("/api/v1/console/categories", {
      method: "POST",
      body: { scope: catScope.value, name: newCat.name.trim(), code: newCat.code.trim() },
    });
    newCat.name = ""; newCat.code = "";
    toast("✓ " + r.message);
    await load();
  } catch (e) { toast(e.message); }
}

async function saveCategory(c) {
  try {
    const r = await api(`/api/v1/console/categories/${c.id}`, {
      method: "PUT",
      body: { name: c.name, sortOrder: c.sortOrder },
    });
    toast("✓ " + r.message);
    await load();
  } catch (e) { toast(e.message); }
}

async function removeCategory(c) {
  try {
    const r = await api(`/api/v1/console/categories/${c.id}`, { method: "DELETE" });
    toast("✓ " + r.message);
    await load();
  } catch (e) { toast(e.message); }
}

async function submitSkill(saveAsDraft = false) {
  if (!form.nameCn.trim() || !form.slug.trim()) {
    toast("请填写 Skill 名称和 Slug");
    return;
  }
  try {
    const r = await api("/api/v1/console/skills", { method: "POST", body: { ...form, saveAsDraft } });
    showAdd.value = false;
    form.nameCn = ""; form.slug = ""; form.version = "v1.0.0";
    toast(r.message);
    await load();
  } catch (e) { toast(e.message); }
}

function nextPatchVersion(ver) {
  const m = String(ver || "v1.0.0").match(/^v?(\d+)\.(\d+)\.(\d+)$/);
  return m ? `v${m[1]}.${m[2]}.${Number(m[3]) + 1}` : "v1.0.1";
}

function openVersionModal(s) {
  activeSkill.value = s;
  verForm.version = nextPatchVersion(s.version);
  verForm.notes = "";
  verForm.skillMd = "";
  showVersionModal.value = true;
}

async function submitNewVersion() {
  if (!verForm.version.trim()) { toast("请输入新版本号"); return; }
  try {
    const r = await api(`/api/v1/console/skills/${activeSkill.value.skillCode}/versions`, {
      method: "POST",
      body: { version: verForm.version.trim(), notes: verForm.notes.trim(), skillMd: verForm.skillMd },
    });
    toast("✓ " + r.message);
    activeSkill.value = r.skill;
    verForm.version = nextPatchVersion(r.skill.version);
    verForm.notes = "";
    verForm.skillMd = "";
    await load();
  } catch (e) { toast(e.message); }
}

async function act(code, a) {
  try {
    const r = await api(`/api/v1/console/skills/${code}/${a}`, { method: "POST" });
    toast(r.message);
    await load();
  } catch (e) { toast(e.message); }
}

onMounted(load);
</script>
